package com.couplesapp

import com.couplesapp.routes.TalkAnswers
import com.couplesapp.routes.WeekTalkMath
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeekTalkMathTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) = LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant()

    // Woche vom Montag, 23. November 2026, bis Sonntag, 29. November
    private val week = LocalDate.of(2026, 11, 23)

    @Test fun `oeffnet am Sonntag um 18 Uhr und bleibt eine Woche offen`() {
        assertEquals(at(2026, 11, 29, 18), WeekTalkMath.opensAt(week, zone))
        assertEquals(at(2026, 12, 6, 18), WeekTalkMath.closesAt(week, zone))
        assertFalse(WeekTalkMath.windowOpen(week, at(2026, 11, 29, 17, 59), zone))
        assertTrue(WeekTalkMath.windowOpen(week, at(2026, 11, 29, 18), zone))
        assertTrue(WeekTalkMath.windowOpen(week, at(2026, 12, 3, 9), zone))
        assertTrue(WeekTalkMath.windowOpen(week, at(2026, 12, 6, 17, 59), zone))
        assertFalse(WeekTalkMath.windowOpen(week, at(2026, 12, 6, 18), zone))
    }

    @Test fun `es ist immer genau ein Gespraech offen`() {
        // Freitag: noch das der Vorwoche
        assertEquals(LocalDate.of(2026, 11, 16), WeekTalkMath.currentWeek(at(2026, 11, 27, 12), zone))
        // Sonntag vor 18 Uhr: noch das der Vorwoche, ab 18 Uhr das dieser Woche
        assertEquals(LocalDate.of(2026, 11, 16), WeekTalkMath.currentWeek(at(2026, 11, 29, 17, 59), zone))
        assertEquals(week, WeekTalkMath.currentWeek(at(2026, 11, 29, 18), zone))
        // Montag danach: weiter das dieser Woche
        assertEquals(week, WeekTalkMath.currentWeek(at(2026, 11, 30, 8), zone))
        // jede Stunde einer Woche: das gerade offene ist wirklich offen
        var t = at(2026, 11, 23, 0)
        repeat(24 * 14) {
            assertTrue(WeekTalkMath.windowOpen(WeekTalkMath.currentWeek(t, zone), t, zone), "um $t")
            t = t.plusSeconds(3600)
        }
    }

    @Test fun `Zeitumstellung verschiebt die 18 Uhr nicht`() {
        // Woche mit dem Ende der Sommerzeit am 25. Oktober 2026
        val w = LocalDate.of(2026, 10, 19)
        assertEquals(at(2026, 10, 25, 18), WeekTalkMath.opensAt(w, zone))
        assertEquals(at(2026, 11, 1, 18), WeekTalkMath.closesAt(w, zone))
    }

    @Test fun `Brief bereinigen`() {
        val ok = WeekTalkMath.clean(listOf("  dass du  da warst ", "", "   "), " gut\n gekocht ", null, "Minigolf") as WeekTalkMath.Clean.Ok
        assertEquals(TalkAnswers(listOf("dass du da warst"), "gut gekocht", "", "Minigolf"), ok.answers)
        assertEquals(WeekTalkMath.Clean.TooMany, WeekTalkMath.clean(listOf("a", "b", "c", "d"), null, null, null))
        assertEquals(WeekTalkMath.Clean.TooLong, WeekTalkMath.clean(listOf("x".repeat(201)), null, null, null))
        assertEquals(WeekTalkMath.Clean.TooLong, WeekTalkMath.clean(emptyList(), null, "y".repeat(201), null))
        // 200 Zeichen gehen, auch mit Emoji (gezählt werden Zeichen, nicht UTF-16-Einheiten)
        assertTrue(WeekTalkMath.clean(listOf("💛".repeat(200)), null, null, null) is WeekTalkMath.Clean.Ok)
    }

    @Test fun `versiegeln erst mit einem Ding`() {
        assertFalse(WeekTalkMath.canSeal(TalkAnswers(emptyList(), "gut", "Wunsch", "Date")))
        assertTrue(WeekTalkMath.canSeal(TalkAnswers(listOf("du"))))
    }

    @Test fun `Meldung beim Versiegeln`() {
        assertEquals("sealed", WeekTalkMath.pushOnSeal(wasSealed = false, partnerSealed = false))
        assertEquals("open", WeekTalkMath.pushOnSeal(wasSealed = false, partnerSealed = true))
        // Ändern nach dem Versiegeln meldet nichts mehr
        assertNull(WeekTalkMath.pushOnSeal(wasSealed = true, partnerSealed = false))
    }
}
