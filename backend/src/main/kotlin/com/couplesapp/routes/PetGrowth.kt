package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.Events
import com.couplesapp.models.Pets
import com.couplesapp.push.PushDispatcher
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Das Haustier wächst: Jeder Tag seit der Adoption bringt so viel Wachstum, wie das Tempo des Tages ist. Das Grundtempo startet bei 1,0,
 * sinkt an einem Tag ohne Pflege um 0,2 (nie unter 0,3) und steigt an einem Tag mit Pflege wieder um 0,2 (bis 1,0); jede Pflege legt für
 * diesen Tag 0,2 drauf (höchstens 0,8). Wachstum geht nie zurück, und solange das Tier weggelaufen ist, wächst es nicht.
 * Alle Werte in Hundertsteln (100 = 1,0), damit nichts rundet. Rein, damit es sich ohne Datenbank prüfen lässt.
 */
object PetGrowthMath {
    const val BASE_START = 100
    const val BASE_MIN = 30
    const val BASE_STEP = 20
    const val CARE_STEP = 20
    const val CARE_MAX = 80

    /** Ab wie viel Wachstum (in Hundertsteln) eine Phase beginnt: Baby, Jungtier, Erwachsen, Alt. */
    val PHASE_STARTS = listOf(0, 1_400, 6_000, 36_500)
    const val PHASE_ADULT = 2

    fun phaseOf(growth: Int): Int = PHASE_STARTS.indexOfLast { growth >= it }.coerceAtLeast(0)

    data class Day(val growth: Int, val base: Int)

    /** Ein vergangener Tag mit [care] Pflegen: erst passt sich das Grundtempo an, dann kommt der Tagesgewinn dazu. */
    fun advance(day: Day, care: Int, away: Boolean): Day {
        if (away) return day
        val base = if (care > 0) minOf(BASE_START, day.base + BASE_STEP) else maxOf(BASE_MIN, day.base - BASE_STEP)
        return Day(day.growth + base + minOf(CARE_MAX, care * CARE_STEP), base)
    }

    /** Mehrere Tage hintereinander; [careOf] liefert die Pflegen eines Tages, [awayOn] ob das Tier an dem Tag weg war. */
    fun replay(start: Day, from: LocalDate, toInclusive: LocalDate, careOf: (LocalDate) -> Int, awayOn: (LocalDate) -> Boolean = { false }): Day {
        var d = start
        var day = from
        while (!day.isAfter(toInclusive)) { d = advance(d, careOf(day), awayOn(day)); day = day.plusDays(1) }
        return d
    }

    /** Alter in ganzen Tagen seit der Adoption (am Tag der Adoption 0). */
    fun ageDays(adopted: LocalDate, today: LocalDate): Int = ChronoUnit.DAYS.between(adopted, today).toInt().coerceAtLeast(0)
}

private val CARE_KINDS = listOf("pet_feed", "pet_play", "pet_pat")

/** Eine Pflege für heute mitzählen (ruft die Aktion des Haustiers innerhalb ihrer Transaktion auf). */
internal fun countCare(coupleId: UUID, today: LocalDate = streakToday()) {
    val row = Pets.select { Pets.coupleId eq coupleId }.single()
    val count = if (row[Pets.careDay] == today) row[Pets.careCount] + 1 else 1
    Pets.update({ Pets.coupleId eq coupleId }) { it[careDay] = today; it[careCount] = count }
}

/**
 * Rechnet alle abgeschlossenen Tage seit dem letzten Lauf ein (bis gestern). Läuft mit dem Haustier-Tick (stündlich und beim Abrufen) und
 * vor jeder Pflege, damit die Pflegen von gestern gezählt sind, bevor heute neu gezählt wird. Wächst das Tier in eine neue Phase, bekommen
 * beide eine Meldung (ohne Inhalte) und der Verlauf einen Eintrag.
 */
internal fun growPet(coupleId: UUID, today: LocalDate = streakToday()) {
    val grown = transaction {
        val row = Pets.select { Pets.coupleId eq coupleId }.forUpdate().singleOrNull() ?: return@transaction null
        val yesterday = today.minusDays(1)
        val last = row[Pets.growthDay] ?: run {
            Pets.update({ Pets.coupleId eq coupleId }) { it[growthDay] = yesterday; if (row[Pets.adoptedAt] == null) it[adoptedAt] = Instant.now() }
            return@transaction null
        }
        if (!last.isBefore(yesterday)) return@transaction null
        val careDay = row[Pets.careDay]
        val careCount = row[Pets.careCount]
        val away = row[Pets.awaySince] != null
        val before = PetGrowthMath.Day(row[Pets.growth], row[Pets.growthBase])
        val after = PetGrowthMath.replay(before, last.plusDays(1), yesterday, { d -> if (d == careDay) careCount else 0 }, { away })
        Pets.update({ Pets.coupleId eq coupleId }) {
            it[growth] = after.growth
            it[growthBase] = after.base
            it[growthDay] = yesterday
        }
        val from = PetGrowthMath.phaseOf(before.growth)
        val to = PetGrowthMath.phaseOf(after.growth)
        if (to > from) to else null
    } ?: return
    recordEvent(coupleId, null, "pet_grew", "phase" to grown.toString())
    transaction { Couples.select { Couples.id eq coupleId }.singleOrNull() }?.let { c ->
        listOf(c[Couples.userAId].value, c[Couples.userBId].value).forEach { PushDispatcher.notify(it, "pet_state", "action" to "grew") }
    }
}

/**
 * Tiere aus der Zeit vor dem Wachstum: Adoption = frühestes Ereignis des Tiers (sonst die Verknüpfung des Paars), das Wachstum wird aus den
 * Pflegen im Protokoll nachgerechnet (es reicht bis zu 400 Tage zurück, ältere Tage zählen ohne Pflege). Ohne Meldung. Läuft beim Start.
 */
fun backfillPetGrowth(today: LocalDate = streakToday()) {
    val pending = transaction { Pets.select { Pets.adoptedAt.isNull() }.map { it[Pets.coupleId].value } }
    for (coupleId in pending) runCatching {
        transaction {
            val events = Events.select { (Events.coupleId eq coupleId) and (Events.kind like "pet\\_%") }.map { it[Events.kind] to it[Events.createdAt] }
            val paired = Couples.select { Couples.id eq coupleId }.singleOrNull()?.get(Couples.createdAt)
            val adopted = (events.map { it.second } + listOfNotNull(paired)).minOrNull() ?: Instant.now()
            val zone = STREAK_ZONE
            val careByDay = events.filter { it.first in CARE_KINDS }.groupingBy { it.second.atZone(zone).toLocalDate() }.eachCount()
            val start = adopted.atZone(zone).toLocalDate()
            val yesterday = today.minusDays(1)
            val result = PetGrowthMath.replay(PetGrowthMath.Day(0, PetGrowthMath.BASE_START), start, yesterday, { careByDay[it] ?: 0 })
            Pets.update({ (Pets.coupleId eq coupleId) and Pets.adoptedAt.isNull() }) {
                it[adoptedAt] = adopted
                it[growth] = result.growth
                it[growthBase] = result.base
                it[growthDay] = yesterday
                it[careDay] = today
                it[careCount] = careByDay[today] ?: 0
            }
        }
    }
}

/** Phase und Alter fürs Ausliefern. */
internal fun growthOf(growth: Int, adoptedAt: Instant?, today: LocalDate = streakToday()): Pair<Int, Int> =
    PetGrowthMath.phaseOf(growth) to (adoptedAt?.let { PetGrowthMath.ageDays(it.atZone(STREAK_ZONE).toLocalDate(), today) } ?: 0)
