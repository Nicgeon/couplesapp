package de.nicgeon.couplesapp.widget

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.CountdownView
import de.nicgeon.couplesapp.countdown.anniversaryDeco
import de.nicgeon.couplesapp.countdown.toViews
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.SeasonDeco
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.mood.moodLabelFor
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.displayPose
import de.nicgeon.couplesapp.pet.poseLabel
import de.nicgeon.couplesapp.points.ShopLook
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

// ---------------------------------------------------------------- Einstellungen eines Widgets

const val WIDGET_THEME_AUTO = "auto"
const val WIDGET_THEME_LIGHT = "light"
const val WIDGET_THEME_DARK = "dark"

/** Beim Countdown-Widget: der jeweils nächste Termin statt eines festen. */
const val WIDGET_COUNTDOWN_NEXT = "next"

/** Die Berührungen, die das Widget anbieten kann, in der Reihenfolge der App. Umarmung öffnet die App, die anderen senden direkt. */
val WIDGET_TOUCH_ALL = listOf("kiss", "nudge", "think", "hug")
val WIDGET_TOUCH_DEFAULT = listOf("kiss", "nudge", "think")
const val WIDGET_TOUCH_MAX = 3

/** Was jemand an einem Widget eingestellt hat (je Exemplar gespeichert, siehe [WidgetKeys]). */
data class WidgetSettings(
    val theme: String = WIDGET_THEME_AUTO,
    val touchKeys: List<String> = WIDGET_TOUCH_DEFAULT,
    val countdown: String = WIDGET_COUNTDOWN_NEXT,
    val showQuestion: Boolean = true
)

/** Schlüssel im Glance-Zustand eines Widget-Exemplars. */
object WidgetKeys {
    val THEME = stringPreferencesKey("theme")
    val TOUCH_KEYS = stringPreferencesKey("touch_keys")
    val COUNTDOWN = stringPreferencesKey("countdown")
    val SHOW_QUESTION = booleanPreferencesKey("show_question")

    /** Rückmeldung des Berührungs-Widgets: welche Taste („kiss“ …), ob sie ankam, und wann (Millisekunden). */
    val SENT_KIND = stringPreferencesKey("sent_kind")
    val SENT_OK = booleanPreferencesKey("sent_ok")
    val SENT_AT = longPreferencesKey("sent_at")
}

fun Preferences.toSettings(): WidgetSettings = WidgetSettings(
    theme = this[WidgetKeys.THEME]?.takeIf { it in listOf(WIDGET_THEME_AUTO, WIDGET_THEME_LIGHT, WIDGET_THEME_DARK) } ?: WIDGET_THEME_AUTO,
    touchKeys = parseTouchKeys(this[WidgetKeys.TOUCH_KEYS]),
    countdown = this[WidgetKeys.COUNTDOWN]?.takeIf { it.length in 1..80 } ?: WIDGET_COUNTDOWN_NEXT,
    showQuestion = this[WidgetKeys.SHOW_QUESTION] ?: true
)

/** Die Tasten aus dem gespeicherten Text: nur bekannte, ohne Doppelte, höchstens drei; ohne gültige Taste die Voreinstellung. */
fun parseTouchKeys(raw: String?): List<String> =
    raw?.split(',')?.map { it.trim() }?.filter { it in WIDGET_TOUCH_ALL }?.distinct()?.take(WIDGET_TOUCH_MAX).orEmpty().ifEmpty { WIDGET_TOUCH_DEFAULT }

/** Hell oder dunkel: „Automatisch“ folgt dem System, die anderen beiden sind fest. */
fun resolveDark(theme: String?, systemNight: Boolean): Boolean = when (theme) {
    WIDGET_THEME_DARK -> true
    WIDGET_THEME_LIGHT -> false
    else -> systemNight
}

/** So lange steht die Rückmeldung („Unterwegs“) auf der Taste. */
const val WIDGET_FEEDBACK_MS = 4_000L

