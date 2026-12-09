package de.nicgeon.couplesapp.quarrel

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** Die reinen Regeln von „Wenn’s knirscht“ (Roadmap Punkt 26). */
class QuarrelLogicTest {
    @Before fun strings() = TestStrings.install()

    private val now = Instant.parse("2026-12-09T18:00:00Z")
    private fun pause(startedMinAgo: Long, minutes: Int) = QuarrelPause(
        mine = true, minutes = minutes, startedAt = now.minusSeconds(startedMinAgo * 60).toString(),
        endsAt = now.minusSeconds(startedMinAgo * 60).plusSeconds(minutes * 60L).toString()
    )

    @Test fun `ein Anfang steht allein im leeren Feld und kommt sonst hinten an`() {
        assertEquals("Es tut mir leid.", QuarrelLogic.withStarter("", "Es tut mir leid."))
        assertEquals("Es tut mir leid.", QuarrelLogic.withStarter("   ", "Es tut mir leid."))
        assertEquals("Es tut mir leid. Ich habe überreagiert.", QuarrelLogic.withStarter("Es tut mir leid.", "Ich habe überreagiert."))
        assertEquals("Hey. Lass uns das zusammen lösen.", QuarrelLogic.withStarter("Hey.  ", "Lass uns das zusammen lösen."))
    }

    @Test fun `ein zweites Tippen nimmt den Anfang wieder heraus, der eigene Text bleibt`() {
        val s = "Es tut mir leid."
        assertEquals("", QuarrelLogic.withStarter(s, s))
        assertEquals("Ich habe überreagiert. Und ich meine es ernst.", QuarrelLogic.withStarter("Ich habe überreagiert. $s Und ich meine es ernst.", s))
        assertTrue(QuarrelLogic.hasStarter("Hallo. $s", s))
        assertFalse(QuarrelLogic.hasStarter("Hallo.", s))
        assertFalse(QuarrelLogic.hasStarter("Hallo.", ""))
    }

    @Test fun `alle Anfaenge haben einen Text, und keiner steckt in einem anderen`() {
        val starters = QuarrelLogic.STARTERS.map { t(it) }
        assertEquals(7, starters.size)
        assertTrue(starters.all { it.isNotBlank() })
        for (a in starters) for (b in starters) if (a != b) assertFalse("$a in $b", b.contains(a))
    }

    @Test fun `Text wie auf dem Server`() {
        assertEquals("Es tut mir leid.", QuarrelLogic.clean("  Es  tut\nmir\tleid. "))
        assertEquals(3, QuarrelLogic.length("a😀b"))
    }

    @Test fun `warten tun nur Saetze an mich ohne Antwort`() {
        val o = QuarrelOverview(
            notes = listOf(
                ReconcileNote("1", "a", mine = false), ReconcileNote("2", "b", mine = true),
                ReconcileNote("3", "c", mine = false, reply = "yes"), ReconcileNote("4", "d", mine = false, read = true)
            )
        )
        assertEquals(listOf("1", "4"), QuarrelLogic.waiting(o).map { it.id })
    }

    @Test fun `feste Antworten haben einen Satz, unbekannte keinen`() {
        assertEquals("Ja, gern", t(QuarrelLogic.replyLabel("yes")!!))
        assertEquals("Ich brauche noch ein bisschen", t(QuarrelLogic.replyLabel("later")!!))
        assertEquals("Danke, dass du das sagst", t(QuarrelLogic.replyLabel("thanks")!!))
        assertNull(QuarrelLogic.replyLabel("no"))
        assertNull(QuarrelLogic.replyLabel(null))
        assertTrue(QuarrelLogic.REPLIES.all { QuarrelLogic.replyLabel(it) != null })
    }

