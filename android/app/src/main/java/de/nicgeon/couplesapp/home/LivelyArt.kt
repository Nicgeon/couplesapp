package de.nicgeon.couplesapp.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.thanks.paperColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// Lebendige Möbel: Zeichnungen der Pinnwand und des Spielbretts mit ihren Zuständen, die Päckchen der Gutscheine und die Bewegungen (Ankunft und ab und zu
// im Leerlauf). Alles bewegt sich ruhig und gedämpft, nichts blinkt, nichts wird heller; bei „Weniger Bewegung“ bleibt nur der Endzustand.

// ---------------------------------------------------------------------------------------------------------------- Bewegung

/** Eine ausklingende Schwingung über [phase] 0..1 (0 und 1 in Ruhe). */
internal fun damped(phase: Float, cycles: Float = 2f): Float =
    if (phase <= 0f || phase >= 1f) 0f else sin(phase * 2f * PI.toFloat() * cycles) * (1f - phase).pow(1.5f)

/** Ein sanfter Hub über [phase] 0..1: hoch und wieder herunter. */
internal fun hop(phase: Float): Float = if (phase <= 0f || phase >= 1f) 0f else sin(phase * PI.toFloat())

/** Ein Schlag im Leerlauf: [value] 0..1 während er läuft (sonst 0), [count] zählt die Schläge (etwa um abwechselnd einen anderen Zettel wippen zu lassen). */
internal class IdleBeat {
    val anim = Animatable(0f)
    var count by mutableIntStateOf(0)
    val value: Float get() = anim.value
}

/**
 * Ein kurzer Schlag ab und zu: läuft in [durationMs] von 0 bis 1, dann eine Pause zwischen [minGapMs] und [maxGapMs]. Steht bei „Weniger Bewegung“ oder
 * [enabled] = false still auf 0. Den Wert nur beim Zeichnen lesen, dann zeichnet sich nur das eine Möbel neu.
 */
@Composable
internal fun rememberIdleBeat(enabled: Boolean, minGapMs: Long, maxGapMs: Long, durationMs: Int): IdleBeat {
    val beat = remember { IdleBeat() }
    val reduce = LocalCouplesUi.current.reduceMotion
    LaunchedEffect(enabled, reduce, minGapMs, maxGapMs) {
        beat.anim.snapTo(0f)
        if (!enabled || reduce) return@LaunchedEffect
        val rnd = Random(System.nanoTime())
        while (true) {
            delay(rnd.nextLong(minGapMs, maxGapMs))
            beat.count++
            beat.anim.snapTo(0f)
            beat.anim.animateTo(1f, tween(durationMs, easing = LinearEasing))
            beat.anim.snapTo(0f)
        }
    }
    return beat
}

/** Eine stetige, langsame Bewegung (Flamme, schwebender Stein): 0..1 im Kreis, still bei „Weniger Bewegung“ oder aus. */
@Composable
internal fun rememberLoop(enabled: Boolean, periodMs: Int): State<Float> {
    val anim = remember { Animatable(0f) }
    val reduce = LocalCouplesUi.current.reduceMotion
    LaunchedEffect(enabled, reduce, periodMs) {
        anim.snapTo(0f)
        if (!enabled || reduce) return@LaunchedEffect
        while (true) {
            anim.animateTo(1f, tween(periodMs, easing = LinearEasing))
            anim.snapTo(0f)
        }
    }
    return anim.asState()
}

/** Eine Bewegung nach einer Veränderung (neuer Zettel, Stern, gepackt): 1 = angekommen. [startedFor] verhindert, dass der neue Stand ein Bild lang ohne Bewegung aufblitzt. */
internal class Arrival {
    val anim = Animatable(1f)
    var startedFor: Any? = null

    /** Der Stand beim Zeichnen: wartet eine Bewegung für [key], die noch nicht begonnen hat, gilt 0. */
    fun progress(pending: Boolean, key: Any?): Float = if (pending && startedFor !== key) 0f else anim.value
}

