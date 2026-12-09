package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ReconcileNotes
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
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// „Wenn’s knirscht“ (Roadmap Punkt 26): Auszeit nehmen, versöhnen, sanft anfangen (das Letzte nur auf dem Gerät). Bewusst ohne Punkte, ohne Streak,
// ohne Ereignisprotokoll: nichts davon erscheint im Rückblick, in der Zeitleiste oder einer Statistik. Die Auszeit liegt nur im Speicher, bis sie vorbei
// ist; Meldungen tragen nie einen Text, nur feste Bausteine (Minuten, Schlüssel der Antwort).

/** Eine laufende Auszeit aus Sicht der Person: [mine] heißt, ich habe sie genommen. */
@Serializable data class QuarrelPauseDto(val mine: Boolean, val minutes: Int, val startedAt: String, val endsAt: String)

/** Ein Satz, der die Hand reicht. [reply] ist der Schlüssel der festen Antwort (`yes`, `later`, `thanks`) oder null. */
@Serializable data class ReconcileDto(
    val id: String, val text: String, val mine: Boolean, val createdAt: String, val read: Boolean, val reply: String? = null, val replyAt: String? = null
)

/** Die Seite: meine und die Auszeit der anderen Person, die letzten Sätze beider (neueste zuerst), was an mich noch ohne Antwort ist, Grenzen. */
@Serializable data class QuarrelOverview(
    val myPause: QuarrelPauseDto? = null,
    val partnerPause: QuarrelPauseDto? = null,
    val notes: List<ReconcileDto> = emptyList(),
    val waiting: Int = 0,
    val textMax: Int = QuarrelMath.TEXT_MAX,
    val perDay: Int = QuarrelMath.PER_DAY,
    val sentToday: Int = 0,
    val minutes: List<Int> = QuarrelMath.MINUTES,
    val replies: List<String> = QuarrelMath.REPLIES
)

@Serializable data class QuarrelPauseRequest(val minutes: Int = 0)
@Serializable data class ReconcileRequest(val text: String? = null)
@Serializable data class ReconcileReplyRequest(val reply: String? = null)

/** Reine Regeln (getestet in `QuarrelMathTest`). */
object QuarrelMath {
    /** Wie lange eine Auszeit dauern darf (Forschung: etwa 20 Minuten, bis sich der Körper beruhigt). */
    val MINUTES = listOf(20, 25, 30)
    /** Die festen Antworten auf einen Satz, der die Hand reicht. */
    val REPLIES = listOf("yes", "later", "thanks")
    const val TEXT_MAX = 300
    const val PER_DAY = 10
    /** So viele Sätze zeigt die Seite (die neuesten). */
    const val LISTED = 30

    fun validMinutes(m: Int): Boolean = m in MINUTES
    fun validReply(r: String?): Boolean = r in REPLIES

    /** Antworten geht nur auf Sätze an mich und nur einmal. */
    fun canReply(mine: Boolean, replied: Boolean): Boolean = !mine && !replied

    /** Die Auszeit läuft noch. */
    fun running(endsAt: Instant, now: Instant): Boolean = endsAt.isAfter(now)

    /** Die feste Antwort als Satz (für den Export, in der Sprache der Person). */
    fun replyText(key: String?, language: String): String? = when (key) {
        "yes" -> if (language == "en") "Yes, gladly" else "Ja, gern"
        "later" -> if (language == "en") "I need a little more time" else "Ich brauche noch ein bisschen"
        "thanks" -> if (language == "en") "Thank you for saying that" else "Danke, dass du das sagst"
        else -> null
    }
}

/** Eine laufende Auszeit; liegt nur im Speicher und ist nach einem Neustart weg (die Erinnerung stellt jedes Handy selbst). */
private data class Pause(val coupleId: UUID, val minutes: Int, val startedAt: Instant, val endsAt: Instant)

/** Laufende Auszeiten je Person. */
private val pauses = ConcurrentHashMap<UUID, Pause>()

private val quarrelWrites = RateLimiter(60, Duration.ofHours(1))
private val pauseStarts = RateLimiter(6, Duration.ofHours(1))
private val quarrelReads = RateLimiter(240, Duration.ofMinutes(10))

private suspend fun ApplicationCall.quarrelBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

