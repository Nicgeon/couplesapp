package com.couplesapp.ws

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import kotlinx.coroutines.cancel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

private const val MAX_SOCKETS_PER_USER = 4

/** Live-Meldungen für Berührungen (Kuss, Anstupsen, Gedanke, Umarmung). Inhalt ist nur Art und Zustand, nie Text. */
object TouchSocketRegistry {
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

    fun isOnline(userId: UUID): Boolean = sessions[userId]?.isNotEmpty() == true

    suspend fun sendToUser(userId: UUID, message: String) {
        sessions[userId]?.forEach { runCatching { it.send(Frame.Text(message)) } }
    }
}
