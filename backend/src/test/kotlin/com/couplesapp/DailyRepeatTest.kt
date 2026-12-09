package com.couplesapp

import com.couplesapp.routes.DailyRepeat
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyRepeatTest {
    private val today = LocalDate.parse("2026-12-09")
    private fun past(daysAgo: Long, key: String, both: Boolean = true, own: Boolean = false, repeatOf: UUID? = null) =
        DailyRepeat.Past(UUID.randomUUID(), today.minusDays(daysAgo), key, both, own, repeatOf)

    @Test fun `ohne frühere Wiederholung ist eine fällig`() {
        assertTrue(DailyRepeat.due(today, emptyList()))
    }

    @Test fun `höchstens etwa einmal im Monat`() {
        val first = past(300, "q1")
        val rep = past(29, "q1", repeatOf = first.id)
        assertFalse(DailyRepeat.due(today, listOf(first, rep)))
        val older = past(30, "q1", repeatOf = first.id)
        assertTrue(DailyRepeat.due(today, listOf(first, older)))
    }

    @Test fun `nur Fragen von vor sechs bis zwölf Monaten, die beide beantwortet haben`() {
        val tooNew = past(181, "q1")
        val tooOld = past(366, "q2")
        val one = past(200, "q3", both = false)
        assertNull(DailyRepeat.pick(today, listOf(tooNew, tooOld, one)))
        val ok = past(182, "q4")
        assertEquals(ok.id, DailyRepeat.pick(today, listOf(tooNew, tooOld, one, ok))?.id)
    }

    @Test fun `die älteste passende kommt zuerst, so nah an einem Jahr wie möglich`() {
        val a = past(200, "q1"); val b = past(365, "q2"); val c = past(250, "q3")
        assertEquals(b.id, DailyRepeat.pick(today, listOf(a, b, c))?.id)
    }

    @Test fun `eigene Fragen und Wiederholungen kommen nicht zurück`() {
        val own = past(300, "own", own = true)
        val origin = past(400, "q1")
        // Die Wiederholung liegt lange zurück (also ist wieder eine fällig), sie selbst darf aber nicht noch einmal kommen
        val rep = past(300, "q1", repeatOf = origin.id)
        assertTrue(DailyRepeat.due(today, listOf(own, origin, rep)))
        assertNull(DailyRepeat.pick(today, listOf(own, origin, rep)))
    }

    @Test fun `jede Frage höchstens einmal wiederholt`() {
        val origin = past(300, "q1")
        val rep = past(100, "q1", repeatOf = origin.id)
        assertNull(DailyRepeat.pick(today, listOf(origin, rep)))
    }

    @Test fun `kam die Frage später noch einmal aus dem Pool, kommt sie nicht zurück`() {
        val first = past(300, "q1")
        val again = past(50, "q1")
        assertNull(DailyRepeat.pick(today, listOf(first, again)))
    }

    @Test fun `ist keine Wiederholung fällig, kommt keine`() {
        val origin = past(300, "q1")
        val candidate = past(250, "q2")
        val recent = past(10, "q1", repeatOf = origin.id)
        assertNull(DailyRepeat.pick(today, listOf(origin, candidate, recent)))
    }
}
