package com.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.abs
import kotlin.random.Random

/**
 * Wer kennt wen besser? in Raterunden (nach Art von Love Birdz). Sechs Fragen in zwei Runden zu je drei: In der ersten Runde beantwortet die Person auf Platz
 * [FIRST] ihre drei Fragen für sich, die andere rät Frage für Frage und sieht nach jedem Tipp, was gewählt wurde. Danach tauschen die Rollen: Die Ratende
 * beantwortet gleich ihre eigenen drei Fragen, und die erste Person rät. Eine Frage ist eine Auswahl (`choice`), ein Regler von 1 bis 5 (`gauge`) oder eine
 * Rangfolge von vier Dingen (`rank`).
 *
 * Züge: `{"type":"answer","values":[…drei Antworten…]}` und `{"type":"guess","q":0..5,"value":…}`; die Fragen eines Tipps kommen der Reihe nach. Eine Antwort
 * ist die Nummer der Auswahl, die Stufe 1 bis 5 oder die Reihenfolge der Nummern der vier Dinge (das Liebste zuerst). Punkte je Tipp: 2 für richtig, 1 für knapp
 * daneben (Regler um eine Stufe, Rangfolge mit einem Tausch), sonst 0; wer mehr hat, gewinnt. Geheim bleibt eine Antwort, bis sie getippt wurde (oder das
 * Spiel zu Ende ist).
 *
 * Sprache: Der Zustand hält nur die Nummern der Fragen (`qs`; `KnowMeBank.de` und `.en` haben dieselben Fragen an derselben Stelle, mit gleich vielen
 * Antworten in derselben Reihenfolge), [view] setzt die Texte in der App-Sprache des Betrachters ein. Eine Antwort ist ohnehin eine Nummer. Partien von vor
 * dieser Fassung (ohne `v`) tragen ihre Fragen als Text und bleiben, wie sie sind.
 */
object KnowMe : GameEngine {
    override val kind = "knowme"
    const val QUESTIONS = 6
    const val ROUND = 3
    const val GAUGE_MAX = 5
    const val FULL = 2
    const val NEAR = 1
    /** Wer zuerst antwortet: die eingeladene Person, die gerade angenommen hat und im Spiel ist. */
    const val FIRST = 1

    enum class Phase(val wire: String) { ANSWER_1("answer1"), GUESS_1("guess1"), ANSWER_2("answer2"), GUESS_2("guess2"), OVER("over") }

    /** Der Platz, der in dieser Phase zieht (null: das Spiel ist vorbei). */
    private fun seatOf(phase: Phase, first: Int): Int? = when (phase) {
        Phase.ANSWER_1, Phase.GUESS_2 -> first
        Phase.GUESS_1, Phase.ANSWER_2 -> other(first)
        Phase.OVER -> null
    }

    /** Wer Frage [q] beantwortet (die ersten drei die erste Person, die letzten drei die andere). */
    private fun answerer(first: Int, q: Int) = if (q < ROUND) first else other(first)

