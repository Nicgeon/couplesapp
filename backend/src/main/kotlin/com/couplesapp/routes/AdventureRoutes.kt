package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.AdventureHands
import com.couplesapp.models.Adventures
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Couples
import com.couplesapp.models.ErrorResponse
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
import io.ktor.server.routing.post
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
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Die Abenteuer-Karten (Roadmap Punkt 23): alle zwei Wochen drei Ideen für etwas Neues im echten Leben. Eine Person schlägt vor, die andere nimmt an;
// geplant wird über einen Countdown, ein erlebtes Abenteuer wird ein Moment und füllt das gemeinsame Sparschwein. Nichts läuft ab, nichts geht verloren.
// Meldungen tragen nie den Text einer Karte.

// ---------------------------------------------------------------------------------------------------------------- Antworten und Anfragen

/** Eine Karte des Zeitraums; [status] und [adventureId], wenn ihr mit ihr schon etwas gemacht habt. */
@Serializable data class HandCardDto(
    val key: String, val title: String, val line: String, val category: String, val duration: String, val cost: String,
    val status: String? = null, val adventureId: String? = null
)

/**
 * Ein Abenteuer. [own]: eigene Karte (sonst aus dem Katalog, Text in der Sprache der App); [mine]: ich habe es angelegt; [proposedByMe]: der laufende
 * Vorschlag kam von mir. [planDate]: Termin des Countdowns (fehlt er, ist nichts geplant).
 */
@Serializable data class AdventureDto(
    val id: String, val cardKey: String? = null, val title: String, val line: String = "", val category: String, val duration: String, val cost: String,
    val status: String, val own: Boolean, val mine: Boolean, val proposedByMe: Boolean = false,
    val planDate: String? = null, val countdownId: String? = null, val livedOn: String? = null, val photoId: String? = null
)

/** Alles für die Seite: die Karten des Zeitraums (bis [nextCycle]), was läuft, was erlebt ist, die Stempel des Passes je Art und die Grenzen. */
@Serializable data class AdventuresOverview(
    val cycleStart: String, val nextCycle: String, val hand: List<HandCardDto>, val active: List<AdventureDto>, val lived: List<AdventureDto>,
    val livedTotal: Int, val stamps: Map<String, Int>, val titleMax: Int, val max: Int, val points: Int
)

/** Neue Karte: entweder [card] aus dem Katalog oder eine eigene mit [title], Art, Dauer, Kosten; [propose] schlägt sie gleich vor, sonst wird sie gemerkt. */
@Serializable data class AdventureRequest(
    val card: String? = null, val title: String? = null, val category: String? = null, val duration: String? = null, val cost: String? = null,
    val propose: Boolean = false
)
@Serializable data class AdventureDateRequest(val date: String, val photoId: String? = null)

// ---------------------------------------------------------------------------------------------------------------- Zugriff

private class AdventureAccess(val coupleId: UUID, val partnerId: UUID)

private val adventureWrites = RateLimiter(120, Duration.ofHours(1))
private val adventureReads = RateLimiter(120, Duration.ofMinutes(10))

private suspend fun ApplicationCall.adventureAccess(): Pair<UUID, AdventureAccess>? {
    val userId = currentUserId()
    val p = findPartner(userId)
    if (p == null) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für die Abenteuer"))
        return null
    }
    return userId to AdventureAccess(p.coupleId, p.partnerId)
}

private suspend fun ApplicationCall.advBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

private fun parseDay(s: String?): LocalDate? = try { s?.trim()?.let { LocalDate.parse(it) } } catch (e: DateTimeException) { null }

private fun notifyAdventure(a: AdventureAccess, from: UUID, action: String) = PushDispatcher.notify(a.partnerId, "adventure", "action" to action, from = from)

// ---------------------------------------------------------------------------------------------------------------- Übersicht

private fun titleOf(row: ResultRow, language: String): AdventureCatalog.Text =
    AdventureCatalog.card(row[Adventures.cardKey])?.text(language) ?: AdventureCatalog.Text(row[Adventures.title], "")

