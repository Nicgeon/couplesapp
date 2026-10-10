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
            if (transport == null) continue
            var result = transport.send(target, payload)
            var attempt = 0
            while (result == SendResult.Retry && attempt < retryDelaysMs.size) {
                delay(retryDelaysMs[attempt++])
                result = transport.send(target, payload)
            }
            if (result == SendResult.Gone) {
                transaction { PushSubscriptions.deleteWhere { PushSubscriptions.id eq id } }
            }
        }
    }
}
