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

    /**
     * Füllt die zusammenhängende Fläche gleicher Farbe, in der [index] liegt, mit [color] (nur nach oben, unten, links und rechts, nicht schräg). Ist der Pixel
     * schon in der Farbe oder liegt außerhalb, ändert sich nichts.
     */
    fun fill(pixels: String, index: Int, color: Char): String {
        if (index !in 0 until CELLS || pixels.length != CELLS) return pixels
        val from = pixels[index]
        if (from == color) return pixels
        val out = pixels.toCharArray()
        val stack = ArrayDeque<Int>()
        stack.addLast(index)
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            if (out[i] != from) continue
            out[i] = color
            val x = i % SIZE
            val y = i / SIZE
            if (x > 0) stack.addLast(i - 1)
            if (x < SIZE - 1) stack.addLast(i + 1)
            if (y > 0) stack.addLast(i - SIZE)
            if (y < SIZE - 1) stack.addLast(i + SIZE)
        }
        return String(out)
    }

    /** Die Pixel auf der Linie von [from] nach [to] (beide eingeschlossen), damit schnelles Ziehen keine Lücken lässt. */
    fun line(from: Int, to: Int): List<Int> {
        if (from !in 0 until CELLS || to !in 0 until CELLS) return listOfNotNull(to.takeIf { it in 0 until CELLS })
        val x0 = from % SIZE
        val y0 = from / SIZE
        val dx = to % SIZE - x0
        val dy = to / SIZE - y0
        val steps = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
        if (steps == 0) return listOf(to)
        return (0..steps).map { k ->
            val x = x0 + Math.round(dx * k / steps.toFloat())
            val y = y0 + Math.round(dy * k / steps.toFloat())
            y * SIZE + x
        }.distinct()
    }

    /** Das Blatt hat etwas Gemaltes (dann fragt Zurück vor dem Verwerfen). */
    fun hasInk(pixels: String): Boolean = painted(pixels) > 0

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

/** Die zwölf Farben des Zeichnens ohne Weiß (das ist der Radierer): `1` bis `c`, in zwei Reihen zu sechs. */
val FOCUS_PALETTE: List<Char> = PixelArt.DIGITS.substring(1, 13).toList()

/** Das Werkzeug im Zeichenmodus. */
enum class DrawTool { BRUSH, ERASER, FILL }

/** Setzt [tool] mit der Farbe [color] auf [index] (Radierer malt weiß, Füllen füllt die Fläche, Pinsel malt einen Pixel). */
fun applyTool(tool: DrawTool, pixels: String, index: Int, color: Char): String = when (tool) {
    DrawTool.BRUSH -> PixelArt.paint(pixels, index, color)
    DrawTool.ERASER -> PixelArt.paint(pixels, index, PixelArt.BLANK)
    DrawTool.FILL -> PixelArt.fill(pixels, index, color)
}

/**
 * Wie viele Punkte die letzte Runde gebracht hat, aus meiner Sicht (`mine`, `theirs`): Wer errät, bekommt 4 minus die Zahl der Versuche (3, 2 oder 1), wer
 * gezeichnet hat, einen Punkt. Nicht erraten bringt nichts. Es sind dieselben Regeln wie im Server (`DrawGuess`).
 */
fun drawDeltas(solved: Boolean, guesses: Int, drawer: Int, mySeat: Int, maxGuesses: Int = 3): Pair<Int, Int> {
    if (!solved) return 0 to 0
    val guesserPoints = (maxGuesses + 1 - guesses).coerceAtLeast(0)
    val mine = if (drawer == mySeat) 1 else guesserPoints
    val theirs = if (drawer == mySeat) guesserPoints else 1
    return mine to theirs
}
