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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Der Zettel mit der Frage des Tages (Entwurf „Widgets“). Die Antworten zeigt das Widget nie; Antippen öffnet die Frage. */
class QuestionWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { QuestionContent(input, currentState<Preferences>().toSettings()) }
    }
}

@Composable
internal fun QuestionContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val ui = dailyUi(input.snap.daily, input.today, settings.showQuestion)
        val partner = input.partnerOrDefault()
        val wide = size.isWide()
        val wDp = size.width.value
        val shown = ui.text ?: t(if (ui.state == DailyState.OPEN) R.string.widget_q_new else R.string.widget_q_ours)
        val stateText = when (ui.state) {
            DailyState.OPEN -> t(R.string.widget_q_answer)
            DailyState.WAITING -> t(R.string.widget_q_waiting, partner)
            DailyState.PARTNER -> t(R.string.widget_q_partner_done, partner)
            DailyState.BOTH -> t(R.string.widget_q_both)
        }
        val caption = t(R.string.widget_name_daily)
        val text = remember(shown, wide, wDp) {
            if (wide) handArt(context, shown, 28f, PaperText, wDp - 36f - 30f, 3, 28f) else handArt(context, shown, 22f, PaperText, wDp - 28f, 4, 23f)
        }
        val mine = ui.state == DailyState.WAITING || ui.state == DailyState.BOTH
        val theirs = ui.state == DailyState.PARTNER || ui.state == DailyState.BOTH
        val myInitial = input.myName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val partnerInitial = partner.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        WidgetRoot(c, openTarget(context, WidgetTarget.DAILY), "$caption: ${ui.text ?: shown}. $stateText", background = c.paper, padding = if (wide) 18.dp else 14.dp) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundBox(c.rose, 6, GlanceModifier.size(12.dp))
                    Spacer(GlanceModifier.width(7.dp))
                    GText(caption.uppercase(), c.paperInk, 11.5f, bold = true)
                }
                Spacer(GlanceModifier.height(if (wide) 12.dp else 8.dp))
                ArtImage(text, null)
                Spacer(GlanceModifier.defaultWeight())
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(myInitial, mine, c.primary, c.onPrimary)
                    Spacer(GlanceModifier.width(4.dp))
                    Avatar(partnerInitial, theirs, c.honey, Color(0xFF251B3A))
                    Spacer(GlanceModifier.width(8.dp))
                    if (wide) {
                        Spacer(GlanceModifier.defaultWeight())
                        when (ui.state) {
                            DailyState.OPEN -> Pill(stateText, c.primary, c.onPrimary)
                            DailyState.PARTNER -> Pill(t(R.string.widget_q_answer_now), c.primary, c.onPrimary)
                            DailyState.BOTH -> Pill("✓  $stateText", c.sage, Color.White)
                            DailyState.WAITING -> GText(stateText, c.paperInk, 13.5f, bold = true)
                        }
                    } else {
                        if (ui.state == DailyState.OPEN) {
                            Spacer(GlanceModifier.defaultWeight())
                            GText("›", PaperText, 24f, bold = true)
                        } else {
                            GText(stateText, c.paperInk, 12f, bold = true, maxLines = 2, modifier = GlanceModifier.defaultWeight())
                        }
                    }
                }
            }
        }
    }
}

/** Kreis mit Anfangsbuchstaben; hat die Person schon geantwortet, steht ein Häkchen darin und die Farbe ist voll, sonst blass. */
@Composable
private fun Avatar(initial: String, done: Boolean, color: Color, onColor: Color) {
    RoundBox(if (done) color else color.copy(alpha = 0.55f), 13, GlanceModifier.size(26.dp), Alignment.Center) {
        GText(if (done) "✓" else initial, onColor, 12f, bold = true, align = TextAlign.Center)
    }
}

@Composable
private fun Pill(label: String, background: Color, onBackground: Color) {
    val context = LocalContext.current
    val pill = remember(label, background, onBackground) { art(context, WidgetArt.pill(context, label, background, onBackground)) }
    ArtImage(pill, label)
}
