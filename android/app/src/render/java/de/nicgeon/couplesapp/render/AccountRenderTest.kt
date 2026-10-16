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
import de.nicgeon.couplesapp.account.AccountTiles
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Konto-Übersicht: alle Kacheln gleich groß (390 dp breit). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class AccountRenderTest : RenderTestBase() {
    private fun tiles(name: String, dark: Boolean, lang: String, w: Int = 390) =
        render(name, dark, w, 844, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) { AccountTiles { } }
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
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) { AccountTiles { } }
        }
    }
}
