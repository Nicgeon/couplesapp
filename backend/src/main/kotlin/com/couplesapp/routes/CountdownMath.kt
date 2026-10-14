package com.couplesapp.routes

import java.time.LocalDate
import java.time.Year
import java.time.temporal.ChronoUnit

/** Rechenregeln der Countdowns: nächster Termin, Tage bis dahin, Jahre, Erinnerungen als Bitmaske und welche Meldung heute fällig ist. Rein und getestet. */
object CountdownMath {
    const val BIT_DAY = 1
    const val BIT_WEEK = 2
    const val BIT_MONTH = 4

    /** Vorlaufzeiten in Tagen je Bit; am Tag selbst („d0“) gibt es immer eine Meldung. */
    private val DAYS_OF_BIT = linkedMapOf(BIT_DAY to 1, BIT_WEEK to 7, BIT_MONTH to 30)
    const val CUSTOM_DEFAULT = BIT_WEEK
    const val ANNIVERSARY_DEFAULT = BIT_WEEK or BIT_MONTH

    /** 29. Februar fällt in Jahren ohne Schalttag auf den 28. */
    fun occurrenceIn(date: LocalDate, year: Int): LocalDate =
        if (date.monthValue == 2 && date.dayOfMonth == 29 && !Year.isLeap(year.toLong())) LocalDate.of(year, 2, 28)
        else LocalDate.of(year, date.monthValue, date.dayOfMonth)

    /**
     * Nächster Termin ab [today] (heute zählt mit). Einmalige Termine bleiben bei ihrem Datum, auch wenn es vorbei ist; ein Termin in der
     * Zukunft zählt auch jährlich erst ab seinem Datum. Jährliche Termine in der Vergangenheit springen aufs nächste Jahr.
     */
    fun nextOccurrence(date: LocalDate, yearly: Boolean, today: LocalDate): LocalDate {
        if (!yearly || date >= today) return date
        val thisYear = occurrenceIn(date, today.year)
        return if (thisYear >= today) thisYear else occurrenceIn(date, today.year + 1)
    }

    fun daysLeft(next: LocalDate, today: LocalDate): Int = ChronoUnit.DAYS.between(today, next).toInt()

    /** Wie oft sich der Termin beim Zeitpunkt [next] gejährt hat (beim Jahrestag: „dritter Jahrestag“); 0 bei Terminen in der Zukunft. */
    fun years(date: LocalDate, next: LocalDate): Int = (next.year - date.year).coerceAtLeast(0)

    /** Meldung, die heute fällig ist: „d0“ (am Tag selbst) oder „d1“, „d7“, „d30“, wenn die Person diese Vorlaufzeit gewählt hat. */
    fun dueAction(daysLeft: Int, mask: Int): String? = when {
        daysLeft == 0 -> "d0"
        else -> DAYS_OF_BIT.entries.firstOrNull { it.value == daysLeft && mask and it.key != 0 }?.let { "d${it.value}" }
    }

    /** Vorlaufzeiten (1, 7, 30) als Maske; null bei unbekannten Werten oder Doppelten. */
    fun maskOf(days: List<Int>): Int? {
        var mask = 0
        for (d in days) {
            val bit = DAYS_OF_BIT.entries.firstOrNull { it.value == d }?.key ?: return null
            if (mask and bit != 0) return null
            mask = mask or bit
        }
        return mask
    }

    fun daysOf(mask: Int): List<Int> = DAYS_OF_BIT.entries.filter { mask and it.key != 0 }.map { it.value }
}
