package com.couplesapp.ws

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import kotlinx.coroutines.cancel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Die offenen Live-Verbindungen (Websockets) eines Features, je Person höchstens [maxPerUser] (mehrere Geräte; die ältesten werden geschlossen).
 * Eine Verbindung wird nur beim Aufbau geprüft: Damit ein Abmelden, ein widerrufenes Gerät, ein Passwort-Reset oder eine Kontolöschung sie nicht
 * weiterlaufen lässt, merkt sich die Verbindung ihre Sitzung ([register]) und [closeSessions] schließt sie.
 * Inhalt der Meldungen ist je Feature nur „es hat sich etwas geändert“ oder ein kleiner Zustand, nie freier Text.
 */
open class SocketRegistry(private val maxPerUser: Int) {
    private class Entry(val session: DefaultWebSocketServerSession, val sessionId: UUID?)

    private val sessions = ConcurrentHashMap<UUID, MutableSet<Entry>>()

    init { all.add(this) }

    companion object {
        /** Alle Kanäle, damit sich die Verbindungen einer Sitzung auf einmal schließen lassen. */
        val all = CopyOnWriteArrayList<SocketRegistry>()

        /**
         * Schließt die Live-Verbindungen der Person: die der Sitzung [sessionId], oder (ohne Angabe) alle außer denen der Sitzung [except].
         * Verbindungen alter Tokens ohne Sitzung zählen als „nicht [except]“.
         */
        fun closeSessions(userId: UUID, sessionId: UUID? = null, except: UUID? = null) = all.forEach { it.closeFor(userId, sessionId, except) }
    }

    fun register(userId: UUID, session: DefaultWebSocketServerSession, sessionId: UUID? = null) {
        val set = sessions.getOrPut(userId) { CopyOnWriteArraySet() }
        while (set.size >= maxPerUser) {
            val oldest = set.firstOrNull() ?: break
            set.remove(oldest)
            runCatching { oldest.session.cancel() }
        }
        set.add(Entry(session, sessionId))
    }

    fun unregister(userId: UUID, session: DefaultWebSocketServerSession) {
        sessions[userId]?.removeIf { it.session === session }
    }

    fun isOnline(userId: UUID): Boolean = sessions[userId]?.isNotEmpty() == true

    suspend fun sendToUser(userId: UUID, message: String) {
        sessions[userId]?.forEach { entry -> runCatching { entry.session.send(Frame.Text(message)) } }
    }

    internal fun closeFor(userId: UUID, sessionId: UUID?, except: UUID?) {
        val set = sessions[userId] ?: return
        val gone = set.filter { e -> (sessionId == null || e.sessionId == sessionId) && (except == null || e.sessionId != except) }
        gone.forEach { e ->
            set.remove(e)
            runCatching { e.session.cancel() }
        }
    }
}
