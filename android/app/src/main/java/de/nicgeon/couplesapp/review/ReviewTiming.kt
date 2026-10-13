package de.nicgeon.couplesapp.review

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** Wann der Wochenrückblick „neu“ ist: ab Sonntag 18 Uhr für die laufende Woche, am Montag für die vergangene. */
object ReviewTiming {
    fun mondayOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Montag der Woche, deren Rückblick gerade bereitliegt; null an den übrigen Tagen. */
    fun badgeWeek(now: LocalDateTime): LocalDate? = when {
        now.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= 18 -> mondayOf(now.toLocalDate())
        now.dayOfWeek == DayOfWeek.MONDAY -> mondayOf(now.toLocalDate()).minusWeeks(1)
        else -> null
    }

    /** Ob der Aufkleber am Kalender erscheint: ein Rückblick liegt bereit und wurde noch nicht geöffnet. */
    fun isNew(now: LocalDateTime, seenWeek: String): Boolean = badgeWeek(now)?.let { it.toString() != seenWeek } == true
}
