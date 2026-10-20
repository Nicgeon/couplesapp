package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Ein Tag im Stimmungsverlauf: das letzte Gefühl, das jede Person an diesem Tag gesetzt hat (null: nichts gesetzt). */
@Serializable
data class MoodDayDto(val date: String, val mine: String? = null, val partner: String? = null)

/** Das häufigste Gefühl einer Person im Zeitraum und an wie vielen Tagen es das letzte des Tages war. */
@Serializable
data class MoodTopDto(val mood: String, val days: Int)

/**
 * Stimmungsverlauf des Paars: [days] von [from] bis [to] (älteste zuerst, ohne Lücken), dazu eine Zusammenfassung. [bothDays] sind die Tage, an denen
 * beide ein Gefühl gesetzt haben, [sameDays] davon die mit demselben Gefühl.
 */
@Serializable
data class MoodHistoryResponse(
    val from: String, val to: String, val days: List<MoodDayDto>,
    val mineTop: MoodTopDto? = null, val partnerTop: MoodTopDto? = null,
    val mineDays: Int = 0, val partnerDays: Int = 0, val bothDays: Int = 0, val sameDays: Int = 0
)

/** Ein gesetztes Gefühl aus dem Ereignisprotokoll. */
data class MoodPoint(val userId: UUID, val at: Instant, val mood: String)

/** Reine Rechenregeln des Stimmungsverlaufs (getrennt von der Datenbank, damit sie sich testen lassen). */
object MoodHistoryMath {
    const val MIN_DAYS = 7
    const val MAX_DAYS = 92
    const val DEFAULT_DAYS = 30

    fun clampDays(requested: Int?): Int = (requested ?: DEFAULT_DAYS).coerceIn(MIN_DAYS, MAX_DAYS)

    /** Das letzte Gefühl je Tag (in [zone]) und Person. */
    private fun lastPerDay(points: List<MoodPoint>, who: UUID, zone: ZoneId): Map<LocalDate, String> =
        points.filter { it.userId == who }.sortedBy { it.at }.associate { it.at.atZone(zone).toLocalDate() to it.mood }

    /** Die letzten [count] Tage bis einschließlich [today], älteste zuerst; Tage ohne Eintrag bleiben leer. */
    fun days(points: List<MoodPoint>, me: UUID, partner: UUID, today: LocalDate, count: Int, zone: ZoneId): List<MoodDayDto> {
        val mine = lastPerDay(points, me, zone)
        val theirs = lastPerDay(points, partner, zone)
        return (count - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            MoodDayDto(day.toString(), mine[day], theirs[day])
        }
    }

    /** Häufigstes Gefühl; bei Gleichstand gilt das jüngere. Null, wenn nichts gesetzt wurde. */
    fun top(moods: List<String?>): MoodTopDto? {
        val counts = moods.filterNotNull().groupingBy { it }.eachCount()
        if (counts.isEmpty()) return null
        val max = counts.values.max()
        val winner = moods.reversed().first { it != null && counts[it] == max }!!
        return MoodTopDto(winner, max)
    }

    fun summarize(from: LocalDate, to: LocalDate, days: List<MoodDayDto>) = MoodHistoryResponse(
        from = from.toString(), to = to.toString(), days = days,
        mineTop = top(days.map { it.mine }), partnerTop = top(days.map { it.partner }),
        mineDays = days.count { it.mine != null }, partnerDays = days.count { it.partner != null },
        bothDays = days.count { it.mine != null && it.partner != null },
        sameDays = days.count { it.mine != null && it.mine == it.partner }
    )
}

private val historyLimiter = RateLimiter(60, Duration.ofMinutes(10))

fun Route.moodHistoryRoutes() {
    get("/mood/history") {
        val userId = call.currentUserId()
        val partner = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für den Stimmungsverlauf"))
        historyLimiter.hit(userId.toString())?.let { return@get call.respondRateLimited(it) }
        val count = MoodHistoryMath.clampDays(call.request.queryParameters["days"]?.toIntOrNull())
        val today = streakToday()
        val from = today.minusDays((count - 1).toLong())
        // Ein Tag Luft vor dem Zeitraum, damit die Tagesgrenze in der Zeitzone keinen Eintrag verschluckt
        val since = from.minusDays(1).atStartOfDay(STREAK_ZONE).toInstant()
        val points = transaction {
            Events.select { (Events.coupleId eq partner.coupleId) and (Events.kind eq "mood_set") and (Events.createdAt greaterEq since) }
                .orderBy(Events.createdAt, SortOrder.ASC)
                .mapNotNull { row ->
                    val who = row[Events.userId] ?: return@mapNotNull null
                    val mood = row[Events.dataJson]?.let { runCatching { Json.parseToJsonElement(it).jsonObject["mood"]?.jsonPrimitive?.content }.getOrNull() }
                        ?: return@mapNotNull null
                    MoodPoint(who, row[Events.createdAt], mood)
                }
        }
        val days = MoodHistoryMath.days(points, userId, partner.partnerId, today, count, STREAK_ZONE)
        call.respond(MoodHistoryMath.summarize(from, today, days))
    }
}
