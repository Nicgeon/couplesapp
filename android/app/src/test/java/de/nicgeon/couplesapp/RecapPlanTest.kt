package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.core.network.ReviewDaily
import de.nicgeon.couplesapp.core.network.ReviewCountdown
import de.nicgeon.couplesapp.core.network.ReviewCountdowns
import de.nicgeon.couplesapp.core.network.ReviewDay
import de.nicgeon.couplesapp.core.network.ReviewGameKind
import de.nicgeon.couplesapp.core.network.ReviewGames
import de.nicgeon.couplesapp.core.network.ReviewHighlight
import de.nicgeon.couplesapp.core.network.ReviewListHighlight
import de.nicgeon.couplesapp.core.network.ReviewLists
import de.nicgeon.couplesapp.core.network.ReviewPet
import de.nicgeon.couplesapp.core.network.ReviewPhotos
import de.nicgeon.couplesapp.core.network.ReviewPoints
import de.nicgeon.couplesapp.core.network.ReviewTouches
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.review.RecapPlan
import de.nicgeon.couplesapp.review.RecapSlide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecapPlanTest {
    private fun week(
        days: List<ReviewDay> = emptyList(), daily: ReviewDaily = ReviewDaily(), photos: ReviewPhotos = ReviewPhotos(),
        pet: ReviewPet = ReviewPet(), quizzes: Int = 0, starter: String = "", touches: ReviewTouches = ReviewTouches(), lists: ReviewLists = ReviewLists(),
        countdowns: ReviewCountdowns = ReviewCountdowns(), points: ReviewPoints = ReviewPoints(), games: ReviewGames = ReviewGames()
    ) = ReviewWeek(
        weekStart = "2026-10-05", weekEnd = "2026-10-11", weekNumber = 41, days = days, daily = daily, photos = photos, pet = pet, quizzesFinished = quizzes, starter = starter,
        touches = touches, lists = lists, countdowns = countdowns, points = points, games = games
    )

    @Test
    fun `leere Woche hat nur Intro, Pflanze und Abschluss`() {
        assertEquals(listOf(RecapSlide.INTRO, RecapSlide.PLANT, RecapSlide.OUTRO), RecapPlan.slides(week()))
    }

    @Test
    fun `volle Woche zeigt alle Folien in der Reihenfolge des Entwurfs`() {
        val w = week(
            days = listOf(ReviewDay("2026-10-05", complete = true, moodMine = "HAPPY")),
            daily = ReviewDaily(1, 1, ReviewHighlight("2026-10-06", "Frage?", "a", "b")),
            photos = ReviewPhotos(1, PhotoItem("x", "2026-10-10T10:00:00Z")),
            pet = ReviewPet(name = "Mimi", fed = 1), quizzes = 2, starter = "Was war schön?",
            touches = ReviewTouches(sentMe = 1), lists = ReviewLists(done = 1), countdowns = ReviewCountdowns(next = ReviewCountdown(title = "Urlaub", daysLeft = 3)), points = ReviewPoints(earned = 8),
            games = ReviewGames(played = 2, won = 1, kinds = listOf(ReviewGameKind("tictactoe", 2)))
        )
        assertEquals(RecapSlide.entries.toList(), RecapPlan.slides(w))
    }

    @Test
    fun `Haustier ohne Aktionen und ohne Weglaufen entfaellt`() {
        assertEquals(false, RecapSlide.PET in RecapPlan.slides(week(pet = ReviewPet(name = "Mimi"))))
        assertEquals(true, RecapSlide.PET in RecapPlan.slides(week(pet = ReviewPet(name = "Mimi", away = 1))))
    }

    @Test
    fun `haeufigste Stimmungsfamilie`() {
        val w = week(days = listOf(
            ReviewDay("a", moodMine = "IN_LOVE", moodPartner = "HAPPY"), ReviewDay("b", moodMine = "IN_LOVE", moodPartner = "TIRED"), ReviewDay("c", moodMine = "IN_LOVE")
        ))
        assertEquals(MoodFamily.AFFECTION, RecapPlan.topFamily(w))
        assertNull(RecapPlan.topFamily(week()))
    }

    @Test
    fun `Berührungen, Listen und Countdowns bekommen nur mit Inhalt eine Folie, in der Reihenfolge des Entwurfs`() {
        val base = RecapPlan.slides(week())
        assertEquals(false, RecapSlide.TOUCH in base || RecapSlide.LISTS in base || RecapSlide.COUNTDOWN in base)
        assertEquals(true, RecapSlide.TOUCH in RecapPlan.slides(week(touches = ReviewTouches(sentPartner = 2))))
        assertEquals(true, RecapSlide.LISTS in RecapPlan.slides(week(lists = ReviewLists(done = 1, highlights = listOf(ReviewListHighlight("Minigolf", "dates"))))))
        // ein erreichter Termin oder ein bevorstehender genügt
        assertEquals(true, RecapSlide.COUNTDOWN in RecapPlan.slides(week(countdowns = ReviewCountdowns(reached = listOf(ReviewCountdown(title = "Konzert"))))))
        assertEquals(true, RecapSlide.COUNTDOWN in RecapPlan.slides(week(countdowns = ReviewCountdowns(next = ReviewCountdown(title = "Urlaub", daysLeft = 17)))))
        val all = RecapPlan.slides(week(pet = ReviewPet(name = "Mimi", fed = 1), quizzes = 1, touches = ReviewTouches(sentMe = 1), lists = ReviewLists(done = 1), countdowns = ReviewCountdowns(next = ReviewCountdown(daysLeft = 2))))
        assertEquals(listOf(RecapSlide.PET, RecapSlide.TOUCH, RecapSlide.QUIZ, RecapSlide.LISTS, RecapSlide.COUNTDOWN), all.filter { it in setOf(RecapSlide.PET, RecapSlide.TOUCH, RecapSlide.QUIZ, RecapSlide.LISTS, RecapSlide.COUNTDOWN) })
    }

    @Test
    fun `Punkte bekommen nur mit Inhalt eine Folie, zwischen Listen und Countdown`() {
        assertEquals(false, RecapSlide.POINTS in RecapPlan.slides(week()))
        assertEquals(false, RecapPlan.hasPoints(week()))
        for (p in listOf(ReviewPoints(earned = 5), ReviewPoints(purchases = 1))) {
            assertEquals(true, RecapSlide.POINTS in RecapPlan.slides(week(points = p)))
        }
        assertEquals(false, RecapSlide.POINTS in RecapPlan.slides(week(points = ReviewPoints(gave = 10, received = 3))))
        val all = RecapPlan.slides(week(lists = ReviewLists(done = 1), points = ReviewPoints(earned = 5), countdowns = ReviewCountdowns(next = ReviewCountdown(daysLeft = 2))))
        assertEquals(listOf(RecapSlide.LISTS, RecapSlide.POINTS, RecapSlide.COUNTDOWN), all.filter { it in setOf(RecapSlide.LISTS, RecapSlide.POINTS, RecapSlide.COUNTDOWN) })
    }

    @Test
    fun `Spiele bekommen nur mit gespielten Partien eine Folie, nach den Punkten`() {
        assertEquals(false, RecapSlide.GAMES in RecapPlan.slides(week()))
        assertEquals(false, RecapPlan.hasGames(week()))
        assertEquals(true, RecapSlide.GAMES in RecapPlan.slides(week(games = ReviewGames(played = 1, draw = 1))))
        val all = RecapPlan.slides(week(points = ReviewPoints(earned = 5), games = ReviewGames(played = 3), countdowns = ReviewCountdowns(next = ReviewCountdown(daysLeft = 2))))
        assertEquals(listOf(RecapSlide.POINTS, RecapSlide.GAMES, RecapSlide.COUNTDOWN), all.filter { it in setOf(RecapSlide.POINTS, RecapSlide.GAMES, RecapSlide.COUNTDOWN) })
    }
}
