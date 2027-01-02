package de.nicgeon.couplesapp.pet

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import de.nicgeon.couplesapp.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

// Wo die Haustiere in der Wohnung sind (Entwurf „Mehrere Haustiere“): zwölf feste Plätze in Wohnzimmer und Küche, dazwischen feste Wege. Je Platz ein Tier; ab und
// zu läuft eines zufällig zu einem freien Nachbarplatz, auch durch die Tür, und manchmal verabreden sich zwei zum Spielen. Alles hier ist rein (Zeit und Zufall
// kommen von außen) und getestet (`PetSpotsTest`), gezeichnet wird in `home/PetsInRooms.kt`. Jedes Telefon würfelt für sich, der Server weiß davon nichts.

/** Ein Platz: Raum (0 Wohnzimmer, 1 Küche), Mitte der Pfoten und Größe in Entwurfskoordinaten (390 × 768). [high] = nur für Katzen. */
enum class PetSpot(val room: Int, val x: Float, val y: Float, val size: Float, @StringRes val label: Int, val high: Boolean = false) {
    CHAIR(0, 312f, 557f, 100f, R.string.pet_spot_chair),
    SILL(0, 108f, 353f, 60f, R.string.pet_spot_sill, high = true),
    HALL(0, 200f, 628f, 80f, R.string.pet_spot_door),
    RUG_MID(0, 210f, 736f, 100f, R.string.pet_spot_rug),
    RUG_RIGHT(0, 306f, 724f, 92f, R.string.pet_spot_rug),
    KITCHEN_DOOR(1, 200f, 622f, 74f, R.string.pet_spot_door),
    FRIDGE(1, 70f, 618f, 74f, R.string.pet_spot_fridge),
    COUNTER(1, 345f, 618f, 72f, R.string.pet_spot_counter),
    TABLE_LEFT(1, 112f, 750f, 96f, R.string.pet_spot_table),
    TABLE_RIGHT(1, 270f, 750f, 96f, R.string.pet_spot_table),
    FRIDGE_TOP(1, 100f, 276f, 48f, R.string.pet_spot_fridge_top, high = true),
    COUNTER_TOP(1, 314f, 464f, 52f, R.string.pet_spot_counter_top, high = true)
}

enum class WayKind { WALK, JUMP, DOOR }

/** Ein Weg zwischen zwei Plätzen, in beide Richtungen; [via] sind Punkte dazwischen (um den Stuhl herum). */
class PetWay(val a: PetSpot, val b: PetSpot, val kind: WayKind = WayKind.WALK, val via: List<Offset> = emptyList())

/** Was die Logik über ein Tier wissen muss. [stays] = es bleibt, wo es ist (müde oder gerade gefüttert, bespielt oder gestreichelt). */
data class PetGuest(val id: String, val cat: Boolean, val stays: Boolean = false)

/** Wo ein Tier ist: auf [spot], oder unterwegs nach [to] seit [start] für [duration] Millisekunden. Ab [nextAt] mag es wieder los. */
data class PetAt(val id: String, val spot: PetSpot, val to: PetSpot? = null, val start: Long = 0, val duration: Long = 0, val nextAt: Long = 0, val left: Boolean = false) {
    val walking: Boolean get() = to != null
}

/** Zwei Tiere spielen miteinander, [left] auf dem linken und [right] auf dem rechten Platz des Paars. */
data class PetPlay(val left: String, val right: String, val start: Long, val until: Long)

/** Zwei Tiere sind zum Spielen verabredet und gehen zu ihren Plätzen; wird bis [until] nichts daraus, lassen sie es. */
data class PetDate(val a: String, val spotA: PetSpot, val b: String, val spotB: PetSpot, val until: Long)

