package de.nicgeon.couplesapp.touch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.HugState
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun rose(dark: Boolean) = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
private fun honey(dark: Boolean) = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
private fun sage(dark: Boolean) = if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)

// ----------------------------------------------------------------------------------------------------------------------------
// Zeichnungen (gleiche Formen wie im Entwurf „Berührung senden“)
// ----------------------------------------------------------------------------------------------------------------------------
private fun heartPath(cx: Float, cy: Float, k: Float) = Path().apply {
    moveTo(cx, cy + 5f * k)
    cubicTo(cx - 8f * k, cy - 1f * k, cx - 4f * k, cy - 7f * k, cx, cy - 3f * k)
    cubicTo(cx + 4f * k, cy - 7f * k, cx + 8f * k, cy - 1f * k, cx, cy + 5f * k)
    close()
}

/** Kussmund in einer 60 x 42 Zeichenfläche. */
private fun DrawScope.drawLips(color: Color, scale: Float) {
    withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
        drawPath(Path().apply {
            moveTo(4f, 22f); cubicTo(12f, 8f, 22f, 6f, 30f, 14f); cubicTo(38f, 6f, 48f, 8f, 56f, 22f)
            cubicTo(48f, 36f, 38f, 38f, 30f, 38f); cubicTo(22f, 38f, 12f, 36f, 4f, 22f); close()
        }, color)
        drawPath(Path().apply { moveTo(6f, 22f); cubicTo(20f, 18f, 40f, 18f, 54f, 22f) }, Color.White.copy(alpha = 0.5f), style = Stroke(1.6f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(14f, 16f); cubicTo(20f, 12f, 26f, 12f, 30f, 16f) }, Color.White.copy(alpha = 0.35f), style = Stroke(1.6f, cap = StrokeCap.Round))
    }
}

/**
 * Das Symbol einer Berührung („kiss“, „hug“, „nudge“, sonst „think“), auf die ganze Zeichenfläche gestreckt: Kuss 60 x 42, Umarmung 48 x 44,
 * Anstupsen 32 x 32, Gedanke 24 x 24 (Seitenverhältnisse siehe [touchIconAspect]). Auch für die Widgets.
 */
internal fun DrawScope.drawTouchIcon(kind: String, color: Color) {
    when (kind) {
        "kiss" -> drawLips(color, size.width / 60f)
        "hug" -> {
            val k = size.width / 48f
            withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                drawPath(heartPath(17f, 22f, 2.4f), color.copy(alpha = 0.85f)); drawPath(heartPath(31f, 22f, 2.4f), color.copy(alpha = 0.85f))
            }
        }
        "nudge" -> {
            val k = size.width / 32f
            withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                val st = Stroke(2.4f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                drawPath(Path().apply { moveTo(12f, 27f); lineTo(12f, 15f); cubicTo(12f, 13f, 16.8f, 13f, 16.8f, 15f); lineTo(16.8f, 21f); lineTo(20.8f, 19.8f); cubicTo(23f, 19f, 25f, 20.5f, 25f, 22f); lineTo(25f, 27f) }, color, style = st)
                drawPath(Path().apply { moveTo(7f, 8f); cubicTo(8f, 6.5f, 9f, 5.3f, 10f, 4.5f); moveTo(25f, 8f); cubicTo(24f, 6.5f, 23f, 5.3f, 22f, 4.5f) }, color.copy(alpha = 0.7f), style = st)
            }
        }
        else -> {
            val k = size.width / 24f
            withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                val st = Stroke(2f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                drawPath(Path().apply { moveTo(12f, 21f); cubicTo(12f, 21f, 5f, 16.4f, 5f, 11f); cubicTo(5f, 7f, 10.5f, 5.5f, 12f, 8.6f); cubicTo(13.5f, 5.5f, 19f, 7f, 19f, 11f) }, color, style = st)
                drawPath(Path().apply { moveTo(17f, 14f); lineTo(17f, 20f); moveTo(14f, 17f); lineTo(20f, 17f) }, color, style = st)
            }
        }
    }
}

/** Höhe zu Breite der Zeichenfläche von [drawTouchIcon]. */
internal fun touchIconAspect(kind: String): Float = when (kind) { "kiss" -> 0.7f; "hug" -> 44f / 48f; else -> 1f }

