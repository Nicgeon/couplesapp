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
        assertEquals("B", BattleshipRules.columnName(21))
        assertEquals("3", BattleshipRules.rowName(21))
        assertEquals("J", BattleshipRules.columnName(99))
        assertEquals("10", BattleshipRules.rowName(99))
    }

    @Test fun `Zielen mit Knoepfen bleibt im Feld und beginnt beim ersten freien Kaestchen`() {
        assertEquals(1, BattleshipRules.aimMoved(0, 1, 0))
        assertEquals(10, BattleshipRules.aimMoved(0, 0, 1))
        // am Rand bleibt das Ziel stehen, es springt nicht in die nächste Reihe
        assertEquals(0, BattleshipRules.aimMoved(0, -1, 0))
        assertEquals(0, BattleshipRules.aimMoved(0, 0, -1))
        assertEquals(9, BattleshipRules.aimMoved(9, 1, 0))
        assertEquals(99, BattleshipRules.aimMoved(99, 0, 1))
        assertEquals(21, BattleshipRules.aimMoved(21, 0, 0))
        // jedes Feld ist über Schritte erreichbar: von A1 nach J10
        var cell = 0
        repeat(9) { cell = BattleshipRules.aimMoved(cell, 1, 0) }
        repeat(9) { cell = BattleshipRules.aimMoved(cell, 0, 1) }
        assertEquals(99, cell)
        assertEquals(0, BattleshipRules.firstFree(emptySet()))
        assertEquals(2, BattleshipRules.firstFree(setOf(0, 1, 5)))
        assertEquals(0, BattleshipRules.firstFree((0 until 100).toSet()))
    }

    @Test fun `Der Stand eines Zielfelds unterscheidet frei, Wasser, Treffer und versenkt`() {
        val shots = mapOf(5 to true, 6 to false, 7 to true)
        val sunk = setOf(7)
        assertEquals(BattleshipRules.AimState.FREE, BattleshipRules.aimState(0, shots, sunk))
        assertEquals(BattleshipRules.AimState.MISS, BattleshipRules.aimState(6, shots, sunk))
        assertEquals(BattleshipRules.AimState.HIT, BattleshipRules.aimState(5, shots, sunk))
        assertEquals(BattleshipRules.AimState.SUNK, BattleshipRules.aimState(7, shots, sunk))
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

    @Test fun `Fuellen faerbt nur die zusammenhaengende Flaeche`() {
        var p = PixelArt.blank()
        // eine senkrechte Wand in Spalte 5 trennt das Blatt in links und rechts
        for (y in 0 until 16) p = PixelArt.paint(p, y * 16 + 5, '1')
        val filled = PixelArt.fill(p, 0, '2')
        assertEquals('2', filled[0]); assertEquals('2', filled[4 * 16 + 4])
        assertEquals('0', filled[6]); assertEquals('0', filled[15])
        assertEquals('1', filled[5])
        assertEquals(5 * 16, filled.count { it == '2' })
        // dieselbe Farbe, ausserhalb und falsche Laenge aendern nichts
        assertEquals(p, PixelArt.fill(p, 5, '1'))
        assertEquals(p, PixelArt.fill(p, -1, '2'))
        assertEquals("abc", PixelArt.fill("abc", 1, '2'))
        // das ganze leere Blatt faerbt sich in einem Zug, auch ohne Rekursionstiefe
        assertEquals("3".repeat(256), PixelArt.fill(PixelArt.blank(), 100, '3'))
        // schraege Nachbarn zaehlen nicht
        var diagonal = PixelArt.blank()
        diagonal = PixelArt.paint(diagonal, 1, '1'); diagonal = PixelArt.paint(diagonal, 16, '1')
        assertEquals('0', PixelArt.fill(diagonal, 0, '2')[17])
    }

    @Test fun `Eine Linie fuellt Luecken beim schnellen Ziehen`() {
        assertEquals(listOf(0, 1, 2, 3), PixelArt.line(0, 3))
        assertEquals(listOf(0, 16, 32), PixelArt.line(0, 32))
        assertEquals(listOf(0, 17, 34), PixelArt.line(0, 34))
        assertEquals(listOf(5), PixelArt.line(5, 5))
        assertEquals(listOf(3, 2, 1, 0), PixelArt.line(3, 0))
        assertEquals(listOf(7), PixelArt.line(-1, 7))
        assertEquals(emptyList<Int>(), PixelArt.line(-1, 300))
        // jeder Schritt ist ein Nachbar (auch schraeg)
        val steps = PixelArt.line(2, 16 * 9 + 13)
        steps.zipWithNext().forEach { (a, b) -> assertTrue(kotlin.math.abs(a % 16 - b % 16) <= 1 && kotlin.math.abs(a / 16 - b / 16) <= 1) }
        assertEquals(2, steps.first()); assertEquals(16 * 9 + 13, steps.last())
    }

    @Test fun `Werkzeuge malen, radieren und fuellen`() {
        val blank = PixelArt.blank()
        val brush = applyTool(DrawTool.BRUSH, blank, 20, '4')
        assertEquals('4', brush[20])
        assertEquals(blank, applyTool(DrawTool.ERASER, brush, 20, '4'))
        assertEquals("5".repeat(256), applyTool(DrawTool.FILL, blank, 0, '5'))
        assertTrue(PixelArt.hasInk(brush)); assertFalse(PixelArt.hasInk(blank))
        // die Farben des Zeichenmodus: zwoelf, ohne Weiss
        assertEquals(12, FOCUS_PALETTE.size)
        assertFalse(PixelArt.BLANK in FOCUS_PALETTE)
        assertEquals('1', FOCUS_PALETTE.first()); assertEquals('c', FOCUS_PALETTE.last())
    }

    @Test fun `Punkte der Runde wie im Server`() {
        // erraten im ersten Versuch: 3 fuer die Ratende, 1 fuer den Zeichnenden
        assertEquals(1 to 3, drawDeltas(true, 1, drawer = 0, mySeat = 0))
        assertEquals(3 to 1, drawDeltas(true, 1, drawer = 0, mySeat = 1))
        assertEquals(2 to 1, drawDeltas(true, 2, drawer = 1, mySeat = 0))
        assertEquals(1 to 1, drawDeltas(true, 3, drawer = 1, mySeat = 0))
        assertEquals(0 to 0, drawDeltas(false, 3, drawer = 0, mySeat = 0))
    }

    @Test fun `Der Fokus-Modus gilt nur beim Zeichnen in meiner Runde`() {
        fun game(seat: Int, status: String = "active") = GameInfo("g", "draw", status, seat = seat, turnMine = true)
        fun st(phase: String, drawer: Int) = Json.parseToJsonElement("""{"phase":"$phase","drawer":$drawer}""").jsonObject
        assertTrue(gameFocus(GameKind.DRAW, game(0), st("draw", 0)))
        assertFalse(gameFocus(GameKind.DRAW, game(1), st("draw", 0)))
        assertFalse(gameFocus(GameKind.DRAW, game(0), st("guess", 0)))
        assertFalse(gameFocus(GameKind.DRAW, game(0), st("pick", 0)))
        assertFalse(gameFocus(GameKind.DRAW, game(0, "finished"), st("draw", 0)))
        assertFalse(gameFocus(GameKind.TICTACTOE, game(0), st("draw", 0)))
    }

    @Test fun `Schrift auf einer Farbflaeche hat genug Kontrast`() {
        // die Toene aller Spiele, hell und dunkel: Zeichen auf dem Rand erreicht mindestens 4,5 : 1
        for (tone in LogoTone.entries) for (dark in listOf(false, true)) {
            val edge = tone.ink(dark)
            assertTrue("${tone.name} dark=$dark", contrastRatio(edge, onColorFor(edge)) >= 4.5f)
        }
        // Gruen und Rot der Marken
        for (dark in listOf(false, true)) {
            assertTrue(contrastRatio(goodColor(dark), onColorFor(goodColor(dark))) >= 4.5f)
            assertTrue(contrastRatio(badColor(dark), onColorFor(badColor(dark))) >= 4.5f)
        }
        assertEquals("+2", signed(2)); assertEquals("\u22121", signed(-1))
    }

    // ---------------------------------------------------------------- Wer kennt wen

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

    // --- Schiffe selbst setzen ---
    private val fleet0 = listOf(Ship(0, 0, 5, true), Ship(0, 2, 4, true), Ship(0, 4, 3, true), Ship(0, 6, 3, true), Ship(0, 8, 2, true))

    @Test fun `Ein Schiff laesst sich verschieben, solange Platz ist`() {
        assertTrue(BattleshipRules.isValid(fleet0))
        val moved = BattleshipRules.shifted(fleet0, 0, 3, 0)!!
        assertEquals(Ship(3, 0, 5, true), moved[0])
        assertTrue(BattleshipRules.isValid(moved))
        // über den Rand und auf ein anderes Schiff geht nicht
        assertNull(BattleshipRules.shifted(fleet0, 0, 6, 0))
        assertNull(BattleshipRules.shifted(fleet0, 0, -1, 0))
        assertNull(BattleshipRules.shifted(fleet0, 0, 0, 2))
        // Schiffe dürfen sich berühren, nur nicht überlappen
        assertEquals(Ship(0, 1, 5, true), BattleshipRules.shifted(fleet0, 0, 0, 1)!![0])
    }

    @Test fun `Drehen haelt das Schiff im Feld und stoesst nicht auf andere`() {
        val turned = BattleshipRules.rotated(fleet0, 4)!!   // das 2er unten links wird senkrecht, der Kopf bleibt
        assertEquals(Ship(0, 8, 2, false), turned[4])
        val atEdge = BattleshipRules.rotated(listOf(Ship(7, 0, 3, true)) + fleet0.drop(1).map { it.copy(y = it.y + 1) }, 0)!!
        assertEquals(Ship(7, 0, 3, false), atEdge[0])
        // das 5er in Reihe 0 senkrecht liefe auf das 4er in Reihe 2
        assertNull(BattleshipRules.rotated(fleet0, 0))
        // Zweimal drehen ergibt wieder die Ausgangslage, wo nichts im Weg ist
        val twice = BattleshipRules.rotated(BattleshipRules.rotated(fleet0, 4)!!, 4)!!
        assertEquals(fleet0[4].copy(y = 8), twice[4])
    }

    @Test fun `Rotation am rechten Rand rueckt das Schiff hinein`() {
        val ships = listOf(Ship(7, 5, 3, true))
        assertEquals(Ship(7, 5, 3, false), BattleshipRules.rotated(ships, 0)!![0])
        val vertical = listOf(Ship(9, 7, 3, false))   // senkrecht, unten am Rand: waagerecht rückt es nach links
        assertEquals(Ship(7, 7, 3, true), BattleshipRules.rotated(vertical, 0)!![0])
    }

    @Test fun `Welches Schiff liegt auf dem Feld`() {
        assertEquals(0, BattleshipRules.shipAt(fleet0, 4))
        assertEquals(1, BattleshipRules.shipAt(fleet0, 2 * 10 + 3))
        assertNull(BattleshipRules.shipAt(fleet0, 1 * 10 + 0))
    }

    @Test fun `Eine Flotte laesst sich als Zahlen speichern und zurueckholen`() {
        val fleet = BattleshipRules.randomFleet(Random(7))
        assertEquals(fleet, BattleshipRules.decode(BattleshipRules.encode(fleet)))
        assertEquals(fleet0, BattleshipRules.decode(BattleshipRules.encode(fleet0)))
    }

    // --- Vibration ---
    private fun detail(kind: String = "tictactoe", status: String = "active", turnMine: Boolean, result: String? = null, state: String = "{}", id: String = "g1") =
        GameDetail(GameInfo(id = id, kind = kind, status = status, seat = 0, turnMine = turnMine, result = result), Json.parseToJsonElement(state).jsonObject)

    @Test fun `Beim ersten Laden vibriert nichts`() {
        assertTrue(beatsFor(null, detail(turnMine = true)).isEmpty())
        assertTrue(beatsFor(detail(id = "a", turnMine = false), detail(id = "b", turnMine = true)).isEmpty())
    }

    @Test fun `Wenn ich dran komme, gibt es ein Zeichen`() {
        assertEquals(listOf(GameBeat.YOUR_TURN), beatsFor(detail(turnMine = false), detail(turnMine = true)))
        // Wer schon dran war oder jetzt wartet, spürt nichts
        assertTrue(beatsFor(detail(turnMine = true), detail(turnMine = true)).isEmpty())
        assertTrue(beatsFor(detail(turnMine = true), detail(turnMine = false)).isEmpty())
    }

    @Test fun `Das Ende geht vor und unterscheidet Sieg, Niederlage und Unentschieden`() {
        val before = detail(turnMine = false)
        assertEquals(listOf(GameBeat.WON), beatsFor(before, detail(status = "finished", turnMine = false, result = "win")))
        assertEquals(listOf(GameBeat.LOST), beatsFor(before, detail(status = "finished", turnMine = false, result = "lose")))
        assertEquals(listOf(GameBeat.DRAW), beatsFor(before, detail(status = "finished", turnMine = true, result = "draw")))
        assertEquals(listOf(GameBeat.DRAW), beatsFor(before, detail(status = "finished", turnMine = false, result = "done")))
        // Ein schon beendetes Spiel meldet beim Neuladen nichts mehr
        assertTrue(beatsFor(detail(status = "finished", turnMine = false, result = "win"), detail(status = "finished", turnMine = false, result = "win")).isEmpty())
    }

    @Test fun `Bei Schiffe versenken zaehlen Treffer und versenkte Schiffe`() {
        fun ships(hits: Int, sunk: Int) = """{"myShots":[${(0 until hits).joinToString(",") { """{"cell":$it,"hit":true}""" }},{"cell":99,"hit":false}],"sunk":[${(0 until sunk).joinToString(",") { """{"x":0,"y":0,"len":2,"h":true}""" }}]}"""
        val before = detail("battleship", turnMine = true, state = ships(1, 0))
        assertEquals(listOf(GameBeat.HIT), beatsFor(before, detail("battleship", turnMine = false, state = ships(2, 0))))
        assertEquals(listOf(GameBeat.SUNK), beatsFor(before, detail("battleship", turnMine = false, state = ships(3, 1))))
        // Danebengeschossen: nichts
        assertTrue(beatsFor(before, detail("battleship", turnMine = false, state = ships(1, 0))).isEmpty())
        // Mein Schuss traf und ich bin wieder dran: beides, Treffer zuerst
        assertEquals(listOf(GameBeat.HIT, GameBeat.YOUR_TURN), beatsFor(detail("battleship", turnMine = false, state = ships(1, 0)), detail("battleship", turnMine = true, state = ships(2, 0))))
        // Zusatzschuss nach einem Treffer: ich bleibe dran, also nur der Treffer (kein zweites „du bist dran“)
        assertEquals(listOf(GameBeat.HIT), beatsFor(before, detail("battleship", turnMine = true, state = ships(2, 0))))
        assertEquals(listOf(GameBeat.SUNK), beatsFor(before, detail("battleship", turnMine = true, state = ships(3, 1))))
    }

    @Test fun `Versenken vibriert kraeftiger als ein Treffer`() {
        for (b in Buzz.entries) {
            assertEquals(b.timings.size, b.amplitudes.size)
            assertEquals(0L, b.timings[0])
            assertTrue(b.amplitudes.all { it in 0..255 })
            // spuerbar, aber kein Dauerbrummen
            assertTrue(b.timings.sum() in 80L..1_000L)
        }
        for (big in listOf(Buzz.SUNK, Buzz.SHIP_LOST)) {
            assertEquals(255, big.amplitudes.max())
            assertTrue(big.timings.sum() > Buzz.HIT.timings.sum() * 3)
            assertTrue(big.timings.sum() > Buzz.INCOMING_HIT.timings.sum() * 2)
        }
    }

    @Test fun `Zielen geht beim letzten Schuss weiter, nicht bei A1`() {
        assertEquals(0, BattleshipRules.nearFree(emptySet(), null))
        // E5 (44) beschossen: das naechste freie Feld liegt direkt daneben, zuerst in Lesereihenfolge (E4 darueber)
        assertEquals(34, BattleshipRules.nearFree(setOf(44), 44))
        // darueber schon beschossen: links (D5)
        assertEquals(43, BattleshipRules.nearFree(setOf(34, 44), 44))
        // alle vier Nachbarn beschossen: die Ecke oben links (D4) vor weiter entfernten Feldern
        assertEquals(33, BattleshipRules.nearFree(setOf(34, 43, 44, 45, 54), 44))
        // nichts mehr frei: wie firstFree
        assertEquals(0, BattleshipRules.nearFree((0 until 100).toSet(), 44))
    }

    @Test fun `Schuesse eines Zugs - Treffer schiessen weiter, Wasser beendet`() {
        val ships = setOf(10, 11, 12, 50)
        // laufender Zug: nur die Treffer am Ende (das Wasser davor gehoerte zum letzten Zug)
        assertEquals(listOf(10, 11), BattleshipRules.turnShots(listOf(99, 98, 10, 11), ships, ongoing = true))
        assertEquals(emptyList<Int>(), BattleshipRules.turnShots(listOf(10, 99), ships, ongoing = true))
        // beendeter Zug: das letzte Wasser samt der Treffer direkt davor
        assertEquals(listOf(10, 11, 99), BattleshipRules.turnShots(listOf(98, 10, 11, 99), ships, ongoing = false))
        assertEquals(listOf(97), BattleshipRules.turnShots(listOf(10, 98, 97), ships, ongoing = false))
        // Ende durch Sieg: nur Treffer
        assertEquals(listOf(12, 50), BattleshipRules.turnShots(listOf(98, 12, 50), ships, ongoing = false))
        assertEquals(emptyList<Int>(), BattleshipRules.turnShots(emptyList(), ships, ongoing = false))
    }

    @Test fun `Serie und versenkte Flotten-Chips`() {
        assertEquals(0, BattleshipRules.trailingHits(listOf(true, false)))
        assertEquals(3, BattleshipRules.trailingHits(listOf(false, true, true, true)))
        assertEquals(0, BattleshipRules.trailingHits(emptyList()))
        // Flotte 5, 4, 3, 3, 2: der versenkte 2er ist der letzte Chip, nicht der erste
        assertEquals(listOf(false, false, false, false, true), BattleshipRules.sunkPips(listOf(2)))
        assertEquals(listOf(false, false, true, true, false), BattleshipRules.sunkPips(listOf(3, 3)))
        assertEquals(listOf(true, true, true, true, true), BattleshipRules.sunkPips(listOf(2, 3, 5, 3, 4)))
    }

    @Test fun `Knoepfe zum Zielen nur fuer Bedienhilfen, die sie brauchen`() {
        val spoken = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_SPOKEN
        val generic = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC
        assertFalse(de.nicgeon.couplesapp.core.ui.needsButtonControls(false, emptyList()))
        // Passwortmanager und Gestensteuerung melden sich auch als Bedienhilfe an
        assertFalse(de.nicgeon.couplesapp.core.ui.needsButtonControls(false, listOf(de.nicgeon.couplesapp.core.ui.AssistiveService(generic, "com.x8bit.bitwarden/.Accessibility"))))
        assertTrue(de.nicgeon.couplesapp.core.ui.needsButtonControls(true, emptyList()))
        assertTrue(de.nicgeon.couplesapp.core.ui.needsButtonControls(false, listOf(de.nicgeon.couplesapp.core.ui.AssistiveService(spoken, "com.google.android.marvin.talkback/.TalkBackService"))))
        assertTrue(de.nicgeon.couplesapp.core.ui.needsButtonControls(false, listOf(de.nicgeon.couplesapp.core.ui.AssistiveService(generic, "com.google.android.accessibility.switchaccess/.SwitchAccessService"))))
        assertTrue(de.nicgeon.couplesapp.core.ui.needsButtonControls(false, listOf(de.nicgeon.couplesapp.core.ui.AssistiveService(generic, "com.google.android.apps.accessibility.voiceaccess/.JustSpeakService"))))
    }

    @Test fun `Schuesse des anderen auf meine Flotte geben Treffer und verlorene Schiffe`() {
        // Meine Flotte: ein 2er bei A1/B1 (Felder 0 und 1) und ein 3er bei A3 bis C3 (Felder 20, 21, 22)
        val ships = """[{"x":0,"y":0,"len":2,"h":true},{"x":0,"y":2,"len":3,"h":true}]"""
        fun state(theirs: String) = """{"myShips":$ships,"myShots":[],"sunk":[],"theirShots":[$theirs]}"""
        val before = detail("battleship", turnMine = false, state = state("55"))
        // Wasser daneben: kein Zeichen (außer, ich bin danach dran)
        assertTrue(beatsFor(before, detail("battleship", turnMine = false, state = state("55,56"))).isEmpty())
        // Treffer auf ein Schiff, das noch schwimmt
        assertEquals(listOf(GameBeat.INCOMING_HIT), beatsFor(before, detail("battleship", turnMine = false, state = state("55,0"))))
        // Letztes Feld des 2ers: Schiff verloren
        val half = detail("battleship", turnMine = false, state = state("55,0"))
        assertEquals(listOf(GameBeat.SHIP_LOST), beatsFor(half, detail("battleship", turnMine = false, state = state("55,0,1"))))
        // Mit Wackeln und Zug zurück an mich: Treffer vor „du bist dran“
        assertEquals(listOf(GameBeat.INCOMING_HIT, GameBeat.YOUR_TURN), beatsFor(before, detail("battleship", turnMine = true, state = state("55,20"))))
        // Der letzte Treffer beendet die Partie: erst das verlorene Schiff, dann die Niederlage
        val almost = detail("battleship", turnMine = false, state = state("0,1,20,21"))
        val over = detail("battleship", status = "finished", turnMine = false, result = "lose", state = state("0,1,20,21,22"))
        assertEquals(listOf(GameBeat.SHIP_LOST, GameBeat.LOST), beatsFor(almost, over))
        // Ohne eigene Flotte im Stand (Aufstellen) passiert nichts
        assertTrue(beatsFor(before, detail("battleship", turnMine = false, state = """{"myShips":null,"theirShots":[55,56]}""")).isEmpty())
    }

    @Test fun `Das Wackeln klingt ab und endet ohne Versatz`() {
        assertEquals(0f, shakeOffsetDp(0f, 1f), 0f)
        assertEquals(0f, shakeOffsetDp(1f, 1f), 0f)
        assertEquals(0f, shakeOffsetDp(0.5f, 0f), 0f)
        // Mitten drin schlägt es aus, aber nie weiter als die größte Stärke erlaubt, und gegen Ende kaum noch
        val peak = (1..99).maxOf { kotlin.math.abs(shakeOffsetDp(it / 100f, 1f)) }
        assertTrue(peak <= ScreenShake.MAX_DP && peak > 3f)
        assertTrue(kotlin.math.abs(shakeOffsetDp(0.95f, 1f)) < 1.5f)
        // Schwächer ist kleiner
        assertTrue((1..99).maxOf { kotlin.math.abs(shakeOffsetDp(it / 100f, 0.4f)) } < peak)
    }

    // --- Wörter-Duell: Tastatur und Tippen ---
    @Test fun `Die Tastatur folgt der Sprache des Spiels`() {
        assertEquals("QWERTZUIOPÜ", WordleKeys.rows("de")[0].joinToString(""))
        assertEquals("ASDFGHJKLÖÄ", WordleKeys.rows("de")[1].joinToString(""))
        assertEquals("YXCVBNM", WordleKeys.rows("de")[2].joinToString(""))
        assertEquals("QWERTYUIOP", WordleKeys.rows("en")[0].joinToString(""))
        assertEquals("ZXCVBNM", WordleKeys.rows("en")[2].joinToString(""))
        // Alle Buchstaben der Wörter des Spiels haben eine Taste (deutsch mit Umlauten)
        val de = WordleKeys.rows("de").flatten().toSet()
        listOf("KÜCHE", "GLÜCK", "BÄUME", "MÜTZE", "KÄFER", "NACHT").forEach { w -> assertTrue(w, w.all { it in de }) }
    }

    @Test fun `Die Tasten tragen die beste bekannte Farbe`() {
        val guesses = listOf(WordleGuess("EARTH", "ppaaa"), WordleGuess("JEANS", "appaa"), WordleGuess("APPLE", "ccccc"))
        val s = WordleKeys.states(guesses)
        // E war erst „woanders“, dann „richtig“ (im letzten Tipp am Ende): richtig gewinnt
        assertEquals('c', s['E']); assertEquals('c', s['A']); assertEquals('c', s['P'])
        assertEquals('a', s['R']); assertEquals('a', s['J']); assertEquals('a', s['N'])
        assertNull(s['Q'])
        // Ein schon bekannter besserer Stand wird nicht überschrieben
        assertEquals('c', WordleKeys.states(listOf(WordleGuess("ABCDE", "cpppp"), WordleGuess("FAFFF", "apaaa")))['A'])
        assertEquals('p', WordleKeys.states(listOf(WordleGuess("FAFFF", "apaaa"), WordleGuess("ABCDE", "aappp")))['A'])
    }

    @Test fun `Tippen und Loeschen bleiben in den Grenzen`() {
        var text = ""
        "HEART".forEach { text = WordleKeys.type(text, it, 5) }
        assertEquals("HEART", text)
        assertEquals("HEART", WordleKeys.type(text, 'X', 5))   // voll
        assertEquals("HEAR", WordleKeys.erase(text))
        assertEquals("", WordleKeys.erase(""))
    }

    // ---------------------------------------------------------------- Abfragen wiederholen

    @Test fun `Eine Abfrage wird nach einem Netzfehler wiederholt, bis sie klappt`() = kotlinx.coroutines.runBlocking {
        var calls = 0
        val result = loadWithRetry(pauses = listOf(0L, 0L, 0L)) { calls++; if (calls < 3) Result.failure(java.io.IOException("Netz weg")) else Result.success("ok") }
        assertEquals("ok", result.getOrNull())
        assertEquals(3, calls)
    }

    @Test fun `Nach den Pausen ist Schluss, der letzte Fehler kommt zurueck`() = kotlinx.coroutines.runBlocking {
        var calls = 0
        val result = loadWithRetry<String>(pauses = listOf(0L, 0L)) { calls++; Result.failure(java.io.IOException("Netz $calls")) }
        assertEquals(3, calls)   // erster Versuch plus zwei Wiederholungen
        assertEquals("Netz 3", result.exceptionOrNull()?.message)
    }

    @Test fun `Ein Erfolg wird nicht wiederholt, ein bleibender Fehler auch nicht`() = kotlinx.coroutines.runBlocking {
        var calls = 0
        loadWithRetry(pauses = listOf(0L, 0L)) { calls++; Result.success(1) }
        assertEquals(1, calls)
        calls = 0
        val gone = loadWithRetry<Int>(pauses = listOf(0L, 0L), permanent = { it is IllegalStateException }) { calls++; Result.failure(IllegalStateException("404")) }
        assertEquals(1, calls)
        assertTrue(gone.isFailure)
    }

    @Test fun `Eine abgebrochene Abfrage wird nicht wiederholt`() = kotlinx.coroutines.runBlocking {
        var calls = 0
        loadWithRetry<Int>(pauses = listOf(0L, 0L)) { calls++; Result.failure(kotlinx.coroutines.CancellationException("neuere Abfrage")) }
        assertEquals(1, calls)
    }

    @Test fun `Bleibende Fehler sind die Ablehnungen des Servers, ausser zu spaet und zu viele`() {
        assertTrue(isPermanentLoadError(RuntimeException(), 404))
        assertTrue(isPermanentLoadError(RuntimeException(), 401))
        assertTrue(isPermanentLoadError(RuntimeException(), 403))
        assertFalse(isPermanentLoadError(RuntimeException(), 408))
        assertFalse(isPermanentLoadError(RuntimeException(), 429))
        assertFalse(isPermanentLoadError(RuntimeException(), 500))
        assertFalse(isPermanentLoadError(RuntimeException(), 503))
        assertFalse(isPermanentLoadError(java.io.IOException("Netz weg"), null))
    }
}
