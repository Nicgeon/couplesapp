package de.nicgeon.couplesapp.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/**
 * Die Logos der Minispiele (Entwurf „Minispiele – die Logos“): je Spiel eine Kachel in einem eigenen Ton mit einem Zeichen aus einfachen Formen, ohne Schrift.
 * Gezeichnet wird im 96er Raster des Entwurfs. Jede Tinte erreicht auf jeder Kachel mindestens 3 : 1, im hellen wie im dunklen Thema.
 */
@Composable
fun GameLogo(kind: GameKind, size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val dark = CouplesTheme.extras.isDark
    Canvas(modifier.size(size).alpha(if (dimmed) 0.5f else 1f)) { drawGameLogo(kind, dark, this.size.width) }
}

/** Fläche und Tinte je Ton (hell, dunkel). */
internal enum class LogoTone(val lightTile: Long, val lightInk: Long, val darkTile: Long, val darkInk: Long) {
    VIOLET(0xFFE9E0FA, 0xFF7A52D6, 0xFF3A2C6E, 0xFFB79CFF),
    HONEY(0xFFFFF0D2, 0xFFA9650D, 0xFF4A3A1E, 0xFFF2B75B),
    DUSK(0xFFE1E6F7, 0xFF4A5FAA, 0xFF2C3560, 0xFF9DAEEA),
    TEAL(0xFFD6EEF1, 0xFF1B717C, 0xFF17404A, 0xFF7CC6D1),
    ROSE(0xFFF8DCE5, 0xFFB8325F, 0xFF4A2335, 0xFFF28BA8),
    SAGE(0xFFDCEFE2, 0xFF3B7554, 0xFF1F3A2B, 0xFF8CC4A0),
    EMBER(0xFFFBE3D8, 0xFFB84A20, 0xFF4F2A1C, 0xFFF59A78),
    PLUM(0xFFF4DDF0, 0xFF932C83, 0xFF4A2048, 0xFFE79BDD);

    fun tile(dark: Boolean) = Color(if (dark) darkTile else lightTile)
    fun ink(dark: Boolean) = Color(if (dark) darkInk else lightInk)
}

/** Der Ton eines Spiels. */
internal val GameKind.tone: LogoTone
    get() = when (this) {
        GameKind.TICTACTOE -> LogoTone.VIOLET
        GameKind.CONNECT4 -> LogoTone.DUSK
        GameKind.BATTLESHIP -> LogoTone.TEAL
        GameKind.MEMORY -> LogoTone.ROSE
        GameKind.DRAW -> LogoTone.HONEY
        GameKind.WORDLE -> LogoTone.SAGE
        GameKind.TRUTHDARE -> LogoTone.EMBER
        GameKind.KNOWME -> LogoTone.PLUM
    }

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val HEART = path("M0 12C-18 0-18-14-8-15C-3.5-15.4-1-13 0-10.5C1-13 3.5-15.4 8-15C18-14 18 0 0 12Z")
private val TTT_GRID = path("M36 14V82M60 14V82M14 36H82M14 60H82")
private val TTT_X = path("M17 17L29 29M29 17L17 29M67 67L79 79M79 67L67 79")
private val SHIP_MAST = path("M53 18V36")
private val SHIP_FLAG = path("M53 18L63 21.5L53 25Z")
private val SHIP_WINDOWS = path("M47 44.5H49M53 44.5H55M59 44.5H61")
private val SHIP_BARREL_BACK = path("M36 46.5H46")
private val SHIP_BARREL_FRONT = path("M84 46.5H93")
private val SHIP_HULL = path("M10 52H92L80 67H22Z")
private val SHIP_STRIPE = path("M17 58H86")
private val SHIP_WAVES = path("M12 78C17 73 23 73 28 78S39 83 44 78S55 73 60 78S71 83 76 78S83 74 86 76")
private val MEMORY_DIAMOND = path("M33 40L39 48L33 56L27 48Z")
private val DRAW_SQUIGGLE = path("M14 76C22 62 30 84 38 72S52 62 60 74S72 82 82 66")
private val DRAW_TIP = path("M15 -7L31 0L15 7Z")
private val DRAW_LEAD = path("M25.5 -2.4L31 0L25.5 2.4Z")
private val TD_TAIL_A = path("M20 44L18 62L34 48Z")
private val TD_QUESTION = path("M30.5 29.5a5.2 5.2 0 1 1 7.6 4.4c-1.8 1-2.6 2.2-2.6 3.8")
private val TD_TAIL_B = path("M68 70L74 84L58 72Z")
private val TD_BANG = path("M62 48V59")

