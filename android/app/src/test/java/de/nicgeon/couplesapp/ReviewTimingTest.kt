package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.review.ReviewTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReviewTimingTest {
    private fun at(y: Int, m: Int, d: Int, h: Int) = LocalDateTime.of(y, m, d, h, 0)

    @Test
    fun `Sonntagabend zeigt die laufende Woche, Montag die vergangene`() {
        assertEquals(LocalDate.of(2026, 10, 5), ReviewTiming.badgeWeek(at(2026, 10, 11, 18)))
        assertEquals(LocalDate.of(2026, 10, 5), ReviewTiming.badgeWeek(at(2026, 10, 12, 9)))
        assertNull(ReviewTiming.badgeWeek(at(2026, 10, 11, 17)))
        assertNull(ReviewTiming.badgeWeek(at(2026, 10, 14, 12)))
    }

    @Test
    fun `nach dem Oeffnen verschwindet der Aufkleber`() {
        assertTrue(ReviewTiming.isNew(at(2026, 10, 11, 20), ""))
        assertTrue(ReviewTiming.isNew(at(2026, 10, 11, 20), "2026-09-28"))
        assertFalse(ReviewTiming.isNew(at(2026, 10, 12, 8), "2026-10-05"))
        assertFalse(ReviewTiming.isNew(at(2026, 10, 14, 8), ""))
    }
}
