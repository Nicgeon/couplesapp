package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.StreakDay
import com.couplesapp.models.StreakResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.currentUserId
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Tagesgrenze der Streak-Zählung; per Umgebungsvariable änderbar. */
internal val STREAK_ZONE: ZoneId = ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin")

fun streakToday(): LocalDate = LocalDate.now(STREAK_ZONE)

/**
 * Merkt, dass die Person heute etwas getan hat (Stimmung, Quiz durchgespielt, Haustier gestreichelt, Frage des Tages, ein Spielzug, eine Berührung).
 * [on] ist der Tag, für den es zählt (Standard heute); „Zusammen offline“ trägt eine Zeit nach, die schon gestern zu Ende ging, wenn der Server
 * dazwischen neu gestartet ist. Dann gibt es keine Meldung „Tag geschafft“ mehr.
 */
fun recordActivity(userId: UUID, on: LocalDate = streakToday()) {
    val inserted = transaction {
        DailyActivities.insertIgnore {
            it[DailyActivities.userId] = userId
            it[DailyActivities.day] = on
        }.insertedCount > 0
    }
    // Hat damit der zweite des Paares den Tag erfüllt, bekommt der erste eine Meldung
    if (inserted) {
        findPartnerId(userId)?.let { partnerId ->
            if (on in daysOf(partnerId, on)) {
                if (on == streakToday()) PushDispatcher.notify(partnerId, "streak_complete")
                findPartner(userId)?.coupleId?.let { coupleId ->
                    recordEvent(coupleId, null, "day_complete", "day" to on.toString())
                    // Der gemeinsame Tag zählt für beide
                    PointsEngine.award(coupleId, userId, "streak:$on", PointRules.STREAK_DAY)
                    PointsEngine.award(coupleId, partnerId, "streak:$on", PointRules.STREAK_DAY)
                }
            }
        }
    }
}

/**
 * Die Tage, an denen die Person etwas getan hat, ab [since]. Die Zeilen gehören der Person, nicht dem Paar: Ohne die Grenze zählten Tage aus einer
 * früheren Beziehung beim neuen Paar weiter. Wer Tage für ein Paar liest, nimmt deshalb immer [coupleStart] (oder gleich [jointDaysOf]).
 */
internal fun daysOf(userId: UUID, since: LocalDate): Set<LocalDate> = transaction {
    DailyActivities.select { (DailyActivities.userId eq userId) and (DailyActivities.day greaterEq since) }.map { it[DailyActivities.day] }.toSet()
}

/** Der Tag, an dem das Paar sich verbunden hat: Davor gibt es nichts Gemeinsames. */
internal fun coupleStart(pairedAt: Instant): LocalDate = pairedAt.atZone(STREAK_ZONE).toLocalDate()

/** Die gemeinsamen Tage eines Paars (beide haben etwas getan), erst ab dem Tag der Verbindung. */
internal fun jointDaysOf(coupleId: UUID): Set<LocalDate> = transaction {
    val c = Couples.select { Couples.id eq coupleId }.singleOrNull() ?: return@transaction emptySet()
    val start = coupleStart(c[Couples.createdAt])
    daysOf(c[Couples.userAId].value, start) intersect daysOf(c[Couples.userBId].value, start)
}

/**
 * [wilt]: 0 gesund, 1 welkt (ein Tag fehlt), 2 welkt stark (zwei Tage fehlen). Fehlt ein dritter Tag, ist die Pflanze
 * [crumbled]: der Streak ist 0, [lostDays] war die Länge der Serie davor. [freezeAvailable] bleibt nur für ältere
 * Apps im Antwortformat und ist immer wahr (die Wochen-Pause gibt es nicht mehr).
 */
data class StreakResult(
    val current: Int,
    val best: Int,
    val freezeAvailable: Boolean = true,
    val lastFreezeDay: LocalDate? = null,
    val runStart: LocalDate? = null,
    val wilt: Int = 0,
    val crumbled: Boolean = false,
    val lostDays: Int = 0,
    val lastJointDay: LocalDate? = null
)

/** Mehr als so viele Tage ohne gemeinsamen Tag in Folge zerfällt die Pflanze (2 welke Tage, am dritten zerfällt sie). */
internal const val WILT_DAYS = 2L

/**
 * Streak aus den gemeinsamen Tagen (beide haben etwas getan). Fällt ein Tag aus, welkt die Pflanze: erster ausgefallener
 * Tag welk, zweiter stark welk, am dritten zerfällt sie und der Streak beginnt bei 0. Ein gemeinsamer Tag vor dem Zerfall
 * erholt sie; die ausgefallenen Tage zählen nicht mit.
 */
