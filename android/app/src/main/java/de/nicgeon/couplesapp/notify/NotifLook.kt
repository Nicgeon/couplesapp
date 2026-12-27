package de.nicgeon.couplesapp.notify

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType

/**
 * Kanäle der Mitteilungen (Roadmap Punkt 30): je Bereich einer, damit sich Ton, Vibration und Wichtigkeit in den Android-Einstellungen je Art
 * wählen lassen. Die Kennungen bleiben fest (Android merkt sich die Wahl der Person daran); ein Kanal, den es nicht mehr gibt, steht in [RETIRED].
 */
enum class NotifChannel(val id: String, @StringRes val labelRes: Int, @StringRes val descriptionRes: Int) {
    MOOD("mood", R.string.notif_channel_mood, R.string.notif_channel_mood_desc),
    TOUCH("touch", R.string.notif_channel_touch, R.string.notif_channel_touch_desc),
    /** Umarmungen: die andere Person wartet. Eigener, auffälliger Kanal (Heads-up und zwei deutliche Herzschläge als Vibration, kein Licht). */
    HUG("hug", R.string.notify_hug_channel, R.string.notify_hug_channel_desc),
    GAMES("games", R.string.notif_channel_games, R.string.notif_channel_games_desc),
    PET("pet", R.string.notif_channel_pet, R.string.notif_channel_pet_desc),
    DAILY("daily", R.string.notif_channel_daily, R.string.notif_channel_daily_desc),
    THANKS("thanks", R.string.notif_channel_thanks, R.string.notif_channel_thanks_desc),
    PLAN("plan", R.string.notif_channel_plan, R.string.notif_channel_plan_desc),
    TALK("talk", R.string.notif_channel_talk, R.string.notif_channel_talk_desc),
    POINTS("points", R.string.notif_channel_points, R.string.notif_channel_points_desc),
    VOUCHERS("vouchers", R.string.common_gutscheine, R.string.notif_channel_vouchers_desc),
    REMINDER("reminders", R.string.notify_erinnerungen, R.string.notif_channel_reminders_desc);

    companion object {
        /** Kanäle früherer Fassungen, die beim Anlegen gelöscht werden („partner“ trug bis 0.5.5 Stimmung, Quiz, Spiele und alles andere). */
        val RETIRED = listOf("partner")
    }
}

val NotifChannel.label: String get() = t(labelRes)
val NotifChannel.description: String get() = t(descriptionRes)

/**
 * Bereich einer Mitteilung: kleines Symbol in der Statusleiste, Akzentfarbe, Name in der Kopfzeile („Couples · Stimmung · jetzt“), Kanal, die
 * neutrale Kurzfassung für den Sperrbildschirm und der Grund des großen Bildes. Farben wie Möbel und Heute-Karte; Farbe nie allein, immer mit
 * Symbol und Text. [label] 0 = kein Bereich in der Kopfzeile (Hinweise der App).
 */
