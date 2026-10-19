package com.couplesapp

import com.couplesapp.routes.DailyOwn
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DailyOwnTest {
    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()
    private fun open(author: UUID, minutes: Long) = DailyOwn.Open(UUID.randomUUID(), author, Instant.parse("2026-10-19T10:00:00Z").plusSeconds(minutes * 60))

    @Test fun `ohne wartende Frage kommt keine eigene`() {
        assertNull(DailyOwn.pick(emptyList(), previousWasOwn = false))
    }

    @Test fun `die am längsten wartende Frage ist zuerst dran, egal von wem`() {
        val old = open(b, 0); val newer = open(a, 5); val newest = open(a, 9)
        assertEquals(old.id, DailyOwn.pick(listOf(newest, old, newer), previousWasOwn = false)?.id)
    }

    @Test fun `nie an zwei Tagen hintereinander eine eigene Frage`() {
        assertNull(DailyOwn.pick(listOf(open(a, 0)), previousWasOwn = true))
    }

    @Test fun `bei gleicher Zeit entscheidet die Kennung stabil`() {
        val t = Instant.parse("2026-10-19T10:00:00Z")
        val x = DailyOwn.Open(UUID.fromString("00000000-0000-0000-0000-000000000002"), a, t)
        val y = DailyOwn.Open(UUID.fromString("00000000-0000-0000-0000-000000000001"), b, t)
        assertEquals(y.id, DailyOwn.pick(listOf(x, y), false)?.id)
        assertEquals(y.id, DailyOwn.pick(listOf(y, x), false)?.id)
    }

    @Test fun `Grenzen`() {
        assertEquals(200, DailyOwn.MAX_TEXT)
        assertEquals(5, DailyOwn.MAX_OPEN_PER_AUTHOR)
    }
}
