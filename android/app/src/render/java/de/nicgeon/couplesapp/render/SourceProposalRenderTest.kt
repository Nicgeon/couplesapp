package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PhotoSourceProposal
import de.nicgeon.couplesapp.memories.ProposalSection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Vorschlag für die Fotoquelle: der des Partners (Annehmen, Anders einrichten, Ablehnen) und der eigene, der auf Antwort wartet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h700dp-xhdpi")
class SourceProposalRenderTest : RenderTestBase() {
    private fun card(name: String, dark: Boolean, p: PhotoSourceProposal, lang: String = "de", changing: Boolean = false) = render(name, dark, 390, 700, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProposalSection(p, "Ben", changing, busy = false, onAccept = {}, onChange = {}, onDecline = {})
            }
        }
    }

    private val immich = PhotoSourceProposal(mine = false, type = "immich", immichHost = "fotos.example.org", immichAlbum = "Unsere Fotos")

    @Test fun theirsLight() = card("source_theirs_light", false, immich)
    @Test fun theirsDark() = card("source_theirs_dark", true, immich)
    @Test fun theirsOwnEnglish() = card("source_theirs_own_en", false, PhotoSourceProposal(mine = false, type = "own"), lang = "en")
    @Test fun mineLight() = card("source_mine_light", false, immich.copy(mine = true))
    @Test fun mineDarkEnglish() = card("source_mine_dark_en", true, immich.copy(mine = true), lang = "en")
}
