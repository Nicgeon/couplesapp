package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.CoupleQuestions
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import com.couplesapp.models.ErrorResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

private const val MAX_ANSWER = 1000

private val answerLimiter = RateLimiter(60, Duration.ofHours(1))
private val ownLimiter = RateLimiter(20, Duration.ofHours(1))

@Serializable
data class DailyQuestionResponse(
    val day: String,
    val questionKey: String,
    val category: String,
    val text: String,
    val myAnswer: String? = null,
    val myAnsweredAt: String? = null,
    // Die Antwort des Partners sieht man erst nach der eigenen
    val partnerAnswered: Boolean = false,
    val partnerAnswer: String? = null,
    val partnerAnsweredAt: String? = null,
    /** Eine eigene Frage des Paars; [askedBy] sagt, wer sie geschrieben hat ("me" | "partner") */
    val own: Boolean = false,
    val askedBy: String? = null
)

@Serializable
data class DailyAnswerRequest(val text: String)

@Serializable
data class OwnQuestionRequest(val text: String)

@Serializable
data class OwnQuestionDto(val id: String, val text: String, val createdAt: String)

/** [mine]: meine wartenden Fragen; vom Partner steht nur die Anzahl da (der Inhalt bleibt eine Überraschung). */
@Serializable
data class OwnQuestionsResponse(val mine: List<OwnQuestionDto>, val partnerOpen: Int, val maxOpen: Int, val maxText: Int)

@Serializable
data class DailyHistoryItem(
    val day: String,
    val category: String,
    val text: String,
    val myAnswer: String? = null,
    val partnerAnswered: Boolean = false,
    val partnerAnswer: String? = null,
    val own: Boolean = false,
    val askedBy: String? = null
)

@Serializable
data class DailyHistoryResponse(val items: List<DailyHistoryItem>, val hasMore: Boolean)

private data class CoupleDay(val id: UUID, val day: LocalDate, val questionKey: String, val ownId: UUID? = null) {
    companion object
}

private fun CoupleDay.Companion.from(row: org.jetbrains.exposed.sql.ResultRow) =
    CoupleDay(row[CoupleDailyQuestions.id].value, row[CoupleDailyQuestions.day], row[CoupleDailyQuestions.questionKey], row[CoupleDailyQuestions.ownQuestionId])

/**
 * Welche Frage dieses Paar heute bekommt: zuerst eine eigene, die ein Partner geschrieben hat (die am längsten wartende, nie an zwei Tagen hintereinander,
 * siehe [DailyOwn.pick]); sonst eine aus dem Pool, die es noch nie hatte; sind alle durch, die am längsten nicht gestellte.
 */
private fun ensureDay(coupleId: UUID, day: LocalDate): CoupleDay = transaction {
    fun load() = CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day eq day) }.singleOrNull()?.let { CoupleDay.from(it) }
    load()?.let { return@transaction it }
    val previousWasOwn = CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day less day) }
        .orderBy(CoupleDailyQuestions.day, SortOrder.DESC).limit(1).firstOrNull()?.get(CoupleDailyQuestions.ownQuestionId) != null
    val open = CoupleQuestions.select { (CoupleQuestions.coupleId eq coupleId) and CoupleQuestions.usedDay.isNull() }
        .map { DailyOwn.Open(it[CoupleQuestions.id].value, it[CoupleQuestions.authorId], it[CoupleQuestions.createdAt]) }
    val own = DailyOwn.pick(open, previousWasOwn)
    if (own != null) {
        val inserted = CoupleDailyQuestions.insertIgnore {
            it[CoupleDailyQuestions.coupleId] = coupleId
            it[CoupleDailyQuestions.day] = day
            it[questionKey] = DailyOwn.KEY
            it[ownQuestionId] = own.id
        }.insertedCount > 0
        // Nur wer die Zeile wirklich angelegt hat, verbraucht die Frage (ein gleichzeitiger zweiter Abruf lässt sie stehen)
        if (inserted) CoupleQuestions.update({ CoupleQuestions.id eq own.id }) { it[usedDay] = day }
        return@transaction load()!!
    }
    val used = CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.questionKey neq DailyOwn.KEY) }
        .orderBy(CoupleDailyQuestions.day, SortOrder.DESC).map { it[CoupleDailyQuestions.questionKey] }
    val all = DailyQuestions.selectAll().map { it[DailyQuestions.key] }
    val fresh = all.filter { it !in used.toSet() }
    // used ist neueste zuerst: die zuletzt gestellte steht vorn, die am längsten nicht gestellte hinten
    val key = (fresh.ifEmpty { all.filter { it in used }.sortedByDescending { used.indexOf(it) }.take(maxOf(1, all.size / 4)) }).randomOrNull()
        ?: error("Keine Fragen vorhanden")
    CoupleDailyQuestions.insertIgnore {
        it[CoupleDailyQuestions.coupleId] = coupleId
        it[CoupleDailyQuestions.day] = day
        it[questionKey] = key
    }
    load()!!
}

