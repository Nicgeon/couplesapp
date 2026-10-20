package de.nicgeon.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/** Ein Schiff auf dem Feld: Kopf bei ([x], [y]), [len] Felder nach rechts oder unten. */
data class Ship(val x: Int, val y: Int, val len: Int, val horizontal: Boolean) {
    val cells: List<Int> get() = (0 until len).map { i -> if (horizontal) y * BattleshipRules.SIZE + x + i else (y + i) * BattleshipRules.SIZE + x }
    fun toJson() = JsonObject(mapOf("x" to JsonPrimitive(x), "y" to JsonPrimitive(y), "len" to JsonPrimitive(len), "h" to JsonPrimitive(horizontal)))
}

/** Die Regeln des Felds, wie der Server sie prüft: 10 × 10, Flotte 5, 4, 3, 3, 2, keine Überlappung. */
object BattleshipRules {
    const val SIZE = 10
    val FLEET = listOf(5, 4, 3, 3, 2)

    fun isValid(ships: List<Ship>): Boolean {
        if (ships.map { it.len }.sorted() != FLEET.sorted()) return false
        val used = HashSet<Int>()
        for (s in ships) {
            if (s.x !in 0 until SIZE || s.y !in 0 until SIZE) return false
            if ((if (s.horizontal) s.x + s.len else s.y + s.len) > SIZE) return false
            for (c in s.cells) if (!used.add(c)) return false
        }
        return true
    }

    /** Eine zufällige, gültige Flotte; Schiffe berühren sich nicht (das ist hübscher, der Server verlangt es nicht). */
    fun randomFleet(rng: Random): List<Ship> {
        repeat(200) {
            val placed = mutableListOf<Ship>()
            val blocked = HashSet<Int>()
            var ok = true
            for (len in FLEET) {
                var ship: Ship? = null
                repeat(100) {
                    if (ship != null) return@repeat
                    val h = rng.nextBoolean()
                    val x = rng.nextInt(if (h) SIZE - len + 1 else SIZE)
                    val y = rng.nextInt(if (h) SIZE else SIZE - len + 1)
                    val candidate = Ship(x, y, len, h)
                    if (candidate.cells.none { it in blocked }) ship = candidate
                }
                val s = ship ?: run { ok = false; null } ?: break
                placed += s
                for (c in s.cells) {
                    val cx = c % SIZE; val cy = c / SIZE
                    for (dx in -1..1) for (dy in -1..1) {
                        val nx = cx + dx; val ny = cy + dy
                        if (nx in 0 until SIZE && ny in 0 until SIZE) blocked += ny * SIZE + nx
                    }
                }
            }
            if (ok && isValid(placed)) return placed
        }
        // Rückfall, der immer passt: Schiffe untereinander in Zeilen 0, 2, 4, 6, 8
        return FLEET.mapIndexed { i, len -> Ship(0, i * 2, len, true) }
    }

    fun toJson(ships: List<Ship>): JsonArray = JsonArray(ships.map { it.toJson() })

    fun parse(array: JsonElement?): List<Ship>? = (array as? JsonArray)?.map { e ->
        val o = e as? JsonObject ?: return null
        Ship(o.int("x") ?: return null, o.int("y") ?: return null, o.int("len") ?: return null, o.bool("h") ?: return null)
    }

    /** Felder → (Spalte, Reihe) als „B3“ für den Bildschirmleser. */
    fun cellName(cell: Int): String = "${'A' + cell % SIZE}${cell / SIZE + 1}"
}
