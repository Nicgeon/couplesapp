package com.couplesapp

import com.couplesapp.routes.computeStreak
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StreakTest {
    private val today = LocalDate.of(2026, 10, 10)
    private fun days(vararg offsets: Long) = offsets.map { today.minusDays(it) }.toSet()

    @Test fun emptyIsZero() = assertEquals(0, computeStreak(emptySet(), today).current)

    @Test fun consecutiveDaysIncludingToday() = assertEquals(3, computeStreak(days(0, 1, 2), today).current)

    @Test fun todayStillOpenKeepsStreakAlive() = assertEquals(2, computeStreak(days(1, 2), today).current)

    @Test fun twoMissedDaysBreak() = assertEquals(0, computeStreak(days(3, 4), today).current)

    @Test fun yesterdayMissedIsBridgedButNotCounted() {
        val r = computeStreak(days(2, 3, 4), today)
        assertEquals(3, r.current)
    }

    @Test fun singleGapInsideIsBridged() {
        val r = computeStreak(days(0, 1, 3, 4), today)
        assertEquals(4, r.current)
        assertTrue(!r.freezeAvailable)
    }

    @Test fun secondGapWithinAWeekBreaks() {
        // Lücken bei 2 und 5: die zweite liegt keine 7 Tage nach der ersten
        val r = computeStreak(days(0, 1, 3, 4, 6, 7), today)
        assertEquals(2, r.current)
    }

    @Test fun bestIsKept() {
        val r = computeStreak(days(0, 10, 11, 12, 13), today)
        assertEquals(1, r.current)
        assertEquals(4, r.best)
    }
}