/** Text einer eigenen Frage des Paars; leer, wenn sie nicht (mehr) da ist. */
internal fun ownQuestionText(id: UUID?): String? = id?.let { transaction { CoupleQuestions.select { CoupleQuestions.id eq it }.singleOrNull()?.get(CoupleQuestions.text) } }

/** Die Person, die die eigene Frage geschrieben hat (für den Export). */
internal fun ownQuestionAuthor(id: UUID): UUID? = transaction { CoupleQuestions.select { CoupleQuestions.id eq id }.singleOrNull()?.get(CoupleQuestions.authorId) }

/** Wer die eigene Frage geschrieben hat, aus Sicht von [viewer]: "me" oder "partner"; null bei Fragen aus dem Pool. */
internal fun ownQuestionAskedBy(id: UUID?, viewer: UUID): String? = id?.let {
    transaction { CoupleQuestions.select { CoupleQuestions.id eq it }.singleOrNull()?.get(CoupleQuestions.authorId) }?.let { author -> if (author == viewer) "me" else "partner" }
}

/** Text in der Sprache der Anfrage; fehlt sie, Englisch, sonst irgendeine. */
internal fun questionTextFor(key: String, language: String): String = textFor(key, language)

private fun textFor(key: String, language: String): String = transaction {
    val rows = DailyQuestionTexts.select { DailyQuestionTexts.questionKey eq key }.associate { it[DailyQuestionTexts.language] to it[DailyQuestionTexts.text] }
    rows[language] ?: rows[Localization.FALLBACK] ?: rows.values.firstOrNull() ?: key
}

private fun categoryOf(key: String): String = if (key == DailyOwn.KEY) "own" else transaction {
    DailyQuestions.select { DailyQuestions.key eq key }.singleOrNull()?.get(DailyQuestions.category) ?: "daily"
}

private fun view(coupleId: UUID, viewerId: UUID, partnerId: UUID, cd: CoupleDay, language: String): DailyQuestionResponse {
    val answers = transaction {
        DailyAnswers.select { DailyAnswers.coupleDayId eq cd.id }.associateBy { it[DailyAnswers.userId] }
    }
    val mine = answers[viewerId]
    val theirs = answers[partnerId]
    return DailyQuestionResponse(
        day = cd.day.toString(),
        questionKey = cd.questionKey,
        category = categoryOf(cd.questionKey),
        text = ownQuestionText(cd.ownId) ?: textFor(cd.questionKey, language),
        myAnswer = mine?.get(DailyAnswers.text),
        myAnsweredAt = mine?.get(DailyAnswers.updatedAt)?.toString(),
        partnerAnswered = theirs != null,
        // Erst nach der eigenen Antwort sichtbar
        partnerAnswer = if (mine != null) theirs?.get(DailyAnswers.text) else null,
        partnerAnsweredAt = if (mine != null) theirs?.get(DailyAnswers.updatedAt)?.toString() else null,
        own = cd.ownId != null,
        askedBy = ownQuestionAskedBy(cd.ownId, viewerId)
    )
}

/** Löscht alle Fragen-Tage und Antworten eines Paars (Konto- und Paarlöschung). */
fun deleteDailyData(coupleId: UUID) {
    transaction {
        val ids = CoupleDailyQuestions.select { CoupleDailyQuestions.coupleId eq coupleId }.map { it[CoupleDailyQuestions.id].value }
        if (ids.isNotEmpty()) DailyAnswers.deleteWhere { it.run { DailyAnswers.coupleDayId inList ids } }
        CoupleDailyQuestions.deleteWhere { it.run { CoupleDailyQuestions.coupleId eq coupleId } }
        CoupleQuestions.deleteWhere { it.run { CoupleQuestions.coupleId eq coupleId } }
    }
}

/**
 * Stündlich: ab 9 Uhr (Ortszeit der Tagesgrenze) bekommt jedes Paar die Frage des Tages und eine Meldung ohne Inhalt.
 * Die Frage selbst entsteht auch beim ersten Abruf, die Meldung geht pro Tag nur einmal raus.
 */
