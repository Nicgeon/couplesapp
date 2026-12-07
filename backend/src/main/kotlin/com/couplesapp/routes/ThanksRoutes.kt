package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ThanksNotes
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
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Das Dankbarkeitsglas (Roadmap Punkt 24): kurze Danke-Zettel an die andere Person, die sie auffaltet und mit einem Herz beantworten kann. Nie gezählt,
// nie verglichen, keine Punkte (Leitlinie 10). Meldungen tragen nie den Text eines Zettels.

/**
 * Ein Zettel aus Sicht der Person. [mine]: ich habe ihn geschrieben. Einen Zettel an mich, den ich noch nicht aufgefaltet habe, liefert der Server ohne
 * Text ([text] leer), bis ich ihn auffalte.
 */
@Serializable data class ThanksNoteDto(
    val id: String, val text: String, val color: String, val mine: Boolean, val createdAt: String, val read: Boolean, val heart: Boolean
)

/** Das Glas: alle Zettel beider (neueste zuerst), wie viele an mich noch gefaltet sind, Grenzen und wie viele ich heute schon geschrieben habe. */
@Serializable data class ThanksOverview(
    val notes: List<ThanksNoteDto>, val unread: Int, val textMax: Int, val perDay: Int, val writtenToday: Int, val colors: List<String>
)

@Serializable data class ThanksRequest(val text: String? = null, val color: String? = null)

/** Ein Zettel der Woche im Rückblick und im Wochengespräch (eigene immer, an mich nur aufgefaltete). */
@Serializable data class ReviewThanks(val text: String, val color: String, val mine: Boolean, val day: String, val heart: Boolean)

/** Reine Regeln des Glases (getestet in `ThanksMathTest`). */
object ThanksMath {
    const val TEXT_MAX = 140
    /** Höchstens so viele Zettel schreibt eine Person am Tag (gegen versehentliches Fluten, nicht als Ziel). */
    const val PER_DAY = 10
    /** So viele Zettel liefert das Glas höchstens (die neuesten). */
    const val LISTED = 300
    val COLORS = listOf("honey", "rose", "sage", "sky", "lilac")

    /** Den Text eines Zettels sieht, wer ihn geschrieben hat, und die andere Person erst nach dem Auffalten. */
    fun visibleText(mine: Boolean, read: Boolean, text: String): String = if (mine || read) text else ""

    /** Zurücknehmen geht nur beim eigenen Zettel, solange er noch nicht aufgefaltet ist. */
    fun canWithdraw(mine: Boolean, read: Boolean): Boolean = mine && !read

    /** Auffalten und das Herz gibt es nur bei Zetteln an mich. */
    fun canAnswer(mine: Boolean): Boolean = !mine
}

private val thanksWrites = RateLimiter(60, Duration.ofHours(1))
private val thanksReads = RateLimiter(120, Duration.ofMinutes(10))

private suspend fun ApplicationCall.thanksBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

private fun noteDto(r: ResultRow, me: UUID): ThanksNoteDto {
    val mine = r[ThanksNotes.fromId] == me
    val read = r[ThanksNotes.readAt] != null
    return ThanksNoteDto(
        id = r[ThanksNotes.id].value.toString(), text = ThanksMath.visibleText(mine, read, r[ThanksNotes.text]), color = r[ThanksNotes.color],
        mine = mine, createdAt = r[ThanksNotes.createdAt].toString(), read = read, heart = r[ThanksNotes.heartAt] != null
    )
}

private fun dayStartInstant(): Instant = streakToday().atStartOfDay(STREAK_ZONE).toInstant()

private fun thanksOf(userId: UUID, coupleId: UUID): ThanksOverview = transaction {
    val rows = ThanksNotes.select { ThanksNotes.coupleId eq coupleId }.orderBy(ThanksNotes.createdAt, SortOrder.DESC).limit(ThanksMath.LISTED).toList()
    val today = dayStartInstant()
    val written = ThanksNotes.select { (ThanksNotes.coupleId eq coupleId) and (ThanksNotes.fromId eq userId) and (ThanksNotes.createdAt greaterEq today) }.count().toInt()
    val unread = ThanksNotes.select { (ThanksNotes.coupleId eq coupleId) and (ThanksNotes.fromId neq userId) and ThanksNotes.readAt.isNull() }.count().toInt()
    ThanksOverview(rows.map { noteDto(it, userId) }, unread, ThanksMath.TEXT_MAX, ThanksMath.PER_DAY, written, ThanksMath.COLORS)
}

/** Die Zettel einer Woche (Montag [weekStart] bis Sonntag) aus Sicht von [viewer]: eigene immer, an mich nur aufgefaltete; älteste zuerst. */
fun thanksOfWeek(coupleId: UUID, viewer: UUID, weekStart: LocalDate): List<ReviewThanks> {
    val from = weekStart.atStartOfDay(STREAK_ZONE).toInstant()
    val to = weekStart.plusDays(7).atStartOfDay(STREAK_ZONE).toInstant()
    return transaction {
        ThanksNotes.select { (ThanksNotes.coupleId eq coupleId) and (ThanksNotes.createdAt greaterEq from) and (ThanksNotes.createdAt less to) }
            .orderBy(ThanksNotes.createdAt, SortOrder.ASC).toList()
    }.mapNotNull { r ->
        val mine = r[ThanksNotes.fromId] == viewer
        val read = r[ThanksNotes.readAt] != null
        if (!mine && !read) return@mapNotNull null
        ReviewThanks(r[ThanksNotes.text], r[ThanksNotes.color], mine, r[ThanksNotes.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), r[ThanksNotes.heartAt] != null)
    }
}