private fun round(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Zeichnet das Logo von [kind] in ein Quadrat der Kantenlänge [width] (Pixel) oben links im Zeichenbereich. */
internal fun DrawScope.drawGameLogo(kind: GameKind, dark: Boolean, width: Float) {
    val tone = kind.tone
    val tile = tone.tile(dark)
    val own = tone.ink(dark)
    val card = if (dark) Color(0xFF251C42) else Color.White
    val violet = LogoTone.VIOLET.ink(dark)
    val rose = LogoTone.ROSE.ink(dark)
    val honey = LogoTone.HONEY.ink(dark)
    val sage = LogoTone.SAGE.ink(dark)
    val ember = LogoTone.EMBER.ink(dark)
    withTransform({ scale(width / 96f, width / 96f, Offset.Zero) }) {
        drawRoundRect(tile, size = Size(96f, 96f), cornerRadius = CornerRadius(26f))
        when (kind) {
            GameKind.TICTACTOE -> {
                drawPath(TTT_GRID, own, style = round(4f))
                drawPath(TTT_X, rose, style = round(4.5f))
                drawCircle(honey, 5.5f, Offset(48f, 48f), style = Stroke(4f))
            }
            GameKind.CONNECT4 -> {
                drawRoundRect(own, Offset(14f, 16f), Size(68f, 64f), CornerRadius(10f), style = Stroke(5f))
                val cols = floatArrayOf(24f, 40f, 56f, 72f)
                val rows = floatArrayOf(27f, 41f, 55f, 69f)
                val roseDiscs = setOf(0 to 3, 1 to 2, 2 to 1, 3 to 0)
                val honeyDiscs = setOf(1 to 3, 2 to 3, 2 to 2, 3 to 3, 3 to 2, 3 to 1)
                for (c in cols.indices) for (r in rows.indices) {
                    val color = if (c to r in roseDiscs) rose else if (c to r in honeyDiscs) honey else own.copy(alpha = 0.2f)
                    drawCircle(color, 5.6f, Offset(cols[c], rows[r]))
                }
            }
            GameKind.BATTLESHIP -> {
                drawPath(SHIP_MAST, own, style = round(3f))
                drawPath(SHIP_FLAG, rose)
                drawRoundRect(own, Offset(49.5f, 30f), Size(7f, 10f), CornerRadius(1.5f))
                drawRoundRect(own, Offset(42f, 38f), Size(22f, 14f), CornerRadius(2.5f))
                drawPath(SHIP_WINDOWS, tile, style = round(2.4f))
                drawRoundRect(own, Offset(20f, 43f), Size(16f, 9f), CornerRadius(2.5f))
                drawPath(SHIP_BARREL_BACK, own, style = round(3f))
                drawRoundRect(own, Offset(68f, 43f), Size(16f, 9f), CornerRadius(2.5f))
                drawPath(SHIP_BARREL_FRONT, own, style = round(3f))
                drawPath(SHIP_HULL, own)
                drawPath(SHIP_HULL, own, style = round(3f))
                drawPath(SHIP_STRIPE, tile, style = round(2.4f))
                drawPath(SHIP_WAVES, own, style = round(4f))
            }
            GameKind.MEMORY -> {
                rotate(-9f, Offset(34f, 48f)) {
                    drawRoundRect(violet, Offset(17f, 27f), Size(32f, 42f), CornerRadius(6f))
                    drawPath(MEMORY_DIAMOND, tile)
                }
                rotate(9f, Offset(62f, 48f)) {
                    drawRoundRect(card, Offset(46f, 27f), Size(32f, 42f), CornerRadius(6f))
                    drawRoundRect(own, Offset(46f, 27f), Size(32f, 42f), CornerRadius(6f), style = Stroke(3f))
                    withTransform({ translate(62f, 49f); scale(0.62f, 0.62f, Offset.Zero) }) { drawPath(HEART, own) }
                }
            }
            GameKind.DRAW -> {
                drawPath(DRAW_SQUIGGLE, own, style = round(4.5f))
                withTransform({ translate(56f, 38f); rotate(135f, Offset.Zero) }) {
                    drawRoundRect(rose, Offset(-34f, -7f), Size(9f, 14f), CornerRadius(2f))
                    drawRect(violet, Offset(-27f, -7f), Size(42f, 14f))
                    drawPath(DRAW_TIP, card)
                    drawPath(DRAW_TIP, violet, style = round(3f))
                    drawPath(DRAW_LEAD, violet)
                }
            }
            GameKind.WORDLE -> {
                val at = floatArrayOf(19f, 40f, 61f)
                val grid = listOf("shs", "hgs", "ggg")
                for (r in 0..2) for (c in 0..2) {
                    val topLeft = Offset(at[c], at[r])
                    when (grid[r][c]) {
                        's' -> { drawRoundRect(card, topLeft, Size(16f, 16f), CornerRadius(4f)); drawRoundRect(own, topLeft, Size(16f, 16f), CornerRadius(4f), style = Stroke(3f)) }
                        'h' -> drawRoundRect(honey, topLeft, Size(16f, 16f), CornerRadius(4f))
                        else -> drawRoundRect(sage, topLeft, Size(16f, 16f), CornerRadius(4f))
                    }
                }
            }
            GameKind.TRUTHDARE -> {
                drawRoundRect(violet, Offset(12f, 14f), Size(44f, 34f), CornerRadius(12f))
                drawPath(TD_TAIL_A, violet)
                drawPath(TD_TAIL_A, violet, style = round(3f))
                drawPath(TD_QUESTION, tile, style = round(3.2f))
                drawCircle(tile, 2f, Offset(35.5f, 42f))
                drawRoundRect(tile, Offset(37f, 37f), Size(50f, 40f), CornerRadius(15f))
                drawRoundRect(ember, Offset(40f, 40f), Size(44f, 34f), CornerRadius(12f))
                drawPath(TD_TAIL_B, ember)
                drawPath(TD_TAIL_B, ember, style = round(3f))
                drawPath(TD_BANG, tile, style = round(3.6f))
                drawCircle(tile, 2.2f, Offset(62f, 67f))
            }
            GameKind.KNOWME -> {
                drawCircle(rose, 21f, Offset(37f, 48f))
                drawCircle(violet, 21f, Offset(59f, 48f))
                val lens = Path().apply { addOval(Rect(Offset(37f - 21f, 48f - 21f), Size(42f, 42f))) }
                clipPath(lens) { drawCircle(card, 21f, Offset(59f, 48f)) }
                withTransform({ translate(48f, 49.5f); scale(0.5f, 0.5f, Offset.Zero) }) { drawPath(HEART, rose) }
            }
        }
    }
}
