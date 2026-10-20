package de.nicgeon.couplesapp.games

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R

/** Wie das Spiel in der Liste und über dem Brett beschrieben wird (rein, damit es sich ohne Oberfläche prüfen lässt). */
sealed interface GameStatus {
    data object InvitedMe : GameStatus
    data object InvitedThem : GameStatus
    data object MyTurn : GameStatus
    data object TheirTurn : GameStatus
    data class Done(val result: String?) : GameStatus
}

fun statusOf(game: GameInfo): GameStatus = when {
    game.isInvited -> if (game.seat == 1) GameStatus.InvitedMe else GameStatus.InvitedThem
    game.isFinished -> GameStatus.Done(game.result)
    game.turnMine -> GameStatus.MyTurn
    else -> GameStatus.TheirTurn
}

@StringRes
fun resultText(result: String?): Int = when (result) {
    "win" -> R.string.games_result_win
    "lose" -> R.string.games_result_lose
    "draw" -> R.string.games_result_draw
    else -> R.string.games_result_done
}

/** Die Liste der Übersicht in Gruppen: wo ich dran bin, Einladungen an mich, worauf ich warte, zuletzt beendet. */
data class GameGroups(val myTurn: List<GameInfo>, val invitesMe: List<GameInfo>, val waiting: List<GameInfo>, val finished: List<GameInfo>) {
    val isEmpty: Boolean get() = myTurn.isEmpty() && invitesMe.isEmpty() && waiting.isEmpty() && finished.isEmpty()
}

fun groupGames(games: List<GameInfo>): GameGroups = GameGroups(
    myTurn = games.filter { it.isActive && it.turnMine },
    invitesMe = games.filter { it.invitesMe },
    waiting = games.filter { (it.isActive && !it.turnMine) || (it.isInvited && it.seat == 0) },
    finished = games.filter { it.isFinished }
)

/** Von dieser Art läuft schon ein Spiel oder wartet auf Antwort (der Server lässt nur eins je Art offen zu). */
fun hasOpenGame(games: List<GameInfo>, kind: GameKind): Boolean = games.any { it.kind == kind.wire && !it.isFinished }

/** Was nach einer fehlgeschlagenen Abfrage des Spiels zu tun ist. */
enum class GameLoadFailure {
    /** Eine neuere Abfrage hat diese ersetzt: kein Fehler, die Ausnahme wird weitergereicht. */
    CANCELLED,

    /** Der Server kennt das Spiel nicht mehr (404: die andere Person hat es beendet): zurück zur Übersicht. */
    GONE,

    /** Noch kein Stand da: den Fehler anzeigen. */
    SHOW,

    /** Netzabbruch o. Ä. bei schon gezeigtem Brett: es bleibt stehen, die nächste Änderung holt den Stand neu. */
    KEEP
}

fun gameLoadFailure(error: Throwable, hasDetail: Boolean, status: Int? = (error as? io.ktor.client.plugins.ResponseException)?.response?.status?.value): GameLoadFailure = when {
    error is kotlinx.coroutines.CancellationException -> GameLoadFailure.CANCELLED
    status == 404 -> GameLoadFailure.GONE
    hasDetail -> GameLoadFailure.KEEP
    else -> GameLoadFailure.SHOW
}
