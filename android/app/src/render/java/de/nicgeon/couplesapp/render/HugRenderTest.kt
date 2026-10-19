package de.nicgeon.couplesapp.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.HugState
import de.nicgeon.couplesapp.touch.HugScreen
import de.nicgeon.couplesapp.touch.TouchController
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Umarmung: der Bildschirm, wenn der Partner wartet, wenn er nicht mehr dabei ist und wenn man selbst hält. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class HugRenderTest : RenderTestBase() {
    private fun hug(name: String, h: HugState, dark: Boolean = true, lang: String = "de") = render(name, dark, 390, 844, frames = 4, lang = lang) {
        val c = TouchController(ApiClient("http://localhost"), "t").also { it.applyHug(h) }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { HugScreen(c, "Claude") }
    }

    @Test fun inviterIsHere() = hug("hug_invited_here", HugState(state = "invited", partnerHere = true, expiresInSec = 1700))
    @Test fun inviterIsAway() = hug("hug_invited_away", HugState(state = "invited", partnerHere = false, expiresInSec = 900))
    @Test fun inviterIsAwayEnglishLight() = hug("hug_invited_away_en", HugState(state = "invited", partnerHere = false, expiresInSec = 900), dark = false, lang = "en")
    @Test fun iHold() = hug("hug_holding", HugState(state = "holding", meHolding = true, partnerHere = false, expiresInSec = 900))
}
