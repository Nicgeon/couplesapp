package de.nicgeon.couplesapp.review

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** Wann ein Wochenrückblick bereitliegt: ab Sonntag 18 Uhr der für die laufende Woche, und er gilt als neu, bis man ihn öffnet oder der nächste kommt. */
object ReviewTiming {
    fun mondayOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Montag der Woche, deren Rückblick zuletzt fertig wurde. */
    fun readyWeek(now: LocalDateTime): LocalDate = mondayOf(now.toLocalDate()).let { if (now.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= 18) it else it.minusWeeks(1) }

    /** Ob der Rückblick als neu angezeigt wird. [pairedOn] = Beginn der Verbindung: Eine Woche, in der ihr noch nicht verbunden wart, hat keinen. */
    fun isNew(now: LocalDateTime, seenWeek: String, pairedOn: LocalDate?): Boolean {
        val week = readyWeek(now)
        return pairedOn != null && !pairedOn.isAfter(week.plusDays(6)) && week.toString() != seenWeek
    }

    /**
     * Welche Woche Vogel, Heute-Karte und Brief öffnen: den fertigen Rückblick, solange er neu ist, und am Sonntagabend und Montag immer; sonst die
     * laufende Woche (null).
     */
    fun openWeek(now: LocalDateTime, seenWeek: String, pairedOn: LocalDate?): LocalDate? {
        val fresh = now.dayOfWeek == DayOfWeek.MONDAY || (now.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= 18)
        return readyWeek(now).takeIf { fresh || isNew(now, seenWeek, pairedOn) }
    }

    /**
     * Was nach dem Öffnen der Woche [opened] als gesehen gilt. Nur der fertige Rückblick zählt: Wer unter der Woche in die laufende Woche oder in einen
     * alten Brief schaut, hat den nächsten Rückblick damit nicht gesehen.
     */
    fun seenAfter(opened: String, now: LocalDateTime, seenWeek: String): String = if (opened == readyWeek(now).toString()) opened else seenWeek
}