fun dailyTickAll() {
    if (LocalTime.now(java.time.ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin")).hour < 9) return
    val today = streakToday()
    val couples = transaction {
        Couples.select { Couples.dissolvedAt.isNull() }.map { Triple(it[Couples.id].value, it[Couples.userAId].value, it[Couples.userBId].value) }
    }
    couples.forEach { (coupleId, a, b) ->
        runCatching {
            val cd = ensureDay(coupleId, today)
            val first = transaction {
                CoupleDailyQuestions.update({ (CoupleDailyQuestions.id eq cd.id) and (CoupleDailyQuestions.notified eq false) }) { it[notified] = true } > 0
            }
            if (first) listOf(a, b).forEach { PushDispatcher.notify(it, "daily_new") }
        }
    }
}

fun Route.dailyRoutes() {
    route("/daily") {

        get {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: run {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                return@get
            }
            val cd = ensureDay(partner.coupleId, streakToday())
            call.respond(view(partner.coupleId, userId, partner.partnerId, cd, Localization.languageOf(call)))
        }

        put("/answer") {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: run {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                return@put
            }
            answerLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            val text = call.receive<DailyAnswerRequest>().text.trim()
            if (text.isEmpty() || text.length > MAX_ANSWER) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Die Antwort muss zwischen 1 und 1000 Zeichen lang sein"))
                return@put
            }
            val cd = ensureDay(partner.coupleId, streakToday())
            val now = Instant.now()
            val first = transaction {
                val existing = DailyAnswers.select { (DailyAnswers.coupleDayId eq cd.id) and (DailyAnswers.userId eq userId) }.singleOrNull()
                if (existing == null) {
                    DailyAnswers.insert { it[coupleDayId] = cd.id; it[DailyAnswers.userId] = userId; it[DailyAnswers.text] = text }
                    true
                } else {
                    DailyAnswers.update({ DailyAnswers.id eq existing[DailyAnswers.id].value }) { it[DailyAnswers.text] = text; it[updatedAt] = now }
                    false
                }
            }
            if (first) {
                // Zählt als Tagesaktivität für die Streak; die Meldung enthält keine Inhalte
                recordActivity(userId)
                recordEvent(partner.coupleId, userId, "daily_answered", "day" to cd.day.toString())
                PointsEngine.award(partner.coupleId, userId, "daily:${cd.day}", PointRules.DAILY)
                PushDispatcher.notify(partner.partnerId, "partner_daily", from = userId)
            }
            call.respond(view(partner.coupleId, userId, partner.partnerId, cd, Localization.languageOf(call)))
        }

        // Eigene Fragen: wer eine schreibt, sieht sie nur selbst, bis sie dran ist
        route("/questions") {
            fun ownList(userId: UUID, coupleId: UUID, partnerId: UUID): OwnQuestionsResponse = transaction {
                val open = CoupleQuestions.select { (CoupleQuestions.coupleId eq coupleId) and CoupleQuestions.usedDay.isNull() }.orderBy(CoupleQuestions.createdAt, SortOrder.ASC).toList()
                OwnQuestionsResponse(
                    mine = open.filter { it[CoupleQuestions.authorId] == userId }.map { OwnQuestionDto(it[CoupleQuestions.id].value.toString(), it[CoupleQuestions.text], it[CoupleQuestions.createdAt].toString()) },
                    partnerOpen = open.count { it[CoupleQuestions.authorId] == partnerId },
                    maxOpen = DailyOwn.MAX_OPEN_PER_AUTHOR, maxText = DailyOwn.MAX_TEXT
                )
            }

            get {
                val userId = call.currentUserId()
                val partner = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                call.respond(ownList(userId, partner.coupleId, partner.partnerId))
            }

            post {
                val userId = call.currentUserId()
                val partner = findPartner(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                ownLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val text = (sanitizeText(call.receive<OwnQuestionRequest>().text, DailyOwn.MAX_TEXT) as? TextInput.Ok)?.value
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Die Frage muss zwischen 1 und 200 Zeichen lang sein"))
                val full = transaction {
                    CoupleQuestions.select { (CoupleQuestions.coupleId eq partner.coupleId) and (CoupleQuestions.authorId eq userId) and CoupleQuestions.usedDay.isNull() }.count() >= DailyOwn.MAX_OPEN_PER_AUTHOR
                }
                if (full) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du hast schon 5 Fragen vorbereitet. Warte, bis eine gestellt wurde."))
                transaction {
                    CoupleQuestions.insert {
                        it[coupleId] = partner.coupleId
                        it[authorId] = userId
                        it[CoupleQuestions.text] = text
                    }
                }
                call.respond(HttpStatusCode.Created, ownList(userId, partner.coupleId, partner.partnerId))
            }

            delete("/{id}") {
                val userId = call.currentUserId()
                val partner = findPartner(userId) ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                val id = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull() ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Frage nicht gefunden"))
                val couple = partner.coupleId
                // Nur die eigene, noch wartende Frage lässt sich zurückziehen (eine gestellte gehört zum Verlauf)
                val deleted = transaction {
                    CoupleQuestions.deleteWhere { it.run { (CoupleQuestions.id eq id) and (CoupleQuestions.coupleId eq couple) and (CoupleQuestions.authorId eq userId) and CoupleQuestions.usedDay.isNull() } }
                }
                if (deleted == 0) return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Frage nicht gefunden"))
                call.respond(ownList(userId, partner.coupleId, partner.partnerId))
            }
        }

        get("/history") {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: run {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                return@get
            }
            val language = Localization.languageOf(call)
            val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 30).coerceIn(1, 60)
            val before = call.request.queryParameters["before"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: streakToday()
            val rows = transaction {
                CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq partner.coupleId) and (CoupleDailyQuestions.day less before) }
                    .orderBy(CoupleDailyQuestions.day, SortOrder.DESC).limit(limit + 1)
                    .map { CoupleDay.from(it) }
            }
            val items = rows.take(limit).map { cd ->
                val v = view(partner.coupleId, userId, partner.partnerId, cd, language)
                DailyHistoryItem(v.day, v.category, v.text, v.myAnswer, v.partnerAnswered, v.partnerAnswer, v.own, v.askedBy)
            }
            call.respond(DailyHistoryResponse(items, rows.size > limit))
        }
    }
}
