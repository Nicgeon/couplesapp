package com.couplesapp

import com.couplesapp.games.Battleship
import com.couplesapp.games.DrawGuess
import com.couplesapp.games.GameEngine
import com.couplesapp.games.GameRegistry
import com.couplesapp.games.KnowMe
import com.couplesapp.games.Memory
import com.couplesapp.games.Outcome
import com.couplesapp.games.TruthOrDare
import com.couplesapp.games.WordleDuel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun obj(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject
private fun GameEngine.mv(state: JsonObject, seat: Int, json: String, rng: Random = Random(3)): Outcome = move(state, seat, obj(json), rng)
private fun Outcome.ok(): Outcome.Applied = this as? Outcome.Applied ?: error("abgelehnt: $this")
private fun Outcome.rejected() = assertTrue(this is Outcome.Rejected, "hätte abgelehnt werden müssen: $this")

class GameEnginesTest {
    private val none = JsonObject(emptyMap())

    @Test fun `Alle acht Spiele sind registriert`() {
        assertEquals(setOf("tictactoe", "connect4", "battleship", "memory", "draw", "wordle", "truthdare", "knowme"), GameRegistry.kinds)
    }

    // ---------------------------------------------------------------- Schiffe versenken

    private val fleetA = """[{"x":0,"y":0,"len":5,"h":true},{"x":0,"y":2,"len":4,"h":true},{"x":0,"y":4,"len":3,"h":true},{"x":0,"y":6,"len":3,"h":true},{"x":0,"y":8,"len":2,"h":true}]"""
    private val fleetB = """[{"x":9,"y":0,"len":5,"h":false},{"x":7,"y":0,"len":4,"h":false},{"x":5,"y":0,"len":3,"h":false},{"x":3,"y":0,"len":3,"h":false},{"x":1,"y":0,"len":2,"h":false}]"""

    private fun ready(): JsonObject {
        var s = Battleship.create(none, "de", Random(1)).state
        s = Battleship.mv(s, 0, """{"type":"ready","ships":$fleetA}""").ok().state
        return Battleship.mv(s, 1, """{"type":"ready","ships":$fleetB}""").ok().state
    }

    @Test fun `Schiffe - die Flotte muss genau passen`() {
        val s = Battleship.create(none, "de", Random(1)).state
        Battleship.mv(s, 0, """{"type":"ready","ships":[]}""").rejected()
        // ueberlappend
        Battleship.mv(s, 0, """{"type":"ready","ships":[{"x":0,"y":0,"len":5,"h":true},{"x":0,"y":0,"len":4,"h":false},{"x":0,"y":4,"len":3,"h":true},{"x":0,"y":6,"len":3,"h":true},{"x":0,"y":8,"len":2,"h":true}]}""").rejected()
        // ragt ueber den Rand
        Battleship.mv(s, 0, """{"type":"ready","ships":[{"x":8,"y":0,"len":5,"h":true},{"x":0,"y":2,"len":4,"h":true},{"x":0,"y":4,"len":3,"h":true},{"x":0,"y":6,"len":3,"h":true},{"x":0,"y":8,"len":2,"h":true}]}""").rejected()
        // falsche Laengen
        Battleship.mv(s, 0, """{"type":"ready","ships":[{"x":0,"y":0,"len":5,"h":true},{"x":0,"y":2,"len":5,"h":true},{"x":0,"y":4,"len":3,"h":true},{"x":0,"y":6,"len":3,"h":true},{"x":0,"y":8,"len":2,"h":true}]}""").rejected()
        Battleship.mv(s, 0, """{"type":"fire","x":1,"y":1}""").rejected()
    }

    @Test fun `Schiffe - beide fertig, dann beginnt der Kampf, die Flotte des anderen bleibt geheim`() {
        var s = Battleship.create(none, "de", Random(1)).state
        val first = Battleship.mv(s, 0, """{"type":"ready","ships":$fleetA}""").ok()
        assertEquals(1, first.turn)
        s = first.state
        Battleship.mv(s, 0, """{"type":"ready","ships":$fleetA}""").rejected()
        val both = Battleship.mv(s, 1, """{"type":"ready","ships":$fleetB}""").ok()
        assertEquals("battle", both.state["phase"]!!.jsonPrimitive.content)
        val view0 = Battleship.view(both.state, 0)
        assertEquals(5, view0["myShips"]!!.jsonArray.size)
        assertEquals(JsonNull, view0["enemyShips"])
        assertFalse(view0.toString().contains("\"x\":9"), "die Flotte des anderen darf nicht auftauchen")
    }

    @Test fun `Schiffe - Treffer, Wasser, doppelt schiessen und Sieg`() {
        var s = ready()
        // Platz 0 schiesst auf Wasser, Platz 1 auf ein Schiff von 0
        s = Battleship.mv(s, 0, """{"type":"fire","x":0,"y":9}""").ok().state
        assertEquals(false, Battleship.view(s, 0)["myShots"]!!.jsonArray[0].jsonObject["hit"]!!.jsonPrimitive.content.toBoolean())
        s = Battleship.mv(s, 1, """{"type":"fire","x":0,"y":0}""").ok().state
        assertTrue(Battleship.view(s, 1)["myShots"]!!.jsonArray[0].jsonObject["hit"]!!.jsonPrimitive.content.toBoolean())
        Battleship.mv(s, 0, """{"type":"fire","x":0,"y":9}""").rejected()
        Battleship.mv(s, 0, """{"type":"fire","x":10,"y":0}""").rejected()
        // Platz 0 versenkt alle Schiffe von 1 (Spalten 9, 7, 5, 3 und 1), Platz 1 schiesst dazwischen daneben
        val targets = mutableListOf<Pair<Int, Int>>()
        for ((x, len) in listOf(9 to 5, 7 to 4, 5 to 3, 3 to 3, 1 to 2)) for (y in 0 until len) targets.add(x to y)
        var last: Outcome.Applied? = null
        var wrong = 1
        for ((i, t) in targets.withIndex()) {
            val r0 = Battleship.mv(s, 0, """{"type":"fire","x":${t.first},"y":${t.second}}""").ok()
            s = r0.state; last = r0
            if (r0.result != null) break
            s = Battleship.mv(s, 1, """{"type":"fire","x":${9 - (wrong % 5)},"y":${5 + wrong / 5}}""").ok().state
            wrong++
        }
        assertEquals(0, last!!.result?.winner)
        val over = Battleship.view(s, 1)
        assertTrue(over["enemyShips"] != JsonNull, "nach dem Ende liegt die Flotte offen")
    }

    @Test fun `Schiffe - ein versenktes Schiff liegt offen, ein getroffenes noch nicht`() {
        var s = ready()
        s = Battleship.mv(s, 0, """{"type":"fire","x":1,"y":0}""").ok().state
        s = Battleship.mv(s, 1, """{"type":"fire","x":5,"y":5}""").ok().state
        assertEquals(0, Battleship.view(s, 0)["sunk"]!!.jsonArray.size)
        s = Battleship.mv(s, 0, """{"type":"fire","x":1,"y":1}""").ok().state
        assertEquals(1, Battleship.view(s, 0)["sunk"]!!.jsonArray.size)
    }

    // ---------------------------------------------------------------- Memory

    @Test fun `Memory - Symbole als Ersatz, Fotos wenn genug da sind`() {
        val symbols = Memory.create(none, "de", Random(2)).state
        assertEquals("symbols", symbols["deckKind"]!!.jsonPrimitive.content)
        assertEquals(16, symbols["deck"]!!.jsonArray.size)
        val photos = JsonObject(mapOf("photos" to JsonArray((1..9).map { JsonPrimitive("foto-$it") })))
        val withPhotos = Memory.create(photos, "de", Random(2)).state
        assertEquals("photos", withPhotos["deckKind"]!!.jsonPrimitive.content)
        assertEquals(8, withPhotos["deck"]!!.jsonArray.map { it.jsonPrimitive.content }.distinct().size)
        // zu wenige Fotos: Symbole
        val few = Memory.create(JsonObject(mapOf("photos" to JsonArray((1..5).map { JsonPrimitive("foto-$it") }))), "de", Random(2)).state
        assertEquals("symbols", few["deckKind"]!!.jsonPrimitive.content)
    }

    private fun pairIndexes(state: JsonObject): List<Pair<Int, Int>> {
        val deck = state["deck"]!!.jsonArray.map { it.jsonPrimitive.content }
        return deck.indices.groupBy { deck[it] }.values.map { it[0] to it[1] }
    }

    @Test fun `Memory - ein Treffer bleibt liegen und derselbe Platz spielt weiter`() {
        val created = Memory.create(none, "de", Random(2))
        val seat = created.turn!!
        val (a, b) = pairIndexes(created.state).first()
        var out = Memory.mv(created.state, seat, """{"i":$a}""").ok()
        assertEquals(seat, out.turn)
        out = Memory.mv(out.state, seat, """{"i":$b}""").ok()
        assertEquals(seat, out.turn, "nach einem Treffer geht es weiter")
        assertEquals(listOf(1, 0), listOf(out.state["scores"]!!.jsonArray[seat].jsonPrimitive.content.toInt(), out.state["scores"]!!.jsonArray[1 - seat].jsonPrimitive.content.toInt()))
        Memory.mv(out.state, seat, """{"i":$a}""").rejected()
    }

    @Test fun `Memory - ein Fehlgriff bleibt fuer den Naechsten sichtbar, bis er seine erste Karte waehlt`() {
        val created = Memory.create(none, "de", Random(2))
        val seat = created.turn!!
        val pairs = pairIndexes(created.state)
        val x = pairs[0].first; val y = pairs[1].first
        var out = Memory.mv(created.state, seat, """{"i":$x}""").ok()
        out = Memory.mv(out.state, seat, """{"i":$y}""").ok()
        assertEquals(1 - seat, out.turn)
        val seen = Memory.view(out.state, 1 - seat)["faces"]!!.jsonArray
        assertTrue(seen[x] != JsonNull && seen[y] != JsonNull, "der Fehlgriff liegt offen")
        assertEquals(14, seen.count { it == JsonNull })
        val next = Memory.mv(out.state, 1 - seat, """{"i":${pairs[2].first}}""").ok()
        assertEquals(JsonNull, Memory.view(next.state, seat)["faces"]!!.jsonArray[x], "danach wieder zugedeckt")
    }

    @Test fun `Memory - die verdeckten Karten stehen nie in der Ansicht`() {
        val state = Memory.create(none, "de", Random(2)).state
        val view = Memory.view(state, 0)
        assertTrue(view["faces"]!!.jsonArray.all { it == JsonNull })
        assertFalse(view.toString().contains("heart"))
    }

    @Test fun `Memory - alle Paare gefunden beendet das Spiel mit dem hoeheren Stand`() {
        val created = Memory.create(none, "de", Random(2))
        var state = created.state
        val seat = created.turn!!
        var last: Outcome.Applied? = null
        for ((a, b) in pairIndexes(state)) {
            state = Memory.mv(state, seat, """{"i":$a}""").ok().state
            last = Memory.mv(state, seat, """{"i":$b}""").ok(); state = last.state
        }
        assertEquals(seat, last!!.result?.winner)
    }

    // ---------------------------------------------------------------- Zeichnen und Raten

    private fun draw(): Pair<JsonObject, Int> { val c = DrawGuess.create(none, "de", Random(5)); return c.state to c.turn!! }
    private val picture = "0".repeat(100) + "1".repeat(20) + "0".repeat(136)

    @Test fun `Zeichnen - nur die Zeichnende kennt Auswahl und Wort`() {
        val (state, drawer) = draw()
        assertEquals(3, DrawGuess.view(state, drawer)["choices"]!!.jsonArray.size)
        assertEquals(JsonNull, DrawGuess.view(state, 1 - drawer)["choices"])
        val picked = DrawGuess.mv(state, drawer, """{"type":"pick","i":1}""").ok()
        assertTrue(DrawGuess.view(picked.state, drawer)["word"] != JsonNull)
        val guesserView = DrawGuess.view(picked.state, 1 - drawer).toString()
        assertEquals(JsonNull, DrawGuess.view(picked.state, 1 - drawer)["word"])
        assertFalse(guesserView.contains(picked.state["word"]!!.jsonPrimitive.content), "das Wort darf nicht im Zustand der Ratenden stehen")
    }

    @Test fun `Zeichnen - Bilder muessen gueltig und nicht leer sein`() {
        val (state, drawer) = draw()
        var s = DrawGuess.mv(state, drawer, """{"type":"pick","i":0}""").ok().state
        DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"abc"}""").rejected()
        DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"${"0".repeat(256)}"}""").rejected()
        DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"${"z".repeat(256)}"}""").rejected()
        DrawGuess.mv(s, 1 - drawer, """{"type":"draw","pixels":"$picture"}""").rejected()
        s = DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"$picture"}""").ok().state
        assertEquals("guess", s["phase"]!!.jsonPrimitive.content)
    }

    @Test fun `Zeichnen - erraten bringt Punkte, drei Fehlversuche beenden die Runde`() {
        val (state, drawer) = draw()
        val guesser = 1 - drawer
        var s = DrawGuess.mv(state, drawer, """{"type":"pick","i":0}""").ok().state
        val word = s["word"]!!.jsonPrimitive.content
        s = DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"$picture"}""").ok().state
        DrawGuess.mv(s, drawer, """{"type":"guess","text":"$word"}""").rejected()
        var out = DrawGuess.mv(s, guesser, """{"type":"guess","text":"falsch"}""").ok()
        assertEquals(guesser, out.turn)
        out = DrawGuess.mv(out.state, guesser, """{"type":"guess","text":"${word.uppercase()}"}""").ok()
        assertEquals(1, out.state["round"]!!.jsonPrimitive.content.toInt())
        // Zweiter Versuch: 4 - 2 = 2 Punkte fuer die Ratende, einer fuer die Zeichnende
        assertEquals(2, out.state["scores"]!!.jsonArray[guesser].jsonPrimitive.content.toInt())
        assertEquals(1, out.state["scores"]!!.jsonArray[drawer].jsonPrimitive.content.toInt())
    }

    @Test fun `Zeichnen - drei falsche Tipps geben keine Punkte und der Wechsel kommt`() {
        val (state, drawer) = draw()
        val guesser = 1 - drawer
        var s = DrawGuess.mv(state, drawer, """{"type":"pick","i":0}""").ok().state
        s = DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"$picture"}""").ok().state
        repeat(2) { s = DrawGuess.mv(s, guesser, """{"type":"guess","text":"nix$it"}""").ok().state }
        val out = DrawGuess.mv(s, guesser, """{"type":"guess","text":"nix9"}""").ok()
        assertEquals(1, out.state["round"]!!.jsonPrimitive.content.toInt())
        assertEquals(guesser, out.turn, "in der naechsten Runde zeichnet die andere Person")
        assertEquals(listOf(0, 0), out.state["scores"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals(false, out.state["last"]!!.jsonObject["solved"]!!.jsonPrimitive.content.toBoolean())
    }

    @Test fun `Zeichnen - der Vergleich ignoriert Gross- und Kleinschreibung, Akzente und Artikel`() {
        assertEquals("hund", DrawGuess.normalize("  Der Hund! "))
        assertEquals("eis", DrawGuess.normalize("Ein Eis"))
        assertEquals("ice cream", DrawGuess.normalize("The Ice-Cream".replace("-", " ")))
        assertEquals("schluessel", DrawGuess.normalize("Schlüssel".replace("ü", "ue")))
        assertEquals("cafe", DrawGuess.normalize("Café"))
        assertEquals("a", DrawGuess.normalize("a"))
    }

    @Test fun `Zeichnen - nach vier Runden ist Schluss`() {
        var (state, drawer) = draw()
        var last: Outcome.Applied? = null
        repeat(DrawGuess.ROUNDS) { round ->
            val d = DrawGuess.drawerOf(state["first"]!!.jsonPrimitive.content.toInt(), round)
            state = DrawGuess.mv(state, d, """{"type":"pick","i":0}""").ok().state
            val word = state["word"]!!.jsonPrimitive.content
            state = DrawGuess.mv(state, d, """{"type":"draw","pixels":"$picture"}""").ok().state
            last = DrawGuess.mv(state, 1 - d, """{"type":"guess","text":"$word"}""").ok()
            state = last!!.state
        }
        assertNotNull(last!!.result)
        assertNull(last!!.result!!.winner, "gleich viele Punkte: unentschieden")
        assertEquals("over", state["phase"]!!.jsonPrimitive.content)
    }

    // ---------------------------------------------------------------- Woerter-Duell

    @Test fun `Wordle - Farben mit doppelten Buchstaben`() {
        assertEquals("ccccc", WordleDuel.feedback("HERZE", "HERZE"))
        assertEquals("aaaaa", WordleDuel.feedback("HERZE", "TUNDI"))
        // Ein Buchstabe, der im Ziel steht, aber woanders: p
        assertEquals("aaaap", WordleDuel.feedback("HERZE", "TISCH"))
        // Alle Buchstaben vorhanden, nur das letzte E am richtigen Platz
        assertEquals("ppppc", WordleDuel.feedback("LIEBE", "BEILE"))
        // Das Ziel hat nur ein E: Das richtig stehende E zaehlt, ein zweites im Tipp ist leer
        assertEquals("aacaa", WordleDuel.feedback("ABERT", "XXEXX"))
        assertEquals("paaaa", WordleDuel.feedback("ABERT", "EEXXX"))
        // Ein richtig stehender Buchstabe verbraucht sein Vorkommen: Das zweite B im Tipp ist leer
        assertEquals("acaaa", WordleDuel.feedback("ABCDE", "BBXXX"))
    }

    private fun wordle(): Pair<JsonObject, Int> { val c = WordleDuel.create(none, "de", Random(9)); return c.state to c.turn!! }

    @Test fun `Wordle - abwechselnd, nur Woerter aus fuenf Buchstaben`() {
        val (state, first) = wordle()
        WordleDuel.mv(state, first, """{"word":"ABC"}""").rejected()
        WordleDuel.mv(state, first, """{"word":"AB1DE"}""").rejected()
        WordleDuel.mv(state, first, """{"word":"STRASSE"}""").rejected()
        val out = WordleDuel.mv(state, first, """{"word":"tisch"}""").ok()
        assertEquals(1 - first, out.turn)
    }

    @Test fun `Wordle - der Gegner sieht nur Farben, bis das Spiel vorbei ist`() {
        val (state, first) = wordle()
        val out = WordleDuel.mv(state, first, """{"word":"TISCH"}""").ok()
        val theirs = WordleDuel.view(out.state, 1 - first)["theirs"]!!.jsonArray[0].jsonObject
        assertEquals("?????", theirs["w"]!!.jsonPrimitive.content)
        assertEquals(5, theirs["f"]!!.jsonPrimitive.content.length)
        assertEquals(JsonNull, WordleDuel.view(out.state, first)["target"])
    }

    @Test fun `Wordle - das Zielwort gewinnt sofort, sonst sechs Versuche je Person`() {
        val (state, first) = wordle()
        val target = state["target"]!!.jsonPrimitive.content
        val win = WordleDuel.mv(state, first, """{"word":"$target"}""").ok()
        assertEquals(first, win.result?.winner)
        assertEquals(target, WordleDuel.view(win.state, 1 - first)["target"]!!.jsonPrimitive.content)

        var s = state
        var seat = first
        var last: Outcome.Applied? = null
        repeat(12) { last = WordleDuel.mv(s, seat, """{"word":"XXXXX"}""").ok(); s = last!!.state; seat = 1 - seat }
        assertNotNull(last!!.result)
        assertNull(last!!.result!!.winner)
        WordleDuel.mv(s, first, """{"word":"XXXXX"}""").rejected()
    }

    @Test fun `Wordle - die Listen haben nur gueltige Woerter`() {
        val de = com.couplesapp.games.WordLists.WORDLE_DE; val en = com.couplesapp.games.WordLists.WORDLE_EN
        assertTrue(de.all { WordleDuel.valid(it) }, de.filterNot { WordleDuel.valid(it) }.toString())
        assertTrue(en.all { WordleDuel.valid(it) }, en.filterNot { WordleDuel.valid(it) }.toString())
        assertTrue(de.size >= 50 && en.size >= 50)
    }

    // ---------------------------------------------------------------- Wahrheit oder Pflicht

    @Test fun `Wahrheit oder Pflicht - waehlen, erledigen, die andere Person ist dran`() {
        val c = TruthOrDare.create(none, "de", Random(4))
        val seat = c.turn!!
        TruthOrDare.mv(c.state, seat, """{"type":"done"}""").rejected()
        TruthOrDare.mv(c.state, seat, """{"type":"choose","pick":"mogeln"}""").rejected()
        val drawn = TruthOrDare.mv(c.state, seat, """{"type":"choose","pick":"truth"}""").ok()
        assertEquals("truth", drawn.state["card"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(seat, drawn.turn)
        val done = TruthOrDare.mv(drawn.state, seat, """{"type":"done"}""").ok()
        assertEquals(1 - seat, done.turn)
        assertEquals(1, done.state["done"]!!.jsonArray[seat].jsonPrimitive.content.toInt())
        assertEquals(JsonNull, done.state["card"])
    }

    @Test fun `Wahrheit oder Pflicht - hoechstens dreimal ueberspringen`() {
        var s = TruthOrDare.create(none, "en", Random(4)).state
        var seat = 0
        repeat(3) {
            s = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"dare"}""").ok().state
            s = TruthOrDare.mv(s, seat, """{"type":"skip"}""").ok().state
            seat = 1 - seat
            // die andere Person erledigt kurz, damit wieder die erste dran ist
            s = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"truth"}""").ok().state
            s = TruthOrDare.mv(s, seat, """{"type":"done"}""").ok().state
            seat = 1 - seat
        }
        s = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"dare"}""").ok().state
        TruthOrDare.mv(s, seat, """{"type":"skip"}""").rejected()
    }

    @Test fun `Wahrheit oder Pflicht - Karten wiederholen sich erst, wenn alle durch sind, und Ende ohne Sieger`() {
        var s = TruthOrDare.create(none, "de", Random(8)).state
        val seen = HashSet<String>()
        var seat = 0
        repeat(com.couplesapp.games.WordLists.TRUTH_DE.size) {
            s = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"truth"}""").ok().state
            assertTrue(seen.add(s["card"]!!.jsonObject["text"]!!.jsonPrimitive.content), "Wiederholung vor Ende des Stapels")
            s = TruthOrDare.mv(s, seat, """{"type":"done"}""").ok().state
            seat = 1 - seat
        }
        val again = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"truth"}""").ok()
        assertNotNull(again.state["card"])
        val end = TruthOrDare.mv(again.state, seat, """{"type":"end"}""").ok()
        assertTrue(end.result!!.cooperative)
        assertNull(end.result!!.winner)
    }

    @Test fun `Wahrheit oder Pflicht - Karten gibt es in beiden Sprachen`() {
        val l = com.couplesapp.games.WordLists
        assertTrue(l.TRUTH_DE.size >= 20 && l.DARE_DE.size >= 20 && l.TRUTH_EN.size >= 20 && l.DARE_EN.size >= 20)
        assertEquals(l.TRUTH_DE.size, l.TRUTH_EN.size); assertEquals(l.DARE_DE.size, l.DARE_EN.size)
    }

    // ---------------------------------------------------------------- Wer kennt wen besser?

    @Test fun `Wer kennt wen - sechs Fragen, beide spielen gleichzeitig`() {
        val c = KnowMe.create(none, "de", Random(6))
        assertEquals(6, c.state["qs"]!!.jsonArray.size)
        assertNull(c.turn)
        val prompts = c.state["qs"]!!.jsonArray.map { it.jsonObject["p"]!!.jsonPrimitive.content }
        assertEquals(6, prompts.distinct().size)
        assertFalse(prompts.any { it.contains("Nur für uns") })
    }

    @Test fun `Wer kennt wen - Antworten werden geprueft und bleiben bis zum Ende geheim`() {
        val c = KnowMe.create(none, "de", Random(6))
        KnowMe.mv(c.state, 0, """{"type":"answer","own":[0,0,0],"guess":[0,0,0]}""").rejected()
        KnowMe.mv(c.state, 0, """{"type":"answer","own":[0,0,0,0,0,9],"guess":[0,0,0,0,0,0]}""").rejected()
        val first = KnowMe.mv(c.state, 0, """{"type":"answer","own":[0,1,2,3,0,1],"guess":[0,0,0,0,0,0]}""").ok()
        assertNull(first.result)
        assertEquals(1, first.turn)
        KnowMe.mv(first.state, 0, """{"type":"answer","own":[0,1,2,3,0,1],"guess":[0,0,0,0,0,0]}""").rejected()
        // Platz 1 sieht Platz 0 noch nicht
        val view1 = KnowMe.view(first.state, 1)
        assertEquals(JsonNull, view1["theirs"])
        assertFalse(view1.toString().contains("\"own\":[0,1,2,3,0,1]"))
    }

    @Test fun `Wer kennt wen - richtig geratene Tipps zaehlen, der hoehere Stand gewinnt`() {
        val c = KnowMe.create(none, "de", Random(6))
        // 0 antwortet 0,1,2,3,0,1 und tippt fuer 1: alles 0; 1 antwortet 0,0,0,0,0,0 und tippt fuer 0: 0,1,2,3,0,0
        var s = KnowMe.mv(c.state, 0, """{"type":"answer","own":[0,1,2,3,0,1],"guess":[0,0,0,0,0,0]}""").ok().state
        val end = KnowMe.mv(s, 1, """{"type":"answer","own":[0,0,0,0,0,0],"guess":[0,1,2,3,0,0]}""").ok()
        // Platz 0 hat sechs Mal 0 getippt und Platz 1 hat sechs Mal 0 geantwortet: 6 Punkte. Platz 1 hat fuenf von sechs richtig.
        assertEquals(listOf(6, 5), end.state["scores"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals(0, end.result?.winner)
        assertTrue(KnowMe.view(end.state, 1)["theirs"] != JsonNull)
    }

    @Test fun `Wer kennt wen - die Fragen kommen aus der Sprache des Spiels`() {
        val en = KnowMe.create(none, "en", Random(6)).state["qs"]!!.jsonArray.map { it.jsonObject["p"]!!.jsonPrimitive.content }
        assertTrue(en.none { it.contains("Was ist") || it.contains("Wie ") }, en.toString())
    }
}
