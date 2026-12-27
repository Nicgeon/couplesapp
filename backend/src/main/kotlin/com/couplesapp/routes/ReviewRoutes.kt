package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.models.GameResults
import com.couplesapp.models.ListItems
import com.couplesapp.models.SharedLists
import com.couplesapp.models.Pets
import com.couplesapp.models.PointEntries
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
import org.jetbrains.exposed.sql.SortOrder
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
    /** Alle Tiere, das erste zuerst; die Zähler gelten für alle zusammen. */
    val names: List<String> = emptyList(),
    val fed: Int = 0,
    val played: Int = 0,
    val patted: Int = 0,
    val away: Int = 0,
    val returned: Int = 0,
    /** wer das Tier zurückgelockt hat: "me" | "partner" | null */
    val luredBy: String? = null
)

/** Zeichen der Woche: gesendet (je Art und je Person) und gemeinsam gehaltene Umarmungen. */
@Serializable
data class ReviewTouches(
    val sentMe: Int = 0,
    val sentPartner: Int = 0,
    val kiss: Int = 0,
    val nudge: Int = 0,
    val think: Int = 0,
    val hug: Int = 0,
    /** Umarmungen, die ihr beide bis zum Ende gehalten habt */
    val hugsTogether: Int = 0
)

/** Ein erledigter Punkt, der im Rückblick hervorgehoben wird. */
@Serializable
data class ReviewListHighlight(val text: String, val kind: String, val hasPhoto: Boolean, val waitedDays: Int)

/** Erledigtes der Woche: Anzahl je Listenart und höchstens [ReviewMath.MAX_LIST_HIGHLIGHTS] hervorgehobene Punkte. */
@Serializable
data class ReviewLists(
    val done: Int = 0,
    val wish: Int = 0,
    val dates: Int = 0,
    val bucket: Int = 0,
    val free: Int = 0,
    val highlights: List<ReviewListHighlight> = emptyList()
)

/** Ein Countdown im Rückblick; [years] nur beim Jahrestag und bei jährlichen Terminen (0 sonst). */
@Serializable
data class ReviewCountdown(val kind: String, val title: String, val icon: String, val date: String, val daysLeft: Int, val years: Int = 0)

@Serializable
data class ReviewCountdowns(
    /** Termine, die in dieser Woche (bis heute) erreicht wurden */
    val reached: List<ReviewCountdown> = emptyList(),
    /** Nächster Termin; nur in der laufenden Woche, sonst null */
    val next: ReviewCountdown? = null
)

/**
 * Die Punkte der Woche aus Sicht der Person: was ihr gemeinsame Aktivitäten eingebracht haben, was sie ihrem Partner geschenkt hat und was sie
 * von ihm bekam, dazu die Käufe im Shop (beider). Abzüge und Wiedergutmachungen kommen nicht vor, und nie ein Grund oder Angebotsname.
 */
@Serializable
data class ReviewPoints(val earned: Int = 0, val gave: Int = 0, val received: Int = 0, val purchases: Int = 0)

/** Eine Art Spiel in den Partien der Woche. */
@Serializable
data class ReviewGameKind(val kind: String, val count: Int)

/**
 * Die Partien der Woche aus Sicht der Person: wie viele zu Ende gespielt wurden, davon gewonnen, verloren, unentschieden und gemeinsam beendet
 * (Wahrheit oder Pflicht, Wer kennt wen besser?), dazu die Arten nach Häufigkeit. Nie ein Inhalt aus dem Spiel.
 */
