package de.nicgeon.couplesapp.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import de.nicgeon.couplesapp.core.theme.CouplesExtras

// Die sechs Sessel des Shops (Entwurf „Shop-Erweiterung“), gezeichnet im 140 x 200 großen Feld, in dem der Klassiker immer stand (Ursprung CHAIR_X|430).

/** Wie tief das Haustier im Sessel sitzt, gegenüber dem Klassiker: der Sitzsack sinkt ein, der Schaukelstuhl hat eine Decke. */
internal fun chairPetDy(model: String): Float = when (model) {
    "beanbag" -> 10f
    "wicker", "rocker" -> 2f
    else -> 0f
}

private class ChairColors(
    val back: Color = Color.Unspecified, val main: Color, val soft: Color, val wood: Color = Color.Unspecified, val mid: Color = Color.Unspecified,
    val button: Color = Color.Unspecified, val cushion: Color = Color.Unspecified, val throwColor: Color = Color.Unspecified,
    val throwDark: Color = Color.Unspecified, val dot: Color = Color.Unspecified
)

private fun chairColors(model: String, dark: Boolean): ChairColors = when (model) {
    "wing" -> if (dark) ChairColors(Color(0xFF8A2E55), Color(0xFFB84A78), Color(0xFFD6688F), Color(0xFF4A2F22), mid = Color(0xFFA13E66), button = Color(0xFF6B1F40))
    else ChairColors(Color(0xFF9E2F57), Color(0xFFD9547E), Color(0xFFE8789A), Color(0xFF7E5233), mid = Color(0xFFC0436C), button = Color(0xFF8A2146))
    "beanbag" -> if (dark) ChairColors(Color(0xFF3E9792), Color(0xFF5FBDB6), Color(0xFF86D3CD)) else ChairColors(Color(0xFF2E7D79), Color(0xFF3E9C98), Color(0xFF5DB8B3))
    "wicker" -> if (dark) ChairColors(Color(0xFFA07440), Color(0xFFC99A5E), Color(0xFFE0BC88), cushion = Color(0xFFE6D8C6))
    else ChairColors(Color(0xFF8F6532), Color(0xFFB98A4E), Color(0xFFD6B07A), cushion = Color(0xFFF6EBDD))
    "rocker" -> if (dark) ChairColors(Color(0xFF8A5C3C), Color(0xFFC58B5C), Color(0xFFDDA877), throwColor = Color(0xFF8CC4A0), throwDark = Color(0xFF6BA886))
    else ChairColors(Color(0xFF7E5233), Color(0xFFB07A4E), Color(0xFFCFA070), throwColor = Color(0xFF5FA77C), throwDark = Color(0xFF4F8A66))
    "boucle" -> if (dark) ChairColors(main = Color(0xFFCDBA9C), soft = Color(0xFFDACAAF), wood = Color(0xFF4A2F22), cushion = Color(0xFFEADFC9), dot = Color(0xFFB3A082))
    else ChairColors(main = Color(0xFFE4D5BE), soft = Color(0xFFEFE4D2), wood = Color(0xFF7E5233), cushion = Color(0xFFFBF4E8), dot = Color(0xFFCDBB9E))
    else -> ChairColors(main = Color.Unspecified, soft = Color.Unspecified)
}

