package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.models.Pets
import com.couplesapp.photos.PhotoItem
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlin.math.abs

@Serializable
data class ReviewDay(
    val day: String,
    /** beide haben an diesem Tag etwas getan */
    val complete: Boolean,
    /** 0 nichts Besonderes, 1 Pflanze welkt (der Tag fehlt kurz nach einem gemeinsamen Tag) */
    val wilt: Int = 0,
    /** zuletzt gesetzte Stimmung des Tages (Schlüssel wie bei /mood), null = keine */
    val moodMine: String? = null,
    val moodPartner: String? = null
)

@Serializable
data class ReviewHighlight(val day: String, val question: String, val myAnswer: String, val partnerAnswer: String)

@Serializable
data class ReviewDaily(val answered: Int, val total: Int, val highlight: ReviewHighlight? = null)

@Serializable
data class ReviewPhotos(val count: Int, val featured: PhotoItem? = null)

@Serializable
data class ReviewPet(
    val name: String? = null,
    val species: String? = null,
    val fed: Int = 0,
    val played: Int = 0,
    val patted: Int = 0,
    val away: Int = 0,
    val returned: Int = 0,
    /** wer das Tier zurückgelockt hat: "me" | "partner" | null */
    val luredBy: String? = null
)

@Serializable
data class ReviewResponse(
    val weekStart: String,
    val weekEnd: String,
    val weekNumber: Int,
    /** Wievielte Woche des Paars (1 = die Woche, in der ihr euch verbunden habt) */
    val weekIndex: Int,
    val isCurrent: Boolean,
    val hasPrev: Boolean,
    val hasNext: Boolean,
    val days: List<ReviewDay>,
    val daysComplete: Int,
    val streak: Int,
    val daily: ReviewDaily,
    val photos: ReviewPhotos,
    val pet: ReviewPet,
    val quizzesFinished: Int,
    val starter: String
)

/** Reine Rechenregeln des Rückblicks (getrennt von der Datenbank, damit sie sich testen lassen). */
object ReviewMath {
    const val MAX_WEEKS_BACK = 52L

    fun weekStartOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekNumber(weekStart: LocalDate): Int = weekStart.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

    /** Wievielte Woche seit der Verbindung des Paars (die Woche der Verbindung ist die erste). */
    fun weekIndex(pairedWeek: LocalDate, weekStart: LocalDate): Int = (java.time.temporal.ChronoUnit.WEEKS.between(pairedWeek, weekStart) + 1).toInt().coerceAtLeast(1)

    /** Pflanze welkt an Tagen ohne gemeinsamen Tag, die höchstens zwei Tage auf einen gemeinsamen folgen (siehe Streak-Regeln). */
    fun wiltLevel(day: LocalDate, joint: Set<LocalDate>, today: LocalDate): Int {
        if (day > today || day in joint) return 0
        val d1 = day.minusDays(1)
        if (d1 in joint) return 1
        return if (day.minusDays(2) in joint) 1 else 0
    }

    /** Aus den Antworten beider Personen die „Antwort der Woche“: die längste Zusammenstellung; bei Gleichstand der frühere Tag. */
    fun pickHighlight(pairs: List<Triple<LocalDate, String, String>>): Triple<LocalDate, String, String>? =
        pairs.filter { it.second.isNotBlank() && it.third.isNotBlank() }
            .sortedWith(compareByDescending<Triple<LocalDate, String, String>> { it.second.length + it.third.length }.thenBy { it.first })
            .firstOrNull()

    /** Stabile Auswahl: dasselbe Paar sieht in derselben Woche immer dasselbe Foto bzw. dieselbe Frage. */
    fun <T> pickStable(items: List<T>, seed: String): T? = if (items.isEmpty()) null else items[abs(seed.hashCode().toLong() % items.size).toInt()]
}

private val reviewLimiter = RateLimiter(60, Duration.ofMinutes(10))

private val ZONE: ZoneId get() = ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin")

private fun dataOf(dataJson: String?, key: String): String? = runCatching {
    dataJson?.let { Json.parseToJsonElement(it).jsonObject[key]?.jsonPrimitive?.contentOrNull }
}.getOrNull()

