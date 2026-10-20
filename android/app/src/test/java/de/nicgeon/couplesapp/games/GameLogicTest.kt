package de.nicgeon.couplesapp.games

import de.nicgeon.couplesapp.R
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameLogicTest {
    private fun game(kind: String, status: String, seat: Int = 0, turnMine: Boolean = false, result: String? = null) =
        GameInfo(id = "$kind-$status-$seat", kind = kind, status = status, seat = seat, turnMine = turnMine, result = result)

    @Test fun `Der Stand eines Spiels aus meiner Sicht`() {
        assertEquals(GameStatus.InvitedMe, statusOf(game("tictactoe", "invited", seat = 1)))
        assertEquals(GameStatus.InvitedThem, statusOf(game("tictactoe", "invited", seat = 0)))
        assertEquals(GameStatus.MyTurn, statusOf(game("tictactoe", "active", turnMine = true)))
        assertEquals(GameStatus.TheirTurn, statusOf(game("tictactoe", "active", turnMine = false)))
        assertEquals(GameStatus.Done("win"), statusOf(game("tictactoe", "finished", result = "win")))
    }

    @Test fun `Ergebnisse haben einen Text`() {
        assertEquals(R.string.games_result_win, resultText("win"))
        assertEquals(R.string.games_result_lose, resultText("lose"))
        assertEquals(R.string.games_result_draw, resultText("draw"))
        assertEquals(R.string.games_result_done, resultText("done"))
        assertEquals(R.string.games_result_done, resultText(null))
    }

    @Test fun `Die Uebersicht gruppiert die Spiele`() {
        val list = listOf(
            game("tictactoe", "active", turnMine = true), game("connect4", "active", turnMine = false), game("battleship", "invited", seat = 1),
            game("memory", "invited", seat = 0), game("draw", "finished", result = "win"), game("wordle", "finished", result = "draw")
        )
        val g = groupGames(list)
        assertEquals(listOf("tictactoe"), g.myTurn.map { it.kind })
        assertEquals(listOf("battleship"), g.invitesMe.map { it.kind })
        assertEquals(listOf("connect4", "memory"), g.waiting.map { it.kind })
        assertEquals(listOf("draw", "wordle"), g.finished.map { it.kind })
        assertTrue(groupGames(emptyList()).isEmpty)
    }

    @Test fun `Von einer Art darf nur ein offenes Spiel laufen`() {
        val list = listOf(game("tictactoe", "active"), game("connect4", "finished", result = "win"))
        assertTrue(hasOpenGame(list, GameKind.TICTACTOE))
        assertFalse(hasOpenGame(list, GameKind.CONNECT4))
        assertFalse(hasOpenGame(list, GameKind.MEMORY))
    }

    @Test fun `Jede Spielart des Servers hat ein Gegenstueck in der App`() {
        assertEquals(
            setOf("tictactoe", "connect4", "battleship", "memory", "draw", "wordle", "truthdare", "knowme"),
            GameKind.entries.map { it.wire }.toSet()
        )
        GameKind.entries.forEach { assertEquals(it, GameKind.fromWire(it.wire)) }
        assertNull(GameKind.fromWire("schach"))
    }

    // ---------------------------------------------------------------- JSON-Helfer

    @Test fun `Zuege werden als JSON zusammengesetzt`() {
        val m = move("type" to "fire", "x" to 3, "ok" to true, "list" to listOf(1, 2, 3))
        assertEquals("fire", m.str("type"))
        assertEquals(3, m.int("x"))
        assertEquals(true, m.bool("ok"))
        assertEquals(listOf(1, 2, 3), m.ints("list"))
    }

    @Test fun `Fehlende oder falsche Felder bleiben leer statt abzustuerzen`() {
        val o = Json.parseToJsonElement("""{"a":"text","b":5,"c":[1,"x",3],"d":{"e":1},"f":null}""").jsonObject
        assertNull(o.int("a")); assertNull(o.str("b")); assertNull(o.int("zz"))
        assertEquals(listOf(1, 3), o.ints("c"))
        assertEquals(emptyList<Int>(), o.ints("a"))
        assertEquals(1, o.obj("d")?.int("e"))
        assertEquals(emptyList<String>(), o.strings("c").filter { it != "x" })
        assertTrue(o["f"].isNull())
        assertTrue(o["zz"].isNull())
    }

    // ---------------------------------------------------------------- Schiffe versenken

    @Test fun `Zufaellige Flotten sind immer gueltig`() {
        repeat(300) { seed ->
            val fleet = BattleshipRules.randomFleet(Random(seed))
            assertTrue("Seed $seed", BattleshipRules.isValid(fleet))
            assertEquals(BattleshipRules.FLEET.sorted(), fleet.map { it.len }.sorted())
        }
    }

    @Test fun `Zufaellige Flotten beruehren sich nicht`() {
        repeat(100) { seed ->
            val fleet = BattleshipRules.randomFleet(Random(seed))
            val cells = fleet.flatMap { it.cells }
            assertEquals(cells.size, cells.toSet().size)
            for (a in fleet.indices) for (b in a + 1 until fleet.size) {
                for (ca in fleet[a].cells) for (cb in fleet[b].cells) {
                    val adjacent = kotlin.math.abs(ca % 10 - cb % 10) <= 1 && kotlin.math.abs(ca / 10 - cb / 10) <= 1
                    assertFalse("Seed $seed: Schiffe $a und $b beruehren sich", adjacent)
                }
            }
        }
    }

    @Test fun `Ungueltige Flotten werden erkannt`() {
        val good = BattleshipRules.randomFleet(Random(1))
        assertFalse(BattleshipRules.isValid(good.drop(1)))
        assertFalse(BattleshipRules.isValid(good.map { it.copy(len = 5) }))
        assertFalse(BattleshipRules.isValid(listOf(good[0].copy(x = 8, horizontal = true)) + good.drop(1)))
        assertFalse(BattleshipRules.isValid(listOf(good[0], good[1].copy(x = good[0].x, y = good[0].y, horizontal = good[0].horizontal)) + good.drop(2)))
    }

    @Test fun `Flotten gehen durch JSON hin und zurueck`() {
        val fleet = BattleshipRules.randomFleet(Random(5))
        assertEquals(fleet, BattleshipRules.parse(BattleshipRules.toJson(fleet)))
        assertNull(BattleshipRules.parse(null))
        assertNull(BattleshipRules.parse(Json.parseToJsonElement("""[{"x":1}]""")))
    }

    @Test fun `Kaestchen haben Namen wie B3`() {
        assertEquals("A1", BattleshipRules.cellName(0))
        assertEquals("J10", BattleshipRules.cellName(99))
        assertEquals("B3", BattleshipRules.cellName(21))
    }

    // ---------------------------------------------------------------- Zeichnen

    @Test fun `Ein Pixel wird gesetzt, ausserhalb aendert sich nichts`() {
        val blank = PixelArt.blank()
        assertEquals(256, blank.length)
        val painted = PixelArt.paint(blank, 17, '2')
        assertEquals('2', painted[17]); assertEquals(1, PixelArt.painted(painted))
        assertEquals(painted, PixelArt.paint(painted, 17, '2'))
        assertEquals(blank, PixelArt.paint(blank, -1, '2'))
        assertEquals(blank, PixelArt.paint(blank, 256, '2'))
        assertEquals(blank, PixelArt.paint(painted, 17, '0'))
    }

    @Test fun `Ein Bild braucht mindestens acht bemalte Pixel und gueltige Zeichen`() {
        var p = PixelArt.blank()
        repeat(7) { p = PixelArt.paint(p, it, '1') }
        assertFalse(PixelArt.isValid(p))
        p = PixelArt.paint(p, 7, 'f')
        assertTrue(PixelArt.isValid(p))
        assertFalse(PixelArt.isValid("abc"))
        assertFalse(PixelArt.isValid("z".repeat(256)))
    }

    @Test fun `Die Palette hat zwoelf Farben, Weiss zuerst`() {
        assertEquals(12, PALETTE.size)
        assertEquals(PixelArt.BLANK, PALETTE.first())
        assertEquals(16, PIXEL_COLORS.size)
        assertEquals(PIXEL_COLORS[0], PixelArt.colorOf('0'))
    }

    // ---------------------------------------------------------------- Wer kennt wen

    @Test fun `Punkte aus richtigen Tipps`() {
        assertEquals(6, knowScore(listOf(0, 1, 2, 3, 0, 1), listOf(0, 1, 2, 3, 0, 1)))
        assertEquals(0, knowScore(listOf(1, 1, 1, 1, 1, 1), listOf(0, 0, 0, 0, 0, 0)))
        assertEquals(2, knowScore(listOf(0, 1, 2), listOf(0, 9, 2)))
        assertEquals(0, knowScore(listOf(0, 0), emptyList()))
    }

    @Test fun `Fragen werden aus dem Stand gelesen`() {
        val state: JsonObject = Json.parseToJsonElement("""{"qs":[{"p":"Frage?","o":["a","b"]},{"p":"Zwei?","o":["c"]}]}""").jsonObject
        val qs = knowQuestions(state)
        assertEquals(listOf("Frage?", "Zwei?"), qs.map { it.prompt })
        assertEquals(listOf("a", "b"), qs[0].options)
        assertTrue(knowQuestions(JsonObject(emptyMap())).isEmpty())
    }

    @Test fun `Eine abgebrochene Abfrage wirft nicht aus dem Spiel`() {
        assertEquals(GameLoadFailure.CANCELLED, gameLoadFailure(kotlinx.coroutines.CancellationException("neuere Abfrage"), hasDetail = true))
        assertEquals(GameLoadFailure.CANCELLED, gameLoadFailure(kotlinx.coroutines.CancellationException("neuere Abfrage"), hasDetail = false))
    }

    @Test fun `Nur ein unbekanntes Spiel fuehrt zur Uebersicht`() {
        val net = java.io.IOException("Netz weg")
        assertEquals(GameLoadFailure.GONE, gameLoadFailure(net, hasDetail = true, status = 404))
        assertEquals(GameLoadFailure.GONE, gameLoadFailure(net, hasDetail = false, status = 404))
        // Netzabbruch oder Serverfehler lassen das gezeigte Brett stehen; ohne Brett steht der Fehler da
        assertEquals(GameLoadFailure.KEEP, gameLoadFailure(net, hasDetail = true))
        assertEquals(GameLoadFailure.KEEP, gameLoadFailure(net, hasDetail = true, status = 500))
        assertEquals(GameLoadFailure.SHOW, gameLoadFailure(net, hasDetail = false))
    }
}
