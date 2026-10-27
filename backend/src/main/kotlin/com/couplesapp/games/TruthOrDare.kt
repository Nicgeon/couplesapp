package com.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

/**
 * Wahrheit oder Pflicht: ein Spiel ohne Sieger. Wer dran ist, wählt Wahrheit oder Pflicht (`{"type":"choose","pick":"truth"|"dare"}`), bekommt eine Karte
 * und sagt danach „erledigt“ oder „überspringen“ (`{"type":"done"}`, `{"type":"skip"}`, je Person höchstens dreimal). Dann ist die andere Person dran.
 * Wer genug hat, beendet das Spiel (`{"type":"end"}`). Alle Karten sind liebevoll gemeint; es gibt nichts, was man nicht ablehnen dürfte.
 *
 * Den Text der gezogenen Karte sieht nur, wer sie gezogen hat (`actor` im Zustand): Ein Pflicht kann eine Überraschung sein, und eine Frage liest die Person
 * der anderen vor. Die andere Person sieht die Art der Karte, aber keinen Text. Ist die Karte erledigt, steht der Text in `last` für beide; eine übersprungene
 * Karte bleibt für die andere Person geheim. Zustände ohne `actor` (Spiele von vor dieser Regel) zeigen die Karte weiter beiden.
 */
object TruthOrDare : GameEngine {
    override val kind = "truthdare"
    const val MAX_SKIPS = 3

    private fun deck(lang: String, type: String): List<String> = when {
        lang == "en" && type == "truth" -> WordLists.TRUTH_EN
        lang == "en" -> WordLists.DARE_EN
        type == "truth" -> WordLists.TRUTH_DE
        else -> WordLists.DARE_DE
    }

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        val lang = if (language == "en") "en" else "de"
        return Created(
            JsonObject(
                mapOf(
                    "lang" to JsonPrimitive(lang), "phase" to JsonPrimitive("choose"), "round" to JsonPrimitive(0), "card" to JsonNull,
                    "used" to intArray(emptyList()), "done" to intArray(listOf(0, 0)), "skips" to intArray(listOf(0, 0)), "last" to JsonNull
                )
            ),
            turn = rng.nextInt(2)
        )
    }

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val phase = state.str("phase") ?: return reject("Ungültiger Spielstand")
        val lang = state.str("lang") ?: "de"
        val round = state.int("round") ?: 0
        return when (move.str("type")) {
            "choose" -> {
                if (phase != "choose") return reject("Du hast schon gewählt")
                val type = move.str("pick")?.takeIf { it == "truth" || it == "dare" } ?: return reject("Ungültiger Zug")
                val cards = deck(lang, type)
                // Karten, die schon dran waren, kommen erst wieder, wenn alle durch sind (Schlüssel: Art und Nummer)
                val used = state.arr("used")?.mapNotNull { it.asInt() }?.toMutableList() ?: mutableListOf()
                val key = { i: Int -> (if (type == "truth") 0 else 1000) + i }
                var free = cards.indices.filter { key(it) !in used }
                if (free.isEmpty()) { used.removeAll { (it >= 1000) == (type == "dare") }; free = cards.indices.toList() }
                val pick = free.random(rng)
                used.add(key(pick))
                val card = JsonObject(mapOf("type" to JsonPrimitive(type), "text" to JsonPrimitive(cards[pick])))
                Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("do"), "card" to card, "actor" to JsonPrimitive(seat), "used" to intArray(used))), seat)
            }
            "done", "skip" -> {
                if (phase != "do") return reject("Erst eine Karte ziehen")
                val skipped = move.str("type") == "skip"
                val skips = state.ints("skips")?.toMutableList() ?: mutableListOf(0, 0)
                val done = state.ints("done")?.toMutableList() ?: mutableListOf(0, 0)
                if (skipped) {
                    if (skips[seat] >= MAX_SKIPS) return reject("Du hast schon dreimal übersprungen")
                    skips[seat] += 1
                } else done[seat] += 1
                val card = state.obj("card")
                val last = JsonObject(mapOf("type" to (card?.get("type") ?: JsonNull), "text" to (card?.get("text") ?: JsonNull), "seat" to JsonPrimitive(seat), "skipped" to JsonPrimitive(skipped)))
                Outcome.Applied(
                    JsonObject((state - "actor") + mapOf("phase" to JsonPrimitive("choose"), "card" to JsonNull, "round" to JsonPrimitive(round + 1), "done" to intArray(done), "skips" to intArray(skips), "last" to last)),
                    other(seat)
                )
            }
            "end" -> Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("over"))), null, GameResult(winner = null, cooperative = true))
            else -> reject("Ungültiger Zug")
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = buildJsonObject {
        val actor = state.int("actor")
        val card = state.obj("card")
        val last = state.obj("last")
        put("lang", state.str("lang") ?: "de")
        put("phase", state.str("phase") ?: "choose")
        put("round", state.int("round") ?: 0)
        put("maxSkips", MAX_SKIPS)
        // Die Art der Karte sieht die andere Person, den Text nicht
        put("card", if (card != null && actor != null && actor != seat) JsonObject(card.filterKeys { it != "text" } + ("hidden" to JsonPrimitive(true))) else state["card"] ?: JsonNull)
        put("done", state["done"] ?: JsonArray(emptyList()))
        put("skips", state["skips"] ?: JsonArray(emptyList()))
        // Eine übersprungene Karte bleibt für die andere Person geheim, eine erledigte ist danach kein Geheimnis mehr
        put("last", if (last != null && (last["skipped"] as? JsonPrimitive)?.booleanOrNull == true && last.int("seat") != seat) JsonObject(last.filterKeys { it != "text" } + ("hidden" to JsonPrimitive(true))) else last ?: JsonNull)
    }
}
