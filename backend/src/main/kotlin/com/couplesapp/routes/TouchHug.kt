package com.couplesapp.routes

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Zustand einer Umarmung aus Sicht einer Person. */
data class HugSnapshot(
    /** none | sent (ich habe eingeladen) | invited (der Partner hat eingeladen) | holding (nur ich halte) | both | done */
    val state: String,
    val meHolding: Boolean = false,
    val partnerHolding: Boolean = false,
    /** wie lange beide schon gleichzeitig halten (ms), nur bei "both" */
    val bothMs: Long = 0,
    val expiresInSec: Long = 0,
    /** der Partner ist gerade auf dem Umarmungs-Bildschirm (hält oder hat sich in den letzten Sekunden dort gemeldet) */
    val partnerHere: Boolean = false
) {
    companion object { val NONE = HugSnapshot("none") }
}

/**
 * Kurzlebige Umarmungs-Sitzungen im Speicher (eine je Paar). Eine Einladung bleibt [TTL_MS] offen. Gehalten wird per
 * Herzschlag (die App meldet jede Sekunde „ich halte“); nur wer in den letzten [FRESH_MS] gemeldet hat, hält noch.
 * Halten beide [NEEDED_MS] am Stück gleichzeitig, ist die Umarmung geschafft und die Sitzung endet.
 */
class HugStore(private val clock: () -> Long = System::currentTimeMillis) {
    companion object {
        const val TTL_MS = 30 * 60_000L
        const val FRESH_MS = 2_500L
        const val NEEDED_MS = 3_000L
        /** Wer auf dem Umarmungs-Bildschirm ist, meldet sich alle paar Sekunden („here“); danach gilt er noch so lange als da. */
        const val HERE_MS = 12_000L
        /** Erinnerungen an den wartenden Partner: höchstens alle [WAIT_GAP_MS], insgesamt höchstens [WAIT_MAX] je Einladung. */
        const val WAIT_GAP_MS = 45_000L
        const val WAIT_MAX = 3
    }

    private class Session(val from: UUID, val createdAt: Long) {
        val holdAt = HashMap<UUID, Long>()
        val hereAt = HashMap<UUID, Long>()
        var bothSince: Long? = null
        var done = false
        var lastWaitPush = createdAt
        var waitPushes = 0
    }

    private val sessions = ConcurrentHashMap<UUID, Session>()

    private fun live(coupleId: UUID): Session? {
        val s = sessions[coupleId] ?: return null
        if (clock() - s.createdAt > TTL_MS) { sessions.remove(coupleId); return null }
        return s
    }

    /** Legt eine Einladung an. False, wenn schon eine offen ist (von mir oder vom Partner). */
    @Synchronized fun invite(coupleId: UUID, from: UUID): Boolean {
        if (live(coupleId) != null) return false
        sessions[coupleId] = Session(from, clock())
        return true
    }

    /** Die Person ist auf dem Umarmungs-Bildschirm (auch ohne zu halten). */
    @Synchronized fun here(coupleId: UUID, user: UUID, partner: UUID): HugSnapshot {
        val s = live(coupleId) ?: return HugSnapshot.NONE
        val now = clock()
        s.hereAt[user] = now
        return view(s, user, partner, now)
    }

    /**
     * Ob jetzt eine Erinnerung an [partner] fällig ist, weil [user] hält und wartet, der Partner aber nicht auf dem Bildschirm ist.
     * Zählt selbst mit (Abstand und Höchstzahl), ruft man also nur einmal je Anlass auf.
     */
    @Synchronized fun waitDue(coupleId: UUID, user: UUID, partner: UUID): Boolean {
        val s = live(coupleId) ?: return false
        val now = clock()
        if (!fresh(s, user, now) || isHere(s, partner, now)) return false
        if (s.waitPushes >= WAIT_MAX || now - s.lastWaitPush < WAIT_GAP_MS) return false
        s.waitPushes++; s.lastWaitPush = now
        return true
    }

    @Synchronized fun hold(coupleId: UUID, user: UUID, partner: UUID): HugSnapshot {
        val s = live(coupleId) ?: return HugSnapshot.NONE
        val now = clock()
        s.holdAt[user] = now
        s.hereAt[user] = now
        evaluate(s, user, partner, now)
        if (s.done) { sessions.remove(coupleId); return HugSnapshot("done", true, true) }
        return view(s, user, partner, now)
    }

    @Synchronized fun release(coupleId: UUID, user: UUID, partner: UUID): HugSnapshot {
        val s = live(coupleId) ?: return HugSnapshot.NONE
        s.holdAt.remove(user); s.bothSince = null
        return view(s, user, partner, clock())
    }

    /** Die Person hat die Verbindung beendet: weder „hier“ noch „hält“. */
    @Synchronized fun leave(coupleId: UUID, user: UUID, partner: UUID): HugSnapshot {
        val s = live(coupleId) ?: return HugSnapshot.NONE
        s.holdAt.remove(user); s.hereAt.remove(user); s.bothSince = null
        return view(s, user, partner, clock())
    }

    @Synchronized fun snapshot(coupleId: UUID, viewer: UUID, partner: UUID): HugSnapshot {
        val s = live(coupleId) ?: return HugSnapshot.NONE
        val now = clock()
        evaluate(s, viewer, partner, now)
        return view(s, viewer, partner, now)
    }

    /** Bricht die Einladung ab (z. B. beim Trennen des Paars). */
    @Synchronized fun clear(coupleId: UUID) { sessions.remove(coupleId) }

    private fun fresh(s: Session, id: UUID, now: Long) = s.holdAt[id]?.let { now - it <= FRESH_MS } == true

    private fun isHere(s: Session, id: UUID, now: Long) = fresh(s, id, now) || s.hereAt[id]?.let { now - it <= HERE_MS } == true

    private fun evaluate(s: Session, a: UUID, b: UUID, now: Long) {
        if (fresh(s, a, now) && fresh(s, b, now)) {
            val since = s.bothSince ?: now.also { s.bothSince = it }
            if (now - since >= NEEDED_MS) s.done = true
        } else s.bothSince = null
    }

    private fun view(s: Session, me: UUID, partner: UUID, now: Long): HugSnapshot {
        val mine = fresh(s, me, now); val theirs = fresh(s, partner, now)
        val left = ((s.createdAt + TTL_MS - now) / 1000).coerceAtLeast(0)
        val state = when {
            mine && theirs -> "both"
            mine -> "holding"
            s.from == me -> "sent"
            else -> "invited"
        }
        return HugSnapshot(state, mine, theirs, if (state == "both") now - (s.bothSince ?: now) else 0, left, partnerHere = isHere(s, partner, now))
    }
}
