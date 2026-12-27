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
private val reactionLimiter = RateLimiter(60, Duration.ofHours(1))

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
    val askedBy: String? = null,
    /** Eine Frage von damals (Punkt 28): wann sie zuerst gestellt wurde und, sobald man heute selbst geantwortet hat, die Antworten von damals */
    val repeat: DailyRepeatView? = null,
    /** Reaktionen (Punkt 27): meine auf die Antwort der anderen Person und ihre auf meine (`new`, `heart`, `more`) */
    val myReaction: String? = null,
    val partnerReaction: String? = null
)

/** Die Antworten von damals; [myAnswer] und [partnerAnswer] stehen erst da, wenn man heute selbst geantwortet hat (damit die neue Antwort frisch bleibt). */
@Serializable
data class DailyRepeatView(val day: String, val myAnswer: String? = null, val partnerAnswer: String? = null)

@Serializable
data class DailyAnswerRequest(val text: String)

/** [reaction] null nimmt die Reaktion zurück; [day] leer = heute. */
@Serializable
data class DailyReactionRequest(val reaction: String? = null, val day: String? = null)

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
    val askedBy: String? = null,
    /** Bei einer Frage von damals: der Tag, an dem sie zuerst gestellt wurde */
    val repeatOf: String? = null,
    val myReaction: String? = null,
    val partnerReaction: String? = null
)

@Serializable
data class DailyHistoryResponse(val items: List<DailyHistoryItem>, val hasMore: Boolean)

private data class CoupleDay(val id: UUID, val day: LocalDate, val questionKey: String, val ownId: UUID? = null, val repeatOf: UUID? = null) {
    companion object
}

private fun CoupleDay.Companion.from(row: org.jetbrains.exposed.sql.ResultRow) =
    CoupleDay(row[CoupleDailyQuestions.id].value, row[CoupleDailyQuestions.day], row[CoupleDailyQuestions.questionKey], row[CoupleDailyQuestions.ownQuestionId], row[CoupleDailyQuestions.repeatOf])

/** Die früheren Tage eines Paars für [DailyRepeat] (mit der Angabe, ob beide geantwortet haben). */
private fun pastDays(coupleId: UUID, before: LocalDate): List<DailyRepeat.Past> {
    val rows = CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day less before) }.toList()
    if (rows.isEmpty()) return emptyList()
    val answered = DailyAnswers.select { DailyAnswers.coupleDayId inList rows.map { it[CoupleDailyQuestions.id].value } }
        .groupBy({ it[DailyAnswers.coupleDayId] }, { it[DailyAnswers.userId] }).mapValues { it.value.toSet().size }
    return rows.map {
        val id = it[CoupleDailyQuestions.id].value
        DailyRepeat.Past(id, it[CoupleDailyQuestions.day], it[CoupleDailyQuestions.questionKey], (answered[id] ?: 0) >= 2, it[CoupleDailyQuestions.ownQuestionId] != null, it[CoupleDailyQuestions.repeatOf])
    }
}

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
    // Etwa einmal im Monat eine Frage von damals (Punkt 28)
    DailyRepeat.pick(day, pastDays(coupleId, day))?.let { past ->
        CoupleDailyQuestions.insertIgnore {
            it[CoupleDailyQuestions.coupleId] = coupleId
            it[CoupleDailyQuestions.day] = day
            it[questionKey] = past.key
            it[repeatOf] = past.id
        }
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
        askedBy = ownQuestionAskedBy(cd.ownId, viewerId),
        repeat = cd.repeatOf?.let { repeatView(it, viewerId, partnerId, answered = mine != null) },
        // Meine Reaktion steht an der Antwort der anderen Person, ihre an meiner; beide erst, wenn ich geantwortet habe
        myReaction = if (mine != null) theirs?.get(DailyAnswers.reaction) else null,
        partnerReaction = mine?.get(DailyAnswers.reaction)
    )
}

/** Die Antworten vom Tag [originalId]; ohne die heutige eigene Antwort nur der Tag. Null, wenn es den Tag nicht mehr gibt. */
private fun repeatView(originalId: UUID, viewerId: UUID, partnerId: UUID, answered: Boolean): DailyRepeatView? = transaction {
    val day = CoupleDailyQuestions.select { CoupleDailyQuestions.id eq originalId }.singleOrNull()?.get(CoupleDailyQuestions.day) ?: return@transaction null
    if (!answered) return@transaction DailyRepeatView(day.toString())
    val then = DailyAnswers.select { DailyAnswers.coupleDayId eq originalId }.associate { it[DailyAnswers.userId] to it[DailyAnswers.text] }
    DailyRepeatView(day.toString(), then[viewerId], then[partnerId])
}

