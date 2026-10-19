package com.couplesapp.routes

import java.time.Instant
import java.util.UUID

/** Regeln für eigene Fragen der Paare (reine Rechnung, getestet). */
object DailyOwn {
    /** Schlüssel, unter dem eine eigene Frage in `couple_daily_questions` steht. */
    const val KEY = "own"
    const val MAX_TEXT = 200

    /** So viele wartende Fragen darf jede Person höchstens haben (sonst bestimmt eine Person über viele Tage). */
    const val MAX_OPEN_PER_AUTHOR = 5

    class Open(val id: UUID, val authorId: UUID, val createdAt: Instant)

    /**
     * Welche eigene Frage heute dran ist: die am längsten wartende, aber nie an zwei Tagen hintereinander (dazwischen kommt wieder eine aus dem
     * Pool), und ohne wartende Frage keine.
     */
    fun pick(open: List<Open>, previousWasOwn: Boolean): Open? = if (previousWasOwn) null else open.minWithOrNull(compareBy<Open> { it.createdAt }.thenBy { it.id })
}
