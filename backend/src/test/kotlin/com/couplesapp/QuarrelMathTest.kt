package com.couplesapp

import com.couplesapp.i18n.Texts
import com.couplesapp.routes.QuarrelMath
import com.couplesapp.routes.clearQuarrelPauses
import com.couplesapp.routes.sweepQuarrelPauses
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuarrelMathTest {
    @Test
    fun `Auszeit dauert 20, 25 oder 30 Minuten`() {
        assertEquals(listOf(20, 25, 30), QuarrelMath.MINUTES)
        assertTrue(QuarrelMath.validMinutes(20) && QuarrelMath.validMinutes(25) && QuarrelMath.validMinutes(30))
        for (m in listOf(0, -20, 5, 19, 21, 60, Int.MAX_VALUE)) assertFalse(QuarrelMath.validMinutes(m), "$m")
    }

    @Test
    fun `nur die drei festen Antworten`() {
        for (r in listOf("yes", "later", "thanks")) assertTrue(QuarrelMath.validReply(r), r)
        for (r in listOf(null, "", "YES", "no", "sorry", "yes ")) assertFalse(QuarrelMath.validReply(r), "$r")
    }

    @Test
    fun `antworten nur auf Saetze an mich und nur einmal`() {
        assertTrue(QuarrelMath.canReply(mine = false, replied = false))
        assertFalse(QuarrelMath.canReply(mine = true, replied = false))
        assertFalse(QuarrelMath.canReply(mine = false, replied = true))
        assertFalse(QuarrelMath.canReply(mine = true, replied = true))
    }

    @Test
    fun `Auszeit laeuft bis zum Ende, nicht darueber`() {
        val end = Instant.parse("2026-12-09T18:30:00Z")
        assertTrue(QuarrelMath.running(end, end.minusSeconds(1)))
        assertFalse(QuarrelMath.running(end, end))
        assertFalse(QuarrelMath.running(end, end.plusSeconds(60)))
    }

    @Test
    fun `Antworten als Satz in beiden Sprachen`() {
        assertEquals("Ja, gern", QuarrelMath.replyText("yes", "de"))
        assertEquals("Ich brauche noch ein bisschen", QuarrelMath.replyText("later", "de"))
        assertEquals("Danke, dass du das sagst", QuarrelMath.replyText("thanks", "de"))
        assertEquals("Yes, gladly", QuarrelMath.replyText("yes", "en"))
        assertEquals("I need a little more time", QuarrelMath.replyText("later", "en"))
        assertEquals("Thank you for saying that", QuarrelMath.replyText("thanks", "en"))
        assertNull(QuarrelMath.replyText(null, "de"))
        assertNull(QuarrelMath.replyText("no", "en"))
        // jede Antwort hat einen Satz
        for (r in QuarrelMath.REPLIES) for (l in listOf("de", "en")) assertTrue(!QuarrelMath.replyText(r, l).isNullOrBlank(), "$r/$l")
    }

    @Test
    fun `Fehlertexte haben eine englische Fassung`() {
        val de = listOf(
            "Du brauchst einen verknüpften Partner für die Streithilfe",
            "Eine Auszeit dauert 20, 25 oder 30 Minuten",
            "Der Satz braucht einen Text von höchstens ${QuarrelMath.TEXT_MAX} Zeichen",
            "Heute hast du schon ${QuarrelMath.PER_DAY} Sätze geschickt",
            "Satz nicht gefunden",
            "Diesen Satz hast du selbst geschickt",
            "Unbekannte Antwort",
            "Auf diesen Satz kannst du nicht mehr antworten"
        )
        for (t in de) assertTrue(Texts.translate(t, "en") != t, t)
        assertEquals("The message needs a text of at most 300 characters", Texts.translate("Der Satz braucht einen Text von höchstens 300 Zeichen", "en"))
    }

    @Test
    fun `leerer Speicher raeumt nichts`() {
        clearQuarrelPauses()
        assertEquals(0, sweepQuarrelPauses())
    }
}