data class PetHome(
    val at: List<PetAt> = emptyList(), val play: PetPlay? = null, val date: PetDate? = null, val nextPlayAt: Long = 0, val swapAt: Long = 0
) {
    fun of(id: String): PetAt? = at.firstOrNull { it.id == id }
    fun inPlay(id: String): Boolean = play != null && (play.left == id || play.right == id)
    val busy: Boolean get() = play != null || at.any { it.walking }
}

/**
 * Die Haltung in einem Augenblick des Sprungs, von 0 bis 1: [crouch] geduckt (vor dem Absprung und beim Landen), [air] in der Luft, [front] Vorderbeine nach vorn und
 * [hind] Hinterbeine nach hinten gestreckt; [tilt] ist die Neigung des Rumpfs in Grad (negativ = Nase nach oben).
 */
data class PetJump(val crouch: Float = 0f, val air: Float = 0f, val front: Float = 0f, val hind: Float = 0f, val tilt: Float = 0f)

/**
 * Ein Augenblick: Pfoten und Größe in Entwurfskoordinaten, Blick, Höhe über dem Boden, Schrittphase (null = steht), ob es gerade durch die Türöffnung verschwindet und
 * beim Springen die Haltung.
 */
data class PetFrame(
    val room: Int, val x: Float, val y: Float, val size: Float, val left: Boolean = false, val lift: Float = 0f, val step: Float? = null, val inDoor: Boolean = false,
    val jump: PetJump? = null
)

/** Der Ball beim gemeinsamen Spielen (Entwurfskoordinaten) mit seiner Drehung in Grad. */
data class BallFrame(val x: Float, val y: Float, val rot: Float)

object PetSpots {
    val WAYS: List<PetWay> = listOf(
        PetWay(PetSpot.RUG_MID, PetSpot.RUG_RIGHT),
        PetWay(PetSpot.RUG_RIGHT, PetSpot.CHAIR, WayKind.JUMP),
        PetWay(PetSpot.HALL, PetSpot.RUG_MID),
        PetWay(PetSpot.HALL, PetSpot.RUG_RIGHT),
        PetWay(PetSpot.SILL, PetSpot.HALL, WayKind.JUMP),
        PetWay(PetSpot.HALL, PetSpot.KITCHEN_DOOR, WayKind.DOOR),
        PetWay(PetSpot.KITCHEN_DOOR, PetSpot.FRIDGE),
        PetWay(PetSpot.KITCHEN_DOOR, PetSpot.COUNTER),
        PetWay(PetSpot.FRIDGE, PetSpot.TABLE_LEFT, via = listOf(Offset(26f, 662f), Offset(34f, 736f))),
        PetWay(PetSpot.TABLE_LEFT, PetSpot.TABLE_RIGHT),
        PetWay(PetSpot.TABLE_RIGHT, PetSpot.COUNTER, via = listOf(Offset(364f, 738f), Offset(372f, 664f))),
        PetWay(PetSpot.FRIDGE, PetSpot.FRIDGE_TOP, WayKind.JUMP),
        PetWay(PetSpot.COUNTER, PetSpot.COUNTER_TOP, WayKind.JUMP)
    )

    /** Nebeneinander liegende Plätze, auf denen zwei miteinander spielen (links, rechts). */
    val PLAY_PAIRS: List<Pair<PetSpot, PetSpot>> = listOf(PetSpot.RUG_MID to PetSpot.RUG_RIGHT, PetSpot.TABLE_LEFT to PetSpot.TABLE_RIGHT)

    /** Liegen Überraschungen auf dem Teppich, bleibt er frei. */
    val GIFT_BLOCKED: Set<PetSpot> = setOf(PetSpot.RUG_MID, PetSpot.RUG_RIGHT)

    /** In dieser Reihenfolge füllt sich die Wohnung: erst der Sessel, dann der Teppich, dann abwechselnd die Küche. Hohe Plätze kommen für Katzen dazwischen. */
    private val FILL = listOf(
        PetSpot.CHAIR, PetSpot.RUG_MID, PetSpot.TABLE_LEFT, PetSpot.SILL, PetSpot.COUNTER, PetSpot.FRIDGE_TOP, PetSpot.RUG_RIGHT, PetSpot.TABLE_RIGHT,
        PetSpot.COUNTER_TOP, PetSpot.FRIDGE, PetSpot.HALL, PetSpot.KITCHEN_DOOR
    )

