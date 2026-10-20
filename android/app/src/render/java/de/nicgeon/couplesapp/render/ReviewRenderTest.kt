package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ReviewCountdown
import de.nicgeon.couplesapp.core.network.ReviewCountdowns
import de.nicgeon.couplesapp.core.network.ReviewDay
import de.nicgeon.couplesapp.core.network.ReviewListHighlight
import de.nicgeon.couplesapp.core.network.ReviewLists
import de.nicgeon.couplesapp.core.network.ReviewGameKind
import de.nicgeon.couplesapp.core.network.ReviewGames
import de.nicgeon.couplesapp.core.network.ReviewPoints
import de.nicgeon.couplesapp.core.network.ReviewTouches
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.review.DarkInk
import de.nicgeon.couplesapp.review.LetterListsAndCountdown
import de.nicgeon.couplesapp.review.LetterPoints
import de.nicgeon.couplesapp.review.LetterTouch
import de.nicgeon.couplesapp.review.LightInk
import de.nicgeon.couplesapp.review.RecapSlide
import de.nicgeon.couplesapp.review.SlideBody
import de.nicgeon.couplesapp.review.fgFor
import de.nicgeon.couplesapp.review.slideBrush
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wochenrückblick: die neuen Folien der Story (Berührungen, Listen, Countdown) und die neuen Abschnitte im Brief. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ReviewRenderTest : RenderTestBase() {
    private val full = ReviewWeek(
        weekStart = "2026-10-05", weekEnd = "2026-10-11", weekNumber = 41, weekIndex = 41, isCurrent = true,
        days = (5..11).map { ReviewDay("2026-10-%02d".format(it), complete = true) },
        touches = ReviewTouches(sentMe = 17, sentPartner = 15, kiss = 12, nudge = 4, think = 11, hug = 5, hugsTogether = 2),
        lists = ReviewLists(
            done = 5, dates = 3, wish = 1, bucket = 1,
            highlights = listOf(
                ReviewListHighlight("Minigolf spielen", "dates", hasPhoto = true, waitedDays = 95),
                ReviewListHighlight("Sterne ansehen", "bucket", hasPhoto = false, waitedDays = 150),
                ReviewListHighlight("Picknick im Park", "dates", hasPhoto = false, waitedDays = 20)
            )
        ),
        countdowns = ReviewCountdowns(
            reached = listOf(ReviewCountdown(kind = "anniversary", title = "", date = "2026-10-07", daysLeft = -2, years = 3)),
            next = ReviewCountdown(kind = "custom", title = "Urlaub", icon = "plane", date = "2026-10-28", daysLeft = 17)
        ),
        points = ReviewPoints(earned = 23, gave = 20, received = 7, purchases = 2),
        games = ReviewGames(played = 5, won = 2, lost = 1, draw = 1, together = 1, kinds = listOf(ReviewGameKind("tictactoe", 2), ReviewGameKind("wordle", 1), ReviewGameKind("memory", 1), ReviewGameKind("knowme", 1)))
    )
    private val quiet = full.copy(touches = ReviewTouches(), lists = ReviewLists(), countdowns = ReviewCountdowns(next = full.countdowns.next))

    @Composable
    private fun Slide(slide: RecapSlide, w: ReviewWeek) {
        Box(Modifier.fillMaxSize().background(slideBrush(slide, w))) {
            Box(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 100.dp, bottom = 70.dp)) {
                SlideBody(slide, w, "Anna", "Ben", true, fgFor(slide), {}, {})
            }
        }
    }

    private fun slide(name: String, slide: RecapSlide, w: ReviewWeek = full, lang: String = "de") = render(name, true, 390, 844, frames = 6, lang = lang) { Slide(slide, w) }

    @Test fun storyTouch() = slide("review_story_touch", RecapSlide.TOUCH)
    @Test fun storyLists() = slide("review_story_lists", RecapSlide.LISTS)
    @Test fun storyCountdown() = slide("review_story_countdown", RecapSlide.COUNTDOWN)
    @Test fun storyCountdownOnlyReached() = slide("review_story_countdown_reached", RecapSlide.COUNTDOWN, full.copy(countdowns = full.countdowns.copy(next = null)))
    @Test fun storyPoints() = slide("review_story_points", RecapSlide.POINTS)
    @Test fun storyPointsOnlyGifts() = slide("review_story_points_gifts", RecapSlide.POINTS, full.copy(points = ReviewPoints(received = 7)))
    @Test fun storyGames() = slide("review_story_games", RecapSlide.GAMES)
    @Test fun storyGamesEnglish() = slide("review_story_games_en", RecapSlide.GAMES, lang = "en")
    @Test fun storyPointsEnglish() = slide("review_story_points_en", RecapSlide.POINTS, lang = "en")
    @Test fun storyTouchEnglish() = slide("review_story_touch_en", RecapSlide.TOUCH, lang = "en")
    @Test fun storyListsEnglish() = slide("review_story_lists_en", RecapSlide.LISTS, lang = "en")
    @Test fun storyCountdownEnglish() = slide("review_story_countdown_en", RecapSlide.COUNTDOWN, lang = "en")

    private fun letter(name: String, dark: Boolean, w: ReviewWeek, lang: String = "de") = render(name, dark, 390, 844, frames = 4, lang = lang) {
        val c = if (dark) DarkInk else LightInk
        Box(Modifier.fillMaxSize().background(c.wall).padding(16.dp)) {
            Column(Modifier.clip(RoundedCornerShape(12.dp)).background(c.paper1).padding(horizontal = 22.dp, vertical = 8.dp)) {
                LetterTouch(w, c, "Anna", "Ben")
                LetterPoints(w, c, "Ben")
                LetterListsAndCountdown(w, c)
            }
        }
    }

    @Test fun letterLight() = letter("review_letter_extras_light", false, full)
    @Test fun letterDark() = letter("review_letter_extras_dark", true, full)
    @Test fun letterQuiet() = letter("review_letter_extras_quiet", false, quiet)
    @Test fun letterEnglish() = letter("review_letter_extras_en", false, full, "en")
}
