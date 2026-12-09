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
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.daily.TodayTab
import de.nicgeon.couplesapp.gesture.GestureCard
import de.nicgeon.couplesapp.gesture.GestureDto
import de.nicgeon.couplesapp.gesture.MoodHelpContent
import de.nicgeon.couplesapp.gesture.PartnerLampContent
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.RoomList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Auf Gesten antworten (Roadmap Punkt 27): Blatt an der Lampe der anderen Person, „Was hilft dir gerade?“, Karten mit der Geste, Zeichen an der Lampe, Liste, Reaktionen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1200dp-xhdpi")
class GestureRenderTest : RenderTestBase() {
    private fun sheet(name: String, dark: Boolean, lang: String = "de", height: Int = 900, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) { Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 24.dp)) { content() } }
        }

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 700, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private val asked = GestureDto("g", "need", "2026-12-09T13:25:00Z")

    private fun lamp(name: String, dark: Boolean, lang: String = "de", partner: String = "Ben", possessive: String = "Bens", sent: Set<String> = emptySet(), fromMe: GestureDto? = null) =
        sheet(name, dark, lang) {
            PartnerLampContent(partner, possessive, "STRESSED", if (lang == "de") "Gestresst" else "Stressed", "14:20", "rest", fromMe, sent, null, "", {}, {}, {})
        }

    @Test fun lampLight() = lamp("gesture_lamp_light", false)
    @Test fun lampDark() = lamp("gesture_lamp_dark", true)
    @Test fun lampSentLight() = lamp("gesture_lamp_sent_light", false, sent = setOf("need"), fromMe = asked.copy(answer = "rest"))
    @Test fun lampWaitingDark() = lamp("gesture_lamp_waiting_dark", true, sent = setOf("think"), fromMe = asked)
    @Test fun lampEnglish() = lamp("gesture_lamp_en_light", false, "en", "James", "James’")

    private fun help(name: String, dark: Boolean, selected: String?, lang: String = "de") = sheet(name, dark, lang) {
        MoodHelpContent("STRESSED", if (lang == "de") "Gestresst" else "Stressed", "Ben", selected, false, "", {}, {}, {})
    }

    @Test fun helpLight() = help("gesture_help_light", false, "rest")
    @Test fun helpDark() = help("gesture_help_dark", true, "rest")
    @Test fun helpNoneLight() = help("gesture_help_none_light", false, null)
    @Test fun helpEnglish() = help("gesture_help_en_dark", true, "listen", "en")

    private fun cards(name: String, dark: Boolean, lang: String = "de") = page(name, dark, lang, height = 760) {
        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
            GestureCard(GestureDto("1", "need", "2026-12-09T13:25:00Z"), "Ben", busy = "rest", error = "", onAnswer = {})
            GestureCard(GestureDto("2", "tell", "2026-12-09T13:25:00Z"), "Ben", busy = null, error = "", onAnswer = {})
        }
    }

    @Test fun cardsLight() = cards("gesture_cards_light", false)
    @Test fun cardsDark() = cards("gesture_cards_dark", true)
    @Test fun cardsEnglish() = cards("gesture_cards_en_light", false, "en")

    // Zeichen an beiden Lampen in der Szene
    private fun scene(name: String, dark: Boolean) = render(name, dark, 390, 768) {
        Box(Modifier.fillMaxSize()) {
            LivingRoomScene(
                state = sampleState(dark).copy(myMoodId = "TIRED", myMoodLabel = "Müde", partnerMoodId = "STRESSED", partnerMoodLabel = "Gestresst", myHelp = "listen", partnerHelp = "rest"),
                onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}
            )
            GestureCard(GestureDto("1", "need", "2026-12-09T13:25:00Z"), "Ben", busy = null, error = "", onAnswer = {}, modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp).padding(top = 150.dp))
        }
    }

    @Test fun sceneLight() = scene("gesture_scene_light", false)
    @Test fun sceneDark() = scene("gesture_scene_dark", true)

    private fun list(name: String, dark: Boolean) = page(name, dark, height = 600) {
        RoomList(
            state = sampleState(dark).copy(myMoodId = "HAPPY", partnerMoodId = "STRESSED", partnerMoodLabel = "Gestresst", partnerHelp = "rest"),
            onMood = {}, onPet = {}, onQuiz = {}, onVouchers = {}, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }

    @Test fun listLight() = list("gesture_list_light", false)
    @Test fun listDark() = list("gesture_list_dark", true)

    // Frage des Tages mit Reaktionen
    private val q = DailyQuestion(
        day = "2026-12-08", questionKey = "toy", category = "memories", text = "Welches Spielzeug hast du als Kind am meisten geliebt?",
        myAnswer = "Ein Stoffhase mit nur einem Ohr. Er hieß Herr Klaus.", partnerAnswered = true,
        partnerAnswer = "Mein roter Feuerwehrwagen. Ich hab ihn überall mit hingenommen, sogar in die Badewanne.",
        myReaction = "heart", partnerReaction = "more"
    )

    private fun daily(name: String, dark: Boolean, question: DailyQuestion, lang: String = "de") = page(name, dark, lang, height = 900) {
        TodayTab(question, "", "Ben") { _, _ -> }
    }

    @Test fun dailyLight() = daily("gesture_daily_light", false, q)
    @Test fun dailyDark() = daily("gesture_daily_dark", true, q)
    @Test fun dailyNoneLight() = daily("gesture_daily_none_light", false, q.copy(myReaction = null, partnerReaction = null))
    @Test fun dailyEnglish() = daily("gesture_daily_en_dark", true, q.copy(myReaction = "new", partnerReaction = "heart"), "en")
}
