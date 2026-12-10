package com.couplesapp.routes

import com.couplesapp.models.Countdowns
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.Dreams
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.GoalCheers
import com.couplesapp.models.Goals
import com.couplesapp.models.YearTalks
import com.couplesapp.push.PushDispatcher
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
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Die Pinnwand (Roadmap Punkt 21): gemeinsame Träume, persönliche Ziele mit Anfeuern und das Jahresgespräch am Jahrestag. Bewusst ohne Punkte und ohne
// Fristen, die ablaufen. Meldungen tragen nie den Text eines Traums oder Ziels.

// ---------------------------------------------------------------------------------------------------------------- Antworten und Anfragen

/** [status] `dream`, `plan` oder `lived` (ein Plan ohne Countdown gilt wieder als `dream`); [planDate] der Termin des Countdowns. [mine]: ich habe ihn angepinnt. */
@Serializable data class DreamDto(
    val id: String, val title: String, val category: String, val horizon: String, val status: String, val mine: Boolean,
    val planDate: String? = null, val countdownId: String? = null, val livedOn: String? = null, val photoId: String? = null, val createdAt: String = ""
)

/** Das Jahresgespräch: [due] das Fenster um den Jahrestag ist offen, [done] es wurde für diesen Jahrestag schon geführt; Zahlen fürs Jahr davor. */
@Serializable data class YearTalkDto(
    val due: Boolean = false, val done: Boolean = false, val day: String? = null, val years: Int = 0,
    val lived: Int = 0, val days: Int = 0, val goalsDone: Int = 0
)

@Serializable data class DreamsOverview(val dreams: List<DreamDto>, val max: Int, val titleMax: Int, val yearTalk: YearTalkDto = YearTalkDto())
@Serializable data class DreamRequest(val title: String? = null, val category: String? = null, val horizon: String? = null)
@Serializable data class DreamPlanRequest(val date: String)
@Serializable data class DreamLivedRequest(val date: String, val photoId: String? = null)

/** Eine Anfeuerung auf einem Ziel: feste Art, von mir oder der anderen Person. */
@Serializable data class CheerDto(val kind: String, val fromMe: Boolean, val at: String)

/** [cheeredToday]: welche Reaktionen ich der anderen Person heute schon auf dieses Ziel geschickt habe. */
@Serializable data class GoalDto(
    val id: String, val title: String, val step: String, val mine: Boolean, val status: String, val createdAt: String, val doneAt: String? = null,
    val cheers: List<CheerDto> = emptyList(), val cheeredToday: List<String> = emptyList()
)

@Serializable data class GoalsOverview(val mine: List<GoalDto>, val partner: List<GoalDto>, val done: List<GoalDto>, val max: Int, val titleMax: Int, val stepMax: Int)
@Serializable data class GoalRequest(val title: String? = null, val step: String? = null)
@Serializable data class CheerRequest(val kind: String)

// ---------------------------------------------------------------------------------------------------------------- Zugriff

private class DreamAccess(val coupleId: UUID, val partnerId: UUID, val anniversary: LocalDate?, val pairedAt: Instant)

private val dreamWrites = RateLimiter(120, Duration.ofHours(1))
private val cheerLimiter = RateLimiter(60, Duration.ofHours(1))

private suspend fun ApplicationCall.dreamAccess(): Pair<UUID, DreamAccess>? {
    val userId = currentUserId()
    val p = findPartner(userId)
    if (p == null) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Pinnwand"))
        return null
    }
    return userId to DreamAccess(p.coupleId, p.partnerId, p.anniversaryDate, p.pairedAt)
}

private suspend fun ApplicationCall.idOr404(message: String): UUID? {
    val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
    if (id == null) respond(HttpStatusCode.NotFound, ErrorResponse(message))
    return id
}

private suspend fun ApplicationCall.writeOk(userId: UUID, limiter: RateLimiter = dreamWrites): Boolean {
    limiter.hit(userId.toString())?.let { respondRateLimited(it); return false }
    return true
}

private suspend fun ApplicationCall.bad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

private fun parseDate(s: String?): LocalDate? = try { s?.trim()?.let { LocalDate.parse(it) } } catch (e: DateTimeException) { null }

private fun cleanTitle(raw: String?): String? = (sanitizeText(raw, DreamsMath.TITLE_MAX) as? TextInput.Ok)?.value

