package de.nicgeon.couplesapp.games

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R

/** Die Spiele, in der Reihenfolge der Auswahl. [wire] ist die Art, wie der Server sie nennt. */
enum class GameKind(val wire: String, @StringRes val title: Int, @StringRes val blurb: Int) {
    TICTACTOE("tictactoe", R.string.games_tictactoe, R.string.games_tictactoe_blurb),
    CONNECT4("connect4", R.string.games_connect4, R.string.games_connect4_blurb),
    BATTLESHIP("battleship", R.string.games_battleship, R.string.games_battleship_blurb),
    MEMORY("memory", R.string.games_memory, R.string.games_memory_blurb),
    DRAW("draw", R.string.games_draw, R.string.games_draw_blurb),
    WORDLE("wordle", R.string.games_wordle, R.string.games_wordle_blurb),
    TRUTHDARE("truthdare", R.string.games_truthdare, R.string.games_truthdare_blurb),
    KNOWME("knowme", R.string.games_knowme, R.string.games_knowme_blurb);

    companion object {
        fun fromWire(value: String): GameKind? = entries.firstOrNull { it.wire == value }
    }
}