    /**
     * [raw] sind die Fragen, wie sie im Zustand stehen (Nummern oder, bei älteren Partien, Text), [qs] dieselben als Frage mit Typ und Antworten,
     * woran sich Antworten und Tipps prüfen lassen (Typ und Zahl der Antworten sind in beiden Sprachen gleich).
     */
    private class Parsed(
        val first: Int, val indexed: Boolean, val raw: List<JsonElement>, val qs: List<JsonObject>,
        val ans: MutableList<JsonElement>, val guess: MutableList<JsonElement>, val pts: MutableList<JsonElement>
    ) {
        private fun done(list: List<JsonElement>, range: IntRange) = range.all { list[it] !is JsonNull }
        val phase: Phase get() = when {
            !done(ans, 0 until ROUND) -> Phase.ANSWER_1
            !done(guess, 0 until ROUND) -> Phase.GUESS_1
            !done(ans, ROUND until QUESTIONS) -> Phase.ANSWER_2
            !done(guess, ROUND until QUESTIONS) -> Phase.GUESS_2
            else -> Phase.OVER
        }
        /** Die Punkte, die ein Platz mit seinen Tipps gesammelt hat. */
        fun score(seat: Int) = (0 until QUESTIONS).filter { other(answerer(first, it)) == seat }.sumOf { (pts[it] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0 }
        fun toState(lang: String?): JsonObject = buildJsonObject {
            if (indexed) put("v", INDEXED_STATE) else lang?.let { put("lang", it) }
            put("first", first)
            put("qs", JsonArray(raw)); put("ans", JsonArray(ans)); put("guess", JsonArray(guess)); put("pts", JsonArray(pts))
        }
    }

    private fun parse(state: JsonObject): Parsed? {
        val first = state.int("first")?.takeIf { it in 0..1 } ?: return null
        val indexed = state.int("v") == INDEXED_STATE
        val raw = state.arr("qs")?.toList()?.takeIf { it.size == QUESTIONS } ?: return null
        val qs = raw.map { e ->
            if (indexed) questionJson(KnowMeBank.de.getOrNull(e.asInt() ?: return null) ?: return null) else e as? JsonObject ?: return null
        }
        fun list(key: String) = state.arr(key)?.toMutableList()?.takeIf { it.size == QUESTIONS }
        return Parsed(first, indexed, raw, qs, list("ans") ?: return null, list("guess") ?: return null, list("pts") ?: return null)
    }

    private fun questionJson(q: KnowQuestion): JsonObject = buildJsonObject {
        put("t", q.type); put("q", q.self); put("o", q.other)
        if (q.options.isNotEmpty()) put("a", JsonArray(q.options.map { JsonPrimitive(it) }))
        if (q.ends.isNotEmpty()) put("e", JsonArray(q.ends.map { JsonPrimitive(it) }))
    }

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val bank = KnowMeBank.de
        fun pick(type: String) = bank.indices.filter { bank[it].type == type }.shuffled(rng).take(2)
        val choice = pick("choice"); val gauge = pick("gauge"); val rank = pick("rank")
        // Je Runde eine Auswahl-, eine Regler- und eine Rangfrage, in der Runde gemischt
        val picked = listOf(choice[0], gauge[0], rank[0]).shuffled(rng) + listOf(choice[1], gauge[1], rank[1]).shuffled(rng)
        val none = List<JsonElement>(QUESTIONS) { JsonNull }
        val state = Parsed(FIRST, true, picked.map { JsonPrimitive(it) }, picked.map { questionJson(bank[it]) }, none.toMutableList(), none.toMutableList(), none.toMutableList()).toState(null)
        return Created(state, turn = FIRST)
    }

    /** Passt [value] zu Frage [q]? Auswahl: Nummer einer Antwort; Regler: 1 bis 5; Rangfolge: alle Nummern genau einmal. */
    internal fun validValue(q: JsonObject, value: JsonElement): Boolean = when (q.str("t")) {
        "choice" -> value.asInt()?.let { it in 0 until (q.arr("a")?.size ?: 0) } == true
        "gauge" -> value.asInt()?.let { it in 1..GAUGE_MAX } == true
        "rank" -> {
            val n = q.arr("a")?.size ?: 0
            val order = (value as? JsonArray)?.map { it.asInt() ?: return false }
            order != null && order.size == n && n > 0 && order.toSet() == (0 until n).toSet()
        }
        else -> false
    }

    /** Punkte für einen Tipp: 2 für richtig, 1 für knapp daneben, sonst 0 (Werte müssen vorher geprüft sein). */
    internal fun points(q: JsonObject, answer: JsonElement, guess: JsonElement): Int = when (q.str("t")) {
        "choice" -> if (answer == guess) FULL else 0
        "gauge" -> when (abs((answer.asInt() ?: 0) - (guess.asInt() ?: 0))) { 0 -> FULL; 1 -> NEAR; else -> 0 }
        "rank" -> {
            val a = (answer as? JsonArray)?.map { it.asInt() }.orEmpty()
            val g = (guess as? JsonArray)?.map { it.asInt() }.orEmpty()
            when (a.indices.count { a[it] != g.getOrNull(it) }) { 0 -> FULL; 2 -> NEAR; else -> 0 }
        }
        else -> 0
    }

