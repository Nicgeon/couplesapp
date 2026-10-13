package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.core.network.ReviewDaily
import de.nicgeon.couplesapp.core.network.ReviewDay
import de.nicgeon.couplesapp.core.network.ReviewHighlight
import de.nicgeon.couplesapp.core.network.ReviewPet
import de.nicgeon.couplesapp.core.network.ReviewPhotos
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
        pet: ReviewPet = ReviewPet(), quizzes: Int = 0, starter: String = ""
    ) = ReviewWeek(weekStart = "2026-10-05", weekEnd = "2026-10-11", weekNumber = 41, days = days, daily = daily, photos = photos, pet = pet, quizzesFinished = quizzes, starter = starter)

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
            pet = ReviewPet(name = "Mimi", fed = 1), quizzes = 2, starter = "Was war schön?"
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
}