    /**
     * Die Reihenfolge für [seed]: 0 ist die feste ([FILL]), sonst gewürfelt. Vorn stehen immer zwei Plätze im Wohnzimmer, damit das erste Tier zu sehen ist, wenn man
     * die App öffnet (auch ein Hund, für den ein hoher Platz ausfällt); die beiden Plätze an der Tür kommen für weitere Tiere zuletzt.
     */
    private fun order(seed: Int, blocked: Set<PetSpot>): List<PetSpot> {
        val free = FILL.filter { it !in blocked }
        if (seed == 0) return free
        val mixed = free.shuffled(Random(seed))
        val first = mixed.filter { it.room == 0 }.take(2)
        return first + (mixed - first.toSet()).sortedBy { it == PetSpot.HALL || it == PetSpot.KITCHEN_DOOR }
    }

    private const val REST_MIN = 20_000L
    private const val REST_MAX = 60_000L
    /** So oft tauscht ein wartendes Tier mit einem im anderen Raum, wenn alle Plätze belegt sind. */
    private const val SWAP_EVERY = 45_000L
    private const val DATE_WAIT = 60_000L
    private const val PLAY_PAUSE_MIN = 60_000L
    private const val PLAY_PAUSE_MAX = 150_000L
    const val PLAY_BALL_MS = 9_600L
    const val PLAY_CHASE_MS = 6_400L
    const val PLAY_END_MS = 2_400L
    const val PLAY_MS = PLAY_BALL_MS + PLAY_CHASE_MS + PLAY_END_MS

    /** Darf das Tier dorthin? Hohe Plätze sind nur etwas für Katzen, Hunde bleiben unten. */
    fun allowed(spot: PetSpot, guest: PetGuest): Boolean = guest.cat || !spot.high

    fun neighbours(spot: PetSpot): List<PetSpot> = WAYS.mapNotNull { if (it.a == spot) it.b else if (it.b == spot) it.a else null }

    private fun rest(rnd: Random) = rnd.nextLong(REST_MIN, REST_MAX)

    /**
     * Die Tiere in der Reihenfolge des Einzugs auf ihre Plätze verteilen, für denselben [seed] immer gleich: 0 ist die feste Verteilung (das erste in den Sessel), jede
     * andere Zahl würfelt eine eigene, bei der das erste Tier im Wohnzimmer ist. Sind es mehr Tiere als Plätze, beginnt die Reihe
     * mit [turn] an einer anderen Stelle, damit sich alle abwechseln. Findet ein Hund unten nichts mehr, macht ihm eine Katze Platz und springt nach oben.
     */
    fun settle(guests: List<PetGuest>, blocked: Set<PetSpot> = emptySet(), now: Long = 0, rnd: Random = Random(0), turn: Int = 0, seed: Int = 0): PetHome {
        val spots = order(seed, blocked)
        val order = if (guests.size > spots.size) guests.indices.map { guests[(it + turn.mod(guests.size)) % guests.size] } else guests
        val taken = LinkedHashMap<PetSpot, PetGuest>()
        for (g in order) {
            val free = spots.firstOrNull { it !in taken && allowed(it, g) }
            if (free != null) { taken[free] = g; continue }
            val high = spots.firstOrNull { it.high && it !in taken } ?: continue
            val cat = taken.entries.lastOrNull { !it.key.high && it.value.cat } ?: continue
            val low = cat.key
            taken[high] = cat.value
            taken[low] = g
        }
        return PetHome(
            guests.mapNotNull { g -> taken.entries.firstOrNull { it.value.id == g.id }?.let { PetAt(g.id, it.key, nextAt = now + rest(rnd)) } },
            nextPlayAt = now + rnd.nextLong(12_000, 30_000), swapAt = now + SWAP_EVERY
        )
    }

