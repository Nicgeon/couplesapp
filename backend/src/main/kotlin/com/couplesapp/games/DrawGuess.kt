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
 *
 * Sprache: Der Zustand hält nur die Nummer des Wortes (`wi`, `choices` und `used` sind Nummern; `DRAW_DE` und `DRAW_EN` haben dieselben Wörter an derselben Stelle).
 * Die Zeichnende sieht das Wort in ihrer App-Sprache, die Ratende tippt es in einer beliebigen: Deutsch und Englisch gelten beide. Partien von vor dieser Fassung
 * (ohne `v`) tragen ihre Wörter als Text und bleiben, wie sie sind.
 */
object DrawGuess : GameEngine {
    override val kind = "draw"
    const val ROUNDS = 4
    const val MAX_GUESSES = 3
    const val GRID = 16
    const val MIN_PAINTED = 8
    const val MAX_TEXT = 40

    private fun words(lang: String) = if (lang == "en") WordLists.DRAW_EN else WordLists.DRAW_DE

    /** Drei Wörter, die in diesem Spiel noch nicht dran waren (Texte, für Partien der älteren Fassung). */
    private fun choices(lang: String, used: List<String>, rng: Random): List<String> {
        val pool = words(lang).filter { it !in used }.ifEmpty { words(lang) }
        return pool.shuffled(rng).take(3)
    }

    /** Drei Nummern von Wörtern, die in diesem Spiel noch nicht dran waren. */
    private fun choiceIndices(used: List<Int>, rng: Random): List<Int> {
        val all = WordLists.DRAW_DE.indices
        return all.filter { it !in used }.ifEmpty { all.toList() }.shuffled(rng).take(3)
    }

