package com.couplesapp.routes

import java.time.LocalDate

/** Werte und reine Regeln der Pinnwand (Träume, Ziele, Jahresgespräch); getestet in `DreamsMathTest`. */
object DreamsMath {
    val CATEGORIES = listOf("travel", "exp", "home", "learn", "family", "other")
    val HORIZONS = listOf("year", "five", "someday")
    val CHEERS = listOf("can", "proud", "help")

    const val TITLE_MAX = 80
    const val STEP_MAX = 120
    /** Höchstens so viele noch nicht erlebte Träume je Paar (erlebte zählen nicht). */
    const val DREAMS_OPEN_MAX = 60
    /** Höchstens so viele offene Ziele je Person. */
    const val GOALS_OPEN_MAX = 10
    /** So viele Anfeuerungen je Ziel zeigt die App (neueste zuerst). */
    const val CHEERS_SHOWN = 5
    /** Erlebte Träume und geschaffte Ziele in der Übersicht (neueste zuerst). */
    const val DONE_LISTED = 40

    /** Das Jahresgespräch lädt ab sieben Tagen vor dem Jahrestag ein und bleibt zwei Wochen danach offen. */
    const val TALK_BEFORE_DAYS = 7L
    const val TALK_AFTER_DAYS = 14L

    private val MIN_DATE: LocalDate = LocalDate.of(2000, 1, 1)
    private val MAX_DATE: LocalDate = LocalDate.of(2100, 12, 31)

    /** Das Symbol des Countdowns, der beim Planen eines Traums entsteht (aus den Symbolen der Countdowns). */
    fun countdownIcon(category: String): String = when (category) {
        "travel" -> "plane"
        "home" -> "home"
        "family" -> "heart"
        "learn" -> "ticket"
        else -> "star"
    }

    /** Ein geplanter Termin: heute oder später, bis 2100. */
    fun planDateOk(date: LocalDate, today: LocalDate): Boolean = date in today..MAX_DATE

    /** Der Tag, an dem ein Traum erlebt wurde: nicht in der Zukunft, nicht vor 2000. */
    fun livedDateOk(date: LocalDate, today: LocalDate): Boolean = date in MIN_DATE..today

    /** Ein geplanter Traum, dessen Countdown jemand gelöscht hat, gilt wieder als geträumt. */
    fun effectiveStatus(status: String, countdownExists: Boolean): String = if (status == "plan" && !countdownExists) "dream" else status

    /**
     * Der Jahrestag, zu dem gerade ein Jahresgespräch passt: dieser oder der des Vorjahres, wenn heute im Fenster von sieben Tagen davor bis 14 Tage danach
     * liegt, und erst ab dem ersten Jahrestag. Ergebnis: (Tag des Jahrestags, Jahre), sonst null.
     */
    fun talkOccurrence(anniversary: LocalDate, today: LocalDate): Pair<LocalDate, Int>? {
        for (year in listOf(today.year + 1, today.year, today.year - 1)) {
            val occ = CountdownMath.occurrenceIn(anniversary, year)
            val years = year - anniversary.year
            if (years < 1) continue
            if (!today.isBefore(occ.minusDays(TALK_BEFORE_DAYS)) && !today.isAfter(occ.plusDays(TALK_AFTER_DAYS))) return occ to years
        }
        return null
    }

    /** Der Zeitraum, auf den das Jahresgespräch zurückblickt: das Jahr bis zum Jahrestag (bis heute, wenn er noch kommt). */
    fun talkSpan(occurrence: LocalDate, today: LocalDate): ClosedRange<LocalDate> {
        val end = if (today.isBefore(occurrence)) today else occurrence
        return occurrence.minusYears(1)..end
    }
}