    /**
     * Der Stand zur Zeit [now]. [room] ist der Raum, den man gerade sieht: Getauscht wird bei Überfüllung nur im anderen, damit nie ein Tier vor den Augen
     * verschwindet. Es läuft immer nur eines gleichzeitig, und der Platz, zu dem es will, ist schon vergeben: so treffen sich nie zwei am selben Ort.
     */
    fun step(home: PetHome, guests: List<PetGuest>, blocked: Set<PetSpot>, now: Long, rnd: Random, room: Int): PetHome {
        val byId = guests.associateBy { it.id }
        if (home.at.isEmpty()) return settle(guests, blocked, now, rnd)
        var h = home.copy(at = home.at.filter { it.id in byId }.map { p ->
            // Angekommen: stehen bleiben und ausruhen
            if (p.to != null && now >= p.start + p.duration) PetAt(p.id, p.to, nextAt = now + rest(rnd), left = p.left) else p
        })

        // Ein Tier, dessen Platz jetzt gesperrt ist (Paket auf dem Teppich) oder das dort nicht hindarf (Tierart geändert), sucht sich gleich einen anderen
        for (p in h.at) if (!p.walking && (p.spot in blocked || !allowed(p.spot, byId.getValue(p.id)))) {
            val free = freeSpots(h, blocked).firstOrNull { allowed(it, byId.getValue(p.id)) }
            h = if (free == null) h.copy(at = h.at - p) else h.put(p.copy(spot = free, nextAt = now + rest(rnd)))
        }
        // Neu dazugekommene (eingezogen, zurückgelockt) nehmen einen freien Platz
        for (g in guests) if (h.of(g.id) == null) {
            val free = freeSpots(h, blocked).firstOrNull { allowed(it, g) } ?: continue
            h = h.copy(at = h.at + PetAt(g.id, free, nextAt = now + rest(rnd)))
        }

        // Spielen: zu Ende, abgebrochen, oder es geht los
        h.play?.let { p ->
            val stopped = listOf(p.left, p.right).any { byId[it]?.stays != false || h.of(it)?.walking != false }
            // Musste eines weg (ein Paket liegt jetzt auf dem Teppich), sitzen sie nicht mehr nebeneinander: dann ist das Spiel vorbei
            val apart = (h.of(p.left)?.spot to h.of(p.right)?.spot) !in PLAY_PAIRS
            if (now >= p.until || stopped || apart) {
                h = h.copy(play = null, nextPlayAt = now + rnd.nextLong(PLAY_PAUSE_MIN, PLAY_PAUSE_MAX), at = h.at.map { if (it.id == p.left || it.id == p.right) it.copy(nextAt = now + rest(rnd)) else it })
            }
        }
        h.date?.let { d ->
            val broken = now >= d.until || d.spotA in blocked || d.spotB in blocked || listOf(d.a, d.b).any { h.of(it) == null || byId[it]?.stays != false }
            if (broken) h = h.copy(date = null, nextPlayAt = now + rnd.nextLong(PLAY_PAUSE_MIN / 2, PLAY_PAUSE_MAX / 2))
        }
        if (h.play == null && now >= h.nextPlayAt) {
            val pair = PLAY_PAIRS.firstNotNullOfOrNull { (l, r) ->
                val a = h.at.firstOrNull { it.spot == l && !it.walking }; val b = h.at.firstOrNull { it.spot == r && !it.walking }
                if (a != null && b != null && !byId.getValue(a.id).stays && !byId.getValue(b.id).stays) a to b else null
            }
            if (pair != null) h = h.copy(play = PetPlay(pair.first.id, pair.second.id, now, now + PLAY_MS), date = null)
            else if (h.date == null) h = h.copy(date = invite(h, byId, blocked, now, rnd, room), nextPlayAt = now)
        }

        // Loslaufen: erst die Verabredeten, sonst jemand, der ausgeruht ist
        if (h.at.none { it.walking }) {
            val date = h.date
            val waiting = if (date == null) null else listOf(date.a to date.spotA, date.b to date.spotB).firstNotNullOfOrNull { (id, goal) ->
                val p = h.of(id) ?: return@firstNotNullOfOrNull null
                if (p.spot == goal) null else hop(h, byId.getValue(id), p.spot, goal, blocked)?.let { p to it }
            }
            if (waiting != null) h = h.put(start(waiting.first, waiting.second, now))
            else {
                val ready = h.at.filter { p -> p.nextAt <= now && !h.inPlay(p.id) && p.id != date?.a && p.id != date?.b }
                val p = if (ready.isEmpty()) null else ready[rnd.nextInt(ready.size)]
                if (p != null) {
                    val guest = byId.getValue(p.id)
                    val free = neighbours(p.spot).filter { it !in blocked && allowed(it, guest) && h.at.none { o -> o.spot == it || o.to == it } }
                    h = h.put(if (guest.stays || free.isEmpty()) p.copy(nextAt = now + rest(rnd) / 2) else start(p, free[rnd.nextInt(free.size)], now))
                }
            }
        }

        // Mehr Tiere als Plätze: Im Raum, den gerade niemand sieht, wechseln sie sich ab
        if (now >= h.swapAt) {
            h = h.copy(swapAt = now + SWAP_EVERY)
            val out = guests.filter { h.of(it.id) == null }
            if (out.isNotEmpty()) {
                val next = out[rnd.nextInt(out.size)]
                val leaving = h.at.filter { p -> p.spot.room != room && !p.walking && !h.inPlay(p.id) && p.id != h.date?.a && p.id != h.date?.b && allowed(p.spot, next) }
                if (leaving.isNotEmpty()) {
                    val p = leaving[rnd.nextInt(leaving.size)]
                    h = h.copy(at = h.at - p + PetAt(next.id, p.spot, nextAt = now + rest(rnd)))
                }
            }
        }
        return h
    }