    private fun indexed(state: JsonObject) = state.int("v") == INDEXED_STATE
    private fun JsonObject.numbers(key: String): List<Int> = arr(key)?.mapNotNull { it.asInt() } ?: emptyList()
    /** Das Wort Nummer [i] in [lang]; gibt es die Nummer nicht, ein leeres Wort (Spielstand beschädigt). */
    private fun wordAt(lang: String, i: Int?): String = i?.let { words(lang).getOrNull(it) }.orEmpty()
    /** Der Tipp gilt, wenn er das Wort in einer der beiden Sprachen trifft. */
    internal fun matches(text: String, wordIndex: Int): Boolean {
        val guess = normalize(text)
        return guess == normalize(wordAt("de", wordIndex)) || guess == normalize(wordAt("en", wordIndex))
    }

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val first = rng.nextInt(2)
        return Created(
            JsonObject(
                mapOf(
                    "v" to JsonPrimitive(INDEXED_STATE), "round" to JsonPrimitive(0), "first" to JsonPrimitive(first), "phase" to JsonPrimitive("pick"),
                    "choices" to intArray(choiceIndices(emptyList(), rng)), "wi" to JsonNull, "pixels" to JsonNull, "guesses" to strings(emptyList()),
                    "scores" to intArray(listOf(0, 0)), "used" to intArray(emptyList()), "last" to JsonNull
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
                val i = move.int("i") ?: return reject("Ungültiger Zug")
                if (indexed(state)) {
                    val wordIndex = state.numbers("choices").getOrNull(i) ?: return reject("Ungültiger Zug")
                    Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("draw"), "wi" to JsonPrimitive(wordIndex), "choices" to intArray(emptyList()))), drawer)
                } else {
                    val word = state.texts("choices").getOrNull(i) ?: return reject("Ungültiger Zug")
                    Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("draw"), "word" to JsonPrimitive(word), "choices" to strings(emptyList()))), drawer)
                }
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
                val indexed = indexed(state)
                val wordIndex = if (indexed) state.int("wi") ?: return reject("Ungültiger Spielstand") else null
                val word = if (indexed) null else state.str("word") ?: return reject("Ungültiger Spielstand")
                val guesses = state.texts("guesses") + text
                val solved = if (wordIndex != null) matches(text, wordIndex) else normalize(text) == normalize(word!!)
                if (!solved && guesses.size < MAX_GUESSES) {
                    return Outcome.Applied(JsonObject(state + mapOf("guesses" to strings(guesses))), seat)
                }
                if (solved) { scores[seat] += MAX_GUESSES + 1 - guesses.size; scores[drawer] += 1 }
                val wordPart = if (wordIndex != null) "wi" to JsonPrimitive(wordIndex) else "word" to JsonPrimitive(word)
                val last = JsonObject(mapOf(wordPart, "solved" to JsonPrimitive(solved), "guesses" to strings(guesses), "pixels" to (state["pixels"] ?: JsonNull), "drawer" to JsonPrimitive(drawer)))
                val usedWords = state.texts("used") + listOfNotNull(word)
                val usedIndices = state.numbers("used") + listOfNotNull(wordIndex)
                val used = if (indexed) intArray(usedIndices) else strings(usedWords)
                val noWord = (if (indexed) "wi" else "word") to JsonNull
                if (round + 1 >= ROUNDS) {
                    val winner = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
                    return Outcome.Applied(
                        JsonObject(state + mapOf("phase" to JsonPrimitive("over"), noWord, "guesses" to strings(guesses), "scores" to intArray(scores), "last" to last, "used" to used)),
                        null, GameResult(winner)
                    )
                }
                val nextDrawer = drawerOf(first, round + 1)
                val nextChoices = if (indexed) intArray(choiceIndices(usedIndices, rng)) else strings(choices(lang, usedWords, rng))
                Outcome.Applied(
                    JsonObject(
                        state + mapOf(
                            "round" to JsonPrimitive(round + 1), "phase" to JsonPrimitive("pick"), "choices" to nextChoices, noWord,
                            "pixels" to JsonNull, "guesses" to strings(emptyList()), "scores" to intArray(scores), "last" to last, "used" to used
                        )
                    ),
                    nextDrawer
                )
            }
            else -> reject("Ungültiger Zug")
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = view(state, seat, state.str("lang") ?: "de")

    override fun view(state: JsonObject, seat: Int, language: String): JsonObject {
        val round = state.int("round") ?: 0
        val drawer = drawerOf(state.int("first") ?: 0, round)
        val phase = state.str("phase") ?: "pick"
        val isDrawer = seat == drawer
        val indexed = indexed(state)
        val lang = gameLanguage(language)
        // Das Wort und die Auswahl kennt nur die Zeichnende; die Ratende sieht sie erst, wenn die Runde vorbei ist („last“)
        val choices: JsonElement = when {
            !(isDrawer && phase == "pick") -> JsonNull
            indexed -> strings(state.numbers("choices").map { wordAt(lang, it) })
            else -> state["choices"] ?: JsonNull
        }
        val word: JsonElement = when {
            !(isDrawer && phase != "over") -> JsonNull
            indexed -> state.int("wi")?.let { JsonPrimitive(wordAt(lang, it)) } ?: JsonNull
            else -> state["word"] ?: JsonNull
        }
        val last = state.obj("last")
        return buildJsonObject {
            put("lang", if (indexed) lang else state.str("lang") ?: "de")
            put("round", round); put("rounds", ROUNDS); put("phase", phase)
            put("drawer", drawer); put("maxGuesses", MAX_GUESSES)
            put("choices", choices)
            put("word", word)
            put("pixels", state["pixels"] ?: JsonNull)
            put("guesses", state["guesses"] ?: JsonArray(emptyList()))
            put("scores", state["scores"] ?: JsonArray(emptyList()))
            // Das Wort der letzten Runde in der Sprache des Betrachters
            put("last", if (indexed && last != null) JsonObject(last.filterKeys { it != "wi" } + ("word" to JsonPrimitive(wordAt(lang, last.int("wi"))))) else last ?: JsonNull)
        }
    }
}
