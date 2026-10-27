package de.nicgeon.couplesapp.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/*
 * Die gemeinsamen Bausteine der Spielkarten (Entwurf „Minispiele – Spielkarten“): jedes Spiel sitzt auf einer Karte in seinem Ton, Punkte sind Münzen mit einer
 * aufsteigenden Marke, das Ende besiegelt ein Siegel. Bewegung ist hier kräftig, solange „Weniger Bewegung“ aus ist; ist es an, bleibt nur der Endzustand
 * stehen (kein Fliegen, Drehen oder Wackeln). Nichts blinkt, nichts blendet über.
 */

/** Rand und Zeichen ([edge]), Tönung ([wash]) und Schrift auf dem Rand ([ink]) einer Spielkarte. */
@Immutable
internal data class CardColors(val edge: Color, val wash: Color, val ink: Color)

internal fun cardColorsFor(tone: LogoTone, dark: Boolean): CardColors {
    val edge = tone.ink(dark)
    return CardColors(edge = edge, wash = tone.tile(dark), ink = onColorFor(edge))
}

@Composable
internal fun LogoTone.cardColors(): CardColors {
    val dark = CouplesTheme.extras.isDark
    return remember(this, dark) { cardColorsFor(this, dark) }
}

private val DARK_INK = Color(0xFF1A1230)

/** Das Kontrastverhältnis zweier Farben (1 bis 21). */
internal fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** Schrift auf einer Fläche: Weiß oder das dunkle Violett, je nachdem, was mehr Kontrast hat. */
internal fun onColorFor(color: Color): Color = if (contrastRatio(color, Color.White) >= contrastRatio(color, DARK_INK)) Color.White else DARK_INK

/** Grün für „erledigt“ und Pluspunkte, Rot für Minuspunkte: überall gleich, im dunklen Thema heller. */
internal fun goodColor(dark: Boolean): Color = LogoTone.SAGE.ink(dark)
internal fun badColor(dark: Boolean): Color = if (dark) Color(0xFFF2A09A) else Color(0xFFB3261E)

/** Die Bewegung der Karten: Kurven aus dem Entwurf. */
internal object CardMotion {
    /** Umdrehen und Fliegen: schnell los, weich an. */
    val Flip = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    /** Der Stempel und das Siegel: schießen über das Ziel und federn zurück. */
    val Overshoot = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
    val Roll = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
}

@Composable
internal fun reduceMotion(): Boolean = LocalCouplesUi.current.reduceMotion

// ------------------------------------------------------------------ Rahmen

/**
 * Die Spielkarte: ein dicker Rand in der Farbe des Spiels, außen die Tönung, innen die Fläche mit dünner Linie. [mark] sitzt wie auf einer Spielkarte oben
 * links und unten rechts auf dem Kopf (Standard ist das Logo des Spiels).
 */
@Composable
internal fun GameCardFrame(
    tone: LogoTone, modifier: Modifier = Modifier, radius: Dp = 30.dp, padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    mark: (@Composable () -> Unit)? = null, fillHeight: Boolean = false, content: @Composable ColumnScope.() -> Unit
) {
    val colors = tone.cardColors()
    val face = MaterialTheme.colorScheme.surface
    val outer = RoundedCornerShape(radius)
    val inner = RoundedCornerShape((radius - 7.dp).coerceAtLeast(10.dp))
    Box(modifier.fillMaxWidth().background(colors.wash, outer).border(3.dp, colors.edge, outer).padding(5.dp)) {
        Box(Modifier.fillMaxWidth().then(if (fillHeight) Modifier.fillMaxHeight() else Modifier).clip(inner).background(face).border(1.5.dp, lerp(face, colors.edge, 0.5f), inner)) {
            Column(Modifier.fillMaxWidth().then(if (fillHeight) Modifier.fillMaxHeight() else Modifier).padding(padding), horizontalAlignment = Alignment.CenterHorizontally, content = content)
            if (mark != null) {
                Box(Modifier.align(Alignment.TopStart).padding(10.dp).clearAndSetSemantics { }) { mark() }
                Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).graphicsLayer { rotationZ = 180f }.clearAndSetSemantics { }) { mark() }
            }
        }
    }
}

