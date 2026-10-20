package com.couplesapp.games

import com.couplesapp.db.SEED_PACKS
import com.couplesapp.db.SEED_PACKS_EN
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

/**
 * Wer kennt wen besser?: sechs Quizfragen. Jede Person antwortet für sich und tippt zugleich, was die andere antwortet (`{"type":"answer","own":[…],"guess":[…]}`,
 * je sechs Zahlen). Sobald beide fertig sind, zählt jeder richtig geratene Tipp einen Punkt. Bis dahin bleibt alles geheim; es spielen beide gleichzeitig.
 */
object KnowMe : GameEngine {
    override val kind = "knowme"
    const val QUESTIONS = 6

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val lang = if (language == "en") "en" else "de"
        // Alle Fragen der allgemeinen Pakete, außer dem erotisch angehauchten „Nur für uns“ (das passt nicht in ein Spiel, das man auch mal zwischendurch spielt)
        val packs = (if (lang == "en") SEED_PACKS_EN else SEED_PACKS).filter { it.key != "spicy" }
        val picked = packs.flatMap { it.questions }.shuffled(rng).take(QUESTIONS)
        val qs = picked.map { q -> buildJsonObject { put("p", q.prompt); put("o", JsonArray(q.options.map { JsonPrimitive(it) })) } }
        return Created(JsonObject(mapOf("lang" to JsonPrimitive(lang), "qs" to JsonArray(qs), "answers" to JsonArray(listOf(JsonNull, JsonNull)))), turn = null)
    }

    private fun optionCounts(state: JsonObject): List<Int>? = state.arr("qs")?.map { ((it as? JsonObject)?.arr("o")?.size) ?: return null }

    private fun answerOf(state: JsonObject, seat: Int): Pair<List<Int>, List<Int>>? {
        val o = state.arr("answers")?.getOrNull(seat) as? JsonObject ?: return null
        return (o.ints("own") ?: return null) to (o.ints("guess") ?: return null)
    }

    /** Punkte einer Person: wie oft ihr Tipp zur tatsächlichen Antwort der anderen passt. */
    internal fun score(guess: List<Int>, otherOwn: List<Int>): Int = guess.indices.count { guess[it] == otherOwn.getOrNull(it) }

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        if (move.str("type") != "answer") return reject("Ungültiger Zug")
        if (answerOf(state, seat) != null) return reject("Du hast schon geantwortet")
        val counts = optionCounts(state) ?: return reject("Ungültiger Spielstand")
        val own = move.ints("own") ?: return reject("Ungültige Antworten")
        val guess = move.ints("guess") ?: return reject("Ungültige Antworten")
        if (own.size != counts.size || guess.size != counts.size) return reject("Ungültige Antworten")
        if (own.indices.any { own[it] !in 0 until counts[it] || guess[it] !in 0 until counts[it] }) return reject("Ungültige Antworten")
        val entry = buildJsonObject { put("own", JsonArray(own.map { JsonPrimitive(it) })); put("guess", JsonArray(guess.map { JsonPrimitive(it) })) }
        val answers = (0..1).map { if (it == seat) entry else (state.arr("answers")?.getOrNull(it) ?: JsonNull) }
        val next = JsonObject(state + mapOf("answers" to JsonArray(answers)))
        val other = answerOf(next, other(seat)) ?: return Outcome.Applied(next, other(seat))
        val mine = answerOf(next, seat)!!
        val scores = listOf(if (seat == 0) score(mine.second, other.first) else score(other.second, mine.first), if (seat == 1) score(mine.second, other.first) else score(other.second, mine.first))
        val winner = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
        return Outcome.Applied(JsonObject(next + mapOf("scores" to intArray(scores))), null, GameResult(winner))
    }

    override fun view(state: JsonObject, seat: Int): JsonObject {
        val over = state["scores"] != null
        val mine = answerOf(state, seat)
        val theirs = answerOf(state, other(seat))
        return buildJsonObject {
            put("lang", state.str("lang") ?: "de")
            put("qs", state["qs"] ?: JsonArray(emptyList()))
            put("submitted", JsonArray(listOf(answerOf(state, 0) != null, answerOf(state, 1) != null).map { JsonPrimitive(it) }))
            put("mine", mine?.let { buildJsonObject { put("own", JsonArray(it.first.map { v -> JsonPrimitive(v) })); put("guess", JsonArray(it.second.map { v -> JsonPrimitive(v) })) } } ?: JsonNull)
            // Die Antworten der anderen Person erst, wenn beide fertig sind
            put("theirs", if (over && theirs != null) buildJsonObject { put("own", JsonArray(theirs.first.map { v -> JsonPrimitive(v) })); put("guess", JsonArray(theirs.second.map { v -> JsonPrimitive(v) })) } else JsonNull)
            state["scores"]?.let { put("scores", it) }
        }
    }
}
