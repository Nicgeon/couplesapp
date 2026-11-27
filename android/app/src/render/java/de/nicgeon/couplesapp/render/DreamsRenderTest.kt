package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.dreams.Cheer
import de.nicgeon.couplesapp.dreams.Dream
import de.nicgeon.couplesapp.dreams.DreamEditContent
import de.nicgeon.couplesapp.dreams.DreamSheetActions
import de.nicgeon.couplesapp.dreams.DreamSheetContent
import de.nicgeon.couplesapp.dreams.DreamsOverview
import de.nicgeon.couplesapp.dreams.Goal
import de.nicgeon.couplesapp.dreams.GoalEditContent
import de.nicgeon.couplesapp.dreams.GoalsOverview
import de.nicgeon.couplesapp.dreams.LivedSheetContent
import de.nicgeon.couplesapp.dreams.PIN_TAB_DREAMS
import de.nicgeon.couplesapp.dreams.PIN_TAB_GOALS
import de.nicgeon.couplesapp.dreams.PinboardActions
import de.nicgeon.couplesapp.dreams.PinboardPage
import de.nicgeon.couplesapp.dreams.YearTalk
import de.nicgeon.couplesapp.dreams.YearTalkPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Die Pinnwand: Träume, Ziele, Blätter und Jahresgespräch, hell, dunkel und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1400dp-xhdpi")
class DreamsRenderTest : RenderTestBase() {
    private val today = LocalDate.now()
    private fun ago(days: Long) = Instant.now().minus(days, ChronoUnit.DAYS).toString()