/** Die Rückmeldung des Berührungs-Widgets, solange sie noch gilt; sonst null. */
fun touchFeedback(prefs: Preferences, nowMs: Long): Pair<String, Boolean>? {
    val kind = prefs[WidgetKeys.SENT_KIND] ?: return null
    val at = prefs[WidgetKeys.SENT_AT] ?: return null
    return if (nowMs - at in 0 until WIDGET_FEEDBACK_MS) kind to (prefs[WidgetKeys.SENT_OK] ?: true) else null
}

// ---------------------------------------------------------------- Eingaben der Widgets

/** Alles, was ein Widget zum Zeichnen braucht: der gespeicherte Stand, der Name der Person, die Uhr und ein paar Einstellungen der App. */
class WidgetInput(
    val snap: WidgetSnapshot,
    val myName: String?,
    val now: LocalDateTime,
    val systemNight: Boolean,
    val windowTime: Boolean = true,
    val decoOn: Boolean = true,
    val seasonOn: Boolean = true
) {
    val today: LocalDate get() = now.toLocalDate()
}

suspend fun loadWidgetInput(context: Context, now: LocalDateTime = LocalDateTime.now()): WidgetInput {
    val app = context.applicationContext
    val session = SessionStore(app).load()
    // Mit Anmeldung, aber ohne ersten Durchgang (updatedAt = 0) zeigen die Widgets „Lädt …“ statt einer Fehlermeldung
    val snap = if (session.token == null) WidgetSnapshot() else WidgetStore(app).load().copy(loggedIn = true)
    return WidgetInput(
        snap = snap, myName = session.displayName?.takeIf { it.isNotBlank() } ?: session.email?.substringBefore('@'), now = now,
        systemNight = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
        windowTime = session.ui.windowTime, decoOn = session.ui.anniversaryDeco, seasonOn = session.ui.seasonDeco
    )
}

/** Name des Partners, wie er auf Knöpfen und Karten steht. */
fun WidgetInput.partnerOrDefault(): String = snap.partnerName ?: t(R.string.common_partner)

// ---------------------------------------------------------------- Abgeleitete Anzeige (rein, getestet)

/** Wann der Stand zuletzt geladen wurde, wenn der letzte Versuch gescheitert ist („Stand 14:02“); sonst null. */
fun staleTime(snap: WidgetSnapshot, zone: ZoneId = ZoneId.systemDefault()): LocalTime? =
    if (snap.offline && snap.updatedAt > 0L) Instant.ofEpochMilli(snap.updatedAt).atZone(zone).toLocalTime() else null

enum class DailyState { OPEN, WAITING, PARTNER, BOTH }

/** Die Frage des Tages im Widget: der Zustand und der Text, der angezeigt werden darf (null: „Neue Frage wartet“). */
class DailyUi(val state: DailyState, val text: String?)

fun dailyUi(daily: WidgetDaily?, today: LocalDate, showText: Boolean): DailyUi {
    // Ein Stand von gestern ist keine heutige Frage mehr: das Widget sagt nur, dass eine neue wartet
    if (daily == null || daily.day != today.toString()) return DailyUi(DailyState.OPEN, null)
    val state = when {
        daily.mine && daily.partner -> DailyState.BOTH
        daily.mine -> DailyState.WAITING
        daily.partner -> DailyState.PARTNER
        else -> DailyState.OPEN
    }
    return DailyUi(state, daily.text.takeIf { showText })
}

/** Der Termin, den das Countdown-Widget groß zeigt, und die übrigen bevorstehenden dahinter. */
class CountdownPick(val face: CountdownCalendar, val shown: CountdownView?, val others: List<CountdownView>, val all: List<CountdownView>)

/**
 * [choice] ist [WIDGET_COUNTDOWN_NEXT] (der nächste) oder die Kennung eines Termins; ist er verschwunden oder vorbei, gilt wieder der nächste.
 * Ohne Daten ([items] null) zeigt das Widget das leere Blatt.
 */
