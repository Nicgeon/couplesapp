package com.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.Normalizer
import kotlin.random.Random

/**
 * Zeichnen und Raten: Vier Runden, abwechselnd. Wer dran ist, wählt eins von drei Wörtern (`{"type":"pick","i"}`), zeichnet es auf einem Raster aus
 * 16 × 16 Pixeln (`{"type":"draw","pixels":"…"}`, 256 Zeichen aus `0`–`f`, `0` ist weiß) und die andere Person rät in höchstens drei Versuchen
 * (`{"type":"guess","text"}`). Erraten bringt 4 minus die Versuche Punkte, der Zeichnenden einen. Das Wort bleibt bis zum Ende der Runde geheim.
 */
object DrawGuess : GameEngine {
    override val kind = "draw"
    const val ROUNDS = 4
    const val MAX_GUESSES = 3
    const val GRID = 16
    const val MIN_PAINTED = 8
    const val MAX_TEXT = 40

    private fun words(lang: String) = if (lang == "en") WordLists.DRAW_EN else WordLists.DRAW_DE

    /** Drei Wörter, die in diesem Spiel noch nicht dran waren. */
    private fun choices(lang: String, used: List<String>, rng: Random): List<String> {
        val pool = words(lang).filter { it !in used }.ifEmpty { words(lang) }
        return pool.shuffled(rng).take(3)
    }

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val lang = if (language == "en") "en" else "de"
        val first = rng.nextInt(2)
        val offered = choices(lang, emptyList(), rng)
        return Created(
            JsonObject(
                mapOf(
                    "lang" to JsonPrimitive(lang), "round" to JsonPrimitive(0), "first" to JsonPrimitive(first), "phase" to JsonPrimitive("pick"),
                    "choices" to strings(offered), "word" to JsonNull, "pixels" to JsonNull, "guesses" to strings(emptyList()),
                    "scores" to intArray(listOf(0, 0)), "used" to strings(emptyList()), "last" to JsonNull
                )
            ),
            turn = first
        )
    }

    private fun strings(list: List<String>) = JsonArray(list.map { JsonPrimitive(it) })
    private fun JsonObject.texts(key: String): List<String> = arr(key)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: emptyList()

    /** Wer in der Runde zeichnet: Die Runden wechseln ab, beginnend mit dem Platz „first“. */
    internal fun drawerOf(first: Int, round: Int) = (first + round) % 2

    /** Klein, ohne Akzente, ohne Satzzeichen und ohne vorangestellten Artikel, damit „Der Hund“ und „hund“ dasselbe sind. */
    internal fun normalize(text: String): String {
        val plain = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val cleaned = plain.replace("ß", "ss").replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
        val articles = setOf("der", "die", "das", "ein", "eine", "einen", "the", "a", "an")
        val parts = cleaned.split(" ")
        return (if (parts.size > 1 && parts.first() in articles) parts.drop(1) else parts).joinToString(" ")
    }

    internal fun validPixels(pixels: String): Boolean = pixels.length == GRID * GRID && pixels.all { it in '0'..'9' || it in 'a'..'f' } && pixels.count { it != '0' } >= MIN_PAINTED

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val phase = state.str("phase") ?: return reject("Ungültiger Spielstand")
        val round = state.int("round") ?: return reject("Ungültiger Spielstand")
        val first = state.int("first") ?: return reject("Ungültiger Spielstand")
        val drawer = drawerOf(first, round)
        val lang = state.str("lang") ?: "de"
        val scores = state.ints("scores")?.toMutableList() ?: return reject("Ungültiger Spielstand")
        return when (move.str("type")) {
            "pick" -> {
                if (phase != "pick" || seat != drawer) return reject("Du bist gerade nicht dran")
                val offered = state.texts("choices")
                val i = move.int("i") ?: return reject("Ungültiger Zug")
                val word = offered.getOrNull(i) ?: return reject("Ungültiger Zug")
                Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("draw"), "word" to JsonPrimitive(word), "choices" to strings(emptyList()))), drawer)
            }
            "draw" -> {
                if (phase != "draw" || seat != drawer) return reject("Du bist gerade nicht dran")
                val pixels = move.str("pixels") ?: return reject("Ungültiger Zug")
                if (!validPixels(pixels)) return reject("Das Bild ist zu leer oder ungültig")
                Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("guess"), "pixels" to JsonPrimitive(pixels), "guesses" to strings(emptyList()))), other(drawer))
            }
            "guess" -> {
                if (phase != "guess" || seat == drawer) return reject("Du bist gerade nicht dran")
                val text = move.str("text")?.trim() ?: return reject("Ungültiger Zug")
                if (text.isEmpty() || text.length > MAX_TEXT) return reject("Ungültiger Zug")
                val word = state.str("word") ?: return reject("Ungültiger Spielstand")
                val guesses = state.texts("guesses") + text
                val solved = normalize(text) == normalize(word)
                if (!solved && guesses.size < MAX_GUESSES) {
                    return Outcome.Applied(JsonObject(state + mapOf("guesses" to strings(guesses))), seat)
                }
                if (solved) { scores[seat] += MAX_GUESSES + 1 - guesses.size; scores[drawer] += 1 }
                val last = JsonObject(mapOf("word" to JsonPrimitive(word), "solved" to JsonPrimitive(solved), "guesses" to strings(guesses), "pixels" to (state["pixels"] ?: JsonNull), "drawer" to JsonPrimitive(drawer)))
                val used = state.texts("used") + word
                if (round + 1 >= ROUNDS) {
                    val winner = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
                    return Outcome.Applied(
                        JsonObject(state + mapOf("phase" to JsonPrimitive("over"), "word" to JsonNull, "guesses" to strings(guesses), "scores" to intArray(scores), "last" to last, "used" to strings(used))),
                        null, GameResult(winner)
                    )
                }
                val nextDrawer = drawerOf(first, round + 1)
                Outcome.Applied(
                    JsonObject(
                        state + mapOf(
                            "round" to JsonPrimitive(round + 1), "phase" to JsonPrimitive("pick"), "choices" to strings(choices(lang, used, rng)), "word" to JsonNull,
                            "pixels" to JsonNull, "guesses" to strings(emptyList()), "scores" to intArray(scores), "last" to last, "used" to strings(used)
                        )
                    ),
                    nextDrawer
                )
            }
            else -> reject("Ungültiger Zug")
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject {
        val round = state.int("round") ?: 0
        val drawer = drawerOf(state.int("first") ?: 0, round)
        val phase = state.str("phase") ?: "pick"
        val isDrawer = seat == drawer
        return buildJsonObject {
            put("lang", state.str("lang") ?: "de")
            put("round", round); put("rounds", ROUNDS); put("phase", phase)
            put("drawer", drawer); put("maxGuesses", MAX_GUESSES)
            // Das Wort und die Auswahl kennt nur die Zeichnende; die Ratende sieht sie erst, wenn die Runde vorbei ist („last“)
            put("choices", if (isDrawer && phase == "pick") state["choices"] ?: JsonNull else JsonNull)
            put("word", if (isDrawer && phase != "over") state["word"] ?: JsonNull else JsonNull)
            put("pixels", state["pixels"] ?: JsonNull)
            put("guesses", state["guesses"] ?: JsonArray(emptyList()))
            put("scores", state["scores"] ?: JsonArray(emptyList()))
            put("last", state["last"] ?: JsonNull)
        }
    }
}