/** Die Karte eines Spiels: Rand und Eckzeichen in seinem Ton, in den Ecken das Logo. */
@Composable
internal fun GameCardFrame(kind: GameKind, modifier: Modifier = Modifier, radius: Dp = 30.dp, padding: PaddingValues = PaddingValues(16.dp), content: @Composable ColumnScope.() -> Unit) =
    GameCardFrame(kind.tone, modifier, radius = radius, padding = padding, mark = { GameLogo(kind, 20.dp) }, content = content)

// ------------------------------------------------------------------ Punkte

/** Eine Veränderung, die an einer Punktemarke aufsteigt. [id] zählt hoch, damit zweimal dieselbe Zahl nacheinander wieder aufsteigt. */
@Immutable
internal class DeltaPop(val value: Int, val id: Int)

/** Die Marke „+2“ (grün, Pfeil nach oben) oder „−1“ (rot, Pfeil nach unten). */
@Composable
internal fun DeltaChip(value: Int, modifier: Modifier = Modifier, label: String? = null) {
    val dark = CouplesTheme.extras.isDark
    val plus = value >= 0
    val fill = if (plus) goodColor(dark) else badColor(dark)
    val fg = onColorFor(fill)
    val text = label ?: (if (plus) "+$value" else "−${-value}")
    Row(
        modifier.background(fill, CircleShape).padding(start = 7.dp, end = 10.dp, top = 3.dp, bottom = 3.dp).clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(if (plus) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/**
 * Eine Punktemarke: Münze mit Rand in der Farbe des Spiels, Zahl darin, Name darunter. Ändert sich die Zahl, rollt die neue von unten herein; [pop] lässt eine
 * Marke aufsteigen (wächst, steigt etwas und verschwindet). Darüber bleibt immer Platz dafür, damit nichts springt.
 */
@Composable
internal fun PointToken(
    name: String, value: Int, tone: LogoTone, modifier: Modifier = Modifier, you: Boolean = false, size: Dp = 56.dp, pop: DeltaPop? = null, description: String? = null
) {
    val colors = tone.cardColors()
    val scheme = MaterialTheme.colorScheme
    val ring = if (you) colors.edge else lerp(colors.edge, scheme.onSurfaceVariant, 0.45f)
    val label = description ?: "$name: $value"
    Column(
        modifier.widthIn(min = 72.dp).semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(30.dp))
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(size).background(colors.wash, CircleShape).border(4.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
                RollingNumber(value, fontSize = (size.value * 0.42f).sp, color = scheme.onSurface)
            }
            if (pop != null) DeltaFloat(pop, Modifier.align(Alignment.TopCenter).padding(top = 0.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Eine Zahl, die bei einer Änderung von unten hereinrollt (0,3 s); mit „Weniger Bewegung“ wechselt sie sofort. */
@Composable
internal fun RollingNumber(value: Int, fontSize: androidx.compose.ui.unit.TextUnit, color: Color, modifier: Modifier = Modifier) {
    val reduce = reduceMotion()
    var shown by remember { mutableIntStateOf(value) }
    var previous by remember { mutableIntStateOf(value) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value == shown) return@LaunchedEffect
        if (reduce) { previous = value; shown = value; progress.snapTo(1f); return@LaunchedEffect }
        previous = shown
        shown = value
        progress.snapTo(0f)
        progress.animateTo(1f, tween(300, easing = CardMotion.Roll))
    }
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        Text(shown.toString(), fontSize = fontSize, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1, modifier = Modifier.graphicsLayer { translationY = (1f - progress.value) * size.height })
        if (progress.value < 1f) {
            Text(previous.toString(), fontSize = fontSize, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1, modifier = Modifier.graphicsLayer { translationY = -progress.value * size.height })
        }
    }
}

/** Die aufsteigende Marke: wächst auf das 1,15-Fache, steigt 22 dp und verschwindet gegen Ende (1,1 s). Mit „Weniger Bewegung“ steht sie ruhig da und geht nach zwei Sekunden. */
@Composable
private fun DeltaFloat(pop: DeltaPop, modifier: Modifier = Modifier) {
    val reduce = reduceMotion()
    val progress = remember(pop.id) { Animatable(0f) }
    var visible by remember(pop.id) { mutableStateOf(true) }
    val rise = with(LocalDensity.current) { 22.dp.toPx() }
    LaunchedEffect(pop.id) {
        if (reduce) delay(2_000) else progress.animateTo(1f, tween(1_100, easing = LinearEasing))
        visible = false
    }
    if (!visible) return
    Box(
        modifier.graphicsLayer {
            val p = if (reduce) 0f else progress.value
            val grow = if (reduce) 1f else 0.6f + 0.55f * CardMotion.Flip.transform(min(1f, p / 0.3f))
            translationY = -8.dp.toPx() - rise * p
            scaleX = grow
            scaleY = grow
            alpha = if (p > 0.8f) (1f - (p - 0.8f) / 0.2f).coerceIn(0f, 1f) else 1f
        }
    ) { DeltaChip(pop.value) }
}

// ------------------------------------------------------------------ Siegel

enum class SealKind { WIN, DRAW, LOSE }

/**
 * Das Siegel am Ende einer Partie: Stern (gewonnen, volle Farbe des Spiels), Gleichheitszeichen (unentschieden, Kartenfläche) oder Fahne (verloren, grau).
 * Es fällt von oben auf die Karte (0,45 s); mit „Weniger Bewegung“ (oder [animate] = false, für Standbilder) liegt es einfach da.
 */
@Composable
internal fun GameSeal(kind: SealKind, tone: LogoTone, label: String, modifier: Modifier = Modifier, sub: String? = null, size: Dp = 96.dp, animate: Boolean = true) {
    val colors = tone.cardColors()
    val scheme = MaterialTheme.colorScheme
    val still = reduceMotion() || !animate
    val drop = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) drop.animateTo(1f, tween(450, easing = CardMotion.Overshoot)) }
    val fill = when (kind) { SealKind.WIN -> colors.edge; SealKind.DRAW -> scheme.surface; SealKind.LOSE -> scheme.surfaceVariant }
    val ink = when (kind) { SealKind.WIN -> colors.ink; SealKind.DRAW -> colors.edge; SealKind.LOSE -> scheme.onSurfaceVariant }
    val ring = if (kind == SealKind.LOSE) scheme.outlineVariant else colors.edge
    val ribbon = lerp(scheme.background, colors.edge, 0.75f)
    val height = size * 108f / 96f
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = if (sub != null) "$label. $sub" else label }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(size, height).graphicsLayer {
                val p = drop.value
                translationY = -(1f - p) * 70.dp.toPx()
                val s = 1.2f - 0.2f * p
                scaleX = s
                scaleY = s
            },
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(Modifier.size(size, height)) {
                val k = this.size.width / 96f
                fun ribbonPath(vararg p: Float): Path = Path().apply {
                    moveTo(p[0] * k, p[1] * k)
                    for (i in 2 until p.size step 2) lineTo(p[i] * k, p[i + 1] * k)
                    close()
                }
                val edge = Stroke(2.5f * k, join = StrokeJoin.Round)
                val left = ribbonPath(26f, 60f, 14f, 100f, 30f, 92f, 40f, 106f, 50f, 68f)
                val right = ribbonPath(70f, 60f, 82f, 100f, 66f, 92f, 56f, 106f, 46f, 68f)
                drawPath(left, ribbon); drawPath(left, ring, style = edge)
                drawPath(right, ribbon); drawPath(right, ring, style = edge)
                drawCircle(fill, 38f * k, Offset(48f * k, 44f * k))
                drawCircle(ring, 38f * k, Offset(48f * k, 44f * k), style = Stroke(4f * k))
                drawCircle(ink.copy(alpha = 0.45f), 30f * k, Offset(48f * k, 44f * k), style = Stroke(2f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * k, 5f * k))))
            }
            val iconSize = size * 0.42f
            Box(Modifier.padding(top = size * 0.46f - iconSize / 2f)) {
                Icon(
                    when (kind) { SealKind.WIN -> Icons.Filled.Star; SealKind.DRAW -> Icons.Filled.DragHandle; SealKind.LOSE -> Icons.Filled.Flag },
                    contentDescription = null, tint = ink, modifier = Modifier.size(iconSize)
                )
            }
        }
        Text(label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------ Konfetti

/**
 * Ein paar Stücke Konfetti, die einmal langsam fallen und dabei ausblenden (1,6 s, nichts blinkt). [trigger] startet es neu. Mit „Weniger Bewegung“ gibt es keins:
 * Das Siegel ist dann der ganze Jubel.
 */
@Composable
internal fun ConfettiBurst(trigger: Any?, modifier: Modifier = Modifier, pieces: Int = 14) {
    if (reduceMotion()) return
    val progress = remember(trigger) { Animatable(0f) }
    var done by remember(trigger) { mutableStateOf(false) }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(1_600, easing = LinearEasing)); done = true }
    if (done) return
    val dark = CouplesTheme.extras.isDark
    val palette = remember(dark) { listOf(LogoTone.ROSE, LogoTone.HONEY, LogoTone.TEAL, LogoTone.VIOLET, LogoTone.SAGE, LogoTone.EMBER).map { it.ink(dark) } }
    Canvas(modifier.clearAndSetSemantics { }) {
        val p = progress.value
        val fade = if (p > 0.6f) 1f - (p - 0.6f) / 0.4f else 1f
        for (i in 0 until pieces) {
            // Stücke, deren Lage sich aus der Nummer ergibt: kein Zufall, damit das Bild bei jedem Durchlauf gleich ist
            val x = ((i * 37 + 11) % 100) / 100f * this.size.width
            val y0 = ((i * 53) % 40) / 100f * this.size.height * 0.5f
            val fall = this.size.height * (0.55f + (i % 4) * 0.12f)
            val y = y0 + fall * p
            val sway = sin((p * 2f * PI + i).toFloat()) * 8.dp.toPx()
            val w = (7 + i % 3 * 2).dp.toPx()
            val h = (7 + (i + 1) % 3 * 2).dp.toPx()
            rotate(degrees = (i * 29 % 80) + p * (180f + i * 12f), pivot = Offset(x + sway, y)) {
                if (i % 3 == 0) drawCircle(palette[i % palette.size].copy(alpha = fade), w / 2f, Offset(x + sway, y))
                else drawRoundRect(palette[i % palette.size].copy(alpha = fade), Offset(x + sway - w / 2f, y - h / 2f), Size(w, h), CornerRadius(2.dp.toPx()))
            }
        }
    }
}

