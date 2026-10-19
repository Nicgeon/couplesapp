package de.nicgeon.couplesapp.points

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicgeon.couplesapp.core.theme.CouplesTheme

// Zeichnungen für Punkte und Zubehör (Entwurf „Punkte“, Blätter Sparschwein und Shop). Alles in einem festen Raster gezeichnet und aufs Ziel skaliert:
// das Sparschwein auf 110 x 88, die Münze auf 24 x 24, jedes Zubehör auf 120 x 84.

internal const val PIGGY_W = 110f
internal const val PIGGY_H = 88f
internal const val ITEM_W = 120f
internal const val ITEM_H = 84f

/** Gold der Münze, in hellem und dunklem Thema gleich lesbar. */
internal val COIN_GOLD = Color(0xFFE9A23B)
private val COIN_EDGE = Color(0xFFB9741A)

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha = alpha)

private fun DrawScope.rrect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float, alpha: Float = 1f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r), alpha = alpha)

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -Math.PI / 2 + i * Math.PI / 5
        val x = cx + (r * Math.cos(a)).toFloat()
        val y = cy + (r * Math.sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Eine Münze mit Stern, Mittelpunkt (cx, cy), Radius [r]. */
internal fun DrawScope.drawCoin(cx: Float, cy: Float, r: Float) {
    drawCircle(COIN_GOLD, r, Offset(cx, cy))
    drawCircle(COIN_EDGE, r * 0.7f, Offset(cx, cy), alpha = 0.5f, style = Stroke(width = r * 0.14f))
    drawPath(starPath(cx, cy, r * 0.48f, r * 0.2f), Color.White, alpha = 0.92f)
}

/** Das Sparschwein im 110 x 88 Raster; mit [coin] fällt eine Münze in den Schlitz. */
internal fun DrawScope.drawPiggy(dark: Boolean, coin: Boolean = true) {
    val body = if (dark) Color(0xFFE58BA8) else Color(0xFFF4A6BF)
    val shade = if (dark) Color(0xFFC56A8A) else Color(0xFFE384A5)
    val snout = if (dark) Color(0xFFF5B5C8) else Color(0xFFFBD3E0)
    oval(Color.Black, 55f, 82f, 40f, 5f, alpha = if (dark) 0.35f else 0.16f)
    rrect(shade, 30f, 62f, 11f, 18f, 5f)
    rrect(shade, 68f, 62f, 11f, 18f, 5f)
    drawPath(
        Path().apply { moveTo(16f, 44f); cubicTo(9f, 42f, 7f, 35f, 11f, 32f); cubicTo(13f, 35f, 16f, 36f, 19f, 35f) },
        shade, style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
    oval(body, 53f, 46f, 41f, 31f)
    drawPath(Path().apply { moveTo(66f, 20f); lineTo(82f, 12f); lineTo(82f, 31f); close() }, shade)
    oval(snout, 94f, 50f, 12f, 10f)
    oval(shade, 91f, 50f, 2f, 3f); oval(shade, 98f, 50f, 2f, 3f)
    drawCircle(Color(0xFF251B3A), 2.9f, Offset(80f, 38f)); drawCircle(Color.White, 1f, Offset(79.2f, 37.1f))
    oval(snout, 72f, 52f, 5f, 3.4f, alpha = 0.7f)
    rrect(shade, 36f, 17f, 26f, 5f, 2.5f)
    if (coin) drawCoin(56f, 11f, 9f)
}

/** Das Sparschwein als Bild (mit Seitenverhältnis des Rasters). */
@Composable
fun PiggyBank(modifier: Modifier = Modifier, coin: Boolean = true) {
    val dark = CouplesTheme.extras.isDark
    Canvas(modifier.aspectRatio(PIGGY_W / PIGGY_H)) { scale(size.width / PIGGY_W, size.width / PIGGY_W, pivot = Offset.Zero) { drawPiggy(dark, coin) } }
}

/** Eine kleine Münze als Bild, quadratisch. */
@Composable
fun CoinIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) { scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) { drawCoin(12f, 12f, 10.5f) } }
}

/** Alle Zubehörteile in der Reihenfolge des Shops (müssen zu `PointRules.ITEMS` im Backend passen). */
val ACCESSORY_KEYS = listOf("monstera", "lights", "candles", "rug", "frames", "cushion", "ball", "cactus")

private fun greens(dark: Boolean) = if (dark) Color(0xFF8CC4A0) to Color(0xFF6BA886) else Color(0xFF4F8A66) to Color(0xFF3C6E50)
private fun potColor(dark: Boolean) = if (dark) Color(0xFFD88A5E) else Color(0xFFC0673C)
private val CANDLE_COLORS = listOf(Color(0xFFFFF3DD), Color(0xFFF8DCE5), Color(0xFFE9E0FA))
private val BULBS = listOf(Color(0xFFF2B75B), Color(0xFFF28BA8), Color(0xFFB79CFF), Color(0xFF8CC4A0))

