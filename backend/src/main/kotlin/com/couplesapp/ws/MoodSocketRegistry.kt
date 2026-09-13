package com.couplesapp.ws

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

object MoodSocketRegistry {
    private val sessions = ConcurrentHashMap<UUID, MutableSet<DefaultWebSocketServerSession>>()

    fun register(userId: UUID, session: DefaultWebSocketServerSession) {
        sessions.getOrPut(userId) { CopyOnWriteArraySet() }.add(session)
    }

    fun unregister(userId: UUID, session: DefaultWebSocketServerSession) {
        sessions[userId]?.remove(session)
    }

    suspend fun sendToUser(userId: UUID, message: String) {
        val userSessions = sessions[userId] ?: return
        userSessions.forEach { session ->
            runCatching { session.send(Frame.Text(message)) }
        }
    }
}
