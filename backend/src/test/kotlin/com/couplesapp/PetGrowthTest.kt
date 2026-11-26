package com.couplesapp

import com.couplesapp.debug.DebugCli
import com.couplesapp.routes.PetGrowthMath
import com.couplesapp.routes.PetGrowthMath.Day
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PetGrowthTest {
    private val start = Day(0, PetGrowthMath.BASE_START)

    @Test fun `ein gepflegter Tag bringt Grundtempo plus 0,2 je Pflege, hoechstens 0,8`() {
        assertEquals(Day(120, 100), PetGrowthMath.advance(start, care = 1, away = false))
        assertEquals(Day(160, 100), PetGrowthMath.advance(start, care = 3, away = false))
        assertEquals(Day(180, 100), PetGrowthMath.advance(start, care = 4, away = false))
        assertEquals(Day(180, 100), PetGrowthMath.advance(start, care = 12, away = false))
    }

    @Test fun `ohne Pflege sinkt das Grundtempo bis 0,3 und steigt mit Pflege wieder`() {
        var d = start
        repeat(10) { d = PetGrowthMath.advance(d, care = 0, away = false) }
        assertEquals(30, d.base)
        val before = d.growth
        d = PetGrowthMath.advance(d, care = 0, away = false)
        assertEquals(30, d.growth - before) // nie unter 0,3
        d = PetGrowthMath.advance(d, care = 1, away = false)
        assertEquals(50, d.base)
        assertEquals(30 + 50 + 20, d.growth - before)
    }

    @Test fun `weggelaufen waechst nichts und das Tempo bleibt`() {
        val d = Day(500, 60)
        assertEquals(d, PetGrowthMath.advance(d, care = 3, away = true))
    }

    @Test fun `Phasen - Baby, Jungtier ab 14, Erwachsen ab 60, Alt ab 365`() {
        assertEquals(0, PetGrowthMath.phaseOf(0))
        assertEquals(0, PetGrowthMath.phaseOf(1_399))
        assertEquals(1, PetGrowthMath.phaseOf(1_400))
        assertEquals(2, PetGrowthMath.phaseOf(6_000))
        assertEquals(2, PetGrowthMath.phaseOf(36_499))
        assertEquals(3, PetGrowthMath.phaseOf(36_500))
        assertEquals(3, PetGrowthMath.phaseOf(1_000_000))
    }

    @Test fun `gut gepflegt - Jungtier nach etwa 10 Tagen, Erwachsen nach etwa 6 Wochen, Alt nach etwa 9 Monaten`() {
        fun daysUntil(phase: Int, care: Int): Int {
            var d = start; var days = 0
            while (PetGrowthMath.phaseOf(d.growth) < phase) { d = PetGrowthMath.advance(d, care, false); days++ }
            return days
        }
        assertTrue(daysUntil(1, care = 2) in 9..11, "Jungtier: ${daysUntil(1, 2)}")
        assertTrue(daysUntil(2, care = 2) in 40..45, "Erwachsen: ${daysUntil(2, 2)}")
        assertTrue(daysUntil(3, care = 2) in 255..275, "Alt: ${daysUntil(3, 2)}")
        // nie gepflegt: deutlich langsamer (0,3 am Tag)
        assertTrue(daysUntil(1, care = 0) > 30)
    }

    @Test fun `Tage nachrechnen und Alter`() {
        val from = LocalDate.of(2026, 1, 1)
        val careDays = setOf(from, from.plusDays(1))
        val d = PetGrowthMath.replay(start, from, from.plusDays(2), { if (it in careDays) 1 else 0 })
        assertEquals(120 + 120 + 80, d.growth)
        assertEquals(80, d.base)
        // leerer Zeitraum (bis vor dem Anfang): nichts passiert
        assertEquals(start, PetGrowthMath.replay(start, from, from.minusDays(1), { 1 }))
        assertEquals(0, PetGrowthMath.ageDays(from, from))
        assertEquals(31, PetGrowthMath.ageDays(from, LocalDate.of(2026, 2, 1)))
        assertEquals(0, PetGrowthMath.ageDays(from, from.minusDays(3)))
    }

    @Test fun `Debug - Phasen nach Namen`() {
        assertEquals(listOf(0, 1, 2, 3), listOf("baby", "young", "ADULT", "old").map { DebugCli.parsePhase(it) })
        assertFailsWith<IllegalArgumentException> { DebugCli.parsePhase("alt") }
    }
}
