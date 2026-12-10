package de.nicgeon.couplesapp.thanks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Papier der Zettel in fünf Farben; im Dunkeln gedämpft, damit nichts blendet. */
internal fun paperColor(color: String, dark: Boolean): Color = if (dark) when (color) {
    "rose" -> Color(0xFF4A2A3C)
    "sage" -> Color(0xFF2A4236)
    "sky" -> Color(0xFF243A52)
    "lilac" -> Color(0xFF3A2F63)
    else -> Color(0xFF4A3A2A)
} else when (color) {
    "rose" -> Color(0xFFFBE3EA)
    "sage" -> Color(0xFFE1F1E8)
    "sky" -> Color(0xFFDCEBF7)
    "lilac" -> Color(0xFFECE4FB)
    else -> Color(0xFFFFF3DD)
}

internal fun paperInk(dark: Boolean): Color = if (dark) Color(0xFFF1ECFF) else Color(0xFF251B3A)

private val CORK = Color(0xFFC9955C)
private val CORK_EDGE = Color(0xFF9A6B3A)

/** Lage der Zettel im großen Glas (200 x 230 Raster): x, y, Farbe, Neigung; es werden so viele gezeichnet, wie im Glas liegen (höchstens alle). */
private val BIG_SPOTS = listOf(
    Triple(58f to 172f, "sky", 4f), Triple(100f to 176f, "lilac", -10f), Triple(134f to 170f, "rose", 6f), Triple(58f to 150f, "rose", -14f),
    Triple(92f to 156f, "honey", 9f), Triple(126f to 148f, "sage", -6f), Triple(70f to 124f, "lilac", 12f), Triple(108f to 126f, "sky", -9f),
    Triple(140f to 120f, "honey", 16f), Triple(84f to 100f, "sage", -4f), Triple(118f to 98f, "rose", 8f), Triple(62f to 96f, "honey", -12f),
    Triple(100f to 76f, "sky", 5f), Triple(130f to 78f, "lilac", -7f)
)

/**
 * Das Glas groß (Seite): Einmachglas mit Korken, rosé Schleife und so vielen gefalteten Zetteln, wie im Glas liegen ([papers], höchstens 14). Eine Zahl
 * zeigt es nie. [description] liest der Bildschirmleser.
 */
@Composable
internal fun JarArt(papers: Int, description: String, width: Dp, modifier: Modifier = Modifier) {
    val e = CouplesTheme.extras
    val dark = e.isDark
    val glass = if (dark) Color(0x2EC9D6F0) else Color(0xA6FFFFFF)
    val stroke = if (dark) Color(0xFF5E5394) else Color(0xFFB9AEDB)
    val rose = e.rose
    Canvas(modifier.size(width, width * 1.15f).semantics { contentDescription = description }) {
        val k = size.width / 200f
        scale(k, k, pivot = Offset.Zero) {
            drawOval(Color.Black.copy(alpha = 0.14f), Offset(30f, 215f), Size(140f, 14f))
            drawRoundRect(glass, Offset(36f, 58f), Size(128f, 162f), CornerRadius(26f))
            drawRoundRect(stroke, Offset(36f, 58f), Size(128f, 162f), CornerRadius(26f), style = Stroke(3f))
            BIG_SPOTS.take(papers.coerceIn(0, BIG_SPOTS.size)).forEach { (pos, color, tilt) ->
                val (x, y) = pos
                rotate(tilt, Offset(x + 14f, y + 10f)) {
                    drawRoundRect(paperColor(color, dark), Offset(x, y), Size(28f, 20f), CornerRadius(3f))
                    drawRoundRect(stroke, Offset(x, y), Size(28f, 20f), CornerRadius(3f), style = Stroke(1f))
                    drawLine(stroke.copy(alpha = 0.6f), Offset(x + 5f, y + 7f), Offset(x + 21f, y + 7f), 1.2f)
                    drawLine(stroke.copy(alpha = 0.6f), Offset(x + 5f, y + 12f), Offset(x + 17f, y + 12f), 1.2f)
                }
            }
            if (papers > 0) drawHeart(rose, 110f, 192f, 6f)
            drawLine(Color.White.copy(alpha = if (dark) 0.25f else 0.8f), Offset(50f, 74f), Offset(50f, 194f), 5f)
            drawRoundRect(glass, Offset(52f, 36f), Size(96f, 26f), CornerRadius(8f))
            drawRoundRect(stroke, Offset(52f, 36f), Size(96f, 26f), CornerRadius(8f), style = Stroke(3f))
            drawRoundRect(CORK, Offset(58f, 8f), Size(84f, 32f), CornerRadius(8f))
            drawRoundRect(CORK_EDGE, Offset(58f, 8f), Size(84f, 32f), CornerRadius(8f), style = Stroke(3f))
            drawLine(CORK_EDGE.copy(alpha = 0.5f), Offset(66f, 18f), Offset(134f, 18f), 1.5f)
            drawLine(CORK_EDGE.copy(alpha = 0.5f), Offset(66f, 28f), Offset(134f, 28f), 1.5f)
            drawBow(rose, 100f, 48f, 1f)
        }
    }
}

