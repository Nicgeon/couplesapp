package de.nicgeon.couplesapp.countdown

import de.nicgeon.couplesapp.TestStrings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class CountdownFormatTest {
    private val saved = Locale.getDefault()
    private val today = LocalDate.of(2026, 10, 14)

    @Before fun setUp() { TestStrings.install(); Locale.setDefault(Locale.GERMAN) }
    @After fun tearDown() = Locale.setDefault(saved)

    @Test fun `Datum kurz und lang auf Deutsch, das Jahr nur wenn es nicht das laufende ist`() {
        assertEquals("Sa., 5. Dez.", shortDate(LocalDate.of(2026, 12, 5), today))
        assertEquals("Sa., 16. Jan. 2027", shortDate(LocalDate.of(2027, 1, 16), today))
        assertEquals("Sa., 5. Dez. 2026", shortDate(LocalDate.of(2026, 12, 5), today, alwaysYear = true))
        assertEquals("Sa., 12. Dezember 2026", longDate(LocalDate.of(2026, 12, 12)))
    }

    @Test fun `Datum auf Englisch`() {
        Locale.setDefault(Locale.ENGLISH)
        assertEquals("Sat, Dec 5", shortDate(LocalDate.of(2026, 12, 5), today))
        assertEquals("Sat, Jan 16, 2027", shortDate(LocalDate.of(2027, 1, 16), today))
        assertEquals("Sat, December 12, 2026", longDate(LocalDate.of(2026, 12, 12)))
    }

    @Test fun `Ordnungszahlen deutsch mit Punkt, englisch mit Endung`() {
        assertEquals("3.", ordinal(3))
        Locale.setDefault(Locale.ENGLISH)
        val expected = mapOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 10 to "10th", 11 to "11th", 12 to "12th", 13 to "13th", 21 to "21st", 22 to "22nd", 23 to "23rd", 101 to "101st", 111 to "111th", 112 to "112th")
        expected.forEach { (n, text) -> assertEquals(text, ordinal(n)) }
    }

    @Test fun `Jahrestag mit Nummer, vor dem ersten Mal ohne`() {
        assertEquals("3. Jahrestag", anniversaryNumber(3))
        assertEquals("1. Jahrestag", anniversaryNumber(1))
        assertNull(anniversaryNumber(0))
    }

    @Test fun `relative Tage in Worten`() {
        assertEquals("heute", relativeDays(0))
        assertEquals("morgen", relativeDays(1))
        assertEquals("in 2 Tagen", relativeDays(2))
        assertEquals("in 17 Tagen", relativeDays(17))
        assertEquals("vor 1 Tag", relativeDays(-1))
        assertEquals("vor 9 Tagen", relativeDays(-9))
    }
}
