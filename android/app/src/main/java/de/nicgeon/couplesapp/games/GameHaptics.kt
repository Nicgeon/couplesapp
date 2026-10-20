package de.nicgeon.couplesapp.games

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.delay

/**
 * Was in einem Spiel kurz zu spüren sein soll. [shake] ist die Stärke des Bildschirmwackelns (0 = keins, 1 = kräftig); es entfällt bei „Weniger Bewegung“.
 * Schiffe versenken: [HIT]/[SUNK] sind meine Schüsse, [INCOMING_HIT]/[SHIP_LOST] die des anderen auf meine Flotte.
 */
enum class GameBeat(val shake: Float = 0f) { YOUR_TURN, HIT, SUNK(0.7f), INCOMING_HIT(0.4f), SHIP_LOST(1f), WON, LOST, DRAW }

/**
 * Welche Rückmeldungen ein neuer Stand auslöst, verglichen mit dem davor (rein, damit es sich ohne Gerät prüfen lässt). Beim ersten Laden ([previous] null)
 * kommt nichts: wer das Spiel öffnet, soll nicht gleich vibrieren. Ein Ende geht vor „du bist dran“; Treffer und Versenken stammen aus meinen Schüssen.
 */
fun beatsFor(previous: GameDetail?, next: GameDetail): List<GameBeat> {
    if (previous == null || previous.game.id != next.game.id) return emptyList()
    val beats = mutableListOf<GameBeat>()
    if (next.game.kind == GameKind.BATTLESHIP.wire) beats += battleshipBeats(previous.state, next.state)
    if (next.game.isFinished && !previous.game.isFinished) {
        beats += when (next.game.result) { "win" -> GameBeat.WON; "lose" -> GameBeat.LOST; else -> GameBeat.DRAW }
    } else if (next.game.isActive && next.game.turnMine && !previous.game.turnMine) {
        beats += GameBeat.YOUR_TURN
    }
    return beats
}

/** Schiffe versenken: was mein Schuss und der Schuss des anderen seit dem letzten Stand getroffen oder versenkt haben. */
private fun battleshipBeats(before: JsonObject, now: JsonObject): List<GameBeat> {
    val beats = mutableListOf<GameBeat>()
    val hitsBefore = before.objs("myShots").count { it.bool("hit") == true }
    val hitsNow = now.objs("myShots").count { it.bool("hit") == true }
    if ((now.arr("sunk")?.size ?: 0) > (before.arr("sunk")?.size ?: 0)) beats += GameBeat.SUNK else if (hitsNow > hitsBefore) beats += GameBeat.HIT
    // Der Schuss des anderen: traf er ein Schiff von mir, und war es das letzte Feld dieses Schiffs?
    val ships = BattleshipRules.parse(now.arr("myShips")) ?: return beats
    val shotsBefore = before.ints("theirShots").toSet()
    val shotsNow = now.ints("theirShots").toSet()
    val fresh = shotsNow - shotsBefore
    if (fresh.isEmpty()) return beats
    val lost = ships.any { s -> s.cells.all { it in shotsNow } && !s.cells.all { it in shotsBefore } }
    if (lost) beats += GameBeat.SHIP_LOST else if (ships.any { s -> s.cells.any { it in fresh } }) beats += GameBeat.INCOMING_HIT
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
            GameBeat.INCOMING_HIT -> f.performHapticFeedback(HapticFeedbackType.Reject)
            GameBeat.SHIP_LOST -> { repeat(2) { f.performHapticFeedback(HapticFeedbackType.Reject); delay(PAUSE_MS) }; f.performHapticFeedback(HapticFeedbackType.LongPress) }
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
