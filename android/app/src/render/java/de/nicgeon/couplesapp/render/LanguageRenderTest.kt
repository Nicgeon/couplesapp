package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.CoupleLanguageRow
import de.nicgeon.couplesapp.account.CoupleLanguageSheetContent
import de.nicgeon.couplesapp.account.SettingsCard
import de.nicgeon.couplesapp.games.GameInfo
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.GameLang
import de.nicgeon.couplesapp.games.GameLanguageSheetContent
import de.nicgeon.couplesapp.games.GameTotals
import de.nicgeon.couplesapp.games.GamesHub
import de.nicgeon.couplesapp.games.LangChip
import de.nicgeon.couplesapp.games.tone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sprache: das Blatt beim Einladen zum Wörter-Duell, die Sprachhinweise auf den Spielkarten, die Zeile und das Blatt in Konto > Paar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1100dp-xhdpi")
class LanguageRenderTest : RenderTestBase() {
    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1100, content: @androidx.compose.runtime.Composable () -> Unit) =
        render(name, dark, 390, height, frames = 4, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    // --- Blatt beim Einladen ---
    private fun sheet(name: String, dark: Boolean, selected: GameLang, couple: GameLang?, lang: String = "de") = page(name, dark, lang, 760) {
        GameLanguageSheetContent(GameKind.WORDLE, "Ben", selected, couple, busy = false, onSelect = {}, onInvite = {}, onChangeCouple = {}, onDismiss = {})
    }
    @Test fun sheetLight() = sheet("lang_sheet_light", false, GameLang.DE, GameLang.DE)
    @Test fun sheetDark() = sheet("lang_sheet_dark", true, GameLang.DE, GameLang.DE)
    @Test fun sheetEnglishChosen() = sheet("lang_sheet_en", false, GameLang.EN, GameLang.DE, "en")
    @Test fun sheetNoDefault() = sheet("lang_sheet_nodefault_light", false, GameLang.DE, null)

    // --- Karten mit Sprachhinweis: laufende Partie, Einladung an mich, meine Einladung ---
    private val games = listOf(
        GameInfo("1", "wordle", "active", seat = 0, turnMine = true, lang = "de"),
        GameInfo("2", "wordle", "invited", seat = 1, turnMine = false, lang = "de"),
        GameInfo("3", "draw", "active", seat = 0, turnMine = false)
    )
    private val waiting = listOf(GameInfo("4", "wordle", "invited", seat = 0, turnMine = false, lang = "en"), GameInfo("5", "knowme", "active", seat = 0, turnMine = false))
    private fun hub(name: String, dark: Boolean, list: List<GameInfo>, lang: String = "de") = page(name, dark, lang, 1900) {
        GamesHub(list, "Ben", busy = false, message = "", totals = GameTotals(), onHistory = {}, onBack = {}, onOpen = {}, onCreate = {}, onAccept = {}, onDecline = {}, onRemove = {})
    }
    @Test fun hubInviteLight() = hub("lang_hub_light", false, games)
    @Test fun hubInviteDark() = hub("lang_hub_dark", true, games)
    @Test fun hubInviteEnglish() = hub("lang_hub_en", false, listOf(games[0].copy(lang = "en"), games[1].copy(lang = "en")), "en")
    @Test fun hubWaitingLight() = hub("lang_hub_waiting_light", false, waiting)
    @Test fun headerChip() = page("lang_chip_light", false, height = 200) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { LangChip(GameLang.DE, GameKind.WORDLE.tone); LangChip(GameLang.EN, GameKind.WORDLE.tone) }
        }
    }

    // --- Konto > Paar ---
    private fun row(name: String, dark: Boolean, current: String?, lang: String = "de") = page(name, dark, lang, 260) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsCard { CoupleLanguageRow(current) {} }
            SettingsCard { CoupleLanguageRow(null) {} }
        }
    }
    @Test fun rowLight() = row("lang_row_light", false, "de")
    @Test fun rowDark() = row("lang_row_dark", true, "en")
    @Test fun rowEnglish() = row("lang_row_en", false, "de", "en")

    private fun coupleSheet(name: String, dark: Boolean, current: String?, error: String = "", lang: String = "de") = page(name, dark, lang, 840) {
        CoupleLanguageSheetContent(current, busy = false, error = error, onSave = {})
    }
    @Test fun coupleSheetLight() = coupleSheet("lang_couple_sheet_light", false, "de")
    @Test fun coupleSheetDark() = coupleSheet("lang_couple_sheet_dark", true, "en")
    @Test fun coupleSheetNone() = coupleSheet("lang_couple_sheet_none_light", false, null)
    @Test fun coupleSheetEnglish() = coupleSheet("lang_couple_sheet_en", false, "de", error = "No connection", lang = "en")
}
