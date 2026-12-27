package com.couplesapp.routes

import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.models.GameResults
import com.couplesapp.models.Pets
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.time.LocalDate
import java.util.UUID

/**
 * Ein Moment der Zeitleiste in den Erinnerungen (neben den Fotos): eine beantwortete Frage des Tages, ein Meilenstein, ein Haustier-Ereignis oder eine gespielte Partie.
 * [kind] "daily" | "milestone" | "pet" | "game"; [code] bei Meilensteinen "streak" | "anniversary" | "joined", beim Haustier "away" | "returned"; [n] die Tage in Folge
 * oder die Jahre. Bei [kind] "game" ist [code] die Art des Spiels und [result] der Ausgang aus Sicht der Person ("win", "lose", "draw", "done"). Antworten und Fragen stehen nur für das eigene Paar da, die Antwort des Partners erst, wenn man selbst geantwortet hat.
 */
@Serializable
data class MomentDto(
    val kind: String, val day: String, val code: String? = null, val n: Int = 0,
    val text: String? = null, val myAnswer: String? = null, val partnerAnswer: String? = null, val askedBy: String? = null,
    val petName: String? = null, val result: String? = null, val photoId: String? = null,
    /** Bei einer Frage von damals (Punkt 28) der Tag, an dem sie zuerst gestellt wurde */
    val repeatOf: String? = null
)

@Serializable
data class MomentsResponse(val items: List<MomentDto>, val hasMore: Boolean)

/** Reine Rechenregeln der Momente (getrennt von der Datenbank, damit sie sich testen lassen). */
object MomentsMath {
    /** Serien, die als Meilenstein in die Zeitleiste kommen. */
    val STREAK_MILESTONES = listOf(7, 14, 30, 50, 100, 150, 200, 365, 500, 730, 1000)

    /**
     * Wann eine Serie gemeinsamer Tage welche Länge erreicht hat; dieselben Regeln wie [computeStreak] (ausgefallene Tage bis zum Zerfall
     * unterbrechen die Serie nicht und zählen nicht mit). Ergebnis: (Tag, Länge), älteste zuerst.
     */
    fun streakMilestones(jointDays: Set<LocalDate>, thresholds: List<Int> = STREAK_MILESTONES): List<Pair<LocalDate, Int>> {
        val out = mutableListOf<Pair<LocalDate, Int>>()
        var run = 0
        var previous: LocalDate? = null
        for (day in jointDays.sorted()) {
            val gap = previous?.let { java.time.temporal.ChronoUnit.DAYS.between(it, day) }
            run = if (gap == null || gap > WILT_DAYS + 1) 1 else run + 1
            if (run in thresholds) out += day to run
            previous = day
        }
        return out
    }

    /** Die Jahrestage seit [date] bis einschließlich [today]: (Tag, Jahre ab 1), älteste zuerst. */
    fun anniversaries(date: LocalDate, today: LocalDate): List<Pair<LocalDate, Int>> =
        ((date.year + 1)..today.year).map { CountdownMath.occurrenceIn(date, it) to (it - date.year) }.filter { it.first <= today }

    private fun order(kind: String) = when (kind) { "daily" -> 0; "milestone" -> 1; "pet" -> 2; else -> 3 }

    /**
     * Eine Seite der Zeitleiste, neueste zuerst. Es werden nur Momente vor [before] genommen, und die Seite endet an einer Tagesgrenze
     * (ein Tag wird nie zerschnitten), sobald mindestens [limit] Momente da sind. Zweiter Wert: ob noch ältere folgen.
     */
    fun page(all: List<MomentDto>, before: LocalDate?, limit: Int): Pair<List<MomentDto>, Boolean> {
        val sorted = all.filter { before == null || LocalDate.parse(it.day) < before }
            .sortedWith(compareByDescending<MomentDto> { it.day }.thenBy { order(it.kind) }.thenBy { it.n })
        if (sorted.size <= limit) return sorted to false
        var end = limit
        while (end < sorted.size && sorted[end].day == sorted[end - 1].day) end++
        return sorted.take(end) to (end < sorted.size)
    }
}

private val momentsLimiter = RateLimiter(60, Duration.ofMinutes(10))

