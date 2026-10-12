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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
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

fun plantDescription(days: Int, wilt: Int = 0): String = when {
    wilt == 3 -> t(R.string.streak_zerfallen)
    wilt in 1..2 -> t(if (wilt == 1) R.string.streak_welkt else R.string.streak_welkt_stark, basePlantDescription(days))
    else -> basePlantDescription(days)
}

private fun basePlantDescription(days: Int): String = when (plantStage(days)) {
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

/** Welk: Grün wird olivbraun, Blüten blassen aus (Entwurf: Baustein Pflanze, Welken). */
private fun PlantColors.wilted(dark: Boolean, wilt: Int): PlantColors {
    if (wilt <= 0 || wilt > 2) return this
    val t = if (wilt == 1) 0.35f else 0.7f
    val brown = if (dark) Color(0xFFA68B5B) else Color(0xFF8A6A3A)
    val dry = if (dark) Color(0xFFB59A78) else Color(0xFF9C7C58)
    return PlantColors(
        lerp(stem, brown, t), lerp(leaf, brown, t), lerp(leafDark, brown, t), lerp(petal, dry, t), lerp(petal2, dry, t),
        lerp(petalDark, brown, t), lerp(center, brown, t * 0.6f), spark, pot, potDark, potRim, soil, shadow
    )
}

/**
 * Zeichnet die Pflanze in der 120 x 150-Fläche; (0|0) ist die linke obere Ecke. [wilt]: 0 gesund, 1 welkt, 2 welkt stark,
 * 3 zerfallen (nur Staub im Topf).
 */
fun DrawScope.drawPlant(stage: Int, dark: Boolean, wilt: Int = 0) {
    val base = if (dark) DarkPlant else LightPlant
    val c = base.wilted(dark, wilt)
    val w = if (wilt in 1..2) wilt else 0
    val stroke = { width: Float -> Stroke(width, cap = StrokeCap.Round) }
    drawOval(Color.Black.copy(alpha = c.shadow), Offset(26f, 142f), Size(68f, 8f))

    if (wilt < 3) {
        rotate(7f * w, Offset(60f, 108f)) {
            // Droop eines Blattes um seinen Ansatzpunkt
            fun droop(deg: Float, x: Float, y: Float, block: DrawScope.() -> Unit) = rotate(deg * w, Offset(x, y)) { block() }

            if (stage >= 5) {
                drawPath(Path().apply { moveTo(58f, 100f); cubicTo(50f, 86f, 42f, 76f, 36f, 66f) }, c.stem, style = stroke(3f))
                drawPath(Path().apply { moveTo(62f, 98f); cubicTo(72f, 84f, 80f, 72f, 86f, 62f) }, c.stem, style = stroke(3f))
                translate(0f, 6f * w) { flower(c.petal, c.center, 36f, 64f, 6f * (1f - 0.1f * w), 4.5f * (1f - 0.1f * w)) }
                translate(0f, 6f * w) { flower(c.petal2, c.center, 86f, 60f, 6f * (1f - 0.1f * w), 4.5f * (1f - 0.1f * w)) }
            }
            if (stage == 1) {
                drawPath(Path().apply { moveTo(60f, 108f); cubicTo(60f, 100f, 60f, 94f, 60f, 88f) }, c.stem, style = stroke(4f))
                droop(-20f, 60f, 90f) { leaf(c.leaf, 60f, 90f, 48f, 90f, 42f, 82f, 42f, 74f, 52f, 74f, 59f, 80f) }
                droop(22f, 60f, 88f) { leaf(c.leafDark, 60f, 88f, 72f, 88f, 78f, 80f, 78f, 72f, 68f, 72f, 61f, 78f) }
            }
            if (stage >= 2) {
                drawPath(Path().apply { moveTo(60f, 108f); cubicTo(58f, 90f, 62f, 70f, 60f, 52f) }, c.stem, style = stroke(4f))
                droop(-22f, 60f, 100f) { leaf(c.leaf, 60f, 100f, 46f, 102f, 36f, 96f, 34f, 86f, 46f, 84f, 58f, 90f) }
                droop(26f, 60f, 86f) { leaf(c.leafDark, 60f, 86f, 74f, 88f, 84f, 82f, 86f, 72f, 74f, 70f, 62f, 76f) }
                droop(-20f, 60f, 72f) { leaf(c.leaf, 60f, 72f, 48f, 72f, 40f, 66f, 40f, 56f, 50f, 56f, 59f, 62f) }
            }
            if (stage == 3) {
                droop(34f, 60f, 54f) {
                    drawPath(Path().apply { moveTo(60f, 54f); cubicTo(50f, 48f, 52f, 34f, 60f, 28f); cubicTo(68f, 34f, 70f, 48f, 60f, 54f) }, c.petal)
                    drawPath(Path().apply { moveTo(60f, 54f); cubicTo(56f, 46f, 56f, 38f, 60f, 32f) }, c.petalDark, style = Stroke(1.6f, cap = StrokeCap.Round))
                    drawPath(
                        Path().apply { moveTo(52f, 56f); cubicTo(54f, 50f, 58f, 52f, 60f, 56f); cubicTo(62f, 52f, 66f, 50f, 68f, 56f); cubicTo(64f, 58f, 56f, 58f, 52f, 56f) },
                        c.leafDark
                    )
                }
            }
            if (stage >= 4) {
                // Der Kopf kippt zur Seite und sinkt
                translate(5f * w, 8f * w) {
                    rotate(34f * w, Offset(60f, 40f)) {
                        val k = 1f - 0.08f * w
                        flower(c.petal, c.center, 60f, 40f, 9f * k, 6.5f * k)
                    }
                }
            }
            if (stage >= 6 && wilt == 0) {
                sparkle(c.spark, 22f, 36f, 6f); sparkle(c.spark, 100f, 30f, 5f)
                sparkle(c.spark, 94f, 92f, 4f); sparkle(c.spark, 60f, 8f, 4.5f)
            }
        }
        // Abgefallene Blütenblätter (stark welk)
        if (wilt == 2 && stage >= 3) {
            rotate(-18f, Offset(38f, 104f)) { drawOval(c.petal, Offset(33f, 101.6f), Size(10f, 4.8f)) }
            rotate(14f, Offset(82f, 103.5f)) { drawOval(c.petal, Offset(77.4f, 101.3f), Size(9.2f, 4.4f)) }
            drawOval(c.petal2, Offset(54.4f, 104.2f), Size(7.2f, 3.6f))
        }
    } else {
        // Zerfallen: Häufchen Staub und ein paar Reste
        val dust = if (dark) Color(0xFF8C7A62) else Color(0xFF9A8468)
        val dustDark = if (dark) Color(0xFF6E5E4B) else Color(0xFF7A6650)
        val dry = if (dark) Color(0xFFB59A78) else Color(0xFF9C7C58)
        drawPath(Path().apply { moveTo(40f, 104f); cubicTo(46f, 94f, 54f, 90f, 60f, 90f); cubicTo(66f, 90f, 74f, 94f, 80f, 104f); cubicTo(70f, 108f, 50f, 108f, 40f, 104f); close() }, dust)
        drawPath(Path().apply { moveTo(48f, 104f); cubicTo(52f, 98f, 57f, 96f, 60f, 96f); cubicTo(64f, 96f, 68f, 98f, 72f, 104f); close() }, dustDark)
        listOf(
            floatArrayOf(30f, 100f, 33f, 98f, 36f, 101f, 33f, 103f), floatArrayOf(86f, 98f, 89f, 100f, 88f, 103f, 85f, 102f),
            floatArrayOf(52f, 88f, 55f, 86f, 57f, 89f, 54f, 90f), floatArrayOf(70f, 86f, 72f, 84f, 75f, 86f, 73f, 88f)
        ).forEach { p ->
            drawPath(Path().apply { moveTo(p[0], p[1]); lineTo(p[2], p[3]); lineTo(p[4], p[5]); lineTo(p[6], p[7]); close() }, dust)
        }
        drawCircle(dust.copy(alpha = 0.7f), 1.6f, Offset(44f, 80f)); drawCircle(dust.copy(alpha = 0.6f), 1.3f, Offset(76f, 74f))
        drawCircle(dust.copy(alpha = 0.5f), 1.1f, Offset(60f, 68f)); drawCircle(dust.copy(alpha = 0.5f), 1f, Offset(34f, 90f))
        drawCircle(dust.copy(alpha = 0.5f), 1.2f, Offset(88f, 86f))
        rotate(-20f, Offset(38f, 105f)) { drawOval(dry, Offset(34.6f, 103.3f), Size(6.8f, 3.4f)) }
        rotate(12f, Offset(83f, 104f)) { drawOval(dry, Offset(80f, 102.5f), Size(6f, 3f)) }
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
fun PlantImage(days: Int, modifier: Modifier = Modifier, wilt: Int = 0) {
    val dark = CouplesTheme.extras.isDark
    val stage = plantStage(days)
    androidx.compose.foundation.Canvas(
        modifier.aspectRatio(PLANT_W / PLANT_H).semantics { contentDescription = plantDescription(days, wilt) }
    ) {
        val k = size.width / PLANT_W
        scale(k, k, pivot = Offset.Zero) { drawPlant(stage, dark, wilt) }
    }
}
