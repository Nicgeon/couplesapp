package de.nicgeon.couplesapp.talk

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.Locale

class TalkLogicTest {
    @Before fun setUp() = TestStrings.install()

    private val week = "2026-11-23"
    private val opens = "2026-11-29T17:00:00Z"
    private fun talk(open: Boolean = true, mine: TalkAnswers? = null, mineSealed: Boolean = false, partnerSealed: Boolean = false, partner: TalkAnswers? = null) =
        WeekTalk(week, opens, "2026-12-06T17:00:00Z", open, mine, mineSealed, partnerSealed, partner)

    @Test fun `Stand des Gespraechs`() {
        val before = Instant.parse("2026-11-28T12:00:00Z")
        val after = Instant.parse("2026-12-07T12:00:00Z")
        assertEquals(TalkStage.SOON, TalkLogic.stage(talk(open = false), before))
        assertEquals(TalkStage.CLOSED, TalkLogic.stage(talk(open = false), after))
        assertEquals(TalkStage.CLOSED, TalkLogic.stage(talk(open = false, mineSealed = true), after))
        assertEquals(TalkStage.WRITE, TalkLogic.stage(talk(partnerSealed = true)))
        assertEquals(TalkStage.WAITING, TalkLogic.stage(talk(mineSealed = true)))
        // Beide versiegelt: offen, auch wenn das Fenster längst zu ist
        assertEquals(TalkStage.OPEN, TalkLogic.stage(talk(open = false, mineSealed = true, partnerSealed = true), after))
    }

    @Test fun `Heute-Karte nur, wenn die andere Person wartet`() {
        assertTrue(TalkLogic.partnerWaiting(talk(partnerSealed = true)))
        assertFalse(TalkLogic.partnerWaiting(talk()))
        assertFalse(TalkLogic.partnerWaiting(talk(mineSealed = true, partnerSealed = true)))
        assertFalse(TalkLogic.partnerWaiting(talk(open = false, partnerSealed = true)))
        assertFalse(TalkLogic.partnerWaiting(null))
    }

    @Test fun `Einstieg in Story und Brief`() {
        assertTrue(TalkLogic.showEntry(talk()))
        assertTrue(TalkLogic.showEntry(talk(open = false, mineSealed = true, partnerSealed = true)))
        assertFalse(TalkLogic.showEntry(talk(open = false)))
        assertFalse(TalkLogic.showEntry(talk(open = false, mineSealed = true)))
        assertEquals(R.string.talk_start, TalkLogic.entryButton(talk()))
        assertEquals(R.string.talk_continue, TalkLogic.entryButton(talk(mine = TalkAnswers(wish = "Kino"))))
        assertEquals(R.string.talk_view, TalkLogic.entryButton(talk(mineSealed = true, mine = TalkAnswers(listOf("x")))))
        assertEquals(R.string.talk_read, TalkLogic.entryButton(talk(open = false, mineSealed = true, partnerSealed = true)))
        assertEquals("etwa 10 Minuten · Ben ist schon fertig", TalkLogic.entrySub(talk(partnerSealed = true), "Ben"))
        assertEquals("etwa 10 Minuten", TalkLogic.entrySub(talk(), "Ben"))
        assertEquals("Deins ist versiegelt", TalkLogic.entrySub(talk(mineSealed = true), "Ben"))
        assertEquals("Eure Briefe sind offen", TalkLogic.entrySub(talk(mineSealed = true, partnerSealed = true), "Ben"))
    }

    @Test fun `Entwurf, Anfrage und Versiegeln`() {
        val d = TalkLogic.draftOf(TalkAnswers(listOf("Suppe"), "gekocht", "", "Kino"))
        assertEquals(listOf("Suppe", "", ""), d.thanks)
        assertEquals(TalkDraft(), TalkLogic.draftOf(null))
        val r = TalkLogic.request(week, d.withThanks(2, "  dein  Lachen \n").copy(wish = "  "), seal = true)
        assertEquals(listOf("Suppe", "dein Lachen"), r.thanks)
        assertEquals("", r.wish)
        assertTrue(r.seal)
        assertFalse(TalkLogic.canSeal(TalkDraft(wentWell = "gut")))
        assertTrue(TalkLogic.canSeal(TalkDraft().withThanks(1, "du")))
    }

    @Test fun `geaendert nur, wenn sich nach der Bereinigung etwas unterscheidet`() {
        val saved = TalkAnswers(listOf("dein Lachen"), "gut")
        assertFalse(TalkLogic.changed(TalkLogic.draftOf(saved), saved))
        // Leerraum wie auf dem Server: kein neues Speichern
        assertFalse(TalkLogic.changed(TalkDraft(listOf(" dein   Lachen ", "", " "), "gut "), saved))
        assertTrue(TalkLogic.changed(TalkDraft(listOf("dein Lachen", "Suppe", ""), "gut"), saved))
        assertFalse(TalkLogic.changed(TalkDraft(), null))
        assertTrue(TalkLogic.changed(TalkDraft(wish = "x"), null))
    }

    @Test fun `Zaehlen und Dates`() {
        val t = talk(mineSealed = true, partnerSealed = true, mine = TalkAnswers(listOf("a", "b", "c"), date = "Minigolf"), partner = TalkAnswers(listOf("x", "y"), date = " Thermalbad "))
        assertEquals(5, TalkLogic.thanksCount(t))
        assertEquals(listOf("Thermalbad", "Minigolf"), TalkLogic.dates(t))
        assertEquals(listOf("Kino"), TalkLogic.dates(t.copy(mine = TalkAnswers(date = "Kino"), partner = TalkAnswers(date = "Kino"))))
        assertEquals(emptyList<String>(), TalkLogic.dates(talk()))
    }

    @Test fun `Woche als Text`() {
        assertEquals("Woche vom 23. bis 29. November", TalkLogic.weekLine("2026-11-23", Locale.GERMAN))
        assertEquals("Woche vom 30. November bis 6. Dezember", TalkLogic.weekLine("2026-11-30", Locale.GERMAN))
        assertEquals("Woche vom 28. Dezember 2026 bis 3. Januar", TalkLogic.weekLine("2026-12-28", Locale.GERMAN))
        // Englisch: Monat vorn, ohne Punkt (die Vorlage ist im Test die deutsche)
        assertEquals("Woche vom November 23 bis 29", TalkLogic.weekLine("2026-11-23", Locale.ENGLISH))
    }

    @Test fun `Zeichen zaehlen wie der Server`() {
        assertNull(TalkLogic.charsLeft("x".repeat(100), 200))
        assertEquals(20, TalkLogic.charsLeft("x".repeat(180), 200))
        assertEquals(0, TalkLogic.charsLeft("x".repeat(200), 200))
        assertEquals("💛".repeat(3), TalkLogic.clip("💛".repeat(5), 3))
        assertEquals("abc", TalkLogic.clip("abc", 3))
    }
}
