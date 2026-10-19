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

/** Das Sparschwein mit dem eigenen Punktestand. Antippen öffnet die Punkte. Der Stand des Partners steht nie darauf. */
class PointsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { PointsContent(input, currentState<Preferences>().toSettings()) }
    }
}

/** Schriftgröße der Zahl nach Stellenzahl, damit auch ein Stand im Tausenderbereich in die Spalte passt. */
internal fun pointsNumberSize(text: String, roomy: Boolean): Float {
    val base = when {
        text.length <= 2 -> 44f
        text.length == 3 -> 38f
        text.length == 4 -> 28f
        else -> 22f
    }
    return if (roomy) base else base - 6f
}

@Composable
internal fun PointsContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val balance = input.snap.points?.balance
        val text = balance?.toString() ?: "–"
        // Im Minus färbt sich die Zahl honigfarben; sonst sagt das Widget dazu nichts (es liegt auf dem Startbildschirm, wo andere mitlesen)
        val numberColor = if (balance != null && balance < 0) c.honey else c.primary
        val unit = tPlural(R.plurals.widget_points_unit, balance?.let { kotlin.math.abs(it) } ?: 2)
        val description = if (balance == null) t(R.string.widget_points_loading_desc) else t(R.string.widget_points_desc, balance)
        val wide = size.isWide()
        val roomy = size.height.value >= 140f
        // Im Quadrat teilen sich Schwein und Zahl die Breite: das Schwein bekommt knapp die Hälfte, die Zahl den Rest
        val pigHeight = if (wide) (size.height.value - 24f).coerceIn(36f, 90f) else minOf((size.height.value - 74f).coerceIn(40f, 100f), (size.width.value - 28f) * 0.45f / 1.25f)
        val piggy = remember(dark, pigHeight) { art(context, WidgetArt.piggy(context, dark, pigHeight)) }
        WidgetRoot(c, openTarget(context, WidgetTarget.POINTS), description, padding = if (wide) 10.dp else 14.dp) {
            if (!wide) {
                val innerWidth = size.width.value - 28f
                // Die Spalte rechts hat eine feste Breite (in der Zeile mit dem dehnbaren Abstand würde sie sonst auf nichts schrumpfen)
                val numberWidth = (innerWidth - piggy.wDp - 6f).coerceAtLeast(40f)
                val number = remember(text, numberColor, numberWidth, roomy) { numberArt(context, text, pointsNumberSize(text, roomy), numberColor, numberWidth) }
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    GText(t(R.string.widget_name_points).uppercase(), c.sub, 12f, bold = true)
                    Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.Bottom) {
                        ArtImage(piggy, null)
                        Spacer(GlanceModifier.defaultWeight())
                        Column(horizontalAlignment = Alignment.End, modifier = GlanceModifier.width(numberWidth.dp)) {
                            ArtImage(number, null)
                            GText(unit, c.sub, 12.5f, bold = true, align = TextAlign.End, modifier = GlanceModifier.fillMaxWidth())
                        }
                    }
                    StaleNote(input, c)
                }
            } else {
                val number = remember(text, numberColor) { numberArt(context, text, pointsNumberSize(text, true) - 6f, numberColor, 160f) }
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(piggy, null)
                    Spacer(GlanceModifier.width(14.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            ArtImage(number, null)
                            Spacer(GlanceModifier.width(6.dp))
                            GText(unit, c.text, 15f, bold = true)
                        }
                        StaleNote(input, c)
                    }
                }
            }
        }
    }
}
