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
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.GameLogo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Die acht Minispiel-Logos in den Größen der App (Karte 48, Zeile 44, Kopf 32) und groß, hell und dunkel; zum Vergleich mit dem Entwurf. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h620dp-xhdpi")
class GameLogosRenderTest : RenderTestBase() {
    private fun logos(name: String, dark: Boolean) = render(name, dark, 390, 620) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                for (size in listOf(80, 48, 44, 32)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (size > 60) 6.dp else 8.dp)) {
                        GameKind.entries.forEach { GameLogo(it, size.dp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { GameKind.entries.forEach { GameLogo(it, 32.dp, dimmed = true) } }
            }
        }
    }
    @Test fun logosLight() = logos("games_logos_light", false)
    @Test fun logosDark() = logos("games_logos_dark", true)
}
