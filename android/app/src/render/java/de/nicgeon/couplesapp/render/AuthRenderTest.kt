package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.auth.AuthHeader
import de.nicgeon.couplesapp.auth.ConnectedChip
import de.nicgeon.couplesapp.auth.ServerAddress
import de.nicgeon.couplesapp.auth.ServerStepContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Anmeldung (Entwurf „Server beim ersten Start“): Frage nach dem Server leer, beim Tippen, beim Prüfen, mit Fehler; danach „Verbunden mit“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class AuthRenderTest : RenderTestBase() {
    private fun step(name: String, dark: Boolean, lang: String, value: String, busy: Boolean = false, problem: ServerAddress.Check? = null) =
        render(name, dark, 390, 844, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AuthHeader(showTagline = true)
                    ServerStepContent(value, { }, busy, problem, onContinue = { }, onHelp = { })
                }
            }
        }

    @Test fun empty() = step("auth_server_empty", false, "de", "")
    @Test fun typing() = step("auth_server_typing_dark", true, "de", "cp.beispiel.de")
    @Test fun checking() = step("auth_server_checking", false, "de", "cp.beispiel.de", busy = true)
    @Test fun notCouples() = step("auth_server_error", false, "de", "https://beispiel.de", problem = ServerAddress.Check.NOT_COUPLES)
    @Test fun offlineEn() = step("auth_server_offline_en_dark", true, "en", "https://cp.example.org", problem = ServerAddress.Check.OFFLINE)

    private fun connected(name: String, dark: Boolean, lang: String) = render(name, dark, 390, 300, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AuthHeader(showTagline = false)
                ConnectedChip("cp.beispiel.de", onChange = { })
            }
        }
    }

    @Test fun connectedLight() = connected("auth_connected", false, "de")
    @Test fun connectedDarkEn() = connected("auth_connected_dark_en", true, "en")
}
