package com.couplesapp

import com.couplesapp.routes.AdventureCatalog
import com.couplesapp.routes.AdventureMath
import com.couplesapp.routes.AdventureMath.Act
import com.couplesapp.routes.weekOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdventureMathTest {
    private val couple = UUID.fromString("7d1b5c1e-3f7a-4f3b-9d8e-2a1b3c4d5e6f")

    @Test fun `Katalog - Kennungen eindeutig, Arten bekannt, beide Sprachen, Laengen`() {
        val cards = AdventureCatalog.CARDS
        assertEquals(cards.size, cards.map { it.key }.toSet().size)
        assertTrue(cards.size >= 72)
        AdventureMath.CATEGORIES.forEach { c -> assertTrue(cards.count { it.category == c } >= 12, c) }
        cards.forEach { c ->
            assertTrue(c.category in AdventureMath.CATEGORIES && c.duration in AdventureMath.DURATIONS && c.cost in AdventureMath.COSTS, c.key)
            assertTrue(c.key.length <= 16, c.key)
            listOf(c.de, c.en).forEach { t ->
                assertTrue(t.title.isNotBlank() && t.line.isNotBlank(), c.key)
                // Titel passen in einen Countdown (60) und in die Zeile der Karte
                assertTrue(t.title.length <= 40, "${c.key}: ${t.title}")
                assertTrue(t.line.length <= 160, "${c.key}: ${t.line}")
            }
            assertTrue(c.de.title != c.en.title || c.de.title == "Geocaching", "${c.key} nicht übersetzt")
        }
        // Englische Texte ohne deutsche Umlaute (eine vergessene Übersetzung fiele sonst nicht auf)
        cards.forEach { c -> assertFalse(Regex("[äöüÄÖÜß]").containsMatchIn(c.en.title + c.en.line), c.key) }
    }

    @Test fun `Zeitraeume von zwei Wochen ab einem Montag`() {
        assertEquals(DayOfWeek.MONDAY, AdventureMath.ANCHOR.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 7), AdventureMath.cycleStart(LocalDate.of(2026, 12, 7)))
        assertEquals(LocalDate.of(2026, 12, 7), AdventureMath.cycleStart(LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2026, 12, 21), AdventureMath.cycleStart(LocalDate.of(2026, 12, 21)))
        assertEquals(LocalDate.of(2026, 12, 21), AdventureMath.nextCycle(LocalDate.of(2026, 12, 13)))
        // auch vor dem Anker (falls die Uhr eines Servers zurückliegt)
        assertEquals(LocalDate.of(2025, 12, 22), AdventureMath.cycleStart(LocalDate.of(2026, 1, 1)))
        var d = LocalDate.of(2026, 1, 1)
        repeat(120) {
            val s = AdventureMath.cycleStart(d)
            assertEquals(DayOfWeek.MONDAY, s.dayOfWeek)
            assertTrue(!s.isAfter(d) && s.plusDays(14).isAfter(d))
            d = d.plusDays(3)
        }
    }

    @Test fun `Stapel - fuer beide gleich, je Zeitraum anders`() {
        val keys = AdventureCatalog.CARDS.map { it.key }
        val a = AdventureMath.shuffled(keys, couple, LocalDate.of(2026, 12, 7))
        assertEquals(a, AdventureMath.shuffled(keys, couple, LocalDate.of(2026, 12, 7)))
        assertTrue(a != AdventureMath.shuffled(keys, couple, LocalDate.of(2026, 12, 21)))
        assertEquals(keys.toSet(), a.toSet())
    }

    @Test fun `Karten ziehen - nie Erlebtes oder Laufendes, zuerst Neues`() {
        val order = listOf("a", "b", "c", "d", "e", "f")
        assertEquals(listOf("a", "b", "c"), AdventureMath.pickHand(order, emptySet(), emptySet(), emptySet()))
        assertEquals(listOf("c", "e", "f"), AdventureMath.pickHand(order, lived = setOf("a"), active = setOf("b", "d"), shown = emptySet()))
        // Schon gezeigte kommen erst, wenn das Neue nicht reicht
        assertEquals(listOf("d", "e", "a"), AdventureMath.pickHand(order, emptySet(), emptySet(), shown = setOf("a", "b", "c", "f")))
        // Alles erlebt: dann eben Erlebtes, aber nichts Laufendes
        assertEquals(listOf("b", "c", "d"), AdventureMath.pickHand(order, lived = order.toSet(), active = setOf("a"), shown = emptySet()))
    }

    @Test fun `Schritte und Doch nicht`() {
        assertTrue(AdventureMath.allowed("saved", Act.PROPOSE))
        assertFalse(AdventureMath.allowed("accepted", Act.PROPOSE))
        assertTrue(AdventureMath.allowed("proposed", Act.ACCEPT, proposedByMe = false))
        assertFalse(AdventureMath.allowed("proposed", Act.ACCEPT, proposedByMe = true))
        assertTrue(AdventureMath.allowed("accepted", Act.PLAN) && !AdventureMath.allowed("saved", Act.PLAN))
        assertTrue(AdventureMath.allowed("accepted", Act.LIVED) && AdventureMath.allowed("lived", Act.LIVED) && !AdventureMath.allowed("proposed", Act.LIVED))
        assertTrue(AdventureMath.allowed("lived", Act.REOPEN) && !AdventureMath.allowed("lived", Act.DROP))
        assertFalse(AdventureMath.allowed("lived", Act.EDIT))
        // Katalog-Karten gehen zurück in den Stapel, eigene werden wieder gemerkt, gemerkte eigene fallen weg
        assertNull(AdventureMath.afterDrop(fromCatalog = true, status = "accepted"))
        assertEquals("saved", AdventureMath.afterDrop(fromCatalog = false, status = "proposed"))
        assertNull(AdventureMath.afterDrop(fromCatalog = false, status = "saved"))
    }

    @Test fun `Stempel je Art und Woche im Sparschwein`() {
        assertEquals(mapOf("learn" to 0, "outdoor" to 2, "cook" to 1, "culture" to 0, "thrill" to 0, "home" to 0), AdventureMath.stamps(listOf("outdoor", "cook", "outdoor")))
        val week = weekOf(listOf("adventure:x" to 10, "adventure:x" to 10, "streak:2026-12-07" to 5))
        assertEquals(1, week.adventures)
        assertEquals(25, week.points)
    }
}
