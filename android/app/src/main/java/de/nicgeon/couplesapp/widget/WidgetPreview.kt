package de.nicgeon.couplesapp.widget

import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews

/**
 * Das Widget, wie es auf dem Startbildschirm aussähe, als Vorschau in der App: Dieselbe Inhaltsfunktion wie beim echten Widget wird zu Remote-Views
 * gesetzt und hier eingebettet, [scale] verkleinert sie. Antippen tut nichts (sonst würde die Vorschau Berührungen senden oder die App öffnen).
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@Composable
fun WidgetPreview(
    kind: WidgetKind, input: WidgetInput, settings: WidgetSettings, modifier: Modifier = Modifier,
    widthDp: Float = kind.previewWidth.toFloat(), heightDp: Float = kind.previewHeight.toFloat(), scale: Float = 1f
) {
    val context = LocalContext.current
    var views by remember { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(kind, input, settings, widthDp, heightDp) {
        views = runCatching {
            GlanceRemoteViews().compose(context, DpSize(widthDp.dp, heightDp.dp)) { kind.Content(input, settings) }.remoteViews
        }.getOrNull()
    }
    Box(modifier.size((widthDp * scale).dp, (heightDp * scale).dp).clipToBounds().clearAndSetSemantics { contentDescription = kind.label }) {
        AndroidView(
            factory = { ctx -> FrameLayout(ctx) },
            update = { frame ->
                frame.removeAllViews()
                views?.let { rv -> runCatching { frame.addView(rv.apply(frame.context, frame)) } }
            },
            modifier = Modifier.requiredSize(widthDp.dp, heightDp.dp).graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin.Center }
        )
        // Fängt jeden Tipp ab: die Vorschau ist nur zum Ansehen
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
    }
}
