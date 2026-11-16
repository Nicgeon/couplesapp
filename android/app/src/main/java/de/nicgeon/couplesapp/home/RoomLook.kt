package de.nicgeon.couplesapp.home

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.points.ShopLook

// Der Look des Zimmers aus dem Shop (Entwurf „Shop-Erweiterung“): Wandfarben und Tapeten, Böden, Teppiche, Fensterblick, Lampenschirme und Bilderrahmen.
// Alle Zeichnungen stehen in Entwurfskoordinaten der Szene (390 x 768); Standard jeder Rubrik sind die Farben und Formen, die das Zimmer schon immer hatte.

internal class WallPalette(val wall: Color, val low: Color, val base: Color, val stripe: Color? = null, val dot: Color? = null)
internal class FloorPalette(val floor: Color, val line: Color, val alt: Color? = null)
internal class RugPalette(val fill: Color, val ring: Color, val second: Color = fill)

private fun wp(wall: Long, low: Long, base: Long, stripe: Long? = null, dot: Long? = null) =
    WallPalette(Color(wall), Color(low), Color(base), stripe?.let { Color(it) }, dot?.let { Color(it) })

private fun fp(floor: Long, line: Long, alt: Long? = null) = FloorPalette(Color(floor), Color(line), alt?.let { Color(it) })

private val WALLS_LIGHT: Map<String, WallPalette> = mapOf(
    "lilac" to wp(0xFFEADFF7, 0xFFDFD0F0, 0xFFC9B6E6),
    "sage" to wp(0xFFDCEADB, 0xFFCDE0CE, 0xFFB3CFB6),
    "blush" to wp(0xFFF7DEE5, 0xFFF1CEDA, 0xFFE4B6C6),
    "sky" to wp(0xFFDCE8F8, 0xFFCCDCF2, 0xFFB2C8E8),
    "butter" to wp(0xFFF8EBC9, 0xFFF1DFB4, 0xFFE3CA90),
    "clay" to wp(0xFFF2D7C9, 0xFFEAC6B4, 0xFFD8AA92),
    "mint" to wp(0xFFD5EFEA, 0xFFC3E5DE, 0xFFA8D3CA),
    "cloud" to wp(0xFFF3F0EB, 0xFFE8E3DB, 0xFFD6CEC2),
    "stripes" to wp(0xFFE6EFE3, 0xFFCDE0CE, 0xFFB3CFB6, stripe = 0xFFD4E4D0),
    "dots" to wp(0xFFF6F0EA, 0xFFE8E1D8, 0xFFD6CEC2, dot = 0xFFEFC9D4)
)

private val WALLS_DARK: Map<String, WallPalette> = mapOf(
    "lilac" to wp(0xFF2A2050, 0xFF241A46, 0xFF1A1230),
    "sage" to wp(0xFF24392F, 0xFF1E3028, 0xFF14221C),
    "blush" to wp(0xFF4B2A44, 0xFF40223A, 0xFF2D1527),
    "sky" to wp(0xFF22305C, 0xFF1B2750, 0xFF121A38),
    "butter" to wp(0xFF4A3B22, 0xFF3F321B, 0xFF2C2210),
    "clay" to wp(0xFF4C2E2A, 0xFF402523, 0xFF2C1715),
    "mint" to wp(0xFF1E3D40, 0xFF1A3438, 0xFF0F2326),
    "cloud" to wp(0xFF3B3548, 0xFF322D3F, 0xFF231F2E),
    "stripes" to wp(0xFF26382F, 0xFF1E3028, 0xFF14221C, stripe = 0xFF2D4337),
    "dots" to wp(0xFF3D3548, 0xFF322D3F, 0xFF231F2E, dot = 0xFF5A4560)
)

