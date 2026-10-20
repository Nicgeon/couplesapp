package de.nicgeon.couplesapp.games

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay

/** Was in einem Spiel kurz zu spüren sein soll. */
enum class GameBeat { YOUR_TURN, HIT, SUNK, WON, LOST, DRAW }

/**
 * Welche Rückmeldungen ein neuer Stand auslöst, verglichen mit dem davor (rein, damit es sich ohne Gerät prüfen lässt). Beim ersten Laden ([previous] null)
 * kommt nichts: wer das Spiel öffnet, soll nicht gleich vibrieren. Ein Ende geht vor „du bist dran“; Treffer und Versenken stammen aus meinen Schüssen.
 */
fun beatsFor(previous: GameDetail?, next: GameDetail): List<GameBeat> {
    if (previous == null || previous.game.id != next.game.id) return emptyList()
    if (next.game.isFinished && !previous.game.isFinished) {
        return listOf(when (next.game.result) { "win" -> GameBeat.WON; "lose" -> GameBeat.LOST; else -> GameBeat.DRAW })
    }
    val beats = mutableListOf<GameBeat>()
    if (next.game.kind == GameKind.BATTLESHIP.wire) {
        val hitsBefore = previous.state.objs("myShots").count { it.bool("hit") == true }
        val hitsNow = next.state.objs("myShots").count { it.bool("hit") == true }
        val sunkBefore = previous.state.arr("sunk")?.size ?: 0
        val sunkNow = next.state.arr("sunk")?.size ?: 0
        if (sunkNow > sunkBefore) beats += GameBeat.SUNK else if (hitsNow > hitsBefore) beats += GameBeat.HIT
    }
    if (next.game.isActive && next.game.turnMine && !previous.game.turnMine) beats += GameBeat.YOUR_TURN
    return beats
}

/** Vibrationen für die Spiele über das System (es beachtet die eigene Einstellung für Berührungsfeedback); aus, wenn der Schalter in Konto > Darstellung aus ist. */
class GameHaptics(private val feedback: HapticFeedback?) {
    /** Ein leichtes Ticken, wenn ich etwas antippe oder ziehe. */
    fun tick() { feedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    fun confirm() { feedback?.performHapticFeedback(HapticFeedbackType.Confirm) }

    fun reject() { feedback?.performHapticFeedback(HapticFeedbackType.Reject) }

    /** Ein Takt aus einem oder mehreren Impulsen mit kurzer Pause dazwischen. */
    suspend fun play(beat: GameBeat) {
        val f = feedback ?: return
        when (beat) {
            GameBeat.YOUR_TURN -> { f.performHapticFeedback(HapticFeedbackType.Confirm); delay(PAUSE_MS); f.performHapticFeedback(HapticFeedbackType.Confirm) }
            GameBeat.HIT -> f.performHapticFeedback(HapticFeedbackType.LongPress)
            GameBeat.SUNK -> { f.performHapticFeedback(HapticFeedbackType.LongPress); delay(PAUSE_MS); f.performHapticFeedback(HapticFeedbackType.LongPress) }
            GameBeat.WON -> { repeat(3) { f.performHapticFeedback(HapticFeedbackType.Confirm); delay(PAUSE_MS) } }
            GameBeat.LOST -> f.performHapticFeedback(HapticFeedbackType.Reject)
            GameBeat.DRAW -> f.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
    }

    companion object {
        private const val PAUSE_MS = 160L
        /** Ohne Vibration (Schalter aus, Render-Prüfstand, Tests). */
        val None = GameHaptics(null)
    }
}

@Composable
fun rememberGameHaptics(enabled: Boolean): GameHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(enabled, feedback) { if (enabled) GameHaptics(feedback) else GameHaptics.None }
}
