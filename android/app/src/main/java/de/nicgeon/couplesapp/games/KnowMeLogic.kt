package de.nicgeon.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

/** Die drei Fragetypen von „Wer kennt wen besser?“. */
internal enum class KnowKind { CHOICE, GAUGE, RANK;
    companion object { fun of(wire: String?): KnowKind? = when (wire) { "choice" -> CHOICE; "gauge" -> GAUGE; "rank" -> RANK; else -> null } }
}

/** Eine Frage: [self] fragt die antwortende Person („du“), [other] die ratende (mit `{name}`). Bei Auswahl und Rangfolge stehen die Antworten in [options], beim Regler die Enden in [ends]. */
internal data class KnowQ(val kind: KnowKind, val self: String, val other: String, val options: List<String>, val ends: List<String>) {
    /** Die Frage an die ratende Person, mit dem Namen der anderen Person. */
    fun aboutOther(name: String) = other.replace("{name}", name)
}

/** Der Stand eines Spiels, wie ihn mein Platz sieht (siehe `KnowMe.view` im Backend); fehlende Teile sind null. */
internal class KnowView(
    val phase: String, val first: Int, val qs: List<KnowQ>, val answered: List<Boolean>, val guessed: List<Boolean>,
    val ans: List<JsonElement?>, val guess: List<JsonElement?>, val pts: List<Int?>, val scores: List<Int>?
) {
    val over: Boolean get() = phase == "over"
    /** Wer Frage [q] beantwortet: die ersten drei die erste Person, die letzten drei die andere. */
    fun answerer(q: Int) = if (q < KNOW_ROUND) first else 1 - first
    fun guesser(q: Int) = 1 - answerer(q)
    /** Meine Punkte sind die meiner Tipps; die Gesamtzahl am Ende kommt vom Server. */
    fun myScore(seat: Int): Int = scores?.getOrNull(seat) ?: (0 until qs.size).filter { guesser(it) == seat }.sumOf { pts.getOrNull(it) ?: 0 }
}

internal const val KNOW_ROUND = 3
internal const val KNOW_GAUGE_MAX = 5
internal const val KNOW_FULL = 2
internal const val KNOW_NEAR = 1

private fun JsonElement?.real(): JsonElement? = this?.takeIf { it !is JsonNull }

/** Liest den Stand; null bei einem Spiel nach den alten Regeln (`legacy`) oder einem kaputten Stand. */
internal fun knowView(state: JsonObject): KnowView? {
    if (state.bool("legacy") == true) return null
    val qs = state.objs("qs").map { q ->
        KnowQ(KnowKind.of(q.str("t")) ?: return null, q.str("q").orEmpty(), q.str("o").orEmpty(), q.strings("a"), q.strings("e"))
    }
    if (qs.isEmpty()) return null
    fun flags(key: String) = state.arr(key)?.map { (it as? JsonPrimitive)?.content == "true" } ?: List(qs.size) { false }
    fun values(key: String) = state.arr(key)?.map { it.real() } ?: List(qs.size) { null }
    return KnowView(
        phase = state.str("phase").orEmpty(), first = state.int("first") ?: 1, qs = qs, answered = flags("answered"), guessed = flags("guessed"),
        ans = values("ans"), guess = values("guess"), pts = values("pts").map { it?.asInt() }, scores = state.ints("scores").takeIf { it.size == 2 }
    )
}

/** Was mein Platz gerade sieht: antworten, raten, die Auflösung eines Tipps, der Wechsel der Rollen, Warten oder das Ergebnis. */
internal sealed interface KnowStage {
    /** Ich beantworte die drei Fragen ab [from]. */
    data class Answer(val from: Int) : KnowStage
    /** Ich rate die Frage [q] (die nächste offene dieser Runde). */
    data class Guess(val q: Int) : KnowStage
    /** Die Auflösung meines Tipps zu Frage [q], bis ich weiter tippe. */
    data class Reveal(val q: Int) : KnowStage
    /** Zwischen den Runden: Ergebnis der ersten, dann die eigenen Fragen. */
    object Switch : KnowStage
    /** Die andere Person beantwortet ihre Fragen (ich rate danach). */
    object WaitAnswer : KnowStage
    /** Die andere Person rät meine Antworten. */
    object WaitGuess : KnowStage
    object Result : KnowStage
}

/**
 * Bestimmt die Ansicht (rein, daher testbar). [revealing] ist die Frage, deren Auflösung ich noch nicht weggetippt habe; [switchSeen] sagt, dass ich die Karte
 * zum Rollenwechsel schon gesehen habe und gleich antworten will. Ich bin an der Reihe, wenn [KnowView.phase] zu meinem Platz passt.
 */
