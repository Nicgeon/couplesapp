package de.nicgeon.couplesapp.games

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.outlined.Grid3x3
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Style
import androidx.compose.ui.graphics.vector.ImageVector
import de.nicgeon.couplesapp.R

/** Die Spiele, in der Reihenfolge der Auswahl. [wire] ist die Art, wie der Server sie nennt. */
enum class GameKind(val wire: String, @StringRes val title: Int, @StringRes val blurb: Int, val icon: ImageVector) {
    TICTACTOE("tictactoe", R.string.games_tictactoe, R.string.games_tictactoe_blurb, Icons.Outlined.Grid3x3),
    CONNECT4("connect4", R.string.games_connect4, R.string.games_connect4_blurb, Icons.Outlined.Apps),
    BATTLESHIP("battleship", R.string.games_battleship, R.string.games_battleship_blurb, Icons.Outlined.DirectionsBoat),
    MEMORY("memory", R.string.games_memory, R.string.games_memory_blurb, Icons.Outlined.Style),
    DRAW("draw", R.string.games_draw, R.string.games_draw_blurb, Icons.Outlined.Brush),
    WORDLE("wordle", R.string.games_wordle, R.string.games_wordle_blurb, Icons.Outlined.Spellcheck),
    TRUTHDARE("truthdare", R.string.games_truthdare, R.string.games_truthdare_blurb, Icons.Outlined.QuestionAnswer),
    KNOWME("knowme", R.string.games_knowme, R.string.games_knowme_blurb, Icons.Outlined.Psychology);

    companion object {
        fun fromWire(value: String): GameKind? = entries.firstOrNull { it.wire == value }
    }
}
