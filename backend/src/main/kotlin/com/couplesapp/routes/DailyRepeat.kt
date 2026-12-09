package com.couplesapp.routes

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Fragen nach einem Jahr wiederholen (Roadmap Punkt 28, reine Rechnung, getestet): Etwa einmal im Monat ist die Frage des Tages eine, die das Paar
 * vor sechs bis zwölf Monaten beantwortet hat. Danach stehen die Antworten von damals und heute nebeneinander.
 */
object DailyRepeat {
    /** Mindestabstand zwischen zwei Wiederholungen (etwa einmal im Monat). */
    const val GAP_DAYS = 30L

    /** So alt muss die erste Antwort mindestens sein … */
    const val MIN_AGE_DAYS = 182L

    /** … und höchstens. */
    const val MAX_AGE_DAYS = 365L

    /** Ein früherer Tag des Paars: [bothAnswered] nur, wenn beide geantwortet haben; [own] bei einer eigenen Frage; [repeatOf] bei einer Wiederholung. */
    data class Past(val id: UUID, val day: LocalDate, val key: String, val bothAnswered: Boolean, val own: Boolean = false, val repeatOf: UUID? = null)

    /** Ob heute eine Wiederholung dran ist: die letzte liegt mindestens [GAP_DAYS] zurück (oder es gab noch keine). */
    fun due(today: LocalDate, past: List<Past>): Boolean {
        val last = past.filter { it.repeatOf != null }.maxOfOrNull { it.day } ?: return true
        return ChronoUnit.DAYS.between(last, today) >= GAP_DAYS
    }

    /**
     * Welche Frage heute zurückkommt: eine aus dem Pool (keine eigene, keine Wiederholung), die beide beantwortet haben, vor 182 bis 365 Tagen, die seither
     * nicht noch einmal gestellt und noch nie wiederholt wurde. Die älteste zuerst (so nah an „vor einem Jahr“ wie möglich). Null, wenn keine passt
     * oder noch keine fällig ist.
     */
    fun pick(today: LocalDate, past: List<Past>): Past? {
        if (!due(today, past)) return null
        val repeated = past.mapNotNull { it.repeatOf }.toSet()
        return past.asSequence()
            .filter { !it.own && it.repeatOf == null && it.bothAnswered && it.id !in repeated }
            .filter { ChronoUnit.DAYS.between(it.day, today) in MIN_AGE_DAYS..MAX_AGE_DAYS }
            // Kam dieselbe Frage später noch einmal (der Pool fängt von vorn an), gilt sie schon als wiederholt
            .filter { p -> past.none { it.key == p.key && it.day > p.day } }
            .minByOrNull { it.day }
    }
}
