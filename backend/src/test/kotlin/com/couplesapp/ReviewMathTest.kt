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

    private fun item(text: String, photo: Boolean, waited: Int, kind: String = "dates") = ReviewMath.DoneItem(text, kind, photo, waited)

    @Test
    fun `Hervorgehoben werden zuerst Punkte mit Foto, dann die laengsten Wartezeiten, hoechstens drei`() {
        val items = listOf(
            item("Kino", false, 90), item("Minigolf", true, 5), item("Picknick", false, 200), item("Sterne ansehen", true, 40),
            item("Brunch", false, 10), item("Tanzkurs", false, 90)
        )
        val picked = ReviewMath.pickListHighlights(items).map { it.text }
        assertEquals(listOf("Sterne ansehen", "Minigolf", "Picknick"), picked) // erst Fotos (länger gewartet zuerst), dann der am längsten wartende ohne Foto
        assertEquals(listOf("Picknick", "Kino", "Tanzkurs"), ReviewMath.pickListHighlights(items.filterNot { it.hasPhoto }).map { it.text }) // Gleichstand: nach Text
        assertTrue(ReviewMath.pickListHighlights(emptyList()).isEmpty())
        assertEquals(1, ReviewMath.pickListHighlights(items, max = 1).size)
    }

    @Test
    fun `Wartezeit eines Punktes in ganzen Tagen und nie negativ`() {
        val created = java.time.Instant.parse("2026-01-01T10:00:00Z")
        assertEquals(0, ReviewMath.waitedDays(created, created.plusSeconds(3600)))
        assertEquals(31, ReviewMath.waitedDays(created, created.plus(java.time.Duration.ofDays(31)).plusSeconds(100)))
        assertEquals(0, ReviewMath.waitedDays(created, created.minusSeconds(1000)))
    }

    @Test
    fun `Countdown in der Woche erreicht, einmalig und jaehrlich`() {
        val from = LocalDate.of(2026, 10, 5); val to = LocalDate.of(2026, 10, 11)
        assertEquals(LocalDate.of(2026, 10, 8), ReviewMath.occurrenceBetween(LocalDate.of(2026, 10, 8), false, from, to))
        assertNull(ReviewMath.occurrenceBetween(LocalDate.of(2026, 10, 12), false, from, to))
        // jährlich: Jahrestag am 9. Oktober, begonnen 2023
        assertEquals(LocalDate.of(2026, 10, 9), ReviewMath.occurrenceBetween(LocalDate.of(2023, 10, 9), true, from, to))
        assertNull(ReviewMath.occurrenceBetween(LocalDate.of(2023, 10, 12), true, from, to))
        // ein Termin, der erst im nächsten Jahr beginnt, hat sich in dieser Woche noch nicht gejährt
        assertNull(ReviewMath.occurrenceBetween(LocalDate.of(2027, 10, 9), true, from, to))
        // Jahreswechsel mitten in der Woche
        assertEquals(LocalDate.of(2027, 1, 1), ReviewMath.occurrenceBetween(LocalDate.of(2020, 1, 1), true, LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)))
        // 29. Februar fällt in Jahren ohne Schalttag auf den 28.
        assertEquals(LocalDate.of(2027, 2, 28), ReviewMath.occurrenceBetween(LocalDate.of(2024, 2, 29), true, LocalDate.of(2027, 2, 22), LocalDate.of(2027, 2, 28)))
    }

    @Test fun `Punkte der Woche aus Sicht einer Person`() {
        val me = java.util.UUID.randomUUID(); val partner = java.util.UUID.randomUUID()
        val rows = listOf(
            ReviewMath.PointRow(me, null, "activity", 5, false), ReviewMath.PointRow(me, null, "activity", 3, false), ReviewMath.PointRow(partner, null, "activity", 5, false),
            ReviewMath.PointRow(partner, me, "gift", 20, false), ReviewMath.PointRow(me, partner, "gift", 7, false),
            ReviewMath.PointRow(partner, me, "gift", 50, true), // zurückgesetzt: zählt nicht
            ReviewMath.PointRow(me, partner, "deduct", -10, false), ReviewMath.PointRow(me, null, "purchase", -40, false), ReviewMath.PointRow(me, partner, "amends", 15, false)
        )
        val p = ReviewMath.pointsOf(rows, me, purchases = 2)
        assertEquals(8, p.earned)       // nur meine Aktivitäten
        assertEquals(20, p.gave)        // ich habe geschenkt
        assertEquals(7, p.received)     // ich habe bekommen
        assertEquals(2, p.purchases)
        val q = ReviewMath.pointsOf(rows, partner, purchases = 2)
        assertEquals(5, q.earned); assertEquals(7, q.gave); assertEquals(20, q.received)
        assertEquals(com.couplesapp.routes.ReviewPoints(), ReviewMath.pointsOf(emptyList(), me, 0))
    }
}