enum class NotifArea(
    @DrawableRes val icon: Int, val color: Long, @StringRes val label: Int, val channel: NotifChannel, @StringRes val publicText: Int, val tile: Long
) {
    MOOD(R.drawable.ic_stat_mood, 0xFFD9547E, R.string.notif_area_mood, NotifChannel.MOOD, R.string.notif_public_mood, 0xFF2A2050),
    QUARREL(R.drawable.ic_stat_heart_outline, 0xFF5B6FB5, R.string.notif_area_quarrel, NotifChannel.MOOD, R.string.notif_public_quarrel, 0xFFE4E8F7),
    TOUCH(R.drawable.ic_stat_touch, 0xFFB8325F, R.string.notif_area_touch, NotifChannel.TOUCH, R.string.notif_public_touch, 0xFFFBE3EA),
    GESTURE(R.drawable.ic_stat_mood, 0xFFB8325F, R.string.notif_area_gesture, NotifChannel.TOUCH, R.string.notif_public_gesture, 0xFF2A2050),
    HUG(R.drawable.ic_stat_touch, 0xFFB8325F, R.string.notif_area_hug, NotifChannel.HUG, R.string.notif_public_hug, 0xFFFBE3EA),
    OFFLINE(R.drawable.ic_stat_candle, 0xFFB9741A, R.string.notif_area_offline, NotifChannel.TOUCH, R.string.notif_public_offline, 0xFF2A2050),
    GAME(R.drawable.ic_stat_game, 0xFF7A52D6, R.string.notif_area_games, NotifChannel.GAMES, R.string.notif_public_game, 0xFFE9E0FA),
    QUIZ(R.drawable.ic_stat_game, 0xFF7A52D6, R.string.notif_area_quiz, NotifChannel.GAMES, R.string.notif_public_quiz, 0xFFE9E0FA),
    PET(R.drawable.ic_stat_paw, 0xFFE9A23B, R.string.notif_area_pet, NotifChannel.PET, R.string.notif_public_pet, 0xFFFFF3DD),
    DAILY(R.drawable.ic_stat_bubble, 0xFF5B6FB5, R.string.notif_area_daily, NotifChannel.DAILY, R.string.notif_public_daily, 0xFFE4E8F7),
    THANKS(R.drawable.ic_stat_heart_outline, 0xFFD9547E, R.string.notif_area_thanks, NotifChannel.THANKS, R.string.notif_public_thanks, 0xFFFFF3DD),
    GOOD_NEWS(R.drawable.ic_stat_heart_outline, 0xFFC9852A, R.string.notif_area_good_news, NotifChannel.THANKS, R.string.notif_public_good_news, 0xFFFFF3DD),
    DREAMS(R.drawable.ic_stat_pin, 0xFF1B717C, R.string.notif_area_dreams, NotifChannel.PLAN, R.string.notif_public_dreams, 0xFFDDF2F3),
    LISTS(R.drawable.ic_stat_pin, 0xFF1B717C, R.string.notif_area_lists, NotifChannel.PLAN, R.string.push_partner_list, 0xFFDDF2F3),
    ADVENTURE(R.drawable.ic_stat_bag, 0xFFB9741A, R.string.notif_area_adventure, NotifChannel.PLAN, R.string.push_adventure_generic, 0xFFFFF3DD),
    COUNTDOWN(R.drawable.ic_stat_calendar, 0xFF2F9FA6, R.string.notif_area_countdown, NotifChannel.PLAN, R.string.notif_public_countdown, 0xFFDDF2F3),
    /** Der Jahrestag gehört zu den Erinnerungen (Kanal), sieht aber aus wie ein Countdown. */
    ANNIVERSARY(R.drawable.ic_stat_calendar, 0xFF2F9FA6, R.string.notif_area_anniversary, NotifChannel.REMINDER, R.string.notif_public_countdown, 0xFFDDF2F3),
    TALK(R.drawable.ic_stat_seal, 0xFF9A5B0E, R.string.notif_area_talk, NotifChannel.TALK, R.string.push_week_talk_generic, 0xFFFFF3DD),
    REVIEW(R.drawable.ic_stat_seal, 0xFF9A5B0E, R.string.notif_area_review, NotifChannel.TALK, R.string.notif_public_review, 0xFFFFF3DD),
    POINTS(R.drawable.ic_stat_coin, 0xFFC9852A, R.string.notif_area_points, NotifChannel.POINTS, R.string.push_points_generic, 0xFFFFF3DD),
    VOUCHER(R.drawable.ic_stat_ticket, 0xFF4F8A66, R.string.common_gutscheine, NotifChannel.VOUCHERS, R.string.push_voucher_public, 0xFFE1F1E8),
    STREAK(R.drawable.ic_stat_leaf, 0xFF3F8A66, R.string.notif_area_streak, NotifChannel.REMINDER, R.string.notif_public_streak, 0xFFE1F1E8),
    PHOTO(R.drawable.ic_stat_photo, 0xFF5B6FB5, R.string.notif_area_photos, NotifChannel.REMINDER, R.string.notif_public_photos, 0xFFE4E8F7),
    JOINED(R.drawable.ic_stat_touch, 0xFFD9547E, R.string.notif_area_couple, NotifChannel.REMINDER, R.string.push_public, 0xFFFBE3EA),
    /** Hinweise der App selbst (Test-Meldung, Hinweise ohne eigenen Bereich). */
    APP(R.drawable.ic_stat_notify, 0xFF7A52D6, 0, NotifChannel.REMINDER, R.string.push_public, 0xFFEDE6F7);

    val colorInt: Int get() = color.toInt()
    val tileInt: Int get() = tile.toInt()
}

/** Was eine Schaltfläche in der Mitteilung tut: direkt etwas senden (ohne die App), füttern, die Seite öffnen oder die Meldung wegräumen. */
enum class NotifActionKind { SEND_TOUCH, FEED, OPEN, LATER }

