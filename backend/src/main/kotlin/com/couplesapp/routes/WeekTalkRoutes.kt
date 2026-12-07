package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ListItems
import com.couplesapp.models.SharedLists
import com.couplesapp.models.WeekTalks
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
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

// Das Wochengespräch (Roadmap Punkt 22): Am Sonntagabend schreibt jede Person für sich einen kurzen Brief (drei Dinge, die ich an dir geschätzt habe,
// was gut lief, ein Wunsch, ein Date). Erst wenn beide versiegelt haben, sieht jede den Brief der anderen; das Gespräch selbst führt ihr ohne App.
// Bewusst ohne Punkte (Leitlinie 10). Meldungen tragen nie einen Text aus dem Brief.

/** Ein Brief. [thanks] hat höchstens drei Einträge, leere fallen weg. */
@Serializable data class TalkAnswers(val thanks: List<String> = emptyList(), val wentWell: String = "", val wish: String = "", val date: String = "")

/**
 * Das Wochengespräch einer Woche aus Sicht der Person. [open]: man kann noch schreiben (das Fenster läuft und noch nicht beide haben versiegelt).
 * [partner] steht nur da, wenn beide versiegelt haben; den Entwurf der anderen Person sieht niemand. [ideas] sind offene Date-Ideen des Paars als
 * Vorschläge, nur solange man noch schreiben kann.
 */
@Serializable data class WeekTalkDto(
    val week: String,
    val opensAt: String,
    val closesAt: String,
    val open: Boolean,
    val mine: TalkAnswers? = null,
    val mineSealed: Boolean = false,
    val partnerSealed: Boolean = false,
    val partner: TalkAnswers? = null,
    val ideas: List<String> = emptyList(),
    val textMax: Int = WeekTalkMath.TEXT_MAX,
    /** Die Danke-Zettel der Woche (eigene immer, an mich nur aufgefaltete): stehen bei offenen Briefen mit im Gespräch */
    val thanks: List<ReviewThanks> = emptyList()
)

/** Speichern oder (mit [seal]) versiegeln; ein versiegelter Brief bleibt versiegelt, lässt sich aber bis zum Öffnen noch ändern. */
@Serializable data class WeekTalkRequest(
    val week: String,
    val thanks: List<String> = emptyList(),
    val wentWell: String? = null,
    val wish: String? = null,
    val date: String? = null,
    val seal: Boolean = false
)

/** Reine Regeln des Wochengesprächs (getestet in `WeekTalkMathTest`). */
object WeekTalkMath {
    const val TEXT_MAX = 200
    const val THANKS_MAX = 3
    const val IDEAS_MAX = 4
    val OPENS: LocalTime = LocalTime.of(18, 0)

    /** Das Gespräch der Woche ab [weekStart] öffnet am Sonntag dieser Woche um 18 Uhr (mit dem Brief des Vogels). */
    fun opensAt(weekStart: LocalDate, zone: ZoneId): Instant = weekStart.plusDays(6).atTime(OPENS).atZone(zone).toInstant()

    /** … und bleibt offen, bis eine Woche später das nächste öffnet. */
    fun closesAt(weekStart: LocalDate, zone: ZoneId): Instant = opensAt(weekStart.plusWeeks(1), zone)

    /** Die Woche, deren Gespräch gerade offen ist: ab Sonntag 18 Uhr die laufende, davor die vorige. Es ist immer genau eines offen. */
    fun currentWeek(now: Instant, zone: ZoneId): LocalDate {
        val week = ReviewMath.weekStartOf(now.atZone(zone).toLocalDate())
        return if (now >= opensAt(week, zone)) week else week.minusWeeks(1)
    }

    fun windowOpen(weekStart: LocalDate, now: Instant, zone: ZoneId): Boolean = now >= opensAt(weekStart, zone) && now < closesAt(weekStart, zone)

    sealed interface Clean {
        data class Ok(val answers: TalkAnswers) : Clean
        object TooLong : Clean
        object TooMany : Clean
    }

    /** Bereinigt einen Brief: Leerraum zusammengefasst, leere Dinge fallen weg, höchstens drei, jede Zeile höchstens [TEXT_MAX] Zeichen. */
    fun clean(thanks: List<String>, wentWell: String?, wish: String?, date: String?): Clean {
        fun one(raw: String?): String? = when (val t = sanitizeText(raw, TEXT_MAX)) {
            is TextInput.Ok -> t.value
            TextInput.Empty -> ""
            TextInput.TooLong -> null
        }
        if (thanks.size > THANKS_MAX) return Clean.TooMany
        val things = thanks.map { one(it) ?: return Clean.TooLong }.filter { it.isNotEmpty() }
        return Clean.Ok(TalkAnswers(things, one(wentWell) ?: return Clean.TooLong, one(wish) ?: return Clean.TooLong, one(date) ?: return Clean.TooLong))
    }