private fun notifyPartner(a: DreamAccess, from: UUID, action: String, vararg extra: Pair<String, String>) =
    PushDispatcher.notify(a.partnerId, "dreams", "action" to action, *extra, from = from)

// ---------------------------------------------------------------------------------------------------------------- Übersichten

private fun dreamDto(row: ResultRow, me: UUID, countdownDates: Map<UUID, LocalDate>): DreamDto {
    val cd = row[Dreams.countdownId]
    val planDate = cd?.let { countdownDates[it] }
    return DreamDto(
        id = row[Dreams.id].value.toString(), title = row[Dreams.title], category = row[Dreams.category], horizon = row[Dreams.horizon],
        status = DreamsMath.effectiveStatus(row[Dreams.status], planDate != null), mine = row[Dreams.createdBy] == me,
        planDate = planDate?.toString(), countdownId = if (planDate != null) cd.toString() else null,
        livedOn = row[Dreams.livedOn]?.toString(), photoId = row[Dreams.photoId], createdAt = row[Dreams.createdAt].toString()
    )
}

private fun yearTalkOf(a: DreamAccess, viewer: UUID): YearTalkDto {
    val today = streakToday()
    val start = a.anniversary ?: a.pairedAt.atZone(STREAK_ZONE).toLocalDate()
    val (occ, years) = DreamsMath.talkOccurrence(start, today) ?: return YearTalkDto()
    val span = DreamsMath.talkSpan(occ, today)
    return transaction {
        val couple = a.coupleId
        val done = YearTalks.select { (YearTalks.coupleId eq couple) and (YearTalks.occurrence eq occ) }.count() > 0
        val lived = Dreams.select { (Dreams.coupleId eq couple) and (Dreams.status eq "lived") and (Dreams.livedOn greaterEq span.start) and (Dreams.livedOn lessEq span.endInclusive) }.count()
        val from = span.start.atStartOfDay(STREAK_ZONE).toInstant()
        val goals = Goals.select { (Goals.coupleId eq couple) and (Goals.status eq "done") and (Goals.doneAt greaterEq from) }.count()
        val mine = DailyActivities.select { (DailyActivities.userId eq viewer) and (DailyActivities.day greaterEq span.start) and (DailyActivities.day lessEq span.endInclusive) }.map { it[DailyActivities.day] }.toSet()
        val theirs = DailyActivities.select { (DailyActivities.userId eq a.partnerId) and (DailyActivities.day greaterEq span.start) and (DailyActivities.day lessEq span.endInclusive) }.map { it[DailyActivities.day] }.toSet()
        YearTalkDto(true, done, occ.toString(), years, lived.toInt(), (mine intersect theirs).size, goals.toInt())
    }
}

/** Ob das Jahresgespräch gerade dran und noch nicht geführt ist (für die Rosette an der Pinnwand im Zuhause). */
fun yearTalkDue(userId: UUID, p: PartnerInfo): Boolean =
    yearTalkOf(DreamAccess(p.coupleId, p.partnerId, p.anniversaryDate, p.pairedAt), userId).let { it.due && !it.done }

private fun dreamsOf(userId: UUID, a: DreamAccess): DreamsOverview {
    val rows = transaction { Dreams.select { Dreams.coupleId eq a.coupleId }.orderBy(Dreams.createdAt, SortOrder.ASC).toList() }
    val cdIds = rows.mapNotNull { it[Dreams.countdownId] }
    val dates = if (cdIds.isEmpty()) emptyMap() else transaction {
        val couple = a.coupleId
        Countdowns.select { Countdowns.coupleId eq couple }.associate { it[Countdowns.id].value to it[Countdowns.eventDate] }.filterKeys { it in cdIds }
    }
    val all = rows.map { dreamDto(it, userId, dates) }
    val open = all.filter { it.status != "lived" }
    val lived = all.filter { it.status == "lived" }.sortedByDescending { it.livedOn }.take(DreamsMath.DONE_LISTED)
    return DreamsOverview(open + lived, DreamsMath.DREAMS_OPEN_MAX, DreamsMath.TITLE_MAX, yearTalkOf(a, userId))
}

