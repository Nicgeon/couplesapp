package de.nicgeon.couplesapp.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private class StickColors(
    val wood: Color, val woodDark: Color, val ribbon: Color, val leaf: Color, val leafDark: Color,
    val petal: Color, val petal2: Color, val petalDark: Color, val center: Color, val spark: Color
)

private val LightStick = StickColors(
    Color(0xFF9A6B47), Color(0xFF6E4A2E), Color(0xFFD9547E), Color(0xFF6FB08B), Color(0xFF4F8A66),
    Color(0xFFD9547E), Color(0xFFE9A23B), Color(0xFF8A2146), Color(0xFFFFE9B0), Color(0xFFE9A23B)
)
private val DarkStick = StickColors(
    Color(0xFFC9A07E), Color(0xFF8C6A4E), Color(0xFFF2B75B), Color(0xFF8CC4A0), Color(0xFF6FAE86),
    Color(0xFFF28BA8), Color(0xFFF2B75B), Color(0xFFB8325F), Color(0xFFFFE9B0), Color(0xFFF5E6B8)
)

private fun DrawScope.blossom(petal: Color, center: Color, cx: Float, cy: Float, r: Float, core: Float) {
    val d = r * 1.33f
    listOf(0f to -d, d * 0.95f to -d * 0.31f, d * 0.58f to d * 0.81f, -d * 0.58f to d * 0.81f, -d * 0.95f to -d * 0.31f)
        .forEach { (dx, dy) -> drawCircle(petal, r, Offset(cx + dx, cy + dy)) }
    drawCircle(center, core, Offset(cx, cy))
}

private fun DrawScope.sparkle(c: Color, x: Float, y: Float, r: Float) {
    val k = r * 0.28f
    drawPath(Path().apply {
        moveTo(x, y - r); lineTo(x + k, y - k); lineTo(x + r, y); lineTo(x + k, y + k)
        lineTo(x, y + r); lineTo(x - k, y + k); lineTo(x - r, y); lineTo(x - k, y - k); close()
    }, c)
}

/** Das Stöckchen mit dem abgebrochenen Pflanzenstück der [stage] (1 bis 6) in der 120 x 120-Fläche (Entwurf: Baustein Stöckchen). */
fun DrawScope.drawStick(stage: Int, dark: Boolean) {
    val c = if (dark) DarkStick else LightStick
    val stroke = { w: Float -> Stroke(w, cap = StrokeCap.Round) }
    drawPath(Path().apply { moveTo(18f, 108f); cubicTo(38f, 86f, 60f, 62f, 84f, 38f) }, c.wood, style = stroke(7f))
    drawPath(Path().apply { moveTo(46f, 78f); cubicTo(52f, 80f, 58f, 78f, 62f, 72f) }, c.wood, style = stroke(4f))
    drawPath(Path().apply { moveTo(26f, 100f); lineTo(29f, 95f) }, c.woodDark, style = stroke(2f))
    drawPath(Path().apply { moveTo(76f, 44f); lineTo(86f, 50f); moveTo(74f, 48f); lineTo(84f, 54f) }, c.ribbon, style = stroke(3f))
    translate(90f, 30f) {
        when {
            stage <= 1 -> {
                drawPath(Path().apply { moveTo(0f, 8f); cubicTo(-9f, 8f, -13f, 2f, -13f, -4f); cubicTo(-6f, -4f, -1f, 0f, 0f, 8f); close() }, c.leaf)
                drawPath(Path().apply { moveTo(0f, 6f); cubicTo(9f, 6f, 13f, 0f, 13f, -6f); cubicTo(6f, -6f, 1f, -2f, 0f, 6f); close() }, c.leafDark)
            }
            stage == 2 -> {
                drawPath(Path().apply { moveTo(0f, 8f); cubicTo(-12f, 10f, -20f, 4f, -22f, -4f); cubicTo(-11f, -6f, -1f, 0f, 0f, 8f); close() }, c.leaf)
                drawPath(Path().apply { moveTo(0f, 4f); cubicTo(12f, 6f, 20f, 0f, 22f, -8f); cubicTo(11f, -10f, 1f, -4f, 0f, 4f); close() }, c.leafDark)
            }
            stage == 3 -> {
                drawPath(Path().apply { moveTo(0f, 8f); cubicTo(-9f, 3f, -7f, -10f, 0f, -16f); cubicTo(7f, -10f, 9f, 3f, 0f, 8f); close() }, c.petal)
                drawPath(Path().apply { moveTo(0f, 8f); cubicTo(-4f, 1f, -4f, -6f, 0f, -12f) }, c.petalDark, style = Stroke(1.4f, cap = StrokeCap.Round))
            }
            else -> {
                if (stage >= 5) blossom(c.petal2, c.center, -14f, 12f, 5.2f, 3.8f)
                blossom(c.petal, c.center, 0f, 0f, 7.5f, 5.5f)
                if (stage >= 6) {
                    sparkle(c.spark, -18f, -22f, 6f); sparkle(c.spark, 20f, -18f, 5f)
                }
            }
        }
    }
}

/** Beschreibung für Bildschirmleser, passend zur abgebrochenen Stufe. */
fun stickDescription(stage: Int): String = t(R.string.pet_stick_description, when (stage) {
    1 -> t(R.string.streak_keimling)
    2 -> t(R.string.streak_junge_pflanze)
    3 -> t(R.string.streak_pflanze_mit_knospe)
    4 -> t(R.string.streak_pflanze_mit_bluete)
    else -> t(R.string.streak_pflanze_mit_mehreren_blueten)
})

@Composable
fun StickImage(stage: Int, modifier: Modifier = Modifier) {
    val dark = CouplesTheme.extras.isDark
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = stickDescription(stage) }) {
        val k = size.width / 120f
        scale(k, k, pivot = Offset.Zero) { drawStick(stage, dark) }
    }
}