// ------------------------------------------------------------------ Kleinteile

/** Der Knopf in der Farbe des Spiels: volle Farbfläche mit Schrift in der passenden Tinte, aus ist er ruhig grau. */
@Composable
internal fun ToneButton(
    label: String, tone: LogoTone, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, enabled: Boolean = true,
    minHeight: Dp = 52.dp, onClick: () -> Unit
) {
    val colors = tone.cardColors()
    val scheme = MaterialTheme.colorScheme
    val fill = if (enabled) colors.edge else scheme.surfaceVariant
    val fg = if (enabled) colors.ink else scheme.onSurfaceVariant
    Row(
        modifier.heightIn(min = minHeight).clip(CircleShape).background(fill, CircleShape).clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
    }
}

/** Der ruhige Knopf neben dem Hauptknopf (Ablehnen, Zur Übersicht): nur ein Umriss. */
@Composable
internal fun GhostButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, minHeight: Dp = 52.dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fg = if (enabled) scheme.onSurface else scheme.onSurfaceVariant
    Row(
        modifier.heightIn(min = minHeight).clip(CircleShape).border(2.dp, if (enabled) scheme.outline else scheme.outlineVariant, CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) { Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1) }
}

/** Eine kleine Marke mit Text auf der Tönung des Spiels (etwa „Pflicht“ auf einer Karte). */
@Composable
internal fun ToneChip(text: String, tone: LogoTone, modifier: Modifier = Modifier, filled: Boolean = true) {
    val colors = tone.cardColors()
    val bg = if (filled) colors.edge else colors.wash
    val fg = if (filled) colors.ink else MaterialTheme.colorScheme.onSurface
    Text(
        text, modifier.background(bg, CircleShape).then(if (filled) Modifier else Modifier.border(1.5.dp, colors.edge, CircleShape)).padding(horizontal = 14.dp, vertical = 3.dp),
        color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1
    )
}

