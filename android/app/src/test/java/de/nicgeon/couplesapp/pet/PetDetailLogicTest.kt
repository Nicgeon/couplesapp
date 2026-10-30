package de.nicgeon.couplesapp.pet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class PetDetailLogicTest {
    private val now = Instant.parse("2026-01-10T12:00:00Z")

    @Test fun `ohne Wartezeit ist die Kachel bereit`() {
        assertEquals(ActionMode.READY, actionView(PetAct.PLAY, null, null, false, now).mode)
        // eine abgelaufene Wartezeit zählt nicht mehr
        assertEquals(ActionMode.READY, actionView(PetAct.PAT, now.minusSeconds(5).toString(), null, false, now).mode)
        // und ein unlesbarer Zeitstempel auch nicht
        assertEquals(ActionMode.READY, actionView(PetAct.PAT, "gestern", null, false, now).mode)
    }

    @Test fun `in der Wartezeit füllt sich der Ring mit dem abgelaufenen Teil`() {
        // Streicheln wartet 10 Minuten: noch 4 Minuten = 6 von 10 sind um
        val v = actionView(PetAct.PAT, now.plus(Duration.ofMinutes(4)).toString(), null, false, now)
        assertEquals(ActionMode.COOLING, v.mode)
        assertEquals(Duration.ofMinutes(4), v.remaining)
        assertEquals(0.6f, v.elapsed, 0.001f)
        // Füttern wartet 30 Minuten: noch 4 Minuten = 26 von 30
        assertEquals(26f / 30f, actionView(PetAct.FEED, now.plus(Duration.ofMinutes(4)).toString(), null, false, now).elapsed, 0.001f)
    }

    @Test fun `der Ring bleibt zwischen 0 und 1, auch bei einer längeren Sperre als erwartet`() {
        assertEquals(0f, actionView(PetAct.PAT, now.plus(Duration.ofHours(2)).toString(), null, false, now).elapsed, 0f)
    }

    @Test fun `beschäftigt geht vor der Wartezeit`() {
        val v = actionView(PetAct.FEED, now.plus(Duration.ofMinutes(4)).toString(), now.plusSeconds(20), true, now)
        assertEquals(ActionMode.BUSY, v.mode)
        assertNull(v.remaining)
        // vorbei ist vorbei
        assertEquals(ActionMode.COOLING, actionView(PetAct.FEED, now.plus(Duration.ofMinutes(4)).toString(), now.minusSeconds(1), true, now).mode)
    }

    @Test fun `nur Füttern wird bei Hunger hervorgehoben`() {
        assertEquals(ActionMode.HOT, actionView(PetAct.FEED, null, null, true, now).mode)
        assertEquals(ActionMode.READY, actionView(PetAct.PLAY, null, null, true, now).mode)
        assertEquals(ActionMode.READY, actionView(PetAct.PAT, null, null, true, now).mode)
        // in der Wartezeit gibt es nichts hervorzuheben
        assertEquals(ActionMode.COOLING, actionView(PetAct.FEED, now.plusSeconds(60).toString(), null, true, now).mode)
    }

    @Test fun `die Wartezeiten spiegeln das Backend`() {
        assertEquals(Duration.ofMinutes(30), PetAct.FEED.cooldown)
        assertEquals(Duration.ofMinutes(30), PetAct.PLAY.cooldown)
        assertEquals(Duration.ofMinutes(10), PetAct.PAT.cooldown)
    }

    @Test fun `die Restzeit wird auf Minuten aufgerundet, zuletzt in Sekunden`() {
        assertEquals(5L to true, cooldownParts(Duration.ofMinutes(4).plusSeconds(10)))
        assertEquals(2L to true, cooldownParts(Duration.ofMinutes(1).plusSeconds(1)))
        assertEquals(45L to false, cooldownParts(Duration.ofSeconds(45)))
    }

    @Test fun `der Napf ist nur bei gutem Befinden gefüllt`() {
        assertTrue(bowlHasFood("OK", 72))
        assertTrue(bowlHasFood("OK", 35))
        assertFalse(bowlHasFood("OK", 34))
        assertFalse(bowlHasFood("HUNGRY", 80))
        assertFalse(bowlHasFood("SAD", 80))
        assertFalse(bowlHasFood("AWAY", 80))
    }
}