private fun textFor(key: String, language: String): String = transaction {
    val rows = DailyQuestionTexts.select { DailyQuestionTexts.questionKey eq key }.associate { it[DailyQuestionTexts.language] to it[DailyQuestionTexts.text] }
    rows[language] ?: rows[Localization.FALLBACK] ?: rows.values.firstOrNull() ?: key
}

private fun starterFor(coupleId: UUID, weekStart: LocalDate, language: String): String {
    val all = transaction { DailyQuestions.selectAll().map { it[DailyQuestions.key] }.sorted() }
    val asked = transaction { CoupleDailyQuestions.select { CoupleDailyQuestions.coupleId eq coupleId }.map { it[CoupleDailyQuestions.questionKey] }.toSet() }
    val pool = all.filter { it !in asked }.ifEmpty { all }
    val key = ReviewMath.pickStable(pool, "$coupleId|$weekStart") ?: return ""
    return textFor(key, language)
}

private fun buildReview(coupleId: UUID, viewerId: UUID, partnerId: UUID, pairedWeek: LocalDate, weekStart: LocalDate, language: String): ReviewResponse {
    val today = streakToday()
    val weekEnd = weekStart.plusDays(6)
    val dayList = (0L..6L).map { weekStart.plusDays(it) }
    val currentWeekStart = ReviewMath.weekStartOf(today)

    val jointAll = transaction {
        fun days(u: UUID) = DailyActivities.select { DailyActivities.userId eq u }.map { it[DailyActivities.day] }.toSet()
        days(viewerId).intersect(days(partnerId))
    }
    val streak = computeStreak(jointAll, minOf(today, weekEnd)).current

    // Zeitraum der Ereignisse in Ortszeit der Tagesgrenze
    val from = weekStart.atStartOfDay(ZONE).toInstant()
    val to = weekEnd.plusDays(1).atStartOfDay(ZONE).toInstant()
    val events = transaction {
        Events.select { (Events.coupleId eq coupleId) and (Events.createdAt greaterEq from) and (Events.createdAt less to) }
            .map { listOf(it[Events.kind], it[Events.userId], it[Events.createdAt], it[Events.dataJson]) }
    }
    fun ev(kind: String) = events.filter { it[0] == kind }
    val moodByDay = HashMap<Pair<LocalDate, UUID>, Pair<Instant, String>>()
    ev("mood_set").forEach { e ->
        val user = e[1] as? UUID ?: return@forEach
        val at = e[2] as Instant
        val mood = dataOf(e[3] as String?, "mood") ?: return@forEach
        val key = at.atZone(ZONE).toLocalDate() to user
        if (moodByDay[key]?.first?.isBefore(at) != false) moodByDay[key] = at to mood
    }
    val days = dayList.map { d ->
        ReviewDay(
            day = d.toString(), complete = d in jointAll, wilt = ReviewMath.wiltLevel(d, jointAll, today),
            moodMine = moodByDay[d to viewerId]?.second, moodPartner = moodByDay[d to partnerId]?.second
        )
    }

    // Fragen des Tages: beantwortet = beide haben geantwortet; die Antwort der Woche sieht nur, wer selbst geantwortet hat (gilt hier immer)
    val questionDays = transaction {
        CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day greaterEq weekStart) and (CoupleDailyQuestions.day less weekEnd.plusDays(1)) }
            .map { Triple(it[CoupleDailyQuestions.id].value, it[CoupleDailyQuestions.day], it[CoupleDailyQuestions.questionKey]) }
    }
    val answers = if (questionDays.isEmpty()) emptyMap() else transaction {
        DailyAnswers.select { DailyAnswers.coupleDayId inList questionDays.map { it.first } }
            .groupBy({ it[DailyAnswers.coupleDayId] }, { it[DailyAnswers.userId] to it[DailyAnswers.text] })
    }
    val both = questionDays.mapNotNull { (id, day, key) ->
        val a = answers[id].orEmpty().toMap()
        val mine = a[viewerId]; val theirs = a[partnerId]
        if (mine != null && theirs != null) Triple(day, key, mine to theirs) else null
    }
    val highlightPick = ReviewMath.pickHighlight(both.map { Triple(it.first, it.third.first, it.third.second) })
    val highlight = highlightPick?.let { (day, mine, theirs) ->
        val key = both.first { it.first == day }.second
        ReviewHighlight(day.toString(), textFor(key, language), mine, theirs)
    }
    val daily = ReviewDaily(answered = both.size, total = questionDays.count { it.second <= today }, highlight = highlight)

    // Fotos der Woche aus der gewählten Quelle (eigener Speicher oder Immich); eine unerreichbare Quelle lässt den Block leer
    val photoItems: List<PhotoItem> = runCatching {
        resolveSource(viewerId)?.source?.list(to, 200)?.filter {
            runCatching { Instant.parse(it.takenAt) }.getOrNull()?.let { t -> !t.isBefore(from) && t.isBefore(to) } == true
        }.orEmpty()
    }.getOrDefault(emptyList())
    val photos = ReviewPhotos(photoItems.size, ReviewMath.pickStable(photoItems.sortedBy { it.id }, "$coupleId|$weekStart"))

    val petRow = transaction { Pets.select { Pets.coupleId eq coupleId }.singleOrNull() }
    val lure = ev("pet_lure").maxByOrNull { it[2] as Instant }
    val pet = ReviewPet(
        name = petRow?.get(Pets.name), species = petRow?.get(Pets.species),
        fed = ev("pet_feed").size, played = ev("pet_play").size, patted = ev("pet_pat").size,
        away = ev("pet_away").size, returned = ev("pet_returned").size,
        luredBy = lure?.let { if (it[1] == viewerId) "me" else "partner" }
    )

    return ReviewResponse(
        weekStart = weekStart.toString(), weekEnd = weekEnd.toString(), weekNumber = ReviewMath.weekNumber(weekStart), weekIndex = ReviewMath.weekIndex(pairedWeek, weekStart),
        isCurrent = weekStart == currentWeekStart,
        hasPrev = weekStart > pairedWeek,
        hasNext = weekStart < currentWeekStart,
        days = days, daysComplete = days.count { it.complete }, streak = streak, daily = daily, photos = photos, pet = pet,
        quizzesFinished = ev("quiz_finished").size, starter = starterFor(coupleId, weekStart, language)
    )
}

