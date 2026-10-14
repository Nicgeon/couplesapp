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
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.countdown.CountdownCalendar

/** Der Abreißkalender mit dem nächsten Termin (Entwurf „Widgets“), breit mit den folgenden Terminen daneben. Antippen öffnet die Countdown-Seite. */
class CountdownWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { CountdownContent(input, currentState<Preferences>().toSettings()) }
    }
}

/** Bildschirmleser-Text des Kalenders (wie an der Wand der Wohnzimmer-Szene). */
internal fun calendarDescription(face: CountdownCalendar): String = when {
    face !is CountdownCalendar.Next -> t(R.string.countdown_cal_desc_empty)
    face.days == 0 -> t(R.string.countdown_cal_desc_today, face.name)
    face.days == 1 -> t(R.string.countdown_cal_desc_tomorrow, face.name)
    else -> tPlural(R.plurals.countdown_cal_desc_in, face.days, face.name)
}

/** Höhe des Kalenders im Feld: möglichst groß, mit etwas Rand, und nie breiter als das Feld (Entwurf: 150 dp im 2×2-Widget). */
internal fun calendarHeight(wDp: Float, hDp: Float): Float = minOf(hDp - 23f, (wDp - 8f) * 112f / 92f).coerceIn(60f, 200f)

@Composable
internal fun CountdownContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val anniversary = t(R.string.countdown_anniversary)
        val items = input.snap.countdowns
        val pick = remember(items, settings.countdown, input.today) { pickCountdown(items, settings.countdown, input.today, anniversary) }
        val description = calendarDescription(pick.face)
        val wDp = size.width.value
        val hDp = size.height.value
        if (!size.isWide()) {
            val calendar = remember(pick.face, dark, wDp, hDp) { art(context, WidgetArt.calendarPanel(context, pick.face, dark, wDp, hDp, calendarHeight(wDp, hDp))) }
            WidgetRoot(c, openTarget(context, WidgetTarget.COUNTDOWN), description, background = Color.Transparent, padding = 0.dp) {
                FullBleedImage(calendar, null)
                Column(modifier = GlanceModifier.fillMaxSize().padding(start = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) { StaleNote(input, c) }
            }
            return@WidgetGate
        }
        val leftW = 150f
        val calendar = remember(pick.face, dark, wDp, hDp) { art(context, WidgetArt.calendarPanel(context, pick.face, dark, wDp, hDp, calendarHeight(leftW, hDp), panelWidthDp = leftW, rightFill = c.surface)) }
        val rowCount = ((hDp - 56f) / 36f).toInt().coerceIn(1, 5)
        val rows = pick.others.take(rowCount)
        WidgetRoot(c, openTarget(context, WidgetTarget.COUNTDOWN), description, background = Color.Transparent, padding = 0.dp) {
            FullBleedImage(calendar, null)
            Row(modifier = GlanceModifier.fillMaxSize()) {
                Spacer(GlanceModifier.width(leftW.dp))
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
                    GText(t(R.string.widget_cd_next).uppercase(), c.sub, 12f, bold = true)
                    Spacer(GlanceModifier.height(6.dp))
                    if (rows.isEmpty()) {
                        GText(t(R.string.widget_cd_more), c.sub, 13f, maxLines = 3)
                    } else rows.forEach { view ->
                        val tile = remember(view.item.icon, dark) { art(context, WidgetArt.symbolTile(context, view.item.icon, dark, 30f)) }
                        Row(modifier = GlanceModifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                            ArtImage(tile, null)
                            Spacer(GlanceModifier.width(9.dp))
                            GText(view.displayName(anniversary), c.text, 14f, bold = true, modifier = GlanceModifier.defaultWeight())
                            GText("${view.days}", c.primary, 16.5f, bold = true)
                            Spacer(GlanceModifier.width(3.dp))
                            GText(tPlural(R.plurals.countdown_unit_days, view.days), c.sub, 11.5f)
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    StaleNote(input, c)
                }
            }
        }
    }
}
