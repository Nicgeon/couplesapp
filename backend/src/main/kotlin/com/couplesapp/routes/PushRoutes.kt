package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.PushSubscriptions
import com.couplesapp.push.PushDispatcher
import com.couplesapp.push.UrlGuard
import com.couplesapp.push.WebPushCrypto
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class PushStatusResponse(val fcm: Boolean, val unifiedpush: Boolean = true)

@Serializable
data class PushKeysRequest(val p256dh: String, val auth: String)

@Serializable
data class PushRegisterRequest(val type: String, val target: String, val deviceId: String, val keys: PushKeysRequest? = null)

@Serializable
data class PushRegisteredResponse(val id: String)

@Serializable
data class PushSubscriptionInfo(
    val id: String, val deviceId: String, val type: String,
    /** maskiert: nur das Ende, nie der ganze Wert */
    val target: String, val encrypted: Boolean, val createdAt: Long, val updatedAt: Long
)

@Serializable
data class PushListResponse(val subscriptions: List<PushSubscriptionInfo>)

@Serializable
data class OkResponse(val ok: Boolean = true, val deleted: Int? = null)

private const val MAX_SUBSCRIPTIONS = 5
private const val RATE_LIMIT = 20
private const val RATE_WINDOW_MS = 15 * 60 * 1000L
private val DEVICE_ID = Regex("^[A-Za-z0-9_.:@-]{1,100}$")
private val rateBuckets = ConcurrentHashMap<UUID, ArrayDeque<Long>>()

/** Zählt Registrierungen pro Nutzer und Zeitfenster; true, wenn noch erlaubt. */
private fun allowRegistration(userId: UUID, now: Long = System.currentTimeMillis()): Boolean {
    val bucket = rateBuckets.computeIfAbsent(userId) { ArrayDeque() }
    synchronized(bucket) {
        while (bucket.isNotEmpty() && now - bucket.first() > RATE_WINDOW_MS) bucket.removeFirst()
        if (bucket.size >= RATE_LIMIT) return false
        bucket.addLast(now)
        return true
    }
}

private fun mask(target: String) = "…" + target.takeLast(4)