    /** Versiegeln geht erst mit mindestens einem Ding, das ich geschätzt habe. */
    fun canSeal(a: TalkAnswers): Boolean = a.thanks.isNotEmpty()

    /** Welche Meldung an die andere Person geht, wenn ich jetzt versiegle: beim ersten Versiegeln „sealed“ oder, wenn sie schon fertig ist, „open“. */
    fun pushOnSeal(wasSealed: Boolean, partnerSealed: Boolean): String? = when {
        wasSealed -> null
        partnerSealed -> "open"
        else -> "sealed"
    }
}

private val talkWrites = RateLimiter(240, Duration.ofHours(1))
private val talkReads = RateLimiter(120, Duration.ofMinutes(10))

private fun answersOf(r: ResultRow) = TalkAnswers(
    listOf(r[WeekTalks.thanks1], r[WeekTalks.thanks2], r[WeekTalks.thanks3]).filter { it.isNotEmpty() },
    r[WeekTalks.wentWell], r[WeekTalks.wish], r[WeekTalks.datePlan]
)

/** Offene Date-Ideen des Paars (die ältesten zuerst), als Vorschläge beim Schreiben. */
private fun dateIdeas(coupleId: UUID): List<String> = transaction {
    val lists = SharedLists.select { (SharedLists.coupleId eq coupleId) and (SharedLists.kind eq "dates") }.map { it[SharedLists.id].value }
    if (lists.isEmpty()) emptyList() else ListItems.select { (ListItems.listId inList lists) and ListItems.doneAt.isNull() }
        .orderBy(ListItems.createdAt, SortOrder.ASC).limit(WeekTalkMath.IDEAS_MAX).map { it[ListItems.text] }
}

/** Das Gespräch der Woche [week] aus Sicht von [viewer]; mit [withIdeas] auch die Date-Ideen (nur, solange man schreiben kann). */
fun weekTalkOf(coupleId: UUID, viewer: UUID, partnerId: UUID, week: LocalDate, withIdeas: Boolean = true, now: Instant = Instant.now()): WeekTalkDto {
    val rows = transaction { WeekTalks.select { (WeekTalks.coupleId eq coupleId) and (WeekTalks.weekStart eq week) }.toList() }
    val mine = rows.firstOrNull { it[WeekTalks.userId] == viewer }
    val theirs = rows.firstOrNull { it[WeekTalks.userId] == partnerId }
    val mineSealed = mine?.get(WeekTalks.sealedAt) != null
    val partnerSealed = theirs?.get(WeekTalks.sealedAt) != null
    val both = mineSealed && partnerSealed
    val open = !both && WeekTalkMath.windowOpen(week, now, STREAK_ZONE)
    return WeekTalkDto(
        week = week.toString(), opensAt = WeekTalkMath.opensAt(week, STREAK_ZONE).toString(), closesAt = WeekTalkMath.closesAt(week, STREAK_ZONE).toString(),
        open = open, mine = mine?.let(::answersOf), mineSealed = mineSealed, partnerSealed = partnerSealed,
        partner = if (both) theirs?.let(::answersOf) else null,
        ideas = if (open && withIdeas) dateIdeas(coupleId) else emptyList(),
        thanks = thanksOfWeek(coupleId, viewer, week)
    )
}

/** Löscht die Wochengespräche eines Paars (Konto- und Paarlöschung). */
fun deleteWeekTalkData(couple: UUID) {
    transaction { WeekTalks.deleteWhere { it.run { WeekTalks.coupleId eq couple } } }
}

private suspend fun ApplicationCall.talkBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

