package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.OfflineTimes
import com.couplesapp.push.PushDispatcher
import com.couplesapp.push.PushQuiet
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// „Zusammen offline“ (Roadmap Punkt 29): Eine Person fragt für 30, 60 oder 90 Minuten, die andere sagt „Bin dabei“; dann ruhen die Meldungen auf
// beiden Handys (der Server schickt nichts, `PushQuiet`), im Wohnzimmer brennt eine Kerze. Am Ende zählt die Zeit für den Streak und wird ein
// Moment der Zeitleiste, auch wenn eine Person früher aufhört, sofern es mindestens 15 Minuten waren. Bewusst ohne Punkte.

/** Eine offene Frage: [mine] heißt, ich habe gefragt. */
@Serializable data class OfflineInviteDto(val id: String, val mine: Boolean, val minutes: Int, val createdAt: String, val expiresAt: String)

/** Die laufende Zeit: [mine] heißt, ich hatte gefragt. */
@Serializable data class OfflineRunDto(val id: String, val mine: Boolean, val minutes: Int, val startedAt: String, val endsAt: String)

/**
 * Die zuletzt beendete Zeit (höchstens [OfflineMath.LAST_HOURS] her), für die Karte „Danach“: [minutes] waren es wirklich, [planned] gewählt,
 * [early] heißt früher beendet ([endedByMe]: von mir), [counts] zählt für Streak und Zeitleiste.
 */
@Serializable data class OfflineDoneDto(
    val id: String, val minutes: Int, val planned: Int, val endedAt: String, val early: Boolean, val endedByMe: Boolean = false, val counts: Boolean
)

/** Die Seite: höchstens eines von [invite] und [running]; [declined] heißt, meine letzte Frage bekam vor Kurzem „Nicht jetzt“. */
@Serializable data class OfflineOverview(
    val invite: OfflineInviteDto? = null,
    val running: OfflineRunDto? = null,
    val last: OfflineDoneDto? = null,
    val declined: Boolean = false,
    val minutes: List<Int> = OfflineMath.MINUTES,
    val countsFrom: Int = OfflineMath.COUNTS_FROM
)

@Serializable data class OfflineRequest(val minutes: Int = 0)

/** Reine Regeln (getestet in `OfflineMathTest`). */
object OfflineMath {
    val MINUTES = listOf(30, 60, 90)
    /** Ab so vielen Minuten zählt eine Zeit, auch wenn sie früher endet (Entscheidung des Nutzers). */
    const val COUNTS_FROM = 15
    /** So lange bleibt eine Frage offen. */
    const val INVITE_MINUTES = 60L
    /** So lange steht die beendete Zeit als „Danach“ auf der Seite. */
    const val LAST_HOURS = 12L
    /** So lange hört die fragende Person von einem „Nicht jetzt“. */
    const val DECLINED_MINUTES = 60L
    /** So viele Zeiten hebt der Server je Paar auf. */
    const val KEEP = 200

    fun validMinutes(m: Int): Boolean = m in MINUTES

    fun inviteOpen(createdAt: Instant, now: Instant): Boolean = now.isBefore(createdAt.plus(Duration.ofMinutes(INVITE_MINUTES)))

    fun running(endsAt: Instant, now: Instant): Boolean = endsAt.isAfter(now)

    /** Das Ende einer Zeit: planmäßig [endsAt], früher beendet [at], nie nach dem Plan. */
    fun endOf(endsAt: Instant, at: Instant): Instant = if (at.isBefore(endsAt)) at else endsAt

    /** Die ganzen Minuten zwischen Anfang und Ende, höchstens die gewählten. */
    fun minutesTogether(startedAt: Instant, endedAt: Instant, planned: Int): Int =
        (Duration.between(startedAt, endedAt).toMinutes().toInt()).coerceIn(0, planned)

    fun counts(minutes: Int): Boolean = minutes >= COUNTS_FROM

