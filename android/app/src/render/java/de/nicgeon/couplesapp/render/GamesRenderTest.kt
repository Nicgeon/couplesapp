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
import de.nicgeon.couplesapp.games.TurnFrame
import de.nicgeon.couplesapp.games.FleetEditor
import de.nicgeon.couplesapp.games.GameHaptics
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

    private fun board(name: String, kind: GameKind, state: String, game: GameInfo = info(kind.wire), dark: Boolean = false, lang: String = "de", height: Int = 1500, typed: String = "") =
        render(name, dark, 390, height, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    StatusChip(game, "Ben")
                    TurnFrame(mine = game.isActive && game.turnMine) { GameBody(kind, GameCtx(game, json(state), "Ben", busy = false, send = {}), initialText = typed) }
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
    @Test fun tictactoeLight() = board("games_ttt_light", GameKind.TICTACTOE, """{"board":[1,2,1,0,2,0,0,0,0],"last":4}""", height = 900)
    @Test fun tictactoeWonDark() = board("games_ttt_won_dark", GameKind.TICTACTOE, """{"board":[1,1,1,2,2,0,0,0,0],"line":[0,1,2],"last":2}""", info("tictactoe", "finished", turnMine = false, result = "win"), dark = true, height = 900)
    private val c4Board = (0 until 42).map { i -> when { i == 38 -> 1; i == 37 -> 2; i == 36 -> 1; i == 31 -> 2; i == 30 -> 1; i == 24 -> 2; i == 39 -> 2; i == 40 -> 1; i == 41 -> 2; else -> 0 } }
    @Test fun connect4Light() = board("games_c4_light", GameKind.CONNECT4, """{"board":$c4Board,"last":39}""", height = 1000)
    @Test fun connect4WonDark() = board("games_c4_won_dark", GameKind.CONNECT4, """{"board":${(0 until 42).map { if (it in listOf(35, 36, 37, 38)) 1 else if (it in listOf(28, 29, 30)) 2 else 0 }},"line":[35,36,37,38],"last":38}""", info("connect4", "finished", turnMine = false, result = "win"), dark = true, height = 1000)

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

    @Test fun battleshipBattleDark() = board(
        "games_ship_battle_dark", GameKind.BATTLESHIP,
        """{"phase":"battle","size":10,"ready":[true,true],"myShips":$fleet,"myShots":[{"cell":5,"hit":true},{"cell":6,"hit":false},{"cell":44,"hit":false},{"cell":15,"hit":true}],"theirShots":[0,1,22,23,57],"sunk":[],"enemyShips":null}""", dark = true, height = 1800
    )

    // --- Memory ---
    private val faces = """["heart",null,null,"star",null,null,"heart",null,null,null,null,null,"moon",null,null,null]"""
    @Test fun memoryLight() = board("games_memory_light", GameKind.MEMORY, """{"deckKind":"symbols","faces":$faces,"matched":[false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false],"open":[],"miss":[0,3],"scores":[1,0]}""", height = 1000)
    @Test fun memoryDark() = board("games_memory_dark", GameKind.MEMORY, """{"deckKind":"symbols","faces":$faces,"matched":[true,false,false,false,false,false,true,false,false,false,false,false,false,false,false,false],"open":[12],"miss":[],"scores":[1,2]}""", dark = true, height = 1000)

    // --- Zeichnen und Raten ---
    private val picture = ("0".repeat(34) + "2".repeat(8) + "0".repeat(8) + "1".repeat(6) + "0".repeat(10) + "5".repeat(12) + "0".repeat(30) + "6".repeat(6) + "0".repeat(142)).take(256).padEnd(256, '0')
    @Test fun drawPickLight() = board("games_draw_pick_light", GameKind.DRAW, """{"lang":"de","round":0,"rounds":4,"phase":"pick","drawer":0,"maxGuesses":3,"choices":["Haus","Katze","Kuchen"],"word":null,"pixels":null,"guesses":[],"scores":[0,0],"last":null}""", height = 800)
    @Test fun drawEditDark() = board("games_draw_edit_dark", GameKind.DRAW, """{"lang":"de","round":1,"rounds":4,"phase":"draw","drawer":0,"maxGuesses":3,"choices":null,"word":"Katze","pixels":null,"guesses":[],"scores":[2,1],"last":{"word":"Haus","solved":true,"guesses":["Dach","Haus"],"pixels":"$picture","drawer":1}}""", dark = true, height = 1700)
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

    // --- Wahrheit oder Pflicht ---
    @Test fun truthDareChooseLight() = board("games_td_choose_light", GameKind.TRUTHDARE, """{"lang":"de","phase":"choose","round":2,"maxSkips":3,"card":null,"done":[1,1],"skips":[0,1],"last":{"type":"dare","text":"Gib mir eine Minute lang eine Schulter- oder Handmassage.","seat":1,"skipped":false}}""", height = 800)
    @Test fun truthDareCardDark() = board("games_td_card_dark", GameKind.TRUTHDARE, """{"lang":"de","phase":"do","round":3,"maxSkips":3,"card":{"type":"truth","text":"Welche kleine Angewohnheit von mir magst du am liebsten?"},"done":[2,1],"skips":[1,1],"last":null}""", dark = true, height = 800)
    @Test fun truthDareEnglish() = board("games_td_en", GameKind.TRUTHDARE, """{"lang":"en","phase":"do","round":0,"maxSkips":3,"card":{"type":"dare","text":"Tell me three things you love about me without thinking."},"done":[0,0],"skips":[0,0],"last":null}""", lang = "en", height = 800)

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
    private fun knowBoard(name: String, state: String, game: GameInfo, dark: Boolean = false, lang: String = "de", height: Int = 1200, preset: String = "", reveal: Int? = null, switchSeen: Boolean = false) =
        render(name, dark, 390, height, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    StatusChip(game, "Ben")
                    TurnFrame(mine = game.isActive && game.turnMine) { de.nicgeon.couplesapp.games.KnowMeBoard(GameCtx(game, json(state), "Ben", busy = false, send = {}), preset, reveal, switchSeen) }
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
    @Test fun knowResultWinLight() = knowBoard("games_know_result_win_light", knowEnd(5, 2), info("knowme", "finished", seat = 0, turnMine = false, result = "win"), height = 1500)
    @Test fun knowResultLoseDarkEnglish() = knowBoard("games_know_result_lose_dark_en", knowEnd(5, 2), info("knowme", "finished", seat = 1, turnMine = false, result = "lose"), dark = true, lang = "en", height = 1500)
    @Test fun knowResultDrawLight() = knowBoard("games_know_result_draw_light", knowEnd(4, 4), info("knowme", "finished", seat = 0, turnMine = false, result = "draw"), height = 1500)
    @Test fun knowLegacyLight() = knowBoard("games_know_legacy_light", """{"legacy":true,"scores":[3,2]}""", info("knowme", "finished", seat = 0, turnMine = false, result = "win"), height = 400)
}
