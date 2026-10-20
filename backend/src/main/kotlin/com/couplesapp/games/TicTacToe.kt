package com.couplesapp.games

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/** Tic-Tac-Toe: 3 × 3, Platz 0 setzt ein X (1), Platz 1 ein O (2). Zug: `{"cell": 0..8}`. */
object TicTacToe : GameEngine {
    override val kind = "tictactoe"

    private val LINES = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6)
    )

    override fun create(options: JsonObject, language: String, rng: Random): Created =
        Created(JsonObject(mapOf("board" to intArray(List(9) { 0 }))), turn = rng.nextInt(2))

    /** Die Felder der Gewinnreihe, oder null. */
    internal fun winningLine(board: List<Int>): List<Int>? = LINES.firstOrNull { l -> board[l[0]] != 0 && board[l[0]] == board[l[1]] && board[l[1]] == board[l[2]] }

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val board = state.ints("board")?.toMutableList() ?: return reject("Ungültiger Spielstand")
        val cell = move.int("cell") ?: return reject("Ungültiger Zug")
        if (cell !in 0..8) return reject("Ungültiger Zug")
        if (board[cell] != 0) return reject("Das Feld ist schon belegt")
        board[cell] = seat + 1
        val line = winningLine(board)
        val next = JsonObject(mapOf("board" to intArray(board), "last" to JsonPrimitive(cell)) + if (line != null) mapOf("line" to intArray(line)) else emptyMap())
        return when {
            line != null -> Outcome.Applied(next, null, GameResult(winner = seat))
            board.none { it == 0 } -> Outcome.Applied(next, null, GameResult(winner = null))
            else -> Outcome.Applied(next, other(seat))
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = state
}
