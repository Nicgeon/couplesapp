package de.nicgeon.couplesapp.widget

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.PetResponse
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Die acht Widgets. [previewWidth] und [previewHeight] sind die Maße (dp) der Vorschau beim Einrichten und in der Widgets-Seite der App;
 * [sizes] nennt die Größen in Zellen für die Liste.
 */
enum class WidgetKind(
    val receiver: Class<out GlanceAppWidgetReceiver>,
    @StringRes val nameRes: Int,
    @StringRes val descRes: Int,
    val sizes: String,
    val previewWidth: Int,
    val previewHeight: Int
) {
    MOOD(MoodWidgetReceiver::class.java, R.string.widget_name_mood, R.string.widget_desc_mood, "2×2, 4×1", 340, 80),
    STREAK(StreakWidgetReceiver::class.java, R.string.widget_name_streak, R.string.widget_desc_streak, "2×2, 4×1", 170, 170),
    PET(PetWidgetReceiver::class.java, R.string.widget_name_pet, R.string.widget_desc_pet, "2×2, 4×2", 170, 170),
    COUNTDOWN(CountdownWidgetReceiver::class.java, R.string.widget_name_countdown, R.string.widget_desc_countdown, "2×2, 4×2", 170, 170),
    QUESTION(QuestionWidgetReceiver::class.java, R.string.widget_name_daily, R.string.widget_desc_daily, "2×2, 4×2", 340, 170),
    TOUCH(TouchWidgetReceiver::class.java, R.string.widget_name_touch, R.string.widget_desc_touch, "2×1, 4×1, 4×2", 340, 80),
    ROOM(RoomWidgetReceiver::class.java, R.string.widget_name_room, R.string.widget_desc_room, "4×4, 4×5", 340, 260),
    POINTS(PointsWidgetReceiver::class.java, R.string.widget_name_points, R.string.widget_desc_points, "2×2, 4×1", 170, 170);

    val label: String get() = t(nameRes)
    val description: String get() = t(descRes)

    fun widget(): GlanceAppWidget = when (this) {
        MOOD -> MoodWidget()
        STREAK -> StreakWidget()
        PET -> PetWidget()
        COUNTDOWN -> CountdownWidget()
        QUESTION -> QuestionWidget()
        TOUCH -> TouchWidget()
        ROOM -> RoomWidget()
        POINTS -> PointsWidget()
    }

    /** Ob das Widget beim Anlegen gleich eingerichtet werden muss (echte Wahl: Tasten, Termin) oder mit den Voreinstellungen starten darf. */
    val configRequired: Boolean get() = this == TOUCH || this == COUNTDOWN

    companion object {
        fun fromProvider(className: String?): WidgetKind? = entries.firstOrNull { it.receiver.name == className }
    }
}

/** Der Inhalt des Widgets; dieselbe Funktion zeichnet das Widget selbst, die Vorschau beim Einrichten und die Kärtchen der Widgets-Seite. */
@Composable
internal fun WidgetKind.Content(input: WidgetInput, settings: WidgetSettings, feedback: Pair<String, Boolean>? = null) {
    when (this) {
        WidgetKind.MOOD -> MoodContent(input, settings)
        WidgetKind.STREAK -> StreakContent(input, settings)
        WidgetKind.PET -> PetContent(input, settings)
        WidgetKind.COUNTDOWN -> CountdownContent(input, settings)
        WidgetKind.QUESTION -> QuestionContent(input, settings)
        WidgetKind.TOUCH -> TouchContent(input, settings, feedback)
        WidgetKind.ROOM -> RoomContent(input, settings)
        WidgetKind.POINTS -> PointsContent(input, settings)
    }
}

/**
 * Für Vorschauen: der echte Stand, sobald es ihn gibt, sonst ein Beispielstand (Haustier Mimi, Urlaub und Konzert, die Frage der Woche),
 * damit die Vorschau etwas zeigt, auch bevor das erste Mal geladen wurde.
 */
fun previewInput(real: WidgetInput): WidgetInput =
    if (real.snap.loggedIn && real.snap.hasPartner && real.snap.updatedAt > 0L) real else WidgetInput(
        snap = sampleSnapshot(real.now, real.snap.partnerName), myName = real.myName ?: "A", now = real.now, systemNight = real.systemNight,
        windowTime = real.windowTime, decoOn = real.decoOn, seasonOn = real.seasonOn
    )

fun sampleSnapshot(now: LocalDateTime, partnerName: String? = null): WidgetSnapshot {
    val today: LocalDate = now.toLocalDate()
    return WidgetSnapshot(
        loggedIn = true, hasPartner = true, partnerName = partnerName ?: t(R.string.common_partner), myMood = "IN_LOVE", partnerMood = "RELAXED",
        streak = WidgetStreak(current = 12, best = 31, wilt = 0),
        pet = PetResponse(name = "Mimi", species = "cat", hunger = 78, happiness = 90, canFeedAgainAt = null, canPlayAgainAt = null, canPetAgainAt = null),
        countdowns = listOf(
            CountdownItem(id = "sample-trip", kind = "custom", title = t(R.string.widget_sample_trip), date = today.plusDays(17).toString(), icon = "plane"),
            CountdownItem(id = "sample-concert", kind = "custom", title = t(R.string.widget_sample_concert), date = today.plusDays(52).toString(), icon = "ticket"),
            CountdownItem(id = "sample-anniv", kind = "anniversary", date = today.plusDays(59).minusYears(3).toString(), icon = "ring", yearly = true)
        ),
        daily = WidgetDaily(day = today.toString(), text = t(R.string.widget_sample_question), mine = false, partner = false),
        updatedAt = System.currentTimeMillis()
    )
}
