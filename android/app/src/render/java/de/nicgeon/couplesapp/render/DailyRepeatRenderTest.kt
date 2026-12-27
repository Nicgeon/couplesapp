package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.DailyHistoryItem
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.core.network.DailyRepeatInfo
import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.daily.HistoryEntry
import de.nicgeon.couplesapp.daily.TodayTab
import de.nicgeon.couplesapp.memories.MomentCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fragen von damals (Roadmap Punkt 28): vor dem Antworten, damals und heute mit wartender Antwort, beide beantwortet, Verlauf und Zeitleiste. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class DailyRepeatRenderTest : RenderTestBase() {
    private val q = DailyQuestion(
        day = "2026-12-08", questionKey = "learn", category = "future", text = "Was würdest du gern noch gemeinsam lernen?",
        repeat = DailyRepeatInfo("2026-03-12")
    )
    private val then = DailyRepeatInfo("2026-03-12", "Tanzen. Salsa, damit wir auf der Hochzeit nicht nur rumstehen.", "Segeln, auch wenn ich ein bisschen Angst vor Wasser habe.")
    private val mine = "Immer noch tanzen, aber inzwischen eher Bachata. Und Italienisch für die Reise."
    private val waiting = q.copy(myAnswer = mine, repeat = then)
    private val both = waiting.copy(partnerAnswered = true, partnerAnswer = "Segeln! Seit dem Kurs im Sommer keine Angst mehr. Und Brot backen.")

    private fun today(name: String, dark: Boolean, question: DailyQuestion, lang: String = "de") =
        render(name, dark, 390, 844, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { TodayTab(question, "", "Ben") { _, _ -> } }
        }

    @Test fun beforeLight() = today("daily_repeat_before_light", false, q)
    @Test fun beforeDark() = today("daily_repeat_before_dark", true, q)
    @Test fun waitingLight() = today("daily_repeat_waiting_light", false, waiting)
    @Test fun bothLight() = today("daily_repeat_both_light", false, both)
    @Test fun bothDark() = today("daily_repeat_both_dark", true, both)
    @Test fun bothEnglish() = today(
        "daily_repeat_both_en", false,
        both.copy(text = "What would you like to learn together?", myAnswer = "Still dancing, but more bachata now.", partnerAnswer = "Sailing, no more fear since summer.",
            repeat = DailyRepeatInfo("2026-03-12", "Dancing. Salsa for the wedding.", "Sailing, even though water scares me a bit.")),
        lang = "en"
    )

    @Test fun listsLight() = lists(false)
    @Test fun listsDark() = lists(true)

    private fun lists(dark: Boolean) =
        render("daily_repeat_lists_" + (if (dark) "dark" else "light"), dark, 390, 640, frames = 4) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HistoryEntry(DailyHistoryItem("2026-12-08", "future", both.text, mine, true, both.partnerAnswer, repeatOf = "2026-03-12"), "Ben", open = false, onToggle = {})
                    MomentCard(MomentItem("daily", "2026-12-08", text = both.text, myAnswer = mine, partnerAnswer = both.partnerAnswer, repeatOf = "2026-03-12"), "Ben", expanded = false, onToggle = {})
                }
            }
        }
}