fun pickCountdown(items: List<CountdownItem>?, choice: String, today: LocalDate, anniversaryName: String): CountdownPick {
    val views = items?.toViews(today).orEmpty()
    val upcoming = views.filter { !it.past }
    val shown = (if (choice != WIDGET_COUNTDOWN_NEXT) upcoming.firstOrNull { it.id == choice } else null) ?: upcoming.firstOrNull()
    val face = shown?.let { CountdownCalendar.Next(it.item.title.ifBlank { anniversaryName }, it.item.icon, it.days, it.isAnniversary, it.years) } ?: CountdownCalendar.Empty
    return CountdownPick(face, shown, upcoming.filter { it.id != shown?.id }, views)
}

/** Name eines Termins in einer Liste; der Jahrestag hat keinen eigenen Titel. */
fun CountdownView.displayName(anniversaryName: String): String = item.title.ifBlank { anniversaryName }

/** Wie sich das Haustier gerade anfühlt, in einem Wort: Hunger und Traurigkeit gehen vor der Pose. */
fun petMoodText(pet: PetResponse, pose: PetPose): String = when (pet.status) {
    "AWAY" -> t(R.string.widget_pet_away)
    "HUNGRY" -> t(R.string.widget_pet_hungry)
    "SAD" -> t(R.string.widget_pet_sad)
    else -> poseLabel(pose)
}

/** Ein ruhiger Punkt am Haustier-Widget, wenn es Aufmerksamkeit braucht. */
fun petNeedsAttention(pet: PetResponse): Boolean = pet.status == "HUNGRY" || pet.status == "SAD"

fun petPoseNow(pet: PetResponse): PetPose = displayPose(pet)

/** Die Dekoration zum Jahrestag, wenn die Person sie nicht abgeschaltet hat (Konto > Darstellung): auch das Haustier trägt dann seinen Hut. */
fun anniversaryDecoFor(input: WidgetInput): AnniversaryDeco {
    val items = input.snap.countdowns
    if (!input.decoOn || items == null) return AnniversaryDeco()
    return items.toViews(input.today).anniversaryDeco()
}

/** Die saisonale Dekoration (eigener Schalter); der Jahrestag geht vor. */
fun seasonDecoFor(input: WidgetInput): SeasonDeco = SeasonDeco.of(input.today, input.seasonOn, anniversaryDecoFor(input))

/** Der Zustand der Wohnzimmer-Szene aus dem gespeicherten Stand (ohne Foto und ohne Wochenrückblick). */
fun roomStateFor(input: WidgetInput, dark: Boolean): RoomState {
    val snap = input.snap
    val pick = pickCountdown(snap.countdowns, WIDGET_COUNTDOWN_NEXT, input.today, t(R.string.countdown_anniversary))
    val deco = anniversaryDecoFor(input)
    val pet = snap.pet
    return RoomState(
        myMoodId = snap.myMood, partnerMoodId = snap.partnerMood,
        myMoodLabel = snap.myMood?.let { moodLabelFor(it) } ?: t(R.string.home_noch_keine_stimmung),
        partnerMoodLabel = snap.partnerMood?.let { moodLabelFor(it) } ?: t(R.string.home_noch_keine_stimmung),
        partnerName = input.partnerOrDefault(),
        petSpecies = pet?.species, petName = pet?.name, petPose = pet?.let { petPoseNow(it) } ?: PetPose.IDLE,
        petPhase = de.nicgeon.couplesapp.pet.PetPhase.of(pet?.phase),
        timeOfDay = if (input.windowTime) TimeOfDay.forHour(input.now.hour) else if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY,
        streakDays = snap.streak?.current ?: 0, plantWilt = snap.streak?.wilt ?: 0,
        countdown = if (snap.countdowns == null) CountdownCalendar.Hidden else pick.face, deco = deco, season = seasonDecoFor(input),
        look = ShopLook(snap.look)
    )
}
