package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.games.BattleshipRules
import de.nicgeon.couplesapp.games.GameBody
import de.nicgeon.couplesapp.games.GameCtx
import de.nicgeon.couplesapp.games.GameInfo
import de.nicgeon.couplesapp.games.GamesHistoryContent
import de.nicgeon.couplesapp.games.GameTotals
import de.nicgeon.couplesapp.games.GameKindTotal
import de.nicgeon.couplesapp.games.GameHistoryItem
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.GamesHub
import de.nicgeon.couplesapp.games.StatusChip
import de.nicgeon.couplesapp.games.AimPad
import de.nicgeon.couplesapp.games.FleetEditor
import de.nicgeon.couplesapp.games.GameHaptics
import de.nicgeon.couplesapp.games.tone
import de.nicgeon.couplesapp.games.DeltaChip
import de.nicgeon.couplesapp.games.DeltaPop
import de.nicgeon.couplesapp.games.DrawFocusContent
import de.nicgeon.couplesapp.games.DrawTool
import de.nicgeon.couplesapp.games.GameCardFrame
import de.nicgeon.couplesapp.games.GameSeal
import de.nicgeon.couplesapp.games.PointToken
import de.nicgeon.couplesapp.games.SealKind
import de.nicgeon.couplesapp.games.TdAnim
import de.nicgeon.couplesapp.games.TdContent
import de.nicgeon.couplesapp.games.TdEvent
import de.nicgeon.couplesapp.games.TdStage
import de.nicgeon.couplesapp.games.tdView
import de.nicgeon.couplesapp.games.LogoTone
import de.nicgeon.couplesapp.games.PixelArt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/** Minispiele: die Übersicht und jedes Brett in den wichtigsten Zuständen, hell, dunkel und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class GamesRenderTest : RenderTestBase() {
    private fun info(kind: String, status: String = "active", seat: Int = 0, turnMine: Boolean = true, result: String? = null) =
        GameInfo(id = "x-$kind", kind = kind, status = status, seat = seat, turnMine = turnMine, result = result)

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun board(name: String, kind: GameKind, state: String, game: GameInfo = info(kind.wire), dark: Boolean = false, lang: String = "de", height: Int = 1500, typed: String = "", frames: Int = 2, series: Pair<Int, Int>? = null) =
        render(name, dark, 390, height, frames = frames, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    StatusChip(game, "Ben", tone = kind.tone)
                    GameBody(kind, GameCtx(game, json(state), "Ben", busy = false, send = {}, series = series), initialText = typed)
                }
            }
        }

    // --- Übersicht ---
    private val list = listOf(
        info("tictactoe", turnMine = true), info("connect4", turnMine = false), info("battleship", "invited", seat = 1, turnMine = false),
        info("memory", "invited", seat = 0, turnMine = false), info("draw", "finished", turnMine = false, result = "win"), info("wordle", "finished", turnMine = false, result = "lose")
    )
    private val totals = GameTotals(12, 5, 4, 2, 1, listOf(GameKindTotal("tictactoe", 5, 2, 2), GameKindTotal("wordle", 4, 2, 1), GameKindTotal("knowme", 2, 0, 0), GameKindTotal("battleship", 1, 1, 0)))
    private fun hub(name: String, dark: Boolean, lang: String = "de", games: List<GameInfo>? = list, message: String = "", stats: GameTotals? = totals) = render(name, dark, 390, 1900, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            GamesHub(games, "Ben", busy = false, message = message, totals = stats, onHistory = {}, onBack = {}, onOpen = {}, onCreate = {}, onAccept = {}, onDecline = {}, onRemove = {})
        }
    }
    // Verlauf: Summen, Spielstand je Spiel und die letzten Partien (hell, dunkel, englisch, leer)
    private val historyItems = listOf(
        GameHistoryItem("1", "tictactoe", "2026-10-20T16:15:16Z", "win"), GameHistoryItem("2", "wordle", "2026-10-19T08:02:00Z", "lose"),
        GameHistoryItem("3", "knowme", "2026-10-18T19:30:00Z", "draw"), GameHistoryItem("4", "truthdare", "2026-10-17T21:10:00Z", "done"), GameHistoryItem("5", "battleship", "2026-10-15T12:00:00Z", "win")
    )
    private fun history(name: String, dark: Boolean, lang: String = "de", stats: GameTotals = totals, items: List<GameHistoryItem> = historyItems, more: Boolean = true) = render(name, dark, 390, 1500, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            GamesHistoryContent(stats, items, hasMore = more, partnerName = "Ben", loading = false, error = "", onBack = {}, onMore = {})
        }
    }
    @Test fun historyLight() = history("games_history_light", false)
    @Test fun historyDark() = history("games_history_dark", true)
    @Test fun historyEnglish() = history("games_history_en", false, "en")
    @Test fun historyEmpty() = history("games_history_empty", false, stats = GameTotals(), items = emptyList(), more = false)
    @Test fun hubLight() = hub("games_hub_light", false)
    @Test fun hubDark() = hub("games_hub_dark", true)
    @Test fun hubEnglish() = hub("games_hub_en", false, "en")
    @Test fun hubEmpty() = hub("games_hub_empty", false, games = emptyList())

    // --- Tic-Tac-Toe, Vier gewinnt ---
    @Test fun tictactoeLight() = board("games_ttt_light", GameKind.TICTACTOE, """{"board":[1,2,1,0,2,0,0,0,0],"last":4}""", height = 1100, series = 2 to 1)
    @Test fun tictactoeWonDark() = board("games_ttt_won_dark", GameKind.TICTACTOE, """{"board":[1,1,1,2,2,0,0,0,0],"line":[0,1,2],"last":2}""", info("tictactoe", "finished", turnMine = false, result = "win"), dark = true, height = 1300, frames = 60, series = 3 to 1)
    private val c4Board = (0 until 42).map { i -> when { i == 38 -> 1; i == 37 -> 2; i == 36 -> 1; i == 31 -> 2; i == 30 -> 1; i == 24 -> 2; i == 39 -> 2; i == 40 -> 1; i == 41 -> 2; else -> 0 } }
    @Test fun connect4Light() = board("games_c4_light", GameKind.CONNECT4, """{"board":$c4Board,"last":39}""", height = 1100, series = 1 to 1)
    @Test fun connect4WonDark() = board("games_c4_won_dark", GameKind.CONNECT4, """{"board":${(0 until 42).map { if (it in listOf(35, 36, 37, 38)) 1 else if (it in listOf(28, 29, 30)) 2 else 0 }},"line":[35,36,37,38],"last":38}""", info("connect4", "finished", turnMine = false, result = "win"), dark = true, height = 1300, frames = 60, series = 2 to 2)

    // --- Schiffe versenken ---
    private val fleet = BattleshipRules.toJson(BattleshipRules.randomFleet(Random(3))).toString()
    @Test fun battleshipSetupLight() = board("games_ship_setup_light", GameKind.BATTLESHIP, """{"phase":"setup","size":10,"ready":[false,false],"myShips":null,"myShots":[],"theirShots":[],"sunk":[],"enemyShips":null}""", height = 1100)
    // Aufstellen mit gewähltem Schiff (Rahmen, Pfeile) und die Zuganzeige in allen Zuständen
    private fun editor(name: String, dark: Boolean, lang: String = "de") = render(name, dark, 390, 760, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                FleetEditor(ships = BattleshipRules.randomFleet(Random(3)), onChange = {}, haptics = GameHaptics.None, resetKey = 0, initialSelected = 1)
            }
        }
    }
    // Zielen mit Koordinaten (nur bei eingeschalteter Bedienhilfe): frei, getroffen und eine Zeile mit langem Namen in großer Schrift
    private fun aim(name: String, dark: Boolean, lang: String = "de", cell: Int = 21, state: BattleshipRules.AimState = BattleshipRules.AimState.FREE, enabled: Boolean = true) =
        render(name, dark, 390, 300, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp)) { AimPad(cell, state, enabled, onAim = {}) }
            }
        }
    @Test fun aimLight() = aim("games_ship_aim_light", false)
    @Test fun aimDark() = aim("games_ship_aim_dark", true, cell = 99, state = BattleshipRules.AimState.SUNK)
    @Test fun aimEnglish() = aim("games_ship_aim_en", false, "en", cell = 45, state = BattleshipRules.AimState.HIT)
    @Test fun aimDisabled() = aim("games_ship_aim_off", false, state = BattleshipRules.AimState.MISS, enabled = false)
    @Test fun editorLight() = editor("games_ship_editor_light", false)
    @Test fun editorDark() = editor("games_ship_editor_dark", true)
    @Test fun editorEnglish() = editor("games_ship_editor_en", false, "en")

    // Der Hinweis in der offenen App (Einladung, du bist dran), über einer Seite: kurzer und langer Satz
    private fun hint(name: String, dark: Boolean, lang: String = "de", long: Boolean = false) = render(name, dark, 390, 260, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            val partner = if (long) "Liebste Schnuffelmaus von allen auf der Welt" else "Ben"
            val invite = de.nicgeon.couplesapp.push.PushEvent(de.nicgeon.couplesapp.push.PushEventType.GAME, null, null, action = "invite", kind = if (long) "knowme" else "connect4", name = partner)
            de.nicgeon.couplesapp.games.GameHintBanner(de.nicgeon.couplesapp.games.gameHintFor(invite, null)!!, onOpen = {}, onClose = {})
        }
    }
    @Test fun hintLight() = hint("games_hint_light", false)
    @Test fun hintDark() = hint("games_hint_dark", true)
    @Test fun hintEnglish() = hint("games_hint_en", false, "en")
    @Test fun hintLongDark() = hint("games_hint_long_dark", true, long = true)

    private fun banners(name: String, dark: Boolean) = render(name, dark, 390, 360) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                StatusChip(info("tictactoe", turnMine = true), "Ben")
                StatusChip(info("tictactoe", turnMine = false), "Ben")
                StatusChip(info("tictactoe", "finished", turnMine = false, result = "win"), "Ben")
                StatusChip(info("tictactoe", "finished", turnMine = false, result = "draw"), "Ben")
            }
        }
    }
    @Test fun bannersLight() = banners("games_status_light", false)
    @Test fun bannersDark() = banners("games_status_dark", true)

    private val fleetCells = BattleshipRules.randomFleet(Random(3))
    @Test fun battleshipWonLight() = board(
        "games_ship_won_light", GameKind.BATTLESHIP,
        """{"phase":"over","size":10,"ready":[true,true],"myShips":$fleet,"myShots":[{"cell":5,"hit":true},{"cell":6,"hit":false},{"cell":15,"hit":true},{"cell":25,"hit":true}],"theirShots":[0,1,22],"sunk":${BattleshipRules.toJson(fleetCells.take(2))},"enemyShips":${BattleshipRules.toJson(fleetCells)}}""",
        info("battleship", "finished", turnMine = false, result = "win"), height = 1900, frames = 60
    )
    @Test fun battleshipBattleLight() = board(
        "games_ship_battle_light", GameKind.BATTLESHIP,
        """{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":[{"cell":5,"hit":true},{"cell":6,"hit":false},{"cell":44,"hit":false},{"cell":15,"hit":true}],"theirShots":[0,1,22,23,57],"sunk":[],"enemyShips":null}""", height = 1700
    )
    @Test fun battleshipBattleDark() = board(
        "games_ship_battle_dark", GameKind.BATTLESHIP,
        """{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":[{"cell":5,"hit":true},{"cell":6,"hit":false},{"cell":44,"hit":false},{"cell":15,"hit":true}],"theirShots":[0,1,22,23,57],"sunk":[],"enemyShips":null}""", dark = true, height = 1800
    )

    // Zielen per Doppeltipp: das gewählte Feld leuchtet grün, darüber steht, dass ein zweiter Tipp feuert; nach einem Treffer der Hinweis auf den Zusatzschuss
    private fun shipBoard(name: String, shots: String, dark: Boolean = false, lang: String = "de", target: Int? = null, aimPad: Boolean = false, height: Int = 1500, mine: Boolean = true, theirs: String = "[0,1,22,23,57]") =
        render(name, dark, 390, height, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    val game = info("battleship", turnMine = mine)
                    StatusChip(game, "Ben", tone = GameKind.BATTLESHIP.tone)
                    de.nicgeon.couplesapp.games.BattleshipBoard(
                        GameCtx(game, json("""{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":$shots,"theirShots":$theirs,"sunk":$shipSunk,"enemyShips":null}"""), "Ben", busy = false, send = {}),
                        aimPad = aimPad, initialTarget = target
                    )
                }
            }
        }
    // Ein versenkter 3er (nicht der erste Chip), damit die Flotten-Chips das richtige Schiff abhaken
    private val shipSunk = BattleshipRules.toJson(listOf(de.nicgeon.couplesapp.games.Ship(3, 6, 3, true))).toString()
    private val streakLast = """[{"cell":6,"hit":false},{"cell":44,"hit":false},{"cell":13,"hit":true},{"cell":14,"hit":true},{"cell":15,"hit":true}]"""
    @Test fun battleshipStreakLight() = shipBoard("games_ship_streak_light", streakLast)
    @Test fun battleshipStreakDark() = shipBoard("games_ship_streak_dark", streakLast, dark = true, lang = "en")
    @Test fun battleshipWaitingLight() = shipBoard("games_ship_waiting_light", missLast, mine = false, theirs = theirTurn)
    @Test fun battleshipWaitingDark() = shipBoard("games_ship_waiting_dark", missLast, dark = true, mine = false, theirs = theirTurn)
    @Test fun battleshipWaitingEnglish() = shipBoard("games_ship_waiting_en", missLast, lang = "en", mine = false, theirs = "[0,57]")
    // Bens laufender Zug: zwei Wasser aus früheren Zügen, dann zwei Treffer auf meine Flotte (nummeriert 1 und 2)
    private val theirTurn: String get() {
        val cells = BattleshipRules.randomFleet(Random(3)).flatMap { it.cells }
        val misses = (0 until 100).filter { it !in cells }
        return listOf(misses[0], misses[5], cells[0], cells[1]).joinToString(",", "[", "]")
    }
    private val missLast = """[{"cell":5,"hit":true},{"cell":6,"hit":false},{"cell":44,"hit":false}]"""
    private val hitLast = """[{"cell":6,"hit":false},{"cell":44,"hit":false},{"cell":5,"hit":true}]"""
    @Test fun battleshipArmedLight() = shipBoard("games_ship_armed_light", missLast, target = 34)
    @Test fun battleshipArmedDark() = shipBoard("games_ship_armed_dark", missLast, dark = true, target = 34)
    @Test fun battleshipArmedEnglish() = shipBoard("games_ship_armed_en", missLast, lang = "en", target = 77)
    @Test fun battleshipAgainLight() = shipBoard("games_ship_again_light", hitLast)
    @Test fun battleshipAgainEnglish() = shipBoard("games_ship_again_en", hitLast, lang = "en", dark = true)
    @Test fun battleshipAimPad() = shipBoard("games_ship_aimpad_light", missLast, aimPad = true, target = 15, height = 1900)

    // --- Memory ---
    private val faces = """["heart",null,null,"star",null,null,"heart",null,null,null,null,null,"moon",null,null,null]"""
    @Test fun memoryLight() = board("games_memory_light", GameKind.MEMORY, """{"deckKind":"symbols","faces":$faces,"matched":[false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false],"open":[],"miss":[0,3],"scores":[1,0]}""", height = 1000)
    @Test fun memoryDark() = board("games_memory_dark", GameKind.MEMORY, """{"deckKind":"symbols","faces":$faces,"matched":[true,false,false,false,false,false,true,false,false,false,false,false,false,false,false,false],"open":[12],"miss":[],"scores":[1,2]}""", dark = true, height = 1000)

    // --- Zeichnen und Raten ---
    private val picture = ("0".repeat(34) + "2".repeat(8) + "0".repeat(8) + "1".repeat(6) + "0".repeat(10) + "5".repeat(12) + "0".repeat(30) + "6".repeat(6) + "0".repeat(142)).take(256).padEnd(256, '0')
    @Test fun drawPickLight() = board("games_draw_pick_light", GameKind.DRAW, """{"lang":"de","round":0,"rounds":4,"phase":"pick","drawer":0,"maxGuesses":3,"choices":["Haus","Katze","Kuchen"],"word":null,"pixels":null,"guesses":[],"scores":[0,0],"last":null}""", height = 800)
    @Test fun drawEditDark() = board("games_draw_edit_dark", GameKind.DRAW, """{"lang":"de","round":1,"rounds":4,"phase":"draw","drawer":0,"maxGuesses":3,"choices":null,"word":"Katze","pixels":null,"guesses":[],"scores":[2,1],"last":{"word":"Haus","solved":true,"guesses":["Dach","Haus"],"pixels":"$picture","drawer":1}}""", dark = true, height = 1700)
    private val drawOver = """{"lang":"de","round":3,"rounds":4,"phase":"over","drawer":1,"maxGuesses":3,"choices":null,"word":null,"pixels":null,"guesses":["Auto","Haus"],"scores":[7,5],"last":{"word":"Haus","solved":true,"guesses":["Auto","Haus"],"pixels":"$picture","drawer":0}}"""
    @Test fun drawOverWinLight() = board("games_draw_over_win_light", GameKind.DRAW, drawOver, info("draw", "finished", turnMine = false, result = "win"), height = 1400, frames = 60)
    @Test fun drawOverLoseDark() = board("games_draw_over_lose_dark", GameKind.DRAW, drawOver.replace("[7,5]", "[5,7]"), info("draw", "finished", turnMine = false, result = "lose"), dark = true, height = 1400, frames = 60)
    @Test fun drawOverDrawEnglish() = board("games_draw_over_draw_en", GameKind.DRAW, drawOver.replace("[7,5]", "[6,6]").replace("\"lang\":\"de\"", "\"lang\":\"en\""), info("draw", "finished", turnMine = false, result = "draw"), lang = "en", height = 1400, frames = 60)
    @Test fun drawWaitDark() = board("games_draw_wait_dark", GameKind.DRAW, """{"lang":"de","round":1,"rounds":4,"phase":"draw","drawer":1,"maxGuesses":3,"choices":null,"word":null,"pixels":null,"guesses":[],"scores":[2,1],"last":null}""", info("draw", turnMine = false), dark = true, height = 900)
    @Test fun drawGuessLight() = board("games_draw_guess_light", GameKind.DRAW, """{"lang":"de","round":2,"rounds":4,"phase":"guess","drawer":1,"maxGuesses":3,"choices":null,"word":null,"pixels":"$picture","guesses":["Auto"],"scores":[2,3],"last":null}""", info("draw", turnMine = true), height = 1300)

    // --- Wörter-Duell ---
    private val wordleState = """{"lang":"de","length":5,"maxGuesses":6,"mine":[{"w":"TISCH","f":"aaapa"},{"w":"LIEBE","f":"pacaa"},{"w":"HERZE","f":"ccccc"}],"theirs":[{"w":"?????","f":"aapaa"},{"w":"?????","f":"cappa"}],"target":null}"""
    @Test fun wordleLight() = board("games_wordle_light", GameKind.WORDLE, wordleState, height = 1400)
    // Tippen im Feld: ein paar Tipps, Buchstaben in der aktuellen Zeile, Tastatur mit Farben (deutsch mit Umlauten, englisch, dunkel, nicht an der Reihe)
    private val wordleMid = """{"lang":"de","length":5,"maxGuesses":6,"mine":[{"w":"TISCH","f":"aaapa"},{"w":"LIEBE","f":"pacaa"}],"theirs":[{"w":"?????","f":"aapaa"},{"w":"?????","f":"cappa"}],"target":null}"""
    private val wordleMidEn = """{"lang":"en","length":5,"maxGuesses":6,"mine":[{"w":"EARTH","f":"ppaaa"},{"w":"JEANS","f":"appaa"}],"theirs":[{"w":"?????","f":"aapap"}],"target":null}"""
    @Test fun wordleTypingLight() = board("games_wordle_typing_light", GameKind.WORDLE, wordleMid, typed = "HER", height = 1300)
    @Test fun wordleTypingDark() = board("games_wordle_typing_dark", GameKind.WORDLE, wordleMid, info("wordle", turnMine = false), dark = true, typed = "KÄ", height = 1300)
    @Test fun wordleTypingEnglish() = board("games_wordle_typing_en", GameKind.WORDLE, wordleMidEn, lang = "en", typed = "APPLE", height = 1300)
    @Test fun wordleDoneDark() = board("games_wordle_done_dark", GameKind.WORDLE, wordleState.replace("\"target\":null", "\"target\":\"HERZE\""), info("wordle", "finished", turnMine = false, result = "win"), dark = true, height = 1400)

    // --- Wahrheit oder Pflicht (Kartenlook) ---
    private val tdChoose = """{"lang":"de","phase":"choose","round":2,"maxSkips":3,"card":null,"done":[1,2],"skips":[1,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":1,"skipped":false}}"""
    private val tdDoDare = """{"lang":"de","phase":"do","round":3,"maxSkips":3,"card":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage."},"done":[2,2],"skips":[1,1],"last":null}"""
    private val tdDoTruth = """{"lang":"de","phase":"do","round":3,"maxSkips":3,"card":{"type":"truth","text":"Welche kleine Angewohnheit von mir magst du am liebsten?"},"done":[2,1],"skips":[1,1],"last":null}"""
    @Test fun truthDareChooseLight() = board("games_td_choose_light", GameKind.TRUTHDARE, tdChoose, height = 1000)
    @Test fun truthDareChooseDark() = board("games_td_choose_dark", GameKind.TRUTHDARE, tdChoose, dark = true, height = 1000)
    @Test fun truthDareChooseWaitingLight() = board("games_td_choose_wait_light", GameKind.TRUTHDARE, tdChoose, info("truthdare", turnMine = false), height = 1000)
    @Test fun truthDareCardLight() = board("games_td_card_light", GameKind.TRUTHDARE, tdDoDare, height = 1200)
    @Test fun truthDareCardDark() = board("games_td_card_dark", GameKind.TRUTHDARE, tdDoTruth, dark = true, height = 1200)
    @Test fun truthDareCardWaitingDark() = board("games_td_card_wait_dark", GameKind.TRUTHDARE, tdDoTruth, info("truthdare", turnMine = false), dark = true, height = 1200)
    // Die geheime Karte der anderen Person: Art sichtbar, Text nicht
    private val tdHidden = """{"lang":"de","phase":"do","round":3,"maxSkips":3,"card":{"type":"dare","hidden":true},"done":[2,2],"skips":[1,1],"last":null}"""
    @Test fun truthDareHiddenLight() = board("games_td_hidden_light", GameKind.TRUTHDARE, tdHidden, info("truthdare", turnMine = false), height = 1200)
    @Test fun truthDareHiddenDarkEnglish() = board("games_td_hidden_en_dark", GameKind.TRUTHDARE, tdHidden.replace("\"lang\":\"de\"", "\"lang\":\"en\""), info("truthdare", turnMine = false), dark = true, lang = "en", height = 1200)
    @Test fun truthDareChooseSkippedHidden() = board(
        "games_td_choose_skipped_hidden", GameKind.TRUTHDARE,
        tdChoose.replace("\"last\":{\"type\":\"dare\",\"text\":\"Gib mir eine Minute lang eine Schulter- oder Handmassage.\",\"seat\":1,\"skipped\":false}", "\"last\":{\"type\":\"dare\",\"seat\":1,\"skipped\":true,\"hidden\":true}"), height = 1000
    )
    @Test fun truthDareEnglish() = board("games_td_en", GameKind.TRUTHDARE, """{"lang":"en","phase":"do","round":0,"maxSkips":3,"card":{"type":"dare","text":"Tell me three things you love about me without thinking."},"done":[0,0],"skips":[3,0],"last":null}""", lang = "en", height = 1200)
    @Test fun truthDareEnglishChoose() = board("games_td_choose_en", GameKind.TRUTHDARE, tdChoose.replace("\"lang\":\"de\"", "\"lang\":\"en\""), lang = "en", height = 1000)
    @Test fun truthDareOverLight() = board("games_td_over_light", GameKind.TRUTHDARE, tdChoose.replace("\"phase\":\"choose\"", "\"phase\":\"over\""), info("truthdare", "finished", turnMine = false, result = "done"), height = 1000)

    // Die Bewegung als Standbilder: Karte dreht sich weg, dreht sich auf, Stempel, Wegfliegen, Überspringen, aufsteigende Marken
    private fun tdFrame(name: String, state: String, stage: TdStage, anim: TdAnim, dark: Boolean = false, shown: String = state, pops: List<DeltaPop?> = listOf(null, null), skipPop: DeltaPop? = null, lang: String = "de", height: Int = 1000) =
        render(name, dark, 390, height, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    val game = info("truthdare")
                    StatusChip(game, "Ben", tone = GameKind.TRUTHDARE.tone)
                    TdContent(GameCtx(game, json(state), "Ben", busy = false, send = {}), tdView(json(state)), tdView(json(shown)), stage, anim, pops, skipPop, null) {}
                }
            }
        }
    @Test fun truthDareFlipOutLight() = tdFrame("games_td_flip_out_light", tdDoDare, TdStage.FlipOut("dare"), TdAnim(angle = { 62f }))
    @Test fun truthDareFlipInDark() = tdFrame("games_td_flip_in_dark", tdDoTruth, TdStage.FlipIn("truth"), TdAnim(angle = { -38f }), dark = true, height = 1200)
    private val tdAfterDone = """{"lang":"de","phase":"choose","round":4,"maxSkips":3,"card":null,"done":[3,2],"skips":[1,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":0,"skipped":false}}"""
    private val doneEvent = TdEvent.Finished(0, false, "dare", "Gib mir eine Minute lang eine Schulter- oder Handmassage.")
    @Test fun truthDareStampLight() = tdFrame("games_td_stamp_light", tdAfterDone, TdStage.Exit(doneEvent), TdAnim(stamp = { 0.6f }, ripple = { 0.35f }), shown = tdDoDare, height = 1200)
    @Test fun truthDareFlyingDark() = tdFrame("games_td_flying_dark", tdAfterDone, TdStage.Exit(doneEvent), TdAnim(exit = { 0.45f }, stamp = { 1f }), dark = true, pops = listOf(DeltaPop(1, 1), null), height = 1200)
    private val skipEvent = TdEvent.Finished(0, true, "dare", "Gib mir eine Minute lang eine Schulter- oder Handmassage.")
    private val tdAfterSkip = """{"lang":"de","phase":"choose","round":4,"maxSkips":3,"card":null,"done":[2,2],"skips":[2,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":0,"skipped":true}}"""
    @Test fun truthDareSkipLight() = tdFrame("games_td_skip_light", tdAfterSkip, TdStage.Exit(skipEvent), TdAnim(exit = { 0.3f }, stamp = { 1f }), skipPop = DeltaPop(-1, 1), height = 1200)
    @Test fun truthDareSkipEnglishDark() = tdFrame("games_td_skip_en_dark", tdAfterSkip.replace("\"lang\":\"de\"", "\"lang\":\"en\""), TdStage.Exit(skipEvent), TdAnim(exit = { 0.3f }, stamp = { 1f }), dark = true, skipPop = DeltaPop(-1, 1), lang = "en", height = 1200)
    @Test fun truthDarePopsLight() = tdFrame("games_td_pops_light", tdAfterDone, TdStage.Idle, TdAnim(), pops = listOf(DeltaPop(1, 1), null))

    // --- Bausteine der Spielkarten ---
    private fun cards(name: String, dark: Boolean, lang: String = "de") = render(name, dark, 390, 1180, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                GameKind.entries.take(4).forEach { k -> GameCardFrame(k) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(k.title), modifier = Modifier.padding(vertical = 14.dp)) } }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                    PointToken("Du", 5, LogoTone.HONEY, you = true, pop = DeltaPop(3, 1))
                    PointToken("Ben", 4, LogoTone.HONEY, pop = DeltaPop(-1, 2))
                }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) { DeltaChip(2); DeltaChip(-1); DeltaChip(-1, label = "\u22121 übrig") }
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    GameSeal(SealKind.WIN, LogoTone.VIOLET, "Gewonnen", size = 84.dp, animate = false)
                    GameSeal(SealKind.DRAW, LogoTone.VIOLET, "Remis", size = 84.dp, animate = false)
                    GameSeal(SealKind.LOSE, LogoTone.VIOLET, "Verloren", size = 84.dp, animate = false)
                }
            }
        }
    }
    @Test fun cardsLight() = cards("games_cards_light", false)
    @Test fun cardsDark() = cards("games_cards_dark", true)

    // --- Zeichnen: Fokus-Modus und die Ansichten auf der Karte ---
    private val apple = PixelArt.blank().let { var p = it; for (i in listOf(54, 55, 56, 57, 70, 71, 72, 73, 74, 86, 87, 88, 89, 90, 102, 103, 104, 105, 106, 119, 120, 121, 122)) p = PixelArt.paint(p, i, if (i < 60) '5' else '2'); p }
    private fun focus(name: String, dark: Boolean, lang: String = "de", pixels: String = apple, tool: DrawTool = DrawTool.BRUSH, color: Char = '3', notice: String = "", partner: String = "Ben", word: String = "Apfel") =
        render(name, dark, 390, 800, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                DrawFocusContent(word, 2, 4, partner, pixels, color, tool, enabled = true, canFinish = PixelArt.isValid(pixels), canUndo = PixelArt.hasInk(pixels), notice = notice, onPaint = {}, onColor = {}, onTool = {}, onClear = {}, onFinish = {}, onBack = {})
            }
        }
    @Test fun drawFocusLight() = focus("games_draw_focus_light", false)
    @Test fun drawFocusDark() = focus("games_draw_focus_dark", true, tool = DrawTool.ERASER)
    @Test fun drawFocusEnglish() = focus("games_draw_focus_en", false, "en", tool = DrawTool.FILL, word = "Cake")
    @Test fun drawFocusEmptyLight() = focus("games_draw_focus_empty_light", false, pixels = PixelArt.blank(), partner = "Liebste Schnuffelmaus von allen auf der Welt", notice = "Das Bild ist zu leer oder ungültig")

    // --- Wer kennt wen besser? (Raterunden) ---
    private val kqChoice = """{"t":"choice","q":"Was machst du an einem freien Sonntag am liebsten?","o":"Was macht {name} an einem freien Sonntag am liebsten?","a":["Ausschlafen und gemütlich frühstücken","Raus in die Natur","Freunde oder Familie treffen","Nichts planen und treiben lassen"]}"""
    private val kqGauge = """{"t":"gauge","q":"Wie sehr magst du Überraschungen?","o":"Wie sehr mag {name} Überraschungen?","e":["Gar nicht","Sehr gern"]}"""
    private val kqRank = """{"t":"rank","q":"Ordne diese Urlaubsarten: Ganz oben steht, was du am liebsten machst.","o":"Wie ordnet {name} diese Urlaubsarten? Ganz oben steht das Liebste.","a":["Strand und Meer","Städtetrip","Wandern in den Bergen","Wellness und Ruhe"]}"""
    private val kqChoice2 = """{"t":"choice","q":"Welches Frühstück wählst du?","o":"Welches Frühstück wählt {name}?","a":["Süß","Herzhaft"]}"""
    private val kqGauge2 = """{"t":"gauge","q":"Wie ordentlich bist du?","o":"Wie ordentlich ist {name}?","e":["Chaotisch","Sehr ordentlich"]}"""
    private val kqRank2 = """{"t":"rank","q":"Ordne die Jahreszeiten: Ganz oben steht deine liebste.","o":"Wie ordnet {name} die Jahreszeiten? Ganz oben steht die liebste.","a":["Frühling","Sommer","Herbst","Winter"]}"""
    private fun know(first: String, second: String = "$kqChoice2,$kqGauge2,$kqRank2", phase: String, ans: String = "[null,null,null,null,null,null]", guess: String = "[null,null,null,null,null,null]", pts: String = "[null,null,null,null,null,null]",
                     guessed: String = "[false,false,false,false,false,false]", answered: String = "[false,false,false,false,false,false]", scores: String = "") =
        """{"lang":"de","first":1,"phase":"$phase","qs":[$first,$second],"answered":$answered,"guessed":$guessed,"ans":$ans,"guess":$guess,"pts":$pts$scores}"""
    private val round1 = "$kqChoice,$kqGauge,$kqRank"
    private fun knowBoard(name: String, state: String, game: GameInfo, dark: Boolean = false, lang: String = "de", height: Int = 1200, preset: String = "", reveal: Int? = null, switchSeen: Boolean = false, frames: Int = 2) =
        render(name, dark, 390, height, frames = frames, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    StatusChip(game, "Ben", tone = GameKind.KNOWME.tone)
                    de.nicgeon.couplesapp.games.KnowMeBoard(GameCtx(game, json(state), "Ben", busy = false, send = {}), preset, reveal, switchSeen)
                }
            }
        }
    private val knowMine = info("knowme", seat = 1, turnMine = true)
    private val knowTheirs = info("knowme", seat = 1, turnMine = false)
    private val knowSeat0 = info("knowme", seat = 0, turnMine = true)

    @Test fun knowAnswerChoiceLight() = knowBoard("games_know_answer_choice_light", know(round1, phase = "answer1"), knowMine, preset = "1", height = 900)
    @Test fun knowAnswerGaugeDark() = knowBoard("games_know_answer_gauge_dark", know("$kqGauge,$kqChoice,$kqRank", phase = "answer1"), knowMine, dark = true, preset = "4", height = 800)
    @Test fun knowAnswerRankLight() = knowBoard("games_know_answer_rank_light", know("$kqRank,$kqChoice,$kqGauge", phase = "answer1"), knowMine, preset = "2,0", height = 1000)
    @Test fun knowAnswerRankEnglish() = knowBoard("games_know_answer_rank_en", know("$kqRank,$kqChoice,$kqGauge", phase = "answer1"), knowMine, lang = "en", preset = "2,0,3,1", height = 1000)
    // Platz 0 raet die Antworten von Platz 1 (ans der ersten Runde sind nur fuer getippte Fragen sichtbar)
    private val g1 = "[false,false,false,false,false,false]"
    @Test fun knowGuessChoiceLight() = knowBoard("games_know_guess_choice_light", know(round1, phase = "guess1", answered = "[true,true,true,false,false,false]"), knowSeat0, preset = "0", height = 900)
    @Test fun knowGuessRankDark() = knowBoard("games_know_guess_rank_dark", know("$kqRank,$kqChoice,$kqGauge", phase = "guess1", answered = "[true,true,true,false,false,false]"), knowSeat0, dark = true, preset = "1,0", height = 1000)
    // Aufloesung: daneben, knapp daneben (Regler und Rangfolge), richtig
    @Test fun knowRevealMissLight() = knowBoard("games_know_reveal_miss_light", know(round1, phase = "guess1", answered = "[true,true,true,false,false,false]", guessed = "[true,false,false,false,false,false]", ans = "[1,null,null,null,null,null]", guess = "[0,null,null,null,null,null]", pts = "[0,null,null,null,null,null]"), knowSeat0, reveal = 0, height = 1000)
    @Test fun knowRevealNearGaugeDark() = knowBoard("games_know_reveal_near_gauge_dark", know("$kqGauge,$kqChoice,$kqRank", phase = "guess1", answered = "[true,true,true,false,false,false]", guessed = "[true,false,false,false,false,false]", ans = "[4,null,null,null,null,null]", guess = "[3,null,null,null,null,null]", pts = "[1,null,null,null,null,null]"), knowSeat0, dark = true, reveal = 0, height = 900)
    @Test fun knowRevealNearRankLight() = knowBoard("games_know_reveal_near_rank_light", know("$kqRank,$kqChoice,$kqGauge", phase = "guess1", answered = "[true,true,true,false,false,false]", guessed = "[true,false,false,false,false,false]", ans = "[[0,2,1,3],null,null,null,null,null]", guess = "[[0,1,2,3],null,null,null,null,null]", pts = "[1,null,null,null,null,null]"), knowSeat0, reveal = 0, height = 1100)
    @Test fun knowRevealFullEnglish() = knowBoard("games_know_reveal_full_en", know(round1, phase = "guess1", answered = "[true,true,true,false,false,false]", guessed = "[true,false,false,false,false,false]", ans = "[1,null,null,null,null,null]", guess = "[1,null,null,null,null,null]", pts = "[2,null,null,null,null,null]"), knowSeat0, lang = "en", reveal = 0, height = 1000)
    // Wechsel, Warten
    @Test fun knowSwitchLight() = knowBoard("games_know_switch_light", know(round1, phase = "answer2", answered = "[true,true,true,false,false,false]", guessed = "[true,true,true,false,false,false]", ans = "[1,4,[0,1,2,3],null,null,null]", guess = "[1,3,[0,2,1,3],null,null,null]", pts = "[2,1,1,null,null,null]"), knowSeat0, height = 600)
    @Test fun knowSwitchDark() = knowBoard("games_know_switch_dark", know(round1, phase = "answer2", answered = "[true,true,true,false,false,false]", guessed = "[true,true,true,false,false,false]", ans = "[1,4,[0,1,2,3],null,null,null]", guess = "[1,3,[0,2,1,3],null,null,null]", pts = "[2,1,1,null,null,null]"), knowSeat0, dark = true, height = 600)
    @Test fun knowWaitAnswerLight() = knowBoard("games_know_wait_answer_light", know(round1, phase = "answer1"), knowTheirs.copy(seat = 0), height = 500)
    @Test fun knowWaitGuessDark() = knowBoard("games_know_wait_guess_dark", know(round1, phase = "guess1", answered = "[true,true,true,false,false,false]", guessed = "[true,true,false,false,false,false]", ans = "[1,4,[0,1,2,3],null,null,null]"), knowTheirs, dark = true, height = 500)
    // Ergebnis: gewonnen (hell), verloren (dunkel, englisch), unentschieden
    private fun knowEnd(s0: Int, s1: Int) = know(
        round1, phase = "over", answered = "[true,true,true,true,true,true]", guessed = "[true,true,true,true,true,true]",
        ans = "[1,4,[0,1,2,3],0,3,[3,2,1,0]]", guess = "[0,3,[0,2,1,3],0,2,[3,2,1,0]]", pts = "[0,1,1,2,1,2]", scores = ""","scores":[$s0,$s1]"""
    )
    @Test fun knowResultWinLight() = knowBoard("games_know_result_win_light", knowEnd(5, 2), info("knowme", "finished", seat = 0, turnMine = false, result = "win"), height = 1500, frames = 60)
    @Test fun knowResultLoseDarkEnglish() = knowBoard("games_know_result_lose_dark_en", knowEnd(5, 2), info("knowme", "finished", seat = 1, turnMine = false, result = "lose"), dark = true, lang = "en", height = 1500, frames = 60)
    @Test fun knowResultDrawLight() = knowBoard("games_know_result_draw_light", knowEnd(4, 4), info("knowme", "finished", seat = 0, turnMine = false, result = "draw"), height = 1500, frames = 60)
    @Test fun knowLegacyLight() = knowBoard("games_know_legacy_light", """{"legacy":true,"scores":[3,2]}""", info("knowme", "finished", seat = 0, turnMine = false, result = "win"), height = 400)
}
