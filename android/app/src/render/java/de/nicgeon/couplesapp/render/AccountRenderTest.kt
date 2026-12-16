package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.AccountOverviewContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Konto-Übersicht in drei Gruppen (390 dp breit). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class AccountRenderTest : RenderTestBase() {
    private fun tiles(name: String, dark: Boolean, lang: String, w: Int = 390) =
        render(name, dark, w, 844, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                AccountOverviewContent("Anna", "Ben", "anna@example.org", onOpen = { }, onLogout = { })
            }
        }

    @Test fun german() = tiles("account_tiles_de", false, "de")
    @Test fun germanDark() = tiles("account_tiles_de_dark", true, "de")
    @Test fun english() = tiles("account_tiles_en", false, "en")
}

/** Dasselbe auf einem schmalen Gerät, wo Texte eher umbrechen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w320dp-h700dp-xhdpi")
class AccountNarrowRenderTest : RenderTestBase() {
    @Test fun narrowGerman() = render("account_tiles_narrow_de", false, 320, 700, frames = 4, lang = "de") {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            AccountOverviewContent("Anna", "Ben", "anna@example.org", onOpen = { }, onLogout = { })
        }
    }
}

/** Spitzname (Konto > Paar): die Zeile mit Hinweis und das Blatt, mit und ohne Namen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class NicknameRenderTest : RenderTestBase() {
    private fun row(name: String, dark: Boolean, lang: String, nick: String?) = render(name, dark, 390, 300, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                de.nicgeon.couplesapp.account.NicknameRow("Ben", nick) { }
                de.nicgeon.couplesapp.account.NicknameHint("Ben")
            }
        }
    }

    private fun sheet(name: String, dark: Boolean, lang: String, current: String?, error: String = "") = render(name, dark, 390, 640, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            de.nicgeon.couplesapp.account.NicknameSheetContent("Ben", current, busy = false, error = error, onSave = { }, onDismiss = { })
        }
    }

    @Test fun rowSet() = row("nick_row_de", false, "de", "Bärchen")
    @Test fun rowEmptyDark() = row("nick_row_empty_de_dark", true, "de", null)
    @Test fun sheetFilled() = sheet("nick_sheet_de", false, "de", "Bärchen")
    @Test fun sheetFilledDark() = sheet("nick_sheet_de_dark", true, "de", "Bärchen")
    @Test fun sheetEmptyEnglish() = sheet("nick_sheet_empty_en", false, "en", null)
    @Test fun sheetError() = sheet("nick_sheet_error_de", false, "de", null, error = "Der Spitzname konnte nicht gespeichert werden: keine Verbindung")
}

/** Über-Seite: Wortbild, Version, Rundgang, Schriften, Bibliotheken und eigene Lizenz (ganz, deshalb sehr hoch), dazu das Blatt mit dem Lizenztext. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h2200dp-xhdpi")
class AboutRenderTest : RenderTestBase() {
    private fun about(name: String, dark: Boolean, lang: String, h: Int = 2200) = render(name, dark, 390, h, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            de.nicgeon.couplesapp.about.AboutScreen(onBack = { })
        }
    }

    @Test fun german() = about("about_de", false, "de")
    @Test fun germanDark() = about("about_de_dark", true, "de")
    @Test fun englishDark() = about("about_en_dark", true, "en")

    private fun license(name: String, which: de.nicgeon.couplesapp.about.OssLicense, dark: Boolean, lang: String) = render(name, dark, 390, 844, frames = 4, lang = lang) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val text = context.resources.openRawResource(which.raw).bufferedReader().use { it.readText() }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
            de.nicgeon.couplesapp.about.LicenseSheetContent(which, text, onClose = { }, modifier = Modifier.padding(top = 24.dp))
        }
    }

    @Test fun apache() = license("about_license_apache", de.nicgeon.couplesapp.about.OssLicense.APACHE_2, false, "de")
    @Test fun oflDark() = license("about_license_ofl_dark", de.nicgeon.couplesapp.about.OssLicense.OFL, true, "en")
}