    @Test fun `die Auszeit laeuft, bis sie vorbei ist, und rundet die Minuten auf`() {
        val p = pause(startedMinAgo = 6, minutes = 20) // noch 14 Minuten
        assertTrue(QuarrelLogic.running(p, now))
        assertEquals(14, QuarrelLogic.minutesLeft(p, now))
        assertEquals(15, QuarrelLogic.minutesLeft(p, now.minusSeconds(30))) // noch 14,5 Minuten: aufgerundet
        assertEquals(1, QuarrelLogic.minutesLeft(p, now.plusSeconds(14 * 60 - 5)))
        assertEquals(0, QuarrelLogic.minutesLeft(p, now.plusSeconds(14 * 60)))
        assertFalse(QuarrelLogic.running(p, now.plusSeconds(14 * 60)))
        assertEquals(now.plusSeconds(14 * 60), QuarrelLogic.endOf(p, now))
        assertNull(QuarrelLogic.endOf(p, now.plusSeconds(15 * 60)))
        assertFalse(QuarrelLogic.running(null, now))
        assertFalse(QuarrelLogic.running(QuarrelPause(endsAt = "kaputt"), now))
        assertEquals(0, QuarrelLogic.minutesLeft(null, now))
    }

    @Test fun `der Ring zeigt den vergangenen Teil`() {
        val p = pause(startedMinAgo = 5, minutes = 20)
        assertEquals(0.25f, QuarrelLogic.elapsed(p, now), 0.001f)
        assertEquals(0f, QuarrelLogic.elapsed(p, now.minusSeconds(600)), 0.001f)
        assertEquals(1f, QuarrelLogic.elapsed(p, now.plusSeconds(3600)), 0.001f)
        assertEquals(0f, QuarrelLogic.elapsed(null, now), 0.001f)
    }

    @Test fun `sanft anfangen - Gefuehl, Grund und Wunsch werden ein Satz in Ich-Form`() {
        assertEquals(
            "Ich fühle mich übergangen, weil der Termin ohne mich ausgemacht wurde. Ich wünsche mir, dass wir so etwas vorher kurz besprechen.",
            QuarrelLogic.gentleSentence("übergangen", "der Termin ohne mich ausgemacht wurde", "dass wir so etwas vorher kurz besprechen")
        )
        // Satzzeichen am Ende und ein doppeltes „weil“ fallen weg
        assertEquals("Ich fühle mich traurig, weil du weg warst.", QuarrelLogic.gentleSentence("traurig", "Weil du weg warst!", ""))
        assertEquals("Ich fühle mich gestresst.", QuarrelLogic.gentleSentence("gestresst", "  ", ""))
        // ohne „dass“ kein Komma
        assertEquals("Ich fühle mich allein. Ich wünsche mir mehr Zeit zu zweit.", QuarrelLogic.gentleSentence("allein", "", "mehr Zeit zu zweit."))
    }

    @Test fun `ohne Gefuehl kein erster Satz, ohne alles nichts`() {
        assertEquals("", QuarrelLogic.gentleSentence(null, "", ""))
        assertEquals("", QuarrelLogic.gentleSentence(null, "du zu spät warst", ""))
        assertEquals("Ich wünsche mir, dass wir reden.", QuarrelLogic.gentleSentence(null, "du zu spät warst", "dass wir reden"))
    }

    @Test fun `Komma nur vor dass, wenn und ob`() {
        assertTrue(QuarrelLogic.wishNeedsComma("dass wir reden"))
        assertTrue(QuarrelLogic.wishNeedsComma("Wenn wir reden"))
        assertTrue(QuarrelLogic.wishNeedsComma("ob wir reden"))
        assertFalse(QuarrelLogic.wishNeedsComma("mehr Ruhe"))
        assertFalse(QuarrelLogic.wishNeedsComma("dassda"))
    }

    @Test fun `alle Gefuehle passen hinter „Ich fuehle mich“`() {
        val feelings = QuarrelLogic.FEELINGS.map { t(it) }
        assertEquals(listOf("verletzt", "übergangen", "gestresst", "allein", "traurig"), feelings)
        assertEquals(t(R.string.quarrel_gentle_feel, "verletzt"), "Ich fühle mich verletzt.")
    }
}
