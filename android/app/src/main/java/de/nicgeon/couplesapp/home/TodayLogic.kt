package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.games.GameKind

/** Was die „Heute“-Karte nennen kann. Die Reihenfolge ist die Rangfolge: das Erste, was offen ist, steht auf der Karte, der Rest hinter „+n“. */
enum class TodayKind { OFFLINE, QUARREL, GOOD_NEWS, REVIEW, GAME, DAILY, THANKS, PET, STREAK, WEEK_TALK, ADVENTURE, YEAR_TALK, VOUCHER, COUNTDOWN }

/** Was gerade offen ist, nur als Zustände und Zahlen (nie Inhalte von Antworten, Gutscheinen oder Spielen). */
data class TodayInput(
    val partnerName: String,
    /** Einladungen an mich und Partien, in denen ich dran bin; [gameKind] ist die Art, wenn es genau eine solche Partie gibt */
    val gameInvites: Int = 0,
    val gameTurns: Int = 0,
    val gameKind: String? = null,
    val dailyOpen: Boolean = false,
    /** Die offene Frage ist eine Frage von damals (Roadmap Punkt 28) */
    val dailyRepeat: Boolean = false,
    val petName: String? = null,
    /** "OK", "HUNGRY", "SAD" oder "AWAY" */
    val petStatus: String = "OK",
    /** 0 gesund, 1 und 2 welkt, 3 zerfallen (dann gibt es nichts mehr zu retten) */
    val plantWilt: Int = 0,
    val reviewNew: Boolean = false,
    /** Gutscheine, die mein Partner einlösen will und die ich bestätigen oder ablehnen soll */
    val vouchersToConfirm: Int = 0,
    val countdownDays: Int? = null,
    val countdownName: String? = null,
    /** Der „Heute ist es so weit!“-Hinweis wurde für heute schon weggetippt */
    val countdownDismissed: Boolean = false,
    /** Das Jahresgespräch der Pinnwand ist dran (um den Jahrestag, noch nicht geführt): die Jahre; 0 = nicht dran */
    val yearTalkYears: Int = 0,
    /** Die andere Person hat ihren Brief zum Wochengespräch versiegelt, ich noch nicht (sonst hakt die Karte nie nach) */
    val weekTalkWaiting: Boolean = false,
    /** Abenteuer-Vorschläge der anderen Person, die auf mich warten */
    val adventureWaiting: Int = 0,
    /** Danke-Zettel an mich, die noch gefaltet im Glas liegen */
    val thanksUnread: Int = 0,
    /** Gute Nachrichten an mich, die auf meine Antwort warten (antworten ist wichtiger als senden, deshalb ganz vorn) */
    val goodNewsWaiting: Int = 0,
    /** Sätze der anderen Person, die die Hand reichen und auf meine Antwort warten („Wenn’s knirscht“; noch vor allem anderen) */
    val quarrelWaiting: Int = 0,
    /** Minuten, die eine laufende Offline-Zeit noch dauert (Roadmap Punkt 29; ganz vorn, damit die App beim kurzen Blick daran erinnert); null = keine */
    val offlineMinutesLeft: Int? = null
)

/** Ein Eintrag der Karte: [room] ist der Raum, in dem das Ziel als Möbel steht (0 Wohnzimmer, 1 Küche, -1 ohne Möbel), für den Punkt am Raumwechsler. */
data class TodayEntry(val kind: TodayKind, val title: String, val sub: String, val room: Int, val repeat: Boolean = false)