/** Zeichnet den Sessel [model]; der Klassiker (Standard) und jede unbekannte Kennung nehmen die Farben des Themas. */
internal fun DrawScope.drawChairModel(model: String, e: CouplesExtras) {
    val dark = e.isDark
    val c = chairColors(model, dark)
    ellipse(Color.Black, 70f, 196f, if (model == "beanbag") 60f else 62f, 7f, alpha = e.shadowAlpha)
    when (model) {
        "wing" -> {
            rr(c.back, 16f, 10f, 108f, 150f, 46f)
            rr(c.main, 4f, 48f, 30f, 122f, 15f)
            rr(c.main, 106f, 48f, 30f, 122f, 15f)
            rr(c.mid, 34f, 24f, 72f, 112f, 32f)
            drawPath(Path().apply { moveTo(54f, 50f); lineTo(70f, 70f); lineTo(86f, 50f); moveTo(54f, 92f); lineTo(70f, 70f); lineTo(86f, 92f) }, c.button, alpha = 0.5f, style = Stroke(1.2f))
            listOf(54f to 50f, 86f to 50f, 70f to 70f, 54f to 92f, 86f to 92f).forEach { (x, y) -> drawCircle(c.button, 2.8f, Offset(x, y)) }
            rr(c.soft, 24f, 116f, 92f, 34f, 14f)
            rr(c.main, 20f, 144f, 100f, 26f, 10f)
            rr(c.wood, 28f, 168f, 8f, 26f, 3f)
            rr(c.wood, 104f, 168f, 8f, 26f, 3f)
        }
        "beanbag" -> {
            drawPath(
                Path().apply {
                    moveTo(8f, 178f); cubicTo(2f, 142f, 20f, 112f, 48f, 106f); cubicTo(58f, 98f, 82f, 98f, 92f, 106f); cubicTo(120f, 112f, 138f, 142f, 132f, 178f)
                    cubicTo(130f, 190f, 112f, 194f, 70f, 194f); cubicTo(28f, 194f, 10f, 190f, 8f, 178f); close()
                },
                c.main
            )
            drawPath(
                Path().apply {
                    moveTo(38f, 126f); cubicTo(46f, 112f, 60f, 108f, 70f, 108f); cubicTo(84f, 108f, 96f, 114f, 104f, 126f)
                    cubicTo(92f, 120f, 80f, 118f, 70f, 118f); cubicTo(58f, 118f, 48f, 120f, 38f, 126f); close()
                },
                c.soft, alpha = 0.75f
            )
            drawPath(
                Path().apply { moveTo(70f, 104f); cubicTo(58f, 136f, 56f, 168f, 62f, 194f); moveTo(70f, 104f); cubicTo(82f, 136f, 84f, 168f, 78f, 194f) },
                c.back, alpha = 0.4f, style = Stroke(2f, cap = StrokeCap.Round)
            )
            drawPath(Path().apply { moveTo(60f, 102f); quadraticTo(70f, 93f, 80f, 102f) }, c.back, style = Stroke(3.5f, cap = StrokeCap.Round))
        }
        "wicker" -> {
            drawCircle(c.main, 64f, Offset(70f, 78f))
            drawCircle(c.soft, 54f, Offset(70f, 78f))
            val weave = Stroke(1.6f)
            listOf(14f, 28f, 42f).forEach { drawCircle(c.back, it, Offset(70f, 78f), alpha = 0.32f, style = weave) }
            drawPath(
                Path().apply {
                    moveTo(70f, 78f); lineTo(70f, 24f); moveTo(70f, 78f); lineTo(124f, 78f); moveTo(70f, 78f); lineTo(16f, 78f)
                    moveTo(70f, 78f); lineTo(108f, 40f); moveTo(70f, 78f); lineTo(32f, 40f); moveTo(70f, 78f); lineTo(108f, 116f); moveTo(70f, 78f); lineTo(32f, 116f)
                },
                c.back, alpha = 0.32f, style = weave
            )
            drawCircle(c.back, 63f, Offset(70f, 78f), alpha = 0.6f, style = Stroke(3f))
            rr(c.back, 34f, 162f, 8f, 32f, 3f)
            rr(c.back, 98f, 162f, 8f, 32f, 3f)
            rr(c.back, 34f, 178f, 72f, 5f, 2f)
            rr(c.main, 26f, 146f, 88f, 18f, 8f)
            rr(c.cushion, 20f, 122f, 100f, 28f, 13f)
        }
        "rocker" -> {
            rr(c.main, 22f, 12f, 8f, 160f, 3f)
            rr(c.main, 110f, 12f, 8f, 160f, 3f)
            rr(c.main, 22f, 8f, 96f, 12f, 6f)
            listOf(30f, 52f, 74f).forEach { rr(c.soft, 30f, it, 80f, 9f, 4f) }
            rr(c.main, 10f, 98f, 24f, 9f, 4f)
            rr(c.main, 106f, 98f, 24f, 9f, 4f)
            rr(c.back, 12f, 104f, 8f, 66f, 3f)
            rr(c.back, 120f, 104f, 8f, 66f, 3f)
            rr(c.main, 18f, 138f, 104f, 14f, 6f)
            rr(c.throwColor, 24f, 124f, 92f, 22f, 10f)
            drawPath(
                Path().apply { listOf(36f, 52f, 68f, 84f, 100f).forEach { moveTo(it, 128f); lineTo(it, 142f) } },
                c.throwDark, alpha = 0.7f, style = Stroke(2.4f, cap = StrokeCap.Round)
            )
            rr(c.back, 24f, 166f, 8f, 20f, 3f)
            rr(c.back, 108f, 166f, 8f, 20f, 3f)
            drawPath(Path().apply { moveTo(6f, 184f); quadraticTo(70f, 208f, 134f, 184f) }, c.main, style = Stroke(9f, cap = StrokeCap.Round))
        }
        "boucle" -> {
            rr(c.main, 8f, 34f, 124f, 138f, 60f)
            rr(c.soft, 22f, 50f, 96f, 110f, 46f)
            rr(c.cushion, 24f, 126f, 92f, 34f, 16f)
            listOf(
                Triple(18f, 84f, 2.6f), Triple(28f, 64f, 2.2f), Triple(112f, 68f, 2.4f), Triple(122f, 96f, 2.6f), Triple(16f, 122f, 2.4f),
                Triple(124f, 132f, 2.2f), Triple(40f, 44f, 2f), Triple(100f, 42f, 2.2f), Triple(26f, 152f, 2.2f), Triple(116f, 154f, 2.4f)
            ).forEach { (x, y, r) -> drawCircle(c.dot, r, Offset(x, y), alpha = 0.7f) }
            rr(c.wood, 32f, 168f, 8f, 24f, 3f)
            rr(c.wood, 100f, 168f, 8f, 24f, 3f)
        }
        else -> {
            // Klassiker: die Farben des Themas, wie der Sessel schon immer aussah
            rr(e.chairDark, 16f, 30f, 108f, 120f, 30f)
            rr(e.chair, 4f, 84f, 28f, 84f, 14f)
            rr(e.chair, 108f, 84f, 28f, 84f, 14f)
            rr(e.chairLight, 24f, 112f, 92f, 36f, 14f)
            rr(e.chair, 20f, 142f, 100f, 26f, 10f)
            rr(e.woodDark, 26f, 166f, 9f, 28f, 3f)
            rr(e.woodDark, 105f, 166f, 9f, 28f, 3f)
        }
    }
}
