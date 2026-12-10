package de.nicgeon.couplesapp.offline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Die Kerze von „Zusammen offline“ (Roadmap Punkt 29): ein Teelicht im Glas. Die Flamme steht still (kein Flackern, kein Blinken), der Schein
// ist ein ruhiger Verlauf; „Bewegung reduzieren“ ändert hier nichts, es bewegt sich ohnehin nichts.

/** Größe der Zeichnung im eigenen Raster (Mitte unten ist der Fuß des Glases). */
const val CANDLE_W = 24f
const val CANDLE_H = 34f

private val FLAME_OUTER = Color(0xFFF2A93B)
private val FLAME_INNER = Color(0xFFFFE6A3)
private val WICK = Color(0xFF4A3426)

private class CandleColors(val glass: Color, val glassEdge: Color, val wax: Color, val rim: Color, val base: Color, val glow: Color)

private fun candleColors(dark: Boolean) = if (dark) CandleColors(
    glass = Color(0xFF3A3156), glassEdge = Color(0xFF9C8BD0), wax = Color(0xFFFFF4E2), rim = Color(0xFFE9C9D8), base = Color(0xFF8A6448), glow = Color(0xFFF6C36A)
) else CandleColors(
    glass = Color(0xFFF4EEFB), glassEdge = Color(0xFFB7A5DD), wax = Color(0xFFFFFAF1), rim = Color(0xFFF1D3E1), base = Color(0xFFA9764F), glow = Color(0xFFF7C76C)
)

/**
 * Zeichnet das Teelicht mit dem Fuß bei ([cx], [bottom]) in der Größe [scale] (1 = 24 × 34 Einheiten). [lit]: die Flamme brennt und ein stiller
 * Schein liegt dahinter; aus steht nur das Glas mit der Kerze da.
 */
/**
 * Das Teelicht in Entwurfskoordinaten (Mitte des Fußes bei [cx], unten bei [bottom]). [left]: wie viel der Offline-Zeit noch bleibt (1 gerade angezündet):
 * das Wachs brennt herunter. [sway]: Neigung der Flamme in Grad (sie wiegt sich langsam, ohne Flackern und ohne heller zu werden).
 */
fun DrawScope.drawTeaLight(cx: Float, bottom: Float, scale: Float, lit: Boolean, dark: Boolean, left: Float = 1f, sway: Float = 0f) {
    val c = candleColors(dark)
    translate(cx - CANDLE_W / 2f * scale, bottom - CANDLE_H * scale) {
        scale(scale, scale, pivot = Offset.Zero) {
            // Das Wachs sinkt mit der verbleibenden Zeit (oben bei y 18, fast herunter bei 26)
            val top = 18f + (1f - left.coerceIn(0f, 1f)) * 8f
            if (lit) {
                // Schein: ein weicher Kreis um die Flamme, gleich hell, wandert nur mit dem Wachs
                drawCircle(
                    Brush.radialGradient(listOf(c.glow.copy(alpha = if (dark) 0.42f else 0.34f), c.glow.copy(alpha = 0f)), center = Offset(12f, top - 6f), radius = 22f),
                    radius = 22f, center = Offset(12f, top - 6f)
                )
            }
            // Fuß aus Holz
            drawRoundRect(c.base, Offset(2f, 31f), Size(20f, 3f), CornerRadius(1.5f))
            // Glas
            drawRoundRect(c.glass, Offset(3f, 14f), Size(18f, 18f), CornerRadius(3f))
            // Kerze im Glas: Wachs mit rosé Rand
            drawRoundRect(c.wax, Offset(5f, top), Size(14f, 30f - top), CornerRadius(2f))
            drawRoundRect(c.rim, Offset(5f, top), Size(14f, 2.4f), CornerRadius(1.2f))
            drawRoundRect(c.glassEdge, Offset(3f, 14f), Size(18f, 18f), CornerRadius(3f), style = Stroke(1.2f))
            // Docht
            drawLine(WICK, Offset(12f, top + 0.2f), Offset(12f, top - 3.2f), strokeWidth = 1.2f)
            if (lit) rotate(sway, Offset(12f, top - 3f)) { translate(0f, top - 18f) {
                val outer = Path().apply {
                    moveTo(12f, 3f); cubicTo(14.8f, 6.6f, 15.6f, 9.6f, 15.2f, 11.6f); cubicTo(14.8f, 13.6f, 13.4f, 14.8f, 12f, 14.8f)
                    cubicTo(10.6f, 14.8f, 9.2f, 13.6f, 8.8f, 11.6f); cubicTo(8.4f, 9.6f, 9.2f, 6.6f, 12f, 3f); close()
                }
                drawPath(outer, FLAME_OUTER)
                val inner = Path().apply {
                    moveTo(12f, 7.6f); cubicTo(13.4f, 9.4f, 13.8f, 11f, 13.5f, 12.2f); cubicTo(13.2f, 13.3f, 12.6f, 13.9f, 12f, 13.9f)
                    cubicTo(11.4f, 13.9f, 10.8f, 13.3f, 10.5f, 12.2f); cubicTo(10.2f, 11f, 10.6f, 9.4f, 12f, 7.6f); close()
                }
                drawPath(inner, FLAME_INNER)
            } }
            // Lichtkante am Glas
            drawLine(Color.White.copy(alpha = if (dark) 0.25f else 0.7f), Offset(5.4f, 16.5f), Offset(5.4f, 27f), strokeWidth = 1f)
        }
    }
}

/** Das Teelicht als eigenes Bild (Seite, Karten): [size] ist die Höhe, die Breite folgt dem Raster. */
@Composable
fun TeaLight(lit: Boolean, dark: Boolean, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = size * (CANDLE_W / CANDLE_H) * 1.6f, height = size)) {
        val s = this.size.height / CANDLE_H
        drawTeaLight(this.size.width / 2f, this.size.height, s, lit, dark)
    }
}

/** Symbol der Kerze im 24er Raster für Zeilen, Heute-Karte und Zeitleiste (gefüllt, mit ausgespartem Glas). */
object OfflineIcons {
    val Candle: ImageVector by lazy {
        ImageVector.Builder("Candle", 24.dp, 24.dp, 24f, 24f).apply {
            // Flamme
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f); curveTo(13.9f, 4.4f, 14.6f, 6.2f, 14.4f, 7.6f); curveTo(14.2f, 8.9f, 13.2f, 9.8f, 12f, 9.8f)
                curveTo(10.8f, 9.8f, 9.8f, 8.9f, 9.6f, 7.6f); curveTo(9.4f, 6.2f, 10.1f, 4.4f, 12f, 2f); close()
            }
            // Glas als Rahmen (außen minus innen)
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(7f, 11f); lineTo(17f, 11f); arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 12.5f); lineTo(18.5f, 19.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 17f, 21f); lineTo(7f, 21f); arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 19.5f); lineTo(5.5f, 12.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 7f, 11f); close()
                moveTo(7.5f, 13f); lineTo(16.5f, 13f); lineTo(16.5f, 19f); lineTo(7.5f, 19f); close()
            }
            // Wachs im Glas
            path(fill = SolidColor(Color.Black)) { moveTo(9f, 15f); lineTo(15f, 15f); lineTo(15f, 17.5f); lineTo(9f, 17.5f); close() }
            // Fuß
            path(fill = SolidColor(Color.Black)) { moveTo(4.5f, 21.5f); lineTo(19.5f, 21.5f); lineTo(19.5f, 23f); lineTo(4.5f, 23f); close() }
        }.build()
    }
}