private fun adventureDto(row: ResultRow, me: UUID, language: String, planDates: Map<UUID, LocalDate>): AdventureDto {
    val text = titleOf(row, language)
    val cd = row[Adventures.countdownId]
    val plan = cd?.let { planDates[it] }
    return AdventureDto(
        id = row[Adventures.id].value.toString(), cardKey = row[Adventures.cardKey], title = text.title, line = text.line,
        category = row[Adventures.category], duration = row[Adventures.duration], cost = row[Adventures.cost], status = row[Adventures.status],
        own = row[Adventures.cardKey] == null, mine = row[Adventures.createdBy] == me,
        proposedByMe = row[Adventures.status] == "proposed" && row[Adventures.proposedBy] == me,
        planDate = plan?.toString(), countdownId = if (plan != null) cd.toString() else null,
        livedOn = row[Adventures.livedOn]?.toString(), photoId = row[Adventures.photoId]
    )
}

/** Die Karten des laufenden Zeitraums: beim ersten Abruf gezogen und gespeichert, danach für beide gleich. */
private fun handKeys(couple: UUID, cycle: LocalDate, rows: List<ResultRow>): List<String> = transaction {
    AdventureHands.select { (AdventureHands.coupleId eq couple) and (AdventureHands.cycleStart eq cycle) }.singleOrNull()?.let { return@transaction it[AdventureHands.cards].split(',').filter { k -> k.isNotBlank() } }
    val lived = rows.filter { it[Adventures.status] == "lived" }.mapNotNull { it[Adventures.cardKey] }.toSet()
    val active = rows.filter { it[Adventures.status] in AdventureMath.ACTIVE }.mapNotNull { it[Adventures.cardKey] }.toSet()
    val shown = AdventureHands.select { AdventureHands.coupleId eq couple }.flatMap { it[AdventureHands.cards].split(',') }.toSet()
    val order = AdventureMath.shuffled(AdventureCatalog.CARDS.map { it.key }, couple, cycle)
    val hand = AdventureMath.pickHand(order, lived, active, shown)
    AdventureHands.insertIgnore { it[coupleId] = couple; it[cycleStart] = cycle; it[cards] = hand.joinToString(",") }
    // Zogen beide zugleich, gilt der zuerst gespeicherte Zug
    AdventureHands.select { (AdventureHands.coupleId eq couple) and (AdventureHands.cycleStart eq cycle) }.single()[AdventureHands.cards].split(',').filter { it.isNotBlank() }
}

private fun overviewOf(userId: UUID, a: AdventureAccess, language: String): AdventuresOverview {
    val couple = a.coupleId
    val rows = transaction { Adventures.select { Adventures.coupleId eq couple }.orderBy(Adventures.createdAt, SortOrder.ASC).toList() }
    val cdIds = rows.mapNotNull { it[Adventures.countdownId] }.toSet()
    val planDates = if (cdIds.isEmpty()) emptyMap() else transaction {
        Countdowns.select { Countdowns.coupleId eq couple }.associate { it[Countdowns.id].value to it[Countdowns.eventDate] }.filterKeys { it in cdIds }
    }
    val today = streakToday()
    val cycle = AdventureMath.cycleStart(today)
    val byKey = rows.filter { it[Adventures.cardKey] != null }.groupBy { it[Adventures.cardKey]!! }
    val hand = handKeys(couple, cycle, rows).mapNotNull { key ->
        val card = AdventureCatalog.card(key) ?: return@mapNotNull null
        val text = card.text(language)
        // Läuft die Karte schon oder ist sie erlebt, zeigt sie ihren Stand
        val row = byKey[key].orEmpty().maxByOrNull { if (it[Adventures.status] in AdventureMath.ACTIVE) 1 else 0 }
        HandCardDto(key, text.title, text.line, card.category, card.duration, card.cost, row?.get(Adventures.status), row?.get(Adventures.id)?.value?.toString())
    }
    val all = rows.map { adventureDto(it, userId, language, planDates) }
    fun rank(d: AdventureDto) = when {
        d.status == "proposed" && !d.proposedByMe -> 0
        d.status == "proposed" -> 1
        d.status == "accepted" -> 2
        else -> 3
    }
    val active = all.filter { it.status in AdventureMath.ACTIVE }.sortedWith(compareBy<AdventureDto> { rank(it) }.thenBy { it.planDate ?: "9999" })
    val lived = all.filter { it.status == "lived" }.sortedByDescending { it.livedOn ?: "" }
    return AdventuresOverview(
        cycleStart = cycle.toString(), nextCycle = AdventureMath.nextCycle(today).toString(), hand = hand, active = active,
        lived = lived.take(AdventureMath.LIVED_LISTED), livedTotal = lived.size, stamps = AdventureMath.stamps(lived.map { it.category }),
        titleMax = AdventureMath.TITLE_MAX, max = AdventureMath.ACTIVE_MAX, points = PointRules.ADVENTURE
    )
}

