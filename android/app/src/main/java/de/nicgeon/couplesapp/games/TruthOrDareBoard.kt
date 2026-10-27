package de.nicgeon.couplesapp.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * Wahrheit oder Pflicht als Kartenspiel: zwei Stapel (Wahrheit blau, Pflicht orange), die gezogene Karte dreht sich um, „Erledigt“ stempelt sie ab und lässt
 * sie davonfliegen, „Überspringen“ schiebt sie zur Seite. Wer gerade nicht dran ist, sieht dasselbe mit. Die Bewegung entsteht aus dem Wechsel zwischen
 * zwei Ständen ([tdEvent]); beim ersten Laden und mit „Weniger Bewegung“ steht der neue Stand einfach da.
 */
@Composable
internal fun TruthOrDareBoard(c: GameCtx) {
    val reduce = reduceMotion()
    val view = remember(c.state) { tdView(c.state) }
    var previous by remember { mutableStateOf<TdView?>(null) }
    var stage by remember { mutableStateOf<TdStage>(TdStage.Idle) }
    // Während die Karte davonfliegt, stehen die Zähler noch auf dem alten Wert und springen erst danach (mit der aufsteigenden Marke)
    var held by remember { mutableStateOf<TdView?>(null) }
    var pops by remember { mutableStateOf(listOf<DeltaPop?>(null, null)) }
    var skipPop by remember { mutableStateOf<DeltaPop?>(null) }
    var popId by remember { mutableIntStateOf(0) }
    var pressed by remember { mutableStateOf<String?>(null) }
    val generation = remember { intArrayOf(0) }
    val angle = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val stamp = remember { Animatable(1f) }
    val ripple = remember { Animatable(0f) }

    LaunchedEffect(c.busy) { if (!c.busy) pressed = null }
    LaunchedEffect(view) {
        val before = previous
        previous = view
        pressed = null
        val event = tdEvent(before, view)
        if (event == null || reduce) return@LaunchedEffect
        val mine = ++generation[0]
        try {
            when (event) {
                is TdEvent.Drawn -> {
                    stage = TdStage.FlipOut(event.type)
                    angle.snapTo(0f)
                    angle.animateTo(90f, tween(260, easing = FastOutLinearInEasing))
                    stage = TdStage.FlipIn(event.type)
                    angle.snapTo(-90f)
                    angle.animateTo(0f, tween(460, easing = CardMotion.Flip))
                }
                is TdEvent.Finished -> {
                    held = before
                    stage = TdStage.Exit(event)
                    exit.snapTo(0f); stamp.snapTo(0f); ripple.snapTo(0f)
                    coroutineScope {
                        launch { stamp.animateTo(1f, tween(260, easing = CardMotion.Overshoot)) }
                        if (!event.skipped) launch { ripple.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
                        delay(if (event.skipped) 380 else 520)
                        held = null
                        popId++
                        if (!event.skipped) pops = pops.mapIndexed { i, p -> if (i == event.seat) DeltaPop(1, popId) else p }
                        else if (event.seat == c.seat) skipPop = DeltaPop(-1, popId)
                        exit.animateTo(1f, tween(if (event.skipped) 500 else 550, easing = CardMotion.Flip))
                    }
                }
            }
        } finally {
            // Wurde die Animation von einem neueren Stand abgelöst, räumt der neue auf, nicht dieser
            if (generation[0] == mine) { stage = TdStage.Idle; held = null }
        }
    }

    TdContent(
        c = c, view = view, shown = held ?: view, stage = stage, anim = TdAnim(angle = { angle.value }, exit = { exit.value }, stamp = { stamp.value }, ripple = { ripple.value }),
        pops = pops, skipPop = skipPop, pressed = pressed,
        onPick = { type -> pressed = type; c.send(move("type" to "choose", "pick" to type)) }
    )
}

internal sealed interface TdStage {
    data object Idle : TdStage
    /** Der gewählte Stapel dreht sich zur Kante. */
    data class FlipOut(val type: String) : TdStage
    /** Die Karte dreht sich von der Kante auf. */
    data class FlipIn(val type: String) : TdStage
    /** Die Karte ist erledigt oder übersprungen und fliegt weg. */
    data class Exit(val event: TdEvent.Finished) : TdStage
}

/** Die laufenden Werte der Bewegung, als Funktionen gelesen, damit nur die Zeichenebene neu gezeichnet wird. */
internal class TdAnim(val angle: () -> Float = { 0f }, val exit: () -> Float = { 0f }, val stamp: () -> Float = { 1f }, val ripple: () -> Float = { 0f })

private val TRUTH_TONE = LogoTone.DUSK
private val DARE_TONE = LogoTone.EMBER
private fun toneOf(type: String): LogoTone = if (type == "truth") TRUTH_TONE else DARE_TONE
@Composable private fun nameOf(type: String): String = t(if (type == "truth") R.string.games_td_truth else R.string.games_td_dare)

/** Der ganze Inhalt des Bretts ohne eigenen Zustand (für den Render-Prüfstand): [shown] liefert die Zähler, [stage] und [anim] die Bewegung. */
@Composable
internal fun TdContent(
    c: GameCtx, view: TdView, shown: TdView, stage: TdStage, anim: TdAnim, pops: List<DeltaPop?>, skipPop: DeltaPop?, pressed: String?, onPick: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val drawn = view.phase == "do" && view.cardType != null
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when {
            stage is TdStage.FlipOut -> Choose(c, view, active = c.game.isActive, onPick = onPick, chosen = stage.type, angle = anim.angle, pressed = null)
            stage is TdStage.Exit -> Leaving(stage.event, anim)
            drawn -> Card(c, view, if (stage is TdStage.FlipIn) anim.angle else { { 0f } })
            else -> Choose(c, view, active = c.game.isActive && view.phase == "choose", onPick = onPick, chosen = null, angle = { 0f }, pressed = pressed)
        }
        Counters(c, shown, pops)
        if (view.phase != "over") {
            Box(Modifier.padding(top = 12.dp), contentAlignment = Alignment.TopCenter) {
                Pips(shown.skips.getOrElse(c.seat) { 0 }, shown.maxSkips, LogoTone.EMBER, t(R.string.games_td_skips_used))
                skipPop?.let { SinkChip(it, t(R.string.games_td_minus_left), Modifier.align(Alignment.TopCenter)) }
            }
        }
    }
}