/** Löscht das Glas eines Paars (Konto- und Paarlöschung). */
fun deleteThanksData(couple: UUID) {
    transaction { ThanksNotes.deleteWhere { it.run { ThanksNotes.coupleId eq couple } } }
}

fun Route.thanksRoutes() {
    route("/thanks") {
        get {
            val userId = call.currentUserId()
            thanksReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val p = findPartner(userId) ?: return@get call.thanksBad("Du brauchst einen verknüpften Partner für das Dankbarkeitsglas")
            call.respond(thanksOf(userId, p.coupleId))
        }

        // Einen Zettel ins Glas legen: die andere Person bekommt eine Meldung ohne den Text; zählt für den Streak wie eine Berührung
        post {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.thanksBad("Du brauchst einen verknüpften Partner für das Dankbarkeitsglas")
            val req = call.receive<ThanksRequest>()
            val text = (sanitizeText(req.text, ThanksMath.TEXT_MAX) as? TextInput.Ok)?.value
                ?: return@post call.thanksBad("Der Zettel braucht einen Text von höchstens ${ThanksMath.TEXT_MAX} Zeichen")
            val color = req.color ?: "honey"
            if (color !in ThanksMath.COLORS) return@post call.thanksBad("Unbekannte Farbe")
            thanksWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val couple = p.coupleId
            val today = dayStartInstant()
            val ok = transaction {
                val written = ThanksNotes.select { (ThanksNotes.coupleId eq couple) and (ThanksNotes.fromId eq userId) and (ThanksNotes.createdAt greaterEq today) }.count()
                if (written >= ThanksMath.PER_DAY) return@transaction false
                ThanksNotes.insert { it[coupleId] = couple; it[fromId] = userId; it[ThanksNotes.text] = text; it[ThanksNotes.color] = color }
                true
            }
            if (!ok) return@post call.thanksBad("Heute hast du schon ${ThanksMath.PER_DAY} Zettel geschrieben", HttpStatusCode.TooManyRequests)
            recordActivity(userId)
            recordEvent(couple, userId, "thanks_note")
            PushDispatcher.notify(p.partnerId, "thanks", "action" to "note", from = userId)
            call.respond(thanksOf(userId, couple))
        }

        route("/{id}") {
            /** Lädt den Zettel des Paars oder antwortet selbst mit 404; null heißt: schon geantwortet. */
            suspend fun ApplicationCall.note(coupleId: UUID): ResultRow? {
                val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
                val row = id?.let { nid -> transaction { ThanksNotes.select { (ThanksNotes.id eq nid) and (ThanksNotes.coupleId eq coupleId) }.singleOrNull() } }
                if (row == null) thanksBad("Zettel nicht gefunden", HttpStatusCode.NotFound)
                return row
            }

            // Auffalten: erst jetzt kommt der Text; die schreibende Person sieht still, dass er angekommen ist
            post("/read") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.thanksBad("Du brauchst einen verknüpften Partner für das Dankbarkeitsglas")
                val row = call.note(p.coupleId) ?: return@post
                if (!ThanksMath.canAnswer(row[ThanksNotes.fromId] == userId)) return@post call.thanksBad("Diesen Zettel hast du selbst geschrieben", HttpStatusCode.Conflict)
                thanksWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val id = row[ThanksNotes.id].value
                if (row[ThanksNotes.readAt] == null) {
                    transaction { ThanksNotes.update({ ThanksNotes.id eq id }) { it[readAt] = Instant.now() } }
                    PushDispatcher.notify(p.partnerId, "thanks", "action" to "changed", from = userId)
                }
                call.respond(thanksOf(userId, p.coupleId))
            }

            // Ein Herz zurück: die schreibende Person sieht „hat sich gefreut“ (einmal je Zettel)
            post("/heart") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.thanksBad("Du brauchst einen verknüpften Partner für das Dankbarkeitsglas")
                val row = call.note(p.coupleId) ?: return@post
                if (!ThanksMath.canAnswer(row[ThanksNotes.fromId] == userId)) return@post call.thanksBad("Diesen Zettel hast du selbst geschrieben", HttpStatusCode.Conflict)
                thanksWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val id = row[ThanksNotes.id].value
                if (row[ThanksNotes.heartAt] == null) {
                    val now = Instant.now()
                    transaction { ThanksNotes.update({ ThanksNotes.id eq id }) { it[heartAt] = now; if (row[ThanksNotes.readAt] == null) it[readAt] = now } }
                    PushDispatcher.notify(p.partnerId, "thanks", "action" to "heart", from = userId)
                }
                call.respond(thanksOf(userId, p.coupleId))
            }

            // Zurücknehmen: nur der eigene Zettel und nur, solange er noch nicht aufgefaltet ist
            delete {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@delete call.thanksBad("Du brauchst einen verknüpften Partner für das Dankbarkeitsglas")
                val row = call.note(p.coupleId) ?: return@delete
                val mine = row[ThanksNotes.fromId] == userId
                if (!mine) return@delete call.thanksBad("Zettel nicht gefunden", HttpStatusCode.NotFound)
                if (!ThanksMath.canWithdraw(mine, row[ThanksNotes.readAt] != null)) return@delete call.thanksBad("Dieser Zettel ist schon aufgefaltet", HttpStatusCode.Conflict)
                thanksWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@delete }
                val id = row[ThanksNotes.id].value
                transaction { ThanksNotes.deleteWhere { it.run { (ThanksNotes.id eq id) and ThanksNotes.readAt.isNull() } } }
                PushDispatcher.notify(p.partnerId, "thanks", "action" to "changed", from = userId)
                call.respond(thanksOf(userId, p.coupleId))
            }
        }
    }
}
