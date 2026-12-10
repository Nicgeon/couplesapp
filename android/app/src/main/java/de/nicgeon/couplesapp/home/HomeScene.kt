package de.nicgeon.couplesapp.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import de.nicgeon.couplesapp.voucher.Voucher
import de.nicgeon.couplesapp.voucher.VoucherStatus
import kotlinx.serialization.Serializable

// Lebendige Möbel: Pinnwand, Rucksack, Dankbarkeitsglas, Ideenglas, Teelicht, Geschenke und Spielbrett zeigen, wie voll sie sind und was gerade wartet.
// Die ersten vier kommen über GET /home/scene (nur Arten, Stände und gedeckelte Mengen), Spiele, Gutscheine und Kerze kennt die App schon.

/** Die Pinnwand: Arten der offenen Träume (älteste zuerst), Stelle des ersten mit Termin, erlebte (höchstens zwei), Ziel, heute angefeuert, Jahresgespräch. */
@Serializable
data class SceneBoard(
    val dreams: List<String> = emptyList(), val planned: Int = -1, val lived: Int = 0, val goal: Boolean = false, val cheered: Boolean = false,
    val yearTalk: Boolean = false
)

/** Der Rucksack: Vorschlag wartet auf mich, angenommen, Tage bis zum Termin, Aufnäher je erlebter Art. */
@Serializable
data class ScenePack(val waiting: Boolean = false, val accepted: Boolean = false, val days: Int? = null, val patches: List<String> = emptyList())

/** Das Glas: Zettel darin (höchstens 40) und gefaltete an mich. */
@Serializable
data class SceneThanks(val notes: Int = 0, val unread: Int = 0)

@Serializable
data class HomeScene(val board: SceneBoard = SceneBoard(), val pack: ScenePack = ScenePack(), val thanks: SceneThanks = SceneThanks(), val ideas: Int = 0)

/** Was auf dem Spielbrett liegt: Ruhe, eine Einladung an mich, ich bin dran, die andere Person ist dran. */
enum class BoardGame { IDLE, INVITE, MY_TURN, THEIR_TURN }

/** Wie voll das Dankbarkeitsglas aussieht (für Bildschirmleser und Liste, nie als Zahl). */
enum class JarFill(@StringRes val text: Int) {
    EMPTY(R.string.lively_jar_empty), FEW(R.string.lively_jar_few), HALF(R.string.lively_jar_half), FULL(R.string.lively_jar_full)
}

/** Der Rucksack, wie er gezeichnet wird: [packed] prall mit Schlafsack und Flasche, [card] eine Karte steckt heraus, [days] am Anhänger. */
data class PackView(val packed: Boolean = false, val card: Boolean = false, val days: Int? = null, val patches: List<String> = emptyList())

object SceneLogic {
    /** So viele Zettel passen sichtbar ins Glas. */
    const val JAR_SPOTS = 12
    const val IDEA_SPOTS = 10
    const val BOARD_SPOTS = 6

    /** Zettel, die im Glas zu sehen sind: die ersten sechs einzeln, danach langsamer, bei 40 ist es voll. */
    fun jarPapers(notes: Int): Int = when {
        notes <= 0 -> 0
        notes <= 6 -> notes
        else -> (6 + ((notes - 6) * 6 + 33) / 34).coerceAtMost(JAR_SPOTS)
    }

    fun jarFill(notes: Int): JarFill = when (jarPapers(notes)) {
        0 -> JarFill.EMPTY
        in 1..5 -> JarFill.FEW
        in 6..10 -> JarFill.HALF
        else -> JarFill.FULL
    }

    /** Der Rucksack: ein wartender Vorschlag (vom Server oder schon lokal bekannt) steckt als Karte heraus, ein angenommenes Abenteuer macht ihn prall. */
    fun pack(p: ScenePack?, waitingLocal: Int): PackView =
        PackView(packed = p?.accepted == true, card = (p?.waiting == true) || waitingLocal > 0, days = p?.days?.takeIf { p.accepted }, patches = p?.patches.orEmpty().take(6))

    /** Einladung an mich vor „ich bin dran“ vor „die andere Person ist dran“. */
    fun gameBoard(invites: Int, myTurns: Int, theirTurns: Int): BoardGame = when {
        invites > 0 -> BoardGame.INVITE
        myTurns > 0 -> BoardGame.MY_TURN
        theirTurns > 0 -> BoardGame.THEIR_TURN
        else -> BoardGame.IDLE
    }

    /** Offene Gutscheine an mich (höchstens drei Päckchen) und ob einer auf meine Bestätigung wartet (dann steht mindestens ein Päckchen offen da). */
    fun gifts(vouchers: List<Voucher>): Pair<Int, Boolean> {
        val open = vouchers.count { it.isRecipient && !it.expired && (it.status == VoucherStatus.OPEN || it.status == VoucherStatus.REQUESTED) }
        val confirm = vouchers.any { it.can.confirm }
        return (if (confirm) maxOf(open, 1) else open).coerceAtMost(3) to confirm
    }

    /** Wie viel der Offline-Zeit noch bleibt (1 gerade angezündet, 0 vorbei). */
    fun candleLeft(minutesLeft: Int, minutes: Int): Float = if (minutes <= 0) 1f else (minutesLeft.toFloat() / minutes).coerceIn(0f, 1f)

    /** Was sich seit dem letzten Stand verändert hat und eine Bewegung bekommt (nie beim ersten Laden). */
    data class Changes(val newDream: Boolean = false, val cheer: Boolean = false, val newNote: Boolean = false, val newIdea: Boolean = false, val packed: Boolean = false)