// ------------------------------------------------------------------ Auswahl

@Composable
private fun Choose(c: GameCtx, view: TdView, active: Boolean, onPick: (String) -> Unit, chosen: String?, angle: () -> Float, pressed: String?) {
    val scheme = MaterialTheme.colorScheme
    GameCardFrame(GameKind.TRUTHDARE, padding = PaddingValues(start = 12.dp, end = 12.dp, top = 36.dp, bottom = 22.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = ((maxWidth - 12.dp * 3) / 2).coerceAtMost(136.dp)
            val height = width * 190f / 136f
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                listOf("truth", "dare").forEach { type ->
                    TdDeck(
                        type, width, height, enabled = active && c.myTurn,
                        pressed = pressed == type, onClick = { onPick(type) },
                        modifier = if (chosen == type) Modifier.graphicsLayer {
                            rotationY = angle()
                            cameraDistance = 14f * density
                            translationY = -8.dp.toPx() * min(1f, abs(angle()) / 90f)
                        } else Modifier
                    )
                }
            }
        }
        if (active) {
            Spacer(Modifier.height(10.dp))
            Text(
                if (c.game.turnMine) t(R.string.games_td_choose_hint) else t(R.string.games_td_wait_choose, c.partnerName),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
        }
        view.last?.let { last ->
            Spacer(Modifier.height(10.dp))
            LastLine(last, c)
        }
    }
}

/** „Zuletzt: Ben, Pflicht erledigt“, darunter der Text der Karte, kleiner. */
@Composable
private fun LastLine(last: TdLast, c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val who = if (last.seat == c.seat) t(R.string.common_du) else c.partnerName
    val kind = nameOf(last.type)
    val verb = t(if (last.skipped) R.string.games_td_last_skipped_word else R.string.games_td_last_done_word)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 26.dp).semantics(mergeDescendants = true) { contentDescription = t(R.string.games_td_last_line, who, kind, verb) + ": " + last.text },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t(R.string.games_td_last_prefix, who), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            ToneChip(kind, toneOf(last.type))
            Text(verb, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        Text(last.text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 3)
    }
}

