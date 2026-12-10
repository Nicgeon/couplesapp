package de.nicgeon.couplesapp.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.adventure.drawBackpack
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.home.BoardGame
import de.nicgeon.couplesapp.home.BoardLook
import de.nicgeon.couplesapp.home.PackView
import de.nicgeon.couplesapp.home.SceneBoard
import de.nicgeon.couplesapp.home.damped
import de.nicgeon.couplesapp.home.drawIdeaJar
import de.nicgeon.couplesapp.home.drawLivelyBoard
import de.nicgeon.couplesapp.home.drawLivelyGameBoard
import de.nicgeon.couplesapp.home.drawLivelyGifts
import de.nicgeon.couplesapp.offline.drawTeaLight
import de.nicgeon.couplesapp.thanks.drawThanksJar
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Lebendige Möbel: die Zustände je Möbel als Streifen (ein Feld je Zustand) und die Bewegungen als Filmstreifen, mit den Zeichnungen der Szene;
 * hell und dunkel. Die ganzen Räume prüft [LivelySceneRenderTest].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1600dp-h1300dp-xhdpi")
class LivelyRenderTest : RenderTestBase() {

    private enum class Ground { WALL, FLOOR, COUNTER, SHELF, TABLE }

    private fun strip(name: String, dark: Boolean, cellW: Int, cellH: Int, design: Size, ground: Ground, groundY: Float, cells: List<DrawScope.(CouplesExtras) -> Unit>) =
        render("lively_${name}_${if (dark) "dark" else "light"}", dark, cellW * cells.size, cellH) {
            val e = CouplesTheme.extras
            Canvas(Modifier.fillMaxSize()) {
                val cw = cellW.dp.toPx()
                cells.forEachIndexed { i, draw ->
                    translate(i * cw, 0f) {
                        clipRect(0f, 0f, cw, size.height) {
                            val k = min(cw / design.width, size.height / design.height)
                            val ox = (cw - design.width * k) / 2f
                            val oy = size.height - design.height * k
                            drawRect(e.wall, Offset.Zero, Size(cw, size.height))
                            val gy = oy + groundY * k
                            when (ground) {
                                Ground.WALL -> Unit
                                Ground.FLOOR -> drawRect(e.floor, Offset(0f, gy), Size(cw, size.height - gy))
                                Ground.COUNTER -> {
                                    drawRect(if (dark) Color(0xFFEFE6D3) else Color(0xFFFFFBF1), Offset(0f, gy), Size(cw, 14f * k))
                                    drawRect(if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B), Offset(0f, gy + 14f * k), Size(cw, size.height))
                                }
                                Ground.SHELF -> {
                                    drawRect(if (dark) Color(0xFF8A5C3C) else Color(0xFFB8895A), Offset(0f, gy), Size(cw, 6f * k))
                                    drawRect(if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238), Offset(0f, gy + 6f * k), Size(cw, 2.5f * k))
                                }
                                Ground.TABLE -> {
                                    drawRect(if (dark) Color(0xFFA97B4C) else Color(0xFFD3A878), Offset(0f, gy), Size(cw, size.height - gy))
                                    drawPath(Path().apply {
                                        moveTo(ox + (design.width / 2f - 30f) * k, gy); lineTo(ox + (design.width / 2f + 30f) * k, gy)
                                        lineTo(ox + (design.width / 2f + 36f) * k, size.height); lineTo(ox + (design.width / 2f - 36f) * k, size.height); close()
                                    }, if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E), alpha = 0.35f)
                                }
                            }
                            translate(ox, oy) { scale(k, k, pivot = Offset.Zero) { draw(e) } }
                        }
                    }
                }
            }
        }

    private fun frames(n: Int) = (0 until n).map { it / (n - 1f) }

    // ---------------------------------------------------------------------------------------------- Pinnwand
    private fun board(dark: Boolean, look: BoardLook): DrawScope.(CouplesExtras) -> Unit = { translate(10f, 16f) { drawLivelyBoard(dark, look) } }

    private fun boards(dark: Boolean) = strip("board", dark, 260, 165, Size(140f, 88f), Ground.WALL, 88f, listOf(
        board(dark, BoardLook(SceneBoard(), loaded = false)),
        board(dark, BoardLook(SceneBoard())),
        board(dark, BoardLook(SceneBoard(listOf("travel", "home")))),
        board(dark, BoardLook(SceneBoard(listOf("travel", "home", "exp"), planned = 0, goal = true, cheered = true))),
        board(dark, BoardLook(SceneBoard(listOf("travel", "family", "learn"), lived = 2))),
        board(dark, BoardLook(SceneBoard(listOf("travel", "home", "exp", "learn", "family", "other"), planned = 4, lived = 1, yearTalk = true))),
    ))
    @Test fun boardLight() = boards(false)
    @Test fun boardDark() = boards(true)

    /** Ein neuer Traum wird angepinnt und pendelt am Pin aus. */
    @Test fun boardFilm() = strip("board_film", false, 200, 127, Size(140f, 88f), Ground.WALL, 88f,
        frames(8).map { board(false, BoardLook(SceneBoard(listOf("travel", "home", "family")), arrive = it)) })

    /** Anfeuern: der Stern wächst mit leichtem Überschwingen auf den Zielzettel. */
    @Test fun cheerFilm() = strip("cheer_film", true, 200, 127, Size(140f, 88f), Ground.WALL, 88f,
        frames(6).map { board(true, BoardLook(SceneBoard(listOf("travel", "home"), goal = true, cheered = true), cheer = it)) })

    /** Leerlauf: ein Zettel wippt kurz am Pin, die Rosette des Jahresgesprächs schwingt mit. */
    @Test fun boardIdleFilm() = strip("board_idle_film", false, 200, 127, Size(140f, 88f), Ground.WALL, 88f,
        frames(6).map { board(false, BoardLook(SceneBoard(listOf("travel", "home", "exp"), yearTalk = true), idle = it, idleNote = 1)) })

    // ---------------------------------------------------------------------------------------------- Rucksack
    private fun pack(dark: Boolean, v: PackView, sway: Float = 0f): DrawScope.(CouplesExtras) -> Unit = { translate(19f, 8f) { drawBackpack(dark, v, sway) } }

    private fun packs(dark: Boolean) = strip("pack", dark, 200, 190, Size(90f, 86f), Ground.FLOOR, 74f, listOf(
        pack(dark, PackView()),
        pack(dark, PackView(card = true)),
        pack(dark, PackView(packed = true, days = 5)),
        pack(dark, PackView(packed = true, days = 0)),
        pack(dark, PackView(patches = listOf("outdoor", "cook", "culture", "thrill"))),
        pack(dark, PackView(packed = true, card = true, days = 12, patches = listOf("outdoor", "cook", "learn", "other", "thrill", "culture"))),
    ))
    @Test fun packLight() = packs(false)
    @Test fun packDark() = packs(true)

    /** Ein Vorschlag wartet: der Rucksack wippt kurz (alle paar Sekunden einmal). */
    @Test fun packFilm() = strip("pack_film", false, 160, 151, Size(90f, 86f), Ground.FLOOR, 74f,
        frames(8).map { pack(false, PackView(card = true), 5f * damped(it, 2f)) })

    // ---------------------------------------------------------------------------------------------- Dankbarkeitsglas
    private fun jar(dark: Boolean, papers: Int, unread: Boolean, drop: Float = 1f, wobble: Float = 0f): DrawScope.(CouplesExtras) -> Unit =
        { translate(16f, 10f) { drawThanksJar(dark, unread, papers, drop, wobble) } }

    private fun jars(dark: Boolean) = strip("thanks", dark, 170, 170, Size(80f, 80f), Ground.COUNTER, 72f, listOf(
        jar(dark, 0, false), jar(dark, 3, false), jar(dark, 7, false), jar(dark, 12, false), jar(dark, 7, true),
    ))
    @Test fun thanksLight() = jars(false)
    @Test fun thanksDark() = jars(true)

    /** Ein Zettel kommt dazu: der Korken hebt sich, der Zettel fällt hinein, der Korken schließt. */
    @Test fun thanksFilm() = strip("thanks_film", false, 150, 150, Size(80f, 80f), Ground.COUNTER, 72f, frames(8).map { jar(false, 8, false, drop = it) })

    /** Ein Zettel an mich wartet: der Korken wackelt ab und zu, der Zettel außen wiegt sich. */
    @Test fun thanksIdleFilm() = strip("thanks_idle_film", true, 150, 150, Size(80f, 80f), Ground.COUNTER, 72f, frames(6).map { jar(true, 5, true, wobble = it) })

    // ---------------------------------------------------------------------------------------------- Ideenglas
    private fun idea(n: Int, drop: Float = 1f, wobble: Float = 0f): DrawScope.(CouplesExtras) -> Unit = { e -> translate(30f, 8f) { drawIdeaJar(e, null, "Ideen", n, drop, wobble) } }

    private fun ideas(dark: Boolean) = strip("ideas", dark, 200, 170, Size(120f, 92f), Ground.COUNTER, 76f, listOf(idea(0), idea(1), idea(4), idea(10)))
    @Test fun ideasLight() = ideas(false)
    @Test fun ideasDark() = ideas(true)

    /** Eine neue Idee fällt ins Glas, der Deckel hebt sich dafür. */
    @Test fun ideasFilm() = strip("ideas_film", false, 160, 136, Size(120f, 92f), Ground.COUNTER, 76f, frames(8).map { idea(5, drop = it) })

    // ---------------------------------------------------------------------------------------------- Teelicht
    private fun candle(dark: Boolean, lit: Boolean, left: Float, sway: Float = 0f): DrawScope.(CouplesExtras) -> Unit = { drawTeaLight(28f, 48f, 1f, lit, dark, left, sway) }

    private fun candles(dark: Boolean) = strip("candle", dark, 150, 160, Size(56f, 60f), Ground.SHELF, 48f, listOf(
        candle(dark, false, 1f), candle(dark, true, 1f), candle(dark, true, 0.5f), candle(dark, true, 0.05f),
    ))
    @Test fun candleLight() = candles(false)
    @Test fun candleDark() = candles(true)

    /** Die Flamme wiegt sich langsam (drei Sekunden je Schwung, ohne Helligkeitswechsel). */
    @Test fun candleFilm() = strip("candle_film", true, 120, 128, Size(56f, 60f), Ground.SHELF, 48f,
        frames(8).map { candle(true, true, 0.7f, 4f * sin(it * 2f * PI.toFloat())) })

    // ---------------------------------------------------------------------------------------------- Päckchen (Gutscheine)
    private fun gift(dark: Boolean, n: Int, confirm: Boolean, idle: Float = 0f): DrawScope.(CouplesExtras) -> Unit = { translate(60f, 84f) { drawLivelyGifts(dark, n, confirm, idle) } }

    private fun gifts(dark: Boolean) = strip("gifts", dark, 220, 180, Size(120f, 100f), Ground.TABLE, 72f, listOf(
        gift(dark, 0, false), gift(dark, 1, false), gift(dark, 2, false), gift(dark, 3, false), gift(dark, 1, true), gift(dark, 3, true),
    ))
    @Test fun giftsLight() = gifts(false)
    @Test fun giftsDark() = gifts(true)

    /** Ein Gutschein wartet: das oberste Päckchen hüpft kurz, der Gutschein hebt sich. */
    @Test fun giftsFilm() = strip("gifts_film", false, 160, 133, Size(120f, 100f), Ground.TABLE, 72f, frames(6).map { gift(false, 2, true, it) })

    // ---------------------------------------------------------------------------------------------- Spielbrett
    private fun game(dark: Boolean, st: BoardGame, hover: Float = 0f, turn: Float = 0f, idle: Float = 0f): DrawScope.(CouplesExtras) -> Unit =
        { translate(4f, 12f) { drawLivelyGameBoard(dark, st, hover, turn, idle) } }

    private fun games(dark: Boolean) = strip("games", dark, 240, 130, Size(104f, 52f), Ground.TABLE, 22f, listOf(
        game(dark, BoardGame.IDLE), game(dark, BoardGame.INVITE), game(dark, BoardGame.MY_TURN), game(dark, BoardGame.THEIR_TURN),
    ))
    @Test fun gamesLight() = games(false)
    @Test fun gamesDark() = games(true)

    /** Du bist dran: der eigene Stein schwebt sanft auf und ab. */
    @Test fun gamesFilm() = strip("games_film", false, 180, 98, Size(104f, 52f), Ground.TABLE, 22f, frames(8).map { game(false, BoardGame.MY_TURN, hover = it) })

    /** Die andere Person ist dran: die Sanduhr dreht sich ab und zu um. */
    @Test fun hourglassFilm() = strip("hourglass_film", true, 180, 98, Size(104f, 52f), Ground.TABLE, 22f, frames(6).map { game(true, BoardGame.THEIR_TURN, turn = it) })
}