fun Route.weekTalkRoutes() {
    route("/review/talk") {
        // Ohne ?week das gerade offene Gespräch; ist es älter als die Verbindung des Paars, das nächste (noch zu)
        get {
            val userId = call.currentUserId()
            talkReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val p = findPartner(userId) ?: return@get call.talkBad("Du brauchst einen verknüpften Partner für das Wochengespräch")
            val pairedWeek = ReviewMath.weekStartOf(p.pairedAt.atZone(STREAK_ZONE).toLocalDate())
            val current = WeekTalkMath.currentWeek(Instant.now(), STREAK_ZONE)
            val week = when (val raw = call.request.queryParameters["week"]) {
                null -> maxOf(current, pairedWeek)
                else -> runCatching { ReviewMath.weekStartOf(LocalDate.parse(raw)) }.getOrNull()
                    ?.takeIf { it >= pairedWeek && it <= ReviewMath.weekStartOf(streakToday()) && it >= current.minusWeeks(ReviewMath.MAX_WEEKS_BACK) }
                    ?: return@get call.talkBad("Ungültige Woche")
            }
            call.respond(weekTalkOf(p.coupleId, userId, p.partnerId, week))
        }

        put {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@put call.talkBad("Du brauchst einen verknüpften Partner für das Wochengespräch")
            val req = call.receive<WeekTalkRequest>()
            val week = runCatching { LocalDate.parse(req.week) }.getOrNull() ?: return@put call.talkBad("Ungültige Woche")
            val pairedWeek = ReviewMath.weekStartOf(p.pairedAt.atZone(STREAK_ZONE).toLocalDate())
            if (week != WeekTalkMath.currentWeek(Instant.now(), STREAK_ZONE) || week < pairedWeek)
                return@put call.talkBad("Dieses Wochengespräch ist gerade nicht offen", HttpStatusCode.Conflict)
            val answers = when (val c = WeekTalkMath.clean(req.thanks, req.wentWell, req.wish, req.date)) {
                is WeekTalkMath.Clean.Ok -> c.answers
                WeekTalkMath.Clean.TooMany -> return@put call.talkBad("Höchstens drei Dinge")
                WeekTalkMath.Clean.TooLong -> return@put call.talkBad("Jede Zeile hat höchstens ${WeekTalkMath.TEXT_MAX} Zeichen")
            }
            talkWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            val couple = p.coupleId
            val partnerId = p.partnerId
            val now = Instant.now()
            // Sperrt die Paarzeile, damit zwei gleichzeitige Versiegelungen genau eine „open“-Meldung auslösen
            val outcome: String = transaction {
                Couples.select { Couples.id eq couple }.forUpdate().single()
                val rows = WeekTalks.select { (WeekTalks.coupleId eq couple) and (WeekTalks.weekStart eq week) }.toList()
                val mine = rows.firstOrNull { it[WeekTalks.userId] == userId }
                val partnerSealed = rows.firstOrNull { it[WeekTalks.userId] == partnerId }?.get(WeekTalks.sealedAt) != null
                val wasSealed = mine?.get(WeekTalks.sealedAt) != null
                if (wasSealed && partnerSealed) return@transaction "both"
                val sealNow = req.seal || wasSealed
                if (sealNow && !WeekTalkMath.canSeal(answers)) return@transaction "empty"
                val t = answers.thanks
                if (mine == null) {
                    WeekTalks.insert {
                        it[coupleId] = couple; it[weekStart] = week; it[WeekTalks.userId] = userId
                        it[thanks1] = t.getOrElse(0) { "" }; it[thanks2] = t.getOrElse(1) { "" }; it[thanks3] = t.getOrElse(2) { "" }
                        it[wentWell] = answers.wentWell; it[wish] = answers.wish; it[datePlan] = answers.date
                        if (sealNow) it[sealedAt] = now
                    }
                } else {
                    val id = mine[WeekTalks.id].value
                    WeekTalks.update({ WeekTalks.id eq id }) {
                        it[thanks1] = t.getOrElse(0) { "" }; it[thanks2] = t.getOrElse(1) { "" }; it[thanks3] = t.getOrElse(2) { "" }
                        it[wentWell] = answers.wentWell; it[wish] = answers.wish; it[datePlan] = answers.date
                        if (sealNow && !wasSealed) it[sealedAt] = now
                        it[updatedAt] = now
                    }
                }
                if (sealNow) WeekTalkMath.pushOnSeal(wasSealed, partnerSealed) ?: "saved" else "saved"
            }
            when (outcome) {
                "both" -> return@put call.talkBad("Eure Briefe sind schon offen", HttpStatusCode.Conflict)
                "empty" -> return@put call.talkBad("Schreib mindestens ein Ding, das du geschätzt hast")
                "sealed" -> {
                    recordActivity(userId)
                    recordEvent(couple, userId, "week_talk_sealed", "week" to week.toString())
                    PushDispatcher.notify(partnerId, "week_talk", "action" to "sealed", from = userId)
                }
                "open" -> {
                    // Die Briefe öffnen sich: das Gespräch ist eine gemeinsame Sache, deshalb zählt der Tag für beide (wie eine geschaffte Umarmung)
                    recordActivity(userId)
                    recordActivity(partnerId)
                    recordEvent(couple, userId, "week_talk_sealed", "week" to week.toString())
                    recordEvent(couple, null, "week_talk_open", "week" to week.toString())
                    PushDispatcher.notify(partnerId, "week_talk", "action" to "open", from = userId)
                }
            }
            call.respond(weekTalkOf(couple, userId, partnerId, week))
        }
    }
}
