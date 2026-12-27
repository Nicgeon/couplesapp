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
 *
 * Sprache: Der Zustand hält nur die Nummer der Karte (`card.i`; die deutschen und englischen Listen haben dieselben Karten an derselben Stelle), den Text setzt
 * [view] in der App-Sprache des Betrachters ein. Partien von vor dieser Fassung (ohne `v`) tragen den Text der Karte selbst und bleiben, wie sie sind.
 */
object TruthOrDare : GameEngine {
    override val kind = "truthdare"
    const val MAX_SKIPS = 3

    private fun indexed(state: JsonObject) = state.int("v") == INDEXED_STATE

    private fun deck(lang: String, type: String): List<String> = when {
        lang == "en" && type == "truth" -> WordLists.TRUTH_EN
        lang == "en" -> WordLists.DARE_EN
        type == "truth" -> WordLists.TRUTH_DE
        else -> WordLists.DARE_DE
    }

    override fun create(options: JsonObject, language: String, rng: Random): Created {
        return Created(
            JsonObject(
                mapOf(
                    "v" to JsonPrimitive(INDEXED_STATE), "phase" to JsonPrimitive("choose"), "round" to JsonPrimitive(0), "card" to JsonNull,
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
                val card = JsonObject(mapOf("type" to JsonPrimitive(type), if (indexed(state)) "i" to JsonPrimitive(pick) else "text" to JsonPrimitive(cards[pick])))
                // turn = null: In der "do"-Phase dürfen beide ziehen – die aktive Person überspringt, die andere bestätigt „Geschafft“
                Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("do"), "card" to card, "actor" to JsonPrimitive(seat), "used" to intArray(used))), null)
            }
            "done", "skip" -> {
                if (phase != "do") return reject("Erst eine Karte ziehen")
                // Wer die Karte gezogen hat, ist die aktive Person; alte Partien ohne actor behandeln den Ziehenden als aktiv
                val actor = state.int("actor") ?: seat
                val skipped = move.str("type") == "skip"
                // Überspringen darf nur die aktive Person selbst; „Geschafft“ bestätigt nur die andere
                if (skipped && seat != actor) return reject("Überspringen kann nur, wer die Karte gezogen hat")
                if (!skipped && seat == actor) return reject("Ob du es geschafft hast, bestätigt die andere Person")
                val skips = state.ints("skips")?.toMutableList() ?: mutableListOf(0, 0)
                val done = state.ints("done")?.toMutableList() ?: mutableListOf(0, 0)
                if (skipped) {
                    if (skips[actor] >= MAX_SKIPS) return reject("Du hast schon dreimal übersprungen")
                    skips[actor] += 1
                } else done[actor] += 1
                val card = state.obj("card")
                val face = if (indexed(state)) "i" else "text"
                val last = JsonObject(mapOf("type" to (card?.get("type") ?: JsonNull), face to (card?.get(face) ?: JsonNull), "seat" to JsonPrimitive(actor), "skipped" to JsonPrimitive(skipped)))
                // Als Nächstes wählt die andere Person (nicht die, die gerade bestätigt hat)
                Outcome.Applied(
                    JsonObject((state - "actor") + mapOf("phase" to JsonPrimitive("choose"), "card" to JsonNull, "round" to JsonPrimitive(round + 1), "done" to intArray(done), "skips" to intArray(skips), "last" to last)),
                    other(actor)
                )
            }
            "end" -> Outcome.Applied(JsonObject(state + mapOf("phase" to JsonPrimitive("over"))), null, GameResult(winner = null, cooperative = true))
            else -> reject("Ungültiger Zug")
        }
    }

    override fun view(state: JsonObject, seat: Int): JsonObject = view(state, seat, state.str("lang") ?: "de")

    /** Eine Karte mit Nummer wird zu einer mit Text in [lang]; Karten der älteren Fassung tragen ihren Text schon. */
    private fun withText(card: JsonObject?, lang: String): JsonObject? {
        val index = card?.int("i") ?: return card
        val type = card.str("type") ?: return card
        return JsonObject(card.filterKeys { it != "i" } + ("text" to JsonPrimitive(deck(lang, type).getOrElse(index) { "" })))
    }

    override fun view(state: JsonObject, seat: Int, language: String): JsonObject = buildJsonObject {
        val lang = gameLanguage(language)
        val actor = state.int("actor")
        val card = withText(state.obj("card"), lang)
        val last = withText(state.obj("last"), lang)
        put("lang", if (indexed(state)) lang else state.str("lang") ?: "de")
        put("phase", state.str("phase") ?: "choose")
        put("round", state.int("round") ?: 0)
        put("maxSkips", MAX_SKIPS)
        // Wer die Karte gezogen hat, sieht die App, um die richtigen Knöpfe zu zeigen (überspringen vs. bestätigen)
        if (actor != null) put("actor", JsonPrimitive(actor))
        // Karten sind für beide sichtbar, damit sich niemand etwas ausdenkt; nur als geheim markierte (z. B. „ich rate, was du malst“) bleiben für die andere Person verborgen
        val rawCard = state.obj("card")
        val secret = rawCard != null && rawCard.str("type") == "dare" && rawCard.int("i")?.let { it in WordLists.DARE_HIDDEN } == true
        put("card", if (card != null && secret && actor != null && actor != seat) JsonObject(card.filterKeys { it != "text" } + ("hidden" to JsonPrimitive(true))) else card ?: JsonNull)
        put("done", state["done"] ?: JsonArray(emptyList()))
        put("skips", state["skips"] ?: JsonArray(emptyList()))
        // Die zuletzt gespielte Karte ist für beide lesbar (nach dem Zug ist nichts mehr geheim)
        put("last", last ?: JsonNull)
    }
}