/** Ein Zubehörteil im 120 x 84 Raster (Vorschau im Shop und Vorlage für das Zimmer). Unbekannte Schlüssel (neuere Server-Version) bleiben leer. */
internal fun DrawScope.drawAccessory(key: String, dark: Boolean, accent: Color) {
    val (g1, g2) = greens(dark)
    val pot = potColor(dark)
    when (key) {
        "monstera" -> {
            drawPath(Path().apply { moveTo(60f, 66f); cubicTo(54f, 46f, 40f, 34f, 24f, 30f); cubicTo(22f, 46f, 34f, 60f, 60f, 66f); close() }, g1)
            drawPath(Path().apply { moveTo(60f, 66f); cubicTo(66f, 42f, 82f, 28f, 98f, 26f); cubicTo(100f, 44f, 84f, 60f, 60f, 66f); close() }, g2)
            drawPath(Path().apply { moveTo(60f, 64f); cubicTo(58f, 40f, 56f, 22f, 60f, 8f); cubicTo(72f, 22f, 72f, 46f, 60f, 64f); close() }, g1)
            drawPath(Path().apply { moveTo(42f, 70f); lineTo(78f, 70f); lineTo(74f, 82f); lineTo(46f, 82f); close() }, pot)
            rrect(pot, 40f, 65f, 40f, 7f, 3f)
        }
        "lights" -> {
            drawPath(Path().apply { moveTo(6f, 22f); quadraticTo(60f, 54f, 114f, 22f) }, Color(0xFF8E83AB), style = Stroke(width = 1.5f))
            for (i in 0 until 7) {
                val x = 14f + i * 16f
                val u = (x - 60f) / 54f
                drawCircle(BULBS[i % BULBS.size], 5f, Offset(x, 22f + 20f * (1f - u * u)))
            }
        }
        "candles" -> {
            rrect(CANDLE_COLORS[0], 30f, 38f, 16f, 36f, 4f); rrect(CANDLE_COLORS[1], 52f, 26f, 16f, 48f, 4f); rrect(CANDLE_COLORS[2], 74f, 44f, 16f, 30f, 4f)
            listOf(38f to 36f, 60f to 24f, 82f to 42f).forEach { (x, y) ->
                drawPath(Path().apply { moveTo(x, y); cubicTo(x - 4f, y - 5f, x - 1f, y - 10f, x, y - 13f); cubicTo(x + 1f, y - 10f, x + 5f, y - 5f, x, y); close() }, Color(0xFFF2B75B))
            }
        }
        "rug" -> {
            oval(accent, 60f, 52f, 48f, 22f, alpha = 0.85f)
            drawOval(Color.White, Offset(24f, 37f), Size(72f, 30f), alpha = 0.8f, style = Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
        }
        "frames" -> {
            rrect(Color(0xFFB8895A), 22f, 20f, 44f, 34f, 3f); rrect(Color(0xFFEADFF7), 26f, 24f, 36f, 26f, 0f)
            drawPath(Path().apply { moveTo(26f, 46f); lineTo(36f, 36f); lineTo(44f, 43f); lineTo(51f, 35f); lineTo(62f, 46f); lineTo(62f, 50f); lineTo(26f, 50f); close() }, Color(0xFFB79CFF))
            withTransform({ rotate(6f, Offset(86f, 50f)) }) { rrect(Color(0xFFB8895A), 72f, 36f, 28f, 28f, 3f); rrect(Color(0xFFF8DCE5), 76f, 40f, 20f, 20f, 0f) }
        }
        "cushion" -> {
            rrect(accent, 26f, 34f, 68f, 34f, 14f)
            drawRoundRect(Color.White, Offset(34f, 40f), Size(52f, 22f), CornerRadius(10f), alpha = 0.7f, style = Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 4f))))
        }
        "ball" -> {
            oval(Color.Black, 60f, 72f, 22f, 4f, alpha = 0.15f)
            drawCircle(Color(0xFFD9547E), 24f, Offset(60f, 48f))
            drawPath(Path().apply { moveTo(38f, 40f); cubicTo(48f, 46f, 72f, 46f, 82f, 40f) }, Color.White, alpha = 0.75f, style = Stroke(width = 3f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(38f, 56f); cubicTo(48f, 50f, 72f, 50f, 82f, 56f) }, Color.White, alpha = 0.75f, style = Stroke(width = 3f, cap = StrokeCap.Round))
        }
        "cactus" -> {
            drawPath(Path().apply { moveTo(56f, 62f); lineTo(56f, 36f); quadraticTo(56f, 30f, 62f, 30f); quadraticTo(68f, 30f, 68f, 36f); lineTo(68f, 62f); close() }, g1)
            drawPath(Path().apply { moveTo(56f, 48f); lineTo(50f, 48f); quadraticTo(45f, 48f, 45f, 43f); lineTo(45f, 38f) }, g1, style = Stroke(width = 8f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(68f, 42f); lineTo(74f, 42f); quadraticTo(79f, 42f, 79f, 37f); lineTo(79f, 33f) }, g1, style = Stroke(width = 8f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(44f, 66f); lineTo(80f, 66f); lineTo(76f, 78f); lineTo(48f, 78f); close() }, pot)
            rrect(pot, 42f, 61f, 40f, 7f, 3f)
        }
    }
}

/** Ein Zubehörteil als Bild für den Shop. */
@Composable
fun AccessoryArt(key: String, modifier: Modifier = Modifier) {
    val dark = CouplesTheme.extras.isDark
    val accent = if (key == "rug") (if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)) else androidx.compose.material3.MaterialTheme.colorScheme.primary
    Canvas(modifier.aspectRatio(ITEM_W / ITEM_H)) { scale(size.width / ITEM_W, size.width / ITEM_W, pivot = Offset.Zero) { drawAccessory(key, dark, accent) } }
}