@Serializable
data class ReviewGames(val played: Int = 0, val won: Int = 0, val lost: Int = 0, val draw: Int = 0, val together: Int = 0, val kinds: List<ReviewGameKind> = emptyList())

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
    val starter: String,
    val touches: ReviewTouches = ReviewTouches(),
    val lists: ReviewLists = ReviewLists(),
    val countdowns: ReviewCountdowns = ReviewCountdowns(),
    val points: ReviewPoints = ReviewPoints(),
    val games: ReviewGames = ReviewGames(),
    /** Das Wochengespräch dieser Woche (Briefe der anderen Person nur, wenn beide versiegelt haben); ohne Date-Ideen */
    val talk: WeekTalkDto? = null,
    /** Die Danke-Zettel der Woche (eigene immer, an mich nur aufgefaltete) */
    val thanks: List<ReviewThanks> = emptyList()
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

    /** Eine Buchung des Zeitraums, soweit der Rückblick sie braucht. */
    data class PointRow(val userId: UUID, val actorId: UUID?, val kind: String, val amount: Int, val reverted: Boolean)

    /**
     * Punkte der Woche fürs gemeinsame Sparschwein: [ReviewPoints.earned] ist, was ihr beide zusammen gesammelt habt, [ReviewPoints.purchases] wie oft ihr
     * daraus gekauft habt (Zubehör, Look, Überraschungen). Geschenkt und bekommen gibt es nicht mehr (bleiben 0); nie nach Person aufgeteilt.
     */
    @Suppress("UNUSED_PARAMETER")
    fun pointsOf(rows: List<PointRow>, viewer: UUID, purchases: Int = 0): ReviewPoints {
        val live = rows.filter { !it.reverted }
        return ReviewPoints(
            earned = live.filter { it.kind == "activity" && it.amount > 0 }.sumOf { it.amount },
            purchases = live.count { it.kind == "purchase" }
        )
    }

    /** Die Partien einer Woche aus Sicht von [viewer] (die Arten nach Häufigkeit, bei Gleichstand nach Namen). */
    fun gamesOf(rows: List<GameHistoryMath.Row>, viewer: UUID): ReviewGames {
        val t = GameHistoryMath.totals(rows, viewer)
        return ReviewGames(t.played, t.won, t.lost, t.draw, t.done, t.kinds.map { ReviewGameKind(it.kind, it.played) })
    }

    const val MAX_LIST_HIGHLIGHTS = 3

    /** Ein in der Woche erledigter Listenpunkt. */
    data class DoneItem(val text: String, val kind: String, val hasPhoto: Boolean, val waitedDays: Int)

    /**
     * Hervorgehoben werden höchstens [max] Punkte: zuerst die mit einem Foto aus den Erinnerungen, dann die, die am längsten auf der Liste
     * standen (bei Gleichstand der Text, damit die Auswahl stabil bleibt).
     */
    fun pickListHighlights(items: List<DoneItem>, max: Int = MAX_LIST_HIGHLIGHTS): List<DoneItem> =
        items.sortedWith(compareByDescending<DoneItem> { it.hasPhoto }.thenByDescending { it.waitedDays }.thenBy { it.text }).take(max)

    /** Tage, die ein Punkt auf der Liste stand, bevor er erledigt wurde (nie negativ). */
    fun waitedDays(created: Instant, done: Instant): Int = Duration.between(created, done).toDays().coerceAtLeast(0).toInt()

    /** Der Termin, der in [from]..[to] fällt, sonst null (einmalige Termine am eigenen Datum, jährliche und der Jahrestag an ihrem Tag im Jahr). */
    fun occurrenceBetween(date: LocalDate, yearly: Boolean, from: LocalDate, to: LocalDate): LocalDate? {
        if (!yearly) return date.takeIf { it in from..to }
        // Nur Jahre ab dem Datum des Termins zählen (ein Termin in der Zukunft hat sich noch nicht gejährt)
        return (from.year..to.year).map { CountdownMath.occurrenceIn(date, it) }.firstOrNull { it in from..to && it >= date }
    }

    /** Stabile Auswahl: dasselbe Paar sieht in derselben Woche immer dasselbe Foto bzw. dieselbe Frage. */
    fun <T> pickStable(items: List<T>, seed: String): T? = if (items.isEmpty()) null else items[abs(seed.hashCode().toLong() % items.size).toInt()]
}

private val reviewLimiter = RateLimiter(60, Duration.ofMinutes(10))

private val ZONE: ZoneId get() = ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin")

private fun dataOf(dataJson: String?, key: String): String? = runCatching {
    dataJson?.let { Json.parseToJsonElement(it).jsonObject[key]?.jsonPrimitive?.contentOrNull }
}.getOrNull()

