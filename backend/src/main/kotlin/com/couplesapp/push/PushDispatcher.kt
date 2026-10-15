package com.couplesapp.push

import com.couplesapp.models.PushSubscriptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Verteilt Meldungen an die Zustellwege einer Person. Läuft im Hintergrund: Ein Fehler hier darf die eigentliche Aktion
 * (Stimmung setzen, Quiz beantworten ...) nie blockieren oder scheitern lassen.
 */
object PushDispatcher {
    private val log = LoggerFactory.getLogger(PushDispatcher::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile var unifiedPush: PushTransport = UnifiedPushTransport()
    @Volatile var fcm: PushTransport? = FcmTransport.fromFile(System.getenv("FCM_SERVICE_ACCOUNT_FILE"))

    val fcmAvailable: Boolean get() = fcm != null

    private val retryDelaysMs = longArrayOf(1_000, 4_000)

    /** „FCM ist aus, aber ein Gerät wartet darauf“ nur einmal je Stunde melden, sonst füllt jede Meldung das Log. */
    private val lastFcmOffWarning = AtomicLong(0)
    private const val FCM_OFF_WARNING_EVERY_MS = 3_600_000L

    /** Meldung an [userId]. [fields] sind kurze Textfelder, nie Inhalte (kein Titel, keine Stimmung, keine Namen). */
    fun notify(userId: UUID, type: String, vararg fields: Pair<String, String>) {
        val payload = JsonObject(mapOf("type" to JsonPrimitive(type)) + fields.associate { it.first to JsonPrimitive(it.second) }).toString()
        scope.launch {
            try {
                deliver(userId, payload)
            } catch (e: Exception) {
                log.warn("Push-Verteilung fehlgeschlagen ({})", e.javaClass.simpleName)
            }
        }
    }

    internal suspend fun deliver(userId: UUID, payload: String) {
        val subs = transaction {
            PushSubscriptions.select { PushSubscriptions.userId eq userId }.map {
                Triple(it[PushSubscriptions.id].value, it[PushSubscriptions.type],
                    PushTarget(it[PushSubscriptions.type], it[PushSubscriptions.target], it[PushSubscriptions.p256dh], it[PushSubscriptions.auth]))
            }
        }
        for ((id, type, target) in subs) {
            val transport = if (type == "fcm") fcm else unifiedPush
            if (transport == null) {
                warnFcmOff()
                continue
            }
            var result = transport.send(target, payload)
            var attempt = 0
            while (result == SendResult.Retry && attempt < retryDelaysMs.size) {
                delay(retryDelaysMs[attempt++])
                result = transport.send(target, payload)
            }
            // Nur Zustellweg und Ergebnis, nie Ziel, Token oder Inhalt
            when (result) {
                SendResult.Delivered -> log.debug("Push zugestellt ({})", type)
                SendResult.Gone -> {
                    log.info("Push-Ziel nicht mehr gültig ({}), Eintrag entfernt", type)
                    transaction { PushSubscriptions.deleteWhere { PushSubscriptions.id eq id } }
                }
                SendResult.Retry -> log.warn("Push nicht zugestellt ({}): Dienst nicht erreichbar oder überlastet, nach {} Versuchen aufgegeben", type, retryDelaysMs.size + 1)
                SendResult.Failed -> log.warn("Push nicht zugestellt ({}): vom Dienst abgelehnt", type)
            }
        }
    }

    private fun warnFcmOff() {
        val now = System.currentTimeMillis()
        val last = lastFcmOffWarning.get()
        if (now - last >= FCM_OFF_WARNING_EVERY_MS && lastFcmOffWarning.compareAndSet(last, now)) {
            log.warn("Ein Gerät ist für Google (FCM) angemeldet, aber FCM ist auf diesem Server aus (FCM_SERVICE_ACCOUNT_FILE leer oder Datei nicht lesbar, siehe Start-Log). Die Meldung wird nicht zugestellt.")
        }
    }
}
