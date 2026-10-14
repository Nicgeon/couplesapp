package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.streak.plantDescription
import de.nicgeon.couplesapp.streak.plantStage

/** Die Pflanze mit den Tagen in Folge (Entwurf „Widgets“). Antippen öffnet die Streak-Karte der Startseite. */
class StreakWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { StreakContent(input, currentState<Preferences>().toSettings()) }
    }
}

@Composable
internal fun StreakContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val streak = input.snap.streak ?: WidgetStreak()
        val stage = plantStage(streak.current)
        val wilt = streak.wilt
        // Welkend wird die Zahl honigfarben, sonst salbeigrün; Text und Hinweis sagen, was fehlt
        val numberColor = if (wilt == 0) c.sage else c.honey
        val unit = when (wilt) {
            2 -> t(R.string.widget_streak_last_chance)
            else -> tPlural(R.plurals.widget_streak_unit, streak.current)
        }
        val note = when (wilt) {
            1 -> t(R.string.widget_streak_wilt1)
            2 -> t(R.string.widget_streak_wilt2)
            3 -> t(R.string.widget_streak_crumbled)
            else -> t(R.string.widget_streak_best, streak.best)
        }
        val description = t(R.string.home_streak_tage_in_folge_tippen, streak.current, plantDescription(streak.current, wilt))
        val wide = size.isWide()
        // Im Quadrat teilen sich Pflanze und Zahl die Breite (die Spalte rechts ist 64 dp breit); die Pflanze ist 0,8 mal so breit wie hoch
        val innerWidth = size.width.value - 28f
        val plantHeight = if (wide) (size.height.value - 20f).coerceIn(40f, 96f) else minOf((size.height.value - 70f).coerceIn(60f, 150f), (innerWidth - 68f) / 0.8f).coerceAtLeast(50f)
        val plant = remember(stage, dark, wilt, plantHeight) { art(context, WidgetArt.plant(context, stage, dark, wilt, plantHeight)) }
        WidgetRoot(c, openTarget(context, WidgetTarget.STREAK), description, padding = if (wide) 10.dp else 14.dp) {
            if (!wide) {
                val number = remember(streak.current, numberColor, size.height) { numberArt(context, streak.current.toString(), if (size.height.value >= 140f) 44f else 36f, numberColor, 64f) }
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    GText(t(R.string.widget_name_streak).uppercase(), c.sub, 12f, bold = true)
                    Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.Bottom) {
                        ArtImage(plant, null)
                        Spacer(GlanceModifier.defaultWeight())
                        Column(horizontalAlignment = Alignment.End, modifier = GlanceModifier.width(64.dp)) {
                            ArtImage(number, null)
                            GText(unit, c.sub, 12.5f, bold = true, align = TextAlign.End, maxLines = 2, modifier = GlanceModifier.fillMaxWidth())
                        }
                    }
                    StaleNote(input, c)
                }
            } else {
                val number = remember(streak.current, numberColor) { numberArt(context, streak.current.toString(), 34f, numberColor, 90f) }
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(plant, null)
                    Spacer(GlanceModifier.width(14.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            ArtImage(number, null)
                            Spacer(GlanceModifier.width(6.dp))
                            GText(unit, c.text, 15f, bold = true)
                        }
                        GText(note, c.sub, 13f)
                        StaleNote(input, c)
                    }
                }
            }
        }
    }
}