    /** Der Stand als Satz (für den Export, in der Sprache der Person). */
    fun stateText(state: String, language: String): String = when (state) {
        "invited" -> if (language == "en") "Asked" else "Gefragt"
        "declined" -> if (language == "en") "Not now" else "Nicht jetzt"
        "withdrawn" -> if (language == "en") "Withdrawn" else "Zurückgenommen"
        "running" -> if (language == "en") "Running" else "Läuft"
        "done" -> if (language == "en") "Over" else "Vorbei"
        else -> state
    }
}

private val log = LoggerFactory.getLogger("OfflineTimes")
private val offlineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
/** Die Uhren der laufenden Zeiten (Kennung → Ende); nach einem Neustart stellt `resumeOfflineTimers` sie neu. */
private val timers = ConcurrentHashMap<UUID, Job>()

private val offlineInvites = RateLimiter(6, Duration.ofHours(1))
private val offlineWrites = RateLimiter(60, Duration.ofHours(1))
private val offlineReads = RateLimiter(240, Duration.ofMinutes(10))

private suspend fun ApplicationCall.offlineBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

/** Stellt die Uhr, die die Zeit [id] an ihrem Ende abschließt. */
private fun scheduleFinish(id: UUID, endsAt: Instant) {
    timers.remove(id)?.cancel()
    timers[id] = offlineScope.launch {
        delay(Duration.between(Instant.now(), endsAt).toMillis().coerceAtLeast(0))
        timers.remove(id)
        runCatching { finishOffline(id, null, endsAt) }.onFailure { log.warn("Offline-Zeit abschließen fehlgeschlagen ({})", it.javaClass.simpleName) }
    }
}

/**
 * Schließt eine laufende Zeit ab (planmäßig mit [endedBy] null, sonst früher durch [endedBy] zum Zeitpunkt [at]); nur einmal (wer zuerst kommt).
 * Danach ruhen die Meldungen nicht mehr, und ab [OfflineMath.COUNTS_FROM] Minuten zählt der Tag des Endes für beide. Gibt die Minuten zurück
 * (null, wenn die Zeit nicht mehr lief).
 */
internal fun finishOffline(id: UUID, endedBy: UUID?, at: Instant): Int? {
    val done = transaction {
        val r = OfflineTimes.select { (OfflineTimes.id eq id) and (OfflineTimes.state eq "running") }.singleOrNull() ?: return@transaction null
        val started = r[OfflineTimes.startedAt] ?: return@transaction null
        val endsAt = r[OfflineTimes.endsAt] ?: return@transaction null
        val end = OfflineMath.endOf(endsAt, at)
        val n = OfflineTimes.update({ (OfflineTimes.id eq id) and (OfflineTimes.state eq "running") }) {
            it[state] = "done"; it[endedAt] = end; it[OfflineTimes.endedBy] = endedBy
        }
        if (n == 0) null else Triple(r, end, OfflineMath.minutesTogether(started, end, r[OfflineTimes.minutes]))
    } ?: return null
    timers.remove(id)?.cancel()
    val (row, end, minutes) = done
    val a = row[OfflineTimes.fromId]; val b = row[OfflineTimes.toId]
    PushQuiet.clear(a); PushQuiet.clear(b)
    if (OfflineMath.counts(minutes)) {
        val day = end.atZone(STREAK_ZONE).toLocalDate()
        recordActivity(a, day); recordActivity(b, day)
    }
    return minutes
}

/** Schließt alle Zeiten ab, deren Ende vorbei ist (stündlich und nach einem Neustart; die Uhr tut es sonst pünktlich). */
fun finishDueOffline(now: Instant = Instant.now()): Int {
    val due = transaction {
        OfflineTimes.select { (OfflineTimes.state eq "running") and (OfflineTimes.endsAt lessEq now) }.map { it[OfflineTimes.id].value }
    }
    return due.count { finishOffline(it, null, now) != null }
}

/** Nach dem Start: laufende Zeiten bekommen ihre Uhr und ihre Ruhe zurück, abgelaufene werden abgeschlossen. */
fun resumeOfflineTimers(now: Instant = Instant.now()) {
    finishDueOffline(now)
    transaction { OfflineTimes.select { OfflineTimes.state eq "running" }.toList() }.forEach { r ->
        val endsAt = r[OfflineTimes.endsAt] ?: return@forEach
        val couple = r[OfflineTimes.coupleId]
        PushQuiet.set(r[OfflineTimes.fromId], couple, endsAt); PushQuiet.set(r[OfflineTimes.toId], couple, endsAt)
        scheduleFinish(r[OfflineTimes.id].value, endsAt)
    }
}

