package com.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

/**
 * Wörter-Duell: Beide raten dasselbe Wort aus fünf Buchstaben, abwechselnd, jeder höchstens sechsmal (`{"word":"HERZ…"}`). Zu jedem Tipp gibt es für jeden
 * Buchstaben „c“ (richtig und am richtigen Platz), „p“ (kommt vor, aber woanders) oder „a“ (kommt nicht vor). Wer das Wort zuerst findet, gewinnt; findet
 * es niemand, ist es unentschieden. Die Tipps des anderen sieht man nur als Farben, bis das Spiel vorbei ist.
 */
object WordleDuel : GameEngine {
    override val kind = "wordle"
    const val LENGTH = 5
    const val MAX_GUESSES = 6

    /** Die Wörter sind in einer Sprache, die beim Einladen gewählt wird (beide Seiten raten dasselbe Wort). */
    override val choosesLanguage = true

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val lang = if (language == "en") "en" else "de"
        val list = if (lang == "en") WordLists.WORDLE_EN else WordLists.WORDLE_DE
        return Created(
            JsonObject(
                mapOf(
                    "lang" to JsonPrimitive(lang), "target" to JsonPrimitive(list.random(rng)),
                    "guesses" to JsonArray(listOf(JsonArray(emptyList()), JsonArray(emptyList())))
                )
            ),
            turn = rng.nextInt(2)
        )
    }

    /** Die Farben eines Tipps; wie im Original zuerst die richtigen Plätze, dann die übrigen Buchstaben nach Häufigkeit. */
    internal fun feedback(target: String, guess: String): String {
        val result = CharArray(LENGTH) { 'a' }
        val remaining = HashMap<Char, Int>()
        for (i in 0 until LENGTH) {
            if (guess[i] == target[i]) result[i] = 'c' else remaining.merge(target[i], 1, Int::plus)
        }
        for (i in 0 until LENGTH) {
            if (result[i] == 'c') continue
            val left = remaining[guess[i]] ?: 0
            if (left > 0) { result[i] = 'p'; remaining[guess[i]] = left - 1 }
        }
        return String(result)
    }

    internal fun valid(word: String) = word.length == LENGTH && word.all { it in 'A'..'Z' || it in "ÄÖÜ" }

    private fun guessesOf(state: JsonObject, seat: Int): List<Pair<String, String>> =
        (state.arr("guesses")?.getOrNull(seat) as? JsonArray)?.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            (o.str("w") ?: return@mapNotNull null) to (o.str("f") ?: return@mapNotNull null)
        } ?: emptyList()

    private fun guessesJson(list: List<Pair<String, String>>) = JsonArray(list.map { (w, f) -> buildJsonObject { put("w", w); put("f", f) } })

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val target = state.str("target") ?: return reject("Ungültiger Spielstand")
        val word = move.str("word")?.trim()?.uppercase() ?: return reject("Ungültiger Zug")
        if (!valid(word)) return reject("Das Wort braucht genau fünf Buchstaben")
        val mine = guessesOf(state, seat)
        if (mine.size >= MAX_GUESSES) return reject("Du hast schon alle Versuche gebraucht")
        val f = feedback(target, word)
        val all = (0..1).map { if (it == seat) mine + (word to f) else guessesOf(state, it) }
        val next = JsonObject(state + mapOf("guesses" to JsonArray(all.map { guessesJson(it) })))
        return when {
            word == target -> Outcome.Applied(next, null, GameResult(winner = seat))
            all.all { it.size >= MAX_GUESSES } -> Outcome.Applied(next, null, GameResult(winner = null))
            // Hat die andere Person alle Versuche gebraucht, spielt man allein weiter
            all[other(seat)].size >= MAX_GUESSES -> Outcome.Applied(next, seat)
            else -> Outcome.Applied(next, other(seat))
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject {
        val target = state.str("target") ?: ""
        val over = (0..1).any { s -> guessesOf(state, s).any { it.first == target } } || (0..1).all { guessesOf(state, it).size >= MAX_GUESSES }
        return buildJsonObject {
            put("lang", state.str("lang") ?: "de")
            put("length", LENGTH); put("maxGuesses", MAX_GUESSES)
            put("mine", guessesJson(guessesOf(state, seat)))
            // Vom anderen nur die Farben, solange gespielt wird (die Wörter selbst würden beim Raten helfen)
            put("theirs", guessesJson(guessesOf(state, other(seat)).map { (w, f) -> (if (over) w else "?".repeat(LENGTH)) to f }))
            put("target", if (over) JsonPrimitive(target) as JsonElement else JsonNull)
        }
    }
}
