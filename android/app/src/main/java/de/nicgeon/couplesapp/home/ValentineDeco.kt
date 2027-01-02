package de.nicgeon.couplesapp.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

// Dekoration zum Valentinstag (Entwurf „Valentinstag im Zuhause“): Herzgirlande, Papierherzen an Fenster und Kühlschrank; am Tag selbst dazu Rosenblätter, eine Vase
// mit Rosen auf dem Küchentisch und Haarreife mit Herzen. Alles steht still, nichts blinkt. Gezeichnet in Entwurfskoordinaten der Szenen (390 × 768);
// wann was hängt, steht in SeasonDeco.

private class Love(dark: Boolean) {
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val deep = if (dark) Color(0xFFC2456E) else Color(0xFFB8325F)
    val blush = if (dark) Color(0xFFE9B3C6) else Color(0xFFF6B9CB)
    val cream = if (dark) Color(0xFFF1E3E8) else Color(0xFFFFF6F2)
    val string = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)
    val leaf = if (dark) Color(0xFF6FA585) else Color(0xFF4F8A66)
}

private val heart: Path by lazy { Path().apply { moveTo(0f, 10f); cubicTo(-15f, 0f, -11f, -12f, 0f, -5f); cubicTo(11f, -12f, 15f, 0f, 0f, 10f); close() } }
private val halfHeart: Path by lazy { Path().apply { moveTo(0f, 10f); cubicTo(-15f, 0f, -11f, -12f, 0f, -5f); close() } }

private fun DrawScope.heartAt(x: Float, y: Float, k: Float, rot: Float, col: Color, fold: Boolean = false, alpha: Float = 1f) =
    withTransform({ translate(x, y); rotate(rot, Offset.Zero); scale(k, k, Offset.Zero) }) {
        drawPath(heart, col, alpha = alpha)
        if (fold) drawPath(halfHeart, Color.White, alpha = 0.20f)
    }

/** Girlande aus gefalteten Papierherzen; in der Küche endet sie vor dem Wandregal */
internal fun DrawScope.drawHeartGarland(dark: Boolean, kitchen: Boolean = false) {
    val c = Love(dark)
    val x0 = -6f; val x1 = if (kitchen) 262f else 396f; val xm = (x0 + x1) / 2f; val sag = if (kitchen) 186f else 192f
    drawPath(Path().apply { moveTo(x0, 142f); quadraticTo(xm, sag, x1, 142f) }, c.string, alpha = 0.8f, style = Stroke(1.6f, cap = StrokeCap.Round))
    if (kitchen) drawCircle(c.string, 2.4f, Offset(x1, 142f))
    val cols = listOf(c.rose, c.blush, c.deep, c.cream)
    val drops = if (kitchen) listOf(8f, 16f, 7f, 15f, 7f, 16f, 8f) else listOf(8f, 16f, 7f, 18f, 9f, 6f, 9f, 18f, 7f, 16f, 8f)
    val n = drops.size
    for (i in drops.indices) {
        val k = if (drops[i] > 12f) 1f else 0.85f
        val t = 0.05f + i * (0.90f / (n - 1)); val u = 1f - t
        val x = u * u * x0 + 2f * t * u * xm + t * t * x1
        val y = u * u * 142f + 2f * t * u * sag + t * t * 142f
        drawLine(c.string, Offset(x, y), Offset(x, y + drops[i]), 1.1f, alpha = 0.7f)
        heartAt(x, y + drops[i] + 5f * k, k, if (i % 2 == 0) -5f else 5f, cols[i % cols.size], fold = true)
    }
}

/** Ein Papierherz auf der Scheibe: Mitte und Größe. */
internal class PaperHeart(val x: Float, val y: Float, val k: Float)

/** Wohnzimmer: in den Koordinaten des alten Fensters (siehe `withWindow`), die Pflanze unten links bleibt frei. */
internal val WINDOW_HEARTS_LIVING = listOf(PaperHeart(164f, 176f, 0.9f), PaperHeart(236f, 182f, 1f), PaperHeart(222f, 246f, 0.85f), PaperHeart(240f, 268f, 0.7f))
internal val WINDOW_HEARTS_KITCHEN = listOf(PaperHeart(280f, 226f, 1f), PaperHeart(298f, 244f, 0.75f), PaperHeart(346f, 290f, 0.9f), PaperHeart(362f, 272f, 0.7f))

/** Herzen aus Papier auf der Fensterscheibe */
internal fun DrawScope.drawWindowHearts(dark: Boolean, points: List<PaperHeart>) {
    val c = Love(dark)
    points.forEachIndexed { i, h -> heartAt(h.x, h.y, h.k, if (i % 2 == 0) -8f else 7f, listOf(c.rose, c.cream, c.blush)[i % 3], fold = true, alpha = 0.95f) }
}

private class Petal(val x: Float, val y: Float, val rot: Float, val k: Float = 1f)
private val petal: Path by lazy { Path().apply { moveTo(0f, 6f); cubicTo(-8f, 3f, -8f, -5f, -2f, -5f); quadraticTo(0f, -2.5f, 2f, -5f); cubicTo(8f, -5f, 8f, 3f, 0f, 6f); close() } }