    /** Wann der nächste Schritt fällig ist, solange nichts läuft (sonst zeichnet sich jedes Bild neu). */
    fun nextEvent(h: PetHome, now: Long): Long {
        val times = h.at.map { it.nextAt } + h.nextPlayAt + h.swapAt + listOfNotNull(h.date?.until)
        return times.filter { it > now }.minOrNull() ?: (now + 1_000)
    }

    private fun PetHome.put(p: PetAt) = copy(at = at.map { if (it.id == p.id) p else it })

    private fun freeSpots(h: PetHome, blocked: Set<PetSpot>) = FILL.filter { s -> s !in blocked && h.at.none { it.spot == s || it.to == s } }

    private fun invite(h: PetHome, byId: Map<String, PetGuest>, blocked: Set<PetSpot>, now: Long, rnd: Random, room: Int): PetDate? {
        val able = h.at.filter { !byId.getValue(it.id).stays }.shuffled(rnd)
        if (able.size < 2) return null
        val (a, b) = able[0] to able[1]
        // Am liebsten dort, wo man gerade hinsieht; die beiden Plätze dürfen höchstens von ihnen selbst besetzt sein
        val pair = PLAY_PAIRS.sortedBy { if (it.first.room == room) 0 else 1 }.firstOrNull { (l, r) ->
            l !in blocked && r !in blocked && h.at.none { p -> p.id != a.id && p.id != b.id && (p.spot == l || p.spot == r || p.to == l || p.to == r) }
        } ?: return null
        val swap = a.spot == pair.second || b.spot == pair.first
        val (l, r) = if (swap) b to a else a to b
        return PetDate(l.id, pair.first, r.id, pair.second, now + DATE_WAIT)
    }