    private val dreams = DreamsOverview(
        dreams = listOf(
            Dream("d1", "Nordlichter sehen", "travel", "year", "plan", mine = true, planDate = today.plusDays(80).toString()),
            Dream("d2", "Zusammen tanzen lernen", "learn", "year", "dream", mine = false),
            Dream("d3", "Ein Garten mit Gemüsebeet", "home", "five", "dream", mine = false),
            Dream("d4", "Mit dem Zug durch Japan", "travel", "five", "dream", mine = true),
            Dream("d5", "Eine Nacht in einem Baumhaus", "exp", "someday", "dream", mine = true),
            Dream("l1", "Paris im Herbst", "travel", "year", "lived", livedOn = today.minusDays(40).toString(), photoId = "p1"),
            Dream("l2", "Erster Halbmarathon", "exp", "year", "lived", livedOn = today.minusDays(90).toString()),
            Dream("l3", "Hütte im Schnee", "family", "year", "lived", livedOn = today.minusDays(200).toString(), photoId = "p3")
        ),
        yearTalk = YearTalk(due = true, done = false, day = today.plusDays(3).toString(), years = 3, lived = 4, days = 231, goalsDone = 2)
    )
    private val goals = GoalsOverview(
        mine = listOf(Goal("g1", "Halbmarathon laufen", "3× die Woche laufen", mine = true, createdAt = ago(30), cheers = listOf(Cheer("can", false, ago(1))))),
        partner = listOf(Goal("g2", "Spanisch lernen", "jeden Tag 10 Minuten", mine = false, createdAt = ago(20), cheeredToday = listOf("can"))),
        done = listOf(
            Goal("g3", "Führerschein gemacht", mine = false, status = "done", doneAt = ago(150)),
            Goal("g4", "30 Tage ohne Zucker", mine = true, status = "done", doneAt = ago(220))
        )
    )
    private val actions = PinboardActions({}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> })
    private val photo: @androidx.compose.runtime.Composable (String, Modifier) -> Unit = { id, m ->
        Box(m.background(Brush.verticalGradient(if (id == "p1") listOf(Color(0xFFF6C9A8), Color(0xFFD9547E)) else listOf(Color(0xFF1D1647), Color(0xFF7CC6D1)))))
    }

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1400, content: @androidx.compose.runtime.Composable () -> Unit) =
        render(name, dark, 390, height, frames = 4, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun dreamsLight() = page("dreams_light", false) { PinboardPage(PIN_TAB_DREAMS, dreams, goals, "Ben", "A", "B", today, false, "", actions, photo) }
    @Test fun dreamsDark() = page("dreams_dark", true) { PinboardPage(PIN_TAB_DREAMS, dreams, goals, "Ben", "A", "B", today, false, "", actions, photo) }
    @Test fun dreamsEnglish() = page("dreams_en", false, "en") { PinboardPage(PIN_TAB_DREAMS, dreams, goals, "James", "A", "J", today, false, "", actions, photo) }
    @Test fun dreamsEmpty() = page("dreams_empty_light", false, height = 844) { PinboardPage(PIN_TAB_DREAMS, DreamsOverview(), GoalsOverview(), "Ben", "A", "B", today, false, "", actions, photo) }
    @Test fun goalsLight() = page("goals_light", false) { PinboardPage(PIN_TAB_GOALS, dreams, goals, "Ben", "A", "B", today, false, "", actions, photo) }
    @Test fun goalsDark() = page("goals_dark", true) { PinboardPage(PIN_TAB_GOALS, dreams, goals, "Ben", "A", "B", today, false, "", actions, photo) }
    @Test fun goalsEmpty() = page("goals_empty_en", false, "en", height = 844) { PinboardPage(PIN_TAB_GOALS, DreamsOverview(), GoalsOverview(), "James", "A", "J", today, false, "", actions, photo) }

    private val sheetActions = DreamSheetActions({}, {}, {}, {}, {})
    @Test fun sheetPlanLight() = page("dreams_sheet_plan_light", false, height = 700) { DreamSheetContent(dreams.dreams[0], "Ben", today, false, "", sheetActions) }
    @Test fun sheetDreamDark() = page("dreams_sheet_dream_dark", true, height = 700) { DreamSheetContent(dreams.dreams[1], "Ben", today, false, "", sheetActions) }
    @Test fun sheetLivedLight() = page("dreams_sheet_lived_light", false, height = 700) { DreamSheetContent(dreams.dreams[5], "Ben", today, false, "", sheetActions) }
    @Test fun livedLight() = page("dreams_lived_light", false, height = 760) { LivedSheetContent(dreams.dreams[0], today, listOf("p1", "p2", "p3"), false, "", "Ben", photo) { _, _ -> } }
    @Test fun livedDark() = page("dreams_lived_dark", true, height = 760) { LivedSheetContent(dreams.dreams[0], today, listOf("p1", "p2", "p3"), false, "", "Ben", photo) { _, _ -> } }
    @Test fun newDreamLight() = page("dreams_new_light", false, height = 900) { DreamEditContent(null, 80, false, "", { _, _, _ -> }, {}) }
    @Test fun newDreamDark() = page("dreams_new_dark", true, height = 900) { DreamEditContent(null, 80, false, "", { _, _, _ -> }, {}) }
    @Test fun editGoalLight() = page("goals_edit_light", false, height = 700) { GoalEditContent(goals.mine[0], 80, 120, false, "", { _, _ -> }, {}, {}, {}) }
    @Test fun talkLight() = page("dreams_talk_light", false) { YearTalkPage(dreams.yearTalk, "Anna & Ben", dreams.dreams.filter { it.horizon != "year" && it.status != "lived" }, setOf("d4"), false, "", {}, {}, {}, {}) }
    @Test fun talkDark() = page("dreams_talk_dark", true) { YearTalkPage(dreams.yearTalk, "Anna & Ben", dreams.dreams.filter { it.horizon != "year" && it.status != "lived" }, setOf("d4"), false, "", {}, {}, {}, {}) }
    @Test fun talkEnglish() = page("dreams_talk_en", false, "en") { YearTalkPage(dreams.yearTalk.copy(done = true), "Anna & James", emptyList(), emptySet(), false, "", {}, {}, {}, {}) }
}
