package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.countdown.relativeDays

/** Wohin eine Zeile der Verteiler-Seiten führt. */
internal enum class HubTarget {
    DAILY, STREAK, PET, QUIZ, GAMES, LISTS, COUNTDOWN, POINTS, VOUCHERS, DREAMS, ADVENTURES, THANKS, GOOD_NEWS, QUARREL, OFFLINE,
    MEMORIES, MEMORY_SETTINGS, REVIEW, WEEK_TALK, MOOD_HISTORY, GAMES_HISTORY,

    // Die Zeilen des Kontos nutzen dieselben Zeilen wie die Verteiler (siehe `AccountScreen`); `HomeScreen.openFromHub` bekommt sie nie zu sehen
    ACCOUNT_PROFILE, ACCOUNT_COUPLE, ACCOUNT_APPEARANCE, ACCOUNT_NOTIFICATIONS, ACCOUNT_WIDGETS, ACCOUNT_SECURITY, ACCOUNT_DATA, ACCOUNT_CONNECTION, ACCOUNT_ABOUT
}

/**
 * Was die Verteiler über den Stand wissen müssen: nur Zustände und Zahlen, nie Inhalte (keine Antworten, Gutscheintexte oder Spielzüge).
 * Dieselben Daten wie die Heute-Karte, aber frisch geholt, wenn man den Verteiler öffnet.
 */
internal data class HubFacts(
    val partnerName: String = "",
    val dailyOpen: Boolean = false,
    val streakDays: Int = 0,
    /** 0 gesund, 1 und 2 welkt, 3 zerfallen */
    val plantWilt: Int = 0,
    val petName: String? = null,
    /** "OK", "HUNGRY", "SAD" oder "AWAY" */
    val petStatus: String = "OK",
    val gameInvites: Int = 0,
    val gameTurns: Int = 0,
    val countdownName: String? = null,
    val countdownDays: Int? = null,
    val points: Int? = null,
    val vouchersToConfirm: Int = 0,
    val reviewNew: Boolean = false,
    /** Abenteuer-Vorschläge der anderen Person, die auf mich warten */
    val adventureWaiting: Int = 0,
    /** Danke-Zettel an mich, die noch gefaltet sind */
    val thanksUnread: Int = 0,
    /** Gute Nachrichten an mich, die auf meine Antwort warten */
    val goodNewsWaiting: Int = 0,
    /** Sätze der anderen Person („Wenn’s knirscht“), die auf meine Antwort warten */
    val quarrelWaiting: Int = 0,
    /** Zusammen offline: der Stand und, solange die Zeit läuft, die Minuten, die noch bleiben */
    val offlineStage: de.nicgeon.couplesapp.offline.OfflineStage = de.nicgeon.couplesapp.offline.OfflineStage.IDLE,
    val offlineMinutesLeft: Int = 0,
    /** Das Wochengespräch, das gerade offen ist oder zuletzt war (nur Stand und Versiegelung; die Texte zeigt die Zeile nie) */
    val weekTalk: de.nicgeon.couplesapp.talk.WeekTalk? = null,
    /** Die Frage des Tages ist eine von damals (Roadmap Punkt 28) */
    val dailyRepeat: Boolean = false
)

/** Eine Zeile: [sub] nennt den Stand in einer Zeile, [chip] ist ein kurzes Kennzeichen bei Offenem (sonst null). */
internal data class HubRow(val target: HubTarget, val title: String, val sub: String, val chip: String? = null) {
    /** Der Satz für den Bildschirmleser: Titel, Stand, Kennzeichen. */
    val description: String get() = listOfNotNull(title, sub.takeIf { it.isNotEmpty() }, chip).joinToString(", ")
}

internal data class HubGroup(val label: String, val rows: List<HubRow>)