    /** Der nächste Platz auf dem kürzesten freien Weg von [from] nach [goal]; null, solange keiner frei ist. */
    internal fun hop(h: PetHome, guest: PetGuest, from: PetSpot, goal: PetSpot, blocked: Set<PetSpot>): PetSpot? {
        fun open(s: PetSpot) = s !in blocked && allowed(s, guest) && h.at.none { it.id != guest.id && (it.spot == s || it.to == s) }
        if (!open(goal)) return null
        val before = HashMap<PetSpot, PetSpot>()
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val s = queue.removeFirst()
            if (s == goal) {
                var step = goal
                while (before[step] != from) step = before[step] ?: return null
                return step
            }
            for (n in neighbours(s)) if (n != from && n !in before && open(n)) { before[n] = s; queue += n }
        }
        return null
    }

    fun way(from: PetSpot, to: PetSpot): PetWay? = WAYS.firstOrNull { (it.a == from && it.b == to) || (it.a == to && it.b == from) }

    private fun points(from: PetSpot, to: PetSpot): List<Offset> {
        val w = way(from, to)
        val via = w?.via.orEmpty().let { if (w != null && w.a == from) it else it.reversed() }
        return listOf(Offset(from.x, from.y)) + via + Offset(to.x, to.y)
    }

    private fun length(points: List<Offset>) = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

    private fun start(p: PetAt, to: PetSpot, now: Long): PetAt {
        val ms = when (way(p.spot, to)?.kind) {
            // Ducken, fliegen, nachfedern: je höher, desto etwas länger
            WayKind.JUMP -> JUMP_MS + abs(to.y - p.spot.y).toLong()
            WayKind.DOOR -> 3_200L
            else -> (length(points(p.spot, to)) / WALK_SPEED * 1000f).toLong()
        }
        return p.copy(to = to, start = now, duration = ms)
    }

    private const val WALK_SPEED = 62f
    private const val JUMP_MS = 1_150L
    /** Teile des Sprungs: bis hierhin duckt es sich, ab dort ist es gelandet und federt nach. */
    private const val JUMP_OFF = 0.26f
    private const val JUMP_DOWN = 0.74f
    /** So weit kommt ein Tier mit einem Schrittpaar. */
    private const val STRIDE = 46f

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    /** Schwelle der Tür und wie weit das Tier dahinter zur Seite geht, bis es hinter der Zarge verschwunden ist (Türöffnung x 158 bis 238, Fuß bei y 566). */
    private const val DOOR_CX = 200f
    private const val DOOR_FOOT = 564f
    private const val DOOR_ASIDE = 74f
    private const val DOOR_SIZE = 62f

    /** Der Teil des Flugs, der beim Fortschritt [f] des Sprungs vorbei ist: 0 beim Ducken, 1 nach dem Landen. */
    private fun flight(f: Float) = ((f - JUMP_OFF) / (JUMP_DOWN - JUMP_OFF)).coerceIn(0f, 1f)

    private fun smooth(from: Float, to: Float, v: Float) = ((v - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    /** Die Haltung beim Fortschritt [f] (0 bis 1) des Sprungs: ducken, strecken, die Beine anziehen, landen und nachfedern; hinauf und hinunter verschieden. */
    fun jumpPose(from: PetSpot, to: PetSpot, f: Float): PetJump {
        val g = flight(f)
        val up = to.y < from.y
        val crouch = if (f < JUMP_OFF) smooth(0f, JUMP_OFF * 0.7f, f) * (1f - smooth(JUMP_OFF * 0.75f, JUMP_OFF, f))
            // Hinunter federt es tiefer ein als hinauf
            else smooth(JUMP_DOWN - 0.02f, JUMP_DOWN + 0.07f, f) * (1f - smooth(JUMP_DOWN + 0.09f, 1f, f)) * if (up) 0.65f else 1f
        val air = smooth(0f, 0.14f, g) * (1f - smooth(0.84f, 1f, g))
        // Steil nach oben richtet es sich mehr auf als bei einem flachen Satz
        val steep = abs(to.y - from.y) / (abs(to.y - from.y) + abs(to.x - from.x)).coerceAtLeast(1f)
        val tilt = if (up) -lerp(18f, 52f, steep) * smooth(0f, 0.24f, g) * (1f - smooth(0.35f, 0.95f, g))
            else lerp(14f, 38f, steep) * smooth(0.1f, 0.55f, g) * (1f - smooth(0.8f, 1f, g))
        // Abspringen: alles gestreckt; in der Mitte angezogen; zum Landen greifen die Vorderbeine vor
        val front = air * (1f - 0.75f * smooth(0.15f, 0.5f, g) + 0.35f * smooth(0.6f, 0.85f, g))
        val hind = air * (1f - 0.85f * smooth(0.25f, 0.8f, g))
        return PetJump(crouch, air, front, hind, tilt)
    }

    /** Wie weit das Tier im Sessel sitzt (0 bis 1): Im Sitzsack sinkt es ein, und beim Hinein- und Herausspringen soll es dabei keinen Satz machen. */
    fun seated(p: PetAt, now: Long): Float {
        val to = p.to ?: return if (p.spot == PetSpot.CHAIR) 1f else 0f
        if (p.spot != PetSpot.CHAIR && to != PetSpot.CHAIR) return 0f
        val g = flight(if (p.duration <= 0) 1f else ((now - p.start).toFloat() / p.duration).coerceIn(0f, 1f))
        return if (to == PetSpot.CHAIR) g else 1f - g
    }

    /** Wo das Tier zur Zeit [now] ist. Beim Gehen durch die Tür wechselt es in der Hälfte des Wegs den Raum. */
    fun frame(p: PetAt, now: Long): PetFrame {
        val to = p.to ?: return PetFrame(p.spot.room, p.spot.x, p.spot.y, p.spot.size, left = false)
        val f = if (p.duration <= 0) 1f else ((now - p.start).toFloat() / p.duration).coerceIn(0f, 1f)
        val from = p.spot
        return when (way(from, to)?.kind) {
            WayKind.JUMP -> {
                val g = flight(f)
                // Hinauf mit Schwung, der oben ausläuft, hinunter wie im Fallen immer schneller; der Bogen hebt es über die Kante
                val h = if (to.y < from.y) 1f - (1f - g) * (1f - g) else g * g
                val arc = 4f * g * (1f - g) * 30f
                PetFrame(
                    from.room, lerp(from.x, to.x, g), lerp(from.y, to.y, h), lerp(from.size, to.size, g), left = to.x < from.x, lift = arc, step = 0f, jump = jumpPose(from, to, f)
                )
            }
            WayKind.DOOR -> {
                val entering = f < 0.5f
                val here = if (entering) from else to
                // k: 0 am Platz, 1 hinter der Zarge verschwunden
                val k = if (entering) f * 2f else (1f - f) * 2f
                val front = 0.55f
                val steps = (now - p.start) / 700f
                if (k <= front) {
                    val g = k / front
                    PetFrame(here.room, lerp(here.x, DOOR_CX, g), lerp(here.y, DOOR_FOOT, g), lerp(here.size, DOOR_SIZE, g), left = !entering, step = steps % 1f)
                } else {
                    val g = (k - front) / (1f - front)
                    PetFrame(here.room, DOOR_CX + DOOR_ASIDE * g, DOOR_FOOT, DOOR_SIZE, left = !entering, step = steps % 1f, inDoor = true)
                }
            }
            else -> {
                val pts = points(from, to)
                val total = length(pts)
                var left = total * f
                var i = 0
                while (i < pts.size - 2 && left > hypot(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y)) { left -= hypot(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y); i++ }
                val a = pts[i]; val b = pts[i + 1]
                val seg = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(0.01f)
                val g = (left / seg).coerceIn(0f, 1f)
                PetFrame(
                    from.room, lerp(a.x, b.x, g), lerp(a.y, b.y, g), lerp(from.size, to.size, f), left = b.x < a.x,
                    step = if (f <= 0f || f >= 1f) 0f else (total * f / STRIDE) % 1f
                )
            }
        }
    }

    /** Welcher Teil des Spiels läuft: 0 Ball, 1 Fangen, 2 Freude am Ende. */
    fun playPart(ms: Long): Int = if (ms < PLAY_BALL_MS) 0 else if (ms < PLAY_BALL_MS + PLAY_CHASE_MS) 1 else 2

    /** Sekunden je Ballwechsel hin und zurück. */
    const val BALL_CYCLE = 2.4f

    /** Wo die beiden beim Spielen sind: Beim Ball rücken sie etwas auseinander und hüpfen zum Schlag, beim Fangen laufen sie hintereinander im Kreis. */
    fun playFrame(play: PetPlay, isLeft: Boolean, l: PetSpot, r: PetSpot, now: Long): PetFrame {
        val ms = (now - play.start).coerceIn(0, PLAY_MS)
        val me = if (isLeft) l else r
        val aside = if (isLeft) -10f else 8f
        if (playPart(ms) != 1) {
            val inOut = (minOf(ms, PLAY_BALL_MS - ms) / 400f).coerceIn(0f, 1f).let { if (playPart(ms) == 2) 0f else it }
            val c = ms / 1000f / BALL_CYCLE + if (isLeft) 0f else 0.5f
            val hit = (cos(2f * PI.toFloat() * c) - 0.6f).coerceAtLeast(0f) / 0.4f
            return PetFrame(l.room, me.x + aside * inOut, me.y, me.size, left = !isLeft, lift = if (playPart(ms) == 0) 7f * hit * inOut else 0f)
        }
        // Fangen: eine flache Runde um die Mitte der beiden Plätze, einander gegenüber; Anfang und Ende sind die eigenen Plätze
        val g = (ms - PLAY_BALL_MS) / PLAY_CHASE_MS.toFloat()
        val angle = 2f * PI.toFloat() * 3f * ease(g) + if (isLeft) PI.toFloat() else 0f
        val cx = (l.x + r.x) / 2f; val cy = (l.y + r.y) / 2f
        val rx = (r.x - l.x) / 2f; val ry = CHASE_DEPTH * sin(PI.toFloat() * g).coerceIn(0f, 1f)
        val x = cx + rx * cos(angle)
        val y = lerp(me.y, cy, (minOf(g, 1f - g) * 8f).coerceIn(0f, 1f)) - ry * sin(angle)
        val dir = -sin(angle)
        return PetFrame(l.room, x, y, (l.size + r.size) / 2f + (y - cy) * 0.12f, left = dir < 0f, lift = 3f * abs(sin(angle * 4f)), step = (g * 19f) % 1f)
    }

    private const val CHASE_DEPTH = 17f
    private fun ease(g: Float) = g * g * (3f - 2f * g)

    /** Der Ball fliegt im Bogen hin und her; null, wenn gerade nicht mit ihm gespielt wird. */
    fun ball(play: PetPlay, l: PetSpot, r: PetSpot, now: Long): BallFrame? {
        val ms = now - play.start
        if (ms < 0 || playPart(ms) != 0) return null
        val c = (ms / 1000f / BALL_CYCLE) % 1f
        val out = c < 0.5f
        val g = if (out) c * 2f else 2f - c * 2f
        val x = lerp(l.x + 18f, r.x - 20f, g)
        val floor = lerp(l.y, r.y, g) - 20f
        val up = (if (out) c * 2f else c * 2f - 1f).let { 4f * it * (1f - it) }
        return BallFrame(x, floor - 58f * up, 360f * (if (out) c else 1f - c) * 2f)
    }
}
