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

    @Test fun firstMissedDayWilts() {
        val r = computeStreak(days(2, 3, 4), today)
        assertEquals(3, r.current)
        assertEquals(1, r.wilt)
    }

    @Test fun secondMissedDayWiltsHard() {
        val r = computeStreak(days(3, 4), today)
        assertEquals(2, r.current)
        assertEquals(2, r.wilt)
        assertTrue(!r.crumbled)
    }

    @Test fun thirdDayCrumbles() {
        val r = computeStreak(days(4, 5, 6), today)
        assertEquals(0, r.current)
        assertTrue(r.crumbled)
        assertEquals(3, r.lostDays)
    }

    @Test fun recoveryInTimeKeepsTheRun() {
        // 5,4,3 gemeinsam, 2 und 1 ausgefallen (zwei welke Tage), heute wieder: die Serie lebt
        val r = computeStreak(days(0, 3, 4, 5), today)
        assertEquals(4, r.current)
        assertEquals(0, r.wilt)
    }

    @Test fun tooLateStartsOver() {
        // drei ausgefallene Tage: zerfallen, heute beginnt eine neue Serie
        val r = computeStreak(days(0, 4, 5), today)
        assertEquals(1, r.current)
        assertEquals(2, r.best)
    }

    @Test fun wiltedDaysAreMarked() {
        val joint = days(0, 1, 4, 5)
        assertEquals(days(2, 3), com.couplesapp.routes.wiltedDays(joint, today))
        assertEquals(days(1), com.couplesapp.routes.wiltedDays(days(2, 3), today))
    }

    @Test fun bestIsKept() {
        val r = computeStreak(days(0, 10, 11, 12, 13), today)
        assertEquals(1, r.current)
        assertEquals(4, r.best)
    }
}
