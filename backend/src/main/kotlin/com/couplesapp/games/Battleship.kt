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
 * Schiffe versenken: 10 × 10, Flotte 5, 4, 3, 3, 2. Erst legt jede Person ihre Flotte fest (gleichzeitig, `{"type":"ready","ships":[{"x","y","len","h"}]}`),
 * dann wird abwechselnd geschossen (`{"type":"fire","x","y"}`); wer trifft, schießt gleich noch einmal. Wer alle Schiffe des anderen versenkt hat, gewinnt. Die Flotte des anderen bleibt geheim,
 * bis ein Schiff versenkt ist (dann liegt es offen) oder das Spiel zu Ende ist.
 */
object Battleship : GameEngine {
    override val kind = "battleship"
    const val SIZE = 10
    val FLEET = listOf(5, 4, 3, 3, 2)

    data class Ship(val x: Int, val y: Int, val len: Int, val horizontal: Boolean) {
        val cells: List<Int> get() = (0 until len).map { i -> if (horizontal) y * SIZE + x + i else (y + i) * SIZE + x }
        fun toJson() = buildJsonObject { put("x", x); put("y", y); put("len", len); put("h", horizontal) }
    }

    private fun shipOf(e: JsonElement): Ship? {
        val o = e as? JsonObject ?: return null
        val h = (o["h"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toBooleanStrictOrNull() ?: return null
        return Ship(o.int("x") ?: return null, o.int("y") ?: return null, o.int("len") ?: return null, h)
    }

    /** Prüft eine Flotte: genau die Schiffe der Flotte, alle im Feld, keines auf dem anderen. Null bei einem Fehler. */
    internal fun validFleet(ships: List<Ship>): Boolean {
        if (ships.map { it.len }.sorted() != FLEET.sorted()) return false
        val used = HashSet<Int>()
        for (s in ships) {
            if (s.x !in 0 until SIZE || s.y !in 0 until SIZE) return false
            val endX = if (s.horizontal) s.x + s.len - 1 else s.x
            val endY = if (s.horizontal) s.y else s.y + s.len - 1
            if (endX >= SIZE || endY >= SIZE) return false
            for (c in s.cells) if (!used.add(c)) return false
        }
        return true
    }

    private fun fleetOf(state: JsonObject, seat: Int): List<Ship>? = state.arr("fleets")?.getOrNull(seat)?.let { (it as? JsonArray)?.map { s -> shipOf(s) ?: return null } }
    private fun shotsOf(state: JsonObject, seat: Int): List<Int> = (state.arr("shots")?.getOrNull(seat) as? JsonArray)?.mapNotNull { it.asInt() } ?: emptyList()

    /** Ein Schiff gilt als versenkt, wenn alle seine Felder getroffen sind. */
    internal fun sunk(fleet: List<Ship>, shots: Collection<Int>): List<Ship> = fleet.filter { s -> s.cells.all { it in shots } }

    override fun create(options: JsonObject, language: String, rng: Random): Created = Created(
        JsonObject(mapOf("phase" to JsonPrimitive("setup"), "fleets" to JsonArray(listOf(JsonNull, JsonNull)), "shots" to JsonArray(listOf(intArray(emptyList()), intArray(emptyList()))))),
        turn = null
    )

    override fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        val phase = state.str("phase") ?: return reject("Ungültiger Spielstand")
        return when (move.str("type")) {
            "ready" -> if (phase != "setup") reject("Die Flotten stehen schon") else ready(state, seat, move, rng)
            "fire" -> if (phase != "battle") reject("Erst müssen beide ihre Flotte festlegen") else fire(state, seat, move)
            else -> reject("Ungültiger Zug")
        }
    }

    private fun ready(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome {
        if (fleetOf(state, seat) != null) return reject("Deine Flotte steht schon")
        val ships = move.arr("ships")?.map { shipOf(it) ?: return reject("Ungültige Flotte") } ?: return reject("Ungültige Flotte")
        if (!validFleet(ships)) return reject("Ungültige Flotte")
        val fleets = (0..1).map { if (it == seat) JsonArray(ships.map { s -> s.toJson() }) else (state.arr("fleets")?.getOrNull(it) ?: JsonNull) }
        val bothReady = fleets.all { it !is JsonNull }
        val next = JsonObject(state + mapOf("fleets" to JsonArray(fleets), "phase" to JsonPrimitive(if (bothReady) "battle" else "setup")))
        return Outcome.Applied(next, if (bothReady) rng.nextInt(2) else other(seat))
    }

    private fun fire(state: JsonObject, seat: Int, move: JsonObject): Outcome {
        val x = move.int("x") ?: return reject("Ungültiger Zug")
        val y = move.int("y") ?: return reject("Ungültiger Zug")
        if (x !in 0 until SIZE || y !in 0 until SIZE) return reject("Ungültiger Zug")
        val cell = y * SIZE + x
        val mine = shotsOf(state, seat)
        if (cell in mine) return reject("Dorthin hast du schon geschossen")
        val enemy = fleetOf(state, other(seat)) ?: return reject("Ungültiger Spielstand")
        val shots = mine + cell
        val shotsJson = (0..1).map { if (it == seat) intArray(shots) else intArray(shotsOf(state, it)) }
        val all = sunk(enemy, shots).size == enemy.size
        val next = JsonObject(state + mapOf("shots" to JsonArray(shotsJson), "last" to JsonPrimitive(cell)) + if (all) mapOf("winner" to JsonPrimitive(seat), "phase" to JsonPrimitive("over")) else emptyMap())
        // Ein Treffer gibt einen weiteren Schuss; erst Wasser gibt den Zug ab
        val hit = enemy.any { cell in it.cells }
        return if (all) Outcome.Applied(next, null, GameResult(winner = seat)) else Outcome.Applied(next, if (hit) seat else other(seat))
    }

    override fun view(state: JsonObject, seat: Int): JsonObject {
        val over = state.str("phase") == "over"
        val mine = fleetOf(state, seat)
        val enemy = fleetOf(state, other(seat))
        val myShots = shotsOf(state, seat)
        val theirShots = shotsOf(state, other(seat))
        val sunkEnemy = if (enemy != null) sunk(enemy, myShots) else emptyList()
        val enemyCells = enemy?.flatMap { it.cells }?.toSet() ?: emptySet()
        return buildJsonObject {
            put("phase", state.str("phase") ?: "setup")
            put("size", SIZE)
            put("fleet", JsonArray(FLEET.map { JsonPrimitive(it) }))
            put("ready", JsonArray(listOf(fleetOf(state, 0) != null, fleetOf(state, 1) != null).map { JsonPrimitive(it) }))
            put("myShips", mine?.let { JsonArray(it.map { s -> s.toJson() }) } ?: JsonNull)
            // Meine Schüsse mit Ergebnis: 0 Wasser, 1 Treffer (ohne die Lage des Schiffs zu verraten)
            put("myShots", JsonArray(myShots.map { c -> buildJsonObject { put("cell", c); put("hit", c in enemyCells) } }))
            put("theirShots", intArray(theirShots))
            put("sunk", JsonArray(sunkEnemy.map { it.toJson() }))
            put("enemyShips", if (over && enemy != null) JsonArray(enemy.map { it.toJson() }) else JsonNull)
            state["winner"]?.let { put("winner", it) }
            state["last"]?.let { put("last", it) }
        }
    }
}
