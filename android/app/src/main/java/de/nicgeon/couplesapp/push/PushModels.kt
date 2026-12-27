package de.nicgeon.couplesapp.push

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.mood.knownMoodLabel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Wie diese Installation Live-Meldungen von BonBon bekommt. */
enum class PushProvider(val wire: String) {
    OFF("off"),
    UNIFIEDPUSH("unifiedpush"),
    FCM("fcm");

    companion object {
        fun fromWire(value: String?): PushProvider = entries.firstOrNull { it.wire == value } ?: OFF
    }
}

/** Ereignisse, die BonBon an die ANDERE Seite meldet (Vertrag: BonBon-README, „Push-Meldungen“). */
enum class PushEventType(val wire: String, @StringRes val text: Int) {
    RECEIVED("voucher_received", R.string.push_voucher_received),
    REDEEM_REQUESTED("voucher_redeem_requested", R.string.push_voucher_redeem_requested),
    CONFIRMED("voucher_confirmed", R.string.push_voucher_confirmed),
    DECLINED("voucher_declined", R.string.push_voucher_declined),
    WITHDRAWN("voucher_withdrawn", R.string.push_voucher_withdrawn),
    CANCELLED("voucher_cancelled", R.string.push_voucher_cancelled),

    // Vom Couples-Backend
    PARTNER_MOOD("partner_mood", R.string.push_partner_mood),
    PARTNER_QUIZ("partner_quiz", R.string.push_partner_quiz),
    PARTNER_PET("partner_pet", R.string.push_partner_pet_pat), // der Text hängt zusätzlich an der Aktion, siehe PushEvent.textRes
    PET_STATE("pet_state", R.string.push_pet_returned), // der Text hängt an der Aktion (hungry, sad, left, grew, returned, adopted)
    STREAK_STATE("streak_state", R.string.push_streak_wilt1), // der Text hängt an der Aktion (wilt1, wilt2, crumbled)
    DAILY_NEW("daily_new", R.string.push_daily_new),
    PARTNER_DAILY("partner_daily", R.string.push_partner_daily),
    WEEKLY_REVIEW("weekly_review", R.string.push_weekly_review),
    STREAK_COMPLETE("streak_complete", R.string.push_streak_complete),
    PARTNER_JOINED("partner_joined", R.string.push_partner_joined),
    PARTNER_LIST("partner_list", R.string.push_partner_list), // neuer Punkt auf einer gemeinsamen Liste; der Text des Punkts steht nie darin
    GAME("game", R.string.push_game_generic), // Minispiele; der Text hängt an der Aktion (invite, turn, finished, declined) und der Art des Spiels (kind), nie an Spielinhalten
    PHOTO("photo", R.string.push_photos_generic), // neue Fotos in den Erinnerungen (Aktion added, mit der Anzahl count); nie das Foto oder die Bildunterschrift
    PHOTO_SOURCE("photo_source", R.string.push_photo_generic), // Vorschlag für die Fotoquelle; der Text hängt an der Aktion (proposed, accepted, declined), Adresse und Schlüssel stehen nie darin
    TOUCH("touch", R.string.push_touch_kiss), // der Text hängt an der Art (kiss, nudge, think, hug)
    POINTS("points", R.string.push_points_generic),
    DREAMS("dreams", R.string.push_dreams_generic), // Pinnwand: added, lived, goal_done, cheer (still: changed), siehe PushEvent.dreamsBody // der Text hängt an der Aktion (surprise, surprise_opened, wish_fulfilled), siehe PushEvent.pointsBody
    THANKS("thanks", R.string.push_thanks_generic), // Dankbarkeitsglas: note (neuer Zettel), heart (Herz zurück), still: changed; nie der Text eines Zettels
    GOOD_NEWS("good_news", R.string.push_goodnews_generic), // Gute Nachricht: new (neue Nachricht), reply (Antwort), still: changed (gelesen); nie der Text
    OFFLINE("offline", R.string.push_offline_generic), // Zusammen offline: invite (mit Minuten), start (mit Ende), ended (früher beendet, mit Minuten), still: changed
    GESTURE("gesture", R.string.push_gesture_generic), // Geste an der Lampe: tell, need, answer (fester Schlüssel); nie ein Text
    QUARREL("quarrel", R.string.push_quarrel_generic), // Wenn’s knirscht: pause (mit Minuten), back, hand, reply (fester Schlüssel), still: changed; nie der Text eines Satzes
    ADVENTURE("adventure", R.string.push_adventure_generic), // Abenteuer: proposed, accepted, lived (still: changed); nie der Text einer Karte
    WEEK_TALK("week_talk", R.string.push_week_talk_generic), // Wochengespräch: sealed (die andere Person hat versiegelt), open (beide Briefe offen); nie ein Text aus dem Brief
    COUNTDOWN("countdown", R.string.push_countdown_soon_body); // Titel und Text hängen an der Stufe (d30, d7, d1, d0) und der Art (Jahrestag oder eigener Termin), siehe PushEvent.title und body