fun computeStreak(jointDays: Set<LocalDate>, today: LocalDate): StreakResult {
    val sorted = jointDays.sorted()
    if (sorted.isEmpty()) return StreakResult(0, 0)
    var run = 0
    var best = 0
    var previous: LocalDate? = null
    var runStart: LocalDate? = null
    for (d in sorted) {
        val gap = previous?.let { java.time.temporal.ChronoUnit.DAYS.between(it, d) }
        when {
            gap == null -> { run = 1; runStart = d }
            gap == 1L -> run++
            gap <= WILT_DAYS + 1 -> run++ // ausgefallene Tage dazwischen zählen nicht mit
            else -> { run = 1; runStart = d }
        }
        best = maxOf(best, run)
        previous = d
    }
    val last = sorted.last()
    val sinceLast = java.time.temporal.ChronoUnit.DAYS.between(last, today)
    return when {
        sinceLast <= 1L -> StreakResult(run, best, runStart = runStart, lastJointDay = last)
        sinceLast <= WILT_DAYS + 1 -> StreakResult(run, best, runStart = runStart, wilt = (sinceLast - 1).toInt(), lastJointDay = last)
        else -> StreakResult(0, best, runStart = runStart, crumbled = true, lostDays = run, lastJointDay = last)
    }
}

/** Tage, die in der laufenden Serie ausgefallen sind (zwischen zwei gemeinsamen Tagen und nach dem letzten, ohne heute). */
fun wiltedDays(jointDays: Set<LocalDate>, today: LocalDate): Set<LocalDate> {
    val sorted = jointDays.sorted()
    val out = mutableSetOf<LocalDate>()
    sorted.zipWithNext().forEach { (a, b) ->
        val gap = java.time.temporal.ChronoUnit.DAYS.between(a, b)
        if (gap in 2..(WILT_DAYS + 1)) generateSequence(a.plusDays(1)) { it.plusDays(1) }.takeWhile { it.isBefore(b) }.forEach { out.add(it) }
    }
    sorted.lastOrNull()?.let { last ->
        generateSequence(last.plusDays(1)) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.forEach { out.add(it) }
    }
    return out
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

fun Route.streakRoutes() {
    route("/streak") {
        get {
            val userId = call.currentUserId()
            val couple = findPartner(userId)
            val today = streakToday()
            // Ohne Partner zeigt die Übersicht nur die eigenen letzten Tage
            val start = couple?.let { coupleStart(it.pairedAt) } ?: today.minusDays(13)
            val mine = daysOf(userId, start)
            val theirs = couple?.let { daysOf(it.partnerId, start) } ?: emptySet()
            val joint = mine.intersect(theirs)
            val raw = computeStreak(joint, today)
            val wilted = wiltedDays(joint, today)
            val result = couple?.let { petStreakSpend(it.coupleId) }?.let { effectiveStreak(raw, it.first, it.second) } ?: raw
            call.respond(
                StreakResponse(
                    current = result.current,
                    best = result.best,
                    todayMine = today in mine,
                    todayPartner = today in theirs,
                    freezeAvailable = true,
                    wilt = result.wilt,
                    crumbled = result.crumbled,
                    lostDays = result.lostDays,
                    recentDays = (0L..13L).map { today.minusDays(13 - it) }.map { d ->
                        StreakDay(d.toString(), d in mine, d in theirs, d in wilted)
                    }
                )
            )
        }
    }
}

/**
 * Meldet einmal je Stufe (welkt, welkt stark, zerfallen) an beide, ab 9 Uhr Ortszeit der Tagesgrenze, damit niemand
 * nachts geweckt wird. Läuft stündlich aus dem CleanupScheduler.
 */
fun streakTick(coupleId: UUID) {
    if (java.time.LocalTime.now(STREAK_ZONE).hour < 9) return
    val couple = transaction {
        com.couplesapp.models.Couples.select { com.couplesapp.models.Couples.id eq coupleId }.singleOrNull()
            ?.takeIf { it[com.couplesapp.models.Couples.dissolvedAt] == null }
            ?.let { listOf(it[com.couplesapp.models.Couples.userAId].value, it[com.couplesapp.models.Couples.userBId].value) }
    } ?: return
    val joint = jointDaysOf(coupleId)
    val result = computeStreak(joint, streakToday())
    val level = if (result.crumbled) 3 else result.wilt
    val key = if (level == 0 || result.lastJointDay == null || (result.crumbled && result.lostDays == 0)) null else "${result.lastJointDay}:$level"
    val changed = transaction {
        val row = com.couplesapp.models.Pets.select { (com.couplesapp.models.Pets.coupleId eq coupleId) and (com.couplesapp.models.Pets.ord eq 0) }.forUpdate().singleOrNull() ?: return@transaction false
        if (row[com.couplesapp.models.Pets.streakNotice] == key) return@transaction false
        com.couplesapp.models.Pets.update({ (com.couplesapp.models.Pets.coupleId eq coupleId) and (com.couplesapp.models.Pets.ord eq 0) }) { it[streakNotice] = key }
        key != null
    }
    if (!changed) return
    val action = when (level) { 1 -> "wilt1"; 2 -> "wilt2"; else -> "crumbled" }
    couple.forEach { PushDispatcher.notify(it, "streak_state", "action" to action) }
}
