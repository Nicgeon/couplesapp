package com.couplesapp

import com.couplesapp.routes.MoodDayDto
import com.couplesapp.routes.MoodHistoryMath
import com.couplesapp.routes.MoodPoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoodHistoryMathTest {
    private val me = UUID.randomUUID()
    private val partner = UUID.randomUUID()
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 10, 20)
    private fun at(day: String, time: String = "12:00:00") = Instant.parse("${day}T$time" + "Z")
    private fun point(who: UUID, day: String, mood: String, time: String = "12:00:00") = MoodPoint(who, at(day, time), mood)

    @Test fun `Der Zeitraum hat immer die gewuenschte Laenge, aelteste Tage zuerst, ohne Luecken`() {
        val days = MoodHistoryMath.days(emptyList(), me, partner, today, 7, zone)
        assertEquals(7, days.size)
        assertEquals("2026-10-14", days.first().date)
        assertEquals("2026-10-20", days.last().date)
        assertEquals(days.map { it.date }.distinct(), days.map { it.date })
        assertEquals(true, days.all { it.mine == null && it.partner == null })
    }

    @Test fun `Je Tag zaehlt das letzte Gefuehl der Person`() {
        val points = listOf(
            point(me, "2026-10-19", "HAPPY", "08:00:00"), point(me, "2026-10-19", "TIRED", "18:00:00"),
            point(partner, "2026-10-19", "CUDDLY", "09:00:00")
        )
        val day = MoodHistoryMath.days(points, me, partner, today, 7, zone).first { it.date == "2026-10-19" }
        assertEquals("TIRED", day.mine)
        assertEquals("CUDDLY", day.partner)
    }

    @Test fun `Die Zeitzone legt die Tagesgrenze fest`() {
        // 23:30 UTC am 19.10. ist in Berlin schon der 20.10.
        val points = listOf(point(me, "2026-10-19", "HAPPY", "23:30:00"))
        val days = MoodHistoryMath.days(points, me, partner, today, 7, zone)
        assertNull(days.first { it.date == "2026-10-19" }.mine)
        assertEquals("HAPPY", days.first { it.date == "2026-10-20" }.mine)
    }

    @Test fun `Eintraege ausserhalb des Zeitraums erscheinen nicht`() {
        val points = listOf(point(me, "2026-09-01", "HAPPY"))
        assertEquals(true, MoodHistoryMath.days(points, me, partner, today, 7, zone).all { it.mine == null })
    }

    @Test fun `Das haeufigste Gefuehl, bei Gleichstand das juengere`() {
        assertNull(MoodHistoryMath.top(listOf(null, null)))
        assertEquals("HAPPY", MoodHistoryMath.top(listOf("HAPPY", "TIRED", "HAPPY", null))!!.mood)
        assertEquals(2, MoodHistoryMath.top(listOf("HAPPY", "TIRED", "HAPPY", null))!!.days)
        assertEquals("TIRED", MoodHistoryMath.top(listOf("HAPPY", "TIRED"))!!.mood)
    }

    @Test fun `Die Zusammenfassung zaehlt gemeinsame und gleiche Tage`() {
        val days = listOf(
            MoodDayDto("2026-10-17", "HAPPY", "HAPPY"), MoodDayDto("2026-10-18", "HAPPY", "TIRED"),
            MoodDayDto("2026-10-19", "TIRED", null), MoodDayDto("2026-10-20", null, null)
        )
        val s = MoodHistoryMath.summarize(LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 20), days)
        assertEquals(3, s.mineDays); assertEquals(2, s.partnerDays); assertEquals(2, s.bothDays); assertEquals(1, s.sameDays)
        assertEquals("HAPPY", s.mineTop!!.mood)
        assertEquals("2026-10-17", s.from); assertEquals("2026-10-20", s.to)
    }

    @Test fun `Die Anzahl der Tage ist begrenzt`() {
        assertEquals(30, MoodHistoryMath.clampDays(null))
        assertEquals(7, MoodHistoryMath.clampDays(1))
        assertEquals(92, MoodHistoryMath.clampDays(5000))
        assertEquals(14, MoodHistoryMath.clampDays(14))
    }
}