/** Alles, was offen ist, nach Rangfolge sortiert; leer, wenn nichts ansteht. */
fun todayEntries(input: TodayInput): List<TodayEntry> = buildList {
    val name = input.partnerName.ifBlank { t(R.string.common_partner) }
    input.offlineMinutesLeft?.let { add(TodayEntry(TodayKind.OFFLINE, t(R.string.offline_running_title), tPlural(R.plurals.today_offline_sub, it), 0)) }
    if (input.quarrelWaiting > 0) add(TodayEntry(TodayKind.QUARREL, t(R.string.quarrel_hand_from, name), t(R.string.today_quarrel_sub), -1))
    if (input.goodNewsWaiting > 0) add(TodayEntry(TodayKind.GOOD_NEWS, t(R.string.today_goodnews_title, name), t(R.string.today_goodnews_sub), -1))
    // Einmal in der Woche und weg, sobald man ihn geöffnet hat: weiter unten ginge er hinter „+n“ unter
    if (input.reviewNew) add(TodayEntry(TodayKind.REVIEW, t(R.string.today_review_title), t(R.string.today_review_sub), 0))
    val games = input.gameInvites + input.gameTurns
    if (games > 0) {
        val title = if (input.gameInvites > 0) t(R.string.today_game_invite, name) else t(R.string.today_game_turn, name)
        val kind = input.gameKind?.let { GameKind.fromWire(it) }
        add(TodayEntry(TodayKind.GAME, title, if (games == 1 && kind != null) t(kind.title) else tPlural(R.plurals.today_games_open, games), 1))
    }
    if (input.dailyOpen) {
        if (input.dailyRepeat) add(TodayEntry(TodayKind.DAILY, t(R.string.today_daily_repeat_title), t(R.string.today_daily_repeat_sub), 1, repeat = true))
        else add(TodayEntry(TodayKind.DAILY, t(R.string.today_daily_title), t(R.string.today_daily_sub), 1))
    }
    if (input.thanksUnread > 0) add(TodayEntry(TodayKind.THANKS, t(R.string.today_thanks_title, name), t(R.string.today_thanks_sub), 1))
    val pet = input.petName ?: t(R.string.common_haustier)
    when (input.petStatus) {
        "HUNGRY" -> add(TodayEntry(TodayKind.PET, t(R.string.pet_notice_hungry_title, pet), t(R.string.today_pet_hungry_sub), 0))
        "SAD" -> add(TodayEntry(TodayKind.PET, t(R.string.pet_notice_sad_title, pet), t(R.string.today_pet_sad_sub), 0))
        "AWAY" -> add(TodayEntry(TodayKind.PET, t(R.string.pet_notice_away_title, pet), t(R.string.today_pet_away_sub), 0))
    }
    if (input.plantWilt in 1..2) add(TodayEntry(TodayKind.STREAK, t(R.string.today_streak_title), t(R.string.today_streak_sub), 0))
    if (input.weekTalkWaiting) add(TodayEntry(TodayKind.WEEK_TALK, t(R.string.today_talk_title, name), t(R.string.today_talk_sub), 0))
    if (input.adventureWaiting > 0) add(TodayEntry(TodayKind.ADVENTURE, t(R.string.today_adventure_title, name), t(R.string.today_adventure_sub), 0))
    if (input.yearTalkYears > 0) add(TodayEntry(TodayKind.YEAR_TALK, t(R.string.dreams_talk_invite), tPlural(R.plurals.dreams_talk_invite_sub, input.yearTalkYears), 1))
    if (input.vouchersToConfirm > 0) {
        val sub = if (input.vouchersToConfirm == 1) t(R.string.today_voucher_sub) else tPlural(R.plurals.today_vouchers_open, input.vouchersToConfirm)
        add(TodayEntry(TodayKind.VOUCHER, t(R.string.today_voucher_title, name), sub, 1))
    }
    val days = input.countdownDays
    if (days != null && input.countdownName != null) {
        if (days == 0 && !input.countdownDismissed) add(TodayEntry(TodayKind.COUNTDOWN, t(R.string.today_countdown_today), input.countdownName, 0))
        else if (days == 1) add(TodayEntry(TodayKind.COUNTDOWN, t(R.string.today_countdown_tomorrow), input.countdownName, 0))
    }
}

/** Ob im Raum [room] etwas offen ist (der Punkt am Raumwechsler zeigt es für den Raum, in dem man gerade nicht steht). */
fun List<TodayEntry>.hasOpenIn(room: Int): Boolean = any { it.room == room }
