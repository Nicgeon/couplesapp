package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.goodnews.GoodNewsLogic
import de.nicgeon.couplesapp.quarrel.BreathePage
import de.nicgeon.couplesapp.quarrel.GentlePage
import de.nicgeon.couplesapp.quarrel.HandPage
import de.nicgeon.couplesapp.quarrel.PauseSheetContent
import de.nicgeon.couplesapp.quarrel.QuarrelMainPage
import de.nicgeon.couplesapp.quarrel.QuarrelOverview
import de.nicgeon.couplesapp.quarrel.ReconcileNote
import de.nicgeon.couplesapp.quarrel.ReconcileSheetContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** „Wenn’s knirscht“ (Roadmap Punkt 26): Übersicht (leer, mit Auszeit der anderen Person und Hand), Auszeit-Blatt, Durchatmen, Versöhnen, Hand, sanft anfangen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1600dp-xhdpi")
class QuarrelRenderTest : RenderTestBase() {
    private val now = Instant.now()
    private fun ago(minutes: Long) = now.minusSeconds(minutes * 60).toString()
    private val hand = ReconcileNote("h", "Lass uns noch mal von vorn anfangen. Ich hab dich lieb, auch wenn wir streiten.", mine = false, createdAt = ago(4))
    private val notes = listOf(
        hand,
        ReconcileNote("m", "Es tut mir leid, dass ich laut geworden bin.", mine = true, createdAt = ago(60 * 26), read = true, reply = "yes", replyAt = ago(60 * 25)),
        ReconcileNote("o", "Ich verstehe deinen Punkt.", mine = true, createdAt = ago(60 * 24 * 5), read = true),
        ReconcileNote("p", "Danke für vorhin.", mine = false, createdAt = ago(60 * 24 * 8), read = true, reply = "thanks")
    )

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1100, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private fun sheet(name: String, dark: Boolean, lang: String = "de", height: Int = 900, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) { Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 24.dp)) { content() } }
        }

    private fun main(o: QuarrelOverview, partnerPause: Boolean, name: String = "Ben") = @Composable {
        QuarrelMainPage(o, name, 14, partnerPause, { GoodNewsLogic.whenLabel(it.createdAt, now) }, "", {}, {}, {}, {}, {})
    }

    @Test fun mainEmptyLight() = page("quarrel_main_light", false, height = 900) { main(QuarrelOverview(), false)() }
    @Test fun mainEmptyDark() = page("quarrel_main_dark", true, height = 900) { main(QuarrelOverview(), false)() }
    @Test fun mainBusyLight() = page("quarrel_main_busy_light", false, height = 1500) { main(QuarrelOverview(notes = notes, waiting = 1, sentToday = 1), true)() }
    @Test fun mainBusyDark() = page("quarrel_main_busy_dark", true, height = 1500) { main(QuarrelOverview(notes = notes, waiting = 1, sentToday = 1), true)() }
    @Test fun mainEnglishLight() = page("quarrel_main_en_light", false, "en", height = 1500) { main(QuarrelOverview(notes = notes, waiting = 1, sentToday = 10), true, "James")() }

    @Test fun pauseSheetLight() = sheet("quarrel_pause_sheet_light", false) { PauseSheetContent("Ben", "Anna", "A", listOf(20, 25, 30), 20, false, "", {}, {}) }
    @Test fun pauseSheetDark() = sheet("quarrel_pause_sheet_dark", true) { PauseSheetContent("Ben", "Anna", "A", listOf(20, 25, 30), 25, false, "", {}, {}) }
    @Test fun pauseSheetEnglish() = sheet("quarrel_pause_sheet_en_light", false, "en") { PauseSheetContent("James", "Anna", "A", listOf(20, 25, 30), 30, false, "", {}, {}) }

    @Test fun breatheLight() = page("quarrel_breathe_light", false, height = 1000) { BreathePage("Ben", 14, 0.7f, false, "", {}, {}) }
    @Test fun breatheDark() = page("quarrel_breathe_dark", true, height = 1000) { BreathePage("Ben", 1, 0.04f, false, "", {}, {}) }

    @Test fun reconcileLight() = sheet("quarrel_reconcile_light", false, height = 1000) {
        ReconcileSheetContent("Ben", "Es tut mir leid. Lass uns noch mal von vorn anfangen.", 300, false, "", {}, {})
    }
    @Test fun reconcileDark() = sheet("quarrel_reconcile_dark", true, height = 1000) { ReconcileSheetContent("Ben", "", 300, false, "", {}, {}) }
    @Test fun reconcileEnglish() = sheet("quarrel_reconcile_en_dark", true, "en", height = 1000) { ReconcileSheetContent("James", "I’m sorry.", 300, false, "", {}, {}) }

    @Test fun handLight() = page("quarrel_hand_light", false, height = 900) { HandPage(hand, "Ben", "Ben", false, "", {}, {}) }
    @Test fun handDark() = page("quarrel_hand_dark", true, height = 900) { HandPage(hand, "Ben", "Ben", false, "", {}, {}) }
    @Test fun handAnsweredLight() = page("quarrel_hand_answered_light", false, height = 700) { HandPage(hand.copy(reply = "later"), "Ben", "Ben", false, "", {}, {}) }

    @Test fun gentleLight() = page("quarrel_gentle_light", false, height = 1200) {
        GentlePage("Ben", R.string.quarrel_feel_left_out, "der Termin mit deinen Eltern ohne mich ausgemacht wurde", "dass wir so etwas vorher kurz besprechen", false, {}, {}, {}, {}, {}, {})
    }
    @Test fun gentleDark() = page("quarrel_gentle_dark", true, height = 1200) { GentlePage("Ben", null, "", "", false, {}, {}, {}, {}, {}, {}) }
    @Test fun gentleEnglish() = page("quarrel_gentle_en_light", false, "en", height = 1200) {
        GentlePage("James", R.string.quarrel_feel_stressed, "the plans changed at the last minute", "us to talk about it first", true, {}, {}, {}, {}, {}, {})
    }
}
