package de.nicgeon.couplesapp.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import de.nicgeon.couplesapp.games.BattleshipBoard
import de.nicgeon.couplesapp.games.BattleshipRules
import de.nicgeon.couplesapp.games.GameCtx
import de.nicgeon.couplesapp.games.GameInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * Schiffe versenken mit echten Fingertipps: Der erste Tipp zielt, ein zweiter auf dasselbe Feld feuert, ein Tipp auf ein anderes Feld zielt neu.
 * (Die Geste hielt einmal eine alte Kopie der Tipp-Funktion fest, dann feuerte der zweite Tipp nie; das fand erst ein Spiel auf dem Gerät.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class BattleshipTapTest {
    @get:Rule val rule = createComposeRule()

    private val fleet = BattleshipRules.toJson(BattleshipRules.randomFleet(Random(3))).toString()
    private val state: JsonObject = Json.parseToJsonElement(
        """{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":[{"cell":5,"hit":true}],"theirShots":[0],"sunk":[],"enemyShips":null}"""
    ).jsonObject

    private fun setUp(sent: MutableList<JsonObject>) {
        rule.setContent {
            val game = GameInfo(id = "x", kind = "battleship", status = "active", seat = 0, turnMine = true)
            BattleshipBoard(GameCtx(game, state, "Ben", busy = false, send = { sent += it }), aimPad = false)
        }
    }

    /** Tippt in die Mitte des Kästchens [cell] des gegnerischen Felds (das mit „Ben“ in der Beschreibung). */
    private fun tap(cell: Int) {
        rule.onNode(hasContentDescription("Ben", substring = true)).performTouchInput {
            // Am Rand stehen die Koordinaten (mindestens 16 dp), das Feld beginnt danach
            val inset = 16.dp.toPx()
            val size = (width - inset) / BattleshipRules.SIZE.toFloat()
            click(Offset(inset + (cell % BattleshipRules.SIZE + 0.5f) * size, inset + (cell / BattleshipRules.SIZE + 0.5f) * size))
        }
        rule.waitForIdle()
    }

    private fun JsonObject.cell(): Int {
        val move = this["move"]?.jsonObject ?: this
        return move["y"]!!.jsonPrimitive.int * BattleshipRules.SIZE + move["x"]!!.jsonPrimitive.int
    }

    @Test fun zweiterTippAufDasselbeFeldFeuert() {
        val sent = mutableListOf<JsonObject>()
        setUp(sent)
        tap(34)
        assertTrue("der erste Tipp zielt nur", sent.isEmpty())
        tap(34)
        assertEquals(1, sent.size)
        assertEquals(34, sent.single().cell())
    }

    @Test fun tippAufAnderesFeldZieltNeu() {
        val sent = mutableListOf<JsonObject>()
        setUp(sent)
        tap(34)
        tap(77)
        assertTrue("ein anderes Feld zielt neu", sent.isEmpty())
        tap(77)
        assertEquals(77, sent.single().cell())
    }

    @Test fun beschossenesFeldTutNichts() {
        val sent = mutableListOf<JsonObject>()
        setUp(sent)
        tap(5); tap(5)
        assertTrue(sent.isEmpty())
    }
}