private fun DrawScope.drawHeart(c: Color, x: Float, y: Float, r: Float) {
    drawPath(Path().apply {
        moveTo(x, y + r * 1.2f)
        cubicTo(x - r * 1.8f, y, x - r, y - r * 1.2f, x, y - r * 0.3f)
        cubicTo(x + r, y - r * 1.2f, x + r * 1.8f, y, x, y + r * 1.2f)
        close()
    }, c)
}

private fun DrawScope.drawBow(c: Color, x: Float, y: Float, k: Float) {
    drawPath(Path().apply {
        moveTo(x, y); cubicTo(x - 10f * k, y - 14f * k, x - 30f * k, y - 12f * k, x - 26f * k, y); cubicTo(x - 23f * k, y + 9f * k, x - 8f * k, y + 4f * k, x, y); close()
        moveTo(x, y); cubicTo(x + 10f * k, y - 14f * k, x + 30f * k, y - 12f * k, x + 26f * k, y); cubicTo(x + 23f * k, y + 9f * k, x + 8f * k, y + 4f * k, x, y); close()
    }, c)
    drawLine(c, Offset(x, y), Offset(x - 12f * k, y + 22f * k), 5f * k)
    drawLine(c, Offset(x, y), Offset(x + 12f * k, y + 22f * k), 5f * k)
    drawCircle(c, 6f * k, Offset(x, y))
}

/** Das Glas der Küche in Objektkoordinaten (Breite [JAR_W], Höhe [JAR_H]): steht auf der Arbeitsplatte. [unread]: ein rosé Zettel lehnt außen am Glas. */
internal const val JAR_W = 48f
internal const val JAR_H = 62f

/** Plätze der Zettel im Glas, von unten nach oben (Lage, Papier, Neigung); das Glas füllt sich in dieser Reihenfolge. */
private val JAR_SPOTS = listOf(
    Triple(7f to 47f, "rose", -15f), Triple(19f to 48f, "honey", 10f), Triple(30f to 46f, "sage", -8f),
    Triple(10f to 40f, "lilac", 12f), Triple(22f to 40f, "sky", -5f), Triple(31f to 38f, "rose", 9f),
    Triple(7f to 32f, "honey", 6f), Triple(18f to 32f, "sage", -11f), Triple(29f to 30f, "lilac", 4f),
    Triple(12f to 24f, "sky", -7f), Triple(24f to 24f, "rose", 12f), Triple(17f to 17f, "honey", -4f)
)

