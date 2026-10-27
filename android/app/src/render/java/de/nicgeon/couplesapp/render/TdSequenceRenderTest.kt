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
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.games.GameCtx
import de.nicgeon.couplesapp.games.GameInfo
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.StatusChip
import de.nicgeon.couplesapp.games.TruthOrDareBoard
import de.nicgeon.couplesapp.games.cardLook
import de.nicgeon.couplesapp.games.tone
import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/**
 * Wahrheit oder Pflicht in Bewegung: ein Stand wechselt auf den nächsten, die Uhr geht Bild für Bild vor, jedes dritte Bild kommt in einen Filmstreifen
 * (`games_td_seq_*.png`). So sieht man ohne Gerät, ob die Bewegung stetig ist: kein Aufblitzen der fertigen Karte, kein Verschwinden von einem Bild aufs nächste.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h900dp-xhdpi")
class TdSequenceRenderTest : RenderTestBase() {
    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private val choose = """{"lang":"de","phase":"choose","round":2,"maxSkips":3,"card":null,"done":[1,2],"skips":[1,1],"last":null}"""
    private val doing = """{"lang":"de","phase":"do","round":2,"maxSkips":3,"card":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage."},"done":[1,2],"skips":[1,1],"last":null}"""
    private val afterDone = """{"lang":"de","phase":"choose","round":3,"maxSkips":3,"card":null,"done":[2,2],"skips":[1,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":0,"skipped":false}}"""
    private val afterSkip = """{"lang":"de","phase":"choose","round":3,"maxSkips":3,"card":null,"done":[1,2],"skips":[2,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":0,"skipped":true}}"""

    private fun sequence(name: String, from: String, to: String, dark: Boolean = false, steps: Int = 90) {
        AppLocale.init(ApplicationProvider.getApplicationContext())
        AppLocale.setLanguage(ApplicationProvider.getApplicationContext(), "de")
        val game = GameInfo(id = "x-td", kind = "truthdare", status = "active", seat = 0, turnMine = true)
        var state by mutableStateOf(json(from))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CouplesTheme(darkTheme = dark) {
                Box(Modifier.size(390.dp, 900.dp)) {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                            StatusChip(game, "Ben", tone = GameKind.TRUTHDARE.tone)
                            TruthOrDareBoard(GameCtx(game, state, "Ben", busy = false, send = {}))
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
            if (i % 3 == 0) {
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

    @Test fun drawCard() = sequence("games_td_seq_draw", choose, doing)
    @Test fun done() = sequence("games_td_seq_done", doing, afterDone, dark = true, steps = 150)
    @Test fun skip() = sequence("games_td_seq_skip", doing, afterSkip, steps = 150)
}