    fun changes(before: HomeScene?, after: HomeScene?): Changes {
        if (before == null || after == null) return Changes()
        return Changes(
            newDream = after.board.dreams.size > before.board.dreams.size,
            cheer = after.board.cheered && !before.board.cheered,
            newNote = jarPapers(after.thanks.notes) > jarPapers(before.thanks.notes) || after.thanks.notes > before.thanks.notes,
            newIdea = after.ideas > before.ideas,
            packed = after.pack.accepted && !before.pack.accepted
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------- Texte

private fun joinLine(parts: List<String>): String? = parts.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.joinToString(", ")

/** Ein Satzteil für Bildschirmleser und Listenzeile (beginnt klein, die Liste setzt den ersten Buchstaben groß). */
object LivelyTexts {
    fun board(b: SceneBoard?): String? {
        if (b == null) return null
        val parts = mutableListOf<String>()
        if (b.dreams.isEmpty() && b.lived == 0 && !b.goal) parts += t(R.string.lively_board_empty)
        if (b.dreams.isNotEmpty()) parts += tPlural(R.plurals.lively_board_dreams, b.dreams.size, b.dreams.size)
        if (b.planned >= 0) parts += t(R.string.lively_board_planned)
        if (b.lived > 0) parts += t(R.string.lively_board_lived)
        if (b.cheered) parts += t(R.string.lively_board_cheered)
        if (b.yearTalk) parts += t(R.string.lively_board_year)
        return joinLine(parts)
    }

    fun pack(p: PackView, partnerName: String): String? {
        val parts = mutableListOf<String>()
        if (p.card) parts += t(R.string.today_adventure_title, partnerName)
        parts += when {
            p.packed && p.days == 0 -> t(R.string.lively_pack_today)
            p.packed && p.days != null -> tPlural(R.plurals.lively_pack_days, p.days, p.days)
            p.packed -> t(R.string.lively_pack_packed)
            !p.card -> t(R.string.lively_pack_slack)
            else -> ""
        }
        if (p.patches.isNotEmpty()) parts += tPlural(R.plurals.lively_pack_patches, p.patches.size, p.patches.size)
        return joinLine(parts)
    }

    fun jar(s: SceneThanks?, unread: Int, partnerName: String): String? {
        val parts = mutableListOf<String>()
        if (unread > 0) parts += t(R.string.thanks_new_from, partnerName)
        if (s != null) parts += t(SceneLogic.jarFill(s.notes).text)
        return joinLine(parts)
    }

    fun ideas(ideas: Int?): String? = when {
        ideas == null || ideas <= 0 -> null
        ideas >= SceneLogic.IDEA_SPOTS -> t(R.string.lively_ideas_full)
        else -> tPlural(R.plurals.lively_ideas, ideas, ideas)
    }

    fun candle(lit: Boolean, minutesLeft: Int?): String? = if (lit && minutesLeft != null && minutesLeft > 0) tPlural(R.plurals.lively_candle_left, minutesLeft, minutesLeft) else null

    fun gifts(count: Int, confirm: Boolean): String? = when {
        confirm -> t(R.string.lively_gifts_confirm)
        count > 0 -> tPlural(R.plurals.lively_gifts, count, count)
        else -> null
    }

    fun games(g: BoardGame, partnerName: String): String? = when (g) {
        BoardGame.INVITE -> t(R.string.lively_games_invite, partnerName)
        BoardGame.MY_TURN -> t(R.string.lively_games_my_turn)
        BoardGame.THEIR_TURN -> t(R.string.lively_games_their_turn, partnerName)
        BoardGame.IDLE -> null
    }

    /** Beschreibung eines Möbels für den Bildschirmleser: fester Name, dann der Stand. */
    fun describe(base: String, line: String?): String = if (line.isNullOrBlank()) base else "${base.trimEnd('.')}. ${line.replaceFirstChar { it.uppercase() }}"

    /** Untertitel der Listenzeile: der Stand, sonst der feste Text. */
    fun subtitle(line: String?, fallback: String): String = line?.replaceFirstChar { it.uppercase() } ?: fallback
}

// ---------------------------------------------------------------------------------------------------------------- Laden

/**
 * Hält [AppViewModel.homeScene] frisch: beim Betreten der Startseite, beim Zurückkehren in die App und nach Meldungen zu Pinnwand, Abenteuern, Glas und
 * Listen (auch den stillen). Der Stand bleibt im ViewModel, damit die Startseite nach einer Unterseite gleich wieder das Richtige zeigt.
 */
@Composable
internal fun rememberHomeScene(viewModel: AppViewModel, token: String): HomeScene? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val resumes = remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        // Beim Anmelden meldet der Lebenszyklus den laufenden Zustand gleich nach: das erste ON_RESUME ist der Start, den der Abruf unten schon abdeckt
        var first = true
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { if (first) first = false else resumes.intValue++ } }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(token, resumes.intValue) { viewModel.apiClient.homeScene(token).onSuccess { viewModel.homeScene = it } }
    LaunchedEffect(token) {
        PushBus.events.collect { e ->
            if (e.type in SCENE_EVENTS) viewModel.apiClient.homeScene(token).onSuccess { viewModel.homeScene = it }
        }
    }
    return viewModel.homeScene
}

private val SCENE_EVENTS = setOf(PushEventType.DREAMS, PushEventType.ADVENTURE, PushEventType.THANKS, PushEventType.PARTNER_LIST)