@Composable
private fun LipsIcon(color: Color, widthDp: Int) {
    Canvas(Modifier.size(widthDp.dp, (widthDp * touchIconAspect("kiss")).dp)) { drawTouchIcon("kiss", color) }
}

@Composable
private fun TwoHeartsIcon(color: Color, widthDp: Int) {
    Canvas(Modifier.size(widthDp.dp, (widthDp * 0.92f).dp)) { drawTouchIcon("hug", color) }
}

@Composable
private fun NudgeIcon(color: Color, sizeDp: Int) {
    Canvas(Modifier.size(sizeDp.dp)) { drawTouchIcon("nudge", color) }
}

@Composable
private fun ThinkIcon(color: Color, sizeDp: Int) {
    Canvas(Modifier.size(sizeDp.dp)) { drawTouchIcon("think", color) }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Knopf über der Navigation
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
fun TouchFab(modifier: Modifier = Modifier) {
    val c = LocalTouchController.current ?: return
    val dark = CouplesTheme.extras.isDark
    val waiting = c.hug.state == "invited" && !c.hugOpen
    val desc = t(R.string.touch_button_desc)
    Box(modifier) {
        Surface(
            shape = CircleShape, color = rose(dark), shadowElevation = 6.dp,
            modifier = Modifier.size(56.dp).clip(CircleShape).clickable { c.sheetOpen = true }.semantics { contentDescription = desc }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(28.dp)) { val k = size.width / 24f; withTransform({ scale(k, k, pivot = Offset.Zero) }) { drawPath(heartPath(12f, 11f, 1.7f), Color.White) } }
            }
        }
        if (waiting) Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(honey(dark)).padding(2.dp).background(Color.White, CircleShape))
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Alle Overlays an einer Stelle (liegen über dem ganzen Start-Bildschirm samt Navigation)
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
fun TouchOverlays(controller: TouchController, viewModel: AppViewModel, token: String, partnerName: String) {
    val context = LocalContext.current
    val dark = CouplesTheme.extras.isDark

    // Vibration beim Eintreffen
    LaunchedEffect(controller.kiss?.id) { if (controller.kiss != null) Haptics.kiss(context) }
    LaunchedEffect(controller.banner?.id) {
        val b = controller.banner ?: return@LaunchedEffect
        if (b.kind == "nudge") Haptics.nudge(context) else Haptics.think(context)
        delay(6000)
        if (controller.banner?.id == b.id) controller.banner = null
    }
    LaunchedEffect(controller.sentNote) { if (controller.sentNote != null) { delay(2200); controller.sentNote = null } }
    // Der Partner lädt ein oder fängt an zu halten: deutlich spürbar, nicht nur ein Bild
    LaunchedEffect(controller.attention) { if (controller.attention > 0L && de.nicgeon.couplesapp.notify.AppForeground.visible) Haptics.call(context) }
    // Eine Umarmungs-Meldung in der Leiste ist überholt, sobald die App offen ist
    // (Nur bei sichtbarer App oder wenn die Umarmung vorbei ist: Im Hintergrund läuft die Oberfläche weiter, und die live eintreffende Einladung
    // würde sonst die gerade gezeigte Meldung gleich wieder wegräumen.)
    LaunchedEffect(controller.hug.state) {
        if (de.nicgeon.couplesapp.notify.AppForeground.visible || controller.hug.state == "done") de.nicgeon.couplesapp.push.PushHandler.cancelHug(context)
    }
    // Tippen auf „Mitmachen“ in der Meldung: Umarmung öffnen, sobald feststeht, dass die Einladung noch offen ist
    LaunchedEffect(viewModel.pendingHugOpen, controller.synced, controller.hug.state) {
        if (!viewModel.pendingHugOpen || !controller.synced) return@LaunchedEffect
        viewModel.consumeHugOpenRequest()
        if (controller.hug.state in setOf("invited", "holding", "both")) controller.hugOpen = true
    }

    if (controller.sheetOpen) TouchSheet(controller, viewModel, token, partnerName)
    controller.banner?.let { b -> TouchBanner(b.kind, partnerName, onBack = { controller.banner = null; send(viewModel, token, controller, b.kind) }, onClose = { controller.banner = null }) }
    controller.kiss?.let { KissOverlay(partnerName, onBack = { controller.kiss = null; send(viewModel, token, controller, "kiss") }, onClose = { controller.kiss = null }) }
    if (controller.hugOpen) HugScreen(controller, partnerName)
    controller.sentNote?.let { note ->
        Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 96.dp), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp) {
                Text(note, color = MaterialTheme.colorScheme.inverseOnSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }
    }
}