private fun overview(couple: UUID, me: UUID, now: Instant = Instant.now()): OfflineOverview = transaction {
    val rows = OfflineTimes.select { OfflineTimes.coupleId eq couple }.orderBy(OfflineTimes.createdAt, SortOrder.DESC).limit(20).toList()
    val run = rows.firstOrNull { it[OfflineTimes.state] == "running" && it[OfflineTimes.endsAt]?.let { e -> OfflineMath.running(e, now) } == true }
    val invite = if (run != null) null else rows.firstOrNull { it[OfflineTimes.state] == "invited" && OfflineMath.inviteOpen(it[OfflineTimes.createdAt], now) }
    // Die jüngste beendete Zeit (die Zeilen sind nach dem Fragen sortiert), solange ihr Ende nicht länger als [OfflineMath.LAST_HOURS] her ist
    val last = rows.firstOrNull { it[OfflineTimes.state] == "done" }
        ?.takeIf { it[OfflineTimes.endedAt]?.isAfter(now.minus(Duration.ofHours(OfflineMath.LAST_HOURS))) == true }
    val declined = rows.firstOrNull { it[OfflineTimes.fromId] == me }?.let {
        it[OfflineTimes.state] == "declined" && it[OfflineTimes.createdAt].isAfter(now.minus(Duration.ofMinutes(OfflineMath.DECLINED_MINUTES)))
    } == true
    OfflineOverview(
        invite = invite?.let {
            OfflineInviteDto(it[OfflineTimes.id].value.toString(), it[OfflineTimes.fromId] == me, it[OfflineTimes.minutes], it[OfflineTimes.createdAt].toString(),
                it[OfflineTimes.createdAt].plus(Duration.ofMinutes(OfflineMath.INVITE_MINUTES)).toString())
        },
        running = run?.let {
            OfflineRunDto(it[OfflineTimes.id].value.toString(), it[OfflineTimes.fromId] == me, it[OfflineTimes.minutes], it[OfflineTimes.startedAt].toString(), it[OfflineTimes.endsAt].toString())
        },
        last = last?.let { doneDto(it, me) },
        declined = declined && invite == null && run == null
    )
}

private fun doneDto(r: ResultRow, me: UUID): OfflineDoneDto {
    val ended = r[OfflineTimes.endedAt]!!
    val minutes = OfflineMath.minutesTogether(r[OfflineTimes.startedAt] ?: ended, ended, r[OfflineTimes.minutes])
    return OfflineDoneDto(
        id = r[OfflineTimes.id].value.toString(), minutes = minutes, planned = r[OfflineTimes.minutes], endedAt = ended.toString(),
        early = r[OfflineTimes.endedBy] != null, endedByMe = r[OfflineTimes.endedBy] == me, counts = OfflineMath.counts(minutes)
    )
}

/** Die Zeiten, die gezählt haben, als Momente der Zeitleiste: [MomentDto.n] die Minuten zusammen. */
fun offlineMoments(coupleId: UUID): List<MomentDto> = transaction {
    OfflineTimes.select { (OfflineTimes.coupleId eq coupleId) and (OfflineTimes.state eq "done") }.orderBy(OfflineTimes.createdAt, SortOrder.DESC).limit(1000)
        .mapNotNull { r ->
            val ended = r[OfflineTimes.endedAt] ?: return@mapNotNull null
            val minutes = OfflineMath.minutesTogether(r[OfflineTimes.startedAt] ?: ended, ended, r[OfflineTimes.minutes])
            if (!OfflineMath.counts(minutes)) null else MomentDto(kind = "offline", day = ended.atZone(STREAK_ZONE).toLocalDate().toString(), n = minutes)
        }
}

