package com.couplesapp

import com.couplesapp.routes.ReviewMath
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewMathTest {
    @Test
    fun `Woche beginnt am Montag und hat ISO-Nummer`() {
        assertEquals(LocalDate.of(2026, 10, 5), ReviewMath.weekStartOf(LocalDate.of(2026, 10, 11)))
        assertEquals(LocalDate.of(2026, 10, 5), ReviewMath.weekStartOf(LocalDate.of(2026, 10, 5)))
        assertEquals(LocalDate.of(2026, 10, 12), ReviewMath.weekStartOf(LocalDate.of(2026, 10, 13)))
        assertEquals(41, ReviewMath.weekNumber(LocalDate.of(2026, 10, 5)))
    }

    @Test
    fun `Wochenzaehlung beginnt mit der Woche der Verbindung`() {
        val paired = LocalDate.of(2026, 9, 28)
        assertEquals(1, ReviewMath.weekIndex(paired, LocalDate.of(2026, 9, 28)))
        assertEquals(2, ReviewMath.weekIndex(paired, LocalDate.of(2026, 10, 5)))
        assertEquals(3, ReviewMath.weekIndex(paired, LocalDate.of(2026, 10, 12)))
        assertEquals(1, ReviewMath.weekIndex(paired, LocalDate.of(2026, 9, 21)))
    }

    @Test
    fun `Pflanze welkt nur kurz nach einem gemeinsamen Tag`() {
        val joint = setOf(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 6))
        val today = LocalDate.of(2026, 10, 12)
        assertEquals(0, ReviewMath.wiltLevel(LocalDate.of(2026, 10, 6), joint, today)) // gemeinsam
        assertEquals(1, ReviewMath.wiltLevel(LocalDate.of(2026, 10, 7), joint, today))
        assertEquals(1, ReviewMath.wiltLevel(LocalDate.of(2026, 10, 8), joint, today))
        assertEquals(0, ReviewMath.wiltLevel(LocalDate.of(2026, 10, 9), joint, today)) // zerfallen, nichts mehr zu welken
        assertEquals(0, ReviewMath.wiltLevel(LocalDate.of(2026, 10, 13), joint, today)) // Zukunft
    }

    @Test
    fun `Antwort der Woche ist die laengste Zusammenstellung, bei Gleichstand der fruehere Tag`() {
        val d1 = LocalDate.of(2026, 10, 5)
        val d2 = LocalDate.of(2026, 10, 6)
        val d3 = LocalDate.of(2026, 10, 7)
        val pick = ReviewMath.pickHighlight(listOf(Triple(d1, "kurz", "auch"), Triple(d2, "eine lange Antwort", "und noch eine"), Triple(d3, "eine lange Antwort", "und noch eine")))
        assertEquals(d2, pick?.first)
        assertNull(ReviewMath.pickHighlight(listOf(Triple(d1, "", "x"), Triple(d2, "  ", "y"))))
        assertNull(ReviewMath.pickHighlight(emptyList()))
    }

    @Test
    fun `stabile Auswahl liefert immer dasselbe und bleibt in der Liste`() {
        val items = (1..10).toList()
        val a = ReviewMath.pickStable(items, "paar|2026-10-05")
        assertEquals(a, ReviewMath.pickStable(items, "paar|2026-10-05"))
        assertTrue(a in items)
        assertNull(ReviewMath.pickStable(emptyList<Int>(), "x"))
    }
}