/** Der Tag, an dem eine wiederholte Frage zuerst gestellt wurde (für Verlauf, Zeitleiste und Export). */
internal fun repeatOriginDay(originalId: UUID?): String? = originalId?.let { id ->
    transaction { CoupleDailyQuestions.select { CoupleDailyQuestions.id eq id }.singleOrNull()?.get(CoupleDailyQuestions.day)?.toString() }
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
            // Bei einer Frage von damals ein eigener Satz („Eine Frage von damals ist zurück“), weiter ohne Inhalt
            if (first) listOf(a, b).forEach { if (cd.repeatOf != null) PushDispatcher.notify(it, "daily_new", "action" to "repeat") else PushDispatcher.notify(it, "daily_new") }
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

        // Eine vergangene Frage nachträglich beantworten (wer sie damals nicht beantwortet hat); bewusst ohne Punkte und ohne Streak für den alten Tag
        put("/answer/{day}") {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: run {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
                return@put
            }
            answerLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            val day = runCatching { LocalDate.parse(call.parameters["day"]) }.getOrNull()
                ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Diese Frage gibt es nicht"))
            if (!day.isBefore(streakToday())) return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Für heute nutze die normale Antwort"))
            val text = call.receive<DailyAnswerRequest>().text.trim()
            if (text.isEmpty() || text.length > MAX_ANSWER) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Die Antwort muss zwischen 1 und 1000 Zeichen lang sein"))
                return@put
            }
            val couple = partner.coupleId
            val cd = transaction {
                CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq couple) and (CoupleDailyQuestions.day eq day) }.singleOrNull()?.let { CoupleDay.from(it) }
            } ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Diese Frage gibt es nicht"))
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
                recordEvent(couple, userId, "daily_answered", "day" to day.toString())
                PushDispatcher.notify(partner.partnerId, "partner_daily", from = userId)
            }
            call.respond(view(couple, userId, partner.partnerId, cd, Localization.languageOf(call)))
        }

        // Reaktion auf die Antwort der anderen Person (Roadmap Punkt 27): ein Tipp, eine je Antwort, ersetzbar; die Meldung trägt nur den Schlüssel
        put("/reaction") {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Frage des Tages"))
            reactionLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            val req = call.receive<DailyReactionRequest>()
            val reaction = req.reaction?.trim()?.takeIf { it.isNotEmpty() }
            if (!GestureMath.validReaction(reaction)) return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Unbekannte Reaktion"))
            val day = req.day?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Diesen Tag gibt es nicht")) }
                ?: streakToday()
            val couple = partner.coupleId
            val cd = transaction {
                CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq couple) and (CoupleDailyQuestions.day eq day) }.singleOrNull()?.let { CoupleDay.from(it) }
            } ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Diesen Tag gibt es nicht"))
            val answers = transaction { DailyAnswers.select { DailyAnswers.coupleDayId eq cd.id }.associateBy { it[DailyAnswers.userId] } }
            val theirs = answers[partner.partnerId]
            // Reagieren geht nur auf eine Antwort, die man sieht: also erst nach der eigenen
            if (answers[userId] == null || theirs == null) return@put call.respond(HttpStatusCode.Conflict, ErrorResponse("Reagieren geht erst, wenn ihr beide geantwortet habt"))
            val before = theirs[DailyAnswers.reaction]
            if (before != reaction) {
                transaction {
                    DailyAnswers.update({ DailyAnswers.id eq theirs[DailyAnswers.id].value }) {
                        it[DailyAnswers.reaction] = reaction
                        it[reactionAt] = reaction?.let { Instant.now() }
                    }
                }
                // Zurücknehmen bleibt still; eine neue Reaktion meldet sich (ohne Inhalt, nur der Schlüssel)
                if (reaction != null) PushDispatcher.notify(partner.partnerId, "partner_daily", "action" to "reaction", "reaction" to reaction, from = userId)
            }
            call.respond(view(couple, userId, partner.partnerId, cd, Localization.languageOf(call)))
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
                DailyHistoryItem(v.day, v.category, v.text, v.myAnswer, v.partnerAnswered, v.partnerAnswer, v.own, v.askedBy, v.repeat?.day, v.myReaction, v.partnerReaction)
            }
            call.respond(DailyHistoryResponse(items, rows.size > limit))
        }
    }
}
