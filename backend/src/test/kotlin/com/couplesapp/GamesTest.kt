package com.couplesapp

import com.couplesapp.games.ConnectFour
import com.couplesapp.games.Created
import com.couplesapp.games.GameEngine
import com.couplesapp.games.GameRegistry
import com.couplesapp.games.Outcome
import com.couplesapp.games.TicTacToe
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spielregeln ohne Datenbank: Zustand rein, Zustand raus. */
internal fun GameEngine.play(state: JsonObject, seat: Int, vararg move: Pair<String, Int>, rng: Random = Random(1)): Outcome =
    move(state, seat, buildJsonObject { move.forEach { put(it.first, it.second) } }, rng)

internal fun Outcome.applied(): Outcome.Applied = this as? Outcome.Applied ?: error("abgelehnt: $this")
internal fun JsonObject.ints(key: String): List<Int> = (this[key] as JsonArray).map { (it as JsonPrimitive).content.toInt() }

class GamesTest {
    private val rng = Random(7)

    @Test fun `Jedes Spiel ist unter seiner Art registriert`() {
        assertEquals(setOf("tictactoe", "connect4"), GameRegistry.kinds.filter { it in setOf("tictactoe", "connect4") }.toSet())
        assertNull(GameRegistry.engine("quatsch"))
    }

    // --- Tic-Tac-Toe ---

    private fun ttt(): Created = TicTacToe.create(JsonObject(emptyMap()), "de", rng)

    @Test fun `Tic-Tac-Toe beginnt mit leerem Brett und einem Platz am Zug`() {
        val c = ttt()
        assertEquals(List(9) { 0 }, c.state.ints("board"))
        assertTrue(c.turn == 0 || c.turn == 1)
    }

    @Test fun `Tic-Tac-Toe setzt das Zeichen des Platzes und wechselt den Zug`() {
        val out = TicTacToe.play(ttt().state, 0, "cell" to 4).applied()
        assertEquals(1, out.state.ints("board")[4])
        assertEquals(1, out.turn)
        assertNull(out.result)
        val second = TicTacToe.play(out.state, 1, "cell" to 0).applied()
        assertEquals(2, second.state.ints("board")[0])
        assertEquals(0, second.turn)
    }

    @Test fun `Tic-Tac-Toe lehnt belegte und ungueltige Felder ab`() {
        val state = TicTacToe.play(ttt().state, 0, "cell" to 4).applied().state
        assertTrue(TicTacToe.play(state, 1, "cell" to 4) is Outcome.Rejected)
        assertTrue(TicTacToe.play(state, 1, "cell" to 9) is Outcome.Rejected)
        assertTrue(TicTacToe.play(state, 1, "cell" to -1) is Outcome.Rejected)
        assertTrue(TicTacToe.move(state, 1, JsonObject(emptyMap()), rng) is Outcome.Rejected)
        assertTrue(TicTacToe.move(state, 1, buildJsonObject { put("cell", "vier") }, rng) is Outcome.Rejected)
    }

    @Test fun `Tic-Tac-Toe erkennt jede Gewinnreihe`() {
        val lines = listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6))
        lines.forEach { line ->
            val others = (0..8).filter { it !in line }.take(2)
            var state = ttt().state
            // Platz 0 setzt die Reihe, Platz 1 zwei andere Felder (Platz 1 darf dabei keine eigene Reihe bilden)
            val order = listOf(0 to line[0], 1 to others[0], 0 to line[1], 1 to others[1], 0 to line[2])
            var last: Outcome.Applied? = null
            order.forEach { (seat, cell) -> last = TicTacToe.play(state, seat, "cell" to cell).applied(); state = last!!.state }
            assertEquals(0, last!!.result?.winner, "Reihe $line")
            assertEquals(line.sorted(), state.ints("line").sorted())
        }
    }

    @Test fun `Tic-Tac-Toe endet unentschieden bei vollem Brett`() {
        // X O X / X O O / O X X  ergibt ein Unentschieden
        val moves = listOf(0 to 0, 1 to 1, 0 to 2, 1 to 4, 0 to 3, 1 to 5, 0 to 7, 1 to 6, 0 to 8)
        var state = ttt().state
        var last: Outcome.Applied? = null
        moves.forEach { (seat, cell) -> last = TicTacToe.play(state, seat, "cell" to cell).applied(); state = last!!.state }
        assertNotNull(last!!.result)
        assertNull(last!!.result!!.winner)
    }

    // --- Vier gewinnt ---

    private fun c4(): Created = ConnectFour.create(JsonObject(emptyMap()), "de", rng)

    @Test fun `Vier gewinnt laesst Steine nach unten fallen`() {
        var state = c4().state
        state = ConnectFour.play(state, 0, "col" to 3).applied().state
        assertEquals(1, state.ints("board")[5 * 7 + 3])
        state = ConnectFour.play(state, 1, "col" to 3).applied().state
        assertEquals(2, state.ints("board")[4 * 7 + 3])
    }

    @Test fun `Vier gewinnt lehnt volle Spalten und falsche Spalten ab`() {
        var state = c4().state
        repeat(6) { i -> state = ConnectFour.play(state, i % 2, "col" to 0).applied().state }
        assertTrue(ConnectFour.play(state, 0, "col" to 0) is Outcome.Rejected)
        assertTrue(ConnectFour.play(state, 0, "col" to 7) is Outcome.Rejected)
        assertTrue(ConnectFour.play(state, 0, "col" to -1) is Outcome.Rejected)
    }

    private fun playAll(moves: List<Pair<Int, Int>>): Outcome.Applied {
        var state = c4().state
        var last: Outcome.Applied? = null
        moves.forEach { (seat, col) -> last = ConnectFour.play(state, seat, "col" to col).applied(); state = last!!.state }
        return last!!
    }

    @Test fun `Vier gewinnt erkennt waagerecht senkrecht und beide Diagonalen`() {
        // waagerecht: 0 legt Spalten 0-3 unten, 1 legt darüber
        assertEquals(0, playAll(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 0 to 2, 1 to 2, 0 to 3)).result?.winner)
        // senkrecht: 0 stapelt Spalte 0, 1 Spalte 1
        assertEquals(0, playAll(listOf(0 to 0, 1 to 1, 0 to 0, 1 to 1, 0 to 0, 1 to 1, 0 to 0)).result?.winner)
        // Diagonale steigend (von unten links nach oben rechts)
        assertEquals(0, playAll(listOf(0 to 0, 1 to 1, 0 to 1, 1 to 2, 0 to 6, 1 to 2, 0 to 2, 1 to 3, 0 to 6, 1 to 3, 0 to 3, 1 to 6, 0 to 3)).result?.winner)
        // Diagonale fallend (von oben links nach unten rechts), gespiegelt zur vorigen
        assertEquals(0, playAll(listOf(0 to 6, 1 to 5, 0 to 5, 1 to 4, 0 to 0, 1 to 4, 0 to 4, 1 to 3, 0 to 0, 1 to 3, 0 to 3, 1 to 0, 0 to 3)).result?.winner)
    }

    @Test fun `Vier gewinnt meldet die Felder der Gewinnreihe und stoppt den Zug`() {
        val out = playAll(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 0 to 2, 1 to 2, 0 to 3))
        assertEquals(listOf(35, 36, 37, 38), out.state.ints("line").sorted())
        assertNull(out.turn)
    }

    @Test fun `Vier gewinnt erkennt keine Reihe aus drei`() {
        val out = playAll(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 0 to 2))
        assertNull(out.result)
        assertEquals(1, out.turn)
    }
}