/** Ein Stapel: zwei Karten schräg dahinter, vorn die Rückseite mit Raute-Muster, Symbol und Name. Tippen zieht eine Karte. */
@Composable
private fun TdDeck(type: String, width: Dp, height: Dp, enabled: Boolean, pressed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tone = toneOf(type)
    val colors = tone.cardColors()
    val face = MaterialTheme.colorScheme.surface
    val name = nameOf(type)
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.size(width + 12.dp, height + 10.dp)
            .graphicsLayer { val s = if (pressed) 0.96f else 1f; scaleX = s; scaleY = s }
            .then(
                if (enabled) Modifier.clip(shape).clickable(role = Role.Button, onClickLabel = t(R.string.games_td_draw_card, name), onClick = onClick) else Modifier
            )
            .semantics { contentDescription = if (enabled) t(R.string.games_td_draw_card, name) else name }
    ) {
        Box(Modifier.padding(start = 5.dp, top = 6.dp).size(width, height).graphicsLayer { rotationZ = 3f }.background(colors.wash, shape).border(3.dp, colors.edge, shape))
        Box(Modifier.padding(start = 0.dp, top = 3.dp).size(width, height).graphicsLayer { rotationZ = -2.5f }.background(colors.wash, shape).border(3.dp, colors.edge, shape))
        Box(Modifier.size(width, height).background(colors.wash, shape).border(3.dp, colors.edge, shape).padding(5.dp)) {
            val inner = RoundedCornerShape(20.dp)
            Box(Modifier.fillMaxWidth().heightIn(min = height - 16.dp).clip(inner).background(face).border(1.5.dp, colors.edge.copy(alpha = 0.5f), inner), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val d = 5.dp.toPx()
                    var y = 18.dp.toPx()
                    while (y < size.height - 60.dp.toPx()) {
                        var x = 14.dp.toPx()
                        while (x < size.width) {
                            drawPath(Path().apply { moveTo(x, y); lineTo(x + d, y + d); lineTo(x, y + 2 * d); lineTo(x - d, y + d); close() }, colors.edge.copy(alpha = 0.22f))
                            x += 22.dp.toPx()
                        }
                        y += 22.dp.toPx()
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(70.dp).background(colors.wash, CircleShape).border(3.dp, colors.edge, CircleShape), contentAlignment = Alignment.Center) {
                        TdIcon(type == "truth", 40.dp, colors.edge, colors.wash)
                    }
                    Text(name, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
    }
}

/** Das Zeichen der Art: Sprechblase mit Fragezeichen (Wahrheit) oder Flamme (Pflicht). */
@Composable
private fun TdIcon(truth: Boolean, size: Dp, color: Color, cutout: Color) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (truth) {
            Icon(Icons.Filled.ChatBubble, contentDescription = null, tint = color, modifier = Modifier.size(size))
            Text("?", color = onColorFor(color), fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = size * 0.08f))
        } else Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = color, modifier = Modifier.size(size))
    }
}

// ------------------------------------------------------------------ Karte