internal fun knowStage(v: KnowView, seat: Int, revealing: Int?, switchSeen: Boolean): KnowStage {
    if (revealing != null && v.guessed.getOrNull(revealing) == true && v.guesser(revealing) == seat) return KnowStage.Reveal(revealing)
    val firstSeat = v.first
    return when (v.phase) {
        "answer1" -> if (seat == firstSeat) KnowStage.Answer(0) else KnowStage.WaitAnswer
        "guess1" -> if (seat != firstSeat) KnowStage.Guess(nextOpen(v, 0)) else KnowStage.WaitGuess
        "answer2" -> if (seat != firstSeat) { if (switchSeen) KnowStage.Answer(KNOW_ROUND) else KnowStage.Switch } else KnowStage.WaitAnswer
        "guess2" -> if (seat == firstSeat) KnowStage.Guess(nextOpen(v, KNOW_ROUND)) else KnowStage.WaitGuess
        "over" -> KnowStage.Result
        else -> KnowStage.WaitAnswer
    }
}

private fun nextOpen(v: KnowView, from: Int) = (from until from + KNOW_ROUND).firstOrNull { v.guessed.getOrNull(it) != true } ?: (from + KNOW_ROUND - 1)

/**
 * Die Antwort oder der Tipp auf dem Gerät, solange man wählt, als Text: Auswahl und Regler eine Zahl, die Rangfolge die angetippten Nummern mit Komma
 * („2,0“). So lässt sich der Entwurf einfach speichern, auch wenn die Seite neu gebaut wird.
 */
internal fun draftValue(kind: KnowKind, optionCount: Int, draft: String): JsonElement? {
    if (draft.isBlank()) return null
    return when (kind) {
        KnowKind.CHOICE -> draft.toIntOrNull()?.takeIf { it in 0 until optionCount }?.let { JsonPrimitive(it) }
        KnowKind.GAUGE -> draft.toIntOrNull()?.takeIf { it in 1..KNOW_GAUGE_MAX }?.let { JsonPrimitive(it) }
        KnowKind.RANK -> {
            val order = draft.split(',').map { it.trim().toIntOrNull() ?: return null }
            if (order.size == optionCount && order.toSet() == (0 until optionCount).toSet()) JsonArray(order.map { JsonPrimitive(it) }) else null
        }
    }
}

/** Die bisher angetippte Reihenfolge einer Rangfolge (leer, wenn noch nichts gewählt ist). */
internal fun rankDraft(draft: String): List<Int> = if (draft.isBlank()) emptyList() else draft.split(',').mapNotNull { it.trim().toIntOrNull() }

/** Tippt man ein Ding an, kommt es ans Ende der Reihenfolge; ein zweites Tippen auf dasselbe Ding nimmt es (und alles danach) wieder weg. */
internal fun rankTap(order: List<Int>, index: Int): List<Int> =
    if (index in order) order.take(order.indexOf(index)) else order + index

/** Die Punkte für einen Tipp (dieselbe Wertung wie auf dem Server): 2 richtig, 1 knapp daneben, sonst 0. */
internal fun knowPoints(kind: KnowKind, answer: JsonElement, guess: JsonElement): Int = when (kind) {
    KnowKind.CHOICE -> if (answer == guess) KNOW_FULL else 0
    KnowKind.GAUGE -> when (abs((answer.asInt() ?: 0) - (guess.asInt() ?: 0))) { 0 -> KNOW_FULL; 1 -> KNOW_NEAR; else -> 0 }
    KnowKind.RANK -> {
        val a = (answer as? JsonArray)?.map { it.asInt() }.orEmpty()
        val g = (guess as? JsonArray)?.map { it.asInt() }.orEmpty()
        when (a.indices.count { a[it] != g.getOrNull(it) }) { 0 -> KNOW_FULL; 2 -> KNOW_NEAR; else -> 0 }
    }
}

/** Die Antwort als Text: der Wortlaut der Wahl, „3“ beim Regler, bei der Rangfolge die Dinge der Reihe nach. */
internal fun knowValueText(q: KnowQ, value: JsonElement?): String = when (q.kind) {
    KnowKind.CHOICE -> value?.asInt()?.let { q.options.getOrNull(it) }.orEmpty()
    KnowKind.GAUGE -> value?.asInt()?.toString().orEmpty()
    KnowKind.RANK -> (value as? JsonArray)?.mapNotNull { it.asInt()?.let { i -> q.options.getOrNull(i) } }?.joinToString(" › ").orEmpty()
}

/** Wie das Ergebnis aussieht: der Ausgang aus meiner Sicht (mehr Punkte als der andere, weniger oder gleich). */
internal enum class KnowOutcome { WIN, LOSE, DRAW }

internal fun knowOutcome(mine: Int, theirs: Int) = when { mine > theirs -> KnowOutcome.WIN; mine < theirs -> KnowOutcome.LOSE; else -> KnowOutcome.DRAW }