    val isVoucher: Boolean get() = wire.startsWith("voucher_")

    companion object {
        fun fromWire(value: String?): PushEventType? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Eine eingegangene Meldung. [type] ist null bei einem unbekannten Ereignis (neuere BonBon-Version): Dann zeigt die
 * App eine allgemeine Meldung, statt abzustürzen oder zu schweigen. Der sichtbare Text entsteht nur aus dem Typ.
 */
data class PushEvent(
    val type: PushEventType?, val voucherId: String?, val groupId: String?, val action: String? = null,
    /** Bei Countdowns „anniversary“ für den Jahrestag; der Name eines Termins steht nie in der Meldung. */
    val kind: String? = null, val years: Int = 0,
    /**
     * Name der Person, von der die Meldung kommt (der Spitzname, den man ihr gegeben hat, sonst ihr Anzeigename). Der Server schickt ihn nur über
     * FCM und verschlüsseltes UnifiedPush mit; sonst setzt die App ihn aus ihrem lokalen Zwischenspeicher ein (siehe [withLocalName]).
     */
    val name: String? = null,
    /** Das Gefühl bei einer Stimmungsmeldung (fester Bezeichner, nie ein freier Text); kommt nur mit dem Namen. */
    val mood: String? = null,
    /** Bei Punkte-Meldungen die Zahl (Geschenk, Abzug); nie ein Grund oder Angebotsname. */
    val amount: Int = 0,
    /** Beim Anfeuern auf der Pinnwand die feste Reaktion (`can`, `proud`, `help`); nie der Text des Ziels. */
    val cheer: String? = null,
    /** Bei einer Auszeit („Wenn’s knirscht“) und bei „Zusammen offline“ die Dauer in Minuten; 0 sonst. */
    val minutes: Int = 0,
    /** Bei „Zusammen offline“ (Aktion `start`) das Ende als Unix-Zeit in Sekunden; 0 sonst. */
    val ends: Long = 0,
    /** Bei einer Antwort auf einen Satz, der die Hand reicht, der feste Schlüssel (`yes`, `later`, `thanks`); nie ein freier Text. */
    val reply: String? = null,
    /** Bei einer Antwort auf eine Geste an der Lampe der feste Schlüssel (`rest`, `tonight` …). */
    val answer: String? = null,
    /** Bei einer Reaktion auf die Antwort zur Frage des Tages der feste Schlüssel (`new`, `heart`, `more`). */
    val reaction: String? = null,
    /** Bei neuen Fotos die Anzahl (gebündelt vom Server); 0 sonst. */
    val count: Int = 0,
    /** Bei Haustier-Meldungen die Kennung des Tiers (nur bei weiteren Tieren; ohne = das erste); [count] sagt, wie viele es betrifft, wenn es mehrere sind. */
    val petId: String? = null
) {
    /** Zum Entdoppeln: dieselbe Gutschein-Meldung nicht zweimal zeigen. Null bei Ereignissen ohne feste Kennung. */
    val key: String? get() = voucherId?.let { "${type?.wire ?: "unknown"}:$it" }

    val isCountdown: Boolean get() = type == PushEventType.COUNTDOWN
    /** Einladung zur Umarmung oder Erinnerung, dass der Partner schon hält und wartet: das soll man bemerken. */
    val isHug: Boolean get() = type == PushEventType.TOUCH && (action == "hug" || action == "hug_wait")
    val isAnniversary: Boolean get() = isCountdown && kind == "anniversary"

    /** Überschrift der Mitteilung: bei Countdowns die Stufe („Noch 7 Tage“), sonst der App-Name. */
    fun title(): String = if (isCountdown) countdownTitle() else t(R.string.app_name)

    /** Text der Mitteilung; bei Countdowns aus Stufe, Art und Jahren, nie aus dem Namen eines Termins. Mit Namen der Person, wenn bekannt. */
    fun body(): String = when {
        isCountdown -> countdownBody()
        type == PushEventType.POINTS -> pointsBody(name)
        type == PushEventType.PET_STATE && action == "adopted" -> t(R.string.push_pet_adopted_by, name ?: t(R.string.push_partner_fallback))
        type == PushEventType.DREAMS -> dreamsBody(name)
        type == PushEventType.WEEK_TALK -> weekTalkBody(name)
        type == PushEventType.ADVENTURE -> adventureBody(name)
        type == PushEventType.THANKS -> thanksBody(name)
        type == PushEventType.GOOD_NEWS -> goodNewsBody(name)
        type == PushEventType.QUARREL -> quarrelBody(name)
        type == PushEventType.GESTURE -> gestureBody(name)
        type == PushEventType.OFFLINE -> offlineBody(name)
        type == PushEventType.PARTNER_DAILY && action == "reaction" -> reactionBody(name)
        type == PushEventType.PHOTO_SOURCE -> photoSourceBody(name)
        type == PushEventType.PHOTO -> photosBody(name)
        type == PushEventType.GAME -> gameBody(name)
        else -> namedBody() ?: t(textRes)
    }

    /** Nimmt [local] als Namen, wenn die Nutzlast keinen mitbrachte (unverschlüsseltes UnifiedPush, ältere Server). */
    fun withLocalName(local: String?): PushEvent = if (name != null || local.isNullOrBlank()) this else copy(name = local)

    /** Punkte-Meldungen: der Text hängt an der Aktion; ohne Namen heißt der Absender „Dein Schatz“, damit auch Klartext-Zustellwege lesbar bleiben. */
    private fun pointsBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "surprise" -> t(R.string.push_points_surprise, n)
            "surprise_opened" -> t(R.string.push_points_surprise_opened, n)
            "wish_fulfilled" -> t(R.string.push_points_wish_fulfilled, n)
            else -> t(R.string.push_points_generic)
        }
    }

