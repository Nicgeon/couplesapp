package de.nicgeon.couplesapp.account

import android.appwidget.AppWidgetManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FilledTonalButton
import de.nicgeon.couplesapp.core.ui.tonalButtonColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetPreview
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.loadWidgetInput
import de.nicgeon.couplesapp.widget.previewInput
import kotlinx.coroutines.launch

/**
 * Konto > Widgets (Entwurf „Konto – Widgets-Seite“): alle Widgets mit Vorschau und Größen; „Hinzufügen“ bittet Android, das Widget auf dem
 * Startbildschirm abzulegen (der Startbildschirm fragt nach dem Platz). Kann er das nicht, steht ein Hinweis, wie es von Hand geht.
 */
@Composable
internal fun WidgetsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val input: WidgetInput? by produceState<WidgetInput?>(null) { value = previewInput(loadWidgetInput(context)) }
    SettingsPage(t(R.string.account_widgets), onBack) {
        Text(t(R.string.widget_page_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WidgetKind.entries.forEach { kind ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Die Vorschau hat nach dem Verkleinern etwa 100 dp Breite
                    val scale = (96f / kind.previewWidth).coerceAtMost(0.5f)
                    Box(
                        Modifier.width(108.dp).clip(RoundedCornerShape(16.dp)).background(CouplesTheme.extras.wall).padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        input?.let { WidgetPreview(kind, it, WidgetSettings(), scale = scale) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(kind.label, style = MaterialTheme.typography.titleMedium)
                        Text(kind.sizes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton(
                            colors = tonalButtonColors(),
                            onClick = { scope.launch { pinWidget(context, kind.receiver, kind.widget()) } },
                            modifier = Modifier.padding(top = 6.dp).heightIn(min = 48.dp).semantics { contentDescription = t(R.string.widget_add_a11y, kind.label) }
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(t(R.string.widget_add), modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Bittet den Startbildschirm, das Widget abzulegen. Ohne Unterstützung (ältere oder fremde Startbildschirme) erklärt ein Hinweis den Weg von Hand. */
internal suspend fun <T : GlanceAppWidgetReceiver> pinWidget(context: android.content.Context, receiver: Class<T>, preview: GlanceAppWidget) {
    if (!AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported) {
        Toast.makeText(context, t(R.string.widget_pin_unsupported), Toast.LENGTH_LONG).show()
        return
    }
    val requested = runCatching { GlanceAppWidgetManager(context).requestPinGlanceAppWidget(receiver, preview = preview) }.getOrDefault(false)
    if (!requested) Toast.makeText(context, t(R.string.widget_pin_failed), Toast.LENGTH_LONG).show()
}
