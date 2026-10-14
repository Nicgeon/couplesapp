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
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.TextAlign
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.MoodColors
import de.nicgeon.couplesapp.mood.MOOD_OWNER_PARTNER
import de.nicgeon.couplesapp.mood.MOOD_OWNER_SELF
import de.nicgeon.couplesapp.mood.moodLabelFor
import kotlinx.coroutines.flow.first

/**
 * Die beiden Stimmungen als Lampen (Entwurf „Widgets“). Tippen auf „Du“ öffnet die App direkt in der Stimmungswahl, auf den Partner die Startseite.
 * Ein Widget für die Stimmung gab es schon; es liest jetzt wie alle anderen den gespeicherten Stand und holt nichts mehr selbst.
 */
class MoodWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { MoodContent(input, currentState<Preferences>().toSettings()) }
    }
}

/**
 * Von den Repositories nach jeder Stimmungsänderung aufgerufen: schreibt die zwischengespeicherten Stimmungen in den Stand der Widgets und
 * zeichnet sie neu, ohne Netz. Ohne Widget auf dem Startbildschirm passiert nichts.
 */
suspend fun updateMoodWidget(context: Context) {
    val app = context.applicationContext
    if (!WidgetRefresh.hasWidgets(app)) return
    val dao = AppDatabase.getInstance(app).moodDao()
    val mine = dao.observe(MOOD_OWNER_SELF).first()?.moodId
    val partner = dao.observe(MOOD_OWNER_PARTNER).first()?.moodId
    WidgetStore(app).update { if (it.loggedIn) it.copy(myMood = mine, partnerMood = partner) else it }
    updateAllWidgets(app)
}

@Composable
internal fun MoodContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val tall = size.height >= 130.dp
        val partner = input.partnerOrDefault()
        val me = t(R.string.common_du)
        val myLabel = input.snap.myMood?.let { moodLabelFor(it) } ?: t(R.string.home_noch_keine_stimmung)
        val partnerLabel = input.snap.partnerMood?.let { moodLabelFor(it) } ?: t(R.string.home_noch_keine_stimmung)
        val myAction = openTarget(context, WidgetTarget.MOOD)
        val partnerAction = openTarget(context, WidgetTarget.HOME)
        val myText = t(R.string.home_stimmung_du_fuehlst_dich_tippen, myLabel)
        val partnerText = t(R.string.home_stimmung_von, partner, partnerLabel)
        WidgetRoot(c, null, null, padding = 10.dp) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    MoodTile(c, dark, tall, size.width.value, input.snap.myMood, me, myLabel, myText, myAction, GlanceModifier.defaultWeight().fillMaxHeight())
                    Spacer(GlanceModifier.width(8.dp))
                    MoodTile(c, dark, tall, size.width.value, input.snap.partnerMood, partner, partnerLabel, partnerText, partnerAction, GlanceModifier.defaultWeight().fillMaxHeight())
                }
                StaleNote(input, c)
            }
        }
    }
}

@Composable
private fun MoodTile(
    c: WidgetColors, dark: Boolean, tall: Boolean, widthDp: Float, moodId: String?, name: String, label: String, description: String, action: Action, modifier: GlanceModifier
) {
    val context = LocalContext.current
    val tileColor = moodId?.let { MoodColors[it] }?.let { c.moodTile(it) } ?: c.track
    val clickable = modifier.clickable(action).semantics { contentDescription = description }
    val radius = if (tall) 22 else 20
    if (!tall) {
        val compact = widthDp < 200f
        val lamp = remember(moodId, dark, compact) { art(context, WidgetArt.lamp(context, moodId, dark, if (compact) 30f else 38f)) }
        RoundBox(tileColor, radius, clickable) {
            if (compact) {
                // Schmal und flach (2×1): nur die Lampe und ein Wort; der Name steht im Bildschirmleser-Text
                Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                    ArtImage(lamp, null)
                    GText(label, c.text, 11.5f, bold = true, align = TextAlign.Center)
                }
            } else {
                Row(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(lamp, null)
                    Spacer(GlanceModifier.width(10.dp))
                    Column {
                        GText(name, c.sub, 12f, bold = true)
                        GText(label, c.text, 15f, bold = true)
                    }
                }
            }
        }
    } else {
        val tileWidth = (widthDp - 28f) / 2f
        val lampWidth = if (tileWidth >= 120f) 60f else 50f
        val lamp = remember(moodId, dark, lampWidth) { art(context, WidgetArt.lamp(context, moodId, dark, lampWidth, cordDp = if (lampWidth > 55f) 36f else 34f)) }
        RoundBox(tileColor, radius, clickable) {
            Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ArtImage(lamp, null)
                Spacer(GlanceModifier.defaultWeight())
                GText(name, c.sub, 12.5f, bold = true, align = TextAlign.Center)
                GText(label, c.text, if (tileWidth >= 120f) 16f else 14.5f, bold = true, align = TextAlign.Center, maxLines = 1)
                Spacer(GlanceModifier.height(12.dp))
            }
        }
    }
}