    /** Pinnwand: nie der Text eines Traums oder Ziels; beim Anfeuern die feste Reaktion. Ohne Namen heißt der Absender „Dein Schatz“. */
    private fun dreamsBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "added" -> t(R.string.push_dreams_added, n)
            "lived" -> t(R.string.push_dreams_lived, n)
            "goal_done" -> t(R.string.push_dreams_goal_done, n)
            "cheer" -> t(R.string.push_dreams_cheer, n, t(de.nicgeon.couplesapp.dreams.DreamsLogic.cheerLabel(cheer.orEmpty())))
            else -> t(R.string.push_dreams_generic)
        }
    }

    /** Dankbarkeitsglas: ein neuer Zettel oder ein Herz zurück; nie der Text eines Zettels. */
    private fun thanksBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "note" -> t(R.string.push_thanks_note, n)
            "heart" -> t(R.string.push_thanks_heart, n)
            else -> t(R.string.push_thanks_generic)
        }
    }

    /** Gute Nachricht: eine neue an mich oder eine Antwort auf meine; nie der Text. */
    private fun goodNewsBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "new" -> t(R.string.push_goodnews_new, n)
            "reply" -> t(R.string.push_goodnews_reply, n)
            else -> t(R.string.push_goodnews_generic)
        }
    }

    /** Wenn’s knirscht: Auszeit mit Minuten, wieder bereit, eine Hand gereicht, die feste Antwort; nie der Text eines Satzes. */
    private fun quarrelBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "pause" -> if (minutes > 0) t(R.string.push_quarrel_pause, n, minutes) else t(R.string.push_quarrel_pause_plain, n)
            "back" -> t(R.string.push_quarrel_back, n)
            "hand" -> t(R.string.push_quarrel_hand, n)
            "reply" -> de.nicgeon.couplesapp.quarrel.QuarrelLogic.replyLabel(reply)?.let { t(R.string.push_quarrel_reply, n, t(it)) } ?: t(R.string.push_quarrel_generic)
            else -> t(R.string.push_quarrel_generic)
        }
    }

    /** Zusammen offline: die Frage mit Minuten, „ist dabei“, früher beendet mit den Minuten (ohne Vorwurf). */
    private fun offlineBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "invite" -> if (minutes > 0) t(R.string.push_offline_invite, n, minutes) else t(R.string.push_offline_invite_plain, n)
            "start" -> t(R.string.push_offline_start, n)
            "ended" -> if (minutes > 0) de.nicgeon.couplesapp.core.i18n.tPlural(R.plurals.offline_done_early_title, minutes) else t(R.string.offline_end_note_early)
            else -> t(R.string.push_offline_generic)
        }
    }

    /** Gesten an der Lampe: wer fragt, und die feste Antwort („Ben: Ruhe hilft gerade“); nie ein Text. */
    private fun gestureBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "tell" -> t(R.string.push_gesture_tell, n)
            "need" -> t(R.string.push_gesture_need, n)
            "answer" -> when {
                de.nicgeon.couplesapp.gesture.GestureLogic.isHelp(answer) -> t(R.string.push_gesture_helps, n, t(de.nicgeon.couplesapp.gesture.GestureLogic.helpLabel(answer)!!))
                else -> de.nicgeon.couplesapp.gesture.GestureLogic.answerLabel(answer)?.let { t(R.string.push_gesture_answer, n, t(it)) } ?: t(R.string.push_gesture_generic)
            }
            else -> t(R.string.push_gesture_generic)
        }
    }

    /** Reaktion auf die eigene Antwort zur Frage des Tages; das Herz als eigener Satz. */
    private fun reactionBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (reaction) {
            "heart" -> t(R.string.push_daily_reaction_heart, n)
            null -> t(R.string.push_daily_reaction_generic, n)
            else -> de.nicgeon.couplesapp.gesture.GestureLogic.reactionLabel(reaction)?.let { t(R.string.push_daily_reaction, n, t(it)) } ?: t(R.string.push_daily_reaction_generic, n)
        }
    }

    /** Abenteuer: wer etwas vorschlägt, dabei ist oder es als erlebt eingetragen hat; nie der Text der Karte. */
    private fun adventureBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "proposed" -> t(R.string.push_adventure_proposed, n)
            "accepted" -> t(R.string.push_adventure_accepted, n)
            "lived" -> t(R.string.push_adventure_lived, n)
            else -> t(R.string.push_adventure_generic)
        }
    }

    /** Wochengespräch: wer versiegelt hat oder dass beide Briefe offen sind; nie ein Text aus dem Brief. */
    private fun weekTalkBody(name: String?): String = when (action) {
        "sealed" -> t(R.string.push_week_talk_sealed, name ?: t(R.string.push_partner_fallback))
        "open" -> t(R.string.push_week_talk_open)
        else -> t(R.string.push_week_talk_generic)
    }

    /** Minispiele: Absender, Aktion und der Name des Spiels; ohne Namen heißt der Absender „Dein Schatz“, eine unbekannte Art bleibt allgemein. */
    private fun gameBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        val game = kind?.let { GameKind.fromWire(it) }?.let { t(it.title) } ?: return t(R.string.push_game_generic)
        return when (action) {
            "invite" -> t(R.string.push_game_invite, n, game)
            "turn" -> t(R.string.push_game_turn, n, game)
            "finished" -> t(R.string.push_game_finished, n, game)
            "declined" -> t(R.string.push_game_declined, n, game)
            else -> t(R.string.push_game_generic)
        }
    }

    /** Fotoquelle: wie bei den Punkten hängt der Text an der Aktion, ohne Namen heißt der Absender „Dein Schatz“. */
    /** Neue Fotos in den Erinnerungen: mit der Anzahl, ohne Namen „Dein Schatz“; das Foto selbst steht nie darin. */
    private fun photosBody(name: String?): String =
        tPlural(R.plurals.push_photos_added, count.coerceIn(1, 99), name ?: t(R.string.push_partner_fallback))

    private fun photoSourceBody(name: String?): String {
        val n = name ?: t(R.string.push_partner_fallback)
        return when (action) {
            "proposed" -> t(R.string.push_photo_proposed, n)
            "accepted" -> t(R.string.push_photo_accepted, n)
            "declined" -> t(R.string.push_photo_declined, n)
            else -> t(R.string.push_photo_generic)
        }
    }

    /** Die Texte mit Namen; null bei Arten, die keinen Absender haben (Streak, Haustier-Zustand, Countdown, Gutscheine), oder ohne Namen. */
    private fun namedBody(): String? {
        val n = name ?: return null
        return when (type) {
            PushEventType.PARTNER_MOOD -> knownMoodLabel(mood)?.let { t(R.string.push_n_mood_feels, n, it.lowercase(java.util.Locale.ROOT)) } ?: t(R.string.push_n_mood_changed, n)
            PushEventType.PARTNER_QUIZ -> t(R.string.push_n_quiz, n)
            PushEventType.PARTNER_PET -> t(when (action) { "feed" -> R.string.push_n_pet_feed; "play" -> R.string.push_n_pet_play; else -> R.string.push_n_pet_pat }, n)
            PushEventType.PARTNER_DAILY -> t(R.string.push_n_daily, n)
            PushEventType.PARTNER_JOINED -> t(R.string.push_n_joined, n)
            PushEventType.PARTNER_LIST -> t(R.string.push_n_list, n)
            PushEventType.TOUCH -> t(when (action) {
                "nudge" -> R.string.push_n_touch_nudge
                "think" -> R.string.push_n_touch_think
                "hug" -> R.string.push_n_touch_hug
                "hug_wait" -> R.string.push_n_touch_hug_wait
                else -> R.string.push_n_touch_kiss
            }, n)
            else -> null
        }
    }

    private fun countdownTitle(): String = when (action) {
        "d30" -> t(R.string.push_countdown_d30_title)
        "d1" -> t(if (isAnniversary) R.string.push_anniv_d1_title else R.string.push_countdown_d1_title)
        "d0" -> t(if (isAnniversary) R.string.notify_anniversary_title else R.string.push_countdown_d0_title)
        else -> t(R.string.push_countdown_d7_title)
    }

    private fun countdownBody(): String = when {
        action == "d0" && isAnniversary -> if (years >= 1) tPlural(R.plurals.notify_anniversary_body, years) else t(R.string.push_anniv_d0_plain)
        action == "d0" -> t(R.string.push_countdown_d0_body)
        action == "d1" && isAnniversary -> if (years >= 1) tPlural(R.plurals.push_anniv_d1_body, years) else t(R.string.push_anniv_d1_plain)
        action == "d1" -> t(R.string.push_countdown_d1_body)
        isAnniversary -> t(R.string.push_anniv_soon_body)
        else -> t(R.string.push_countdown_soon_body)
    }

    /** Text der Meldung; beim Haustier hängt er an der Aktion (füttern, spielen, streicheln). */
    @get:StringRes
    val textRes: Int
        get() = when (type) {
            null -> R.string.push_voucher_unknown
            PushEventType.PARTNER_PET -> when (action) {
                "feed" -> R.string.push_partner_pet_feed
                "play" -> R.string.push_partner_pet_play
                else -> R.string.push_partner_pet_pat
            }
            PushEventType.STREAK_STATE -> when (action) {
                "wilt2" -> R.string.push_streak_wilt2
                "crumbled" -> R.string.push_streak_crumbled
                else -> R.string.push_streak_wilt1
            }
            PushEventType.TOUCH -> when (action) {
                "nudge" -> R.string.push_touch_nudge
                "think" -> R.string.push_touch_think
                "hug" -> R.string.push_touch_hug
                "hug_wait" -> R.string.push_touch_hug_wait
                else -> R.string.push_touch_kiss
            }
            PushEventType.DAILY_NEW -> if (action == "repeat") R.string.push_daily_repeat else type.text
            PushEventType.PET_STATE -> when (action) {
                "hungry" -> R.string.push_pet_hungry
                "sad" -> R.string.push_pet_sad
                "left" -> R.string.push_pet_left
                "grew" -> R.string.push_pet_grew
                "adopted" -> R.string.push_pet_adopted
                else -> R.string.push_pet_returned
            }
            else -> type.text
        }
}