/** Die Bewegungen eines neuen Stands der Möbel und welche gerade anstehen ([changes], schon in der Komposition bekannt). */
internal class LivelyMotion {
    val dream = Arrival()
    val cheer = Arrival()
    val note = Arrival()
    val idea = Arrival()
    val pack = Arrival()
    var changes: SceneLogic.Changes = SceneLogic.Changes()
    var key: Any? = null
}

/** Vergleicht den neuen Stand mit dem vorigen und spielt die passenden Bewegungen ab (nie beim ersten Laden, nie bei „Weniger Bewegung“). */
@Composable
internal fun rememberLivelyMotion(scene: HomeScene?): LivelyMotion {
    val m = remember { LivelyMotion() }
    val reduce = LocalCouplesUi.current.reduceMotion
    val prev = remember { arrayOf(scene) }
    // Schon in der Komposition festhalten, was sich ändert: so zeigt das erste Bild des neuen Stands schon den Anfang der Bewegung
    if (m.key !== scene) {
        m.changes = if (reduce) SceneLogic.Changes() else SceneLogic.changes(prev[0], scene)
        m.key = scene
        prev[0] = scene
    }
    LaunchedEffect(scene) {
        val c = m.changes
        suspend fun Arrival.play(on: Boolean, ms: Int) {
            if (!on) return
            startedFor = scene
            anim.snapTo(0f)
            anim.animateTo(1f, tween(ms, easing = LinearEasing))
        }
        launch { m.dream.play(c.newDream, 1300) }
        launch { m.cheer.play(c.cheer, 900) }
        launch { m.note.play(c.newNote, 1600) }
        launch { m.idea.play(c.newIdea, 1400) }
        launch { m.pack.play(c.packed, 1000) }
    }
    return m
}

// ---------------------------------------------------------------------------------------------------------------- Farben und Formen

internal class FurnColors(val dark: Boolean) {
    val wood = if (dark) Color(0xFF8A5C3C) else Color(0xFFB8895A)
    val woodDark = if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238)
    val cork = if (dark) Color(0xFFA87A4A) else Color(0xFFDDAE73)
    val corkDot = if (dark) Color(0xFF8E6338) else Color(0xFFC99A60)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val honey = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val sage = if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)
    val teal = if (dark) Color(0xFF6FCFD3) else Color(0xFF2F9FA6)
    val dusk = if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5)
    val lilac = if (dark) Color(0xFFB79CFF) else Color(0xFF7A52D6)
    val sub = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)
    val paperA = if (dark) 0.92f else 1f
}

internal fun heartShape(cx: Float, cy: Float, r: Float) = Path().apply {
    moveTo(cx, cy + r * 1.2f)
    cubicTo(cx - r * 1.8f, cy, cx - r, cy - r * 1.2f, cx, cy - r * 0.3f)
    cubicTo(cx + r, cy - r * 1.2f, cx + r * 1.8f, cy, cx, cy + r * 1.2f)
    close()
}