private fun goalsOf(userId: UUID, a: DreamAccess): GoalsOverview = transaction {
    val couple = a.coupleId
    val rows = Goals.select { Goals.coupleId eq couple }.orderBy(Goals.createdAt, SortOrder.ASC).toList()
    val ids = rows.map { it[Goals.id].value }
    val cheers = if (ids.isEmpty()) emptyMap() else GoalCheers.select { GoalCheers.goalId inList ids }.orderBy(GoalCheers.createdAt, SortOrder.DESC).groupBy { it[GoalCheers.goalId] }
    val today = streakToday()
    fun dto(r: ResultRow): GoalDto {
        val id = r[Goals.id].value
        val list = cheers[id].orEmpty()
        return GoalDto(
            id = id.toString(), title = r[Goals.title], step = r[Goals.step], mine = r[Goals.ownerId] == userId, status = r[Goals.status],
            createdAt = r[Goals.createdAt].toString(), doneAt = r[Goals.doneAt]?.toString(),
            cheers = list.take(DreamsMath.CHEERS_SHOWN).map { CheerDto(it[GoalCheers.kind], it[GoalCheers.fromId] == userId, it[GoalCheers.createdAt].toString()) },
            cheeredToday = list.filter { it[GoalCheers.fromId] == userId && it[GoalCheers.day] == today }.map { it[GoalCheers.kind] }.distinct()
        )
    }
    val all = rows.map(::dto)
    GoalsOverview(
        mine = all.filter { it.mine && it.status == "open" }, partner = all.filter { !it.mine && it.status == "open" },
        done = all.filter { it.status == "done" }.sortedByDescending { it.doneAt }.take(DreamsMath.DONE_LISTED),
        max = DreamsMath.GOALS_OPEN_MAX, titleMax = DreamsMath.TITLE_MAX, stepMax = DreamsMath.STEP_MAX
    )
}