private fun pauseOf(userId: UUID, coupleId: UUID, mine: Boolean, now: Instant): QuarrelPauseDto? {
    val p = pauses[userId] ?: return null
    if (p.coupleId != coupleId || !QuarrelMath.running(p.endsAt, now)) { pauses.remove(userId, p); return null }
    return QuarrelPauseDto(mine, p.minutes, p.startedAt.toString(), p.endsAt.toString())
}

private fun reconcileDto(r: ResultRow, me: UUID) = ReconcileDto(
    id = r[ReconcileNotes.id].value.toString(), text = r[ReconcileNotes.text], mine = r[ReconcileNotes.fromId] == me,
    createdAt = r[ReconcileNotes.createdAt].toString(), read = r[ReconcileNotes.readAt] != null,
    reply = r[ReconcileNotes.reply], replyAt = r[ReconcileNotes.replyAt]?.toString()
)

private fun quarrelOf(userId: UUID, partnerId: UUID, coupleId: UUID, now: Instant = Instant.now()): QuarrelOverview = transaction {
    val rows = ReconcileNotes.select { ReconcileNotes.coupleId eq coupleId }.orderBy(ReconcileNotes.createdAt, SortOrder.DESC).limit(QuarrelMath.LISTED).toList()
    val today = streakToday().atStartOfDay(STREAK_ZONE).toInstant()
    val sent = ReconcileNotes.select { (ReconcileNotes.coupleId eq coupleId) and (ReconcileNotes.fromId eq userId) and (ReconcileNotes.createdAt greaterEq today) }.count().toInt()
    val waiting = ReconcileNotes.select { (ReconcileNotes.coupleId eq coupleId) and (ReconcileNotes.fromId neq userId) and ReconcileNotes.reply.isNull() }.count().toInt()
    QuarrelOverview(
        myPause = pauseOf(userId, coupleId, true, now), partnerPause = pauseOf(partnerId, coupleId, false, now),
        notes = rows.map { reconcileDto(it, userId) }, waiting = waiting, sentToday = sent
    )
}

/** Vergisst abgelaufene Auszeiten (stündlich, die Seite räumt beim Lesen ohnehin selbst auf). */
fun sweepQuarrelPauses(now: Instant = Instant.now()): Int {
    var n = 0
    pauses.entries.removeIf { (_, p) -> (!QuarrelMath.running(p.endsAt, now)).also { if (it) n++ } }
    return n
}

/** Löscht die Sätze und laufenden Auszeiten eines Paars (Konto- und Paarlöschung). */
fun deleteQuarrelData(couple: UUID) {
    pauses.entries.removeIf { it.value.coupleId == couple }
    transaction { ReconcileNotes.deleteWhere { it.run { ReconcileNotes.coupleId eq couple } } }
}

/** Für Tests: alle Auszeiten vergessen. */
internal fun clearQuarrelPauses() = pauses.clear()

