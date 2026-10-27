package de.nicgeon.couplesapp.games

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TruthDareLogicTest {
    private fun state(phase: String, round: Int, card: String = "null", done: String = "[0,0]", skips: String = "[0,0]", last: String = "null"): JsonObject =
        Json.parseToJsonElement("""{"lang":"de","phase":"$phase","round":$round,"maxSkips":3,"card":$card,"done":$done,"skips":$skips,"last":$last}""").jsonObject

    private val dare = """{"type":"dare","text":"Eine Umarmung."}"""

    @Test fun `Der Stand wird gelesen, fehlende Felder bleiben leer`() {
        val v = tdView(state("do", 2, dare, "[1,2]", "[0,1]", """{"type":"truth","text":"Frage","seat":1,"skipped":true}"""))
        assertEquals("do", v.phase)
        assertEquals("dare", v.cardType)
        assertEquals("Eine Umarmung.", v.cardText)
        assertEquals(listOf(1, 2), v.done)
        assertEquals(TdLast("truth", "Frage", 1, true), v.last)
        val empty = tdView(JsonObject(emptyMap()))
        assertEquals("choose", empty.phase)
        assertNull(empty.cardType)
        assertEquals(listOf(0, 0), empty.done)
        assertNull(empty.last)
        // eine unbekannte Art der Karte wird nicht gezeigt
        assertNull(tdView(state("do", 0, """{"type":"quatsch","text":"x"}""")).cardType)
    }

    @Test fun `Ziehen dreht die Karte um, nur im selben Zug`() {
        val before = tdView(state("choose", 3))
        val after = tdView(state("do", 3, dare))
        assertEquals(TdEvent.Drawn("dare"), tdEvent(before, after))
        // beim ersten Laden, ohne Vorgänger, kein Ereignis
        assertNull(tdEvent(null, after))
        // war die App weg und es sind Runden vergangen, kein Umdrehen
        assertNull(tdEvent(tdView(state("choose", 1)), after))
    }

    @Test fun `Erledigt und Ueberspringen lassen die alte Karte weggehen`() {
        val doing = tdView(state("do", 3, dare, "[1,1]", "[0,0]"))
        val done = tdView(state("choose", 4, "null", "[2,1]", "[0,0]", """{"type":"dare","text":"Eine Umarmung.","seat":0,"skipped":false}"""))
        assertEquals(TdEvent.Finished(0, false, "dare", "Eine Umarmung."), tdEvent(doing, done))
        val skipped = tdView(state("choose", 4, "null", "[1,1]", "[0,1]", """{"type":"dare","text":"Eine Umarmung.","seat":1,"skipped":true}"""))
        assertEquals(TdEvent.Finished(1, true, "dare", "Eine Umarmung."), tdEvent(doing, skipped))
    }

    @Test fun `Andere Wechsel loesen nichts aus`() {
        val choose = tdView(state("choose", 3))
        assertNull(tdEvent(choose, choose))
        assertNull(tdEvent(tdView(state("do", 3, dare)), tdView(state("over", 3))))
        // zwei Runden auf einmal: nichts fliegen lassen
        assertNull(tdEvent(tdView(state("do", 3, dare)), tdView(state("choose", 5, last = """{"type":"dare","text":"x","seat":0,"skipped":false}"""))))
        // ohne „last“ gibt es nichts zu zeigen
        assertNull(tdEvent(tdView(state("do", 3, dare)), tdView(state("choose", 4))))
    }

    @Test fun `Eine geheime Karte hat keinen Text, die uebersprungene der anderen auch nicht`() {
        val hidden = tdView(state("do", 3, """{"type":"dare","hidden":true}"""))
        assertEquals("dare", hidden.cardType)
        assertNull(hidden.cardText)
        assertTrue(hidden.cardHidden)
        assertTrue(!tdView(state("do", 3, dare)).cardHidden)
        assertTrue(!tdView(state("choose", 3)).cardHidden)
        val last = tdView(state("choose", 4, last = """{"type":"dare","seat":1,"skipped":true,"hidden":true}""")).last!!
        assertNull(last.text)
        assertEquals(1, last.seat)
        // erledigt und geheim gezogen: die Karte fliegt ohne Text weg, der Text steht danach nur in „last“
        val done = tdView(state("choose", 4, "null", "[1,1]", "[0,0]", """{"type":"dare","text":"Eine Umarmung.","seat":1,"skipped":false}"""))
        assertEquals(TdEvent.Finished(1, false, "dare", null), tdEvent(hidden, done))
        assertEquals("Eine Umarmung.", done.last!!.text)
    }

    @Test fun `Uebrige Ueberspringen zaehlt je Platz`() {
        val v = tdView(state("do", 1, dare, skips = "[3,1]"))
        assertEquals(0, skipsLeft(v, 0))
        assertEquals(2, skipsLeft(v, 1))
        assertTrue(skipsLeft(v, 7) >= 0)
    }

    @Test fun `Wahrheit oder Pflicht steht im Kartenlook, Zeichnen auch`() {
        assertTrue(GameKind.TRUTHDARE.cardLook)
        assertTrue(GameKind.DRAW.cardLook)
        assertNotNull(GameKind.entries.firstOrNull { !it.cardLook })
    }
}
