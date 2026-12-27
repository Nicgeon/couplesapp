package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.TouchSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.serialization.Serializable
import java.time.Duration
import java.util.UUID

private val TOUCH_KINDS = setOf("kiss", "nudge", "think", "hug")
/** Je Art und Person: wie oft pro Stunde, damit niemand den Partner zumüllt. */
private val kindLimiters = mapOf(
    "kiss" to RateLimiter(20, Duration.ofHours(1)), "nudge" to RateLimiter(30, Duration.ofHours(1)),
    "think" to RateLimiter(20, Duration.ofHours(1)), "hug" to RateLimiter(10, Duration.ofHours(1))
)
/** Zwischen zwei Berührungen derselben Person liegen mindestens drei Sekunden. */
private val gapLimiter = RateLimiter(1, Duration.ofSeconds(3))
private val hugStore = HugStore()

@Serializable data class TouchSendRequest(val kind: String)
@Serializable data class HugDto(val state: String, val meHolding: Boolean = false, val partnerHolding: Boolean = false, val bothMs: Long = 0, val expiresInSec: Long = 0, val partnerHere: Boolean = false)
@Serializable data class TouchSendResponse(val ok: Boolean = true, val hug: HugDto? = null)

private fun HugSnapshot.dto() = HugDto(state, meHolding, partnerHolding, bothMs, expiresInSec, partnerHere)
private fun HugSnapshot.json() =
    """{"type":"hug","state":"$state","meHolding":$meHolding,"partnerHolding":$partnerHolding,"bothMs":$bothMs,"expiresInSec":$expiresInSec,"partnerHere":$partnerHere}"""

private suspend fun broadcastHug(coupleId: UUID, a: UUID, b: UUID) {
    TouchSocketRegistry.sendToUser(a, hugStore.snapshot(coupleId, a, b).json())
    TouchSocketRegistry.sendToUser(b, hugStore.snapshot(coupleId, b, a).json())
}

fun Route.touchRoutes() {
    webSocket("/ws/touch") {
        val userId = call.currentUserId()
        val partner = findPartner(userId)
        TouchSocketRegistry.register(userId, this, call.currentSessionId())
        try {
            if (partner != null) send(Frame.Text(hugStore.snapshot(partner.coupleId, userId, partner.partnerId).json()))
            // Die App meldet jede Sekunde „hold“, beim Loslassen „release“ und alle paar Sekunden „here“, solange der Umarmungs-Bildschirm offen ist.
            // Höchstens ein paar Meldungen je Sekunde: jede löst Abfragen der Datenbank aus, und die App sendet nie mehr als eine je Sekunde plus ein paar „here“
            var windowStart = 0L
            var inWindow = 0
            for (frame in incoming) {
                val now = System.currentTimeMillis()
                if (now - windowStart >= 1_000) { windowStart = now; inWindow = 0 }
                if (++inWindow > 10) continue
                val text = (frame as? Frame.Text)?.readText()?.take(16) ?: continue
                val p = findPartner(userId) ?: continue
                when (text) {
                    "hold" -> {
                        val snap = hugStore.hold(p.coupleId, userId, p.partnerId)
                        if (snap.state == "done") {
                            recordEvent(p.coupleId, userId, "hug_done")
                            // Eine Umarmung ist ein gemeinsamer Moment: Sie zählt für beide im Streak
                            recordActivity(userId)
                            recordActivity(p.partnerId)
                            // Bewusst ohne Punkte: Zuneigung hat keinen Preis (Roadmap, Leitlinie 10)
                            TouchSocketRegistry.sendToUser(userId, snap.json()); TouchSocketRegistry.sendToUser(p.partnerId, snap.json())
                        } else {
                            // Ich halte und warte, der Partner ist nicht auf dem Bildschirm: eine auffällige Erinnerung (mit Abstand, höchstens dreimal)
                            if (hugStore.waitDue(p.coupleId, userId, p.partnerId)) PushDispatcher.notify(p.partnerId, "touch", "action" to "hug_wait", from = userId)
                            broadcastHug(p.coupleId, userId, p.partnerId)
                        }
                    }
                    "here" -> { hugStore.here(p.coupleId, userId, p.partnerId); broadcastHug(p.coupleId, userId, p.partnerId) }
                    "release" -> { hugStore.release(p.coupleId, userId, p.partnerId); broadcastHug(p.coupleId, userId, p.partnerId) }
                }
            }
        } catch (e: kotlinx.coroutines.channels.ClosedReceiveChannelException) {
            // Die andere Seite hat die Verbindung geschlossen – kein Fehler
        } catch (e: java.io.IOException) {
            // z. B. „Ping timeout“, wenn die App im Hintergrund nicht mehr antwortet – kein Fehler
        } finally {
            TouchSocketRegistry.unregister(userId, this)
            findPartner(userId)?.let { p -> hugStore.leave(p.coupleId, userId, p.partnerId); broadcastHug(p.coupleId, userId, p.partnerId) }
        }
    }

    route("/touch") {
        get("/hug") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Berührungen"))
            call.respond(hugStore.snapshot(p.coupleId, userId, p.partnerId).dto())
        }

        post("/send") {
            val userId = call.currentUserId()
            val req = call.receive<TouchSendRequest>()
            if (req.kind !in TOUCH_KINDS) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Unbekannte Berührung"))
            val p = findPartner(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Berührungen"))
            gapLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            kindLimiters.getValue(req.kind).hit(userId.toString())?.let { return@post call.respondRateLimited(it) }

            if (req.kind == "hug") {
                // Gibt es schon eine offene Einladung, ändert sich nichts (dann kann man einfach mithalten)
                if (hugStore.invite(p.coupleId, userId)) {
                    recordEvent(p.coupleId, userId, "touch", "kind" to "hug")
                    // Immer als Meldung schicken: Eine offene Live-Verbindung heißt nicht, dass die App sichtbar ist (sie läuft auch im Hintergrund weiter).
                    // Ist die App sichtbar, zeigt sie die Meldung nicht an (PushHandler), man sieht die Einladung ja live.
                    PushDispatcher.notify(p.partnerId, "touch", "action" to "hug", from = userId)
                }
                broadcastHug(p.coupleId, userId, p.partnerId)
                return@post call.respond(TouchSendResponse(hug = hugStore.snapshot(p.coupleId, userId, p.partnerId).dto()))
            }
            recordEvent(p.coupleId, userId, "touch", "kind" to req.kind)
            recordActivity(userId)
            TouchSocketRegistry.sendToUser(p.partnerId, """{"type":"touch","kind":"${req.kind}"}""")
            PushDispatcher.notify(p.partnerId, "touch", "action" to req.kind, from = userId)
            call.respond(TouchSendResponse())
        }
    }
}
