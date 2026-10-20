package com.couplesapp.games

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/** Vier gewinnt: 7 Spalten, 6 Reihen (Reihe 0 oben), Platz 0 wirft rot (1), Platz 1 gelb (2). Zug: `{"col": 0..6}`. */
object ConnectFour : GameEngine {
    override val kind = "connect4"
    const val COLS = 7
    const val ROWS = 6

    override fun create(options: JsonObject, language: String, rng: Random): Created =
        Created(JsonObject(mapOf("board" to intArray(List(COLS * ROWS) { 0 }))), turn = rng.nextInt(2))

    /** Vier in einer Reihe, die [index] enthält (waagerecht, senkrecht, beide Diagonalen); die Felder der Reihe, oder null. */
    internal fun lineThrough(board: List<Int>, index: Int): List<Int>? {
        val mark = board[index]
        if (mark == 0) return null
        val row = index / COLS
        val col = index % COLS
        for ((dr, dc) in listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)) {
            val cells = mutableListOf(index)
            for (sign in listOf(1, -1)) {
                var r = row + dr * sign
                var c = col + dc * sign
                while (r in 0 until ROWS && c in 0 until COLS && board[r * COLS + c] == mark) {
                    if (sign == 1) cells.add(r * COLS + c) else cells.add(0, r * COLS + c)
                    r += dr * sign; c += dc * sign
                }
            }
            if (cells.size >= 4) return cells
        }
        return null
    }

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val board = state.ints("board")?.toMutableList()?.takeIf { it.size == COLS * ROWS } ?: return reject("Ungültiger Spielstand")
        val col = move.int("col") ?: return reject("Ungültiger Zug")
        if (col !in 0 until COLS) return reject("Ungültiger Zug")
        val row = (ROWS - 1 downTo 0).firstOrNull { board[it * COLS + col] == 0 } ?: return reject("Die Spalte ist voll")
        val index = row * COLS + col
        board[index] = seat + 1
        val line = lineThrough(board, index)
        val next = JsonObject(mapOf("board" to intArray(board), "last" to JsonPrimitive(index)) + if (line != null) mapOf("line" to intArray(line)) else emptyMap())
        return when {
            line != null -> Outcome.Applied(next, null, GameResult(winner = seat))
            board.none { it == 0 } -> Outcome.Applied(next, null, GameResult(winner = null))
            else -> Outcome.Applied(next, other(seat))
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = state
}
