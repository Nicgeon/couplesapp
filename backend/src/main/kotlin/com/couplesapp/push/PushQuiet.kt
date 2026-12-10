package com.couplesapp.push

import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Wer gerade „Zusammen offline“ ist (Roadmap Punkt 29): Solange die Zeit läuft, schickt der Server dieser Person keine Meldungen, außer denen
 * der Offline-Zeit selbst (Typ [OWN_TYPE]: früher beendet). Liegt nur im Speicher; nach einem Neustart füllt `resumeOfflineTimers` sie neu.
 */
object PushQuiet {
    const val OWN_TYPE = "offline"

    private data class Quiet(val coupleId: UUID, val until: Instant)
    private val quiet = ConcurrentHashMap<UUID, Quiet>()

    fun set(userId: UUID, coupleId: UUID, until: Instant) { quiet[userId] = Quiet(coupleId, until) }
    fun clear(userId: UUID) { quiet.remove(userId) }
    fun clearCouple(coupleId: UUID) { quiet.entries.removeIf { it.value.coupleId == coupleId } }

    /** Ob eine Meldung vom Typ [type] an [userId] jetzt ruht. */
    fun holds(userId: UUID, type: String, now: Instant = Instant.now()): Boolean {
        if (type == OWN_TYPE) return false
        val q = quiet[userId] ?: return false
        if (!q.until.isAfter(now)) { quiet.remove(userId, q); return false }
        return true
    }

    /** Für Tests. */
    internal fun clearAll() = quiet.clear()
}
