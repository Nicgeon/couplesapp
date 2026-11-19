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

    /** Passt [ship] ins Feld? (Alle Felder innen.) */
    fun inBounds(ship: Ship): Boolean =
        ship.x in 0 until SIZE && ship.y in 0 until SIZE && (if (ship.horizontal) ship.x + ship.len else ship.y + ship.len) <= SIZE

    /** Die Flotte, in der das Schiff [index] durch [candidate] ersetzt ist; null, wenn es dort nicht passt (Rand oder ein anderes Schiff im Weg). */
    fun place(ships: List<Ship>, index: Int, candidate: Ship): List<Ship>? {
        if (index !in ships.indices || candidate.len != ships[index].len || !inBounds(candidate)) return null
        val others = ships.filterIndexed { i, _ -> i != index }.flatMap { it.cells }.toSet()
        if (candidate.cells.any { it in others }) return null
        return ships.mapIndexed { i, s -> if (i == index) candidate else s }
    }

    /** Das Schiff [index] um ([dx], [dy]) Felder verschoben; null, wenn es dort nicht passt. */
    fun shifted(ships: List<Ship>, index: Int, dx: Int, dy: Int): List<Ship>? {
        val s = ships.getOrNull(index) ?: return null
        return place(ships, index, s.copy(x = s.x + dx, y = s.y + dy))
    }

    /** Das Schiff [index] gedreht (Kopf bleibt, ragt es danach über den Rand, rückt es hinein); null, wenn es dann auf ein anderes trifft. */
    fun rotated(ships: List<Ship>, index: Int): List<Ship>? {
        val s = ships.getOrNull(index) ?: return null
        val h = !s.horizontal
        val turned = Ship(if (h) minOf(s.x, SIZE - s.len) else s.x, if (h) s.y else minOf(s.y, SIZE - s.len), s.len, h)
        return place(ships, index, turned)
    }

    /** Welches Schiff liegt auf dem Feld [cell]? */
    fun shipAt(ships: List<Ship>, cell: Int): Int? = ships.indexOfFirst { cell in it.cells }.takeIf { it >= 0 }

    /** Eine Flotte als Zahlen (für den gespeicherten Zustand): Spalte, Reihe, Länge und Richtung je Schiff in einer Zahl. */
    fun encode(ships: List<Ship>): List<Int> = ships.map { it.x or (it.y shl 4) or (it.len shl 8) or ((if (it.horizontal) 1 else 0) shl 12) }

    fun decode(codes: List<Int>): List<Ship> = codes.map { Ship(it and 15, (it shr 4) and 15, (it shr 8) and 15, (it shr 12) and 1 == 1) }

    fun toJson(ships: List<Ship>): JsonArray = JsonArray(ships.map { it.toJson() })

    fun parse(array: JsonElement?): List<Ship>? = (array as? JsonArray)?.map { e ->
        val o = e as? JsonObject ?: return null
        Ship(o.int("x") ?: return null, o.int("y") ?: return null, o.int("len") ?: return null, o.bool("h") ?: return null)
    }

    /** Felder → (Spalte, Reihe) als „B3“ für den Bildschirmleser. */
    fun cellName(cell: Int): String = "${'A' + cell % SIZE}${cell / SIZE + 1}"

    /** Nur der Buchstabe der Spalte („B“) und nur die Nummer der Reihe („3“) eines Feldes. */
    fun columnName(cell: Int): String = "${'A' + cell % SIZE}"
    fun rowName(cell: Int): String = "${cell / SIZE + 1}"

    /** Das erste Feld, auf das ich noch nicht geschossen habe: dort beginnt das Zielen mit den Knöpfen (Feld 0, wenn alles beschossen ist). */
    fun firstFree(shots: Set<Int>): Int = (0 until SIZE * SIZE).firstOrNull { it !in shots } ?: 0

    /**
     * Die Schüsse eines Zugs aus der Liste aller Schüsse einer Person (in der Reihenfolge, in der sie fielen; [shipCells] = die Felder,
     * auf die sie zielt): Wer trifft, schießt weiter, erst Wasser beendet den Zug. Läuft der Zug noch ([ongoing]), sind es die Treffer am Ende
     * der Liste; ist er vorbei, gehört das letzte Wasser dazu, samt der Treffer direkt davor.
     */
    fun turnShots(shots: List<Int>, shipCells: Set<Int>, ongoing: Boolean): List<Int> {
        if (shots.isEmpty()) return emptyList()
        var start = shots.size
        if (!ongoing && shots.last() !in shipCells) start-- // das Wasser, das den Zug beendet hat
        while (start > 0 && shots[start - 1] in shipCells) start--
        return shots.subList(start, shots.size)
    }

    /** Welche Chips der Flotte ([FLEET], in dieser Reihenfolge) als versenkt gelten: je versenktem Schiff das erste noch offene mit derselben Länge. */
    fun sunkPips(sunkLengths: List<Int>): List<Boolean> {
        val left = sunkLengths.toMutableList()
        return FLEET.map { len -> left.remove(len) }
    }

    /** Wie viele Treffer in Folge zuletzt fielen (die Serie, die gerade läuft). */
    fun trailingHits(hits: List<Boolean>): Int = hits.takeLastWhile { it }.size

    /**
     * Das freie Feld, das [from] am nächsten liegt (bei gleichem Abstand das erste in Lesereihenfolge), damit das Zielen nach einem Schuss dort
     * weitergeht statt wieder bei A1; ohne [from] das erste freie Feld.
     */
    fun nearFree(shots: Set<Int>, from: Int?): Int {
        if (from == null) return firstFree(shots)
        val fx = from % SIZE; val fy = from / SIZE
        fun dx(c: Int) = kotlin.math.abs(c % SIZE - fx)
        fun dy(c: Int) = kotlin.math.abs(c / SIZE - fy)
        return (0 until SIZE * SIZE).filter { it !in shots }.minWithOrNull(compareBy<Int>({ maxOf(dx(it), dy(it)) }, { dx(it) + dy(it) }, { it })) ?: firstFree(shots)
    }

    /** Das Zielfeld um [dx] Spalten und [dy] Reihen verschoben; am Rand bleibt es stehen. */
    fun aimMoved(cell: Int, dx: Int, dy: Int): Int {
        val x = (cell % SIZE + dx).coerceIn(0, SIZE - 1)
        val y = (cell / SIZE + dy).coerceIn(0, SIZE - 1)
        return y * SIZE + x
    }

    /** Was über ein Feld des Gegners bekannt ist: noch nicht beschossen, Wasser, Treffer oder Treffer auf ein inzwischen versenktes Schiff. */
    enum class AimState { FREE, MISS, HIT, SUNK }

    fun aimState(cell: Int, shots: Map<Int, Boolean>, sunkCells: Set<Int>): AimState = when {
        cell !in shots -> AimState.FREE
        shots[cell] != true -> AimState.MISS
        cell in sunkCells -> AimState.SUNK
        else -> AimState.HIT
    }
}
