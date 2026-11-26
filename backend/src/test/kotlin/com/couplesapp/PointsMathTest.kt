package com.couplesapp

import com.couplesapp.routes.PointEntryDto
import com.couplesapp.routes.PointRules
import com.couplesapp.routes.PointsWeekDto
import com.couplesapp.routes.mergeHistory
import com.couplesapp.routes.weekOf
import com.couplesapp.routes.TextInput
import com.couplesapp.routes.cappedActivity
import com.couplesapp.routes.sanitizeText
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PointsMathTest {
    private val me = UUID.randomUUID()
    private val ben = UUID.randomUUID()
    private val now = Instant.parse("2026-10-19T12:00:00Z")

    @Test
    fun `Aktivitaetspunkte werden am Tag gedeckelt`() {
        assertEquals(5, cappedActivity(5, 0))
        assertEquals(5, cappedActivity(5, 15))
        assertEquals(3, cappedActivity(5, 17))
        assertEquals(0, cappedActivity(5, 20))
        assertEquals(0, cappedActivity(5, 99))
    }

    @Test
    fun `Text wird bereinigt und begrenzt`() {
        assertEquals(TextInput.Ok("Danke fürs Kochen"), sanitizeText("  Danke \n fürs\tKochen ", 60))
        assertEquals(TextInput.Empty, sanitizeText("  ", 60))
        assertEquals(TextInput.Empty, sanitizeText(null, 60))
        assertEquals(TextInput.TooLong, sanitizeText("x".repeat(61), 60))
        assertEquals(TextInput.Ok("💜".repeat(40)), sanitizeText("💜".repeat(40), 40))
        assertEquals(TextInput.Ok("ab"), sanitizeText("a\u0000b", 40))
    }

    @Test
    fun `Regeln sind stimmig - nur gemeinsames Tun bringt Punkte`() {
        assertTrue(PointRules.ITEMS.values.all { it in 5..500 })
        // Ein gemeinsamer Tag, alle Fragen, ein Quiz und zwei Partien passen je Person unter den Tagesdeckel
        assertTrue(PointRules.STREAK_DAY + PointRules.DAILY + PointRules.QUIZ + 2 * PointRules.GAME <= PointRules.ACTIVITY_CAP_PER_DAY)
        assertTrue(PointRules.WISHES_OPEN_MAX in 5..50)
    }

    private fun entry(kind: String, amount: Int, ref: String?, byPartner: Boolean = false, id: String = UUID.randomUUID().toString()) =
        PointEntryDto(id, kind, amount, "", false, byPartner, ref, false, now.toString())

    @Test
    fun `Verlauf - dieselbe Ursache beider wird eine Zeile, Kaeufe bleiben einzeln`() {
        val day1 = entry("activity", 5, "streak:2026-10-19", byPartner = true, id = "a")
        val day2 = entry("activity", 5, "streak:2026-10-19", id = "b")
        val q1 = entry("activity", 3, "daily:2026-10-19")
        val q2 = entry("activity", 3, "daily:2026-10-19", byPartner = true)
        val buy = entry("purchase", -40, "item:lights", byPartner = true)
        val buy2 = entry("purchase", -20, "item:cactus")
        val merged = mergeHistory(listOf(day1, buy, day2, q1, q2, buy2))
        assertEquals(listOf(10, -40, 6, -20), merged.map { it.amount })
        assertEquals("a", merged[0].id)
        assertEquals(false, merged[0].byPartner) // gemeinsam, nicht „von Ben“
        assertEquals(true, merged[1].byPartner)  // Ben hat gekauft
        assertEquals(emptyList<PointEntryDto>(), mergeHistory(emptyList()))
    }

    @Test
    fun `Woche - Tage und Partien zaehlen einmal, Antworten und Quizze je Buchung`() {
        val week = weekOf(
            listOf(
                "streak:2026-10-19" to 5, "streak:2026-10-19" to 5, "streak:2026-10-20" to 5, "streak:2026-10-20" to 5,
                "daily:2026-10-19" to 3, "daily:2026-10-19" to 3, "quiz:pack1" to 5, "game:g1" to 3, "game:g1" to 3, null to 2
            )
        )
        assertEquals(PointsWeekDto(points = 39, days = 2, daily = 2, quiz = 1, games = 1), week)
        assertEquals(PointsWeekDto(), weekOf(emptyList()))
    }
}
