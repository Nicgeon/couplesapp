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
        } finally {
            MoodSocketRegistry.unregister(userId, this)
        }
    }
}
