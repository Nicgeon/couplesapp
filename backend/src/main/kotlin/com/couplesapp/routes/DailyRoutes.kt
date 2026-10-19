package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.CoupleDailyQuestions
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
    val partnerAnsweredAt: String? = null
)

@Serializable
data class DailyAnswerRequest(val text: String)

@Serializable
data class DailyHistoryItem(
    val day: String,
    val category: String,
    val text: String,
    val myAnswer: String? = null,
    val partnerAnswered: Boolean = false,
    val partnerAnswer: String? = null
)

@Serializable
data class DailyHistoryResponse(val items: List<DailyHistoryItem>, val hasMore: Boolean)

private data class CoupleDay(val id: UUID, val day: LocalDate, val questionKey: String)

/** Welche Frage dieses Paar heute bekommt: eine, die es noch nie hatte; sind alle durch, die am längsten nicht gestellte. */
private fun ensureDay(coupleId: UUID, day: LocalDate): CoupleDay = transaction {
    fun load() = CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day eq day) }.singleOrNull()
        ?.let { CoupleDay(it[CoupleDailyQuestions.id].value, it[CoupleDailyQuestions.day], it[CoupleDailyQuestions.questionKey]) }
    load()?.let { return@transaction it }
    val used = CoupleDailyQuestions.select { CoupleDailyQuestions.coupleId eq coupleId }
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

/** Text in der Sprache der Anfrage; fehlt sie, Englisch, sonst irgendeine. */
private fun textFor(key: String, language: String): String = transaction {
    val rows = DailyQuestionTexts.select { DailyQuestionTexts.questionKey eq key }.associate { it[DailyQuestionTexts.language] to it[DailyQuestionTexts.text] }
    rows[language] ?: rows[Localization.FALLBACK] ?: rows.values.firstOrNull() ?: key
}

private fun categoryOf(key: String): String = transaction {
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
        text = textFor(cd.questionKey, language),
        myAnswer = mine?.get(DailyAnswers.text),
        myAnsweredAt = mine?.get(DailyAnswers.updatedAt)?.toString(),
        partnerAnswered = theirs != null,
        // Erst nach der eigenen Antwort sichtbar
        partnerAnswer = if (mine != null) theirs?.get(DailyAnswers.text) else null,
        partnerAnsweredAt = if (mine != null) theirs?.get(DailyAnswers.updatedAt)?.toString() else null
    )
}

/** Löscht alle Fragen-Tage und Antworten eines Paars (Konto- und Paarlöschung). */
fun deleteDailyData(coupleId: UUID) {
    transaction {
        val ids = CoupleDailyQuestions.select { CoupleDailyQuestions.coupleId eq coupleId }.map { it[CoupleDailyQuestions.id].value }
        if (ids.isNotEmpty()) DailyAnswers.deleteWhere { it.run { DailyAnswers.coupleDayId inList ids } }
        CoupleDailyQuestions.deleteWhere { it.run { CoupleDailyQuestions.coupleId eq coupleId } }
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
                    .map { CoupleDay(it[CoupleDailyQuestions.id].value, it[CoupleDailyQuestions.day], it[CoupleDailyQuestions.questionKey]) }
            }
            val items = rows.take(limit).map { cd ->
                val v = view(partner.coupleId, userId, partner.partnerId, cd, language)
                DailyHistoryItem(v.day, v.category, v.text, v.myAnswer, v.partnerAnswered, v.partnerAnswer)
            }
            call.respond(DailyHistoryResponse(items, rows.size > limit))
        }
    }
}