/** Löscht die Pinnwand eines Paars (Konto- und Paarlöschung). Countdowns geplanter Träume löscht `deleteCountdownData`. */
fun deleteDreamsData(couple: UUID) {
    transaction {
        Dreams.deleteWhere { it.run { Dreams.coupleId eq couple } }
        GoalCheers.deleteWhere { it.run { GoalCheers.coupleId eq couple } }
        Goals.deleteWhere { it.run { Goals.coupleId eq couple } }
        YearTalks.deleteWhere { it.run { YearTalks.coupleId eq couple } }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Routen

fun Route.dreamsRoutes() {
    route("/dreams") {
        get {
            val (userId, a) = call.dreamAccess() ?: return@get
            call.respond(dreamsOf(userId, a))
        }

        // Einen Traum anpinnen: gehört sofort beiden (ohne Annehmen); die andere Person bekommt eine Meldung ohne den Text
        post {
            val (userId, a) = call.dreamAccess() ?: return@post
            val req = call.receive<DreamRequest>()
            val title = cleanTitle(req.title) ?: return@post call.bad("Der Traum braucht einen Text von höchstens ${DreamsMath.TITLE_MAX} Zeichen")
            val category = req.category ?: "other"
            val horizon = req.horizon ?: "someday"
            if (category !in DreamsMath.CATEGORIES || horizon !in DreamsMath.HORIZONS) return@post call.bad("Ungültiger Traum")
            if (!call.writeOk(userId)) return@post
            val couple = a.coupleId
            val added = transaction {
                val open = Dreams.select { (Dreams.coupleId eq couple) and (Dreams.status inList listOf("dream", "plan")) }.count()
                if (open >= DreamsMath.DREAMS_OPEN_MAX) return@transaction false
                Dreams.insert {
                    it[coupleId] = couple; it[createdBy] = userId; it[Dreams.title] = title; it[Dreams.category] = category; it[Dreams.horizon] = horizon
                }
                true
            }
            if (!added) return@post call.bad("Ihr habt schon ${DreamsMath.DREAMS_OPEN_MAX} offene Träume", HttpStatusCode.Conflict)
            recordEvent(couple, userId, "dream_added")
            notifyPartner(a, userId, "added")
            call.respond(dreamsOf(userId, a))
        }

        // Das Jahresgespräch ist geführt (einmal je Jahrestag): wird ein Moment in der Zeitleiste
        post("/year/done") {
            val (userId, a) = call.dreamAccess() ?: return@post
            if (!call.writeOk(userId)) return@post
            val start = a.anniversary ?: a.pairedAt.atZone(STREAK_ZONE).toLocalDate()
            val (occ, years) = DreamsMath.talkOccurrence(start, streakToday()) ?: return@post call.bad("Gerade ist kein Jahresgespräch dran", HttpStatusCode.Conflict)
            val couple = a.coupleId
            val inserted = transaction {
                if (YearTalks.select { (YearTalks.coupleId eq couple) and (YearTalks.occurrence eq occ) }.count() > 0) return@transaction false
                YearTalks.insert { it[coupleId] = couple; it[occurrence] = occ; it[YearTalks.years] = years; it[doneBy] = userId }
                true
            }
            if (inserted) {
                recordEvent(couple, userId, "year_talk", "years" to years.toString())
                notifyPartner(a, userId, "changed")
            }
            call.respond(dreamsOf(userId, a))
        }

        route("/{id}") {
            put {
                val (userId, a) = call.dreamAccess() ?: return@put
                val id = call.idOr404("Traum nicht gefunden") ?: return@put
                val req = call.receive<DreamRequest>()
                val title = req.title?.let { cleanTitle(it) ?: return@put call.bad("Der Traum braucht einen Text von höchstens ${DreamsMath.TITLE_MAX} Zeichen") }
                if (req.category != null && req.category !in DreamsMath.CATEGORIES) return@put call.bad("Ungültiger Traum")
                if (req.horizon != null && req.horizon !in DreamsMath.HORIZONS) return@put call.bad("Ungültiger Traum")
                if (!call.writeOk(userId)) return@put
                val couple = a.coupleId
                val changed = transaction {
                    Dreams.update({ (Dreams.id eq id) and (Dreams.coupleId eq couple) }) {
                        if (title != null) it[Dreams.title] = title
                        if (req.category != null) it[category] = req.category
                        if (req.horizon != null) it[horizon] = req.horizon
                        it[updatedAt] = Instant.now()
                    }
                }
                if (changed == 0) return@put call.bad("Traum nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(dreamsOf(userId, a))
            }

            delete {
                val (userId, a) = call.dreamAccess() ?: return@delete
                val id = call.idOr404("Traum nicht gefunden") ?: return@delete
                if (!call.writeOk(userId)) return@delete
                val couple = a.coupleId
                val deleted = transaction { Dreams.deleteWhere { it.run { (Dreams.id eq id) and (Dreams.coupleId eq couple) } } }
                if (deleted == 0) return@delete call.bad("Traum nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(dreamsOf(userId, a))
            }

            // Planen: der Termin wird ein Countdown (beim zweiten Mal wird er verschoben)
            post("/plan") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Traum nicht gefunden") ?: return@post
                val date = parseDate(call.receive<DreamPlanRequest>().date)?.takeIf { DreamsMath.planDateOk(it, streakToday()) }
                    ?: return@post call.bad("Ungültiges Datum")
                if (!call.writeOk(userId)) return@post
                val couple = a.coupleId
                val outcome = transaction {
                    val row = Dreams.select { (Dreams.id eq id) and (Dreams.coupleId eq couple) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                    if (row[Dreams.status] == "lived") return@transaction "lived"
                    val existing = row[Dreams.countdownId]?.let { cd -> Countdowns.select { (Countdowns.id eq cd) and (Countdowns.coupleId eq couple) }.singleOrNull() }
                    val title = row[Dreams.title].take(60)
                    val countdown = if (existing != null) {
                        val cdId = existing[Countdowns.id].value
                        Countdowns.update({ Countdowns.id eq cdId }) { it[eventDate] = date; it[Countdowns.title] = title; it[notifiedKey] = null; it[updatedAt] = Instant.now() }
                        cdId
                    } else {
                        val custom = Countdowns.select { (Countdowns.coupleId eq couple) and (Countdowns.kind eq "custom") }.count()
                        if (custom >= 30) return@transaction "full"
                        Countdowns.insert {
                            it[coupleId] = couple; it[kind] = "custom"; it[Countdowns.title] = title; it[eventDate] = date
                            it[icon] = DreamsMath.countdownIcon(row[Dreams.category]); it[yearly] = false; it[createdBy] = userId
                        }[Countdowns.id].value
                    }
                    Dreams.update({ Dreams.id eq id }) { it[status] = "plan"; it[countdownId] = countdown; it[updatedAt] = Instant.now() }
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Traum nicht gefunden", HttpStatusCode.NotFound)
                    "lived" -> return@post call.bad("Diesen Traum habt ihr schon erlebt", HttpStatusCode.Conflict)
                    "full" -> return@post call.bad("Ihr habt schon 30 Countdowns. Löscht zuerst einen.")
                }
                recordEvent(couple, userId, "dream_planned")
                notifyCountdownsChanged(a.partnerId)
                notifyPartner(a, userId, "changed")
                call.respond(dreamsOf(userId, a))
            }

            // Erlebt: Tag und freiwillig ein Foto der Erinnerungen; der Traum wird ein Moment in der Zeitleiste
            post("/lived") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Traum nicht gefunden") ?: return@post
                val req = call.receive<DreamLivedRequest>()
                val date = parseDate(req.date)?.takeIf { DreamsMath.livedDateOk(it, streakToday()) } ?: return@post call.bad("Ungültiges Datum")
                val photo = req.photoId?.let { p -> runCatching { UUID.fromString(p).toString() }.getOrNull() ?: return@post call.bad("Ungültiges Foto") }
                if (!call.writeOk(userId)) return@post
                val couple = a.coupleId
                val outcome = transaction {
                    val row = Dreams.select { (Dreams.id eq id) and (Dreams.coupleId eq couple) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                    val wasLived = row[Dreams.status] == "lived"
                    Dreams.update({ Dreams.id eq id }) { it[status] = "lived"; it[livedOn] = date; it[photoId] = photo; it[updatedAt] = Instant.now() }
                    if (wasLived) "again" else "ok"
                }
                if (outcome == "missing") return@post call.bad("Traum nicht gefunden", HttpStatusCode.NotFound)
                if (outcome == "ok") {
                    recordEvent(couple, userId, "dream_lived")
                    notifyPartner(a, userId, "lived")
                } else notifyPartner(a, userId, "changed")
                call.respond(dreamsOf(userId, a))
            }

            // Doch noch nicht erlebt (oder aus Versehen): wieder auf die Pinnwand
            post("/reopen") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Traum nicht gefunden") ?: return@post
                if (!call.writeOk(userId)) return@post
                val couple = a.coupleId
                val changed = transaction {
                    Dreams.update({ (Dreams.id eq id) and (Dreams.coupleId eq couple) and (Dreams.status eq "lived") }) {
                        it[status] = "dream"; it[livedOn] = null; it[photoId] = null; it[countdownId] = null; it[updatedAt] = Instant.now()
                    }
                }
                if (changed == 0) return@post call.bad("Traum nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(dreamsOf(userId, a))
            }
        }
    }

    route("/goals") {
        get {
            val (userId, a) = call.dreamAccess() ?: return@get
            call.respond(goalsOf(userId, a))
        }

        post {
            val (userId, a) = call.dreamAccess() ?: return@post
            val req = call.receive<GoalRequest>()
            val title = cleanTitle(req.title) ?: return@post call.bad("Das Ziel braucht einen Text von höchstens ${DreamsMath.TITLE_MAX} Zeichen")
            val step = when (val s = sanitizeText(req.step, DreamsMath.STEP_MAX)) {
                is TextInput.Ok -> s.value
                TextInput.Empty -> ""
                TextInput.TooLong -> return@post call.bad("Der nächste Schritt darf höchstens ${DreamsMath.STEP_MAX} Zeichen haben")
            }
            if (!call.writeOk(userId)) return@post
            val couple = a.coupleId
            val added = transaction {
                val open = Goals.select { (Goals.coupleId eq couple) and (Goals.ownerId eq userId) and (Goals.status eq "open") }.count()
                if (open >= DreamsMath.GOALS_OPEN_MAX) return@transaction false
                Goals.insert { it[coupleId] = couple; it[ownerId] = userId; it[Goals.title] = title; it[Goals.step] = step }
                true
            }
            if (!added) return@post call.bad("Du hast schon ${DreamsMath.GOALS_OPEN_MAX} offene Ziele", HttpStatusCode.Conflict)
            recordEvent(couple, userId, "goal_added")
            notifyPartner(a, userId, "changed")
            call.respond(goalsOf(userId, a))
        }

        route("/{id}") {
            put {
                val (userId, a) = call.dreamAccess() ?: return@put
                val id = call.idOr404("Ziel nicht gefunden") ?: return@put
                val req = call.receive<GoalRequest>()
                val title = req.title?.let { cleanTitle(it) ?: return@put call.bad("Das Ziel braucht einen Text von höchstens ${DreamsMath.TITLE_MAX} Zeichen") }
                val step = req.step?.let {
                    when (val s = sanitizeText(it, DreamsMath.STEP_MAX)) {
                        is TextInput.Ok -> s.value
                        TextInput.Empty -> ""
                        TextInput.TooLong -> return@put call.bad("Der nächste Schritt darf höchstens ${DreamsMath.STEP_MAX} Zeichen haben")
                    }
                }
                if (!call.writeOk(userId)) return@put
                val couple = a.coupleId
                val changed = transaction {
                    Goals.update({ (Goals.id eq id) and (Goals.coupleId eq couple) and (Goals.ownerId eq userId) }) {
                        if (title != null) it[Goals.title] = title
                        if (step != null) it[Goals.step] = step
                    }
                }
                if (changed == 0) return@put call.bad("Ziel nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(goalsOf(userId, a))
            }

            delete {
                val (userId, a) = call.dreamAccess() ?: return@delete
                val id = call.idOr404("Ziel nicht gefunden") ?: return@delete
                if (!call.writeOk(userId)) return@delete
                val couple = a.coupleId
                val deleted = transaction {
                    val n = Goals.deleteWhere { it.run { (Goals.id eq id) and (Goals.coupleId eq couple) and (Goals.ownerId eq userId) } }
                    if (n > 0) GoalCheers.deleteWhere { it.run { GoalCheers.goalId eq id } }
                    n
                }
                if (deleted == 0) return@delete call.bad("Ziel nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(goalsOf(userId, a))
            }

            // Geschafft setzt nur, wem das Ziel gehört; die andere Person bekommt eine Meldung ohne den Text
            post("/done") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Ziel nicht gefunden") ?: return@post
                if (!call.writeOk(userId)) return@post
                val couple = a.coupleId
                val changed = transaction {
                    Goals.update({ (Goals.id eq id) and (Goals.coupleId eq couple) and (Goals.ownerId eq userId) and (Goals.status eq "open") }) {
                        it[status] = "done"; it[doneAt] = Instant.now()
                    }
                }
                if (changed == 0) return@post call.bad("Ziel nicht gefunden", HttpStatusCode.NotFound)
                recordEvent(couple, userId, "goal_done")
                notifyPartner(a, userId, "goal_done")
                call.respond(goalsOf(userId, a))
            }

            post("/reopen") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Ziel nicht gefunden") ?: return@post
                if (!call.writeOk(userId)) return@post
                val couple = a.coupleId
                val changed = transaction {
                    Goals.update({ (Goals.id eq id) and (Goals.coupleId eq couple) and (Goals.ownerId eq userId) and (Goals.status eq "done") }) {
                        it[status] = "open"; it[doneAt] = null
                    }
                }
                if (changed == 0) return@post call.bad("Ziel nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(a, userId, "changed")
                call.respond(goalsOf(userId, a))
            }

            // Anfeuern: eine feste Reaktion auf ein Ziel der anderen Person; dieselbe Reaktion zählt je Tag nur einmal (und meldet nur einmal)
            post("/cheer") {
                val (userId, a) = call.dreamAccess() ?: return@post
                val id = call.idOr404("Ziel nicht gefunden") ?: return@post
                val kind = call.receive<CheerRequest>().kind
                if (kind !in DreamsMath.CHEERS) return@post call.bad("Unbekannte Reaktion")
                if (!call.writeOk(userId, cheerLimiter)) return@post
                val couple = a.coupleId
                val today = streakToday()
                val outcome = transaction {
                    val row = Goals.select { (Goals.id eq id) and (Goals.coupleId eq couple) }.singleOrNull() ?: return@transaction "missing"
                    if (row[Goals.ownerId] == userId) return@transaction "own"
                    val already = GoalCheers.select { (GoalCheers.goalId eq id) and (GoalCheers.fromId eq userId) and (GoalCheers.kind eq kind) and (GoalCheers.day eq today) }.count() > 0
                    if (already) return@transaction "again"
                    GoalCheers.insert { it[goalId] = id; it[coupleId] = couple; it[fromId] = userId; it[GoalCheers.kind] = kind; it[day] = today }
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Ziel nicht gefunden", HttpStatusCode.NotFound)
                    "own" -> return@post call.bad("Dein eigenes Ziel feuert die andere Person an")
                    "ok" -> {
                        recordEvent(couple, userId, "goal_cheer", "kind" to kind)
                        notifyPartner(a, userId, "cheer", "cheer" to kind)
                    }
                }
                call.respond(goalsOf(userId, a))
            }
        }
    }
}
