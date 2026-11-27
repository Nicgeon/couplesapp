package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import de.nicgeon.couplesapp.core.network.ReviewDaily
import de.nicgeon.couplesapp.core.network.ReviewDay
import de.nicgeon.couplesapp.core.network.ReviewTouches
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.review.DarkInk
import de.nicgeon.couplesapp.review.LetterTalk
import de.nicgeon.couplesapp.review.LightInk
import de.nicgeon.couplesapp.review.RecapSlide
import de.nicgeon.couplesapp.review.SlideBody
import de.nicgeon.couplesapp.review.fgFor
import de.nicgeon.couplesapp.review.slideBrush
import de.nicgeon.couplesapp.talk.TalkAnswers
import de.nicgeon.couplesapp.talk.TalkChooseDate
import de.nicgeon.couplesapp.talk.TalkDateState
import de.nicgeon.couplesapp.talk.TalkDraft
import de.nicgeon.couplesapp.talk.TalkEntryCard
import de.nicgeon.couplesapp.talk.TalkLogic
import de.nicgeon.couplesapp.talk.TalkNotOpenPage
import de.nicgeon.couplesapp.talk.TalkOpenPage
import de.nicgeon.couplesapp.talk.TalkWaitPage
import de.nicgeon.couplesapp.talk.TalkWritePage
import de.nicgeon.couplesapp.talk.WeekTalk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Das Wochengespräch: Ausfüllen, Warten, offene Briefe, Story-Abschluss, Brief der Woche; hell, dunkel und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class TalkRenderTest : RenderTestBase() {
    private val opens = Instant.now().minus(2, ChronoUnit.DAYS).toString()
    private val closes = Instant.now().plus(5, ChronoUnit.DAYS).toString()
    private val mine = TalkAnswers(listOf("dass du mir am Dienstag Suppe gebracht hast", "wie ruhig du beim Umzug geblieben bist"), "Wir haben dreimal zusammen gekocht", "ein Abend ohne Handys", "Minigolf und danach Eis")
    private val theirs = TalkAnswers(listOf("wie du mich beim Umzug aufgefangen hast", "deine Sprachnachricht am Mittwoch", "dass du Mimi gefüttert hast, als ich spät dran war"), "endlich wieder zusammen gelaufen", "früher ins Bett, gemeinsam", "Thermalbad am Samstag")
    private val writing = WeekTalk("2026-11-23", opens, closes, open = true, mine = mine, partnerSealed = true, ideas = listOf("Picknick im Park", "Kino"))
    private val waiting = writing.copy(mineSealed = true, partnerSealed = false, ideas = emptyList())
    private val open = WeekTalk("2026-11-23", opens, closes, open = false, mine = mine, mineSealed = true, partnerSealed = true, partner = theirs)
    private val draft = TalkLogic.draftOf(mine)

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1100, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun writeLight() = page("talk_write_light", false) { TalkWritePage(writing, draft, "Ben", false, "", {}, {}, {}) }
    @Test fun writeDark() = page("talk_write_dark", true) { TalkWritePage(writing, draft, "Ben", false, "", {}, {}, {}) }
    @Test fun writeEmptyEnglish() = page("talk_write_empty_en", false, "en") { TalkWritePage(writing.copy(ideas = emptyList()), TalkDraft(), "James", false, "", {}, {}, {}) }
    @Test fun waitLight() = page("talk_wait_light", false, height = 844) { TalkWaitPage("Ben", {}, {}) }
    @Test fun waitDark() = page("talk_wait_dark", true, height = 844) { TalkWaitPage("Ben", {}, {}) }
    @Test fun openLight() = page("talk_open_light", false, height = 1500) { TalkOpenPage(open, "Ben", "A", false, TalkDateState(), false, "", {}, {}, {}, {}) }
    @Test fun openDark() = page("talk_open_dark", true, height = 1500) { TalkOpenPage(open, "Ben", "A", true, TalkDateState(onIdeas = true), false, "", {}, {}, {}, {}) }
    @Test fun openEnglish() = page("talk_open_en", false, "en", height = 1500) { TalkOpenPage(open.copy(mine = mine.copy(wish = "")), "James", "", false, TalkDateState(planned = true), false, "", {}, {}, {}, {}) }
    @Test fun notOpen() = page("talk_soon_light", false, height = 844) { TalkNotOpenPage(true) {} }
    @Test fun chooseDate() = page("talk_choose_dark", true, height = 420) { TalkChooseDate(listOf("Thermalbad am Samstag", "Minigolf und danach Eis")) {} }

    private val week = ReviewWeek(
        weekStart = "2026-11-23", weekEnd = "2026-11-29", weekNumber = 48, weekIndex = 48, isCurrent = true,
        days = (23..29).map { ReviewDay("2026-11-%02d".format(it), complete = it != 25) }, daysComplete = 6,
        daily = ReviewDaily(answered = 4, total = 7), touches = ReviewTouches(sentMe = 17, sentPartner = 15, kiss = 12, nudge = 4, think = 11, hug = 5),
        talk = writing
    )

    @Composable
    private fun Outro(w: ReviewWeek) {
        Box(Modifier.fillMaxSize().background(slideBrush(RecapSlide.OUTRO, w))) {
            Box(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 100.dp, bottom = 70.dp)) {
                SlideBody(RecapSlide.OUTRO, w, "Anna", "Ben", true, fgFor(RecapSlide.OUTRO), {}, {}, {})
            }
        }
    }

    @Test fun storyOutro() = render("talk_story_outro", true, 390, 844, frames = 6) { Outro(week) }
    @Test fun storyOutroSmallEnglish() = render("talk_story_outro_en", false, 360, 640, frames = 6, lang = "en") { Outro(week.copy(talk = waiting)) }

    @Test fun letterLight() = page("talk_letter_light", false, height = 900) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Column(Modifier.background(LightInk.paper1).padding(20.dp)) { LetterTalk(week.copy(talk = open), LightInk, "Ben") }
            Box(Modifier.padding(top = 16.dp)) { TalkEntryCard(open, "Ben") {} }
            Box(Modifier.padding(top = 16.dp)) { TalkEntryCard(writing, "Ben") {} }
        }
    }
    @Test fun letterDark() = page("talk_letter_dark", true, height = 900) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Column(Modifier.background(DarkInk.paper1).padding(20.dp)) { LetterTalk(week.copy(talk = open), DarkInk, "Ben") }
            Box(Modifier.padding(top = 16.dp)) { TalkEntryCard(waiting, "Ben") {} }
        }
    }
}