private fun momentsOf(coupleId: UUID, viewerId: UUID, partnerId: UUID, language: String): List<MomentDto> {
    val today = streakToday()
    val out = mutableListOf<MomentDto>()

    // Fragen des Tages, die man selbst beantwortet hat (die Antwort des Partners dazu, wenn sie da ist)
    val days = transaction { CoupleDailyQuestions.select { (CoupleDailyQuestions.coupleId eq coupleId) and (CoupleDailyQuestions.day less today.plusDays(1)) }.orderBy(CoupleDailyQuestions.day, SortOrder.DESC).toList() }
    val answers = if (days.isEmpty()) emptyMap() else transaction {
        DailyAnswers.select { DailyAnswers.coupleDayId inList days.map { it[CoupleDailyQuestions.id].value } }
            .groupBy({ it[DailyAnswers.coupleDayId] }, { it[DailyAnswers.userId] to it[DailyAnswers.text] })
    }
    days.forEach { d ->
        val byUser = answers[d[CoupleDailyQuestions.id].value].orEmpty().toMap()
        val mine = byUser[viewerId] ?: return@forEach
        val ownId = d[CoupleDailyQuestions.ownQuestionId]
        out += MomentDto(
            kind = "daily", day = d[CoupleDailyQuestions.day].toString(),
            text = ownQuestionText(ownId) ?: questionTextFor(d[CoupleDailyQuestions.questionKey], language),
            myAnswer = mine, partnerAnswer = byUser[partnerId], askedBy = ownQuestionAskedBy(ownId, viewerId),
            repeatOf = repeatOriginDay(d[CoupleDailyQuestions.repeatOf])
        )
    }

    // Meilensteine: Serien gemeinsamer Tage, Jahrestage, der Tag der Verknüpfung
    val joint = transaction {
        val a = DailyActivities.select { DailyActivities.userId eq viewerId }.map { it[DailyActivities.day] }.toSet()
        val b = DailyActivities.select { DailyActivities.userId eq partnerId }.map { it[DailyActivities.day] }.toSet()
        a intersect b
    }
    MomentsMath.streakMilestones(joint).forEach { (day, n) -> out += MomentDto(kind = "milestone", day = day.toString(), code = "streak", n = n) }
    val couple = transaction { Couples.select { Couples.id eq coupleId }.singleOrNull() }
    if (couple != null) {
        val joined = couple[Couples.createdAt].atZone(STREAK_ZONE).toLocalDate()
        out += MomentDto(kind = "milestone", day = joined.toString(), code = "joined")
        val anniversary = couple[Couples.anniversaryDate] ?: joined
        MomentsMath.anniversaries(anniversary, today).forEach { (day, years) -> out += MomentDto(kind = "milestone", day = day.toString(), code = "anniversary", n = years) }
    }

    // Haustier: weggelaufen, zurückgekommen und gewachsen
    val petNames = transaction { Pets.select { Pets.coupleId eq coupleId }.associate { (if (it[Pets.ord] == 0) null else it[Pets.id].value.toString()) to it[Pets.name] } }
    fun petName(e: org.jetbrains.exposed.sql.ResultRow) = petNames[petOfEvent(e[Events.dataJson])]
    transaction { Events.select { (Events.coupleId eq coupleId) and ((Events.kind eq "pet_away") or (Events.kind eq "pet_returned")) }.toList() }.forEach { e ->
        out += MomentDto(kind = "pet", day = e[Events.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), code = if (e[Events.kind] == "pet_away") "away" else "returned", petName = petName(e))
    }
    // Ein weiteres Tier ist eingezogen
    transaction { Events.select { (Events.coupleId eq coupleId) and (Events.kind eq "pet_adopted") }.toList() }.forEach { e ->
        out += MomentDto(kind = "pet", day = e[Events.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), code = "adopted", petName = petName(e))
    }
    // Haustier ist in eine neue Phase gewachsen (n = Phase: 1 Jungtier, 2 Erwachsen, 3 Alt)
    transaction { Events.select { (Events.coupleId eq coupleId) and (Events.kind eq "pet_grew") }.toList() }.forEach { e ->
        val phase = e[Events.dataJson]?.let { Regex("\"phase\"\\s*:\\s*\"?(\\d)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: return@forEach
        out += MomentDto(kind = "pet", day = e[Events.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), code = "grew", n = phase, petName = petName(e))
    }

    // Pinnwand: erlebte Träume (Text, Art und Foto; der Traum gehört beiden) und geführte Jahresgespräche (n = Jahre)
    transaction { com.couplesapp.models.Dreams.select { (com.couplesapp.models.Dreams.coupleId eq coupleId) and (com.couplesapp.models.Dreams.status eq "lived") }.toList() }.forEach { d ->
        val day = d[com.couplesapp.models.Dreams.livedOn] ?: return@forEach
        out += MomentDto(kind = "dream", day = day.toString(), code = d[com.couplesapp.models.Dreams.category], text = d[com.couplesapp.models.Dreams.title], photoId = d[com.couplesapp.models.Dreams.photoId])
    }
    transaction { com.couplesapp.models.YearTalks.select { com.couplesapp.models.YearTalks.coupleId eq coupleId }.toList() }.forEach { t ->
        out += MomentDto(kind = "talk", day = t[com.couplesapp.models.YearTalks.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), n = t[com.couplesapp.models.YearTalks.years])
    }

    // Erlebte Abenteuer (Text der Karte in der Sprache der App, Art und Foto)
    out += adventureMoments(coupleId, language)

    // Gute Nachrichten (Text, Gefühl, wer sie geteilt hat, die Antwort; das Video der Story nie)
    out += goodNewsMoments(coupleId, viewerId)

    // Zusammen offline (nur Zeiten ab 15 Minuten; [MomentDto.n] die Minuten)
    out += offlineMoments(coupleId)

    // Gespielte Partien (nur Art, Ausgang und Tag; die letzten 500 reichen für die Zeitleiste, der ganze Verlauf steht bei den Minispielen)
    gameResultsOf(coupleId, limit = 500).forEach { r ->
        out += MomentDto(
            kind = "game", day = r[GameResults.finishedAt].atZone(STREAK_ZONE).toLocalDate().toString(), code = r[GameResults.kind],
            result = GameHistoryMath.viewerResult(r[GameResults.result], r[GameResults.winnerId], viewerId)
        )
    }
    return out
}

fun Route.momentsRoutes() {
    route("/moments") {
        get {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Erinnerungen"))
            momentsLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val before = call.request.queryParameters["before"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 30).coerceIn(1, 60)
            val (items, more) = MomentsMath.page(momentsOf(partner.coupleId, userId, partner.partnerId, com.couplesapp.i18n.Localization.languageOf(call)), before, limit)
            call.respond(MomentsResponse(items, more))
        }
    }
}