/** „Ihr zwei“: alles, was man gemeinsam tut, nach dem, was man tut (Täglich, Spielen, Planen, Belohnen). */
internal fun togetherGroups(f: HubFacts): List<HubGroup> {
    val name = f.partnerName.ifBlank { t(R.string.common_partner) }
    val pet = f.petName ?: t(R.string.common_haustier)

    val streakSub = when (f.plantWilt) {
        3 -> t(R.string.streak_zerfallen_short)
        1, 2 -> t(R.string.streak_welkt_short, tPlural(R.plurals.streak_in_a_row, f.streakDays))
        else -> tPlural(R.plurals.streak_in_a_row, f.streakDays)
    }
    val (petSub, petChip) = when (f.petStatus) {
        "HUNGRY" -> t(R.string.pet_notice_hungry_title, pet) to t(R.string.hub_chip_hungry)
        "SAD" -> t(R.string.pet_notice_sad_title, pet) to t(R.string.hub_chip_sad)
        "AWAY" -> t(R.string.pet_notice_away_title, pet) to t(R.string.hub_chip_away)
        else -> t(R.string.hub_pet_ok, pet) to null
    }
    val (gamesSub, gamesChip) = when {
        f.gameInvites > 0 -> t(R.string.today_game_invite, name) to t(R.string.hub_chip_invite)
        f.gameTurns > 0 -> t(R.string.today_game_turn, name) to t(R.string.hub_chip_turn)
        else -> t(R.string.games_list_subtitle) to null
    }
    val days = f.countdownDays
    val countdownSub = if (days != null && f.countdownName != null) "${f.countdownName} · ${relativeDays(days)}" else t(R.string.countdown_list_subtitle)
    val countdownChip = when (days) {
        0 -> t(R.string.hub_chip_today)
        1 -> t(R.string.hub_chip_tomorrow)
        else -> null
    }
    val voucherSub = when {
        f.vouchersToConfirm == 1 -> t(R.string.today_voucher_sub)
        f.vouchersToConfirm > 1 -> tPlural(R.plurals.today_vouchers_open, f.vouchersToConfirm)
        else -> t(R.string.home_verschenken_einloesen_bestaetigen)
    }

    return listOf(
        HubGroup(
            t(R.string.hub_group_daily), listOf(
                HubRow(
                    HubTarget.DAILY, t(R.string.daily_title),
                    when {
                        f.dailyOpen && f.dailyRepeat -> t(R.string.hub_daily_repeat)
                        f.dailyOpen -> t(R.string.hub_daily_open)
                        else -> t(R.string.daily_list_subtitle)
                    },
                    if (f.dailyOpen) t(R.string.hub_chip_open) else null
                ),
                HubRow(HubTarget.STREAK, t(R.string.home_streak), streakSub, if (f.plantWilt in 1..2) t(R.string.hub_chip_wilting) else null),
                HubRow(HubTarget.PET, t(R.string.common_haustier), petSub, petChip),
                HubRow(
                    HubTarget.THANKS, t(R.string.thanks_title),
                    if (f.thanksUnread > 0) t(R.string.thanks_new_from, name) else t(R.string.thanks_list_subtitle),
                    if (f.thanksUnread > 0) t(R.string.hub_chip_new) else null
                )
            )
        ),
        // Was man nicht jeden Tag braucht, aber dann füreinander: sich mitfreuen, zusammen abschalten, wenn’s knirscht
        HubGroup(
            t(R.string.hub_group_care), listOf(
                HubRow(
                    HubTarget.GOOD_NEWS, t(R.string.goodnews_title),
                    if (f.goodNewsWaiting > 0) t(R.string.today_goodnews_title, name) else t(R.string.goodnews_list_subtitle),
                    if (f.goodNewsWaiting > 0) t(R.string.hub_chip_new) else null
                ),
                HubRow(
                    HubTarget.OFFLINE, t(R.string.offline_title),
                    when (f.offlineStage) {
                        de.nicgeon.couplesapp.offline.OfflineStage.RUNNING -> t(R.string.offline_hub_running, f.offlineMinutesLeft)
                        de.nicgeon.couplesapp.offline.OfflineStage.INVITED -> t(R.string.offline_invite_title, name)
                        de.nicgeon.couplesapp.offline.OfflineStage.ASKED -> t(R.string.offline_hub_asked, name)
                        de.nicgeon.couplesapp.offline.OfflineStage.IDLE -> t(R.string.offline_list_subtitle)
                    },
                    when (f.offlineStage) {
                        de.nicgeon.couplesapp.offline.OfflineStage.RUNNING -> t(R.string.hub_chip_running)
                        de.nicgeon.couplesapp.offline.OfflineStage.INVITED -> t(R.string.hub_chip_new)
                        else -> null
                    }
                ),
                HubRow(
                    HubTarget.QUARREL, t(R.string.quarrel_title),
                    if (f.quarrelWaiting > 0) t(R.string.quarrel_hand_from, name) else t(R.string.quarrel_list_subtitle),
                    if (f.quarrelWaiting > 0) t(R.string.hub_chip_new) else null
                )
            )
        ),
        HubGroup(
            t(R.string.hub_group_play), listOf(
                HubRow(HubTarget.QUIZ, t(R.string.common_quiz), t(R.string.home_beantwortet_fragen_und_vergleicht)),
                HubRow(HubTarget.GAMES, t(R.string.games_title), gamesSub, gamesChip)
            )
        ),
        HubGroup(
            t(R.string.hub_group_plan), listOf(
                HubRow(HubTarget.LISTS, t(R.string.lists_title), t(R.string.lists_home_subtitle)),
                HubRow(HubTarget.DREAMS, t(R.string.dreams_title), t(R.string.dreams_list_subtitle)),
                HubRow(
                    HubTarget.ADVENTURES, t(R.string.adventure_title),
                    if (f.adventureWaiting > 0) t(R.string.today_adventure_title, name) else t(R.string.adventure_list_subtitle),
                    if (f.adventureWaiting > 0) t(R.string.hub_chip_new) else null
                ),
                HubRow(HubTarget.COUNTDOWN, t(R.string.countdown_title), countdownSub, countdownChip)
            )
        ),
        HubGroup(
            t(R.string.hub_group_reward), listOf(
                HubRow(HubTarget.POINTS, t(R.string.points_title), f.points?.let { t(R.string.points_list_sub, it) } ?: t(R.string.points_shop)),
                HubRow(HubTarget.VOUCHERS, t(R.string.common_gutscheine), voucherSub, if (f.vouchersToConfirm > 0) t(R.string.hub_chip_new) else null)
            )
        )
    )
}

