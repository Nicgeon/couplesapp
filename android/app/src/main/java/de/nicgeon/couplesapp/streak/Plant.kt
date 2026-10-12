package de.nicgeon.couplesapp.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Zeichenfläche der Pflanze (Entwurfsmaße aus dem Designkonzept, siehe Baustein „Pflanze“). */
const val PLANT_W = 120f
const val PLANT_H = 150f
/** Unterkante des Topfs in Entwurfskoordinaten - darauf steht die Pflanze, z. B. auf dem Fensterbrett. */
const val PLANT_BASE_Y = 147f

/** Stufe 0 (leerer Topf) bis 6 (üppig, mit Funkeln) nach Anzahl der Streak-Tage. */
fun plantStage(days: Int): Int = when {
    days <= 0 -> 0
    days <= 2 -> 1
    days <= 6 -> 2
    days <= 13 -> 3
    days <= 29 -> 4
    days <= 99 -> 5
    else -> 6
}

/** Erster Streak-Tag der Stufe (0 bis 6); die Stufe darunter endet einen Tag davor. */
fun plantStageStart(stage: Int): Int = listOf(0, 1, 3, 7, 14, 30, 100)[stage.coerceIn(0, 6)]

/** Tage bis zur nächsten Stufe, oder null auf der letzten. */
fun daysToNextStage(days: Int): Pair<Int, String>? = when {
    days < 1 -> 1 - days to t(R.string.streak_der_keimling)
    days < 3 -> 3 - days to t(R.string.streak_die_junge_pflanze)
    days < 7 -> 7 - days to t(R.string.streak_die_knospe)
    days < 14 -> 14 - days to t(R.string.streak_die_erste_bluete)
    days < 30 -> 30 - days to t(R.string.streak_mehrere_blueten)
    days < 100 -> 100 - days to t(R.string.streak_die_funkelnde_fuelle)
    else -> null
}

fun plantDescription(days: Int): String = when (plantStage(days)) {
    0 -> t(R.string.streak_leerer_topf)
    1 -> t(R.string.streak_keimling)
    2 -> t(R.string.streak_junge_pflanze)
    3 -> t(R.string.streak_pflanze_mit_knospe)
    4 -> t(R.string.streak_pflanze_mit_bluete)
    5 -> t(R.string.streak_pflanze_mit_mehreren_blueten)
    else -> t(R.string.streak_ueppig_bluehende_pflanze_mit_funkeln)
}

private class PlantColors(
    val stem: Color, val leaf: Color, val leafDark: Color, val petal: Color, val petal2: Color, val petalDark: Color,
    val center: Color, val spark: Color, val pot: Color, val potDark: Color, val potRim: Color, val soil: Color, val shadow: Float
)

private val LightPlant = PlantColors(
    Color(0xFF4F8A66), Color(0xFF6FB08B), Color(0xFF4F8A66), Color(0xFFD9547E), Color(0xFFE9A23B), Color(0xFF8A2146),
    Color(0xFFFFE9B0), Color(0xFFE9A23B), Color(0xFFC0714A), Color(0xFF8E4E2E), Color(0xFFCF8660), Color(0xFF5A3F30), 0.18f
)
private val DarkPlant = PlantColors(
    Color(0xFF6FAE86), Color(0xFF8CC4A0), Color(0xFF6FAE86), Color(0xFFF28BA8), Color(0xFFF2B75B), Color(0xFFB8325F),
    Color(0xFFFFE9B0), Color(0xFFF5E6B8), Color(0xFFC47A55), Color(0xFF8A4F32), Color(0xFFD68C66), Color(0xFF3A2A22), 0.35f
)

private fun DrawScope.flower(c: Color, center: Color, cx: Float, cy: Float, petal: Float, core: Float) {
    val d = petal * 1.3f
    listOf(0f to -d, d * 0.95f to -d * 0.31f, d * 0.58f to d * 0.81f, -d * 0.58f to d * 0.81f, -d * 0.95f to -d * 0.31f)
        .forEach { (dx, dy) -> drawCircle(c, petal, Offset(cx + dx, cy + dy)) }
    drawCircle(center, core, Offset(cx, cy))
}

private fun DrawScope.sparkle(c: Color, x: Float, y: Float, r: Float) {
    val p = Path().apply {
        moveTo(x, y - r); lineTo(x + r * 0.28f, y - r * 0.28f); lineTo(x + r, y); lineTo(x + r * 0.28f, y + r * 0.28f)
        lineTo(x, y + r); lineTo(x - r * 0.28f, y + r * 0.28f); lineTo(x - r, y); lineTo(x - r * 0.28f, y - r * 0.28f); close()
    }
    drawPath(p, c)
}