object PushPayload {
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    /** UnifiedPush-Nutzlast (Klartext oder von der Bibliothek entschlüsselt). Null bei unbrauchbaren Daten. */
    fun parse(bytes: ByteArray): PushEvent? = parse(runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull())

    fun parse(text: String?): PushEvent? {
        if (text.isNullOrBlank() || text.length > MAX_PAYLOAD_CHARS) return null
        val obj: JsonObject = try {
            json.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            return null
        }
        return fromFields { key -> (obj[key] as? JsonPrimitive)?.contentOrNull }
    }

    /** FCM-Datennachricht: dieselben drei Felder als String-Werte. */
    fun parse(data: Map<String, String>): PushEvent? = fromFields { data[it] }

    private fun fromFields(get: (String) -> String?): PushEvent? {
        val type = get("type") ?: return null // ohne Typ ist es keine Meldung von BonBon
        return PushEvent(
            PushEventType.fromWire(type), get("voucherId")?.takeIf { it.length <= 200 }, get("groupId")?.takeIf { it.length <= 200 },
            get("action")?.takeIf { it.length <= 20 },
            kind = get("kind")?.takeIf { it.length <= 20 }, years = get("years")?.toIntOrNull()?.coerceIn(0, 999) ?: 0,
            name = get("name")?.let(::cleanName), mood = get("mood")?.takeIf { MOOD_CODE.matches(it) },
            amount = get("amount")?.toIntOrNull()?.coerceIn(0, 9_999) ?: 0,
            cheer = get("cheer")?.takeIf { it in setOf("can", "proud", "help") },
            minutes = get("minutes")?.toIntOrNull()?.takeIf { it in 1..180 } ?: 0,
            ends = get("ends")?.toLongOrNull()?.takeIf { it > 0 } ?: 0,
            reply = get("reply")?.takeIf { it in setOf("yes", "later", "thanks") },
            answer = get("answer")?.takeIf { de.nicgeon.couplesapp.gesture.GestureLogic.answerLabel(it) != null },
            reaction = get("reaction")?.takeIf { it in de.nicgeon.couplesapp.gesture.GestureLogic.REACTIONS },
            count = get("count")?.toIntOrNull()?.coerceIn(0, 999) ?: 0,
            petId = get("pet")?.takeIf { it.length <= 60 }
        )
    }

    /** Ein Name aus dem Netz: ohne Steuerzeichen, höchstens 60 Zeichen, leer ist keiner. */
    private fun cleanName(raw: String): String? =
        raw.filterNot { it.isISOControl() }.trim().let { if (it.length > MAX_NAME_CHARS) it.take(MAX_NAME_CHARS).trimEnd() else it }.takeIf { it.isNotEmpty() }

    private val MOOD_CODE = Regex("^[A-Z_]{1,30}$")
    private const val MAX_NAME_CHARS = 60

    private const val MAX_PAYLOAD_CHARS = 2_000
}

/** Eine zufällige, stabile ID der Installation. Bewusst keine Hardware-Kennung. */
fun newDeviceId(): String = "app-" + java.util.UUID.randomUUID().toString()

private val DEVICE_ID_REGEX = Regex("^[A-Za-z0-9_.:@-]{1,100}$")
fun isValidDeviceId(id: String): Boolean = DEVICE_ID_REGEX.matches(id)
