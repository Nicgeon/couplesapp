package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.mood.moodLabelFor
import de.nicgeon.couplesapp.streak.plantDescription

/**
 * Das Wohnzimmer auf dem Startbildschirm (Entwurf „Widgets“): die Szene der App als Bild, mit Tageszeit, Lampen, Pflanze und Haustier, darüber
 * unsichtbare Tippflächen für jedes Möbel. Das Widget zeigt nur Stände, nie Inhalte.
 */
class RoomWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { RoomContent(input, currentState<Preferences>().toSettings()) }
    }
}

/** Eine Tippfläche in Entwurfskoordinaten der Szene (x, y, Breite, Höhe) und wohin sie führt. */
internal class RoomZone(val x: Float, val y: Float, val w: Float, val h: Float, val target: String)

internal val ROOM_ZONES = listOf(
    RoomZone(6f, 104f, 112f, 110f, WidgetTarget.MOOD),          // Lampe „Du“
    RoomZone(272f, 104f, 112f, 110f, WidgetTarget.HOME),        // Lampe des Partners
    RoomZone(17f, 270f, 67f, 84f, WidgetTarget.STREAK),         // Pflanze auf dem Fensterbrett
    RoomZone(276f, 224f, 108f, 104f, WidgetTarget.MEMORIES),    // Bilderrahmen
    RoomZone(296f, 346f, 80f, 96f, WidgetTarget.COUNTDOWN),     // Abreißkalender
    RoomZone(14f, 380f, 112f, 210f, WidgetTarget.QUIZ),         // Regal
    RoomZone(242f, 430f, 140f, 160f, WidgetTarget.PET),         // Sessel mit Haustier
    RoomZone(158f, 240f, 80f, 326f, WidgetTarget.KITCHEN)       // Tür zur Küche
)

@Composable
internal fun RoomContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val wDp = size.width.value
        val hDp = size.height.value
        val state = remember(input, dark) { roomStateFor(input, dark) }
        val plaque = if (state.deco.years >= 1) tPlural(R.plurals.countdown_deco_years, state.deco.years) else ""
        val room = remember(state, dark, wDp, hDp) { art(context, WidgetArt.room(context, state, dark, wDp, hDp, plaque)) }
        val moodLabel = state.myMoodLabel
        val descriptions = mapOf(
            WidgetTarget.MOOD to t(R.string.home_stimmung_du_fuehlst_dich_tippen, moodLabel),
            WidgetTarget.HOME to t(R.string.home_stimmung_von, state.partnerName, state.partnerMoodLabel),
            WidgetTarget.STREAK to t(R.string.home_streak_tage_in_folge_tippen, state.streakDays, plantDescription(state.streakDays, state.plantWilt)),
            WidgetTarget.MEMORIES to t(R.string.memories_frame_description),
            WidgetTarget.COUNTDOWN to calendarDescription(state.countdown),
            WidgetTarget.QUIZ to t(R.string.common_quiz),
            WidgetTarget.PET to (state.petName?.let { t(R.string.home_haustier, it, input.snap.pet?.let { p -> petMoodText(p, state.petPose) } ?: "") } ?: t(R.string.common_haustier)),
            WidgetTarget.KITCHEN to t(R.string.room_door_to, t(R.string.room_kitchen))
        )
        WidgetRoot(c, openTarget(context, WidgetTarget.HOME), null, background = Color.Transparent, padding = 0.dp) {
            FullBleedImage(room, null)
            ROOM_ZONES.forEach { zone ->
                val unit = wDp / 390f
                val (px, py) = WidgetArt.roomPoint(wDp, hDp, zone.x, zone.y)
                val x = px.coerceAtLeast(0f)
                val y = py.coerceAtLeast(0f)
                val w = (zone.w * unit - (x - px)).coerceAtMost(wDp - x)
                val h = (zone.h * unit - (y - py)).coerceAtMost(hDp - y)
                if (w >= 24f && h >= 24f) {
                    Box(modifier = GlanceModifier.fillMaxSize().padding(start = x.dp, top = y.dp)) {
                        Box(
                            modifier = GlanceModifier.size(w.dp, h.dp).clickable(openTarget(context, zone.target)).semantics { contentDescription = descriptions.getValue(zone.target) }
                        ) {}
                    }
                }
            }
            Column(modifier = GlanceModifier.fillMaxSize().padding(start = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) { StaleNote(input, c) }
        }
    }
}
