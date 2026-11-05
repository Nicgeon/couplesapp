package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.home.HomeNavBar
import de.nicgeon.couplesapp.home.HubFacts
import de.nicgeon.couplesapp.home.MemoriesHubPage
import de.nicgeon.couplesapp.home.NavSlot
import de.nicgeon.couplesapp.home.RaisedTouchFab
import de.nicgeon.couplesapp.home.TogetherPage
import de.nicgeon.couplesapp.home.memoryLooks
import de.nicgeon.couplesapp.home.togetherGroups
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchController
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Es ist einiges offen: Frage, welkende Pflanze, hungriges Haustier, Spielzug, Termin in 17 Tagen, ein Gutschein, neuer Rückblick. */
private val BUSY = HubFacts(
    partnerName = "Ben", dailyOpen = true, streakDays = 12, plantWilt = 1, petName = "Mimi", petStatus = "HUNGRY", gameTurns = 1,
    countdownName = "Urlaub", countdownDays = 17, points = 120, vouchersToConfirm = 1, reviewNew = true
)

/** Und ruhig: nichts offen. */
private val CALM = HubFacts(partnerName = "Ben", streakDays = 12, petName = "Mimi", countdownName = "Urlaub", countdownDays = 17, points = 120)

/**
 * Die Leiste mit fünf Plätzen und die beiden Verteiler-Seiten (Fenster 390 × 844 dp). Die Leiste ist die echte (`HomeNavBar`), der Berühren-Knopf liegt wie
 * in der App als eigene Ebene darüber. Prüft auch, dass „Erinnerungen“ bei großer Systemschrift in seinen Platz passt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class NavHubRenderTest : RenderTestBase() {

    @Composable
    private fun Screen(w: Int, h: Int, slot: NavSlot, fontScale: Float, page: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
            LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")
        ) {
            Surface(Modifier.size(w.dp, h.dp), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { page() }
                        HomeNavBar(selected = slot, onSelect = {})
                    }
                    RaisedTouchFab()
                }
            }
        }
    }

    private fun together(name: String, dark: Boolean, facts: HubFacts = BUSY, w: Int = 390, h: Int = 844, lang: String = "de", fontScale: Float = 1f) =
        render(name, dark, w, h, frames = 14, lang = lang) {
            Screen(w, h, NavSlot.TOGETHER, fontScale) { TogetherPage(togetherGroups(facts), onOpen = {}) }
        }

    private fun memories(name: String, dark: Boolean, facts: HubFacts = BUSY, w: Int = 390, h: Int = 844, lang: String = "de", fontScale: Float = 1f) =
        render(name, dark, w, h, frames = 14, lang = lang) {
            Screen(w, h, NavSlot.MEMORIES, fontScale) { MemoriesHubPage(memoryLooks(facts), onOpen = {}) }
        }

    @Test fun togetherLight() = together("hub_together_light", false)
    @Test fun togetherDark() = together("hub_together_dark", true)
    @Test fun togetherCalm() = together("hub_together_calm", false, CALM)
    @Test fun togetherEnglish() = together("hub_together_en", true, lang = "en")
    @Test fun togetherSmall() = together("hub_together_small", false, w = 360, h = 640)

    @Test fun memoriesLight() = memories("hub_memories_light", false)
    @Test fun memoriesDark() = memories("hub_memories_dark", true)
    @Test fun memoriesEnglish() = memories("hub_memories_en", false, lang = "en")

    /** Die Leiste bei großer Systemschrift: „Erinnerungen“ muss passen (die Beschriftung schrumpft, bevor sie abgeschnitten wird) */
    @Test fun barFont13() = together("hub_bar_font13", false, w = 360, h = 640, fontScale = 1.3f)
    @Test fun barFont20() = together("hub_bar_font20", true, w = 360, h = 640, fontScale = 2f)
    @Test fun barFont20En() = memories("hub_bar_font20_en", false, w = 360, h = 640, lang = "en", fontScale = 2f)
}
