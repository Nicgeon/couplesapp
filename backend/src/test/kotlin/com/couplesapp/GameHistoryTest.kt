package com.couplesapp

import com.couplesapp.routes.GameHistoryMath
import com.couplesapp.routes.ReviewMath
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** Verlauf der Partien: die Rechenregeln ohne Datenbank. */
class GameHistoryTest {
    private val anna = UUID.fromString("00000000-0000-0000-0000-00000000000a")
    private val ben = UUID.fromString("00000000-0000-0000-0000-00000000000b")
    private fun row(kind: String, result: String, winner: UUID? = null) = GameHistoryMath.Row(kind, result, winner)

    @Test
    fun `Der Ausgang wird aus Sicht der Person gelesen`() {
        assertEquals("win", GameHistoryMath.viewerResult("win", anna, anna))
        assertEquals("lose", GameHistoryMath.viewerResult("win", anna, ben))
        assertEquals("draw", GameHistoryMath.viewerResult("draw", null, anna))
        assertEquals("done", GameHistoryMath.viewerResult("done", null, ben))
    }

    @Test
    fun `Summen je Person und je Art`() {
        val rows = listOf(
            row("tictactoe", "win", anna), row("tictactoe", "win", ben), row("tictactoe", "draw"),
            row("connect4", "win", anna), row("knowme", "done"), row("memory", "win", ben)
        )
        val a = GameHistoryMath.totals(rows, anna)
        assertEquals(6, a.played); assertEquals(2, a.won); assertEquals(2, a.lost); assertEquals(1, a.draw); assertEquals(1, a.done)
        // Die häufigste Art zuerst, dann nach Namen
        assertEquals(listOf("tictactoe", "connect4", "knowme", "memory"), a.kinds.map { it.kind })
        assertEquals(3, a.kinds.first().played); assertEquals(1, a.kinds.first().won); assertEquals(1, a.kinds.first().lost)
        val b = GameHistoryMath.totals(rows, ben)
        assertEquals(2, b.won); assertEquals(2, b.lost)
        assertEquals(0, GameHistoryMath.totals(emptyList(), anna).played)
    }

    @Test
    fun `Die Partien der Woche im Rueckblick`() {
        val rows = listOf(row("wordle", "win", anna), row("wordle", "win", ben), row("truthdare", "done"), row("battleship", "draw"))
        val g = ReviewMath.gamesOf(rows, anna)
        assertEquals(4, g.played); assertEquals(1, g.won); assertEquals(1, g.lost); assertEquals(1, g.draw); assertEquals(1, g.together)
        assertEquals("wordle", g.kinds.first().kind); assertEquals(2, g.kinds.first().count)
        assertEquals(0, ReviewMath.gamesOf(emptyList(), anna).played)
    }
}
