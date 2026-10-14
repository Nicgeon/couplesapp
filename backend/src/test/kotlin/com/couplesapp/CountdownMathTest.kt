package com.couplesapp

import com.couplesapp.routes.CountdownMath
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CountdownMathTest {
    private val today = LocalDate.of(2026, 10, 14)
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun `einmaliger Termin bleibt bei seinem Datum, auch wenn er vorbei ist`() {
        assertEquals(d(2026, 12, 5), CountdownMath.nextOccurrence(d(2026, 12, 5), false, today))
        assertEquals(d(2026, 10, 5), CountdownMath.nextOccurrence(d(2026, 10, 5), false, today))
    }

    @Test fun `jaehrlicher Termin springt aufs naechste Mal, heute zaehlt mit`() {
        assertEquals(d(2027, 2, 14), CountdownMath.nextOccurrence(d(2024, 2, 14), true, today))
        assertEquals(today, CountdownMath.nextOccurrence(d(2024, 10, 14), true, today))
        assertEquals(d(2026, 10, 15), CountdownMath.nextOccurrence(d(2024, 10, 15), true, today))
        assertEquals(d(2027, 10, 13), CountdownMath.nextOccurrence(d(2024, 10, 13), true, today))
    }

    @Test fun `jaehrlicher Termin in der Zukunft zaehlt erst ab seinem Datum`() {
        assertEquals(d(2027, 5, 1), CountdownMath.nextOccurrence(d(2027, 5, 1), true, today))
    }

    @Test fun `der 29 Februar faellt in Jahren ohne Schalttag auf den 28`() {
        assertEquals(d(2027, 2, 28), CountdownMath.nextOccurrence(d(2024, 2, 29), true, today))
        assertEquals(d(2028, 2, 29), CountdownMath.nextOccurrence(d(2024, 2, 29), true, d(2027, 10, 14)))
    }

    @Test fun `Tage bis zum Termin`() {
        assertEquals(17, CountdownMath.daysLeft(d(2026, 10, 31), today))
        assertEquals(0, CountdownMath.daysLeft(today, today))
        assertEquals(-9, CountdownMath.daysLeft(d(2026, 10, 5), today))
        assertEquals(94, CountdownMath.daysLeft(d(2027, 1, 16), today))
    }

    @Test fun `Jahre seit dem Datum`() {
        assertEquals(3, CountdownMath.years(d(2024, 2, 14), d(2027, 2, 14)))
        assertEquals(0, CountdownMath.years(d(2027, 5, 1), d(2027, 5, 1)))
        assertEquals(0, CountdownMath.years(d(2030, 5, 1), d(2027, 5, 1)))
    }

    @Test fun `faellige Meldung richtet sich nach den gewaehlten Vorlaufzeiten`() {
        val all = CountdownMath.BIT_DAY or CountdownMath.BIT_WEEK or CountdownMath.BIT_MONTH
        assertEquals("d0", CountdownMath.dueAction(0, 0))
        assertEquals("d7", CountdownMath.dueAction(7, CountdownMath.BIT_WEEK))
        assertNull(CountdownMath.dueAction(7, CountdownMath.BIT_DAY))
        assertEquals("d1", CountdownMath.dueAction(1, CountdownMath.BIT_DAY))
        assertEquals("d30", CountdownMath.dueAction(30, CountdownMath.BIT_MONTH))
        assertNull(CountdownMath.dueAction(2, all))
        assertNull(CountdownMath.dueAction(31, all))
        assertNull(CountdownMath.dueAction(-1, all), "vergangene Termine melden nichts")
    }

    @Test fun `Erinnerungen als Maske und zurueck`() {
        assertEquals(CountdownMath.BIT_WEEK, CountdownMath.maskOf(listOf(7)))
        assertEquals(7, CountdownMath.maskOf(listOf(1, 7, 30)))
        assertEquals(0, CountdownMath.maskOf(emptyList()))
        assertNull(CountdownMath.maskOf(listOf(5)), "unbekannter Wert")
        assertNull(CountdownMath.maskOf(listOf(7, 7)), "doppelt")
        assertEquals(listOf(7, 30), CountdownMath.daysOf(CountdownMath.ANNIVERSARY_DEFAULT))
        assertEquals(listOf(7), CountdownMath.daysOf(CountdownMath.CUSTOM_DEFAULT))
        assertEquals(emptyList(), CountdownMath.daysOf(0))
    }
}
