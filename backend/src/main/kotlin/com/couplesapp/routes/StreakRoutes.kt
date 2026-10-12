package com.couplesapp.routes

import com.couplesapp.models.DailyActivities
import com.couplesapp.models.StreakDay
import com.couplesapp.models.StreakResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.currentUserId
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Tagesgrenze der Streak-Zählung; per Umgebungsvariable änderbar. */
private val STREAK_ZONE: ZoneId = ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin")

/** Ein ausgefallener Tag wird überbrückt, wenn die letzte Überbrückung mindestens so viele Tage zurückliegt. */
private const val FREEZE_INTERVAL_DAYS = 7L

fun streakToday(): LocalDate = LocalDate.now(STREAK_ZONE)

/** Merkt, dass die Person heute etwas getan hat (Stimmung, Quiz durchgespielt, Haustier gestreichelt). */
fun recordActivity(userId: UUID) {
    val today = streakToday()
    val inserted = transaction {
        DailyActivities.insertIgnore {
            it[DailyActivities.userId] = userId
            it[day] = today
        }.insertedCount > 0
    }
    // Hat damit der zweite des Paares den Tag erfüllt, bekommt der erste eine Meldung
    if (inserted) {
        findPartnerId(userId)?.let { partnerId ->
            if (today in daysOf(partnerId)) {
                PushDispatcher.notify(partnerId, "streak_complete")
                findPartner(userId)?.coupleId?.let { coupleId ->
                    recordEvent(coupleId, null, "day_complete", "day" to today.toString())
                }
            }
        }
    }
}

private fun daysOf(userId: UUID): Set<LocalDate> = transaction {
    DailyActivities.select { DailyActivities.userId eq userId }.map { it[DailyActivities.day] }.toSet()
}

data class StreakResult(val current: Int, val best: Int, val freezeAvailable: Boolean, val lastFreezeDay: LocalDate?, val runStart: LocalDate? = null)

/**
 * Streak aus den gemeinsamen Tagen (beide haben etwas getan). Ein einzelner ausgefallener Tag reißt den Streak nicht,
 * solange die letzte Überbrückung mindestens eine Woche zurückliegt; der überbrückte Tag zählt aber nicht mit.
 */
fun computeStreak(jointDays: Set<LocalDate>, today: LocalDate): StreakResult {
    val sorted = jointDays.sorted()
    if (sorted.isEmpty()) return StreakResult(0, 0, true, null)
    var run = 0
    var best = 0
    var lastFreeze: LocalDate? = null
    var previous: LocalDate? = null
    var runStart: LocalDate? = null
    for (d in sorted) {
        val gap = previous?.let { java.time.temporal.ChronoUnit.DAYS.between(it, d) }
        when {
            gap == null -> { run = 1; runStart = d }
            gap == 1L -> run++
            gap == 2L && canFreeze(lastFreeze, d.minusDays(1)) -> {
                lastFreeze = d.minusDays(1)
                run++
            }
            else -> {
                run = 1
                runStart = d
                lastFreeze = null
            }
        }
        best = maxOf(best, run)
        previous = d
    }
    val last = sorted.last()
    val sinceLast = java.time.temporal.ChronoUnit.DAYS.between(last, today)
    val alive = when {
        sinceLast <= 1L -> true
        sinceLast == 2L -> canFreeze(lastFreeze, today.minusDays(1))
        else -> false
    }
    val freezeAvailable = lastFreeze == null || java.time.temporal.ChronoUnit.DAYS.between(lastFreeze, today) >= FREEZE_INTERVAL_DAYS
    return StreakResult(if (alive) run else 0, best, freezeAvailable, lastFreeze, runStart)
}

/** Pflanzenstufe (0 leerer Topf bis 6) zu einer Streak-Länge; gleiche Grenzen wie in der App. */
fun plantStage(days: Int): Int = when {
    days <= 0 -> 0
    days <= 2 -> 1
    days <= 6 -> 2
    days <= 13 -> 3
    days <= 29 -> 4
    days <= 99 -> 5
    else -> 6
}

/** Erster Streak-Tag der Stufe; die Stufe darunter endet einen Tag davor. */
fun plantStageStart(stage: Int): Int = listOf(0, 1, 3, 7, 14, 30, 100)[stage.coerceIn(0, 6)]

/**
 * Streak nach Abzug der Tage, die fürs Locken des Haustiers "abgebrochen" wurden. Der Abzug gilt nur, solange die Serie
 * läuft, in der er passiert ist (Beginn der Serie liegt nicht nach dem Abzugstag); danach ist er hinfällig.
 */
fun effectiveStreak(result: StreakResult, spent: Int, spentDay: LocalDate?): StreakResult {
    if (spent <= 0 || spentDay == null || result.current <= 0) return result
    val start = result.runStart ?: return result
    if (spentDay.isBefore(start)) return result
    return result.copy(current = (result.current - spent).coerceAtLeast(0))
}

private fun canFreeze(lastFreeze: LocalDate?, missed: LocalDate): Boolean =
    lastFreeze == null || java.time.temporal.ChronoUnit.DAYS.between(lastFreeze, missed) >= FREEZE_INTERVAL_DAYS

fun Route.streakRoutes() {
    route("/streak") {
        get {
            val userId = call.currentUserId()
            val partnerId = findPartnerId(userId)
            val today = streakToday()
            val mine = daysOf(userId)
            val theirs = partnerId?.let { daysOf(it) } ?: emptySet()
            val raw = computeStreak(mine.intersect(theirs), today)
            val result = findPartner(userId)?.let { petStreakSpend(it.coupleId) }?.let { effectiveStreak(raw, it.first, it.second) } ?: raw
            call.respond(
                StreakResponse(
                    current = result.current,
                    best = result.best,
                    todayMine = today in mine,
                    todayPartner = today in theirs,
                    freezeAvailable = result.freezeAvailable,
                    recentDays = (0L..13L).map { today.minusDays(13 - it) }.map { d ->
                        StreakDay(d.toString(), d in mine, d in theirs)
                    }
                )
            )
        }
    }
}