/** Eine Schaltfläche der Mitteilung; [touch] ist bei [NotifActionKind.SEND_TOUCH] die Art der Berührung (`kiss`, `nudge`, `think`). */
data class NotifAction(val kind: NotifActionKind, @StringRes val label: Int, val touch: String? = null, /** Bei [NotifActionKind.FEED] das Tier (null = das erste) */ val petId: String? = null)

/** Titel und Text einer Mitteilung; [bigText] ist der Text aufgeklappt (Zeilen statt Punkte). */
data class NotifCopy(val title: String, val text: String, val bigText: String = text)

/**
 * Wie eine Live-Meldung aussieht: Bereich, Aktionen, Titel und Text. Rein (ohne Android), getestet in `NotifLookTest`.
 * Inhalte stehen nie darin: Die App zeichnet alles aus Art, Aktion und dem, was sie ohnehin weiß (eigene Stimmung, Name und Sattheit des Haustiers).
 */
object NotifLook {
    /** Länger darf ein Titel nicht sein, sonst kürzt ihn Android neben dem Bild mit „…“ ab (gut 32 Zeichen auf einem schmalen Telefon): dann teilt [layout] den Satz. */
    const val TITLE_MAX = 32

    /** Berührungen, die man aus der Meldung direkt erwidern kann (eine Umarmung braucht beide gleichzeitig und öffnet die App). */
    val TOUCH_BACK = setOf("kiss", "nudge", "think")

    fun areaOf(event: PushEvent): NotifArea = when {
        event.type == null || event.type.isVoucher -> NotifArea.VOUCHER
        event.isCountdown -> if (event.isAnniversary) NotifArea.ANNIVERSARY else NotifArea.COUNTDOWN
        event.isHug -> NotifArea.HUG
        else -> when (event.type) {
            PushEventType.PARTNER_MOOD -> NotifArea.MOOD
            PushEventType.QUARREL -> NotifArea.QUARREL
            PushEventType.TOUCH -> NotifArea.TOUCH
            PushEventType.GESTURE -> NotifArea.GESTURE
            PushEventType.OFFLINE -> NotifArea.OFFLINE
            PushEventType.GAME -> NotifArea.GAME
            PushEventType.PARTNER_QUIZ -> NotifArea.QUIZ
            PushEventType.PARTNER_PET, PushEventType.PET_STATE -> NotifArea.PET
            PushEventType.DAILY_NEW, PushEventType.PARTNER_DAILY -> NotifArea.DAILY
            PushEventType.THANKS -> NotifArea.THANKS
            PushEventType.GOOD_NEWS -> NotifArea.GOOD_NEWS
            PushEventType.DREAMS -> NotifArea.DREAMS
            PushEventType.PARTNER_LIST -> NotifArea.LISTS
            PushEventType.ADVENTURE -> NotifArea.ADVENTURE
            PushEventType.WEEK_TALK -> NotifArea.TALK
            PushEventType.WEEKLY_REVIEW -> NotifArea.REVIEW
            PushEventType.POINTS -> NotifArea.POINTS
            PushEventType.STREAK_COMPLETE, PushEventType.STREAK_STATE -> NotifArea.STREAK
            PushEventType.PHOTO_SOURCE, PushEventType.PHOTO -> NotifArea.PHOTO
            PushEventType.PARTNER_JOINED -> NotifArea.JOINED
            else -> NotifArea.APP
        }
    }

    /** Die neutrale Kurzfassung für den Sperrbildschirm: je Bereich, bei Spielen je Aktion („Du bist dran“). Nie ein Name, ein Gefühl oder ein Bild. */
    @StringRes
    fun publicTextOf(event: PushEvent): Int {
        val area = areaOf(event)
        return if (area == NotifArea.GAME) when (event.action) {
            "turn" -> R.string.notif_public_game_turn
            "invite" -> R.string.notif_public_game_invite
            else -> area.publicText
        } else area.publicText
    }