/** Erlebte Abenteuer als Momente der Zeitleiste (Text in der Sprache der App, Art und Foto). */
fun adventureMoments(coupleId: UUID, language: String): List<MomentDto> = transaction {
    Adventures.select { (Adventures.coupleId eq coupleId) and (Adventures.status eq "lived") }.toList()
}.mapNotNull { r ->
    val day = r[Adventures.livedOn] ?: return@mapNotNull null
    MomentDto(kind = "adventure", day = day.toString(), code = r[Adventures.category], text = titleOf(r, language).title, photoId = r[Adventures.photoId])
}

/** Löscht die Abenteuer eines Paars (Konto- und Paarlöschung). Countdowns geplanter Abenteuer löscht `deleteCountdownData`. */
fun deleteAdventureData(couple: UUID) {
    transaction {
        Adventures.deleteWhere { it.run { Adventures.coupleId eq couple } }
        AdventureHands.deleteWhere { it.run { AdventureHands.coupleId eq couple } }
    }
}

/** Für den Export: der Text einer Karte in der Sprache der Person. */
fun adventureTitle(row: ResultRow, language: String): String = titleOf(row, language).title

// ---------------------------------------------------------------------------------------------------------------- Routen

fun Route.adventureRoutes() {
    route("/adventures") {
        get {
            val (userId, a) = call.adventureAccess() ?: return@get
            adventureReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            call.respond(overviewOf(userId, a, Localization.languageOf(call)))
        }

        // Eine Karte merken oder gleich vorschlagen: aus dem Katalog oder eine eigene
        post {
            val (userId, a) = call.adventureAccess() ?: return@post
            val req = call.receive<AdventureRequest>()
            val card = req.card?.let { AdventureCatalog.card(it) ?: return@post call.advBad("Diese Karte gibt es nicht", HttpStatusCode.NotFound) }
            val ownTitle = if (card == null) {
                (sanitizeText(req.title, AdventureMath.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@post call.advBad("Die Karte braucht einen Text von höchstens ${AdventureMath.TITLE_MAX} Zeichen")
            } else ""
            val category = card?.category ?: req.category ?: "home"
            val duration = card?.duration ?: req.duration ?: "short"
            val cost = card?.cost ?: req.cost ?: "free"
            if (category !in AdventureMath.CATEGORIES || duration !in AdventureMath.DURATIONS || cost !in AdventureMath.COSTS) return@post call.advBad("Ungültige Karte")
            adventureWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val couple = a.coupleId
            val outcome = transaction {
                Couples.select { Couples.id eq couple }.forUpdate().single()
                val rows = Adventures.select { Adventures.coupleId eq couple }.toList()
                if (card != null) {
                    val same = rows.filter { it[Adventures.cardKey] == card.key }
                    if (same.any { it[Adventures.status] in AdventureMath.ACTIVE }) return@transaction "exists"
                }
                if (rows.count { it[Adventures.status] in AdventureMath.ACTIVE } >= AdventureMath.ACTIVE_MAX) return@transaction "full"
                Adventures.insert {
                    it[coupleId] = couple; it[cardKey] = card?.key; it[title] = ownTitle
                    it[Adventures.category] = category; it[Adventures.duration] = duration; it[Adventures.cost] = cost
                    it[createdBy] = userId
                    if (req.propose) { it[status] = "proposed"; it[proposedBy] = userId } else it[status] = "saved"
                }
                "ok"
            }
            when (outcome) {
                "exists" -> return@post call.advBad("Diese Karte habt ihr schon", HttpStatusCode.Conflict)
                "full" -> return@post call.advBad("Ihr habt schon ${AdventureMath.ACTIVE_MAX} offene Abenteuer", HttpStatusCode.Conflict)
            }
            if (req.propose) {
                recordEvent(couple, userId, "adventure_proposed")
                notifyAdventure(a, userId, "proposed")
            } else notifyAdventure(a, userId, "changed")
            call.respond(overviewOf(userId, a, Localization.languageOf(call)))
        }

        route("/{id}") {
            /** Lädt das Abenteuer, prüft den Schritt und antwortet sonst selbst; null heißt: schon geantwortet. */
            suspend fun ApplicationCall.load(userId: UUID, a: AdventureAccess, act: AdventureMath.Act): ResultRow? {
                val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
                val row = id?.let { aid -> transaction { Adventures.select { (Adventures.id eq aid) and (Adventures.coupleId eq a.coupleId) }.singleOrNull() } }
                if (row == null) { advBad("Abenteuer nicht gefunden", HttpStatusCode.NotFound); return null }
                val byMe = row[Adventures.proposedBy] == userId
                if (act == AdventureMath.Act.ACCEPT && row[Adventures.status] == "proposed" && byMe) {
                    advBad("Einen eigenen Vorschlag nimmt die andere Person an", HttpStatusCode.Conflict); return null
                }
                if (!AdventureMath.allowed(row[Adventures.status], act, byMe)) { advBad("Das geht in diesem Stand nicht", HttpStatusCode.Conflict); return null }
                adventureWrites.hit(userId.toString())?.let { respondRateLimited(it); return null }
                return row
            }

            // Eigene Karte ändern (Text, Art, Dauer, Kosten); Karten aus dem Katalog bleiben, wie sie sind
            put {
                val (userId, a) = call.adventureAccess() ?: return@put
                val req = call.receive<AdventureRequest>()
                val title = (sanitizeText(req.title, AdventureMath.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@put call.advBad("Die Karte braucht einen Text von höchstens ${AdventureMath.TITLE_MAX} Zeichen")
                if ((req.category ?: "home") !in AdventureMath.CATEGORIES || (req.duration ?: "short") !in AdventureMath.DURATIONS || (req.cost ?: "free") !in AdventureMath.COSTS)
                    return@put call.advBad("Ungültige Karte")
                val row = call.load(userId, a, AdventureMath.Act.EDIT) ?: return@put
                if (row[Adventures.cardKey] != null) return@put call.advBad("Das geht in diesem Stand nicht", HttpStatusCode.Conflict)
                val id = row[Adventures.id].value
                transaction {
                    Adventures.update({ Adventures.id eq id }) {
                        it[Adventures.title] = title
                        req.category?.let { c -> it[category] = c }; req.duration?.let { d -> it[duration] = d }; req.cost?.let { c -> it[cost] = c }
                        it[updatedAt] = Instant.now()
                    }
                }
                notifyAdventure(a, userId, "changed")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }

            post("/propose") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val row = call.load(userId, a, AdventureMath.Act.PROPOSE) ?: return@post
                val id = row[Adventures.id].value
                transaction { Adventures.update({ Adventures.id eq id }) { it[status] = "proposed"; it[proposedBy] = userId; it[updatedAt] = Instant.now() } }
                recordEvent(a.coupleId, userId, "adventure_proposed")
                notifyAdventure(a, userId, "proposed")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }

            // „Bin dabei“: nur die andere Person nimmt einen Vorschlag an
            post("/accept") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val row = call.load(userId, a, AdventureMath.Act.ACCEPT) ?: return@post
                val id = row[Adventures.id].value
                transaction { Adventures.update({ Adventures.id eq id }) { it[status] = "accepted"; it[acceptedAt] = Instant.now(); it[updatedAt] = Instant.now() } }
                recordEvent(a.coupleId, userId, "adventure_accepted")
                notifyAdventure(a, userId, "accepted")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }

            // „Doch nicht“, „Lieber ein anderes“, „Nicht mehr merken“: die Karte geht still zurück in den Stapel (eine eigene wird wieder gemerkt)
            post("/drop") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val row = call.load(userId, a, AdventureMath.Act.DROP) ?: return@post
                val id = row[Adventures.id].value
                val couple = a.coupleId
                val next = AdventureMath.afterDrop(row[Adventures.cardKey] != null, row[Adventures.status])
                val countdown = row[Adventures.countdownId]
                val removedCountdown = transaction {
                    // Ein Termin, den das Abenteuer angelegt hat, fällt mit weg
                    val removed = countdown?.let { cd -> Countdowns.deleteWhere { it.run { (Countdowns.id eq cd) and (Countdowns.coupleId eq couple) and (Countdowns.kind eq "custom") } } } ?: 0
                    if (next == null) Adventures.deleteWhere { it.run { Adventures.id eq id } }
                    else Adventures.update({ Adventures.id eq id }) { it[status] = next; it[proposedBy] = null; it[acceptedAt] = null; it[countdownId] = null; it[updatedAt] = Instant.now() }
                    removed > 0
                }
                if (removedCountdown) notifyCountdownsChanged(a.partnerId)
                notifyAdventure(a, userId, "changed")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }

            // Termin festlegen: wird ein Countdown (beim zweiten Mal wird er verschoben)
            post("/plan") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val date = parseDay(call.receive<AdventureDateRequest>().date)?.takeIf { DreamsMath.planDateOk(it, streakToday()) } ?: return@post call.advBad("Ungültiges Datum")
                val row = call.load(userId, a, AdventureMath.Act.PLAN) ?: return@post
                val id = row[Adventures.id].value
                val couple = a.coupleId
                val language = Localization.languageOf(call)
                val title = titleOf(row, language).title.take(60)
                val ok = transaction {
                    val existing = row[Adventures.countdownId]?.let { cd -> Countdowns.select { (Countdowns.id eq cd) and (Countdowns.coupleId eq couple) }.singleOrNull() }
                    val countdown = if (existing != null) {
                        val cdId = existing[Countdowns.id].value
                        Countdowns.update({ Countdowns.id eq cdId }) { it[eventDate] = date; it[Countdowns.title] = title; it[notifiedKey] = null; it[updatedAt] = Instant.now() }
                        cdId
                    } else {
                        if (Countdowns.select { (Countdowns.coupleId eq couple) and (Countdowns.kind eq "custom") }.count() >= 30) return@transaction false
                        Countdowns.insert {
                            it[coupleId] = couple; it[kind] = "custom"; it[Countdowns.title] = title; it[eventDate] = date
                            it[icon] = AdventureMath.countdownIcon(row[Adventures.category]); it[yearly] = false; it[createdBy] = userId
                        }[Countdowns.id].value
                    }
                    Adventures.update({ Adventures.id eq id }) { it[countdownId] = countdown; it[updatedAt] = Instant.now() }
                    true
                }
                if (!ok) return@post call.advBad("Ihr habt schon 30 Countdowns. Löscht zuerst einen.")
                notifyCountdownsChanged(a.partnerId)
                notifyAdventure(a, userId, "changed")
                call.respond(overviewOf(userId, a, language))
            }

            // Erlebt: Tag und freiwillig ein Foto der Erinnerungen; wird ein Moment und füllt das Sparschwein (für beide, einmal je Abenteuer)
            post("/lived") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val req = call.receive<AdventureDateRequest>()
                val date = parseDay(req.date)?.takeIf { DreamsMath.livedDateOk(it, streakToday()) } ?: return@post call.advBad("Ungültiges Datum")
                val photo = req.photoId?.let { p -> runCatching { UUID.fromString(p).toString() }.getOrNull() ?: return@post call.advBad("Ungültiges Foto") }
                val row = call.load(userId, a, AdventureMath.Act.LIVED) ?: return@post
                val id = row[Adventures.id].value
                val first = row[Adventures.status] != "lived"
                transaction { Adventures.update({ Adventures.id eq id }) { it[status] = "lived"; it[livedOn] = date; it[photoId] = photo; it[updatedAt] = Instant.now() } }
                if (first) {
                    PointsEngine.awardAdventure(a.coupleId, id, listOf(userId, a.partnerId))
                    recordEvent(a.coupleId, userId, "adventure_lived", "category" to row[Adventures.category])
                    notifyAdventure(a, userId, "lived")
                } else notifyAdventure(a, userId, "changed")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }

            // Doch noch nicht erlebt: wieder angenommen (die Punkte bleiben, sie werden nie abgezogen)
            post("/reopen") {
                val (userId, a) = call.adventureAccess() ?: return@post
                val row = call.load(userId, a, AdventureMath.Act.REOPEN) ?: return@post
                val id = row[Adventures.id].value
                transaction { Adventures.update({ Adventures.id eq id }) { it[status] = "accepted"; it[livedOn] = null; it[photoId] = null; it[updatedAt] = Instant.now() } }
                notifyAdventure(a, userId, "changed")
                call.respond(overviewOf(userId, a, Localization.languageOf(call)))
            }
        }
    }
}
