package com.couplesapp

import com.couplesapp.i18n.Texts
import com.couplesapp.routes.GestureMath
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GestureMathTest {
    @Test
    fun `nur bekannte Gesten und Hilfen`() {
        assertTrue(GestureMath.validKind("tell"))
        assertTrue(GestureMath.validKind("need"))
        assertFalse(GestureMath.validKind("hug"))
        assertFalse(GestureMath.validKind(null))
        GestureMath.HELPS.forEach { assertTrue(GestureMath.validHelp(it)) }
        // null nimmt die Angabe zurück
        assertTrue(GestureMath.validHelp(null))
        assertFalse(GestureMath.validHelp("fine"))
        assertFalse(GestureMath.validHelp("sleep"))
    }

    @Test
    fun `Antworten passen zur Geste`() {
        GestureMath.HELPS.forEach { assertTrue(GestureMath.validAnswer("need", it)) }
        assertTrue(GestureMath.validAnswer("need", "fine"))
        assertTrue(GestureMath.validAnswer("need", "unsure"))
        assertFalse(GestureMath.validAnswer("need", "tonight"))
        listOf("tonight", "call", "thanks").forEach { assertTrue(GestureMath.validAnswer("tell", it)) }
        assertFalse(GestureMath.validAnswer("tell", "rest"))
        assertFalse(GestureMath.validAnswer("tell", null))
        assertFalse(GestureMath.validAnswer("other", "thanks"))
    }

    @Test
    fun `wer sagt, was hilft, hat es an der Lampe`() {
        assertEquals("rest", GestureMath.helpFromAnswer("need", "rest"))
        assertNull(GestureMath.helpFromAnswer("need", "fine"))
        assertNull(GestureMath.helpFromAnswer("need", "unsure"))
        assertNull(GestureMath.helpFromAnswer("tell", "thanks"))
    }

    @Test
    fun `offen bis zur Antwort oder einen Tag lang`() {
        val now = Instant.parse("2026-12-09T12:00:00Z")
        assertTrue(GestureMath.open(now.minus(Duration.ofHours(23)), answered = false, now))
        assertTrue(GestureMath.open(now.minus(Duration.ofHours(24)), answered = false, now))
        assertFalse(GestureMath.open(now.minus(Duration.ofHours(25)), answered = false, now))
        assertFalse(GestureMath.open(now, answered = true, now))
    }

    @Test
    fun `Reaktionen`() {
        GestureMath.REACTIONS.forEach { assertTrue(GestureMath.validReaction(it)) }
        assertTrue(GestureMath.validReaction(null))
        assertFalse(GestureMath.validReaction("like"))
    }

    @Test
    fun `jeder Schlüssel hat einen Satz in beiden Sprachen`() {
        val keys = GestureMath.KINDS + GestureMath.ANSWERS.values.flatten() + GestureMath.REACTIONS
        keys.forEach { key ->
            val de = GestureMath.text(key, "de")!!
            val en = GestureMath.text(key, "en")!!
            assertNotEquals(key, de, key)
            assertNotEquals(key, en, key)
            assertNotEquals(de, en, key)
        }
        assertNull(GestureMath.text(null, "de"))
    }

    @Test
    fun `Fehlertexte haben eine englische Fassung`() {
        listOf(
            "Du brauchst einen verknüpften Partner für Gesten", "Unbekannte Geste", "Geste nicht gefunden", "Auf deine eigene Frage kannst du nicht antworten",
            "Ungültige Angabe, was hilft", "Unbekannte Reaktion", "Reagieren geht erst, wenn ihr beide geantwortet habt", "Diesen Tag gibt es nicht"
        ).forEach { assertNotEquals(it, Texts.translate(it, "en"), it) }
    }
}