private val FLOORS_LIGHT: Map<String, FloorPalette> = mapOf(
    "planks" to fp(0xFFE2C4A4, 0xFFCDA983), "oak" to fp(0xFFB58A64, 0xFF9A6F4B), "herring" to fp(0xFFE8CFAE, 0xFFC9A57A),
    "checker" to fp(0xFFF1E8DA, 0xFFD6C8B2, 0xFFC9B8A0), "terra" to fp(0xFFD9A07A, 0xFFB9805A), "slate" to fp(0xFFBDBACB, 0xFF9A97AE)
)

private val FLOORS_DARK: Map<String, FloorPalette> = mapOf(
    "planks" to fp(0xFF3A2A44, 0xFF2E2036), "oak" to fp(0xFF52382F, 0xFF3E2A24), "herring" to fp(0xFF46324A, 0xFF2E2036),
    "checker" to fp(0xFF3E3250, 0xFF2E2640, 0xFF2F2540), "terra" to fp(0xFF6A4136, 0xFF4E2E26), "slate" to fp(0xFF3B3750, 0xFF2C2940)
)

private val RUGS_LIGHT: Map<String, RugPalette> = mapOf(
    "oval" to RugPalette(Color(0xFFCDBBF2), Color(0xFF8E6BE0)), "rosy" to RugPalette(Color(0xFFE8A3BA), Color(0xFFB8325F)),
    "round" to RugPalette(Color(0xFFCFE3D6), Color(0xFF4F8A66)), "striped" to RugPalette(Color(0xFFCDBBF2), Color(0xFF8E6BE0), Color(0xFFB79CFF)),
    "heart" to RugPalette(Color(0xFFF1B8CB), Color(0xFFB8325F))
)

private val RUGS_DARK: Map<String, RugPalette> = mapOf(
    "oval" to RugPalette(Color(0xFF4A3A86), Color(0xFF8F78E0)), "rosy" to RugPalette(Color(0xFF7A3A5E), Color(0xFFF28BA8)),
    "round" to RugPalette(Color(0xFF2F5444), Color(0xFF8CC4A0)), "striped" to RugPalette(Color(0xFF4A3A86), Color(0xFF8F78E0), Color(0xFF6B58B8)),
    "heart" to RugPalette(Color(0xFF7A3A5E), Color(0xFFF28BA8))
)

internal fun wallPaletteOrNull(id: String, dark: Boolean): WallPalette? = (if (dark) WALLS_DARK else WALLS_LIGHT)[id]
internal fun floorPaletteOrNull(id: String, dark: Boolean): FloorPalette? = (if (dark) FLOORS_DARK else FLOORS_LIGHT)[id]
internal fun rugPaletteOrNull(id: String, dark: Boolean): RugPalette? = (if (dark) RUGS_DARK else RUGS_LIGHT)[id]

internal fun wallPalette(id: String, dark: Boolean): WallPalette = (if (dark) WALLS_DARK else WALLS_LIGHT)[id] ?: (if (dark) WALLS_DARK else WALLS_LIGHT).getValue("lilac")
internal fun floorPalette(id: String, dark: Boolean): FloorPalette = (if (dark) FLOORS_DARK else FLOORS_LIGHT)[id] ?: (if (dark) FLOORS_DARK else FLOORS_LIGHT).getValue("planks")
internal fun rugPalette(id: String, dark: Boolean): RugPalette = (if (dark) RUGS_DARK else RUGS_LIGHT)[id] ?: (if (dark) RUGS_DARK else RUGS_LIGHT).getValue("oval")

/** Die Farben der Szene mit dem gewählten Look: Wand, Boden und Teppich; der Standard ergibt genau die bisherigen Farben. */
internal fun CouplesExtras.withLook(look: ShopLook): CouplesExtras {
    val w = wallPalette(look.wall, isDark)
    val f = floorPalette(look.floor, isDark)
    val r = rugPalette(look.rug, isDark)
    return copy(wall = w.wall, wallLow = w.low, baseboard = w.base, floor = f.floor, floorLine = f.line, rug = r.fill, rugRing = r.ring)
}

// ---------------------------------------------------------------------------------------------
// Tapete
// ---------------------------------------------------------------------------------------------