/** Zustellwege für Live-Meldungen. Gleicher Vertrag wie bei BonBon, damit die App beide gleich behandeln kann. */
fun Route.pushRoutes() {
    route("/push") {
        get("/status") {
            call.respond(PushStatusResponse(fcm = PushDispatcher.fcmAvailable))
        }

        get("/subscriptions") {
            val userId = call.currentUserId()
            val rows = transaction {
                PushSubscriptions.select { PushSubscriptions.userId eq userId }.map {
                    PushSubscriptionInfo(
                        id = it[PushSubscriptions.id].value.toString(), deviceId = it[PushSubscriptions.deviceId], type = it[PushSubscriptions.type],
                        target = mask(it[PushSubscriptions.target]), encrypted = it[PushSubscriptions.p256dh] != null,
                        createdAt = it[PushSubscriptions.createdAt].toEpochMilli(), updatedAt = it[PushSubscriptions.updatedAt].toEpochMilli()
                    )
                }
            }
            call.respond(PushListResponse(rows))
        }

        post("/subscriptions") {
            val userId = call.currentUserId()
            val body = call.receive<PushRegisterRequest>()
            fun bad(message: String): ErrorResponse = ErrorResponse(message)

            if (!allowRegistration(userId)) {
                call.respond(HttpStatusCode.TooManyRequests, bad("Zu viele Registrierungen. Bitte später erneut versuchen."))
                return@post
            }
            if (!DEVICE_ID.matches(body.deviceId)) {
                call.respond(HttpStatusCode.BadRequest, bad("deviceId ist ungültig."))
                return@post
            }
            var p256dh: String? = null
            var auth: String? = null
            when (body.type) {
                "unifiedpush" -> {
                    (UrlGuard.check(body.target) as? UrlGuard.Check.Bad)?.let {
                        call.respond(HttpStatusCode.BadRequest, bad(it.message))
                        return@post
                    }
                    body.keys?.let { keys ->
                        val pub = WebPushCrypto.decodeB64(keys.p256dh)
                        val a = WebPushCrypto.decodeB64(keys.auth)
                        if (pub == null || a == null || !WebPushCrypto.isValidP256dh(pub) || !WebPushCrypto.isValidAuth(a)) {
                            call.respond(HttpStatusCode.BadRequest, bad("keys ist ungültig (erwartet p256dh: 65 Byte, auth: 16 Byte, base64url)."))
                            return@post
                        }
                        p256dh = WebPushCrypto.b64url(pub)
                        auth = WebPushCrypto.b64url(a)
                    }
                }
                "fcm" -> {
                    if (!PushDispatcher.fcmAvailable) {
                        call.respond(HttpStatusCode.BadRequest, bad("FCM ist auf diesem Server nicht eingerichtet."))
                        return@post
                    }
                    if (body.target.length !in 20..1024) {
                        call.respond(HttpStatusCode.BadRequest, bad("Das FCM-Token ist ungültig."))
                        return@post
                    }
                }
                else -> {
                    call.respond(HttpStatusCode.BadRequest, bad("type muss unifiedpush oder fcm sein."))
                    return@post
                }
            }

            val now = Instant.now()
            // Ersetzen (200) oder neu anlegen (201); ein Nutzer hat höchstens MAX_SUBSCRIPTIONS Zustellwege
            val outcome = transaction {
                val existing = PushSubscriptions.select { (PushSubscriptions.userId eq userId) and (PushSubscriptions.deviceId eq body.deviceId) }.singleOrNull()
                if (existing != null) {
                    PushSubscriptions.update({ PushSubscriptions.id eq existing[PushSubscriptions.id].value }) {
                        it[type] = body.type; it[target] = body.target; it[PushSubscriptions.p256dh] = p256dh
                        it[PushSubscriptions.auth] = auth; it[updatedAt] = now
                    }
                    existing[PushSubscriptions.id].value to false
                } else if (PushSubscriptions.select { PushSubscriptions.userId eq userId }.count() >= MAX_SUBSCRIPTIONS) {
                    null
                } else {
                    val id = PushSubscriptions.insert {
                        it[PushSubscriptions.userId] = userId; it[deviceId] = body.deviceId; it[type] = body.type; it[target] = body.target
                        it[PushSubscriptions.p256dh] = p256dh; it[PushSubscriptions.auth] = auth; it[createdAt] = now; it[updatedAt] = now
                    }[PushSubscriptions.id].value
                    id to true
                }
            }
            if (outcome == null) {
                call.respond(HttpStatusCode.BadRequest, bad("Du hast schon $MAX_SUBSCRIPTIONS Zustellwege. Entferne zuerst einen."))
                return@post
            }
            call.respond(if (outcome.second) HttpStatusCode.Created else HttpStatusCode.OK, PushRegisteredResponse(outcome.first.toString()))
        }

        delete("/subscriptions/{id}") {
            val userId = call.currentUserId()
            val id = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
            val deleted = if (id == null) 0 else transaction {
                PushSubscriptions.deleteWhere { (PushSubscriptions.id eq id) and (PushSubscriptions.userId eq userId) }
            }
            if (deleted == 0) call.respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden.")) else call.respond(OkResponse())
        }

        delete("/subscriptions") {
            val userId = call.currentUserId()
            val deviceId = call.request.queryParameters["deviceId"]
            if (deviceId == null || !DEVICE_ID.matches(deviceId)) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("deviceId ist ungültig."))
                return@delete
            }
            val deleted = transaction {
                PushSubscriptions.deleteWhere { (PushSubscriptions.userId eq userId) and (PushSubscriptions.deviceId eq deviceId) }
            }
            call.respond(OkResponse(deleted = deleted))
        }
    }
}