private val PETALS_LIVING = listOf(
    Petal(168f, 620f, 20f), Petal(196f, 612f, -40f, 0.85f), Petal(226f, 636f, 70f), Petal(182f, 664f, -15f, 1.1f), Petal(214f, 676f, 35f), Petal(246f, 664f, -60f, 0.9f),
    Petal(154f, 690f, 50f, 0.9f), Petal(262f, 700f, 15f, 1.1f), Petal(296f, 684f, -30f), Petal(232f, 722f, 80f, 0.9f), Petal(180f, 728f, -50f), Petal(318f, 714f, 40f, 0.85f), Petal(30f, 636f, 25f, 0.9f), Petal(64f, 628f, -35f)
)
private val PETALS_KITCHEN = listOf(
    Petal(150f, 592f, 20f), Petal(184f, 604f, -40f, 0.85f), Petal(222f, 590f, 70f), Petal(250f, 606f, -15f), Petal(60f, 742f, 35f), Petal(176f, 748f, -60f, 0.9f), Petal(232f, 754f, 50f), Petal(336f, 748f, 15f), Petal(28f, 612f, -30f, 0.9f), Petal(368f, 620f, 40f, 0.9f)
)

internal fun DrawScope.drawPetals(dark: Boolean, kitchen: Boolean) {
    val c = Love(dark)
    (if (kitchen) PETALS_KITCHEN else PETALS_LIVING).forEachIndexed { i, p ->
        withTransform({ translate(p.x, p.y); rotate(p.rot, Offset.Zero); scale(p.k * 0.95f, p.k * 0.8f, Offset.Zero) }) {
            drawPath(petal, Color.Black, alpha = 0.10f, style = Stroke(1.6f)); drawPath(petal, listOf(c.rose, c.deep, c.blush)[i % 3])
        }
    }
}

/** Vase mit drei Rosen, Fußpunkt (0|0) */
internal fun DrawScope.drawRoses(dark: Boolean) {
    val c = Love(dark)
    ellipse(Color.Black, 0f, 0f, 17f, 3.4f, alpha = if (dark) 0.35f else 0.16f)
    for ((x, y, r) in listOf(Triple(-15f, -60f, -6f), Triple(15f, -58f, 6f), Triple(0f, -70f, 0f))) {
        drawPath(Path().apply { moveTo(r * 0.3f, -24f); quadraticTo(r * 0.6f, -44f, x, y) }, c.leaf, style = Stroke(2.4f, cap = StrokeCap.Round))
    }
    for ((x, y, rot) in listOf(Triple(-12f, -40f, -40f), Triple(12f, -38f, 40f), Triple(2f, -50f, 25f)))
        withTransform({ translate(x, y); rotate(rot, Offset.Zero) }) { drawOval(c.leaf, Offset(-3.6f, -8f), Size(7.2f, 14f)) }
    fun rose(x: Float, y: Float, k: Float, a: Color, b: Color) = withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
        drawCircle(a, 9.5f, Offset(0f, 0f)); drawCircle(a, 6.5f, Offset(-5.5f, 3f)); drawCircle(a, 6.5f, Offset(5.5f, 3f))
        drawPath(Path().apply { moveTo(-5.5f, 0.5f); cubicTo(-5f, -6.5f, 5.5f, -6.5f, 5.2f, 0f); cubicTo(5f, 4.5f, -2.6f, 4.5f, -2.4f, 0.4f); cubicTo(-2.2f, -2.2f, 2f, -2.4f, 2f, 0f) }, b, style = Stroke(1.9f, cap = StrokeCap.Round))
    }
    rose(-15f, -62f, 0.95f, c.rose, c.deep); rose(15f, -60f, 0.95f, c.blush, c.rose); rose(0f, -73f, 1.05f, c.deep, c.blush)
    drawPath(Path().apply { moveTo(-8f, -32f); lineTo(8f, -32f); cubicTo(7f, -24f, 14f, -18f, 13f, -8f); cubicTo(12f, -1f, 8f, 0f, 0f, 0f); cubicTo(-8f, 0f, -12f, -1f, -13f, -8f); cubicTo(-14f, -18f, -7f, -24f, -8f, -32f); close() }, c.cream)
    rr(Color.Black, -9f, -33f, 18f, 3.6f, 1.8f, alpha = 0.10f)
    heartAt(0f, -12f, 0.62f, 0f, c.rose)
}

/** Haarreif mit zwei Herzen, Fußpunkt wie beim Partyhut */
internal fun DrawScope.drawHeartBand(x: Float, y: Float, dark: Boolean, k: Float, rot: Float) {
    val c = Love(dark)
    withTransform({ translate(x, y); rotate(rot, Offset.Zero); scale(k, k, Offset.Zero) }) {
        drawPath(Path().apply { moveTo(-19f, 5f); quadraticTo(0f, -7f, 19f, 5f) }, c.deep, style = Stroke(4f, cap = StrokeCap.Round))
        for (s in listOf(-1f, 1f)) {
            drawLine(c.deep, Offset(s * 6f, -2f), Offset(s * 8.5f, -13f), 2.2f, StrokeCap.Round)
            heartAt(s * 9f, -19f, 0.85f, s * 12f, c.rose, fold = true)
        }
    }
}

/** Herzen als Magnete am Kühlschrank */
internal fun DrawScope.drawFridgeHearts(dark: Boolean) {
    val c = Love(dark)
    heartAt(54f, 300f, 0.8f, -10f, c.rose, fold = true)
    heartAt(68f, 314f, 0.6f, 12f, c.blush, fold = true)
    heartAt(50f, 328f, 0.55f, 8f, c.deep, fold = true)
}
