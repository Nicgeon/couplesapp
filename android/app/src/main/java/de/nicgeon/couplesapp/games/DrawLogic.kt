package de.nicgeon.couplesapp.games

import androidx.compose.ui.graphics.Color

/** Das Zeichenraster: 16 × 16 Pixel, jeder Pixel ein Zeichen `0`–`f` (Farbe aus [PIXEL_COLORS]), `0` ist das weiße Blatt. */
object PixelArt {
    const val SIZE = 16
    const val CELLS = SIZE * SIZE
    const val BLANK = '0'
    const val DIGITS = "0123456789abcdef"
    /** Der Server verlangt mindestens so viele bemalte Pixel. */
    const val MIN_PAINTED = 8

    fun blank(): String = BLANK.toString().repeat(CELLS)

    /** Setzt einen Pixel (außerhalb des Rasters ändert sich nichts). */
    fun paint(pixels: String, index: Int, color: Char): String {
        if (index !in 0 until CELLS || pixels.length != CELLS || pixels[index] == color) return pixels
        return pixels.substring(0, index) + color + pixels.substring(index + 1)
    }

    fun painted(pixels: String): Int = pixels.count { it != BLANK }

    fun isValid(pixels: String): Boolean = pixels.length == CELLS && pixels.all { it in DIGITS } && painted(pixels) >= MIN_PAINTED

    fun colorOf(ch: Char): Color = PIXEL_COLORS.getOrElse(DIGITS.indexOf(ch).coerceAtLeast(0)) { PIXEL_COLORS[0] }
}

/** Die Farben des Zeichenblatts: Weiß zuerst (auch der Radierer). Die ersten zwölf stehen in der Palette, der Rest ist für künftige Bilder reserviert. */
val PIXEL_COLORS: List<Color> = listOf(
    Color(0xFFFFFFFF), Color(0xFF1B1B1F), Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFF8E24AA),
    Color(0xFFF48FB1), Color(0xFF795548), Color(0xFF9E9E9E), Color(0xFF81D4FA), Color(0xFF1B5E20), Color(0xFFFFE0B2), Color(0xFF880E4F), Color(0xFF0D47A1)
)

/** Die zwölf Farben, die man wählen kann (Zeichen in der Reihenfolge von [PixelArt.DIGITS]). */
val PALETTE: List<Char> = PixelArt.DIGITS.take(12).toList()
