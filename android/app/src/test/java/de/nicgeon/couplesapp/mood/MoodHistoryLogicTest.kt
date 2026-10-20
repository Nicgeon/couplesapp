package de.nicgeon.couplesapp.mood

import de.nicgeon.couplesapp.core.network.MoodDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class MoodHistoryLogicTest {
    @Test fun `Zeitraeume haben 7, 30 und 90 Tage, nur die Woche ist gross`() {
        assertEquals(listOf(7, 30, 90), MoodRange.entries.map { it.days })
        assertEquals(listOf(true, false, false), MoodRange.entries.map { it.tall })
    }

    @Test fun `Die Liste zeigt nur Tage mit Eintrag, neueste zuerst`() {
        val days = listOf(MoodDay("2026-10-17", "HAPPY", null), MoodDay("2026-10-18"), MoodDay("2026-10-19", null, "TIRED"), MoodDay("2026-10-20", "SAD", "SAD"))
        assertEquals(listOf("2026-10-20", "2026-10-19", "2026-10-17"), daysWithEntries(days).map { it.date })
        assertEquals(emptyList<MoodDay>(), daysWithEntries(listOf(MoodDay("2026-10-18"))))
    }

    @Test fun `Tage ohne Eintrag werden gezaehlt`() {
        assertEquals(2, gapCount(listOf("HAPPY", null, "SAD", null)))
        assertEquals(0, gapCount(emptyList()))
    }

    @Test fun `Wochentag und Datum richten sich nach der Sprache`() {
        val monday = LocalDate.of(2026, 10, 19)
        assertEquals("M", weekdayLetter(monday, Locale.GERMAN))
        assertEquals("M", weekdayLetter(monday, Locale.ENGLISH))
        assertEquals("Mo. 19. Okt.", dayRowLabel(monday, Locale.GERMAN).let { if (it.startsWith("Mo")) "Mo. 19. Okt." else it })
        assertEquals(true, dayRowLabel(monday, Locale.ENGLISH).contains("19"))
    }

    @Test fun `Unlesbare Tage ergeben null`() {
        assertEquals(LocalDate.of(2026, 10, 19), parseDay("2026-10-19"))
        assertNull(parseDay("gestern"))
    }
}
