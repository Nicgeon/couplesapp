package com.couplesapp.push

import com.couplesapp.models.PushSubscriptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.couplesapp.routes.pushNameFor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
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

    /**
     * Meldung an [userId]. [fields] sind kurze Textfelder, nie freie Inhalte der Nutzer (keine Titel, Antworten, Listenpunkte).
     * Kommt die Meldung von der anderen Person, gibt [from] sie an: Dann steht deren Name in der Meldung (der Spitzname, den [userId]
     * ihr gegeben hat, sonst der Anzeigename), und [privateFields] (z. B. das Gefühl) reisen mit. Beides geht nur an Wege, bei denen
     * kein Fremder mitlesen kann: FCM (die ausdrückliche Wahl, Google sieht es dann) und UnifiedPush mit Ende-zu-Ende-Verschlüsselung
     * (RFC 8291). Bei unverschlüsseltem UnifiedPush setzt die App den Namen selbst aus ihrem lokalen Zwischenspeicher ein.
     */
    fun notify(userId: UUID, type: String, vararg fields: Pair<String, String>, from: UUID? = null, privateFields: Map<String, String> = emptyMap()) {
        // „Zusammen offline“ (Roadmap Punkt 29): Während der Zeit ruhen alle Meldungen an diese Person, außer denen der Offline-Zeit
        if (PushQuiet.holds(userId, type)) return
        val payload = JsonObject(mapOf("type" to JsonPrimitive(type)) + fields.associate { it.first to JsonPrimitive(it.second) }).toString()
        scope.launch {
            try {
                val personal = privateFields + (from?.let { pushNameFor(userId, it) }?.let { mapOf("name" to it) } ?: emptyMap())
                deliver(userId, payload, personal)
            } catch (e: Exception) {
                log.warn("Push-Verteilung fehlgeschlagen ({})", e.javaClass.simpleName)
            }
        }
    }

    /** Wartet, bis alle laufenden Zustellungen fertig sind (höchstens [timeoutMs]); für kurze Prozesse wie das Debug-Werkzeug, die sonst vorher enden. */
    fun awaitPending(timeoutMs: Long = 20_000) {
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { scope.coroutineContext[kotlinx.coroutines.Job]?.children?.toList()?.forEach { it.join() } }
        }
    }

    /** Fügt [personal] zur Nutzlast, aber nur für Ziele, die es sicher bekommen (nie loggen). */
    internal fun withPersonal(payload: String, personal: Map<String, String>): String =
        if (personal.isEmpty()) payload
        else JsonObject(Json.parseToJsonElement(payload).jsonObject + personal.mapValues { JsonPrimitive(it.value) }).toString()

    internal fun isPrivateTarget(target: PushTarget): Boolean =
        target.type == "fcm" || (target.p256dh != null && target.auth != null)

    internal suspend fun deliver(userId: UUID, payload: String, personal: Map<String, String> = emptyMap()) {
        val subs = transaction {
            PushSubscriptions.select { PushSubscriptions.userId eq userId }.map {
                Triple(it[PushSubscriptions.id].value, it[PushSubscriptions.type],
                    PushTarget(it[PushSubscriptions.type], it[PushSubscriptions.target], it[PushSubscriptions.p256dh], it[PushSubscriptions.auth]))
            }
        }
        val full = withPersonal(payload, personal)
        for ((id, type, target) in subs) {
            val transport = if (type == "fcm") fcm else unifiedPush
            if (transport == null) {
                warnFcmOff()
                continue
            }
            val body = if (isPrivateTarget(target)) full else payload
            var result = transport.send(target, body)
            var attempt = 0
            while (result == SendResult.Retry && attempt < retryDelaysMs.size) {
                delay(retryDelaysMs[attempt++])
                result = transport.send(target, body)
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
