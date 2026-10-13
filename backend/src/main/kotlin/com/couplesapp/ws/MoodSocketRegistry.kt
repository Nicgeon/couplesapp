package com.couplesapp.ws

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import java.util.UUID
import kotlinx.coroutines.cancel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

private const val MAX_SOCKETS_PER_USER = 6

object MoodSocketRegistry {
    private val sessions = ConcurrentHashMap<UUID, MutableSet<DefaultWebSocketServerSession>>()

    fun register(userId: UUID, session: DefaultWebSocketServerSession) {
        val set = sessions.getOrPut(userId) { CopyOnWriteArraySet() }
        // Höchstens ein paar gleichzeitige Verbindungen je Konto (mehrere Geräte); die ältesten werden geschlossen
        while (set.size >= MAX_SOCKETS_PER_USER) {
            val oldest = set.firstOrNull() ?: break
            set.remove(oldest)
            runCatching { oldest.cancel() }
        }
        set.add(session)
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