    /** Die Schaltflächen: nur, wo sie ohne Text gehen. Erwidern und Füttern wirken direkt, der Rest öffnet die Seite (wie Tippen auf die Meldung). */
    fun actionsOf(event: PushEvent): List<NotifAction> {
        val open = NotifAction(NotifActionKind.OPEN, R.string.notif_action_open)
        return when {
            event.type == null || event.type.isVoucher -> emptyList()
            event.isHug -> listOf(NotifAction(NotifActionKind.OPEN, R.string.hug_join))
            event.isCountdown -> listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_view))
            else -> when (event.type) {
                PushEventType.PARTNER_MOOD -> listOf(NotifAction(NotifActionKind.SEND_TOUCH, R.string.notif_action_think, "think"), open)
                PushEventType.TOUCH -> when (event.action) {
                    "nudge" -> listOf(NotifAction(NotifActionKind.SEND_TOUCH, R.string.notif_action_nudge_back, "nudge"), open)
                    "think" -> listOf(NotifAction(NotifActionKind.SEND_TOUCH, R.string.notif_action_think_too, "think"), open)
                    "kiss", null -> listOf(NotifAction(NotifActionKind.SEND_TOUCH, R.string.notif_action_kiss_back, "kiss"), open)
                    else -> emptyList()
                }
                PushEventType.GAME -> when (event.action) {
                    "invite" -> listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_join), NotifAction(NotifActionKind.LATER, R.string.notif_action_later))
                    "turn" -> listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_play))
                    else -> emptyList()
                }
                PushEventType.PET_STATE -> if (event.action == "hungry" && event.count <= 1) listOf(NotifAction(NotifActionKind.FEED, R.string.notif_action_feed, petId = event.petId)) else emptyList()
                PushEventType.DAILY_NEW -> listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_answer))
                PushEventType.PARTNER_DAILY -> if (event.action == "reaction") emptyList() else listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_answer))
                PushEventType.OFFLINE -> if (event.action == "invite") listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_join)) else emptyList()
                PushEventType.GESTURE -> if (event.action == "tell" || event.action == "need") listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_answer)) else emptyList()
                PushEventType.THANKS -> if (event.action == "note") listOf(NotifAction(NotifActionKind.OPEN, R.string.notif_action_unfold)) else emptyList()
                else -> emptyList()
            }
        }
    }

    /**
     * Der Satz der Meldung. Beim Haustier mit seinem Namen aus dem Zwischenspeicher („Mimi hat Hunger“), bei mehreren betroffenen Tieren mit ihrer Zahl,
     * sonst der Satz aus [PushEvent.body].
     */
    fun sentenceOf(event: PushEvent, petName: String?): String {
        if (event.type == PushEventType.PET_STATE && event.count > 1) {
            val res = when (event.action) {
                "hungry" -> R.plurals.notif_pets_hungry
                "sad" -> R.plurals.notif_pets_sad
                "left" -> R.plurals.notif_pets_left
                "returned" -> R.plurals.notif_pets_returned
                else -> 0
            }
            if (res != 0) return tPlural(res, event.count.coerceAtMost(99))
        }
        val pet = petName?.trim()?.takeIf { it.isNotEmpty() && it.length <= 40 }
        if (event.type == PushEventType.PET_STATE && pet != null && event.action != "adopted") {
            val res = when (event.action) {
                "hungry" -> R.string.notif_pet_hungry
                "sad" -> R.string.notif_pet_sad
                "left" -> R.string.notif_pet_left
                "grew" -> R.string.notif_pet_grew
                else -> R.string.notif_pet_returned
            }
            return t(res, pet)
        }
        return event.body()
    }

    /**
     * Die Zeile darunter: Stand oder Zahlen, nie Inhalte. Bei einer Stimmung die eigene Lampe ([myMood], schon übersetzt), bei einer Berührung der
     * Hinweis auf die Schaltfläche, bei einer Einladung „Eine neue Partie“, bei Hunger die Sattheit ([petHunger]).
     */
    fun detailOf(event: PushEvent, myMood: String?, petHunger: Int?): String? = when (event.type) {
        PushEventType.PARTNER_MOOD -> myMood?.let { t(R.string.notif_detail_my_lamp, it.lowercase(java.util.Locale.ROOT)) }
        PushEventType.TOUCH -> actionsOf(event).firstOrNull { it.kind == NotifActionKind.SEND_TOUCH }?.let { t(R.string.notif_detail_tap, t(it.label)) }
        PushEventType.GAME -> if (event.action == "invite" && event.kind != null) t(R.string.notif_detail_new_game) else null
        PushEventType.PET_STATE -> if (event.action == "hungry" && event.count <= 1 && petHunger != null) t(R.string.notif_detail_satiety, petHunger.coerceIn(0, 100)) else null
        PushEventType.PHOTO -> tPlural(R.plurals.notif_detail_photos, event.count.coerceIn(1, 99))
        else -> null
    }

    /**
     * Titel und Text: Zwei Sätze werden am ersten Satzende oder Doppelpunkt geteilt, wenn der Anfang als Titel passt („Euer Haustier hat Hunger“ /
     * „Kümmert euch bald!“); ein kurzer Satz wird ganz der Titel („Ben fühlt sich verliebt“), die Zeile darunter der Text. Ein langer Satz, der mit
     * dem Namen [name] beginnt, kommt wie in einer Nachricht: der Name oben, der Rest darunter („Ben“ / „lädt dich zu „Schiffe versenken“ ein“);
     * sonst steht [fallbackTitle] oben (die neutrale Kurzfassung der Art) und der ganze Satz darunter. Ein Punkt am Ende des Titels entfällt.
     */
    fun layout(sentence: String, detail: String?, name: String?, fallbackTitle: String): NotifCopy {
        val s = sentence.trim()
        val cut = SPLIT.findAll(s).map { it.range.first + 1 }.firstOrNull { it in MIN_HEAD..TITLE_MAX && s.substring(it).isNotBlank() }
        if (cut != null) return copy(trimTitle(s.substring(0, cut)), s.substring(cut).trim(), detail)
        if (s.length <= TITLE_MAX) return copy(trimTitle(s), null, detail)
        val n = name?.trim()?.takeIf { it.isNotEmpty() && it.length <= TITLE_MAX }
        if (n != null && s.startsWith("$n ")) return copy(n, s.substring(n.length).trim(), detail)
        return copy(fallbackTitle, s, detail)
    }

    private fun copy(title: String, rest: String?, detail: String?): NotifCopy {
        val lines = listOfNotNull(rest?.takeIf { it.isNotEmpty() }, detail?.takeIf { it.isNotEmpty() })
        return NotifCopy(title, lines.joinToString(" · "), lines.joinToString("\n"))
    }

    private fun trimTitle(s: String): String = s.trim().removeSuffix(":").let { if (it.endsWith(".") && !it.endsWith("..")) it.dropLast(1) else it }.trim()

    /** Satzende oder Doppelpunkt, gefolgt von einem Leerzeichen. */
    private val SPLIT = Regex("[.!?:](?= )")
    private const val MIN_HEAD = 8

    /** Wo im Titel der Name steht (für die fette Schrift); null, wenn er nicht darin steht. */
    fun nameRange(title: String, name: String?): IntRange? {
        if (name.isNullOrEmpty()) return null
        val i = title.indexOf(name)
        return if (i < 0) null else i until i + name.length
    }

    /** Die Initiale für das Abzeichen am großen Bild: der erste Buchstabe oder die erste Ziffer, groß; null bei Emoji oder Zeichen. */
    fun initialOf(name: String?): String? {
        val n = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val cp = n.codePointAt(0)
        if (!Character.isLetterOrDigit(cp)) return null
        return String(Character.toChars(cp)).uppercase()
    }

    /** Ob das Bild die Initiale der anderen Person trägt: wenn die Meldung von ihr kommt, also ihr Name im Satz steht. */
    fun badgeOf(event: PushEvent, sentence: String): String? = event.name?.takeIf { sentence.contains(it) }?.let(::initialOf)

    /** Symbol und Farbe der Zusammenfassung eines Bündels: der erste Bereich des Kanals, bei den Erinnerungen das Zeichen der App. */
    fun summaryArea(channel: NotifChannel): NotifArea =
        if (channel == NotifChannel.REMINDER) NotifArea.APP else NotifArea.entries.first { it.channel == channel }

    /** Tage bis zum Termin einer Countdown-Meldung (aus der Stufe); null ohne bekannte Stufe. */
    fun countdownDays(event: PushEvent): Int? = if (!event.isCountdown) null else when (event.action) {
        "d30" -> 30
        "d7" -> 7
        "d1" -> 1
        "d0" -> 0
        else -> null
    }

    /** Ob die Meldung aufgeklappt ein großes Bild bekommt: Stimmung (beide Lampen), eine Berührung und Countdowns mit bekannter Stufe. */
    fun hasBigPicture(event: PushEvent): Boolean = when {
        event.isCountdown -> countdownDays(event) != null
        event.type == PushEventType.PARTNER_MOOD -> event.mood != null
        event.type == PushEventType.TOUCH -> !event.isHug && (event.action ?: "kiss") in TOUCH_BACK
        else -> false
    }
}