private fun send(viewModel: AppViewModel, token: String, controller: TouchController, kind: String, onError: (String) -> Unit = {}) {
    viewModel.viewModelScope.launch {
        viewModel.apiClient.sendTouch(token, kind)
            .onSuccess { r ->
                if (kind == "hug") { r.hug?.let { controller.applyHug(it) }; controller.hugOpen = true }
                else controller.sentNote = when (kind) { "kiss" -> t(R.string.touch_sent_kiss); "nudge" -> t(R.string.touch_sent_nudge); else -> t(R.string.touch_sent_think) }
            }
            .onFailure { onError(it.userMessage()) }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Auswahl
// ----------------------------------------------------------------------------------------------------------------------------
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TouchSheet(c: TouchController, viewModel: AppViewModel, token: String, partnerName: String) {
    val dark = CouplesTheme.extras.isDark
    var error by remember { mutableStateOf("") }
    // Voll ausfahren statt nur halbhoch (sonst ist die vierte Zeile abgeschnitten); der Inhalt scrollt, wenn der Platz nicht reicht (kleines Telefon, große Schrift)
    ModalBottomSheet(onDismissRequest = { c.sheetOpen = false }, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(t(R.string.touch_sheet_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(t(R.string.touch_sheet_sub, partnerName), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (c.hug.state == "invited") {
                Surface(shape = RoundedCornerShape(22.dp), color = honey(dark).copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { c.sheetOpen = false; c.hugOpen = true }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TwoHeartsIcon(honey(dark), 30)
                        Column(Modifier.weight(1f)) {
                            // Wartet der Partner wirklich (Bildschirm offen), oder ist die Einladung nur noch offen und er ist längst weg?
                            if (c.hug.partnerHere) {
                                Text(t(R.string.hug_waiting_title), fontWeight = FontWeight.ExtraBold)
                                Text(t(R.string.hug_waiting_sub_here, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                val left = ((c.hug.expiresInSec + 59) / 60).toInt().coerceAtLeast(1)
                                val ago = ((1800 - c.hug.expiresInSec) / 60).toInt().coerceAtLeast(0)
                                Text(t(R.string.hug_open_title), fontWeight = FontWeight.ExtraBold)
                                Text(t(R.string.hug_open_sub, partnerName, ago, left), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(t(R.string.hug_join), color = honey(dark), fontWeight = FontWeight.Bold)
                    }
                }
            }
            @Composable fun option(icon: @Composable () -> Unit, tint: Color, title: String, desc: String, kind: String, onClick: (() -> Unit)? = null) {
                Surface(
                    shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable {
                        error = ""
                        if (onClick != null) onClick() else send(viewModel, token, c, kind) { error = it }
                        c.sheetOpen = false
                    }
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { icon() }
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            option({ LipsIcon(rose(dark), 32) }, rose(dark), t(R.string.touch_kiss_title), t(R.string.touch_kiss_desc, partnerName), "kiss")
            option({ TwoHeartsIcon(honey(dark), 30) }, honey(dark), t(R.string.touch_hug_title), t(R.string.touch_hug_desc, partnerName), "hug")
            option({ NudgeIcon(sage(dark), 30) }, sage(dark), t(R.string.touch_nudge_title), t(R.string.touch_nudge_desc), "nudge")
            option({ ThinkIcon(MaterialTheme.colorScheme.primary, 28) }, MaterialTheme.colorScheme.primary, t(R.string.touch_think_title), t(R.string.touch_think_desc), "think")
            // Keine Berührung, aber derselbe schnelle Weg zur anderen Person: eine gute Nachricht teilen (Roadmap Punkt 25)
            option(
                { Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = honey(dark), modifier = Modifier.size(30.dp)) }, honey(dark),
                t(R.string.goodnews_compose_title), t(R.string.goodnews_touch_desc, partnerName), "goodnews"
            ) { viewModel.goodNewsCompose = de.nicgeon.couplesapp.goodnews.GoodNewsDraft() }
            // Ruhig darunter, keine Berührung: wenn es gerade knirscht (Auszeit, versöhnen, sanft anfangen; Roadmap Punkt 26)
            androidx.compose.material3.TextButton(
                onClick = { c.sheetOpen = false; viewModel.requestTarget(de.nicgeon.couplesapp.widget.WidgetTarget.QUARREL) },
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.Handshake, contentDescription = null, modifier = Modifier.size(20.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                Text(t(R.string.quarrel_touch_link))
            }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Anstupsen und Gedanke: Hinweis oben
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
private fun TouchBanner(kind: String, partnerName: String, onBack: () -> Unit, onClose: () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    val nudge = kind == "nudge"
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.TopCenter) {
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().clickable(onClick = onClose)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background((if (nudge) sage(dark) else MaterialTheme.colorScheme.primary).copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    if (nudge) NudgeIcon(sage(dark), 32) else ThinkIcon(MaterialTheme.colorScheme.primary, 30)
                }
                Column(Modifier.weight(1f)) {
                    Text(if (nudge) t(R.string.touch_got_nudge, partnerName) else t(R.string.touch_got_think, partnerName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(if (nudge) t(R.string.touch_now) else t(R.string.touch_think_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = CircleShape, color = rose(dark).copy(alpha = 0.16f), modifier = Modifier.clip(CircleShape).clickable(onClick = onBack)) {
                    Text(t(R.string.touch_back), color = rose(dark), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Kuss
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
private fun KissOverlay(partnerName: String, onBack: () -> Unit, onClose: () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    val reduce = LocalCouplesUi.current.reduceMotion
    BackHandler(onBack = onClose)
    val t0 = if (reduce) null else rememberInfiniteTransition(label = "kiss").animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "kissHearts")
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)).pointerInput(Unit) { detectTapGestures { } }) {
        // aufsteigende Herzen
        val seeds = remember { listOf(0.08f to 0f, 0.82f to 0.3f, 0.22f to 0.55f, 0.68f to 0.8f, 0.45f to 0.15f, 0.9f to 0.65f, 0.12f to 0.4f, 0.55f to 0.9f, 0.33f to 0.7f) }
        Canvas(Modifier.fillMaxSize()) {
            seeds.forEachIndexed { i, (x, phase) ->
                val p = if (t0 == null) phase else (t0.value + phase) % 1f
                val y = size.height * (0.85f - 0.7f * p)
                val a = if (t0 == null) 0.55f else (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0f, 1f) * 0.7f
                val k = (1.4f + (i % 3) * 0.5f) * size.width / 390f
                withTransform({ translate(size.width * x, y); rotate(((i % 5) - 2) * 9f, Offset.Zero) }) { drawPath(heartPath(0f, 0f, k * 1.6f), rose(dark).copy(alpha = a)) }
            }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.size(190.dp, 133.dp).rotate(-8f)) { drawLips(rose(dark), size.width / 60f) }
            Spacer(Modifier.height(26.dp))
            Text(t(R.string.touch_got_kiss, partnerName), color = Color.White, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(t(R.string.touch_now), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.weight(1.3f))
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = rose(dark), contentColor = Color.White), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                LipsIcon(Color.White, 26); Spacer(Modifier.width(10.dp)); Text(t(R.string.touch_kiss_back), fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onClose, modifier = Modifier.padding(top = 6.dp)) { Text(t(R.string.touch_close), color = Color.White) }
        }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Umarmung
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
internal fun HugScreen(c: TouchController, partnerName: String) {
    val context = LocalContext.current
    val dark = CouplesTheme.extras.isDark
    val reduce = LocalCouplesUi.current.reduceMotion
    val hug = c.hug
    val done = hug.state == "done"
    val both = hug.state == "both"
    var pressing by remember { mutableStateOf(false) }
    val closeAndRelease = { if (pressing) c.sendHold(false); pressing = false; c.hugOpen = false; if (done) c.applyHug(HugState()) }
    BackHandler(onBack = closeAndRelease)

    // Herzschlag der Finger: jede Sekunde „ich halte“, beim Loslassen „release“
    LaunchedEffect(pressing, done) {
        if (!pressing || done) return@LaunchedEffect
        try { while (true) { c.sendHold(true); delay(1000) } } finally { c.sendHold(false) }
    }
    // Solange der Bildschirm offen ist, sieht der Partner, dass man da ist (auch ohne zu halten)
    // (Nur wenn die App wirklich sichtbar ist: Im Hintergrund läuft die Oberfläche weiter, aber niemand schaut hin.)
    LaunchedEffect(Unit) { while (true) { if (de.nicgeon.couplesapp.notify.AppForeground.visible) c.sendHere(); delay(4000) } }
    // Gemeinsames Vibrationsmuster, solange beide halten; zum Schluss ein kräftiger Abschluss
    LaunchedEffect(both) { if (both) Haptics.heartbeat(context) else Haptics.cancel(context) }
    LaunchedEffect(done) { if (done) { Haptics.cancel(context); Haptics.done(context) } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Haptics.cancel(context) } }

    val progress by animateFloatAsState(
        when { done -> 1f; both -> ((hug.bothMs + 1000f) / 3000f).coerceAtMost(1f); hug.state == "holding" -> 0.38f; else -> 0f },
        tween(if (both) 1000 else 300, easing = LinearEasing), label = "hugProgress"
    )
    val pulse = if (both && !reduce) rememberInfiniteTransition(label = "hugPulse").animateFloat(0f, 1f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "hugPulse").value else 0f

    val (title, sub) = when (hug.state) {
        "invited" ->
            if (hug.partnerHere) t(R.string.hug_invited_title, partnerName) to t(R.string.hug_invited_sub)
            else t(R.string.hug_away_title, partnerName) to t(R.string.hug_away_sub, partnerName)
        "holding" -> t(R.string.hug_hold_title) to t(R.string.hug_hold_sub, partnerName)
        "both" -> t(R.string.hug_both_title) to t(R.string.hug_both_sub)
        "done" -> t(R.string.hug_done_title) to t(R.string.hug_done_sub)
        else -> t(R.string.hug_sent_title) to t(R.string.hug_sent_sub, partnerName)
    }
    val col = honey(dark)
    val ringTrack = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(64.dp))
            Text(title, fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.weight(1f))
            val circleDesc = t(R.string.hug_circle_desc)
            Box(
                Modifier.size(240.dp).semantics { contentDescription = circleDesc }.pointerInput(done) {
                    if (!done) detectTapGestures(onPress = { pressing = true; tryAwaitRelease(); pressing = false })
                },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(240.dp)) {
                    val k = size.width / 220f
                    withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                        if (both || done) {
                            drawCircle(col.copy(alpha = 0.16f + 0.10f * pulse), 108f + 4f * pulse, Offset(110f, 110f))
                            drawCircle(col.copy(alpha = 0.18f), 96f, Offset(110f, 110f))
                        }
                        drawCircle(surface, 84f, Offset(110f, 110f))
                        drawCircle(ringTrack, 84f, Offset(110f, 110f), style = Stroke(10f))
                        drawArc(col, -90f, 360f * progress, false, Offset(26f, 26f), Size(168f, 168f), style = Stroke(10f, cap = StrokeCap.Round))
                        val beat = 1f + 0.06f * pulse + (if (pressing) 0.04f else 0f)
                        withTransform({ scale(beat, beat, pivot = Offset(110f, 108f)) }) {
                            drawPath(heartPath(86f, 108f, 5.2f), col.copy(alpha = 0.9f)); drawPath(heartPath(134f, 108f, 5.2f), col.copy(alpha = 0.9f))
                        }
                    }
                }
            }
            if (hug.state == "holding" || both) {
                Surface(shape = CircleShape, color = (if (both) rose(dark) else col).copy(alpha = 0.16f), modifier = Modifier.padding(top = 14.dp)) {
                    Text(if (both) t(R.string.hug_both_hold) else t(R.string.hug_you_hold), color = if (both) rose(dark) else col, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            if (done) {
                Button(onClick = closeAndRelease, colors = ButtonDefaults.buttonColors(containerColor = col, contentColor = Color(0xFF4A2C06)), modifier = Modifier.fillMaxWidth().height(54.dp)) { Text(t(R.string.hug_finish), fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(onClick = closeAndRelease, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Text(if (hug.state == "holding") t(R.string.hug_wait, partnerName) else t(R.string.hug_later), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