private fun textFor(key: String, language: String): String = if (key.startsWith("own:")) {
    ownQuestionText(runCatching { UUID.fromString(key.removePrefix("own:")) }.getOrNull()) ?: key
} else transaction {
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
            // Eine eigene Frage des Paars steht als "own:<Kennung>" da, damit textFor sie findet
            .map { Triple(it[CoupleDailyQuestions.id].value, it[CoupleDailyQuestions.day], it[CoupleDailyQuestions.ownQuestionId]?.let { own -> "own:$own" } ?: it[CoupleDailyQuestions.questionKey]) }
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

    val petRows = transaction { Pets.select { Pets.coupleId eq coupleId }.orderBy(Pets.ord to SortOrder.ASC).toList() }
    val lure = ev("pet_lure").maxByOrNull { it[2] as Instant }
    val pet = ReviewPet(
        name = petRows.firstOrNull()?.get(Pets.name), species = petRows.firstOrNull()?.get(Pets.species), names = petRows.map { it[Pets.name] },
        fed = ev("pet_feed").size, played = ev("pet_play").size, patted = ev("pet_pat").size,
        away = ev("pet_away").size, returned = ev("pet_returned").size,
        luredBy = lure?.let { if (it[1] == viewerId) "me" else "partner" }
    )

    // Berührungen: gesendet je Art und Person, gemeinsam gehaltene Umarmungen
    val touchEvents = ev("touch")
    fun touchKind(e: List<Any?>) = dataOf(e[3] as String?, "kind")
    val touches = ReviewTouches(
        sentMe = touchEvents.count { it[1] == viewerId }, sentPartner = touchEvents.count { it[1] == partnerId },
        kiss = touchEvents.count { touchKind(it) == "kiss" }, nudge = touchEvents.count { touchKind(it) == "nudge" },
        think = touchEvents.count { touchKind(it) == "think" }, hug = touchEvents.count { touchKind(it) == "hug" },
        hugsTogether = ev("hug_done").size
    )

    // Listen: in der Woche erledigte Punkte (Stand heute: wer einen Haken wieder entfernt, zählt nicht mehr)
    val doneItems = transaction {
        val kinds = SharedLists.select { SharedLists.coupleId eq coupleId }.associate { it[SharedLists.id].value to it[SharedLists.kind] }
        if (kinds.isEmpty()) emptyList() else ListItems.select {
            (ListItems.listId inList kinds.keys) and ListItems.doneAt.isNotNull() and (ListItems.doneAt greaterEq from) and (ListItems.doneAt less to)
        }.map {
            ReviewMath.DoneItem(
                text = it[ListItems.text], kind = kinds.getValue(it[ListItems.listId]), hasPhoto = it[ListItems.photoId] != null,
                waitedDays = ReviewMath.waitedDays(it[ListItems.createdAt], it[ListItems.doneAt]!!)
            )
        }
    }
    val lists = ReviewLists(
        done = doneItems.size,
        wish = doneItems.count { it.kind == "wish" }, dates = doneItems.count { it.kind == "dates" },
        bucket = doneItems.count { it.kind == "bucket" }, free = doneItems.count { it.kind == "free" },
        highlights = ReviewMath.pickListHighlights(doneItems).map { ReviewListHighlight(it.text, it.kind, it.hasPhoto, it.waitedDays) }
    )

    // Countdowns: in der Woche erreicht (bis heute) und, nur in der laufenden Woche, der nächste Termin
    val countdownRows = transaction { Countdowns.select { Countdowns.coupleId eq coupleId }.toList() }
    fun countdownDto(row: org.jetbrains.exposed.sql.ResultRow, occurrence: LocalDate): ReviewCountdown {
        val date = row[Countdowns.eventDate]
        val yearly = row[Countdowns.yearly] || row[Countdowns.kind] == "anniversary"
        return ReviewCountdown(
            kind = row[Countdowns.kind], title = row[Countdowns.title], icon = row[Countdowns.icon], date = occurrence.toString(),
            daysLeft = CountdownMath.daysLeft(occurrence, today), years = if (yearly) CountdownMath.years(date, occurrence) else 0
        )
    }
    val reachedUntil = minOf(weekEnd, today)
    val reached = countdownRows.mapNotNull { row ->
        val yearly = row[Countdowns.yearly] || row[Countdowns.kind] == "anniversary"
        ReviewMath.occurrenceBetween(row[Countdowns.eventDate], yearly, weekStart, reachedUntil)?.let { countdownDto(row, it) }
    }.sortedBy { it.date }
    val next = if (weekStart != currentWeekStart) null else countdownRows.mapNotNull { row ->
        val yearly = row[Countdowns.yearly] || row[Countdowns.kind] == "anniversary"
        val occ = CountdownMath.nextOccurrence(row[Countdowns.eventDate], yearly, today.plusDays(1))
        if (occ > today) countdownDto(row, occ) else null
    }.minByOrNull { it.daysLeft }
    val countdowns = ReviewCountdowns(reached = reached, next = next)

    // Punkte: Buchungen der Woche beider Personen; die Rechenregel steht in ReviewMath.pointsOf
    val pointRows = transaction {
        PointEntries.select { (PointEntries.coupleId eq coupleId) and (PointEntries.createdAt greaterEq from) and (PointEntries.createdAt less to) }
            .map { ReviewMath.PointRow(it[PointEntries.userId], it[PointEntries.actorId], it[PointEntries.kind], it[PointEntries.amount], it[PointEntries.reverted]) }
    }
    val points = ReviewMath.pointsOf(pointRows, viewerId)

    // Partien: die in der Woche beendeten; die Rechenregel steht in ReviewMath.gamesOf
    val gameRows = transaction {
        GameResults.select { (GameResults.coupleId eq coupleId) and (GameResults.finishedAt greaterEq from) and (GameResults.finishedAt less to) }
            .map { GameHistoryMath.Row(it[GameResults.kind], it[GameResults.result], it[GameResults.winnerId]) }
    }
    val games = ReviewMath.gamesOf(gameRows, viewerId)

    return ReviewResponse(
        weekStart = weekStart.toString(), weekEnd = weekEnd.toString(), weekNumber = ReviewMath.weekNumber(weekStart), weekIndex = ReviewMath.weekIndex(pairedWeek, weekStart),
        isCurrent = weekStart == currentWeekStart,
        hasPrev = weekStart > pairedWeek,
        hasNext = weekStart < currentWeekStart,
        days = days, daysComplete = days.count { it.complete }, streak = streak, daily = daily, photos = photos, pet = pet,
        quizzesFinished = ev("quiz_finished").size, starter = starterFor(coupleId, weekStart, language),
        touches = touches, lists = lists, countdowns = countdowns, points = points, games = games,
        talk = weekTalkOf(coupleId, viewerId, partnerId, weekStart, withIdeas = false),
        thanks = thanksOfWeek(coupleId, viewerId, weekStart)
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
