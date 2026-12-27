package de.nicgeon.couplesapp.review

import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodFamilyOf

/** Folien der Story in ihrer Reihenfolge (Entwurf „Wochenrückblick als Story“). */
enum class RecapSlide { INTRO, PLANT, MOODS, DAILY, PHOTO, PET, TOUCH, QUIZ, LISTS, POINTS, GAMES, COUNTDOWN, STARTER, OUTRO }

/** Welche Folien eine Woche bekommt: Folien ohne Inhalt entfallen. */
object RecapPlan {
    fun petTotal(w: ReviewWeek) = w.pet.fed + w.pet.played + w.pet.patted

    /** Zeichen, die sich beide in der Woche geschickt haben. */
    fun touchTotal(w: ReviewWeek) = w.touches.sentMe + w.touches.sentPartner

    /** Ob die Woche etwas zu den Punkten zu erzählen hat (verdient, geschenkt, bekommen oder im Shop gekauft). */
    fun hasPoints(w: ReviewWeek) = w.points.earned > 0 || w.points.purchases > 0

    /** Ob in der Woche eine Partie zu Ende gespielt wurde. */
    fun hasGames(w: ReviewWeek) = w.games.played > 0

    /** Ob die Woche etwas zu den Countdowns zu erzählen hat (ein Termin war erreicht oder einer steht bevor). */
    fun hasCountdown(w: ReviewWeek) = w.countdowns.reached.isNotEmpty() || w.countdowns.next != null

    fun slides(w: ReviewWeek): List<RecapSlide> = buildList {
        add(RecapSlide.INTRO)
        add(RecapSlide.PLANT)
        if (w.days.any { it.moodMine != null || it.moodPartner != null }) add(RecapSlide.MOODS)
        if (w.daily.highlight != null) add(RecapSlide.DAILY)
        if (w.photos.featured != null) add(RecapSlide.PHOTO)
        if (w.pet.name != null && (petTotal(w) > 0 || w.pet.away > 0)) add(RecapSlide.PET)
        if (touchTotal(w) > 0) add(RecapSlide.TOUCH)
        if (w.quizzesFinished > 0) add(RecapSlide.QUIZ)
        if (w.lists.done > 0) add(RecapSlide.LISTS)
        if (hasPoints(w)) add(RecapSlide.POINTS)
        if (hasGames(w)) add(RecapSlide.GAMES)
        if (hasCountdown(w)) add(RecapSlide.COUNTDOWN)
        if (w.starter.isNotBlank()) add(RecapSlide.STARTER)
        add(RecapSlide.OUTRO)
    }

    /** Die Stimmungsfamilie, die diese Woche am häufigsten vorkam (beide zusammen); null ohne Stimmungen. */
    fun topFamily(w: ReviewWeek): MoodFamily? =
        w.days.flatMap { listOf(it.moodMine, it.moodPartner) }.mapNotNull { moodFamilyOf(it) }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
}

/** Die Namen eurer Tiere als Satzteil („Mimi und Bello“); null, solange ihr keines habt. */
internal fun de.nicgeon.couplesapp.core.network.ReviewPet.title(): String? = if (names.size > 1) de.nicgeon.couplesapp.pet.petNamesText(names) else name
