package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.update.UpdateCard
import de.nicgeon.couplesapp.update.UpdatePhase
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Die Karte „Version 0.5.1 ist da“ in allen Phasen: angeboten, lädt, bereit, Erlaubnis fehlt, Fehler. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class UpdateRenderTest : RenderTestBase() {
    private fun all(name: String, dark: Boolean, lang: String = "de") = render(name, dark, 390, 844, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                UpdateCard("0.5.1", UpdatePhase.Idle, {}, {})
                UpdateCard("0.5.1", UpdatePhase.Loading(4_200_000, 10_000_000), {}, {})
                UpdateCard("0.5.1", UpdatePhase.Ready(File("x.apk")), {}, {})
                UpdateCard("0.5.1", UpdatePhase.NeedsPermission, {}, {})
                UpdateCard("0.5.1", UpdatePhase.Failed("Die Prüfsumme stimmt nicht."), {}, {})
            }
        }
    }

    @Test fun light() = all("update_cards_light", false)
    @Test fun dark() = all("update_cards_dark", true)
    @Test fun english() = all("update_cards_en", false, "en")
}
