package de.nicgeon.couplesapp.games

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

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

/** Pausen zwischen den Wiederholungen einer Abfrage: nach dem Zurückkehren in die App wacht das Netz oft erst nach einem Moment auf. */
val LOAD_RETRY_PAUSES_MS: List<Long> = listOf(1_500L, 3_000L, 6_000L)

/** Ein Fehler, den eine Wiederholung nicht behebt: der Server hat die Anfrage verstanden und abgelehnt (4xx, außer „zu spät“ und „zu viele“). */
fun isPermanentLoadError(error: Throwable, status: Int? = (error as? io.ktor.client.plugins.ResponseException)?.response?.status?.value): Boolean =
    status != null && status in 400..499 && status != 408 && status != 429

/**
 * Holt etwas vom Server und versucht es bei einem Netzfehler nach den [pauses] noch einmal. Ohne das bleibt nach dem Zurückkehren in die App eine alte Liste
 * stehen, wenn die erste Abfrage im aufwachenden Netz scheitert (so fehlte eine Einladung, die man über die Meldung öffnete). Eine abgebrochene Abfrage
 * (neuere ersetzt sie) wird nicht wiederholt, und die Pause bricht mit ab.
 */
suspend fun <T> loadWithRetry(pauses: List<Long> = LOAD_RETRY_PAUSES_MS, permanent: (Throwable) -> Boolean = ::isPermanentLoadError, load: suspend () -> Result<T>): Result<T> {
    var result = load()
    for (pause in pauses) {
        val error = result.exceptionOrNull() ?: return result
        if (error is CancellationException || permanent(error)) return result
        delay(pause)
        result = load()
    }
    return result
}

/**
 * Der Fokus-Modus: Während ich zeichne, nimmt das Blatt den ganzen Bildschirm (ohne Rahmen, Zuganzeige und Navigationsleiste), damit Platz zum Malen ist.
 * Er gilt, solange das Spiel läuft, ich dran bin und die Runde im Zeichnen steht.
 */
internal fun gameFocus(kind: GameKind, game: GameInfo, state: kotlinx.serialization.json.JsonObject): Boolean =
    kind == GameKind.DRAW && game.isActive && state.str("phase") == "draw" && state.int("drawer") == game.seat

/**
 * Ob die Navigationsleiste der Startseite weichen soll: im Fokus-Modus des Zeichnens ganz, und im Wörter-Duell, solange man tippen kann (die Tastatur braucht
 * den Platz; Zurück führt wie immer heraus).
 */
internal fun hidesNavigation(kind: GameKind, game: GameInfo, state: kotlinx.serialization.json.JsonObject): Boolean =
    gameFocus(kind, game, state) || (kind == GameKind.WORDLE && game.isActive && state.objs("mine").size < (state.int("maxGuesses") ?: 6))
