package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.RoomList
import de.nicgeon.couplesapp.offline.OfflineDone
import de.nicgeon.couplesapp.offline.OfflineInvite
import de.nicgeon.couplesapp.offline.OfflineInviteCard
import de.nicgeon.couplesapp.offline.OfflineOverview
import de.nicgeon.couplesapp.offline.OfflinePage
import de.nicgeon.couplesapp.offline.OfflineRun
import de.nicgeon.couplesapp.offline.OfflineStage
import de.nicgeon.couplesapp.offline.OfflineStartContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zusammen offline (Roadmap Punkt 29): Seite in allen Ständen, Blatt an der Kerze, Frage an mich, Kerze auf dem Regal (an und aus), Liste. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1200dp-xhdpi")
class OfflineRenderTest : RenderTestBase() {
    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 900, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private fun sheet(name: String, dark: Boolean, lang: String = "de", content: @Composable () -> Unit) =
        render(name, dark, 390, 760, frames = 3, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 24.dp)) { content() }
            }
        }

    private val invite = OfflineInvite("i1", mine = false, minutes = 60, createdAt = "2026-12-10T18:00:00Z", expiresAt = "2026-12-10T19:00:00Z")
    private val run = OfflineRun("r1", mine = true, minutes = 60, startedAt = "2026-12-10T18:00:00Z", endsAt = "2026-12-10T19:00:00Z")

    private fun stage(name: String, dark: Boolean, stage: OfflineStage, o: OfflineOverview, lang: String = "de", partner: String = "Ben", done: OfflineDone? = null, minutesLeft: Int = 42, error: String = "") =
        page(name, dark, lang) {
            OfflinePage(stage, o, partner, minutesLeft, done, 60, false, error, {}, {}, {}, {}, {}, {}, {}, {})
        }

    @Test fun startLight() = stage("offline_start_light", false, OfflineStage.IDLE, OfflineOverview())
    @Test fun startDark() = stage("offline_start_dark", true, OfflineStage.IDLE, OfflineOverview())
    @Test fun startDeclinedLight() = stage("offline_start_declined_light", false, OfflineStage.IDLE, OfflineOverview(declined = true))
    @Test fun startEnglish() = stage("offline_start_en_dark", true, OfflineStage.IDLE, OfflineOverview(), "en", "James")
    @Test fun askedLight() = stage("offline_asked_light", false, OfflineStage.ASKED, OfflineOverview(invite = invite.copy(mine = true)))
    @Test fun askedDark() = stage("offline_asked_dark", true, OfflineStage.ASKED, OfflineOverview(invite = invite.copy(mine = true)))
    @Test fun invitedLight() = stage("offline_invited_light", false, OfflineStage.INVITED, OfflineOverview(invite = invite))
    @Test fun runningLight() = stage("offline_running_light", false, OfflineStage.RUNNING, OfflineOverview(running = run))
    @Test fun runningDark() = stage("offline_running_dark", true, OfflineStage.RUNNING, OfflineOverview(running = run))
    @Test fun runningEnglish() = stage("offline_running_en_light", false, OfflineStage.RUNNING, OfflineOverview(running = run), "en", "James", minutesLeft = 1)
    @Test fun doneLight() = stage("offline_done_light", false, OfflineStage.IDLE, OfflineOverview(), done = OfflineDone("d", 60, 60, counts = true))
    @Test fun doneEarlyDark() = stage("offline_done_early_dark", true, OfflineStage.IDLE, OfflineOverview(), done = OfflineDone("d", 25, 60, early = true, counts = true))
    @Test fun doneShortEnglish() = stage("offline_done_short_en_light", false, OfflineStage.IDLE, OfflineOverview(), "en", "James", done = OfflineDone("d", 8, 30, early = true, counts = false))

    private fun startSheet(name: String, dark: Boolean, lang: String = "de") = sheet(name, dark, lang) {
        OfflineStartContent(if (lang == "de") "Ben" else "James", listOf(30, 60, 90), 90, false, "", false, {}, {})
    }

    @Test fun sheetLight() = startSheet("offline_sheet_light", false)
    @Test fun sheetDark() = startSheet("offline_sheet_dark", true)

    private fun cards(name: String, dark: Boolean, lang: String = "de") = page(name, dark, lang, height = 420) {
        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
            OfflineInviteCard(if (lang == "de") "Ben" else "James", 60, false, "", {}, {})
            OfflineInviteCard("Ben", 90, true, if (lang == "de") "Das hat nicht geklappt: Keine Verbindung" else "That didn’t work: No connection", {}, {})
        }
    }

    @Test fun cardsLight() = cards("offline_cards_light", false)
    @Test fun cardsDark() = cards("offline_cards_dark", true)
    @Test fun cardsEnglish() = cards("offline_cards_en_light", false, "en")

    // Die Kerze oben auf dem Regal, aus und brennend; dazu die Frage an mich oben
    private fun scene(name: String, dark: Boolean, lit: Boolean, card: Boolean = false) = render(name, dark, 390, 768) {
        Box(Modifier.fillMaxSize()) {
            LivingRoomScene(state = sampleState(dark).copy(offlineLit = lit), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
            if (card) OfflineInviteCard("Ben", 60, false, "", {}, {}, modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp).padding(top = 150.dp))
        }
    }

    @Test fun sceneLight() = scene("offline_scene_light", false, lit = false)
    @Test fun sceneLitLight() = scene("offline_scene_lit_light", false, lit = true)
    @Test fun sceneDark() = scene("offline_scene_dark", true, lit = false)
    @Test fun sceneLitDark() = scene("offline_scene_lit_dark", true, lit = true, card = true)

    private fun list(name: String, dark: Boolean, lit: Boolean) = page(name, dark, height = 1400) {
        RoomList(
            state = sampleState(dark).copy(offlineLit = lit),
            onMood = {}, onPet = {}, onQuiz = {}, onVouchers = {}, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }

    @Test fun listLight() = list("offline_list_light", false, lit = false)
    @Test fun listDark() = list("offline_list_dark", true, lit = true)
}
