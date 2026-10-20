package com.couplesapp

import com.couplesapp.routes.MomentDto
import com.couplesapp.routes.MomentsMath
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MomentsMathTest {
    private fun days(start: String, n: Int) = (0 until n).map { LocalDate.parse(start).plusDays(it.toLong()) }.toSet()

    @Test fun `Meilensteine einer ununterbrochenen Serie am Tag, an dem sie erreicht werden`() {
        val joint = days("2026-01-01", 120)
        val got = MomentsMath.streakMilestones(joint)
        assertEquals(listOf(7, 14, 30, 50, 100), got.map { it.second })
        assertEquals(LocalDate.parse("2026-01-07"), got.first().first)
        assertEquals(LocalDate.parse("2026-04-10"), got.last().first) // 100. Tag
    }

    @Test fun `ausgefallene Tage bis zum Zerfall unterbrechen die Serie nicht und zaehlen nicht mit`() {
        // 5 gemeinsame Tage, zwei Tage Pause (welkt), 2 weitere: Serie 7 am letzten Tag
        val joint = days("2026-01-01", 5) + days("2026-01-08", 2)
        assertEquals(listOf(LocalDate.parse("2026-01-09") to 7), MomentsMath.streakMilestones(joint))
    }

    @Test fun `eine Pause von drei Tagen und mehr zerbricht die Serie, die neue zaehlt von vorn`() {
        val joint = days("2026-01-01", 6) + days("2026-01-10", 6) // Lücke: 4 Tage (Jan 7 bis 9)
        assertTrue(MomentsMath.streakMilestones(joint).isEmpty())
        val longer = days("2026-01-01", 6) + days("2026-01-10", 7)
        assertEquals(listOf(LocalDate.parse("2026-01-16") to 7), MomentsMath.streakMilestones(longer))
    }

    @Test fun `ohne gemeinsame Tage keine Meilensteine`() {
        assertTrue(MomentsMath.streakMilestones(emptySet()).isEmpty())
        assertTrue(MomentsMath.streakMilestones(days("2026-01-01", 6)).isEmpty())
    }

    @Test fun `Jahrestage bis heute, ab dem ersten`() {
        val a = MomentsMath.anniversaries(LocalDate.parse("2023-10-14"), LocalDate.parse("2026-10-19"))
        assertEquals(listOf(LocalDate.parse("2024-10-14") to 1, LocalDate.parse("2025-10-14") to 2, LocalDate.parse("2026-10-14") to 3), a)
        // Der Jahrestag dieses Jahres liegt noch vor uns
        assertEquals(2, MomentsMath.anniversaries(LocalDate.parse("2023-12-24"), LocalDate.parse("2026-10-19")).size)
        // 29. Februar fällt in Jahren ohne Schalttag auf den 28.
        assertEquals(LocalDate.parse("2025-02-28"), MomentsMath.anniversaries(LocalDate.parse("2024-02-29"), LocalDate.parse("2025-06-01")).single().first)
        assertTrue(MomentsMath.anniversaries(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-10-19")).isEmpty())
    }

    private fun m(day: String, kind: String = "daily", n: Int = 0) = MomentDto(kind = kind, day = day, n = n)

    @Test fun `Seiten enden an Tagesgrenzen und zeigen auf aeltere`() {
        val all = listOf(m("2026-10-19"), m("2026-10-19", "milestone", 7), m("2026-10-18"), m("2026-10-17"), m("2026-10-17", "pet"), m("2026-10-16"))
        val (first, more) = MomentsMath.page(all, null, 2)
        assertEquals(listOf("2026-10-19", "2026-10-19"), first.map { it.day })
        assertTrue(more)
        // Ein Tag wird nie zerschnitten: limit 3 nimmt den ganzen 17.
        val (second, more2) = MomentsMath.page(all, LocalDate.parse("2026-10-19"), 2)
        assertEquals(listOf("2026-10-18", "2026-10-17", "2026-10-17"), second.map { it.day })
        assertTrue(more2)
        val (last, more3) = MomentsMath.page(all, LocalDate.parse("2026-10-17"), 5)
        assertEquals(listOf("2026-10-16"), last.map { it.day })
        assertFalse(more3)
    }

    @Test fun `neueste zuerst, am selben Tag Frage vor Meilenstein vor Haustier`() {
        val all = listOf(m("2026-10-01", "pet"), m("2026-10-01", "milestone", 30), m("2026-10-01"), m("2026-10-02"))
        assertEquals(listOf("daily", "daily", "milestone", "pet"), MomentsMath.page(all, null, 10).first.map { it.kind })
        // Gespielte Partien kommen am Tag nach den Haustier-Ereignissen
        val withGame = all + m("2026-10-01", "game")
        assertEquals(listOf("daily", "milestone", "pet", "game"), MomentsMath.page(withGame, null, 10).first.filter { it.day == "2026-10-01" }.map { it.kind })
        assertEquals("2026-10-02", MomentsMath.page(all, null, 10).first.first().day)
    }
}