/** Das Zeichen einer Seite in der Ecke einer Karte: Buchstabe darüber, Symbol darunter (Wahrheit, Pflicht). */
@Composable
internal fun CornerIndex(letter: String, tone: LogoTone, icon: @Composable (Color) -> Unit) {
    val colors = tone.cardColors()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(letter, color = colors.edge, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 20.sp)
        icon(colors.edge)
    }
}

/** Kleine Kreise für „so viele davon sind verbraucht“ (Überspringen: ●●○). */
@Composable
internal fun Pips(used: Int, total: Int, tone: LogoTone, label: String, modifier: Modifier = Modifier) {
    val colors = tone.cardColors()
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $used / $total"; role = androidx.compose.ui.semantics.Role.Image },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until total) {
                Box(Modifier.size(16.dp).background(if (i < used) colors.edge else Color.Transparent, CircleShape).border(2.5.dp, colors.edge, CircleShape))
            }
        }
    }
}

/** Eine Veränderung als Text mit Vorzeichen: „+2“, „−1“ (echtes Minuszeichen). */
internal fun signed(value: Int): String = if (value >= 0) "+$value" else "\u2212${-value}"

// ------------------------------------------------------------------ Ende, Punkte der Reihe

/** Das Siegel aus dem Ergebnis meiner Partie: gewonnen, verloren, sonst unentschieden (auch das gemeinsame Ende). */
internal val GameCtx.sealKind: SealKind get() = when (game.result) { "win" -> SealKind.WIN; "lose" -> SealKind.LOSE; else -> SealKind.DRAW }