/** Sonntags ab 18 Uhr (Ortszeit der Tagesgrenze) geht einmal je Woche eine Meldung ohne Inhalt an beide. */
fun weeklyReviewTickAll() {
    val now = java.time.ZonedDateTime.now(ZONE)
    if (now.dayOfWeek != DayOfWeek.SUNDAY || now.toLocalTime() < LocalTime.of(18, 0)) return
    val week = ReviewMath.weekStartOf(now.toLocalDate()).toString()
    val couples = transaction {
        Couples.select { Couples.dissolvedAt.isNull() }.map { Triple(it[Couples.id].value, it[Couples.userAId].value, it[Couples.userBId].value) }
    }
    couples.forEach { (coupleId, a, b) ->
        runCatching {
            val done = transaction {
                Events.select { (Events.coupleId eq coupleId) and (Events.kind eq "review_notified") }.any { dataOf(it[Events.dataJson], "week") == week }
            }
            if (!done) {
                recordEvent(coupleId, null, "review_notified", "week" to week)
                listOf(a, b).forEach { PushDispatcher.notify(it, "weekly_review") }
            }
        }
    }
}

fun Route.reviewRoutes() {
    route("/review") {
        get("/week") {
            val userId = call.currentUserId()
            reviewLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val partner = findPartner(userId)
            if (partner == null) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für den Wochenrückblick"))
                return@get
            }
            val current = ReviewMath.weekStartOf(streakToday())
            val requested = call.request.queryParameters["week"]
            val weekStart = if (requested == null) current else {
                val parsed = runCatching { LocalDate.parse(requested) }.getOrNull()
                if (parsed == null) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Woche"))
                    return@get
                }
                ReviewMath.weekStartOf(parsed)
            }
            val pairedWeek = ReviewMath.weekStartOf(partner.pairedAt.atZone(ZONE).toLocalDate())
            if (weekStart > current || weekStart < current.minusWeeks(ReviewMath.MAX_WEEKS_BACK) || weekStart < pairedWeek) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Woche"))
                return@get
            }
            call.respond(buildReview(partner.coupleId, userId, partner.partnerId, pairedWeek, weekStart, Localization.languageOf(call)))
        }
    }
}