private fun DrawScope.leaf(c: Color, vararg pts: Float) {
    // pts: startX, startY, c1x, c1y, c2x, c2y, endX, endY, c3x, c3y, c4x, c4y (zwei Kurven)
    val p = Path().apply {
        moveTo(pts[0], pts[1])
        cubicTo(pts[2], pts[3], pts[4], pts[5], pts[6], pts[7])
        cubicTo(pts[8], pts[9], pts[10], pts[11], pts[0], pts[1])
        close()
    }
    drawPath(p, c)
}

/** Zeichnet die Pflanze in der 120 x 150-Fläche; (0|0) ist die linke obere Ecke. */
fun DrawScope.drawPlant(stage: Int, dark: Boolean) {
    val c = if (dark) DarkPlant else LightPlant
    val stroke = { w: Float -> Stroke(w, cap = StrokeCap.Round) }
    drawOval(Color.Black.copy(alpha = c.shadow), Offset(26f, 142f), Size(68f, 8f))

    if (stage >= 5) {
        drawPath(Path().apply { moveTo(58f, 100f); cubicTo(50f, 86f, 42f, 76f, 36f, 66f) }, c.stem, style = stroke(3f))
        drawPath(Path().apply { moveTo(62f, 98f); cubicTo(72f, 84f, 80f, 72f, 86f, 62f) }, c.stem, style = stroke(3f))
        flower(c.petal, c.center, 36f, 64f, 6f, 4.5f)
        flower(c.petal2, c.center, 86f, 60f, 6f, 4.5f)
    }
    if (stage == 1) {
        drawPath(Path().apply { moveTo(60f, 108f); cubicTo(60f, 100f, 60f, 94f, 60f, 88f) }, c.stem, style = stroke(4f))
        leaf(c.leaf, 60f, 90f, 48f, 90f, 42f, 82f, 42f, 74f, 52f, 74f, 59f, 80f)
        leaf(c.leafDark, 60f, 88f, 72f, 88f, 78f, 80f, 78f, 72f, 68f, 72f, 61f, 78f)
    }
    if (stage >= 2) {
        drawPath(Path().apply { moveTo(60f, 108f); cubicTo(58f, 90f, 62f, 70f, 60f, 52f) }, c.stem, style = stroke(4f))
        leaf(c.leaf, 60f, 100f, 46f, 102f, 36f, 96f, 34f, 86f, 46f, 84f, 58f, 90f)
        leaf(c.leafDark, 60f, 86f, 74f, 88f, 84f, 82f, 86f, 72f, 74f, 70f, 62f, 76f)
        leaf(c.leaf, 60f, 72f, 48f, 72f, 40f, 66f, 40f, 56f, 50f, 56f, 59f, 62f)
    }
    if (stage == 3) {
        drawPath(Path().apply { moveTo(60f, 54f); cubicTo(50f, 48f, 52f, 34f, 60f, 28f); cubicTo(68f, 34f, 70f, 48f, 60f, 54f) }, c.petal)
        drawPath(Path().apply { moveTo(60f, 54f); cubicTo(56f, 46f, 56f, 38f, 60f, 32f) }, c.petalDark, style = Stroke(1.6f, cap = StrokeCap.Round))
        drawPath(
            Path().apply { moveTo(52f, 56f); cubicTo(54f, 50f, 58f, 52f, 60f, 56f); cubicTo(62f, 52f, 66f, 50f, 68f, 56f); cubicTo(64f, 58f, 56f, 58f, 52f, 56f) },
            c.leafDark
        )
    }
    if (stage >= 4) flower(c.petal, c.center, 60f, 40f, 9f, 6.5f)
    if (stage >= 6) {
        sparkle(c.spark, 22f, 36f, 6f); sparkle(c.spark, 100f, 30f, 5f)
        sparkle(c.spark, 94f, 92f, 4f); sparkle(c.spark, 60f, 8f, 4.5f)
    }

    // Topf
    drawPath(
        Path().apply { moveTo(32f, 110f); lineTo(88f, 110f); lineTo(82f, 144f); quadraticTo(81f, 147f, 78f, 147f); lineTo(42f, 147f); quadraticTo(39f, 147f, 38f, 144f); close() },
        c.pot
    )
    drawPath(Path().apply { moveTo(44f, 124f); quadraticTo(60f, 130f, 76f, 124f) }, c.potDark.copy(alpha = 0.6f), style = stroke(2f))
    drawRoundRect(c.potRim, Offset(28f, 104f), Size(64f, 12f), CornerRadius(5f))
    drawOval(c.soil, Offset(32f, 103f), Size(56f, 6f))
}

/** Die Pflanze als eigenständiges Bild (Streak-Blatt, Liste). */
@Composable
fun PlantImage(days: Int, modifier: Modifier = Modifier) {
    val dark = CouplesTheme.extras.isDark
    val stage = plantStage(days)
    androidx.compose.foundation.Canvas(
        modifier.aspectRatio(PLANT_W / PLANT_H).semantics { contentDescription = plantDescription(days) }
    ) {
        val k = size.width / PLANT_W
        scale(k, k, pivot = Offset.Zero) { drawPlant(stage, dark) }
    }
}