private fun starShape(cx: Float, cy: Float, r: Float) = Path().apply {
    for (i in 0 until 10) {
        val a = Math.toRadians(-90.0 + i * 36.0)
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = cx + (rr * Math.cos(a)).toFloat(); val y = cy + (rr * Math.sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Ton je Art eines Traums (Pin und Zeilen) und das Papier des Zettels. */
private fun dreamTone(c: FurnColors, cat: String) = when (cat) {
    "travel" -> c.dusk; "exp" -> c.honey; "home" -> c.sage; "learn" -> c.lilac; "family" -> c.rose; else -> c.teal
}

private fun dreamPaper(cat: String, dark: Boolean) = paperColor(
    when (cat) { "travel" -> "sky"; "exp" -> "honey"; "home" -> "sage"; "learn" -> "lilac"; "family" -> "rose"; else -> "sky" }, dark
)

// ---------------------------------------------------------------------------------------------------------------- Pinnwand (120 x 62)

/**
 * Was die Pinnwand zeigt. [arrive]: wie weit der neueste Zettel schon angekommen ist (0 = gerade angepinnt, pendelt noch), [cheer]: Stern auf dem
 * Zielzettel (wächst ein), [idle]: Schlag im Leerlauf (ein Zettel wippt kurz am Pin), [idleNote]: welcher.
 */
internal data class BoardLook(
    val board: SceneBoard = SceneBoard(), val arrive: Float = 1f, val cheer: Float = 1f, val idle: Float = 0f, val idleNote: Int = 0,
    /** Der Stand ist geladen: erst dann zeigt eine leere Pinnwand ihren freien Platz mit Plus (sonst blitzte er beim Start kurz auf) */
    val loaded: Boolean = true
)

private val NOTE_SPOTS = listOf(Triple(9f, 8f, -5f), Triple(36f, 10f, 4f), Triple(63f, 8f, -3f), Triple(10f, 33f, 4f), Triple(37f, 34f, -4f), Triple(64f, 33f, 3f))
private const val NOTE_W = 23f
private const val NOTE_H = 18f

/** Die Pinnwand in eigenen Koordinaten (Ursprung oben links am Rahmen, 120 x 62). */
internal fun DrawScope.drawLivelyBoard(dark: Boolean, look: BoardLook) {
    val c = FurnColors(dark)
    val b = look.board
    drawRoundRect(Color.Black, Offset(2f, 4f), Size(120f, 62f), CornerRadius(7f), alpha = if (dark) 0.3f else 0.12f)
    drawRoundRect(c.wood, Offset.Zero, Size(120f, 62f), CornerRadius(7f))
    drawRoundRect(c.cork, Offset(5f, 5f), Size(110f, 52f), CornerRadius(4f))
    for ((dx, dy) in listOf(12f to 10f, 30f to 52f, 56f to 14f, 80f to 54f, 104f to 12f, 94f to 38f, 38f to 40f, 14f to 40f)) drawCircle(c.corkDot, 1.2f, Offset(dx, dy))
    val lived = b.lived.coerceIn(0, 2)
    val shown = b.dreams.takeLast(if (lived > 0) 5 else SceneLogic.BOARD_SPOTS)
    val empty = shown.isEmpty() && lived == 0 && !b.goal
    if (empty && look.loaded) {
        // Leer: ein gestrichelter freier Platz mit Plus und drei lose steckende Pins
        val dash = Stroke(1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
        drawRoundRect(c.woodDark.copy(alpha = 0.55f), Offset(46f, 17f), Size(28f, 24f), CornerRadius(3f), style = dash)
        drawLine(c.woodDark.copy(alpha = 0.6f), Offset(60f, 24f), Offset(60f, 34f), 2f, StrokeCap.Round)
        drawLine(c.woodDark.copy(alpha = 0.6f), Offset(55f, 29f), Offset(65f, 29f), 2f, StrokeCap.Round)
        for ((p, col) in listOf((20f to 16f) to c.rose, (96f to 20f) to c.honey, (88f to 46f) to c.sage)) {
            drawCircle(Color.Black.copy(alpha = 0.15f), 2.8f, Offset(p.first + 0.8f, p.second + 1f)); drawCircle(col, 2.6f, Offset(p.first, p.second))
        }
    }
    // Mit Polaroids rechts rücken die Zettel nach links unten aus
    val spots = if (lived > 0) listOf(NOTE_SPOTS[0], NOTE_SPOTS[1], NOTE_SPOTS[3], NOTE_SPOTS[4], NOTE_SPOTS[2], NOTE_SPOTS[5]) else NOTE_SPOTS
    val planned = b.planned - (b.dreams.size - shown.size)
    val slots = shown.size + (if (b.goal) 1 else 0)
    for (i in 0 until slots.coerceAtMost(spots.size)) {
        val (x, y, rot0) = spots[i]
        val isGoal = i == shown.size
        val newest = !isGoal && i == shown.lastIndex
        val arrive = if (newest) look.arrive else 1f
        // Der neueste Zettel pendelt nach dem Anpinnen aus, im Leerlauf wippt ab und zu einer kurz
        val swing = (if (newest) 14f * damped(arrive, 2.5f) else 0f) + (if (i == look.idleNote % slots) 3.5f * damped(look.idle, 2f) else 0f)
        val alpha = if (newest) (arrive * 4f).coerceAtMost(1f) else 1f
        val cat = if (isGoal) "goal" else shown[i]
        val pin = Offset(x + NOTE_W / 2f, y + 1.8f)
        rotate(rot0 + swing, pin) {
            val paper = if (isGoal) paperColor("honey", dark) else dreamPaper(cat, dark)
            val tone = if (isGoal) c.honey else dreamTone(c, cat)
            drawRoundRect(Color.Black, Offset(x + 0.8f, y + 1.2f), Size(NOTE_W, NOTE_H), CornerRadius(2f), alpha = 0.10f * alpha)
            drawRoundRect(paper, Offset(x, y), Size(NOTE_W, NOTE_H), CornerRadius(2f), alpha = c.paperA * alpha)
            if (isGoal) {
                // Zielscheibe
                drawCircle(tone.copy(alpha = alpha), 5.5f, Offset(x + 11.5f, y + 10.5f), style = Stroke(1.4f))
                drawCircle(tone.copy(alpha = alpha), 2.6f, Offset(x + 11.5f, y + 10.5f), style = Stroke(1.4f))
                drawCircle(tone.copy(alpha = alpha), 0.9f, Offset(x + 11.5f, y + 10.5f))
                if (b.cheered) {
                    val k = look.cheer.coerceIn(0f, 1f).let { if (it < 1f) 1f + 0.25f * hop(it) - 0.25f * (1f - it) * (1f - it) else 1f }
                    drawPath(starShape(x + NOTE_W - 1f, y + 2f, 5.2f * k), Color(0xFFF2C94C))
                    drawPath(starShape(x + NOTE_W - 1f, y + 2f, 5.2f * k), Color(0xFFB9741A), style = Stroke(0.8f))
                }
            } else {
                for ((j, w) in listOf(15f, 11f, 13f).withIndex()) drawLine(tone.copy(alpha = 0.75f * alpha), Offset(x + 4f, y + 7f + j * 3.6f), Offset(x + 4f + w, y + 7f + j * 3.6f), 1.3f, StrokeCap.Round)
                if (i == planned) {
                    // Kalenderzettel: dieser Traum hat einen Termin
                    drawRoundRect(Color.White, Offset(x + NOTE_W - 8f, y + NOTE_H - 7f), Size(10f, 10f), CornerRadius(1.5f), alpha = alpha)
                    drawRoundRect(c.teal, Offset(x + NOTE_W - 8f, y + NOTE_H - 7f), Size(10f, 3.2f), CornerRadius(1.5f), alpha = alpha)
                    drawLine(c.teal.copy(alpha = alpha), Offset(x + NOTE_W - 5.5f, y + NOTE_H - 1.6f), Offset(x + NOTE_W - 0.5f, y + NOTE_H - 1.6f), 1.2f, StrokeCap.Round)
                }
            }
            val pinColor = if (!isGoal && i == planned) c.teal else if (isGoal) c.honey else dreamTone(c, cat)
            drawCircle(Color.Black.copy(alpha = 0.18f * alpha), 2.6f, Offset(pin.x + 0.6f, pin.y + 0.9f))
            drawCircle(pinColor.copy(alpha = alpha), 2.6f, pin)
            drawCircle(Color.White.copy(alpha = 0.5f * alpha), 0.8f, Offset(pin.x - 0.8f, pin.y - 0.8f))
        }
    }
    // Erlebte Träume als Polaroids rechts
    for (i in 0 until lived) {
        val (x, y, rot) = if (i == 0) Triple(88f, 7f, 5f) else Triple(66f, 30f, -6f)
        rotate(rot, Offset(x + 11f, y + 12f)) {
            drawRoundRect(Color.Black, Offset(x + 0.8f, y + 1.2f), Size(22f, 25f), CornerRadius(1.5f), alpha = 0.12f)
            drawRoundRect(Color.White, Offset(x, y), Size(22f, 25f), CornerRadius(1.5f), alpha = c.paperA)
            if (i == 0) {
                drawRect(Color(0xFFBFD8F0), Offset(x + 2.5f, y + 2.5f), Size(17f, 15f))
                drawCircle(Color(0xFFFBE7A8), 2.6f, Offset(x + 15f, y + 6.5f))
                drawPath(Path().apply { moveTo(x + 2.5f, y + 17.5f); lineTo(x + 8f, y + 11f); lineTo(x + 12f, y + 14f); lineTo(x + 19.5f, y + 9f); lineTo(x + 19.5f, y + 17.5f); close() }, Color(0xFF4F8A66))
            } else {
                drawRect(Color(0xFFF6C9A8), Offset(x + 2.5f, y + 2.5f), Size(17f, 15f))
                drawCircle(Color(0xFFF2A93B), 3.2f, Offset(x + 11f, y + 13f))
                drawRect(Color(0xFF5B6FB5), Offset(x + 2.5f, y + 13f), Size(17f, 4.5f))
            }
            drawPath(heartShape(x + 11f, y + 21.2f, 1.6f), c.rose)
            drawCircle(c.lilac, 2.4f, Offset(x + 11f, y + 1.5f))
        }
    }
    if (b.yearTalk) {
        // Rosette oben in der Mitte: das Jahresgespräch ist dran (wippt im Leerlauf mit)
        rotate(4f * damped(look.idle, 1.5f), Offset(60f, -4f)) {
            drawPath(Path().apply { moveTo(56.5f, 3f); lineTo(53.5f, 10f); lineTo(56f, 8.8f); lineTo(57.5f, 10.5f); close() }, c.rose)
            drawPath(Path().apply { moveTo(63.5f, 3f); lineTo(66.5f, 10f); lineTo(64f, 8.8f); lineTo(62.5f, 10.5f); close() }, c.rose)
            drawCircle(c.rose, 6.6f, Offset(60f, 1f))
            drawCircle(Color.White.copy(alpha = 0.9f), 4.6f, Offset(60f, 1f), style = Stroke(0.9f))
            drawPath(heartShape(60f, 0.6f, 2.1f), Color.White)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Päckchen auf dem Tisch (Gutscheine)

/** Ein Päckchen (40 x 38 wie früher auf dem Tisch); [open]: der Deckel ist gehoben und ein Gutschein schaut heraus ([bob] hebt ihn ein wenig). */
private fun DrawScope.giftBox(c: FurnColors, x: Float, y: Float, k: Float, box: Color, lid: Color, open: Boolean = false, bob: Float = 0f) {
    withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
        drawRoundRect(Color.Black, Offset(1f, 36f), Size(40f, 3f), CornerRadius(1.5f), alpha = 0.14f)
        if (open) {
            rotate(-8f, Offset(20f, 10f)) {
                translate(0f, -2.5f * bob) {
                    drawRoundRect(Color.White, Offset(8f, -2f), Size(24f, 16f), CornerRadius(2f))
                    drawRoundRect(c.sage, Offset(8f, -2f), Size(24f, 4f), CornerRadius(2f))
                    drawLine(c.sub, Offset(12f, 7f), Offset(26f, 7f), 1.2f, StrokeCap.Round)
                }
            }
        }
        drawRoundRect(box, Offset(0f, 12f), Size(40f, 26f), CornerRadius(3f)); drawRect(Color.White, Offset(16f, 12f), Size(8f, 26f), alpha = 0.5f)
        val lidY = if (open) -6f else 2f
        rotate(if (open) -16f else 0f, Offset(0f, lidY + 12f)) {
            drawRoundRect(lid, Offset(-3f, lidY), Size(46f, 12f), CornerRadius(3f)); drawRect(Color.White, Offset(16f, lidY), Size(8f, 12f), alpha = 0.5f)
            drawPath(Path().apply {
                moveTo(20f, lidY); cubicTo(12f, lidY - 12f, 0f, lidY - 4f, 10f, lidY + 2f)
                moveTo(20f, lidY); cubicTo(28f, lidY - 12f, 40f, lidY - 4f, 30f, lidY + 2f)
            }, c.rose, style = Stroke(3f, cap = StrokeCap.Round))
        }
    }
}

/**
 * Die Gutscheine auf dem Läufer: [count] Päckchen (0 bis 3; ohne offenen Gutschein liegt ein Umschlag flach da), [confirm] einer wartet auf meine
 * Bestätigung (Deckel offen). [idle]: Schlag im Leerlauf (das oberste Päckchen hüpft kurz, der Gutschein hebt sich). Ursprung: die Stelle auf dem
 * Läufer, wo das Päckchen steht (Mitte unten; auf dem Tisch bei 22 in dessen Koordinaten).
 */
internal fun DrawScope.drawLivelyGifts(dark: Boolean, count: Int, confirm: Boolean, idle: Float = 0f) {
    val c = FurnColors(dark)
    val up = -3f * hop(idle)
    when (count.coerceIn(0, 3)) {
        0 -> {
            // Flach auf dem Läufer, etwas vor der Stelle der Päckchen
            drawRoundRect(Color.Black, Offset(-15f, 4f), Size(32f, 3f), CornerRadius(1.5f), alpha = 0.12f)
            drawRoundRect(if (dark) Color(0xFFEDE8FA) else Color.White, Offset(-16f, -7f), Size(32f, 12f), CornerRadius(2f))
            drawPath(Path().apply { moveTo(-16f, -7f); lineTo(0f, 0.5f); lineTo(16f, -7f) }, c.sub.copy(alpha = 0.6f), style = Stroke(1.1f))
            drawPath(heartShape(0f, 0f, 1.8f), c.rose)
        }
        else -> translate(0f, -GIFT_STAND) {
            when (count.coerceIn(1, 3)) {
                1 -> giftBox(c, -24f, -2f + up, 1.2f, c.rose, c.honey, open = confirm, bob = hop(idle))
                2 -> { giftBox(c, -34f, 2f, 1.05f, c.sage, c.rose); giftBox(c, -6f, 8f + up, 0.9f, c.rose, c.honey, open = confirm, bob = hop(idle)) }
                else -> {
                    giftBox(c, -40f, 6f, 0.95f, c.sage, c.rose); giftBox(c, 2f, 10f, 0.85f, c.dusk, c.honey)
                    giftBox(c, -34f, -23f + up, 0.8f, c.rose, c.honey, open = confirm, bob = hop(idle))
                }
            }
        }
    }
}

/** Unterkante des großen Päckchens in seinen eigenen Koordinaten (−2 + 38 × 1,2): so steht es auf dem Ursprung. */
private const val GIFT_STAND = 43.6f

// ---------------------------------------------------------------------------------------------------------------- Spielbrett (Ursprung wie der Tisch, 95 / 622)

/**
 * Das Spielbrett auf dem Tisch: Steine am Rand in Ruhe, ein Umschlag auf dem Brett bei einer Einladung, der eigene Stein schwebt bei „du bist dran“
 * ([hover] 0..1 im Kreis), eine Sanduhr links daneben, wenn die andere Person dran ist ([turn] 0..1 dreht sie einmal um). [idle] Schlag im Leerlauf.
 */
internal fun DrawScope.drawLivelyGameBoard(dark: Boolean, state: BoardGame, hover: Float = 0f, turn: Float = 0f, idle: Float = 0f) {
    val c = FurnColors(dark)
    drawPath(Path().apply { moveTo(25f, 10f); lineTo(64f, 10f); lineTo(70.5f, 30f); lineTo(18.5f, 30f); close() }, c.dusk)
    for (r in 0 until 4) for (col in 0 until 4) {
        val w = 9.2f + r * 0.8f
        val x0 = 26f - r * 1.6f + col * w
        val y0 = 11f + r * 4.7f
        drawPath(
            Path().apply { moveTo(x0 + 0.4f, y0); lineTo(x0 + w - 0.4f, y0); lineTo(x0 + w - 0.2f, y0 + 4.5f); lineTo(x0 + 0.2f, y0 + 4.5f); close() },
            if ((r + col) % 2 == 0) c.rose else c.honey, alpha = 0.92f
        )
    }
    val rosePiece = Color(0xFFD9547E); val violet = Color(0xFF7A52D6)
    fun piece(color: Color, r: Float, at: Offset) { drawCircle(color, r, at); drawCircle(Color.White, 1.2f, Offset(at.x - 1.2f, at.y - 1.2f), alpha = 0.5f) }
    when (state) {
        BoardGame.IDLE -> {
            // Ruhe: die Steine stehen links neben dem Brett auf dem Tisch; ab und zu rückt einer
            val nudge = -2.5f * hop(idle)
            piece(rosePiece, 3.4f, Offset(9f, 26f)); piece(violet, 3.4f, Offset(15f, 21f + nudge))
            piece(rosePiece, 3.4f, Offset(36f, 17f)); piece(violet, 3.8f, Offset(52f, 25f))
        }
        BoardGame.INVITE -> {
            piece(rosePiece, 4f, Offset(36f, 17f)); piece(violet, 4.4f, Offset(52f, 25f))
            // Ein Umschlag mit Herzsiegel liegt auf dem Brett (wippt ab und zu)
            rotate(-8f + 5f * damped(idle, 2f), Offset(44f, 22f)) {
                drawRoundRect(Color.Black, Offset(34f, 12f), Size(22f, 15f), CornerRadius(2f), alpha = 0.14f)
                drawRoundRect(if (dark) Color(0xFFEDE8FA) else Color.White, Offset(33f, 9f), Size(22f, 15f), CornerRadius(2f))
                drawPath(Path().apply { moveTo(33f, 9f); lineTo(44f, 17f); lineTo(55f, 9f) }, c.sub.copy(alpha = 0.6f), style = Stroke(1f))
                drawCircle(c.rose, 3.2f, Offset(44f, 17f)); drawPath(heartShape(44f, 16.8f, 1.3f), Color.White)
            }
        }
        BoardGame.MY_TURN -> {
            piece(rosePiece, 4f, Offset(36f, 17f))
            // Der eigene Stein schwebt über dem Brett und wartet auf den Zug
            val h = 0.5f + 0.5f * sin(hover * 2f * PI.toFloat())
            val lift = 5f + 4f * h
            drawOval(Color.Black.copy(alpha = 0.2f - 0.08f * h), Offset(47.5f + h, 24f), Size(9f - 2f * h, 3f))
            piece(violet, 4.4f, Offset(52f, 25f - lift))
        }
        BoardGame.THEIR_TURN -> {
            piece(rosePiece, 4f, Offset(36f, 17f)); piece(violet, 4.4f, Offset(52f, 25f))
            // Sanduhr links neben dem Brett: die andere Person ist dran (dreht sich ab und zu um, der Sand liegt danach wieder unten)
            val spin = 180f * (turn.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) })
            withTransform({ translate(9f, 11f); rotate(spin, Offset(0f, 9f)) }) {
                drawRoundRect(c.woodDark, Offset(-5f, 0f), Size(10f, 2f), CornerRadius(1f)); drawRoundRect(c.woodDark, Offset(-5f, 16f), Size(10f, 2f), CornerRadius(1f))
                drawPath(Path().apply { moveTo(-4f, 2f); lineTo(4f, 2f); lineTo(0.8f, 9f); lineTo(4f, 16f); lineTo(-4f, 16f); lineTo(-0.8f, 9f); close() }, Color.White.copy(alpha = 0.8f))
                if (turn <= 0f || turn >= 1f) {
                    drawPath(Path().apply { moveTo(-2.5f, 16f); lineTo(2.5f, 16f); lineTo(0f, 12f); close() }, c.honey)
                    drawPath(Path().apply { moveTo(-2.4f, 4f); lineTo(2.4f, 4f); lineTo(0f, 7.5f); close() }, c.honey)
                } else {
                    // Während des Umdrehens liegt der Sand oben und unten gleich
                    drawPath(Path().apply { moveTo(-3f, 16f); lineTo(3f, 16f); lineTo(0f, 13f); close() }, c.honey)
                    drawPath(Path().apply { moveTo(-3f, 2.4f); lineTo(3f, 2.4f); lineTo(0f, 5.5f); close() }, c.honey)
                }
            }
        }
    }
}