    private fun legacy(state: JsonObject) = state["answers"] != null && state["ans"] == null

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        if (legacy(state)) return reject("Diese Partie läuft nach den alten Regeln nicht weiter. Entfernt sie und startet eine neue.")
        val s = parse(state) ?: return reject("Ungültiger Spielstand")
        val phase = s.phase
        if (seatOf(phase, s.first) != seat) return reject("Ungültiger Zug")
        val start = if (phase == Phase.ANSWER_1 || phase == Phase.GUESS_1) 0 else ROUND
        when (move.str("type")) {
            "answer" -> {
                if (phase != Phase.ANSWER_1 && phase != Phase.ANSWER_2) return reject("Ungültiger Zug")
                val values = move.arr("values")?.takeIf { it.size == ROUND } ?: return reject("Ungültige Antworten")
                values.forEachIndexed { i, v -> if (!validValue(s.qs[start + i], v)) return reject("Ungültige Antworten") }
                values.forEachIndexed { i, v -> s.ans[start + i] = v }
            }
            "guess" -> {
                if (phase != Phase.GUESS_1 && phase != Phase.GUESS_2) return reject("Ungültiger Zug")
                val q = move.int("q") ?: return reject("Ungültiger Zug")
                // Die Fragen kommen der Reihe nach: erst die nächste noch offene
                if (q != (start until start + ROUND).first { s.guess[it] is JsonNull }) return reject("Ungültiger Zug")
                val value = move["value"] ?: return reject("Ungültige Antworten")
                if (!validValue(s.qs[q], value)) return reject("Ungültige Antworten")
                s.guess[q] = value
                s.pts[q] = JsonPrimitive(points(s.qs[q], s.ans[q], value))
            }
            else -> return reject("Ungültiger Zug")
        }
        val next = s.phase
        val state2 = s.toState(state.str("lang"))
        if (next != Phase.OVER) return Outcome.Applied(state2, seatOf(next, s.first))
        val scores = listOf(s.score(0), s.score(1))
        val winner = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
        return Outcome.Applied(state2, null, GameResult(winner))
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = view(state, seat, state.str("lang") ?: "de")

    override fun view(state: JsonObject, seat: Int, language: String): JsonObject {
        if (legacy(state)) return buildJsonObject {
            put("legacy", true)
            state["scores"]?.let { put("scores", it) }
        }
        val s = parse(state) ?: return buildJsonObject { put("legacy", true) }
        val over = s.phase == Phase.OVER
        fun mineOrOver(q: Int, visible: Boolean, list: List<JsonElement>): JsonElement = if (over || visible) list[q] else JsonNull
        return buildJsonObject {
            val lang = gameLanguage(language)
            put("lang", if (s.indexed) lang else state.str("lang") ?: "de")
            put("first", s.first)
            put("phase", s.phase.wire)
            // Die Fragen in der Sprache des Betrachters (Nummern aus dem Zustand), bei älteren Partien so, wie sie gespeichert sind
            put("qs", JsonArray(if (s.indexed) s.raw.map { questionJson(KnowMeBank.of(lang)[it.asInt()!!]) } else s.qs))
            put("answered", JsonArray(s.ans.map { JsonPrimitive(it !is JsonNull) }))
            put("guessed", JsonArray(s.guess.map { JsonPrimitive(it !is JsonNull) }))
            // Die eigene Antwort kennt man; die der anderen Person erst, wenn man sie getippt hat
            put("ans", JsonArray((0 until QUESTIONS).map { q -> mineOrOver(q, answerer(s.first, q) == seat || s.guess[q] !is JsonNull && other(answerer(s.first, q)) == seat, s.ans) }))
            // Tipps und Punkte sieht nur, wer getippt hat (die andere Person am Ende)
            put("guess", JsonArray((0 until QUESTIONS).map { q -> mineOrOver(q, other(answerer(s.first, q)) == seat, s.guess) }))
            put("pts", JsonArray((0 until QUESTIONS).map { q -> mineOrOver(q, other(answerer(s.first, q)) == seat, s.pts) }))
            if (over) put("scores", intArray(listOf(s.score(0), s.score(1))))
        }
    }
}
