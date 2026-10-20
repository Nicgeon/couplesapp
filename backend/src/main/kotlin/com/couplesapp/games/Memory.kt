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
 * Memory mit euren gemeinsamen Fotos (oder, wenn es zu wenige gibt, mit Symbolen). 8 Paare, ein Zug ist ein Aufdecken (`{"i": 0..15}`). Passen zwei Karten
 * zusammen, bleiben sie liegen und dieselbe Person deckt weiter auf; sonst bleiben beide offen, bis die andere Person ihre erste Karte wählt.
 * Welche Karte wo liegt, weiß nur der Server: Die App bekommt nur die Seite der aufgedeckten und gefundenen Karten.
 */
object Memory : GameEngine {
    override val kind = "memory"
    const val PAIRS = 8
    /** Mit weniger Fotos als Paaren spielt man mit den Symbolen. */
    const val MIN_PHOTOS = PAIRS
    /** Die Symbole des Ersatzspiels; die App kennt sie unter diesen Namen. */
    val SYMBOLS = listOf("heart", "star", "moon", "sun", "flower", "cat", "cake", "key")

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val photos = options.arr("photos")?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }?.distinct().orEmpty()
        val usePhotos = photos.size >= MIN_PHOTOS
        val faces = if (usePhotos) photos.shuffled(rng).take(PAIRS) else SYMBOLS
        val deck = (faces + faces).shuffled(rng)
        return Created(
            JsonObject(
                mapOf(
                    "deckKind" to JsonPrimitive(if (usePhotos) "photos" else "symbols"),
                    "deck" to JsonArray(deck.map { JsonPrimitive(it) }),
                    "matched" to JsonArray(List(deck.size) { JsonPrimitive(false) }),
                    "open" to intArray(emptyList()), "miss" to intArray(emptyList()), "scores" to intArray(listOf(0, 0))
                )
            ),
            turn = rng.nextInt(2)
        )
    }

    private fun deckOf(state: JsonObject): List<String>? = state.arr("deck")?.map { (it as? JsonPrimitive)?.content ?: return null }
    private fun matchedOf(state: JsonObject): List<Boolean>? = state.arr("matched")?.map { (it as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: return null }

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val deck = deckOf(state) ?: return reject("Ungültiger Spielstand")
        val matched = matchedOf(state)?.toMutableList() ?: return reject("Ungültiger Spielstand")
        val open = state.ints("open")?.toMutableList() ?: return reject("Ungültiger Spielstand")
        val scores = state.ints("scores")?.toMutableList() ?: return reject("Ungültiger Spielstand")
        val i = move.int("i") ?: return reject("Ungültiger Zug")
        if (i !in deck.indices) return reject("Ungültiger Zug")
        if (matched[i]) return reject("Diese Karte ist schon gefunden")
        if (i in open) return reject("Diese Karte ist schon aufgedeckt")

        fun result(open: List<Int>, miss: List<Int>, turn: Int?, end: GameResult? = null) = Outcome.Applied(
            JsonObject(state + mapOf("matched" to JsonArray(matched.map { JsonPrimitive(it) }), "open" to intArray(open), "miss" to intArray(miss), "scores" to intArray(scores))), turn, end
        )
        if (open.isEmpty()) {
            // Erste Karte: Was die Person davor verfehlt hat, wird wieder zugedeckt
            return result(listOf(i), emptyList(), seat)
        }
        val first = open[0]
        if (deck[first] == deck[i]) {
            matched[first] = true; matched[i] = true
            scores[seat] += 1
            if (matched.all { it }) {
                val winner = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
                return result(emptyList(), emptyList(), null, GameResult(winner))
            }
            return result(emptyList(), emptyList(), seat)
        }
        return result(emptyList(), listOf(first, i), other(seat))
    }

    override fun view(state: JsonObject, seat: Int): JsonObject {
        val deck = deckOf(state) ?: return state
        val matched = matchedOf(state) ?: return state
        val open = state.ints("open").orEmpty()
        val miss = state.ints("miss").orEmpty()
        val over = matched.all { it }
        return buildJsonObject {
            put("deckKind", state.str("deckKind") ?: "symbols")
            put("faces", JsonArray(deck.indices.map { i -> if (over || matched[i] || i in open || i in miss) JsonPrimitive(deck[i]) as JsonElement else JsonNull }))
            put("matched", JsonArray(matched.map { JsonPrimitive(it) }))
            put("open", intArray(open))
            put("miss", intArray(miss))
            put("scores", intArray(state.ints("scores") ?: listOf(0, 0)))
        }
    }
}
