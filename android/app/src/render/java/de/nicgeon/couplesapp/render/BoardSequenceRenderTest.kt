package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.games.BattleshipRules
import de.nicgeon.couplesapp.games.GameBody
import de.nicgeon.couplesapp.games.GameCtx
import de.nicgeon.couplesapp.games.GameInfo
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.StatusChip
import de.nicgeon.couplesapp.games.tone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random
import kotlin.math.roundToInt

/**
 * Die Bretter in Bewegung: ein Stand wechselt auf den nächsten, die Uhr geht Bild für Bild vor, jedes zweite oder dritte Bild kommt in einen Filmstreifen
 * (`games_seq_<spiel>.png`). So sieht man ohne Gerät, ob Zeichen, fallende Steine und umgedrehte Karten stetig laufen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h900dp-xhdpi")
class BoardSequenceRenderTest : RenderTestBase() {
    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun sequence(name: String, kind: GameKind, from: String, to: String, game: GameInfo = GameInfo("x-${kind.wire}", kind.wire, "active", seat = 0, turnMine = true), dark: Boolean = false, steps: Int = 60, every: Int = 2, typed: String = "") {
        AppLocale.init(ApplicationProvider.getApplicationContext())
        AppLocale.setLanguage(ApplicationProvider.getApplicationContext(), "de")
        var state by mutableStateOf(json(from))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CouplesTheme(darkTheme = dark) {
                Box(Modifier.size(390.dp, 900.dp)) {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                            StatusChip(game, "Ben", tone = kind.tone)
                            GameBody(kind, GameCtx(game, state, "Ben", busy = false, send = {}), initialText = typed)
                        }
                    }
                }
            }
        }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        rule.runOnIdle { state = json(to) }

        val density = rule.activity.resources.displayMetrics.density
        val frames = ArrayList<Bitmap>()
        for (i in 0 until steps) {
            rule.mainClock.advanceTimeByFrame()
            if (i % every == 0) {
                val full = Bitmap.createBitmap((390 * density).roundToInt(), (900 * density).roundToInt(), Bitmap.Config.ARGB_8888)
                rule.activity.window.decorView.draw(Canvas(full))
                frames += Bitmap.createScaledBitmap(full, 130, (130f * full.height / full.width).roundToInt(), true)
            }
        }
        val cols = 10
        val rows = (frames.size + cols - 1) / cols
        val sheet = Bitmap.createBitmap(cols * 130, rows * frames[0].height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        frames.forEachIndexed { i, f -> canvas.drawBitmap(f, ((i % cols) * 130).toFloat(), ((i / cols) * f.height).toFloat(), null) }
        val dir = File(System.getProperty("render.out") ?: "build/render").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun tictactoeMark() = sequence("games_seq_ttt_mark", GameKind.TICTACTOE, """{"board":[1,0,0,0,2,0,0,0,0],"last":4}""", """{"board":[1,0,1,0,2,0,0,0,0],"last":2}""", steps = 30, every = 1)
    @Test fun tictactoeWin() = sequence("games_seq_ttt_win", GameKind.TICTACTOE, """{"board":[1,1,0,2,2,0,0,0,0],"last":4}""", """{"board":[1,1,1,2,2,0,0,0,0],"line":[0,1,2],"last":2}""", GameInfo("x-t", "tictactoe", "finished", seat = 0, turnMine = false, result = "win"), steps = 80, every = 2)
    private val c4Before = (0 until 42).map { if (it in listOf(38, 37)) 1 else if (it == 39) 2 else 0 }
    private val c4After = c4Before.mapIndexed { i, v -> if (i == 31) 1 else v }
    @Test fun connect4Drop() = sequence("games_seq_c4_drop", GameKind.CONNECT4, """{"board":$c4Before,"last":39}""", """{"board":$c4After,"last":31}""", steps = 40, every = 1)
    private val faces0 = (0 until 16).map { "null" }
    private fun faces(vararg open: Pair<Int, String>) = faces0.mapIndexed { i, v -> open.firstOrNull { it.first == i }?.let { "\"${it.second}\"" } ?: v }
    private fun mem(f: List<String>, miss: String = "[]", matched: String = "[false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false]") =
        """{"deckKind":"symbols","faces":$f,"matched":$matched,"open":[],"miss":$miss,"scores":[0,0]}"""
    @Test fun memoryFlip() = sequence("games_seq_memory_flip", GameKind.MEMORY, mem(faces()), mem(faces(5 to "heart")), steps = 40, every = 1)
    @Test fun memoryMiss() = sequence("games_seq_memory_miss", GameKind.MEMORY, mem(faces(5 to "heart")), mem(faces(5 to "heart", 9 to "moon"), miss = "[5,9]"), steps = 70, every = 2)
    @Test fun memoryPair() = sequence(
        "games_seq_memory_pair", GameKind.MEMORY, mem(faces(5 to "heart")),
        mem(faces(5 to "heart", 9 to "heart"), matched = "[false,false,false,false,false,true,false,false,false,true,false,false,false,false,false,false]").replace("\"scores\":[0,0]", "\"scores\":[1,0]"), steps = 90, every = 3
    )

    private val wordleBefore = """{"lang":"de","length":5,"maxGuesses":6,"mine":[{"w":"TISCH","f":"aaapa"},{"w":"LIEBE","f":"pacaa"}],"theirs":[{"w":"?????","f":"aapaa"}],"target":null}"""
    private val wordleAfter = """{"lang":"de","length":5,"maxGuesses":6,"mine":[{"w":"TISCH","f":"aaapa"},{"w":"LIEBE","f":"pacaa"},{"w":"HERZE","f":"ccapc"}],"theirs":[{"w":"?????","f":"aapaa"}],"target":null}"""
    @Test fun wordleSubmit() = sequence("games_seq_wordle_submit", GameKind.WORDLE, wordleBefore, wordleAfter, steps = 50, every = 2, typed = "HERZE")

    private val fleet = BattleshipRules.toJson(BattleshipRules.randomFleet(Random(3))).toString()
    private fun ship(shots: String) = """{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":$shots,"theirShots":[],"sunk":[],"enemyShips":null}"""
    @Test fun battleshipMiss() = sequence("games_seq_ship_miss", GameKind.BATTLESHIP, ship("""[{"cell":5,"hit":true}]"""), ship("""[{"cell":5,"hit":true},{"cell":44,"hit":false}]"""), steps = 40, every = 1)
    @Test fun battleshipHit() = sequence("games_seq_ship_hit", GameKind.BATTLESHIP, ship("""[{"cell":44,"hit":false}]"""), ship("""[{"cell":44,"hit":false},{"cell":25,"hit":true}]"""), steps = 60, every = 2)
}
