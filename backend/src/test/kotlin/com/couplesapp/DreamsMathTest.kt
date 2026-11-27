package com.couplesapp

import com.couplesapp.routes.DreamsMath
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DreamsMathTest {
    private val today = LocalDate.of(2026, 11, 27)

    @Test fun `Jahresgespraech nur im Fenster um den Jahrestag und erst ab dem ersten`() {
        val anniversary = LocalDate.of(2023, 12, 1)
        // vier Tage vorher: offen, für das dritte Jahr
        assertEquals(LocalDate.of(2026, 12, 1) to 3, DreamsMath.talkOccurrence(anniversary, today))
        // acht Tage vorher: noch zu
        assertNull(DreamsMath.talkOccurrence(anniversary, LocalDate.of(2026, 11, 23)))
        // 14 Tage danach offen, 15 Tage danach zu
        assertEquals(3, DreamsMath.talkOccurrence(anniversary, LocalDate.of(2026, 12, 15))?.second)
        assertNull(DreamsMath.talkOccurrence(anniversary, LocalDate.of(2026, 12, 16)))
        // im ersten Jahr gibt es noch keins
        assertNull(DreamsMath.talkOccurrence(LocalDate.of(2026, 11, 20), today))
    }

    @Test fun `Jahreswechsel und Schalttag`() {
        // Jahrestag am 3. Januar: Ende Dezember ist das Fenster des kommenden Jahres offen
        assertEquals(LocalDate.of(2027, 1, 3) to 2, DreamsMath.talkOccurrence(LocalDate.of(2025, 1, 3), LocalDate.of(2026, 12, 30)))
        // Jahrestag am 28. Dezember: Anfang Januar noch das des Vorjahres
        assertEquals(LocalDate.of(2025, 12, 28) to 1, DreamsMath.talkOccurrence(LocalDate.of(2024, 12, 28), LocalDate.of(2026, 1, 5)))
        // 29. Februar zählt in Jahren ohne Schalttag am 28. Februar
        assertEquals(LocalDate.of(2026, 2, 28), DreamsMath.talkOccurrence(LocalDate.of(2024, 2, 29), LocalDate.of(2026, 2, 27))?.first)
    }

    @Test fun `Rueckblick ueber das Jahr bis zum Jahrestag`() {
        val occ = LocalDate.of(2026, 12, 1)
        assertEquals(LocalDate.of(2025, 12, 1)..today, DreamsMath.talkSpan(occ, today))
        assertEquals(LocalDate.of(2025, 12, 1)..occ, DreamsMath.talkSpan(occ, LocalDate.of(2026, 12, 10)))
    }

    @Test fun `Termine und erlebte Tage`() {
        assertTrue(DreamsMath.planDateOk(today, today))
        assertFalse(DreamsMath.planDateOk(today.minusDays(1), today))
        assertFalse(DreamsMath.planDateOk(LocalDate.of(2101, 1, 1), today))
        assertTrue(DreamsMath.livedDateOk(today, today))
        assertFalse(DreamsMath.livedDateOk(today.plusDays(1), today))
        assertFalse(DreamsMath.livedDateOk(LocalDate.of(1999, 12, 31), today))
    }

    @Test fun `Plan ohne Countdown gilt wieder als Traum`() {
        assertEquals("dream", DreamsMath.effectiveStatus("plan", countdownExists = false))
        assertEquals("plan", DreamsMath.effectiveStatus("plan", countdownExists = true))
        assertEquals("lived", DreamsMath.effectiveStatus("lived", countdownExists = false))
    }

    @Test fun `jede Art hat ein Symbol der Countdowns`() {
        val icons = setOf("heart", "ring", "plane", "gift", "cake", "home", "ticket", "star")
        assertTrue(DreamsMath.CATEGORIES.all { DreamsMath.countdownIcon(it) in icons })
        assertEquals("plane", DreamsMath.countdownIcon("travel"))
    }
}
