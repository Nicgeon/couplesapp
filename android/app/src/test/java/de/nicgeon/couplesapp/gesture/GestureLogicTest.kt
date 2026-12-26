package de.nicgeon.couplesapp.gesture

import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class GestureLogicTest {
    @Before fun strings() = TestStrings.install()

    @Test fun `nach belastenden Gefuehlen wird gefragt, was hilft`() {
        listOf("STRESSED", "ANXIOUS", "ANGRY", "TIRED", "SAD", "LONELY").forEach { assertTrue(it, GestureLogic.offersHelp(it)) }
        listOf("HAPPY", "IN_LOVE", "RELAXED", "CURIOUS").forEach { assertFalse(it, GestureLogic.offersHelp(it)) }
        assertFalse(GestureLogic.offersHelp(null))
        assertFalse(GestureLogic.offersHelp("UNBEKANNT"))
    }

    @Test fun `Antworten passen zur Geste`() {
        assertEquals(listOf("listen", "distract", "tackle", "rest", "unsure", "fine"), GestureLogic.answersFor("need"))
        assertEquals(listOf("tonight", "call", "thanks"), GestureLogic.answersFor("tell"))
    }

    @Test fun `jeder Schluessel hat seinen Text`() {
        GestureLogic.HELPS.forEach {
            assertNotNull(it, GestureLogic.helpLabel(it)); assertNotNull(it, GestureLogic.helpsLine(it)); t(GestureLogic.helpSub(it))
        }
        (GestureLogic.answersFor("need") + GestureLogic.answersFor("tell")).forEach { assertNotNull(it, GestureLogic.answerLabel(it)) }
        GestureLogic.REACTIONS.forEach { assertNotNull(it, GestureLogic.reactionLabel(it)) }
        assertEquals("Ruhe hilft", t(GestureLogic.helpsLine("rest")!!))
        assertEquals("„Brauchst du was?“", t(GestureLogic.kindQuote("need")))
        assertNull(GestureLogic.helpLabel("fine"))
        assertNull(GestureLogic.answerLabel("irgendwas"))
        assertNull(GestureLogic.reactionLabel(null))
    }

    @Test fun `Reaktion umschalten`() {
        assertEquals("heart", GestureLogic.toggledReaction(null, "heart"))
        assertNull(GestureLogic.toggledReaction("heart", "heart"))
        assertEquals("more", GestureLogic.toggledReaction("heart", "more"))
    }

    @Test fun `nur offene bekannte Gesten warten`() {
        val g = GestureDto("1", "need", "2026-12-09T10:00:00Z")
        assertEquals(g, GestureLogic.waiting(GesturesOverview(toMe = g)))
        assertNull(GestureLogic.waiting(GesturesOverview(toMe = g.copy(answer = "rest"))))
        assertNull(GestureLogic.waiting(GesturesOverview(toMe = g.copy(kind = "zukunft"))))
        assertNull(GestureLogic.waiting(GesturesOverview(fromMe = g)))
        assertNull(GestureLogic.waiting(null))
    }

    @Test fun `seit wann die Stimmung gilt`() {
        val zone = ZoneId.of("Europe/Berlin")
        val now = Instant.parse("2026-12-09T15:00:00Z")
        assertTrue(GestureLogic.sameDay("2026-12-09T13:20:00Z", now, zone))
        assertFalse(GestureLogic.sameDay("2026-12-08T13:20:00Z", now, zone))
        assertFalse(GestureLogic.sameDay("kaputt", now, zone))
        // heute nur die Uhrzeit (Format nach Sprache: „14:20“ oder „2:20 PM“), sonst Tag und Uhrzeit
        val today = sinceLabel("2026-12-09T13:20:00Z", now, zone)!!
        assertTrue(today, today == "14:20" || today == "2:20 PM" || today == "2:20\u202fPM")
        val earlier = sinceLabel("2026-12-08T13:20:00Z", now, zone)!!
        assertTrue(earlier, earlier.contains("8") && earlier.endsWith(today))
        assertNull(sinceLabel(null, now, zone))
    }
}
