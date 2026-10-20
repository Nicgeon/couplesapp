package com.couplesapp.ws

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import kotlinx.coroutines.cancel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

private const val MAX_SOCKETS_PER_USER = 4

/** Live-Meldungen für Minispiele: nur „bei diesem Spiel hat sich etwas geändert“ (Kennung und Zustand), nie Spielinhalte. Die App holt den Stand dann selbst. */
object GameSocketRegistry {
    private val sessions = ConcurrentHashMap<UUID, MutableSet<DefaultWebSocketServerSession>>()

    fun register(userId: UUID, session: DefaultWebSocketServerSession) {
        val set = sessions.getOrPut(userId) { CopyOnWriteArraySet() }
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
        sessions[userId]?.forEach { runCatching { it.send(Frame.Text(message)) } }
    }
}
