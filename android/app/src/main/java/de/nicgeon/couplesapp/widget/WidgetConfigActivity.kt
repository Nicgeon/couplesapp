package de.nicgeon.couplesapp.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.SwitchRow
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.session.UiPrefs
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.countdown.displayTitle
import de.nicgeon.couplesapp.countdown.relativeDays
import de.nicgeon.couplesapp.touch.drawTouchIcon
import de.nicgeon.couplesapp.touch.touchIconAspect
import kotlinx.coroutines.launch

/**
 * Einrichten eines Widgets (Entwurf „Widget einrichten“): Vorschau, Darstellung (Automatisch, Hell, Dunkel) und je nach Widget die Tasten, der
 * Countdown oder ob die Frage zu sehen ist. Der Startbildschirm ruft sie beim Anlegen und über „Neu einrichten“ am Widget auf.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private class Loaded(val settings: WidgetSettings, val input: WidgetInput, val ui: UiPrefs)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Zurück oder Schließen ohne „Fertig“: das neue Widget wird nicht angelegt
        setResult(RESULT_CANCELED)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val kind = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className?.let { WidgetKind.fromProvider(it) }
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || kind == null) {
            finish()
            return
        }
        setContent {
            val loaded by produceState<Loaded?>(null) {
                val app = applicationContext
                val prefs = runCatching { kind.widget().getAppWidgetState<Preferences>(app, GlanceAppWidgetManager(app).getGlanceIdBy(appWidgetId)) }.getOrNull()
                value = Loaded(prefs?.toSettings() ?: WidgetSettings(), previewInput(loadWidgetInput(app)), SessionStore(app).load().ui)
            }
            val ui = loaded?.ui ?: UiPrefs()
            val dark = when (ui.themeMode) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            CouplesTheme(darkTheme = dark) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    loaded?.let { l ->
                        ConfigScreen(kind, l.input, l.settings, onClose = { finish() }, onDone = { settings -> save(appWidgetId, kind, settings) })
                    }
                }
            }
        }
    }

    private fun save(appWidgetId: Int, kind: WidgetKind, settings: WidgetSettings) {
        lifecycleScope.launch {
            val app = applicationContext
            val glanceId = GlanceAppWidgetManager(app).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(app, glanceId) { prefs ->
                prefs[WidgetKeys.THEME] = settings.theme
                prefs[WidgetKeys.TOUCH_KEYS] = settings.touchKeys.joinToString(",")
                prefs[WidgetKeys.COUNTDOWN] = settings.countdown
                prefs[WidgetKeys.SHOW_QUESTION] = settings.showQuestion
            }
            kind.widget().update(app, glanceId)
            WidgetRefresh.ensureScheduled(app)
            WidgetRefresh.request(app, delaySeconds = 0)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfigScreen(kind: WidgetKind, input: WidgetInput, initial: WidgetSettings, onClose: () -> Unit, onDone: (WidgetSettings) -> Unit) {
    var settings by remember { mutableStateOf(initial) }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, contentDescription = t(R.string.touch_close)) }
                Text(t(R.string.widget_cfg_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(end = 48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            // Vorschau auf der Wandfarbe, verkleinert, wenn das Widget breiter ist als der Bildschirm
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(26.dp)).background(CouplesTheme.extras.wall).padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
                val scale = ((maxWidth.value - 24f) / kind.previewWidth).coerceAtMost(1f)
                WidgetPreview(kind, input, settings, scale = scale)
            }
            Text(
                t(R.string.widget_cfg_preview, kind.label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            SectionLabel(t(R.string.widget_cfg_look))
            val looks = listOf(WIDGET_THEME_AUTO to t(R.string.widget_cfg_look_auto), WIDGET_THEME_LIGHT to t(R.string.account_hell), WIDGET_THEME_DARK to t(R.string.account_dunkel))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                looks.forEachIndexed { index, (id, label) ->
                    SegmentedButton(
                        selected = settings.theme == id, onClick = { settings = settings.copy(theme = id) },
                        shape = SegmentedButtonDefaults.itemShape(index, looks.size), modifier = Modifier.height(48.dp),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer, activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.primary
                        )
                    ) { Text(label, maxLines = 1) }
                }
            }
            Text(t(R.string.widget_cfg_look_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 8.dp))

            when (kind) {
                WidgetKind.TOUCH -> TouchKeysSection(settings.touchKeys) { settings = settings.copy(touchKeys = it) }
                WidgetKind.COUNTDOWN -> CountdownSection(input, settings.countdown) { settings = settings.copy(countdown = it) }
                WidgetKind.QUESTION -> {
                    SectionLabel(t(R.string.widget_cfg_content))
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            SwitchRow(t(R.string.widget_cfg_show_q), t(R.string.widget_cfg_show_q_hint), settings.showQuestion) { settings = settings.copy(showQuestion = it) }
                        }
                    }
                }
                else -> {}
            }
        }
        Button(
            onClick = { onDone(settings) },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp).height(54.dp),
            shape = CircleShape
        ) { Text(t(R.string.widget_cfg_done), fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp))
}

/** Bis zu drei Tasten; die Zahl zeigt die Reihenfolge im Widget. Die vierte ist erst wählbar, wenn eine abgewählt ist; mindestens eine bleibt. */
@Composable
private fun TouchKeysSection(selected: List<String>, onChange: (List<String>) -> Unit) {
    SectionLabel(t(R.string.widget_cfg_keys))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WIDGET_TOUCH_ALL.forEach { kind ->
            val position = selected.indexOf(kind)
            val on = position >= 0
            val colors = widgetColors(CouplesTheme.extras.isDark)
            val tint = colors.touchColor(kind)
            Surface(
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).toggleable(
                    value = on, role = Role.Checkbox,
                    onValueChange = { checked ->
                        onChange(
                            when {
                                checked && selected.size < WIDGET_TOUCH_MAX -> selected + kind
                                !checked && selected.size > 1 -> selected - kind
                                else -> selected
                            }
                        )
                    }
                )
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(colors.touchSoft(kind)), contentAlignment = Alignment.Center) {
                        val aspect = touchIconAspect(kind)
                        Canvas(Modifier.size(26.dp, (26 * aspect).dp)) { drawTouchIcon(kind, tint) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(touchTitle(kind), style = MaterialTheme.typography.titleSmall)
                        Text(
                            t(if (kind == "hug") R.string.widget_cfg_key_app else R.string.widget_cfg_key_direct),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (on) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                            Text("${position + 1}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Box(Modifier.size(26.dp).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    }
                }
            }
        }
    }
}