/** Die gezogene Karte (dreht sich beim Ziehen auf), darunter der Hinweis und die Knöpfe. */
@Composable
private fun Card(c: GameCtx, view: TdView, angle: () -> Float) {
    val scheme = MaterialTheme.colorScheme
    val type = view.cardType ?: return
    val left = skipsLeft(view, c.seat)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TdFace(
            type, view.cardText.orEmpty(),
            Modifier.graphicsLayer {
                val a = angle()
                rotationY = a
                cameraDistance = 14f * density
                translationY = -8.dp.toPx() * min(1f, abs(a) / 90f)
            }
        )
        if (c.game.isActive) {
            if (c.game.turnMine) {
                Text(
                    if (left > 0) t(R.string.games_td_read_hint, left) else t(R.string.games_td_read_hint_none),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TdButton(t(R.string.games_td_done), Icons.Filled.Check, done = true, enabled = c.myTurn, modifier = Modifier.weight(1f)) { c.send(move("type" to "done")) }
                    TdButton(t(R.string.games_td_skip_label), Icons.Filled.SkipNext, done = false, enabled = c.myTurn && left > 0, modifier = Modifier.weight(1f)) { c.send(move("type" to "skip")) }
                }
            } else Text(t(R.string.games_td_wait_do, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Die Vorderseite: Ecken mit Buchstabe und Zeichen (unten auf dem Kopf), in der Mitte großes Zeichen, Marke und Text. */
@Composable
private fun TdFace(type: String, text: String, modifier: Modifier = Modifier) {
    val tone = toneOf(type)
    val colors = tone.cardColors()
    val name = nameOf(type)
    val shape = RoundedCornerShape(34.dp)
    Box(modifier.fillMaxWidth().shadow(6.dp, shape)) {
        GameCardFrame(
            tone, radius = 34.dp, padding = PaddingValues(0.dp),
            mark = { CornerIndex(name.take(1).uppercase(), tone) { color -> TdIcon(type == "truth", 20.dp, color, colors.wash) } }
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 340.dp).padding(horizontal = 32.dp, vertical = 36.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "$name: $text" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
            ) {
                Box(Modifier.size(92.dp).background(colors.wash, CircleShape).border(3.dp, colors.edge, CircleShape), contentAlignment = Alignment.Center) {
                    TdIcon(type == "truth", 52.dp, colors.edge, colors.wash)
                }
                ToneChip(name, tone)
                Text(text, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun TdButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, done: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    val scheme = MaterialTheme.colorScheme
    val fill = if (done) goodColor(dark) else Color.Transparent
    val fg = if (done) onColorFor(goodColor(dark)) else scheme.onSurface
    val border = if (done) goodColor(dark) else scheme.outline
    Row(
        modifier.heightIn(min = 56.dp).clip(CircleShape).background(if (enabled) fill else scheme.surfaceVariant, CircleShape)
            .border(2.dp, if (enabled) border else scheme.surfaceVariant, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        val tint = if (enabled) fg else scheme.onSurfaceVariant
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = tint, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
    }
}

// ------------------------------------------------------------------ Abgang

/** Die Karte verlässt das Spiel: Stempel („Erledigt“ mit Ring) und Wegfliegen nach oben, „Übersprungen“ kippt und gleitet nach links. */
@Composable
private fun Leaving(event: TdEvent.Finished, anim: TdAnim) {
    val ring = goodColor(CouplesTheme.extras.isDark)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().graphicsLayer {
                val p = anim.exit()
                if (event.skipped) {
                    translationX = -p * (size.width + 80.dp.toPx())
                    rotationZ = -14f * minOf(1f, p * 3f + 0.4f)
                } else {
                    translationY = -p * (size.height + 160.dp.toPx())
                    rotationZ = 5f * p
                }
            },
            contentAlignment = Alignment.Center
        ) {
            TdFace(event.type, event.text)
            TdStamp(event.skipped, Modifier.graphicsLayer {
                val grow = 1.9f - 0.9f * anim.stamp()
                scaleX = grow; scaleY = grow
                rotationZ = if (event.skipped) 6f else -9f
            })
        }
        if (!event.skipped) {
            Canvas(Modifier.matchParentSize()) {
                val p = anim.ripple()
                if (p > 0f && p < 1f) drawCircle(ring.copy(alpha = 0.5f * (1f - p)), radius = (40.dp.toPx() + 130.dp.toPx() * p), center = Offset(size.width / 2f, size.height / 2f), style = Stroke(4.dp.toPx()))
            }
        }
    }
}

/** Der Stempel auf der Karte: doppelter Rand, Zeichen und Wort in Großbuchstaben. */
@Composable
private fun TdStamp(skipped: Boolean, modifier: Modifier = Modifier) {
    val dark = CouplesTheme.extras.isDark
    val scheme = MaterialTheme.colorScheme
    val color = if (skipped) scheme.onSurfaceVariant else goodColor(dark)
    val label = t(if (skipped) R.string.games_td_skipped else R.string.games_td_done)
    val shape = RoundedCornerShape(20.dp)
    val inner = RoundedCornerShape(17.dp)
    Row(
        modifier.background(lerpSurface(scheme.surface, scheme.background), shape).border(2.5.dp, color, shape).padding(3.dp).border(2.5.dp, color, inner)
            .padding(start = 14.dp, end = 20.dp, top = 8.dp, bottom = 8.dp).semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(if (skipped) Icons.Filled.SkipNext else Icons.Filled.Check, contentDescription = null, tint = color, modifier = Modifier.size(32.dp))
        Text(label.uppercase(), color = color, fontSize = if (skipped) 24.sp else 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, maxLines = 1)
    }
}

private fun lerpSurface(a: Color, b: Color): Color = androidx.compose.ui.graphics.lerp(b, a, 0.9f)

/** Die Marke „−1 übrig“, die beim Überspringen von den Kreisen nach unten absinkt und ausblendet. */
@Composable
private fun SinkChip(pop: DeltaPop, label: String, modifier: Modifier = Modifier) {
    val reduce = reduceMotion()
    val progress = remember(pop.id) { Animatable(0f) }
    var visible by remember(pop.id) { mutableStateOf(true) }
    LaunchedEffect(pop.id) {
        if (reduce) delay(2_000) else progress.animateTo(1f, tween(1_000, easing = LinearOutSlowInEasing))
        visible = false
    }
    if (!visible) return
    DeltaChip(
        pop.value, label = label,
        modifier = modifier.graphicsLayer {
            val p = if (reduce) 0f else progress.value
            translationY = -26.dp.toPx() + 24.dp.toPx() * p
            alpha = if (p > 0.4f) 1f - (p - 0.4f) / 0.6f else 1f
        }
    )
}

// ------------------------------------------------------------------ Zähler

@Composable
private fun Counters(c: GameCtx, shown: TdView, pops: List<DeltaPop?>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
        PointToken(t(R.string.games_td_token_done, t(R.string.common_du)), shown.done[c.seat], LogoTone.EMBER, you = true, size = 52.dp, pop = pops.getOrNull(c.seat))
        PointToken(t(R.string.games_td_token_done, c.partnerName), shown.done[1 - c.seat], LogoTone.EMBER, size = 52.dp, pop = pops.getOrNull(1 - c.seat))
    }
}
