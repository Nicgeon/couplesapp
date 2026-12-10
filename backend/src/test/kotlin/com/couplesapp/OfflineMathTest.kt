package com.couplesapp

import com.couplesapp.push.PushQuiet
import com.couplesapp.routes.OfflineMath
import java.time.Instant
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfflineMathTest {
    private val t0 = Instant.parse("2026-12-09T18:00:00Z")

    @AfterTest fun reset() = PushQuiet.clearAll()

    @Test fun minutesAreFixed() {
        assertTrue(OfflineMath.validMinutes(30)); assertTrue(OfflineMath.validMinutes(60)); assertTrue(OfflineMath.validMinutes(90))
        assertFalse(OfflineMath.validMinutes(0)); assertFalse(OfflineMath.validMinutes(45)); assertFalse(OfflineMath.validMinutes(120))
    }

    @Test fun inviteStaysOpenForAnHour() {
        assertTrue(OfflineMath.inviteOpen(t0, t0.plusSeconds(59 * 60)))
        assertFalse(OfflineMath.inviteOpen(t0, t0.plusSeconds(60 * 60)))
    }

    @Test fun endNeverAfterPlan() {
        val ends = t0.plusSeconds(3600)
        assertEquals(t0.plusSeconds(600), OfflineMath.endOf(ends, t0.plusSeconds(600)))
        assertEquals(ends, OfflineMath.endOf(ends, t0.plusSeconds(7200)))
    }

    @Test fun minutesTogetherAreWholeAndCapped() {
        assertEquals(25, OfflineMath.minutesTogether(t0, t0.plusSeconds(25 * 60 + 59), 60))
        assertEquals(60, OfflineMath.minutesTogether(t0, t0.plusSeconds(61 * 60), 60))
        assertEquals(0, OfflineMath.minutesTogether(t0, t0.minusSeconds(5), 30))
    }

    @Test fun countsFromFifteenMinutes() {
        assertFalse(OfflineMath.counts(14)); assertTrue(OfflineMath.counts(15)); assertTrue(OfflineMath.counts(90))
    }

    @Test fun stateTextInBothLanguages() {
        assertEquals("Vorbei", OfflineMath.stateText("done", "de")); assertEquals("Over", OfflineMath.stateText("done", "en"))
        assertEquals("Not now", OfflineMath.stateText("declined", "en"))
    }

    @Test fun quietHoldsEverythingButOwnType() {
        val u = UUID.randomUUID(); val c = UUID.randomUUID()
        PushQuiet.set(u, c, t0.plusSeconds(3600))
        assertTrue(PushQuiet.holds(u, "mood", t0))
        assertTrue(PushQuiet.holds(u, "touch", t0))
        assertFalse(PushQuiet.holds(u, "offline", t0))
        assertFalse(PushQuiet.holds(UUID.randomUUID(), "mood", t0))
        // Nach dem Ende ruht nichts mehr
        assertFalse(PushQuiet.holds(u, "mood", t0.plusSeconds(3600)))
        PushQuiet.set(u, c, t0.plusSeconds(3600)); PushQuiet.clearCouple(c)
        assertFalse(PushQuiet.holds(u, "mood", t0))
    }
}