/**
 * Streifen oder Pünktchen auf der Rückwand (bis zur Sockelwand bei 470); [topY] ist die oberste Entwurfshöhe, die zu sehen ist
 * (auf hohen Telefonen reicht die Wand über den Entwurf hinaus nach oben). Ohne Muster zeichnet das nichts.
 */
internal fun DrawScope.drawWallPattern(wall: String, p: WallPalette, topY: Float, bottomY: Float = 470f) {
    val top = topY - 24f
    p.stripe?.let { color ->
        var x = -200f
        while (x < 600f) { drawRect(color, Offset(x, top), androidx.compose.ui.geometry.Size(20f, bottomY - top)); x += 40f }
    }
    p.dot?.let { color ->
        val points = ArrayList<Offset>()
        var row = kotlin.math.floor((top + 8f) / 30f).toInt()
        while (-8f + row * 30f < bottomY) {
            val y = -8f + row * 30f
            var x = 14f - 210f + if (Math.floorMod(row, 2) == 1) 15f else 0f
            while (x < 600f) { points.add(Offset(x, y)); x += 30f }
            row++
        }
        drawPoints(points, PointMode.Points, color, strokeWidth = 6.4f, cap = StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------------------------
// Boden
// ---------------------------------------------------------------------------------------------

/** Die Fugen des Bodens ab der Fußleiste (y 570); Dielen, Eiche, Terrakotta und Schiefer teilen das Muster, Fischgrät und Schachbrett haben eigenes. */
internal fun DrawScope.drawFloorPattern(id: String, p: FloorPalette) {
    val line = p.line.copy(alpha = 0.7f)
    val rows = listOf(570f, 604f, 646f, 700f, 764f, 832f)
    when (id) {
        "herring" -> {
            // Zickzack je Reihe; die Reihen werden nach vorn höher und breiter
            val bands = listOf(Triple(570f, 34f, 28f), Triple(604f, 42f, 34f), Triple(646f, 54f, 42f), Triple(700f, 64f, 52f), Triple(764f, 68f, 60f))
            bands.forEach { (y, hb, bw) ->
                val path = Path()
                var x = -200f
                path.moveTo(x, y + hb)
                while (x < 600f) { path.lineTo(x + bw / 2f, y); path.lineTo(x + bw, y + hb); x += bw }
                drawPath(path, line, style = Stroke(2f, join = StrokeJoin.Round))
            }
            rows.drop(1).forEach { drawLine(line, Offset(-200f, it), Offset(590f, it), 2f) }
        }
        "checker" -> {
            val bands = listOf(Triple(570f, 34f, 40f), Triple(604f, 42f, 52f), Triple(646f, 54f, 66f), Triple(700f, 64f, 78f), Triple(764f, 68f, 90f))
            val alt = p.alt ?: p.line
            bands.forEachIndexed { i, (y, hb, cw) ->
                var x = -200f
                var k = 0
                while (x < 600f) {
                    if ((i + k) % 2 == 0) drawRect(alt, Offset(x, y), androidx.compose.ui.geometry.Size(cw, hb))
                    x += cw; k++
                }
            }
            rows.drop(1).forEach { drawLine(line, Offset(-200f, it), Offset(590f, it), 2f) }
        }
        else -> {
            rows.drop(1).forEach { drawLine(line, Offset(-200f, it), Offset(590f, it), 2f) }
            listOf(
                Triple(570f, 604f, listOf(70f, 250f)), Triple(604f, 646f, listOf(150f, 320f)),
                Triple(646f, 700f, listOf(40f, 210f)), Triple(700f, 764f, listOf(100f, 280f)),
                Triple(764f, 832f, listOf(180f))
            ).forEach { (top, bottom, xs) -> xs.forEach { x -> drawLine(line, Offset(x, top), Offset(x, bottom), 2f) } }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Teppich
// ---------------------------------------------------------------------------------------------

private val HEART_RUG: Path by lazy {
    Path().apply {
        moveTo(50f, 86f); cubicTo(10f, 58f, 0f, 34f, 10f, 18f); cubicTo(20f, 2f, 42f, 6f, 50f, 24f)
        cubicTo(58f, 6f, 80f, 2f, 90f, 18f); cubicTo(100f, 34f, 90f, 58f, 50f, 86f); close()
    }
}

private val HEART_RUG_RING: Path by lazy {
    Path().apply {
        moveTo(50f, 70f); cubicTo(22f, 52f, 16f, 38f, 22f, 28f); cubicTo(28f, 18f, 42f, 22f, 50f, 34f)
        cubicTo(58f, 22f, 72f, 18f, 78f, 28f); cubicTo(84f, 38f, 78f, 52f, 50f, 70f); close()
    }
}

/** Der Teppich in der Mitte des Zimmers (Mittelpunkt 195|704): Oval und Rosé, Rund, Streifen oder Herz. */
internal fun DrawScope.drawRug(id: String, p: RugPalette) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(2f, 9f))
    when (id) {
        "striped" -> {
            ellipse(p.fill, 195f, 704f, 178f, 58f)
            ellipse(p.second, 195f, 704f, 144f, 46f)
            ellipse(p.fill, 195f, 704f, 110f, 34f)
            ellipse(p.second, 195f, 704f, 76f, 22f)
        }
        "heart" -> withTransform({ translate(65f, 676f); scale(2.6f, 0.62f, Offset.Zero) }) {
            drawPath(HEART_RUG, p.fill)
            drawPath(HEART_RUG_RING, p.ring, style = Stroke(1.4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 5f))))
        }
        else -> {
            val round = id == "round"
            val rx = if (round) 118f else 178f
            val ry = if (round) 44f else 58f
            val ringRx = if (round) 94f else 150f
            val ringRy = if (round) 32f else 44f
            ellipse(p.fill, 195f, 704f, rx, ry)
            drawOval(
                p.ring, Offset(195f - ringRx, 704f - ringRy), androidx.compose.ui.geometry.Size(ringRx * 2f, ringRy * 2f),
                style = Stroke(3f, cap = StrokeCap.Round, pathEffect = dash)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Überraschungs-Paket auf dem Teppich
// ---------------------------------------------------------------------------------------------

/** Wo die Pakete auf dem Teppich stehen (linke obere Ecke in Entwurfskoordinaten); es liegen höchstens drei im Zimmer, das Sparschwein steht links daneben. */
internal val GIFT_SPOTS: List<Offset> = listOf(Offset(172f, 674f), Offset(240f, 684f), Offset(300f, 672f))
internal const val GIFT_W = 64f
internal const val GIFT_H = 56f

/** Ein verpacktes Geschenk mit Schleife; Ursprung links oben der Tippfläche (64 x 56), das Paket selbst ist 52 breit. */
internal fun DrawScope.drawGiftBox(dark: Boolean) {
    val box = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val lid = if (dark) Color(0xFFF6A9BF) else Color(0xFFE8789A)
    val ribbon = Color(0xFFF2B75B)
    val knot = if (dark) Color(0xFFF6C77A) else Color(0xFFE9A23B)
    ellipse(Color.Black, 32f, 52f, 34f, 5f, alpha = 0.18f)
    rr(box, 6f, 20f, 52f, 32f, 4f)
    rr(lid, 2f, 12f, 60f, 12f, 4f)
    rr(ribbon, 26f, 12f, 12f, 40f)
    withTransform({ rotate(-24f, Offset(26f, 8f)) }) { ellipse(ribbon, 26f, 8f, 12f, 7f) }
    withTransform({ rotate(24f, Offset(38f, 8f)) }) { ellipse(ribbon, 38f, 8f, 12f, 7f) }
    drawCircle(knot, 4.5f, Offset(32f, 11f))
}

// ---------------------------------------------------------------------------------------------
// Lampenschirme
// ---------------------------------------------------------------------------------------------

/** Die Schirmform der Pendelleuchte (Ursprung wie die Lampe, 112 breit); Standard ist die Kuppel. */
internal fun DrawScope.drawLampShade(shape: String, shade: Color, edge: Color?) {
    val body = Path()
    when (shape) {
        "globe" -> body.addOval(androidx.compose.ui.geometry.Rect(29f, 31f, 83f, 85f))
        "lantern" -> body.addRoundRect(RoundRect(26f, 34f, 86f, 80f, CornerRadius(18f)))
        "cone" -> body.apply { moveTo(32f, 36f); lineTo(80f, 36f); lineTo(98f, 78f); lineTo(14f, 78f); close() }
        "bell" -> body.apply {
            moveTo(14f, 78f); quadraticTo(30f, 74f, 34f, 56f); quadraticTo(38f, 38f, 56f, 36f)
            quadraticTo(74f, 38f, 78f, 56f); quadraticTo(82f, 74f, 98f, 78f); close()
        }
        else -> body.apply { moveTo(18f, 78f); quadraticTo(18f, 38f, 56f, 36f); quadraticTo(94f, 38f, 94f, 78f); close() } // dome, basket
    }
    drawPath(body, shade)
    // Im hellen Thema bekommt eine leuchtende Lampe eine feine dunklere Kante, sonst verschwinden helle Töne auf der hellen Wand
    if (edge != null) drawPath(body, edge, style = Stroke(2.4f, join = StrokeJoin.Round))
    val white = Color.White
    when (shape) {
        "globe" -> {
            ellipse(Color(0xFFFFF3D0), 56f, 62f, 14f, 14f, alpha = 0.28f)
            drawPath(Path().apply { moveTo(38f, 50f); quadraticTo(42f, 40f, 52f, 36f) }, white.copy(alpha = 0.4f), style = Stroke(3f, cap = StrokeCap.Round))
        }
        "lantern" -> drawPath(
            Path().apply { moveTo(42f, 36f); quadraticTo(36f, 57f, 42f, 78f); moveTo(56f, 35f); lineTo(56f, 79f); moveTo(70f, 36f); quadraticTo(76f, 57f, 70f, 78f) },
            white.copy(alpha = 0.4f), style = Stroke(2f)
        )
        "cone" -> drawPath(Path().apply { moveTo(36f, 44f); lineTo(24f, 72f) }, white.copy(alpha = 0.35f), style = Stroke(3f, cap = StrokeCap.Round))
        "bell" -> drawPath(Path().apply { moveTo(44f, 50f); quadraticTo(46f, 44f, 52f, 42f) }, white.copy(alpha = 0.35f), style = Stroke(3f, cap = StrokeCap.Round))
        "basket" -> {
            drawPath(
                Path().apply {
                    moveTo(24f, 70f); quadraticTo(56f, 56f, 88f, 70f); moveTo(28f, 58f); quadraticTo(56f, 46f, 84f, 58f); moveTo(38f, 46f); quadraticTo(56f, 40f, 74f, 46f)
                    moveTo(40f, 40f); lineTo(40f, 78f); moveTo(56f, 36f); lineTo(56f, 78f); moveTo(72f, 40f); lineTo(72f, 78f); moveTo(26f, 52f); lineTo(26f, 78f); moveTo(86f, 52f); lineTo(86f, 78f)
                },
                white.copy(alpha = 0.4f), style = Stroke(1.4f)
            )
        }
        else -> drawPath(Path().apply { moveTo(30f, 70f); quadraticTo(32f, 48f, 52f, 42f) }, white.copy(alpha = 0.35f), style = Stroke(3f, cap = StrokeCap.Round))
    }
}

// ---------------------------------------------------------------------------------------------
// Bilderrahmen
// ---------------------------------------------------------------------------------------------

/** Die Fassung des Wandrahmens: [outer] ist die Leiste, [inner] die schmale Innenkante (und die Aufhängung), [mat] das Passepartout. */
internal class FrameStyle(val outer: Color, val inner: Color, val mat: Color, val tape: Boolean = false)

internal fun frameStyle(id: String, dark: Boolean): FrameStyle = when (id) {
    "white" -> if (dark) FrameStyle(Color(0xFFE6DEF5), Color(0xFFC9BEE0), Color(0xFFE6DEF5)) else FrameStyle(Color(0xFFFFFFFF), Color(0xFFDCD2EC), Color(0xFFFFFFFF))
    "gold" -> if (dark) FrameStyle(Color(0xFFC79A3C), Color(0xFF8E6A22), Color(0xFFE6DEF5)) else FrameStyle(Color(0xFFD4A94A), Color(0xFFA98430), Color(0xFFFFFFFF))
    "black" -> if (dark) FrameStyle(Color(0xFF1F1A33), Color(0xFF0F0B20), Color(0xFFDCD2EC)) else FrameStyle(Color(0xFF2B2540), Color(0xFF14102A), Color(0xFFF3EEFA))
    "polaroid" -> if (dark) FrameStyle(Color(0xFFF1ECFF), Color(0xFFF1ECFF), Color(0xFFF1ECFF), tape = true) else FrameStyle(Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFFFFFFFF), tape = true)
    // Holz: wie der Rahmen schon immer aussah
    else -> if (dark) FrameStyle(Color(0xFF8A5C3C), Color(0xFF4A2F22), Color(0xFF251C42)) else FrameStyle(Color(0xFFB07A4E), Color(0xFF7E5233), Color(0xFFFFFFFF))
}

/** Das Klebeband des Polaroids oben auf dem Rahmen. */
internal fun DrawScope.drawFrameTape(cx: Float, y: Float) {
    withTransform({ rotate(-4f, Offset(cx, y)) }) { rr(Color(0xFFF2B75B), cx - 13f, y - 4f, 26f, 9f, 1f, alpha = 0.85f) }
}

// ---------------------------------------------------------------------------------------------
// Fensterblick
// ---------------------------------------------------------------------------------------------

/** Wie stark die Szenerie je Tageszeit abgedunkelt wird: tagsüber gar nicht, abends leicht warm, nachts tief dunkel. */
internal fun sceneryDim(tod: TimeOfDay): Pair<Color, Float> = when (tod) {
    TimeOfDay.DAY -> Color.Transparent to 0f
    TimeOfDay.EVENING -> Color(0xFF3A1F4A) to 0.22f
    TimeOfDay.NIGHT -> Color(0xFF070620) to 0.66f
}

private class SceneryColors(val hillBack: Color, val hillFront: Color, val seaA: Color, val seaB: Color, val city: Color, val lit: Color)

private val SCENERY_DAY = SceneryColors(Color(0xFF9CCFA0), Color(0xFF6FB08B), Color(0xFF7FB4E0), Color(0xFFBBD6F4), Color(0xFF7C86B8), Color(0xFFFFE9B0))
private val SCENERY_NIGHT = SceneryColors(Color(0xFF2F5444), Color(0xFF244438), Color(0xFF1B2A66), Color(0xFF4A5AA8), Color(0xFF14102E), Color(0xFFF2B75B))

private fun glassPath() = Path().apply { addRoundRect(RoundRect(139f, 154f, 251f, 296f, CornerRadius(6f))) }

private val CITY_LIT = listOf(
    144f to 258f, 144f to 274f, 157f to 242f, 157f to 260f, 168f to 266f, 179f to 236f, 183f to 252f, 179f to 270f, 192f to 252f, 192f to 270f, 205f to 230f,
    210f to 246f, 205f to 262f, 210f to 278f, 221f to 258f, 224f to 274f, 235f to 244f, 235f to 262f, 236f to 280f, 245f to 268f, 245f to 284f
)

/**
 * Der Fensterblick über dem Himmel, in den Koordinaten des alten Fensters (Scheibe 139|154, 112 x 142). Nach der Szenerie dunkelt [tod] sie ab,
 * damit Nacht auch dunkel aussieht; beleuchtete Fenster der Stadt leuchten darüber. Der Mond und die Sterne zeichnet der Aufrufer danach.
 */
internal fun DrawScope.drawWindowScenery(id: String, tod: TimeOfDay) {
    val c = if (tod == TimeOfDay.NIGHT) SCENERY_NIGHT else SCENERY_DAY
    clipPath(glassPath()) {
        when (id) {
            "meadow" -> {
                drawPath(Path().apply { moveTo(139f, 262f); quadraticTo(180f, 232f, 215f, 256f); quadraticTo(250f, 280f, 251f, 250f); lineTo(251f, 296f); lineTo(139f, 296f); close() }, c.hillBack)
                drawPath(Path().apply { moveTo(139f, 280f); quadraticTo(190f, 256f, 251f, 276f); lineTo(251f, 296f); lineTo(139f, 296f); close() }, c.hillFront)
                drawCircle(Color(0xFFF28BA8), 3f, Offset(160f, 284f)); drawCircle(Color(0xFFFFE9B0), 3f, Offset(188f, 278f))
                drawCircle(Color(0xFFF28BA8), 3f, Offset(226f, 284f)); drawCircle(Color.White, 2.6f, Offset(204f, 288f))
            }
            "autumn" -> {
                drawRect(Color(0xFFC98A3A), Offset(139f, 284f), androidx.compose.ui.geometry.Size(112f, 12f))
                rr(Color(0xFF7E5233), 166f, 244f, 7f, 44f)
                drawCircle(Color(0xFFE9A23B), 17f, Offset(169f, 232f)); drawCircle(Color(0xFFD9803A), 12f, Offset(156f, 242f)); drawCircle(Color(0xFFC0523A), 12f, Offset(183f, 242f))
                rr(Color(0xFF7E5233), 216f, 258f, 5f, 30f)
                drawCircle(Color(0xFFD9803A), 12f, Offset(218f, 250f))
                ellipse(Color(0xFFD9803A), 204f, 206f, 3.4f, 2f); ellipse(Color(0xFFE9A23B), 236f, 230f, 3.4f, 2f); ellipse(Color(0xFFC0523A), 152f, 204f, 3.4f, 2f)
            }
            "winter" -> {
                drawPath(Path().apply { moveTo(139f, 266f); quadraticTo(180f, 248f, 215f, 264f); quadraticTo(250f, 280f, 251f, 260f); lineTo(251f, 296f); lineTo(139f, 296f); close() }, Color.White)
                drawPath(Path().apply { moveTo(139f, 284f); quadraticTo(190f, 270f, 251f, 282f); lineTo(251f, 296f); lineTo(139f, 296f); close() }, Color(0xFFE4EAF6))
                drawPath(Path().apply { moveTo(212f, 232f); lineTo(228f, 262f); lineTo(196f, 262f); close() }, Color(0xFF3F7A5A))
                drawPath(Path().apply { moveTo(212f, 244f); lineTo(232f, 272f); lineTo(192f, 272f); close() }, Color(0xFF4F8A66))
                rr(Color(0xFF7E5233), 210f, 272f, 4f, 8f)
                listOf(Triple(156f, 182f, 2f), Triple(178f, 206f, 1.6f), Triple(232f, 184f, 2f), Triple(244f, 216f, 1.6f), Triple(166f, 232f, 1.8f), Triple(196f, 190f, 1.6f))
                    .forEach { (x, y, r) -> drawCircle(Color.White, r, Offset(x, y)) }
            }
            "blossom" -> {
                drawPath(Path().apply { moveTo(251f, 170f); quadraticTo(222f, 178f, 198f, 204f); quadraticTo(186f, 216f, 176f, 236f) }, Color(0xFF7E5233), style = Stroke(5f, cap = StrokeCap.Round))
                listOf(Triple(228f, 178f, 8f), Triple(212f, 190f, 9f), Triple(198f, 206f, 8f), Triple(240f, 196f, 7f), Triple(186f, 224f, 7f)).forEach { (x, y, r) -> drawCircle(Color(0xFFF4B2C6), r, Offset(x, y)) }
                listOf(228f to 178f, 212f to 190f, 198f to 206f).forEach { (x, y) -> drawCircle(Color(0xFFF28BA8), 3f, Offset(x, y)) }
                listOf(168f to 250f, 156f to 272f, 236f to 262f).forEach { (x, y) -> ellipse(Color(0xFFF4B2C6), x, y, 3.4f, 2f) }
                drawRect(c.hillFront, Offset(139f, 284f), androidx.compose.ui.geometry.Size(112f, 12f))
            }
            "sea" -> {
                drawRect(c.seaA, Offset(139f, 248f), androidx.compose.ui.geometry.Size(112f, 48f))
                listOf(262f, 274f, 286f).forEach { drawLine(c.seaB, Offset(139f, it), Offset(251f, it), 3f, alpha = 0.7f) }
                drawPath(Path().apply { moveTo(184f, 246f); lineTo(206f, 246f); lineTo(202f, 254f); lineTo(188f, 254f); close() }, Color(0xFF7E5233))
                drawPath(Path().apply { moveTo(195f, 218f); lineTo(195f, 246f); lineTo(214f, 246f); close() }, Color.White)
                drawPath(Path().apply { moveTo(193f, 224f); lineTo(193f, 246f); lineTo(178f, 246f); close() }, Color(0xFFF4B2C6))
            }
            "city" -> drawPath(
                Path().apply {
                    moveTo(139f, 296f); lineTo(139f, 250f); lineTo(153f, 250f); lineTo(153f, 236f); lineTo(165f, 236f); lineTo(165f, 258f); lineTo(175f, 258f); lineTo(175f, 228f)
                    lineTo(189f, 228f); lineTo(189f, 246f); lineTo(201f, 246f); lineTo(201f, 222f); lineTo(217f, 222f); lineTo(217f, 250f); lineTo(231f, 250f); lineTo(231f, 236f)
                    lineTo(243f, 236f); lineTo(243f, 260f); lineTo(251f, 260f); lineTo(251f, 296f); close()
                },
                c.city
            )
        }
        val (dimColor, dim) = sceneryDim(tod)
        if (dim > 0f) drawRect(dimColor, Offset(139f, 154f), androidx.compose.ui.geometry.Size(112f, 142f), alpha = dim)
        if (id == "city") {
            // Beleuchtete Fenster der Stadt leuchten auch in der Dämmerung; tagsüber sind sie kaum zu sehen
            val glow = when (tod) { TimeOfDay.DAY -> 0.25f; TimeOfDay.EVENING -> 0.7f; TimeOfDay.NIGHT -> 1f }
            CITY_LIT.forEach { (x, y) -> drawRect(c.lit, Offset(x, y), androidx.compose.ui.geometry.Size(4f, 4f), alpha = glow) }
        }
    }
}

/** Mond und Sterne über der Szenerie der Nacht; die Streak-Sterne bleiben im freien Himmel über den Hügeln und Dächern. */
internal fun DrawScope.drawNightSkyOverScenery(streakStars: List<Pair<Float, Float>>) {
    val star = Color(0xFFF1ECFF)
    // Eine echte Sichel statt einer dunklen Scheibe davor: die abgedunkelte Szenerie darunter hat keine feste Himmelfarbe
    val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(166f, 180f), 13f)) }
    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(171f, 177f), 10.5f)) }
    drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, bite), Color(0xFFF5E6B8))
    listOf(150f to 166f, 190f to 168f, 214f to 164f, 236f to 176f, 240f to 200f, 200f to 190f)
        .forEachIndexed { i, (x, y) -> drawCircle(star, if (i % 2 == 0) 1.5f else 1.2f, Offset(x, y)) }
    streakStars.forEachIndexed { i, (x, y) -> if (y < 214f) drawCircle(star, if (i % 3 == 0) 1.5f else 1.1f, Offset(x, y)) }
}