/** Das Ende einer Partie: Siegel mit Ergebnis, bei einem Sieg mit Konfetti. [sub] steht darunter (zum Beispiel der Spielstand). */
@Composable
internal fun ResultSeal(c: GameCtx, kind: GameKind, modifier: Modifier = Modifier, sub: String? = null) {
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.TopCenter) {
        GameSeal(c.sealKind, kind.tone, t(resultText(c.game.result), c.partnerName), sub = sub)
        if (c.sealKind == SealKind.WIN) ConfettiBurst(trigger = c.game.id, modifier = Modifier.matchParentSize())
    }
}

/**
 * Merkt sich die letzten Punkte und liefert die Veränderung als aufsteigende Marke für [PointToken]. Beim ersten Mal steigt nichts auf; danach lässt jede Änderung
 * (auch ein Minus) die Marke an der betroffenen Münze aufsteigen.
 */
@Composable
internal fun rememberScorePops(mine: Int, theirs: Int): Pair<DeltaPop?, DeltaPop?> {
    var previous by remember { mutableStateOf(mine to theirs) }
    var pops by remember { mutableStateOf<Pair<DeltaPop?, DeltaPop?>>(null to null) }
    var id by remember { mutableIntStateOf(0) }
    LaunchedEffect(mine, theirs) {
        val (pm, pt) = previous
        if (mine == pm && theirs == pt) return@LaunchedEffect
        id += 2
        pops = (if (mine != pm) DeltaPop(mine - pm, id) else null) to (if (theirs != pt) DeltaPop(theirs - pt, id + 1) else null)
        previous = mine to theirs
    }
    return pops
}

/** Zwei Münzen „Du : Ben“ mit den Punkten oder Siegen der Reihe; die Marke steigt auf, wenn sich etwas ändert. */
@Composable
internal fun ScoreTokens(mine: Int, theirs: Int, partnerName: String, tone: LogoTone, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val pops = rememberScorePops(mine, theirs)
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = t(R.string.games_score_cd, mine, partnerName, theirs) },
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom
    ) {
        PointToken(t(R.string.common_du), mine, tone, you = true, size = size, pop = pops.first)
        Text(":", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 22.dp))
        PointToken(partnerName, theirs, tone, size = size, pop = pops.second)
    }
}

/**
 * Merkt sich, welche Felder neu hinzugekommen sind (Schüsse), und liefert für jedes den Fortschritt 0 bis 1 seiner Einblendung (0,52 s, federt etwas über 1 hinaus);
 * alle anderen stehen auf 1. Beim ersten Mal und mit „Weniger Bewegung“ ist alles gleich fertig.
 */
@Composable
internal fun rememberFreshProgress(keys: Set<Int>): (Int) -> Float {
    val reduce = reduceMotion()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val anims = remember { androidx.compose.runtime.mutableStateMapOf<Int, Animatable<Float, androidx.compose.animation.core.AnimationVector1D>>() }
    var previous by remember { mutableStateOf<Set<Int>?>(null) }
    LaunchedEffect(keys) {
        val before = previous
        previous = keys
        if (before == null || reduce) return@LaunchedEffect
        for (k in keys - before) {
            val a = Animatable(0f)
            anims[k] = a
            scope.launch { a.animateTo(1f, tween(520, easing = CardMotion.Overshoot)); anims.remove(k) }
        }
    }
    return { k -> anims[k]?.value ?: 1f }
}
