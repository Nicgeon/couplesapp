package com.couplesapp

import com.couplesapp.games.Battleship
import com.couplesapp.games.DrawGuess
import com.couplesapp.games.GameEngine
import com.couplesapp.games.GameRegistry
import com.couplesapp.games.KnowMe
import com.couplesapp.games.KnowMeBank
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

    @Test fun `Schiffe - wer trifft, schiesst noch einmal, Wasser gibt den Zug ab`() {
        val s = ready()
        // Platz 0 trifft das Zweier-Schiff von 1 (Spalte 1), bleibt dran, versenkt es und bleibt wieder dran
        val hit = Battleship.mv(s, 0, """{"type":"fire","x":1,"y":0}""").ok()
        assertEquals(0, hit.turn)
        val sunk = Battleship.mv(hit.state, 0, """{"type":"fire","x":1,"y":1}""").ok()
        assertEquals(0, sunk.turn)
        // Wasser: jetzt ist Platz 1 dran
        val miss = Battleship.mv(sunk.state, 0, """{"type":"fire","x":0,"y":9}""").ok()
        assertEquals(1, miss.turn)
        // auch für Platz 1: Treffer behält den Zug
        assertEquals(1, Battleship.mv(miss.state, 1, """{"type":"fire","x":0,"y":0}""").ok().turn)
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
    /** Das Wort der laufenden Runde, wie es die Zeichnende in [lang] sieht (im Zustand steht nur die Nummer). */
    private fun wordOf(state: JsonObject, drawer: Int, lang: String = "de") = DrawGuess.view(state, drawer, lang)["word"]!!.jsonPrimitive.content

    @Test fun `Zeichnen - nur die Zeichnende kennt Auswahl und Wort`() {
        val (state, drawer) = draw()
        assertEquals(3, DrawGuess.view(state, drawer)["choices"]!!.jsonArray.size)
        assertEquals(JsonNull, DrawGuess.view(state, 1 - drawer)["choices"])
        val picked = DrawGuess.mv(state, drawer, """{"type":"pick","i":1}""").ok()
        val word = wordOf(picked.state, drawer)
        assertTrue(word.isNotEmpty())
        for (lang in listOf("de", "en")) {
            assertEquals(JsonNull, DrawGuess.view(picked.state, 1 - drawer, lang)["word"])
            val guesserView = DrawGuess.view(picked.state, 1 - drawer, lang).toString()
            assertFalse(guesserView.contains(wordOf(picked.state, drawer, lang)), "das Wort darf nicht in der Ansicht der Ratenden stehen")
        }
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
        val word = wordOf(s, drawer)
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
            val word = wordOf(state, d)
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

    @Test fun `Zeichnen - die Wortlisten beider Sprachen haben dieselben Woerter an derselben Stelle`() {
        val l = com.couplesapp.games.WordLists
        assertEquals(l.DRAW_DE.size, l.DRAW_EN.size)
        assertTrue(l.DRAW_DE.size >= 50)
        assertEquals(l.DRAW_DE.size, l.DRAW_DE.map { DrawGuess.normalize(it) }.distinct().size)
        assertEquals(l.DRAW_EN.size, l.DRAW_EN.map { DrawGuess.normalize(it) }.distinct().size)
        // Ein Tipp in der einen Sprache darf nicht ein anderes Wort der anderen treffen
        for (i in l.DRAW_DE.indices) for (j in l.DRAW_DE.indices) if (i != j) {
            assertFalse(DrawGuess.normalize(l.DRAW_DE[i]) == DrawGuess.normalize(l.DRAW_EN[j]), "${l.DRAW_DE[i]} trifft auch ${l.DRAW_EN[j]}")
        }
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
        // In der "do"-Phase dürfen beide ziehen (turn null)
        assertNull(drawn.turn)
        // Überspringen darf nur die aktive Person, „Geschafft“ nur die andere
        TruthOrDare.mv(drawn.state, 1 - seat, """{"type":"skip"}""").rejected()
        TruthOrDare.mv(drawn.state, seat, """{"type":"done"}""").rejected()
        val done = TruthOrDare.mv(drawn.state, 1 - seat, """{"type":"done"}""").ok()
        assertEquals(1 - seat, done.turn)
        assertEquals(1, done.state["done"]!!.jsonArray[seat].jsonPrimitive.content.toInt())
        assertEquals(JsonNull, done.state["card"])
    }

    @Test fun `Wahrheit oder Pflicht - Karten sieht die andere Person, nur geheime bleiben verborgen`() {
        val c = TruthOrDare.create(none, "de", Random(4))
        val seat = c.turn!!
        val drawn = TruthOrDare.mv(c.state, seat, """{"type":"choose","pick":"dare"}""").ok()
        fun withCard(i: Int) = JsonObject(drawn.state + ("card" to buildJsonObject { put("type", "dare"); put("i", i) }))
        // Normale Karte: beide sehen den Text, nichts ist verborgen
        val normal = withCard(0)
        for (s in 0..1) assertTrue(TruthOrDare.view(normal, s)["card"]!!.jsonObject["text"]!!.jsonPrimitive.content.isNotEmpty())
        assertNull(TruthOrDare.view(normal, 1 - seat)["card"]!!.jsonObject["hidden"])
        // Geheime Karte (Nummer in DARE_HIDDEN): nur die aktive Person sieht den Text
        val secret = withCard(com.couplesapp.games.WordLists.DARE_HIDDEN.first())
        assertTrue(TruthOrDare.view(secret, seat)["card"]!!.jsonObject["text"]!!.jsonPrimitive.content.isNotEmpty())
        val other = TruthOrDare.view(secret, 1 - seat)["card"]!!.jsonObject
        assertEquals("dare", other["type"]!!.jsonPrimitive.content)
        assertNull(other["text"])
        assertEquals("true", other["hidden"]!!.jsonPrimitive.content)
        // Nach dem Zug ist die Karte für beide lesbar; „Geschafft“ bestätigt die andere Person
        val text = TruthOrDare.view(secret, seat)["card"]!!.jsonObject["text"]!!.jsonPrimitive.content
        val done = TruthOrDare.mv(secret, 1 - seat, """{"type":"done"}""").ok()
        assertNull(done.state["actor"])
        for (s in 0..1) assertEquals(text, TruthOrDare.view(done.state, s)["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        // ein Spiel von vor dieser Regel (ohne „actor“) zeigt die Karte beiden
        val legacy = JsonObject(secret - "actor")
        for (s in 0..1) assertEquals(text, TruthOrDare.view(legacy, s)["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
    }

    @Test fun `Wahrheit oder Pflicht - hoechstens dreimal ueberspringen`() {
        var s = TruthOrDare.create(none, "en", Random(4)).state
        repeat(3) {
            // Platz 0 zieht und überspringt selbst
            s = TruthOrDare.mv(s, 0, """{"type":"choose","pick":"dare"}""").ok().state
            s = TruthOrDare.mv(s, 0, """{"type":"skip"}""").ok().state
            // nun ist 1 der Wähler: 1 zieht, 0 bestätigt – danach ist wieder 0 dran
            s = TruthOrDare.mv(s, 1, """{"type":"choose","pick":"truth"}""").ok().state
            s = TruthOrDare.mv(s, 0, """{"type":"done"}""").ok().state
        }
        s = TruthOrDare.mv(s, 0, """{"type":"choose","pick":"dare"}""").ok().state
        TruthOrDare.mv(s, 0, """{"type":"skip"}""").rejected()
    }

    @Test fun `Wahrheit oder Pflicht - Karten wiederholen sich erst, wenn alle durch sind, und Ende ohne Sieger`() {
        var s = TruthOrDare.create(none, "de", Random(8)).state
        val seen = HashSet<String>()
        var seat = 0
        repeat(com.couplesapp.games.WordLists.TRUTH_DE.size) {
            s = TruthOrDare.mv(s, seat, """{"type":"choose","pick":"truth"}""").ok().state
            assertTrue(seen.add(TruthOrDare.view(s, seat)["card"]!!.jsonObject["text"]!!.jsonPrimitive.content), "Wiederholung vor Ende des Stapels")
            s = TruthOrDare.mv(s, 1 - seat, """{"type":"done"}""").ok().state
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

    // ---------------------------------------------------------------- Wer kennt wen besser? (Raterunden)

    /** Die Fragen, wie sie die App (auf Deutsch) sieht: Im Zustand stehen nur ihre Nummern. */
    private fun qsOf(state: JsonObject) = KnowMe.view(state, 0)["qs"]!!.jsonArray.map { it.jsonObject }
    private fun typeOf(q: JsonObject) = q["t"]!!.jsonPrimitive.content
    /** Eine gültige Antwort je Frage: Auswahl 0, Regler 3, Rangfolge 0-1-2-3; [shift] verschiebt sie, damit sich Tipps unterscheiden lassen. */
    private fun valueOf(q: JsonObject, shift: Int = 0): String = when (typeOf(q)) {
        "choice" -> "${shift % q["a"]!!.jsonArray.size}"
        "gauge" -> "${3 + shift}"
        else -> (0..3).map { (it + shift) % 4 }.let { it.joinToString(",", "[", "]") }
    }
    private fun valuesOf(state: JsonObject, from: Int, shift: Int = 0) = (from until from + 3).joinToString(",", "[", "]") { valueOf(qsOf(state)[it], shift) }
    private fun answer(state: JsonObject, seat: Int, from: Int, shift: Int = 0) = KnowMe.mv(state, seat, """{"type":"answer","values":${valuesOf(state, from, shift)}}""").ok()
    private fun guess(state: JsonObject, seat: Int, q: Int, shift: Int = 0) = KnowMe.mv(state, seat, """{"type":"guess","q":$q,"value":${valueOf(qsOf(state)[q], shift)}}""").ok()

    @Test fun `Wer kennt wen - sechs Fragen in zwei Runden, je Runde Auswahl, Regler und Rangfolge, die eingeladene Person beginnt`() {
        val c = KnowMe.create(none, "de", Random(6))
        val qs = qsOf(c.state)
        assertEquals(6, qs.size)
        assertEquals(1, c.turn)
        assertEquals(setOf("choice", "gauge", "rank"), qs.take(3).map(::typeOf).toSet())
        assertEquals(setOf("choice", "gauge", "rank"), qs.drop(3).map(::typeOf).toSet())
        assertEquals(6, qs.map { it["q"]!!.jsonPrimitive.content }.distinct().size)
        assertTrue(qs.all { it["o"]!!.jsonPrimitive.content.contains("{name}") })
        // Der Anfangszustand verrät nichts: keine Antworten, keine Tipps
        val v = KnowMe.view(c.state, 0)
        assertEquals("answer1", v["phase"]!!.jsonPrimitive.content)
        assertTrue(v["ans"]!!.jsonArray.all { it == JsonNull } && v["guess"]!!.jsonArray.all { it == JsonNull })
    }

    @Test fun `Wer kennt wen - Antworten werden geprueft und nur der erwartete Platz darf ziehen`() {
        val c = KnowMe.create(none, "de", Random(6))
        val qs = qsOf(c.state)
        KnowMe.mv(c.state, 0, """{"type":"answer","values":${valuesOf(c.state, 0)}}""").rejected()          // falscher Platz
        KnowMe.mv(c.state, 1, """{"type":"answer","values":[0,0]}""").rejected()                              // zu wenige
        KnowMe.mv(c.state, 1, """{"type":"answer","values":[9,9,9]}""").rejected()                            // ausserhalb
        KnowMe.mv(c.state, 1, """{"type":"guess","q":0,"value":0}""").rejected()                              // noch nichts zu tippen
        KnowMe.mv(c.state, 1, """{"type":"unbekannt"}""").rejected()
        // Regler 0 oder 6 und eine Rangfolge mit doppelter Nummer sind ungueltig
        val bad = qs.take(3).joinToString(",", "[", "]") { when (typeOf(it)) { "gauge" -> "6"; "rank" -> "[0,0,1,2]"; else -> "0" } }
        KnowMe.mv(c.state, 1, """{"type":"answer","values":$bad}""").rejected()
        val first = answer(c.state, 1, 0)
        assertEquals(0, first.turn)
        assertNull(first.result)
        KnowMe.mv(first.state, 1, """{"type":"answer","values":${valuesOf(first.state, 0)}}""").rejected()   // schon geantwortet
    }

    @Test fun `Wer kennt wen - die Antwort bleibt geheim, bis sie getippt wurde, und dann sieht nur die ratende Person sie`() {
        val c = KnowMe.create(none, "de", Random(6))
        val a1 = answer(c.state, 1, 0)
        // Platz 0 rät: die Antworten von Platz 1 sind verdeckt
        val before = KnowMe.view(a1.state, 0)
        assertEquals("guess1", before["phase"]!!.jsonPrimitive.content)
        assertTrue((0..2).all { before["ans"]!!.jsonArray[it] == JsonNull })
        // Tipps muessen der Reihe nach kommen
        KnowMe.mv(a1.state, 0, """{"type":"guess","q":1,"value":${valueOf(qsOf(a1.state)[1])}}""").rejected()
        val g0 = guess(a1.state, 0, 0)
        assertEquals(0, g0.turn)   // dieselbe Person tippt weiter
        val seen = KnowMe.view(g0.state, 0)
        assertTrue(seen["ans"]!!.jsonArray[0] != JsonNull)         // die getippte Antwort ist aufgedeckt
        assertEquals(JsonNull, seen["ans"]!!.jsonArray[1])          // die naechste noch nicht
        assertTrue(seen["pts"]!!.jsonArray[0] != JsonNull)
        // Platz 1 sieht nur, wie viele getippt wurden, aber weder Tipp noch Punkte
        val mine = KnowMe.view(g0.state, 1)
        assertEquals(listOf(true, false, false), mine["guessed"]!!.jsonArray.take(3).map { it.jsonPrimitive.content.toBoolean() })
        assertTrue(mine["guess"]!!.jsonArray.all { it == JsonNull } && mine["pts"]!!.jsonArray.all { it == JsonNull })
        assertTrue((0..2).all { mine["ans"]!!.jsonArray[it] != JsonNull })   // die eigenen Antworten kennt man
        // Die Antworten der zweiten Runde gibt es noch nicht
        assertTrue((3..5).all { seen["ans"]!!.jsonArray[it] == JsonNull })
    }

    @Test fun `Wer kennt wen - nach dem dritten Tipp antwortet dieselbe Person gleich, danach rät die erste`() {
        val c = KnowMe.create(none, "de", Random(6))
        var s = answer(c.state, 1, 0)
        s = guess(s.state, 0, 0); s = guess(s.state, 0, 1)
        val third = guess(s.state, 0, 2)
        assertEquals(0, third.turn)
        assertEquals("answer2", KnowMe.view(third.state, 0)["phase"]!!.jsonPrimitive.content)
        // Platz 1 hat die erste Runde beantwortet und darf nicht schon wieder antworten oder tippen
        KnowMe.mv(third.state, 1, """{"type":"answer","values":${valuesOf(third.state, 3)}}""").rejected()
        val a2 = answer(third.state, 0, 3)
        assertEquals(1, a2.turn)
        assertEquals("guess2", KnowMe.view(a2.state, 1)["phase"]!!.jsonPrimitive.content)
        KnowMe.mv(a2.state, 0, """{"type":"guess","q":3,"value":${valueOf(qsOf(a2.state)[3])}}""").rejected()
        var t = guess(a2.state, 1, 3); t = guess(t.state, 1, 4)
        val end = guess(t.state, 1, 5)
        assertNull(end.turn)
        assertNotNull(end.result)
    }

    @Test fun `Wer kennt wen - Punkte 2 fuer richtig, 1 fuer knapp daneben, und der hoehere Stand gewinnt`() {
        val c = KnowMe.create(none, "de", Random(6))
        val qs = qsOf(c.state)
        // Platz 1 antwortet (Verschiebung 0), Platz 0 tippt dasselbe: volle Punkte (3 mal 2)
        var s = answer(c.state, 1, 0).state
        for (q in 0..2) s = guess(s, 0, q).state
        // Platz 0 antwortet (Verschiebung 0), Platz 1 tippt jeweils daneben (Verschiebung 1: Regler um eine Stufe, Rangfolge verschoben)
        s = answer(s, 0, 3).state
        var end: Outcome.Applied? = null
        for (q in 3..5) end = guess(s, 1, q, shift = 1).also { s = it.state }
        val scores = end!!.state.let { KnowMe.view(it, 0)["scores"]!!.jsonArray.map { e -> e.jsonPrimitive.content.toInt() } }
        assertEquals(6, scores[0])
        // Platz 1: je Frage nach Art; Auswahl um eins verschoben = 0 (bei zwei Antworten 1 statt 0 ist falsch), Regler 4 statt 3 = 1, Rangfolge 4er-Drehung = 0
        assertEquals(1, scores[1])
        assertEquals(0, end.result!!.winner)
        // Am Ende sehen beide alles
        val v = KnowMe.view(end.state, 1)
        assertTrue(v["ans"]!!.jsonArray.none { it == JsonNull } && v["guess"]!!.jsonArray.none { it == JsonNull })
        assertEquals(6, qs.size)
    }

    @Test fun `Wer kennt wen - die Wertung je Fragetyp`() {
        fun q(json: String) = obj(json)
        val choice = q("""{"t":"choice","a":["a","b","c"]}""")
        assertEquals(2, KnowMe.points(choice, JsonPrimitive(1), JsonPrimitive(1)))
        assertEquals(0, KnowMe.points(choice, JsonPrimitive(1), JsonPrimitive(2)))
        val gauge = q("""{"t":"gauge","e":["a","b"]}""")
        assertEquals(2, KnowMe.points(gauge, JsonPrimitive(3), JsonPrimitive(3)))
        assertEquals(1, KnowMe.points(gauge, JsonPrimitive(3), JsonPrimitive(4)))
        assertEquals(1, KnowMe.points(gauge, JsonPrimitive(3), JsonPrimitive(2)))
        assertEquals(0, KnowMe.points(gauge, JsonPrimitive(1), JsonPrimitive(3)))
        val rank = q("""{"t":"rank","a":["a","b","c","d"]}""")
        fun order(vararg v: Int) = JsonArray(v.map { JsonPrimitive(it) })
        assertEquals(2, KnowMe.points(rank, order(0, 1, 2, 3), order(0, 1, 2, 3)))
        assertEquals(1, KnowMe.points(rank, order(0, 1, 2, 3), order(0, 2, 1, 3)))    // ein Tausch
        assertEquals(1, KnowMe.points(rank, order(0, 1, 2, 3), order(1, 0, 2, 3)))
        assertEquals(0, KnowMe.points(rank, order(0, 1, 2, 3), order(1, 2, 3, 0)))    // alles verschoben
        assertEquals(0, KnowMe.points(rank, order(0, 1, 2, 3), order(3, 2, 1, 0)))
        // Gueltigkeit
        assertTrue(KnowMe.validValue(rank, order(3, 1, 2, 0)))
        assertFalse(KnowMe.validValue(rank, order(0, 0, 2, 3)))
        assertFalse(KnowMe.validValue(rank, order(0, 1, 2)))
        assertFalse(KnowMe.validValue(gauge, JsonPrimitive(0)))
        assertFalse(KnowMe.validValue(gauge, JsonPrimitive(6)))
        assertFalse(KnowMe.validValue(choice, JsonPrimitive(3)))
        assertFalse(KnowMe.validValue(choice, JsonPrimitive("1")))
    }

    @Test fun `Wer kennt wen - bei gleichem Stand unentschieden`() {
        val c = KnowMe.create(none, "de", Random(6))
        var s = answer(c.state, 1, 0).state
        for (q in 0..2) s = guess(s, 0, q).state
        s = answer(s, 0, 3).state
        var end: Outcome.Applied? = null
        for (q in 3..5) end = guess(s, 1, q).also { s = it.state }
        assertNull(end!!.result!!.winner)   // beide haben 6 Punkte
    }

    @Test fun `Wer kennt wen - Fragenvorrat in beiden Sprachen gleich aufgebaut und sauber`() {
        val de = KnowMeBank.de; val en = KnowMeBank.en
        assertEquals(de.size, en.size)
        assertEquals(de.map { it.type }, en.map { it.type })
        assertEquals(de.map { it.options.size }, en.map { it.options.size })
        for (bank in listOf(de, en)) {
            assertTrue(bank.count { it.type == "choice" } >= 20 && bank.count { it.type == "gauge" } >= 10 && bank.count { it.type == "rank" } >= 8)
            assertEquals(bank.size, bank.map { it.self }.distinct().size)
            bank.forEach { q ->
                assertTrue(q.self.isNotBlank() && q.other.contains("{name}"), q.toString())
                assertFalse(q.self.contains("{name}"), q.toString())
                when (q.type) {
                    "choice" -> assertTrue(q.options.size in 2..4 && q.options.distinct().size == q.options.size, q.toString())
                    "rank" -> assertTrue(q.options.size == 4 && q.options.distinct().size == 4, q.toString())
                    "gauge" -> assertTrue(q.ends.size == 2 && q.options.isEmpty(), q.toString())
                    else -> error("unbekannter Typ: ${q.type}")
                }
            }
        }
        assertEquals(de.map { it.ends.size }, en.map { it.ends.size })
    }

    @Test fun `Wer kennt wen - eine Partie nach den alten Regeln bleibt lesbar, wird aber nicht weitergespielt`() {
        val old = obj("""{"lang":"de","qs":[{"p":"Frage","o":["a","b"]}],"answers":[null,null],"scores":[3,2]}""")
        val v = KnowMe.view(old, 0)
        assertEquals("true", v["legacy"]!!.jsonPrimitive.content)
        assertEquals(listOf(3, 2), v["scores"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() })
        KnowMe.mv(old, 0, """{"type":"answer","values":[0,0,0]}""").rejected()
    }

    // ---------------------------------------------------------------- Sprache: Inhalte je Betrachter

    @Test fun `Nur das Woerter-Duell waehlt beim Einladen eine Sprache`() {
        assertTrue(WordleDuel.choosesLanguage)
        listOf("tictactoe", "connect4", "battleship", "memory", "draw", "truthdare", "knowme").forEach { assertFalse(GameRegistry.engine(it)!!.choosesLanguage, it) }
    }

    @Test fun `Wordle - das Wort ist in der gewaehlten Sprache`() {
        val de = WordleDuel.create(none, "de", Random(9)).state["target"]!!.jsonPrimitive.content
        val en = WordleDuel.create(none, "en", Random(9)).state["target"]!!.jsonPrimitive.content
        assertTrue(de in com.couplesapp.games.WordLists.WORDLE_DE)
        assertTrue(en in com.couplesapp.games.WordLists.WORDLE_EN)
        assertEquals("en", WordleDuel.view(WordleDuel.create(none, "en", Random(9)).state, 0)["lang"]!!.jsonPrimitive.content)
    }

    @Test fun `Zeichnen - das Wort steht nur als Nummer im Zustand und erscheint in der Sprache des Betrachters`() {
        val (state, drawer) = draw()
        val l = com.couplesapp.games.WordLists
        // Die Auswahl: dieselben drei Nummern, je Betrachter in seiner Sprache
        val deChoices = DrawGuess.view(state, drawer, "de")["choices"]!!.jsonArray.map { it.jsonPrimitive.content }
        val enChoices = DrawGuess.view(state, drawer, "en")["choices"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(deChoices.map { l.DRAW_DE.indexOf(it) }, enChoices.map { l.DRAW_EN.indexOf(it) })
        assertTrue(deChoices.all { it in l.DRAW_DE } && enChoices.all { it in l.DRAW_EN })
        val picked = DrawGuess.mv(state, drawer, """{"type":"pick","i":1}""").ok().state
        assertEquals(2, picked["v"]!!.jsonPrimitive.content.toInt())
        assertNull(picked["word"])
        val i = picked["wi"]!!.jsonPrimitive.content.toInt()
        assertEquals(l.DRAW_DE[i], wordOf(picked, drawer, "de"))
        assertEquals(l.DRAW_EN[i], wordOf(picked, drawer, "en"))
        assertFalse(picked.toString().contains(l.DRAW_DE[i]) && picked.toString().contains(l.DRAW_EN[i]), "der Zustand trägt keine Texte")
    }

    @Test fun `Zeichnen - ein Tipp gilt in beiden Sprachen, und die letzte Runde zeigt das Wort in der Sprache des Betrachters`() {
        val l = com.couplesapp.games.WordLists
        for (english in listOf(false, true)) {
            val (state, drawer) = draw()
            var s = DrawGuess.mv(state, drawer, """{"type":"pick","i":0}""").ok().state
            s = DrawGuess.mv(s, drawer, """{"type":"draw","pixels":"$picture"}""").ok().state
            val i = s["wi"]!!.jsonPrimitive.content.toInt()
            val out = DrawGuess.mv(s, 1 - drawer, """{"type":"guess","text":"${(if (english) l.DRAW_EN else l.DRAW_DE)[i]}"}""").ok()
            assertEquals("true", out.state["last"]!!.jsonObject["solved"]!!.jsonPrimitive.content, "english=$english")
            assertEquals(1, out.state["round"]!!.jsonPrimitive.content.toInt())
            for (seat in 0..1) {
                assertEquals(l.DRAW_DE[i], DrawGuess.view(out.state, seat, "de")["last"]!!.jsonObject["word"]!!.jsonPrimitive.content)
                assertEquals(l.DRAW_EN[i], DrawGuess.view(out.state, seat, "en")["last"]!!.jsonObject["word"]!!.jsonPrimitive.content)
            }
        }
    }

    @Test fun `Zeichnen - eine Partie von vor den Nummern behaelt ihre Woerter`() {
        val old = obj("""{"lang":"en","round":0,"first":0,"phase":"pick","choices":["cat","dog","sun"],"word":null,"pixels":null,"guesses":[],"scores":[0,0],"used":[],"last":null}""")
        // Die Auswahl bleibt, wie sie gespeichert wurde, in jeder App-Sprache
        assertEquals(listOf("cat", "dog", "sun"), DrawGuess.view(old, 0, "de")["choices"]!!.jsonArray.map { it.jsonPrimitive.content })
        var s = DrawGuess.mv(old, 0, """{"type":"pick","i":0}""").ok().state
        assertEquals("cat", s["word"]!!.jsonPrimitive.content)
        assertEquals("cat", DrawGuess.view(s, 0, "de")["word"]!!.jsonPrimitive.content)
        s = DrawGuess.mv(s, 0, """{"type":"draw","pixels":"$picture"}""").ok().state
        // Die deutsche Übersetzung gilt bei einer alten Partie nicht: Sie kennt nur das gespeicherte Wort
        val wrong = DrawGuess.mv(s, 1, """{"type":"guess","text":"Katze"}""").ok()
        assertEquals("guess", wrong.state["phase"]!!.jsonPrimitive.content)
        val right = DrawGuess.mv(wrong.state, 1, """{"type":"guess","text":"Cat"}""").ok()
        assertEquals("cat", DrawGuess.view(right.state, 1, "de")["last"]!!.jsonObject["word"]!!.jsonPrimitive.content)
        // Die nächste Auswahl ist wieder Text in der Sprache der Partie
        assertTrue(DrawGuess.view(right.state, right.turn!!, "de")["choices"]!!.jsonArray.all { it.jsonPrimitive.isString })
    }

    @Test fun `Wahrheit oder Pflicht - die Karte steht nur als Nummer im Zustand und erscheint in der Sprache des Betrachters`() {
        val l = com.couplesapp.games.WordLists
        val c = TruthOrDare.create(none, "de", Random(4))
        val seat = c.turn!!
        val drawn = TruthOrDare.mv(c.state, seat, """{"type":"choose","pick":"truth"}""").ok()
        val card = drawn.state["card"]!!.jsonObject
        assertNull(card["text"])
        val i = card["i"]!!.jsonPrimitive.content.toInt()
        assertEquals(l.TRUTH_DE[i], TruthOrDare.view(drawn.state, seat, "de")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertEquals(l.TRUTH_EN[i], TruthOrDare.view(drawn.state, seat, "en")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        // Die andere Person sieht die Karte jetzt ebenfalls (nur geheime Karten blieben verborgen) – als Text, nicht als Nummer
        for (lang in listOf("de", "en")) {
            val theirs = TruthOrDare.view(drawn.state, 1 - seat, lang)["card"]!!.jsonObject
            assertNull(theirs["i"]); assertNull(theirs["hidden"])
        }
        assertEquals(l.TRUTH_DE[i], TruthOrDare.view(drawn.state, 1 - seat, "de")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertEquals(l.TRUTH_EN[i], TruthOrDare.view(drawn.state, 1 - seat, "en")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        // Geschafft bestätigt die andere Person: der Text steht danach für beide in ihrer Sprache in „last“
        val done = TruthOrDare.mv(drawn.state, 1 - seat, """{"type":"done"}""").ok()
        assertEquals(l.TRUTH_DE[i], TruthOrDare.view(done.state, seat, "de")["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertEquals(l.TRUTH_EN[i], TruthOrDare.view(done.state, 1 - seat, "en")["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertNull(TruthOrDare.view(done.state, 1 - seat, "en")["last"]!!.jsonObject["i"])
        // Übersprungen (nur durch die aktive Person): der Text ist für beide lesbar
        val skipped = TruthOrDare.mv(drawn.state, seat, """{"type":"skip"}""").ok()
        assertEquals(l.TRUTH_EN[i], TruthOrDare.view(skipped.state, 1 - seat, "en")["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertEquals(l.TRUTH_EN[i], TruthOrDare.view(skipped.state, seat, "en")["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
    }

    @Test fun `Wahrheit oder Pflicht - eine Partie von vor den Nummern behaelt ihren Text`() {
        val old = obj("""{"lang":"en","phase":"do","round":0,"card":{"type":"truth","text":"Old text"},"actor":0,"used":[1],"done":[0,0],"skips":[0,0],"last":null}""")
        assertEquals("Old text", TruthOrDare.view(old, 0, "de")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        assertEquals("Old text", TruthOrDare.view(old, 1, "de")["card"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        val done = TruthOrDare.mv(old, 1, """{"type":"done"}""").ok()
        assertEquals("Old text", TruthOrDare.view(done.state, 1, "de")["last"]!!.jsonObject["text"]!!.jsonPrimitive.content)
        // Die nächste Karte der alten Partie kommt weiter als Text in der Sprache der Partie
        val next = TruthOrDare.mv(done.state, 1, """{"type":"choose","pick":"dare"}""").ok()
        assertTrue(next.state["card"]!!.jsonObject["text"]!!.jsonPrimitive.content in com.couplesapp.games.WordLists.DARE_EN)
    }

    @Test fun `Wer kennt wen - die Fragen stehen als Nummern im Zustand und erscheinen in der Sprache des Betrachters`() {
        val c = KnowMe.create(none, "de", Random(6))
        assertEquals(2, c.state["v"]!!.jsonPrimitive.content.toInt())
        assertTrue(c.state["qs"]!!.jsonArray.all { !it.jsonPrimitive.isString })
        val de = KnowMe.view(c.state, 0, "de")["qs"]!!.jsonArray.map { it.jsonObject }
        val en = KnowMe.view(c.state, 1, "en")["qs"]!!.jsonArray.map { it.jsonObject }
        assertEquals(6, en.size)
        for (q in 0..5) {
            assertEquals(de[q]["t"], en[q]["t"])
            assertEquals(de[q]["a"]?.jsonArray?.size, en[q]["a"]?.jsonArray?.size)
            assertEquals(KnowMeBank.de[c.state["qs"]!!.jsonArray[q].jsonPrimitive.content.toInt()].self, de[q]["q"]!!.jsonPrimitive.content)
            assertEquals(KnowMeBank.en[c.state["qs"]!!.jsonArray[q].jsonPrimitive.content.toInt()].self, en[q]["q"]!!.jsonPrimitive.content)
            assertTrue(en[q]["o"]!!.jsonPrimitive.content.contains("{name}"))
        }
        assertEquals("en", KnowMe.view(c.state, 1, "en")["lang"]!!.jsonPrimitive.content)
    }

    @Test fun `Wer kennt wen - eine Partie, in der eine Person Deutsch und die andere Englisch liest, laeuft durch`() {
        val c = KnowMe.create(none, "de", Random(6))
        var s = answer(c.state, 1, 0).state
        for (q in 0..2) s = guess(s, 0, q, shift = 1).state
        s = answer(s, 0, 3).state
        var end: Outcome.Applied? = null
        for (q in 3..5) end = guess(s, 1, q, shift = 1).also { s = it.state }
        assertNotNull(end!!.result)
        // Am Ende liest jede Person die Fragen in ihrer Sprache, mit denselben Nummern als Antworten
        val deView = KnowMe.view(s, 0, "de"); val enView = KnowMe.view(s, 1, "en")
        assertEquals(deView["ans"], enView["ans"])
        assertTrue(deView["qs"]!!.jsonArray[0].jsonObject["q"] != enView["qs"]!!.jsonArray[0].jsonObject["q"])
    }

    @Test fun `Wer kennt wen - eine Partie von vor den Nummern behaelt ihre Fragen und laeuft weiter`() {
        val fresh = KnowMe.view(KnowMe.create(none, "de", Random(6)).state, 0, "de")
        val old = JsonObject(mapOf(
            "lang" to JsonPrimitive("de"), "first" to JsonPrimitive(1), "qs" to fresh["qs"]!!, "ans" to fresh["ans"]!!, "guess" to fresh["guess"]!!, "pts" to fresh["pts"]!!
        ))
        val a1 = answer(old, 1, 0)
        assertNull(a1.state["v"])
        // Auch in einer englischen App stehen die Fragen so da, wie sie gespeichert wurden (deutsch)
        assertEquals(fresh["qs"], KnowMe.view(a1.state, 0, "en")["qs"])
        assertEquals("de", KnowMe.view(a1.state, 0, "en")["lang"]!!.jsonPrimitive.content)
        val g = guess(a1.state, 0, 0)
        assertEquals(0, g.turn)
    }
}