fun Route.quarrelRoutes() {
    route("/quarrel") {
        get {
            val userId = call.currentUserId()
            quarrelReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val p = findPartner(userId) ?: return@get call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
            call.respond(quarrelOf(userId, p.partnerId, p.coupleId))
        }

        // Auszeit nehmen: die andere Person bekommt den festen Satz mit den Minuten; die Erinnerung am Ende stellt jedes Handy selbst
        post("/pause") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
            val req = call.receive<QuarrelPauseRequest>()
            if (!QuarrelMath.validMinutes(req.minutes)) return@post call.quarrelBad("Eine Auszeit dauert 20, 25 oder 30 Minuten")
            pauseStarts.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val now = Instant.now()
            pauses[userId] = Pause(p.coupleId, req.minutes, now, now.plus(Duration.ofMinutes(req.minutes.toLong())))
            PushDispatcher.notify(p.partnerId, "quarrel", "action" to "pause", "minutes" to req.minutes.toString(), from = userId)
            call.respond(quarrelOf(userId, p.partnerId, p.coupleId, now))
        }

        // „Ich bin schon so weit“: die Auszeit endet früher; die andere Person erfährt es (und ihr Handy nimmt die Erinnerung zurück)
        delete("/pause") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@delete call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
            quarrelWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@delete }
            val ended = pauses.remove(userId)
            if (ended != null && QuarrelMath.running(ended.endsAt, Instant.now())) {
                PushDispatcher.notify(p.partnerId, "quarrel", "action" to "back", from = userId)
            }
            call.respond(quarrelOf(userId, p.partnerId, p.coupleId))
        }

        // Versöhnen: ein eigener Satz (die festen Sätze der App sind nur Anfänge); die Meldung trägt nie den Text
        post("/reconcile") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
            val req = call.receive<ReconcileRequest>()
            val text = (sanitizeText(req.text, QuarrelMath.TEXT_MAX) as? TextInput.Ok)?.value
                ?: return@post call.quarrelBad("Der Satz braucht einen Text von höchstens ${QuarrelMath.TEXT_MAX} Zeichen")
            quarrelWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val couple = p.coupleId
            val today = streakToday().atStartOfDay(STREAK_ZONE).toInstant()
            val ok = transaction {
                val sent = ReconcileNotes.select { (ReconcileNotes.coupleId eq couple) and (ReconcileNotes.fromId eq userId) and (ReconcileNotes.createdAt greaterEq today) }.count()
                if (sent >= QuarrelMath.PER_DAY) return@transaction false
                ReconcileNotes.insertAndGetId { it[coupleId] = couple; it[fromId] = userId; it[ReconcileNotes.text] = text }
                true
            }
            if (!ok) return@post call.quarrelBad("Heute hast du schon ${QuarrelMath.PER_DAY} Sätze geschickt", HttpStatusCode.TooManyRequests)
            PushDispatcher.notify(p.partnerId, "quarrel", "action" to "hand", from = userId)
            call.respond(quarrelOf(userId, p.partnerId, couple))
        }

        route("/reconcile/{id}") {
            suspend fun ApplicationCall.note(coupleId: UUID): ResultRow? {
                val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
                val row = id?.let { nid -> transaction { ReconcileNotes.select { (ReconcileNotes.id eq nid) and (ReconcileNotes.coupleId eq coupleId) }.singleOrNull() } }
                if (row == null) quarrelBad("Satz nicht gefunden", HttpStatusCode.NotFound)
                return row
            }

            // Gesehen: die schreibende Person erfährt es still
            post("/read") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
                val row = call.note(p.coupleId) ?: return@post
                if (row[ReconcileNotes.fromId] == userId) return@post call.quarrelBad("Diesen Satz hast du selbst geschickt", HttpStatusCode.Conflict)
                quarrelWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val id = row[ReconcileNotes.id].value
                if (row[ReconcileNotes.readAt] == null) {
                    transaction { ReconcileNotes.update({ ReconcileNotes.id eq id }) { it[readAt] = Instant.now() } }
                    PushDispatcher.notify(p.partnerId, "quarrel", "action" to "changed", from = userId)
                }
                call.respond(quarrelOf(userId, p.partnerId, p.coupleId))
            }

            // Antworten: ein fester Satz, einmal je Satz
            post("/reply") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.quarrelBad("Du brauchst einen verknüpften Partner für die Streithilfe")
                val req = call.receive<ReconcileReplyRequest>()
                if (!QuarrelMath.validReply(req.reply)) return@post call.quarrelBad("Unbekannte Antwort")
                val row = call.note(p.coupleId) ?: return@post
                if (!QuarrelMath.canReply(row[ReconcileNotes.fromId] == userId, row[ReconcileNotes.reply] != null)) {
                    return@post call.quarrelBad("Auf diesen Satz kannst du nicht mehr antworten", HttpStatusCode.Conflict)
                }
                quarrelWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val id = row[ReconcileNotes.id].value
                val reply = req.reply!!
                val now = Instant.now()
                val updated = transaction {
                    ReconcileNotes.update({ (ReconcileNotes.id eq id) and ReconcileNotes.reply.isNull() }) {
                        it[ReconcileNotes.reply] = reply; it[replyAt] = now; if (row[ReconcileNotes.readAt] == null) it[readAt] = now
                    }
                }
                if (updated == 0) return@post call.quarrelBad("Auf diesen Satz kannst du nicht mehr antworten", HttpStatusCode.Conflict)
                PushDispatcher.notify(p.partnerId, "quarrel", "action" to "reply", "reply" to reply, from = userId)
                call.respond(quarrelOf(userId, p.partnerId, p.coupleId))
            }
        }
    }
}