/** „Erinnerungen“, Gruppe Rückblicke (die Fotos stehen groß darüber): Wochenrückblick, Wochengespräch, Stimmungsverlauf, Spielverlauf. */
internal fun memoryLooks(f: HubFacts): HubGroup = HubGroup(
    t(R.string.hub_group_looks), listOf(
        HubRow(HubTarget.REVIEW, t(R.string.review_title), if (f.reviewNew) t(R.string.today_review_sub) else t(R.string.review_list_subtitle), if (f.reviewNew) t(R.string.hub_chip_new) else null),
        weekTalkRow(f),
        HubRow(HubTarget.MOOD_HISTORY, t(R.string.mood_history_title), t(R.string.mood_history_sub)),
        HubRow(HubTarget.GAMES_HISTORY, t(R.string.hub_games_history), t(R.string.hub_games_history_sub))
    )
)

/**
 * Die Zeile „Wochengespräch“: solange man schreiben kann, wie lange es dauert (und ob die andere Person schon fertig ist), danach versiegelt
 * oder offen; außerhalb des Fensters, wann es wieder öffnet. „Offen“ steht nur, solange mein Brief noch fehlt.
 */
internal fun weekTalkRow(f: HubFacts): HubRow {
    val talk = f.weekTalk
    val name = f.partnerName.ifBlank { t(R.string.common_partner) }
    val sub = if (talk != null && de.nicgeon.couplesapp.talk.TalkLogic.showEntry(talk)) de.nicgeon.couplesapp.talk.TalkLogic.entrySub(talk, name) else t(R.string.hub_talk_soon)
    val writing = talk != null && de.nicgeon.couplesapp.talk.TalkLogic.stage(talk) == de.nicgeon.couplesapp.talk.TalkStage.WRITE
    return HubRow(HubTarget.WEEK_TALK, t(R.string.talk_title), sub, if (writing) t(R.string.hub_chip_open) else null)
}
