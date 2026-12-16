package com.couplesapp

import com.couplesapp.routes.PhotoNoticeMath
import com.couplesapp.routes.PhotoNotices
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoNoticesTest {
    private val t0 = Instant.parse("2026-12-16T10:00:00Z")

    @Test
    fun `erste Runde geht nach der Bündelzeit raus`() {
        assertEquals(t0.plus(PhotoNoticeMath.BATCH), PhotoNoticeMath.sendAt(t0, null))
    }

    @Test
    fun `nach einer Meldung wartet die nächste die Pause ab`() {
        val last = t0.minusSeconds(60)
        assertEquals(last.plus(PhotoNoticeMath.GAP), PhotoNoticeMath.sendAt(t0, last))
        // lange her: nur die Bündelzeit
        assertEquals(t0.plus(PhotoNoticeMath.BATCH), PhotoNoticeMath.sendAt(t0, t0.minus(Duration.ofHours(2))))
    }

    private class Harness {
        var now = Instant.parse("2026-12-16T10:00:00Z")
        val queue = mutableListOf<Pair<Instant, () -> Unit>>()
        val sent = mutableListOf<Pair<UUID, Int>>()
        val notices = PhotoNotices(clock = { now }, schedule = { ms, block -> queue += now.plusMillis(ms) to block }, send = { from, n -> sent += from to n })

        /** Lässt die Uhr bis [until] laufen und führt fällige Aufgaben aus. */
        fun advance(until: Instant) {
            while (true) {
                val next = queue.filter { !it.first.isAfter(until) }.minByOrNull { it.first } ?: break
                queue.remove(next)
                now = next.first
                next.second()
            }
            now = until
        }
    }

    @Test
    fun `Fotos kurz nacheinander werden eine Meldung mit der Anzahl`() {
        val h = Harness()
        val ben = UUID.randomUUID()
        repeat(4) { h.notices.added(ben); h.now = h.now.plusSeconds(20) }
        assertEquals(1, h.queue.size)
        h.advance(h.now.plus(Duration.ofMinutes(3)))
        assertEquals(listOf(ben to 4), h.sent)
        assertEquals(0, h.notices.pending())
    }

    @Test
    fun `in der Pause gesammelte Fotos kommen nach 30 Minuten in einer Meldung`() {
        val h = Harness()
        val ben = UUID.randomUUID()
        val start = h.now
        h.notices.added(ben)
        h.advance(start.plus(Duration.ofMinutes(3)))
        assertEquals(listOf(ben to 1), h.sent)
        val firstSent = start.plus(PhotoNoticeMath.BATCH)
        h.now = start.plus(Duration.ofMinutes(10)); h.notices.added(ben)
        h.now = start.plus(Duration.ofMinutes(20)); h.notices.added(ben)
        h.advance(firstSent.plus(PhotoNoticeMath.GAP).minusSeconds(1))
        assertEquals(1, h.sent.size)
        h.advance(firstSent.plus(PhotoNoticeMath.GAP))
        assertEquals(listOf(ben to 1, ben to 2), h.sent)
    }

    @Test
    fun `zwei Personen haben getrennte Runden`() {
        val h = Harness()
        val ben = UUID.randomUUID()
        val mia = UUID.randomUUID()
        h.notices.added(ben); h.notices.added(mia); h.notices.added(mia)
        h.advance(h.now.plus(Duration.ofMinutes(5)))
        assertEquals(setOf(ben to 1, mia to 2), h.sent.toSet())
    }
}
