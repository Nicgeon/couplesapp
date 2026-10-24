package de.nicgeon.couplesapp.games

import de.nicgeon.couplesapp.TestStrings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class KnowMeLogicTest {
    @Before fun strings() = TestStrings.install()

    private val qs = """[{"t":"choice","q":"Was machst du?","o":"Was macht {name}?","a":["A","B","C"]},{"t":"gauge","q":"Wie sehr?","o":"Wie sehr mag {name}?","e":["Gar nicht","Sehr"]},{"t":"rank","q":"Ordne.","o":"Wie ordnet {name}?","a":["a","b","c","d"]},
        {"t":"rank","q":"Ordne 2.","o":"Wie ordnet {name} 2?","a":["a","b","c","d"]},{"t":"choice","q":"Q5","o":"O5","a":["A","B"]},{"t":"gauge","q":"Q6","o":"O6","e":["x","y"]}]"""
    private fun nulls() = List(6) { "null" }.joinToString(",", "[", "]")
    private fun state(phase: String, ans: String = nulls(), guess: String = nulls(), pts: String = nulls(), answered: String = "[false,false,false,false,false,false]", guessed: String = "[false,false,false,false,false,false]", extra: String = ""): JsonObject =
        Json.parseToJsonElement("""{"lang":"de","first":1,"phase":"$phase","qs":$qs,"answered":$answered,"guessed":$guessed,"ans":$ans,"guess":$guess,"pts":$pts$extra}""").jsonObject

    private fun view(s: JsonObject) = knowView(s)!!

    @Test fun `Der Stand wird gelesen, ein Spiel nach den alten Regeln nicht`() {
        val v = view(state("answer1"))
        assertEquals(6, v.qs.size)
        assertEquals(listOf(KnowKind.CHOICE, KnowKind.GAUGE, KnowKind.RANK, KnowKind.RANK, KnowKind.CHOICE, KnowKind.GAUGE), v.qs.map { it.kind })
        assertEquals("Was macht Ben?", v.qs[0].aboutOther("Ben"))
        assertEquals(listOf("Gar nicht", "Sehr"), v.qs[1].ends)
        assertNull(knowView(Json.parseToJsonElement("""{"legacy":true,"scores":[3,2]}""").jsonObject))
        assertNull(knowView(JsonObject(emptyMap())))
        assertNull(knowView(Json.parseToJsonElement("""{"qs":[{"t":"quatsch","q":"x","o":"y"}]}""").jsonObject))
    }

    @Test fun `Wer antwortet und wer raet`() {
        val v = view(state("answer1"))
        assertEquals(1, v.answerer(0)); assertEquals(1, v.answerer(2)); assertEquals(0, v.guesser(1))
        assertEquals(0, v.answerer(3)); assertEquals(0, v.answerer(5)); assertEquals(1, v.guesser(4))
    }

    @Test fun `Die Ansicht folgt der Phase und dem Platz`() {
        // Platz 1 beginnt: antwortet die ersten drei, Platz 0 wartet
        assertEquals(KnowStage.Answer(0), knowStage(view(state("answer1")), 1, null, false))
        assertEquals(KnowStage.WaitAnswer, knowStage(view(state("answer1")), 0, null, false))
        // Dann raet Platz 0 die naechste offene Frage, Platz 1 wartet
        val g1 = state("guess1", guessed = "[true,false,false,false,false,false]")
        assertEquals(KnowStage.Guess(1), knowStage(view(g1), 0, null, false))
        assertEquals(KnowStage.WaitGuess, knowStage(view(g1), 1, null, false))
        // Wechsel: Platz 0 sieht erst die Karte, nach dem Tippen auf „Los“ seine Fragen; Platz 1 wartet
        val a2 = state("answer2", guessed = "[true,true,true,false,false,false]")
        assertEquals(KnowStage.Switch, knowStage(view(a2), 0, null, false))
        assertEquals(KnowStage.Answer(3), knowStage(view(a2), 0, null, true))
        assertEquals(KnowStage.WaitAnswer, knowStage(view(a2), 1, null, false))
        // Zweite Raterunde: Platz 1 raet, Platz 0 wartet
        val g2 = state("guess2", guessed = "[true,true,true,true,false,false]")
        assertEquals(KnowStage.Guess(4), knowStage(view(g2), 1, null, false))
        assertEquals(KnowStage.WaitGuess, knowStage(view(g2), 0, null, false))
        assertEquals(KnowStage.Result, knowStage(view(state("over")), 0, null, false))
    }

    @Test fun `Die Aufloesung eines Tipps bleibt stehen, bis man weiter tippt`() {
        val g1 = state("guess1", guessed = "[true,false,false,false,false,false]")
        assertEquals(KnowStage.Reveal(0), knowStage(view(g1), 0, 0, false))
        // Eine Aufloesung gibt es nur fuer meine eigenen, schon getippten Fragen
        assertEquals(KnowStage.Guess(1), knowStage(view(g1), 0, 1, false))
        assertEquals(KnowStage.WaitGuess, knowStage(view(g1), 1, 0, false))
        // Nach dem letzten Tipp der Partie zeigt sie sich vor dem Ergebnis
        val over = state("over", guessed = "[true,true,true,true,true,true]")
        assertEquals(KnowStage.Reveal(5), knowStage(view(over), 1, 5, false))
        assertEquals(KnowStage.Result, knowStage(view(over), 1, null, false))
    }

    @Test fun `Der Entwurf einer Antwort ist erst vollstaendig, wenn er passt`() {
        assertNull(draftValue(KnowKind.CHOICE, 3, ""))
        assertEquals(JsonPrimitive(2), draftValue(KnowKind.CHOICE, 3, "2"))
        assertNull(draftValue(KnowKind.CHOICE, 3, "3"))
        assertEquals(JsonPrimitive(4), draftValue(KnowKind.GAUGE, 0, "4"))
        assertNull(draftValue(KnowKind.GAUGE, 0, "0"))
        assertNull(draftValue(KnowKind.GAUGE, 0, "6"))
        assertNull(draftValue(KnowKind.RANK, 4, "2,0"))
        assertNull(draftValue(KnowKind.RANK, 4, "0,0,1,2"))
        assertEquals(JsonArray(listOf(2, 0, 3, 1).map { JsonPrimitive(it) }), draftValue(KnowKind.RANK, 4, "2,0,3,1"))
    }

    @Test fun `Die Rangfolge wird der Reihe nach angetippt, ein zweiter Tipp nimmt das Ding wieder weg`() {
        var order = emptyList<Int>()
        order = rankTap(order, 2); order = rankTap(order, 0); order = rankTap(order, 3)
        assertEquals(listOf(2, 0, 3), order)
        // Das mittlere wieder antippen: es und alles danach fliegen raus
        assertEquals(listOf(2), rankTap(order, 0))
        assertEquals(listOf(2, 0, 3, 1), rankTap(order, 1))
        assertEquals(emptyList<Int>(), rankDraft(""))
        assertEquals(listOf(2, 0), rankDraft("2,0"))
    }

    @Test fun `Die Wertung ist dieselbe wie auf dem Server`() {
        fun order(vararg v: Int) = JsonArray(v.map { JsonPrimitive(it) })
        assertEquals(2, knowPoints(KnowKind.CHOICE, JsonPrimitive(1), JsonPrimitive(1)))
        assertEquals(0, knowPoints(KnowKind.CHOICE, JsonPrimitive(1), JsonPrimitive(0)))
        assertEquals(2, knowPoints(KnowKind.GAUGE, JsonPrimitive(3), JsonPrimitive(3)))
        assertEquals(1, knowPoints(KnowKind.GAUGE, JsonPrimitive(3), JsonPrimitive(2)))
        assertEquals(0, knowPoints(KnowKind.GAUGE, JsonPrimitive(1), JsonPrimitive(3)))
        assertEquals(2, knowPoints(KnowKind.RANK, order(0, 1, 2, 3), order(0, 1, 2, 3)))
        assertEquals(1, knowPoints(KnowKind.RANK, order(0, 1, 2, 3), order(0, 2, 1, 3)))
        assertEquals(0, knowPoints(KnowKind.RANK, order(0, 1, 2, 3), order(1, 2, 3, 0)))
    }

    @Test fun `Antworten als Text und der Ausgang`() {
        val v = view(state("over"))
        assertEquals("B", knowValueText(v.qs[0], JsonPrimitive(1)))
        assertEquals("4", knowValueText(v.qs[1], JsonPrimitive(4)))
        assertEquals("c › a › d › b", knowValueText(v.qs[2], JsonArray(listOf(2, 0, 3, 1).map { JsonPrimitive(it) })))
        assertEquals("", knowValueText(v.qs[0], null))
        assertEquals(KnowOutcome.WIN, knowOutcome(4, 2)); assertEquals(KnowOutcome.LOSE, knowOutcome(1, 5)); assertEquals(KnowOutcome.DRAW, knowOutcome(3, 3))
    }

    @Test fun `Meine Punkte sind die Punkte meiner Tipps, am Ende vom Server`() {
        // Platz 0 hat die ersten drei getippt: 2 + 1 + 0
        val mid = view(state("answer2", pts = "[2,1,0,null,null,null]", guessed = "[true,true,true,false,false,false]"))
        assertEquals(3, mid.myScore(0)); assertEquals(0, mid.myScore(1))
        val done = view(state("over", pts = "[2,1,0,2,0,0]", extra = ""","scores":[2,3]"""))
        assertEquals(2, done.myScore(0)); assertEquals(3, done.myScore(1))
        assertNotNull(done.scores)
        assertTrue(done.over)
    }
}
