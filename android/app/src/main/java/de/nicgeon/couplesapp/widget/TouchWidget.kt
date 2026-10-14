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
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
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
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.session.TokenRefresher
import de.nicgeon.couplesapp.touch.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Schnelltasten für Berührungen (Entwurf „Widgets“): Kuss, Anstupsen und „Ich denk an dich“ gehen mit einem Tipp direkt an den Partner,
 * die Umarmung öffnet die App (dafür braucht es euch beide). Die Bestätigung steht kurz und ruhig auf der Taste, nichts blinkt.
 */
class TouchWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent {
            val prefs = currentState<Preferences>()
            TouchContent(input, prefs.toSettings(), touchFeedback(prefs, System.currentTimeMillis()))
        }
    }
}

private val KIND_KEY = ActionParameters.Key<String>("kind")

internal fun touchTitle(kind: String): String = when (kind) {
    "kiss" -> t(R.string.touch_kiss_title)
    "nudge" -> t(R.string.touch_nudge_title)
    "hug" -> t(R.string.touch_hug_title)
    else -> t(R.string.touch_think_title)
}

private fun touchShort(kind: String): String = if (kind == "think") t(R.string.widget_touch_think_short) else touchTitle(kind)

private fun touchSentLabel(kind: String): String = if (kind == "nudge") t(R.string.touch_sent_nudge) else t(R.string.widget_touch_sent)

@Composable
internal fun TouchContent(input: WidgetInput, settings: WidgetSettings, feedback: Pair<String, Boolean>?) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val big = size.height >= 130.dp
        val narrow = !size.isWide()
        val keys = settings.touchKeys.let { if (narrow) it.take(2) else it }
        val partner = input.partnerOrDefault()
        val subText = when {
            feedback == null -> t(R.string.widget_touch_sub)
            !feedback.second -> t(R.string.widget_touch_error)
            feedback.first == "kiss" -> t(R.string.touch_sent_kiss)
            feedback.first == "nudge" -> t(R.string.touch_sent_nudge)
            else -> t(R.string.touch_sent_think)
        }
        WidgetRoot(c, null, null, padding = if (big) 16.dp else 10.dp) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                if (big) {
                    val title = remember(partner, c.text) { numberArt(context, t(R.string.widget_touch_title, partner), 18f, c.text, 200f) }
                    Row(modifier = GlanceModifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtImage(title, null)
                        Spacer(GlanceModifier.defaultWeight())
                        GText(subText, if (feedback?.second == false) c.honey else if (feedback != null) c.sage else c.sub, 13f, bold = true, align = TextAlign.End, maxLines = 1)
                    }
                    Spacer(GlanceModifier.height(12.dp))
                }
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    keys.forEachIndexed { i, kind ->
                        if (i > 0) Spacer(GlanceModifier.width(if (big) 9.dp else 8.dp))
                        TouchButton(c, kind, if (narrow) touchShort(kind) else touchTitle(kind), feedback, big, partner, GlanceModifier.defaultWeight().fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun TouchButton(c: WidgetColors, kind: String, label: String, feedback: Pair<String, Boolean>?, big: Boolean, partner: String, modifier: GlanceModifier) {
    val context = LocalContext.current
    val done = feedback?.first == kind
    val ok = feedback?.second ?: true
    val background = when { done && ok -> c.sage; done -> c.honey; else -> c.touchSoft(kind) }
    val iconColor = if (done) Color.White else c.touchColor(kind)
    val textColor = if (done) Color.White else c.text
    val action: Action = if (kind == "hug") openTarget(context, WidgetTarget.TOUCH) else actionRunCallback<SendTouchAction>(actionParametersOf(KIND_KEY to kind))
    val shown = when { done && ok -> touchSentLabel(kind); done -> t(R.string.widget_touch_error); else -> label }
    val icon = remember(kind, iconColor, big, done) { if (done) null else art(context, WidgetArt.touchIcon(context, kind, iconColor, if (big) 30f else 26f)) }
    val description = if (kind == "hug") t(R.string.touch_hug_desc, partner) else t(R.string.widget_touch_a11y, touchTitle(kind), partner)
    RoundBox(
        background, if (big) 22 else 18,
        modifier.clickable(action).semantics { contentDescription = description }, Alignment.Center
    ) {
        Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) ArtImage(icon, null) else GText("✓", Color.White, if (big) 26f else 22f, bold = true, align = TextAlign.Center)
            Spacer(GlanceModifier.height(if (big) 7.dp else 3.dp))
            GText(shown, textColor, if (big) 13.5f else 11.5f, bold = true, align = TextAlign.Center)
        }
    }
}

/**
 * Sendet die Berührung des angetippten Knopfs. Das Ergebnis steht als Rückmeldung im Zustand des Widgets; nach ein paar Sekunden zeichnet es sich
 * in der Grundstellung neu (zur Sicherheit auch über einen Hintergrundjob, falls der Prozess vorher endet).
 */
class SendTouchAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val kind = parameters[KIND_KEY]?.takeIf { it in listOf("kiss", "nudge", "think") } ?: return
        val app = context.applicationContext
        val started = System.currentTimeMillis()
        val session = SessionStore(app).load()
        val token = session.token
        // Ein Empfänger darf nur etwa zehn Sekunden arbeiten: lieber „nicht gesendet“ zeigen, als vom System beendet zu werden
        val ok = token != null && withTimeoutOrNull(SEND_BUDGET_MS) {
            val api = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL, refresher = { failed -> TokenRefresher.refresh(app, failed) })
            try { api.sendTouch(token, kind).isSuccess } finally { api.close() }
        } == true
        if (ok) when (kind) { "kiss" -> Haptics.kiss(app); "nudge" -> Haptics.nudge(app); else -> Haptics.think(app) }
        updateAppWidgetState(app, glanceId) {
            it[WidgetKeys.SENT_KIND] = kind
            it[WidgetKeys.SENT_OK] = ok
            it[WidgetKeys.SENT_AT] = System.currentTimeMillis()
        }
        val widget = TouchWidget()
        widget.update(app, glanceId)
        // Die Rückmeldung verschwindet von selbst: bleibt Zeit, gleich hier, sonst über den Hintergrundjob
        WidgetRefresh.renderLater(app, seconds = 6)
        if (System.currentTimeMillis() - started < SEND_BUDGET_MS - 3_000L) {
            delay(WIDGET_FEEDBACK_MS + 300)
            widget.update(app, glanceId)
        }
    }

    private companion object {
        const val SEND_BUDGET_MS = 8_000L
    }
}