/** Löscht die Offline-Zeiten eines Paars samt Uhren und Ruhe (Konto- und Paarlöschung). */
fun deleteOfflineData(couple: UUID) {
    val ids = transaction { OfflineTimes.select { OfflineTimes.coupleId eq couple }.map { it[OfflineTimes.id].value } }
    ids.forEach { timers.remove(it)?.cancel() }
    PushQuiet.clearCouple(couple)
    transaction { OfflineTimes.deleteWhere { it.run { OfflineTimes.coupleId eq couple } } }
}

private fun parseId(raw: String?): UUID? = runCatching { UUID.fromString(raw) }.getOrNull()

fun Route.offlineRoutes() {
    route("/offline") {
        get {
            val userId = call.currentUserId()
            offlineReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val p = findPartner(userId) ?: return@get call.offlineBad("Du brauchst einen verknüpften Partner für Zusammen offline")
            finishDueOffline()
            call.respond(overview(p.coupleId, userId))
        }

        // Fragen: eine eigene offene Frage wird ersetzt; fragt die andere Person schon oder läuft eine Zeit, geht es nicht
        post {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.offlineBad("Du brauchst einen verknüpften Partner für Zusammen offline")
            val req = call.receive<OfflineRequest>()
            if (!OfflineMath.validMinutes(req.minutes)) return@post call.offlineBad("Zusammen offline dauert 30, 60 oder 90 Minuten")
            offlineInvites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            finishDueOffline()
            val couple = p.coupleId
            val now = Instant.now()
            val result = transaction {
                val rows = OfflineTimes.select { (OfflineTimes.coupleId eq couple) and (OfflineTimes.state inList listOf("invited", "running")) }.toList()
                if (rows.any { it[OfflineTimes.state] == "running" }) return@transaction "running"
                val open = rows.filter { OfflineMath.inviteOpen(it[OfflineTimes.createdAt], now) }
                if (open.any { it[OfflineTimes.fromId] != userId }) return@transaction "waiting"
                // Alte und eigene offene Fragen sind damit erledigt
                rows.forEach { r ->
                    val rid = r[OfflineTimes.id].value
                    OfflineTimes.update({ OfflineTimes.id eq rid }) { it[state] = "withdrawn" }
                }
                OfflineTimes.insertAndGetId { it[coupleId] = couple; it[fromId] = userId; it[toId] = p.partnerId; it[minutes] = req.minutes }
                val old = OfflineTimes.select { OfflineTimes.coupleId eq couple }.orderBy(OfflineTimes.createdAt, SortOrder.DESC)
                    .drop(OfflineMath.KEEP).map { it[OfflineTimes.id].value }
                if (old.isNotEmpty()) OfflineTimes.deleteWhere { it.run { OfflineTimes.id inList old } }
                "ok"
            }
            when (result) {
                "running" -> return@post call.offlineBad("Ihr seid schon offline", HttpStatusCode.Conflict)
                "waiting" -> return@post call.offlineBad("Es wartet schon eine Frage auf eine Antwort", HttpStatusCode.Conflict)
            }
            PushDispatcher.notify(p.partnerId, "offline", "action" to "invite", "minutes" to req.minutes.toString(), from = userId)
            call.respond(overview(couple, userId))
        }

        route("/{id}") {
            // „Bin dabei“: die Zeit beginnt für beide
            post("/accept") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.offlineBad("Du brauchst einen verknüpften Partner für Zusammen offline")
                val id = parseId(call.parameters["id"]) ?: return@post call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                offlineWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val couple = p.coupleId
                val now = Instant.now()
                var endsAt: Instant? = null
                var planned = 0
                val result = transaction {
                    val r = OfflineTimes.select { (OfflineTimes.id eq id) and (OfflineTimes.coupleId eq couple) }.singleOrNull() ?: return@transaction "missing"
                    if (r[OfflineTimes.fromId] == userId) return@transaction "own"
                    if (r[OfflineTimes.state] != "invited" || !OfflineMath.inviteOpen(r[OfflineTimes.createdAt], now)) return@transaction "closed"
                    val ends = now.plus(Duration.ofMinutes(r[OfflineTimes.minutes].toLong()))
                    val n = OfflineTimes.update({ (OfflineTimes.id eq id) and (OfflineTimes.state eq "invited") }) {
                        it[state] = "running"; it[startedAt] = now; it[OfflineTimes.endsAt] = ends
                    }
                    if (n == 0) return@transaction "closed"
                    endsAt = ends
                    planned = r[OfflineTimes.minutes]
                    "ok"
                }
                when (result) {
                    "missing" -> return@post call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                    "own" -> return@post call.offlineBad("Deine eigene Frage nimmt die andere Person an", HttpStatusCode.Conflict)
                    "closed" -> return@post call.offlineBad("Diese Frage ist nicht mehr offen", HttpStatusCode.Conflict)
                }
                val ends = endsAt!!
                // Erst melden, dann ruhen: „Ben ist dabei“ soll noch ankommen
                PushDispatcher.notify(p.partnerId, "offline", "action" to "start", "ends" to ends.epochSecond.toString(), "minutes" to planned.toString(), from = userId)
                PushQuiet.set(userId, couple, ends); PushQuiet.set(p.partnerId, couple, ends)
                scheduleFinish(id, ends)
                call.respond(overview(couple, userId, now))
            }

            // „Nicht jetzt“: die fragende Person erfährt es still (keine Mitteilung, nur neu laden)
            post("/decline") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.offlineBad("Du brauchst einen verknüpften Partner für Zusammen offline")
                val id = parseId(call.parameters["id"]) ?: return@post call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                offlineWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val couple = p.coupleId
                val now = Instant.now()
                val result = transaction {
                    val r = OfflineTimes.select { (OfflineTimes.id eq id) and (OfflineTimes.coupleId eq couple) }.singleOrNull() ?: return@transaction "missing"
                    if (r[OfflineTimes.fromId] == userId) return@transaction "own"
                    if (r[OfflineTimes.state] != "invited" || !OfflineMath.inviteOpen(r[OfflineTimes.createdAt], now)) return@transaction "closed"
                    OfflineTimes.update({ (OfflineTimes.id eq id) and (OfflineTimes.state eq "invited") }) { it[state] = "declined" }
                    "ok"
                }
                when (result) {
                    "missing" -> return@post call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                    "own" -> return@post call.offlineBad("Deine eigene Frage nimmt die andere Person an", HttpStatusCode.Conflict)
                    "closed" -> return@post call.offlineBad("Diese Frage ist nicht mehr offen", HttpStatusCode.Conflict)
                }
                PushDispatcher.notify(p.partnerId, "offline", "action" to "changed", from = userId)
                call.respond(overview(couple, userId, now))
            }

            // Zurücknehmen (eigene offene Frage) oder früher aufhören (laufende Zeit, beide dürfen): ohne Folgen, ab 15 Minuten zählt es trotzdem
            delete {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@delete call.offlineBad("Du brauchst einen verknüpften Partner für Zusammen offline")
                val id = parseId(call.parameters["id"]) ?: return@delete call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                offlineWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@delete }
                val couple = p.coupleId
                val now = Instant.now()
                val row = transaction { OfflineTimes.select { (OfflineTimes.id eq id) and (OfflineTimes.coupleId eq couple) }.singleOrNull() }
                    ?: return@delete call.offlineBad("Diese Offline-Zeit gibt es nicht", HttpStatusCode.NotFound)
                when (row[OfflineTimes.state]) {
                    "invited" -> {
                        if (row[OfflineTimes.fromId] != userId) return@delete call.offlineBad("Deine eigene Frage nimmt die andere Person an", HttpStatusCode.Conflict)
                        transaction { OfflineTimes.update({ (OfflineTimes.id eq id) and (OfflineTimes.state eq "invited") }) { it[state] = "withdrawn" } }
                        PushDispatcher.notify(p.partnerId, "offline", "action" to "changed", from = userId)
                    }
                    "running" -> {
                        val minutes = finishOffline(id, userId, now)
                        if (minutes != null) PushDispatcher.notify(p.partnerId, "offline", "action" to "ended", "minutes" to minutes.toString(), from = userId)
                    }
                    else -> return@delete call.offlineBad("Diese Frage ist nicht mehr offen", HttpStatusCode.Conflict)
                }
                call.respond(overview(couple, userId))
            }
        }
    }
}
