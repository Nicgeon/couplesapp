package com.couplesapp.routes

import com.couplesapp.security.currentUserId
import com.couplesapp.ws.MoodSocketRegistry
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket

fun Route.moodSocketRoutes() {
    webSocket("/ws/mood") {
        val userId = call.currentUserId()
        MoodSocketRegistry.register(userId, this, call.currentSessionId())
        try {
            for (frame in incoming) {
                // Wir erwarten aktuell keine Nachrichten vom Client.
            }
        } catch (e: kotlinx.coroutines.channels.ClosedReceiveChannelException) {
            // Die andere Seite hat die Verbindung geschlossen – kein Fehler
        } catch (e: java.io.IOException) {
            // z. B. „Ping timeout“, wenn die App im Hintergrund nicht mehr antwortet – kein Fehler
        } finally {
            MoodSocketRegistry.unregister(userId, this)
        }
    }
}
