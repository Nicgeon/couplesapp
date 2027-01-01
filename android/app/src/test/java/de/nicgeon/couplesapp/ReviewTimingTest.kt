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

    private val longAgo = LocalDate.of(2026, 1, 10)
    private val week = LocalDate.of(2026, 10, 5) // die Woche bis Sonntag, 11.10.

    @Test
    fun `ab Sonntag 18 Uhr liegt die laufende Woche bereit, danach bis zum naechsten Sonntag die vergangene`() {
        assertEquals(week.minusWeeks(1), ReviewTiming.readyWeek(at(2026, 10, 11, 17)))
        assertEquals(week, ReviewTiming.readyWeek(at(2026, 10, 11, 18)))
        assertEquals(week, ReviewTiming.readyWeek(at(2026, 10, 12, 9)))
        assertEquals(week, ReviewTiming.readyWeek(at(2026, 10, 18, 17)))
        assertEquals(week.plusWeeks(1), ReviewTiming.readyWeek(at(2026, 10, 18, 18)))
    }

    @Test
    fun `er bleibt neu, bis man ihn oeffnet, auch nach dem Montag`() {
        for (day in 12..17) assertTrue("Tag $day", ReviewTiming.isNew(at(2026, 10, day, 12), "2026-09-28", longAgo))
        assertTrue(ReviewTiming.isNew(at(2026, 10, 11, 20), "", longAgo))
        assertFalse(ReviewTiming.isNew(at(2026, 10, 12, 8), "2026-10-05", longAgo))
    }

    @Test
    fun `fuer eine Woche vor der Verbindung gibt es keinen`() {
        assertFalse(ReviewTiming.isNew(at(2026, 10, 14, 8), "", LocalDate.of(2026, 10, 12)))
        assertTrue(ReviewTiming.isNew(at(2026, 10, 14, 8), "", LocalDate.of(2026, 10, 11)))
        assertFalse(ReviewTiming.isNew(at(2026, 10, 14, 8), "", null))
    }

    @Test
    fun `unter der Woche hineinschauen verbraucht den naechsten Rueckblick nicht`() {
        val wednesday = at(2026, 10, 7, 12)
        // Der vorige ist gesehen, also zeigt der Vogel die laufende Woche …
        assertNull(ReviewTiming.openWeek(wednesday, "2026-09-28", longAgo))
        val seen = ReviewTiming.seenAfter("2026-10-05", wednesday, "2026-09-28")
        assertEquals("2026-09-28", seen)
        // … und am Sonntagabend ist sie trotzdem neu
        assertTrue(ReviewTiming.isNew(at(2026, 10, 11, 18), seen, longAgo))
        assertEquals("2026-10-05", ReviewTiming.seenAfter("2026-10-05", at(2026, 10, 11, 18), seen))
        // Ein alter Brief macht den gesehenen nicht wieder neu
        assertEquals("2026-10-05", ReviewTiming.seenAfter("2026-08-31", at(2026, 10, 12, 9), "2026-10-05"))
    }

    @Test
    fun `der Vogel oeffnet den neuen Rueckblick, auch am Mittwoch danach`() {
        assertEquals(week, ReviewTiming.openWeek(at(2026, 10, 14, 12), "2026-09-28", longAgo))
        assertNull(ReviewTiming.openWeek(at(2026, 10, 14, 12), "2026-10-05", longAgo))
        assertEquals(week, ReviewTiming.openWeek(at(2026, 10, 12, 12), "2026-10-05", longAgo))
    }
}