/**
 * [papers]: so viele Zettel liegen sichtbar im Glas (0 bis 12, siehe `SceneLogic.jarPapers`; nie eine Zahl), [unread]: ein neuer Zettel an mich lehnt außen.
 * [drop]: der oberste Zettel fällt gerade hinein (0 = oben, 1 = liegt), der Korken hebt sich dafür. [wobble]: Schlag im Leerlauf (der Korken wackelt,
 * der Zettel außen wippt).
 */
internal fun DrawScope.drawThanksJar(dark: Boolean, unread: Boolean, papers: Int = 7, drop: Float = 1f, wobble: Float = 0f) {
    val glass = if (dark) Color(0x47C9D6F0) else Color(0xB3FFFFFF)
    val stroke = if (dark) Color(0xFF7C70B8) else Color(0xFFB9AEDB)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    // Körper bei x 4 bis 42, y 20 bis 60
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(1f, 57f), Size(44f, 6f))
    drawRoundRect(glass, Offset(4f, 20f), Size(38f, 40f), CornerRadius(9f))
    val n = papers.coerceIn(0, JAR_SPOTS.size)
    for (i in 0 until n) {
        val (pos, color, tilt) = JAR_SPOTS[i]
        val x = pos.first
        var y = pos.second
        if (i == n - 1 && drop < 1f) {
            // Der neue Zettel fällt vom Hals bis an seinen Platz (wird zum Ende langsamer)
            val k = ((drop - 0.12f) / 0.7f).coerceIn(0f, 1f)
            y = 4f + (y - 4f) * (1f - (1f - k) * (1f - k))
        }
        rotate(tilt + if (i == n - 1 && drop < 1f) 40f * (1f - drop) else 0f, Offset(x + 6f, y + 4f)) {
            drawRoundRect(paperColor(color, dark), Offset(x, y), Size(12f, 8f), CornerRadius(1.5f))
            drawRoundRect(stroke, Offset(x, y), Size(12f, 8f), CornerRadius(1.5f), style = Stroke(0.7f))
        }
    }
    if (n >= 3) drawHeart(rose, 29f, 55.5f, 2.5f)
    drawRoundRect(stroke, Offset(4f, 20f), Size(38f, 40f), CornerRadius(9f), style = Stroke(1.5f))
    drawLine(Color.White.copy(alpha = if (dark) 0.35f else 0.85f), Offset(8f, 25f), Offset(8f, 53f), 2f)
    drawRoundRect(glass, Offset(9f, 13f), Size(28f, 8f), CornerRadius(3f))
    drawRoundRect(stroke, Offset(9f, 13f), Size(28f, 8f), CornerRadius(3f), style = Stroke(1.5f))
    // Korken: hebt sich, solange ein Zettel hineinfällt, und wackelt im Leerlauf kurz
    val lift = if (drop < 1f) (if (drop < 0.12f) drop / 0.12f else if (drop > 0.85f) (1f - drop) / 0.15f else 1f) else 0f
    rotate(-18f * lift + 5f * de.nicgeon.couplesapp.home.damped(wobble, 2f), Offset(11f, 14f)) {
        translate(0f, -5f * lift) {
            drawRoundRect(CORK, Offset(11f, 4f), Size(24f, 10f), CornerRadius(3f))
            drawRoundRect(CORK_EDGE, Offset(11f, 4f), Size(24f, 10f), CornerRadius(3f), style = Stroke(1.2f))
        }
    }
    drawBow(rose, 23f, 17f, 0.34f)
    if (unread) {
        // Ein neuer Zettel lehnt außen am Glas
        rotate(12f + 4f * de.nicgeon.couplesapp.home.damped(wobble, 1.5f), Offset(42f, 52f)) {
            drawRoundRect(paperColor("rose", dark), Offset(36f, 34f), Size(13f, 18f), CornerRadius(2f))
            drawRoundRect(rose, Offset(36f, 34f), Size(13f, 18f), CornerRadius(2f), style = Stroke(1.2f))
            drawHeart(rose, 42.5f, 43f, 2.6f)
        }
    }
}
