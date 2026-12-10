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
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Entwurf „Lebendige Möbel“: Zustände je Möbel als Streifen (ein Feld je Zustand) und Bewegungen als Filmstreifen; hell und dunkel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1600dp-h1300dp-xhdpi")
class FurnitureStatesRenderTest : RenderTestBase() {

    private enum class Ground { WALL, FLOOR, COUNTER, SHELF, TABLE }

    private fun strip(name: String, dark: Boolean, cellW: Int, cellH: Int, design: Size, ground: Ground, groundY: Float, cells: List<DrawScope.() -> Unit>) =
        render("furn_${name}_${if (dark) "dark" else "light"}", dark, cellW * cells.size, cellH) {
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
                            translate(ox, oy) { scale(k, k, pivot = Offset.Zero) { draw() } }
                        }
                    }
                }
            }
        }

    // ---------------------------------------------------------------------------------------------- Pinnwand
    private fun boards(dark: Boolean) = strip("board", dark, 300, 190, Size(140f, 88f), Ground.WALL, 88f, listOf(
        { translate(10f, 16f) { drawBoardDyn(dark, BoardLook()) } },
        { translate(10f, 16f) { drawBoardDyn(dark, BoardLook(dreams = listOf("travel", "home"))) } },
        { translate(10f, 16f) { drawBoardDyn(dark, BoardLook(dreams = listOf("travel", "home", "exp"), planned = 0, goal = true, cheer = 1f)) } },
        { translate(10f, 16f) { drawBoardDyn(dark, BoardLook(dreams = listOf("travel", "family", "learn"), lived = 2)) } },
        { translate(10f, 16f) { drawBoardDyn(dark, BoardLook(dreams = listOf("travel", "home", "exp", "learn", "family"), lived = 1, yearTalk = true)) } },
    ))
    @Test fun boardLight() = boards(false)
    @Test fun boardDark() = boards(true)

    /** Ein neuer Zettel wird angepinnt: erscheint und pendelt am Pin aus (gedämpft, unter einer Sekunde). */
    @Test fun boardFilm() = boardFilm(false)
    @Test fun boardFilmDark() = boardFilm(true)
    private fun boardFilm(dark: Boolean) = strip("board_film", dark, 200, 127, Size(140f, 88f), Ground.WALL, 88f, (0 until 8).map { f ->
        val t = f / 7f
        val swing = 16f * exp(-4f * t) * cos(3f * PI.toFloat() * t)
        val arrive = (t / 0.12f).coerceAtMost(1f)
        val look = BoardLook(dreams = listOf("travel", "home", "family"), swing = swing, arrive = arrive);
        { translate(10f, 16f) { drawBoardDyn(dark, look) } }
    })

    /** Anfeuern: der Stern klebt sich mit leichtem Überschwingen an den Zielzettel. */
    @Test fun cheerFilm() = cheerFilm(false)
    @Test fun cheerFilmDark() = cheerFilm(true)
    private fun cheerFilm(dark: Boolean) = strip("cheer_film", dark, 200, 127, Size(140f, 88f), Ground.WALL, 88f, (0 until 6).map { f ->
        val t = f / 5f
        val k = if (t < 0.6f) t / 0.6f * 1.25f else 1.25f - 0.25f * ((t - 0.6f) / 0.4f)
        val look = BoardLook(dreams = listOf("travel", "home"), goal = true, cheer = k);
        { translate(10f, 16f) { drawBoardDyn(dark, look) } }
    })

    // ---------------------------------------------------------------------------------------------- Rucksack
    private fun packs(dark: Boolean) = strip("pack", dark, 200, 190, Size(90f, 86f), Ground.FLOOR, 74f, listOf(
        { translate(19f, 8f) { drawPackDyn(dark, PackLook(PackMode.SLACK)) } },
        { translate(19f, 8f) { drawPackDyn(dark, PackLook(PackMode.WAITING)) } },
        { translate(19f, 8f) { drawPackDyn(dark, PackLook(PackMode.PACKED, days = 5)) } },
        { translate(19f, 8f) { drawPackDyn(dark, PackLook(PackMode.SLACK, patches = listOf("outdoor", "cook", "culture", "thrill"))) } },
        { translate(19f, 8f) { drawPackDyn(dark, PackLook(PackMode.PACKED, days = 12, patches = listOf("outdoor", "cook", "learn"))) } },
    ))
    @Test fun packLight() = packs(false)
    @Test fun packDark() = packs(true)

    /** Ein Vorschlag wartet: der Rucksack wippt kurz (alle paar Sekunden einmal, ±4°). */
    @Test fun packFilm() = packFilm(false)
    @Test fun packFilmDark() = packFilm(true)
    private fun packFilm(dark: Boolean) = strip("pack_film", dark, 160, 151, Size(90f, 86f), Ground.FLOOR, 74f, (0 until 8).map { f ->
        val t = f / 8f
        val sway = 4f * sin(2f * PI.toFloat() * t) * (1f - t * 0.5f)
        val look = PackLook(PackMode.WAITING, sway = sway);
        { translate(19f, 8f) { drawPackDyn(dark, look) } }
    })

    // ---------------------------------------------------------------------------------------------- Dankbarkeitsglas
    private fun jars(dark: Boolean) = strip("thanks", dark, 170, 170, Size(80f, 80f), Ground.COUNTER, 70f, listOf(
        { translate(16f, 10f) { drawJarDyn(dark, 0, false) } },
        { translate(16f, 10f) { drawJarDyn(dark, 3, false) } },
        { translate(16f, 10f) { drawJarDyn(dark, 7, false) } },
        { translate(16f, 10f) { drawJarDyn(dark, 12, false) } },
        { translate(16f, 10f) { drawJarDyn(dark, 7, true) } },
    ))
    @Test fun thanksLight() = jars(false)
    @Test fun thanksDark() = jars(true)

    /** Ein Zettel kommt dazu: der Korken hebt sich, der Zettel fällt hinein, der Korken schließt. */
    @Test fun thanksFilm() = thanksFilm(false)
    @Test fun thanksFilmDark() = thanksFilm(true)
    private fun thanksFilm(dark: Boolean) = strip("thanks_film", dark, 150, 150, Size(80f, 80f), Ground.COUNTER, 70f, (0 until 8).map { f ->
        val d = f / 7f;
        { translate(16f, 10f) { drawJarDyn(dark, 8, false, drop = d) } }
    })

    // ---------------------------------------------------------------------------------------------- Ideenglas
    private fun ideas(dark: Boolean) = strip("ideas", dark, 220, 170, Size(120f, 92f), Ground.COUNTER, 76f, listOf(
        { translate(0f, 8f) { drawIdeaJarDyn(dark, 0, "Ideen") } },
        { translate(0f, 8f) { drawIdeaJarDyn(dark, 4, "Ideen") } },
        { translate(0f, 8f) { drawIdeaJarDyn(dark, 10, "Ideen") } },
    ))
    @Test fun ideasLight() = ideas(false)
    @Test fun ideasDark() = ideas(true)

    // ---------------------------------------------------------------------------------------------- Teelicht
    private fun candles(dark: Boolean) = strip("candle", dark, 150, 160, Size(56f, 60f), Ground.SHELF, 48f, listOf(
        { translate(16f, 14f) { drawCandleDyn(dark, false, 1f) } },
        { translate(16f, 14f) { drawCandleDyn(dark, true, 1f) } },
        { translate(16f, 14f) { drawCandleDyn(dark, true, 0.5f) } },
        { translate(16f, 14f) { drawCandleDyn(dark, true, 0.1f) } },
    ))
    @Test fun candleLight() = candles(false)
    @Test fun candleDark() = candles(true)

    /** Die Flamme wiegt sich langsam (drei Sekunden je Schwung, ohne Helligkeitswechsel). */
    @Test fun candleFilm() = candleFilm(true)
    @Test fun candleFilmLight() = candleFilm(false)
    private fun candleFilm(dark: Boolean) = strip("candle_film", dark, 120, 128, Size(56f, 60f), Ground.SHELF, 48f, (0 until 8).map { f ->
        val sway = 5f * sin(2f * PI.toFloat() * f / 8f);
        { translate(16f, 14f) { drawCandleDyn(dark, true, 0.7f, sway) } }
    })

    // ---------------------------------------------------------------------------------------------- Geschenke (Gutscheine)
    private fun gifts(dark: Boolean) = strip("gifts", dark, 220, 180, Size(120f, 100f), Ground.TABLE, 72f, listOf(
        { translate(60f, 38f) { drawGiftsDyn(dark, 0, false) } },
        { translate(60f, 28f) { drawGiftsDyn(dark, 1, false) } },
        { translate(60f, 28f) { drawGiftsDyn(dark, 3, false) } },
        { translate(60f, 28f) { drawGiftsDyn(dark, 1, true) } },
    ))
    @Test fun giftsLight() = gifts(false)
    @Test fun giftsDark() = gifts(true)

    // ---------------------------------------------------------------------------------------------- Spielbrett
    private fun games(dark: Boolean) = strip("games", dark, 240, 130, Size(104f, 52f), Ground.TABLE, 22f, listOf(
        { translate(4f, 12f) { drawGameBoardDyn(dark, BoardGame.IDLE) } },
        { translate(4f, 12f) { drawGameBoardDyn(dark, BoardGame.INVITE) } },
        { translate(4f, 12f) { drawGameBoardDyn(dark, BoardGame.MY_TURN) } },
        { translate(4f, 12f) { drawGameBoardDyn(dark, BoardGame.THEIR_TURN) } },
    ))
    @Test fun gamesLight() = games(false)
    @Test fun gamesDark() = games(true)

    /** Du bist dran: der eigene Stein schwebt sanft auf und ab. */
    @Test fun gamesFilm() = gamesFilm(false)
    @Test fun gamesFilmDark() = gamesFilm(true)
    private fun gamesFilm(dark: Boolean) = strip("games_film", dark, 180, 98, Size(104f, 52f), Ground.TABLE, 22f, (0 until 8).map { f ->
        val hop = 0.5f + 0.5f * sin(2f * PI.toFloat() * f / 8f);
        { translate(4f, 12f) { drawGameBoardDyn(dark, BoardGame.MY_TURN, hop) } }
    })
}