/** „Der nächste“ (wechselt von allein) oder ein bestimmter bevorstehender Termin. */
@Composable
private fun CountdownSection(input: WidgetInput, choice: String, onChange: (String) -> Unit) {
    SectionLabel(t(R.string.widget_cfg_cd))
    val upcoming = remember(input) { pickCountdown(input.snap.countdowns, WIDGET_COUNTDOWN_NEXT, input.today, t(R.string.countdown_anniversary)).all.filter { !it.past } }
    // Ein verschwundener Termin gilt als „der nächste“
    val effective = if (choice == WIDGET_COUNTDOWN_NEXT || upcoming.none { it.id == choice }) WIDGET_COUNTDOWN_NEXT else choice
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioRow(t(R.string.widget_cfg_cd_next), t(R.string.widget_cfg_cd_next_hint), effective == WIDGET_COUNTDOWN_NEXT) { onChange(WIDGET_COUNTDOWN_NEXT) }
        upcoming.forEach { view -> RadioRow(view.displayTitle(), relativeDays(view.days), effective == view.id) { onChange(view.id) } }
        if (upcoming.size <= 1) Text(t(R.string.widget_cfg_cd_more), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
    }
}

@Composable
private fun RadioRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium, color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            androidx.compose.material3.RadioButton(selected = selected, onClick = null)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
