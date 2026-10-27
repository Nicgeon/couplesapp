package com.couplesapp.routes

import com.couplesapp.security.currentUserId
import com.couplesapp.ws.PetSocketRegistry
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket

fun Route.petSocketRoutes() {
    webSocket("/ws/pet") {
        val userId = call.currentUserId()
        PetSocketRegistry.register(userId, this, call.currentSessionId())
        try {
            for (frame in incoming) {
                // Wir erwarten aktuell keine Nachrichten vom Client.
            }
        } finally {
            PetSocketRegistry.unregister(userId, this)
        }
    }
}
