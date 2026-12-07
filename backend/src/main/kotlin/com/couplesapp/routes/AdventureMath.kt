package com.couplesapp.routes

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

/** Reine Regeln der Abenteuer-Karten (getestet in `AdventureMathTest`). */
object AdventureMath {
    val CATEGORIES = listOf("learn", "outdoor", "cook", "culture", "thrill", "home")
    val DURATIONS = listOf("short", "half", "day")
    val COSTS = listOf("free", "low", "some")
    val ACTIVE = setOf("saved", "proposed", "accepted")

    const val TITLE_MAX = 80
    /** Höchstens so viele laufende Abenteuer (gemerkt, vorgeschlagen, angenommen) je Paar. */
    const val ACTIVE_MAX = 30
    const val HAND_SIZE = 3
    /** Neue Karten gibt es alle zwei Wochen (Entscheidung des Nutzers vom 07.12.2026). */
    const val CYCLE_DAYS = 14L
    const val LIVED_LISTED = 40

    /** Ein Montag, an dem die Zeiträume von zwei Wochen beginnen (für alle Paare gleich). */
    val ANCHOR: LocalDate = LocalDate.of(2026, 1, 5)

    /** Der Montag, an dem der Zeitraum von [day] begann. */
    fun cycleStart(day: LocalDate): LocalDate = ANCHOR.plusDays(Math.floorDiv(ChronoUnit.DAYS.between(ANCHOR, day), CYCLE_DAYS) * CYCLE_DAYS)

    /** Der Montag, an dem die nächsten Karten kommen. */
    fun nextCycle(day: LocalDate): LocalDate = cycleStart(day).plusDays(CYCLE_DAYS)

    /** Der Stapel für ein Paar und einen Zeitraum: gemischt, für beide gleich und stabil. */
    fun shuffled(keys: List<String>, coupleId: UUID, cycleStart: LocalDate): List<String> =
        keys.shuffled(Random(coupleId.mostSignificantBits xor coupleId.leastSignificantBits xor (cycleStart.toEpochDay() * 1_000_003L)))

    /**
     * Die Karten eines Zeitraums aus dem gemischten Stapel [order]: nie Erlebtes und nie, was gerade läuft; zuerst Karten, die noch nie zu sehen waren,
     * dann (der Stapel mischt sich neu) schon gezeigte. Ist alles erlebt, kommen Erlebte wieder.
     */
    fun pickHand(order: List<String>, lived: Set<String>, active: Set<String>, shown: Set<String>, size: Int = HAND_SIZE): List<String> {
        val open = order.filter { it !in lived && it !in active }
        val hand = (open.filter { it !in shown } + open.filter { it in shown }).take(size)
        return hand.ifEmpty { order.filter { it !in active }.take(size) }
    }

    enum class Act { PROPOSE, ACCEPT, DROP, PLAN, LIVED, REOPEN, EDIT }

    /** Ob [act] im Stand [status] geht; [proposedByMe]: der Vorschlag kam von mir (annehmen kann nur die andere Person). */
    fun allowed(status: String, act: Act, proposedByMe: Boolean = false): Boolean = when (act) {
        Act.PROPOSE -> status == "saved"
        Act.ACCEPT -> status == "proposed" && !proposedByMe
        Act.DROP -> status in ACTIVE
        Act.PLAN -> status == "accepted"
        Act.LIVED -> status == "accepted" || status == "lived"
        Act.REOPEN -> status == "lived"
        Act.EDIT -> status != "lived"
    }

    /**
     * Was „Doch nicht“ (zurücknehmen, lieber ein anderes, nicht mehr merken) aus einem Abenteuer macht: eine Karte aus dem Katalog geht zurück in den
     * Stapel (die Zeile fällt weg, null); eine eigene Karte wird wieder gemerkt, und nur eine gemerkte eigene Karte fällt ganz weg.
     */
    fun afterDrop(fromCatalog: Boolean, status: String): String? = if (fromCatalog || status == "saved") null else "saved"

    /** Symbol des Countdowns je Art (aus den Symbolen der Countdowns). */
    fun countdownIcon(category: String): String = when (category) {
        "cook" -> "cake"
        "culture" -> "ticket"
        "home" -> "home"
        "outdoor" -> "heart"
        else -> "star"
    }

    /** Stempel im Abenteuer-Pass: je Art, wie viele erlebt sind (alle Arten, auch die mit 0). */
    fun stamps(livedCategories: List<String>): Map<String, Int> = CATEGORIES.associateWith { c -> livedCategories.count { it == c } }
}
