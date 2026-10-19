package com.couplesapp.routes

import com.couplesapp.models.Amends
import com.couplesapp.models.CoupleItems
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.PointEntries
import com.couplesapp.models.ShopOffers
import com.couplesapp.models.ShopPurchases
import com.couplesapp.models.Users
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
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.count
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.sum
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

// ---------------------------------------------------------------------------------------------------------------- Antworten und Anfragen

@Serializable data class PointRulesDto(
    val streak: Int, val daily: Int, val quiz: Int, val pet: Int, val petPerDay: Int, val hug: Int, val activityCap: Int,
    val giftMax: Int, val priceMin: Int, val priceMax: Int, val offersMax: Int, val reasonMax: Int, val titleMax: Int, val resetHours: Int
)

/** [byPartner]: die Buchung hat der Partner gemacht (Geschenk, Abzug, Wiedergutmachung, Zurücksetzen). [ref] siehe [PointEntries]. */
@Serializable data class PointEntryDto(
    val id: String, val kind: String, val amount: Int, val reason: String, val joke: Boolean, val byPartner: Boolean,
    val ref: String?, val reverted: Boolean, val createdAt: String
)

/** [mine]: ich schulde sie (ich bin die Person, die es gutmachen soll); sonst habe ich sie vorgeschlagen. */
@Serializable data class AmendsDto(val id: String, val kind: String, val title: String, val points: Int, val status: String, val mine: Boolean, val createdAt: String)

@Serializable data class ResetPreviewDto(val current: Int, val after: Int, val entries: List<PointEntryDto>)

@Serializable data class PointsOverview(
    val balance: Int, val partnerBalance: Int, val history: List<PointEntryDto>, val amends: List<AmendsDto>,
    val resetPreview: ResetPreviewDto?, val rules: PointRulesDto, val items: List<String>
)

@Serializable data class PointsSummary(val balance: Int, val items: List<String>)

@Serializable data class AmendsRequest(val kind: String, val title: String = "", val points: Int)
@Serializable data class GiveRequest(val kind: String, val amount: Int, val reason: String = "", val joke: Boolean = false, val amends: AmendsRequest? = null)

@Serializable data class OfferDto(val id: String, val title: String, val price: Int, val voucher: Boolean)
@Serializable data class PurchaseDto(val id: String, val title: String, val price: Int, val status: String, val mine: Boolean, val createdAt: String, val voucher: Boolean)
@Serializable data class ShopItemDto(val key: String, val price: Int, val owned: Boolean, val boughtByMe: Boolean)
@Serializable data class ShopOverview(
    val balance: Int, val partnerOffers: List<OfferDto>, val myOffers: List<OfferDto>, val purchases: List<PurchaseDto>,
    val items: List<ShopItemDto>, val rules: PointRulesDto
)
@Serializable data class OfferRequest(val title: String, val price: Int, val voucher: Boolean? = null)
@Serializable data class BuyRequest(val offerId: String)

// ---------------------------------------------------------------------------------------------------------------- Zugriff und Rechnen

private class PointsAccess(val coupleId: UUID, val partnerId: UUID)

private fun accessOf(userId: UUID): PointsAccess? = findPartner(userId)?.let { PointsAccess(it.coupleId, it.partnerId) }

/** Buchungen, Käufe und Wiedergutmachungen: wenige je Stunde reichen, mehr wäre ein Fehler der App oder Spielerei. */
private val writeLimiter = RateLimiter(120, Duration.ofHours(1))

private fun dayStart(): Instant = streakToday().atStartOfDay(STREAK_ZONE).toInstant()

private fun rulesDto() = PointRulesDto(
    PointRules.STREAK_DAY, PointRules.DAILY, PointRules.QUIZ, PointRules.PET, PointRules.PET_PER_DAY, PointRules.HUG, PointRules.ACTIVITY_CAP_PER_DAY,
    PointRules.GIFT_MAX, PointRules.PRICE_MIN, PointRules.PRICE_MAX, PointRules.OFFERS_MAX, PointRules.REASON_MAX, PointRules.TITLE_MAX, PointRules.RESET_HOURS.toInt()
)

private fun entryDto(row: ResultRow, partnerId: UUID) = PointEntryDto(
    id = row[PointEntries.id].value.toString(), kind = row[PointEntries.kind], amount = row[PointEntries.amount], reason = row[PointEntries.reason],
    joke = row[PointEntries.joke], byPartner = row[PointEntries.actorId] == partnerId, ref = row[PointEntries.ref], reverted = row[PointEntries.reverted],
    createdAt = row[PointEntries.createdAt].toString()
)

private fun amendsDto(row: ResultRow, me: UUID) = AmendsDto(
    id = row[Amends.id].value.toString(), kind = row[Amends.kind], title = row[Amends.title], points = row[Amends.points], status = row[Amends.status],
    mine = row[Amends.debtorId] == me, createdAt = row[Amends.createdAt].toString()
)

/** Muss in einer Transaktion laufen. */
private fun balanceIn(coupleId: UUID, userId: UUID): Int =
    PointEntries.slice(PointEntries.amount.sum()).select { (PointEntries.coupleId eq coupleId) and (PointEntries.userId eq userId) }
        .single()[PointEntries.amount.sum()] ?: 0

private fun ownedItems(coupleId: UUID): List<String> = transaction {
    CoupleItems.select { CoupleItems.coupleId eq coupleId }.map { it[CoupleItems.itemKey] }
}

/** Wirft eine Zeile für die Person, damit gleichzeitige Käufe den Stand nicht doppelt ausgeben. */
private fun lockUser(userId: UUID) { Users.select { Users.id eq userId }.forUpdate().single() }

/** Punkte für etwas, das ihr gemeinsam macht. Gleiche Ursache zählt nur einmal ([ref]), und am Tag gibt es höchstens [PointRules.ACTIVITY_CAP_PER_DAY]. */
object PointsEngine {
    fun balance(coupleId: UUID, userId: UUID): Int = transaction { balanceIn(coupleId, userId) }

    fun award(coupleId: UUID, userId: UUID, ref: String, points: Int): Boolean = runCatching {
        transaction {
            if (PointEntries.select { (PointEntries.userId eq userId) and (PointEntries.ref eq ref) }.count() > 0) return@transaction false
            val today = PointEntries.slice(PointEntries.amount.sum()).select {
                (PointEntries.userId eq userId) and (PointEntries.kind eq "activity") and (PointEntries.createdAt greaterEq dayStart())
            }.single()[PointEntries.amount.sum()] ?: 0
            val give = cappedActivity(points, today)
            if (give <= 0) return@transaction false
            PointEntries.insert {
                it[PointEntries.coupleId] = coupleId
                it[PointEntries.userId] = userId
                it[kind] = "activity"
                it[amount] = give
                it[PointEntries.ref] = ref
            }
            true
        }
    }.getOrDefault(false)

    /** Haustier pflegen: [PointRules.PET] Punkt, höchstens [PointRules.PET_PER_DAY] Mal am Tag. */
    fun awardPet(coupleId: UUID, userId: UUID): Boolean {
        val today = streakToday()
        val done = transaction { PointEntries.select { (PointEntries.userId eq userId) and (PointEntries.ref like "pet:$today:%") }.count().toInt() }
        if (done >= PointRules.PET_PER_DAY) return false
        return award(coupleId, userId, "pet:$today:${done + 1}", PointRules.PET)
    }
}

/** Löscht alle Punkte-Daten eines Paars (Konto- und Paarlöschung). */
fun deletePointsData(couple: UUID) {
    transaction {
        PointEntries.deleteWhere { it.run { PointEntries.coupleId eq couple } }
        ShopOffers.deleteWhere { it.run { ShopOffers.coupleId eq couple } }
        ShopPurchases.deleteWhere { it.run { ShopPurchases.coupleId eq couple } }
        CoupleItems.deleteWhere { it.run { CoupleItems.coupleId eq couple } }
        Amends.deleteWhere { it.run { Amends.coupleId eq couple } }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Übersichten

private fun overviewOf(userId: UUID, access: PointsAccess): PointsOverview = transaction {
    val me = userId
    val partner = access.partnerId
    val balance = balanceIn(access.coupleId, me)
    val partnerBalance = balanceIn(access.coupleId, partner)
    val history = PointEntries.select { (PointEntries.coupleId eq access.coupleId) and (PointEntries.userId eq me) }
        .orderBy(PointEntries.createdAt, SortOrder.DESC).limit(60).map { entryDto(it, partner) }
    val amends = Amends.select {
        (Amends.coupleId eq access.coupleId) and (Amends.status inList listOf("open", "reported")) and ((Amends.debtorId eq me) or (Amends.proposerId eq me))
    }.orderBy(Amends.createdAt, SortOrder.DESC).map { amendsDto(it, me) }
    PointsOverview(balance, partnerBalance, history, amends, resetPreviewIn(access, me, partnerBalance), rulesDto(), ownedItemsIn(access.coupleId))
}

private fun ownedItemsIn(coupleId: UUID): List<String> = CoupleItems.select { CoupleItems.coupleId eq coupleId }.map { it[CoupleItems.itemKey] }

/** Was ein Zurücksetzen von Bens Stand durch mich zurücknähme; null, wenn nichts da ist. Läuft in einer Transaktion. */
private fun resetPreviewIn(access: PointsAccess, me: UUID, partnerBalance: Int, now: Instant = Instant.now()): ResetPreviewDto? {
    val rows = PointEntries.select {
        (PointEntries.coupleId eq access.coupleId) and (PointEntries.userId eq access.partnerId) and (PointEntries.actorId eq me)
    }.toList()
    val keep = resetCandidates(rows.map { ResetEntry(it[PointEntries.id].value, it[PointEntries.kind], it[PointEntries.amount], it[PointEntries.actorId], it[PointEntries.createdAt], it[PointEntries.reverted]) }, me, now)
        .map { it.id }.toSet()
    if (keep.isEmpty()) return null
    val used = rows.filter { it[PointEntries.id].value in keep }
    return ResetPreviewDto(partnerBalance, partnerBalance - used.sumOf { it[PointEntries.amount] }, used.sortedByDescending { it[PointEntries.createdAt] }.map { entryDto(it, access.partnerId) })
}

private fun offerDto(row: ResultRow) = OfferDto(row[ShopOffers.id].value.toString(), row[ShopOffers.title], row[ShopOffers.price], row[ShopOffers.voucher])

private fun shopOf(userId: UUID, access: PointsAccess): ShopOverview = transaction {
    val balance = balanceIn(access.coupleId, userId)
    val offers = ShopOffers.select { ShopOffers.coupleId eq access.coupleId }.orderBy(ShopOffers.createdAt, SortOrder.ASC).toList()
    val purchases = ShopPurchases.select { (ShopPurchases.coupleId eq access.coupleId) and ((ShopPurchases.buyerId eq userId) or (ShopPurchases.ownerId eq userId)) }
        .orderBy(ShopPurchases.createdAt, SortOrder.DESC).limit(30).map {
            PurchaseDto(it[ShopPurchases.id].value.toString(), it[ShopPurchases.title], it[ShopPurchases.price], it[ShopPurchases.status], it[ShopPurchases.buyerId] == userId, it[ShopPurchases.createdAt].toString(), it[ShopPurchases.voucher])
        }
    val owned = CoupleItems.select { CoupleItems.coupleId eq access.coupleId }.associate { it[CoupleItems.itemKey] to it[CoupleItems.buyerId] }
    ShopOverview(
        balance, offers.filter { it[ShopOffers.ownerId] == access.partnerId }.map(::offerDto), offers.filter { it[ShopOffers.ownerId] == userId }.map(::offerDto), purchases,
        PointRules.ITEMS.map { (key, price) -> ShopItemDto(key, price, key in owned, owned[key] == userId) }, rulesDto()
    )
}

// ---------------------------------------------------------------------------------------------------------------- Routen

private suspend fun ApplicationCall.pointsAccess(): Pair<UUID, PointsAccess>? {
    val userId = currentUserId()
    val access = accessOf(userId)
    if (access == null) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Punkte"))
        return null
    }
    return userId to access
}

private suspend fun ApplicationCall.idParam(): UUID? {
    val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
    if (id == null) respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden"))
    return id
}

private suspend fun ApplicationCall.bad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

/** Wer schreibt, zählt gegen das Stundenlimit; false = schon beantwortet. */
private suspend fun ApplicationCall.writeAllowed(userId: UUID): Boolean {
    writeLimiter.hit(userId.toString())?.let { respondRateLimited(it); return false }
    return true
}

private fun notifyPartner(access: PointsAccess, from: UUID, action: String, vararg extra: Pair<String, String>) =
    PushDispatcher.notify(access.partnerId, "points", "action" to action, *extra, from = from)

fun Route.pointsRoutes() {
    route("/points") {
        get {
            val (userId, access) = call.pointsAccess() ?: return@get
            call.respond(overviewOf(userId, access))
        }

        // Kurzfassung für die Startseite: Stand und gekauftes Zubehör
        get("/summary") {
            val (userId, access) = call.pointsAccess() ?: return@get
            call.respond(PointsSummary(PointsEngine.balance(access.coupleId, userId), ownedItems(access.coupleId)))
        }

        // Geschenk oder Abzug für den Partner, bei Abzügen mit einer Wiedergutmachung zum Vorschlagen
        post("/give") {
            val (userId, access) = call.pointsAccess() ?: return@post
            val request = call.receive<GiveRequest>()
            if (request.kind != "gift" && request.kind != "deduct") return@post call.bad("Ungültige Art der Buchung")
            if (request.amount !in 1..PointRules.GIFT_MAX) return@post call.bad("Die Punkte müssen zwischen 1 und ${PointRules.GIFT_MAX} liegen")
            val reason = when (val r = sanitizeText(request.reason, PointRules.REASON_MAX)) {
                is TextInput.Ok -> r.value
                TextInput.Empty -> ""
                TextInput.TooLong -> return@post call.bad("Der Grund darf höchstens ${PointRules.REASON_MAX} Zeichen lang sein")
            }
            val deduct = request.kind == "deduct"
            var amendsKind: String? = null
            var amendsTitle = ""
            request.amends?.let { a ->
                if (!deduct || a.kind !in PointRules.AMENDS_KINDS || a.points !in 1..PointRules.GIFT_MAX) return@post call.bad("Ungültige Wiedergutmachung")
                if (a.kind == "custom") {
                    amendsTitle = (sanitizeText(a.title, PointRules.TITLE_MAX) as? TextInput.Ok)?.value ?: return@post call.bad("Ungültige Wiedergutmachung")
                }
                amendsKind = a.kind
            }
            if (!call.writeAllowed(userId)) return@post
            val today = dayStart()
            val booked = transaction {
                PointEntries.select {
                    (PointEntries.coupleId eq access.coupleId) and (PointEntries.actorId eq userId) and (PointEntries.kind inList listOf("gift", "deduct")) and (PointEntries.createdAt greaterEq today)
                }.sumOf { kotlin.math.abs(it[PointEntries.amount]) }
            }
            if (booked + request.amount > PointRules.MANUAL_DAILY_MAX) return@post call.bad("Heute sind keine weiteren Buchungen mehr möglich", HttpStatusCode.TooManyRequests)
            val tooMany = amendsKind != null && transaction {
                Amends.select { (Amends.coupleId eq access.coupleId) and (Amends.debtorId eq access.partnerId) and (Amends.status inList listOf("open", "reported")) }.count() >= PointRules.OPEN_AMENDS_MAX
            }
            if (tooMany) return@post call.bad("Es sind schon zu viele Wiedergutmachungen offen")
            transaction {
                PointEntries.insert {
                    it[coupleId] = access.coupleId
                    it[PointEntries.userId] = access.partnerId
                    it[actorId] = userId
                    it[kind] = request.kind
                    it[amount] = if (deduct) -request.amount else request.amount
                    it[PointEntries.reason] = reason
                    it[joke] = deduct && request.joke
                }
                amendsKind?.let { k ->
                    val p = request.amends!!.points
                    Amends.insert {
                        it[coupleId] = access.coupleId
                        it[debtorId] = access.partnerId
                        it[proposerId] = userId
                        it[kind] = k
                        it[title] = amendsTitle
                        it[points] = p
                    }
                }
            }
            recordEvent(access.coupleId, userId, if (deduct) "points_deduct" else "points_gift", "amount" to request.amount.toString())
            notifyPartner(access, userId, request.kind, "amount" to request.amount.toString())
            if (amendsKind != null) notifyPartner(access, userId, "amends_new")
            call.respond(overviewOf(userId, access))
        }

        // Zurücksetzen: nur die andere Person, und nur ihre eigenen Buchungen der letzten 24 Stunden
        get("/reset-preview") {
            val (userId, access) = call.pointsAccess() ?: return@get
            val preview = transaction { resetPreviewIn(access, userId, balanceIn(access.coupleId, access.partnerId)) }
            if (preview == null) call.bad("Es gibt nichts zurückzunehmen", HttpStatusCode.NotFound) else call.respond(preview)
        }

        post("/reset") {
            val (userId, access) = call.pointsAccess() ?: return@post
            if (!call.writeAllowed(userId)) return@post
            val done = transaction {
                lockUser(access.partnerId)
                val preview = resetPreviewIn(access, userId, balanceIn(access.coupleId, access.partnerId)) ?: return@transaction false
                val ids = preview.entries.map { UUID.fromString(it.id) }
                PointEntries.update({ PointEntries.id inList ids }) { it[reverted] = true }
                PointEntries.insert {
                    it[coupleId] = access.coupleId
                    it[PointEntries.userId] = access.partnerId
                    it[actorId] = userId
                    it[kind] = "reset"
                    it[amount] = preview.after - preview.current
                }
                true
            }
            if (!done) return@post call.bad("Es gibt nichts zurückzunehmen", HttpStatusCode.Conflict)
            recordEvent(access.coupleId, userId, "points_reset")
            notifyPartner(access, userId, "reset")
            call.respond(overviewOf(userId, access))
        }

        // Wiedergutmachungen: melden (die Person, die es schuldet), bestätigen, „noch nicht“ und zurückziehen (die vorschlagende Person)
        route("/amends/{id}") {
            fun transition(path: String, from: String, to: String, byDebtor: Boolean, action: String, award: Boolean = false) {
                post(path) {
                    val (userId, access) = call.pointsAccess() ?: return@post
                    val id = call.idParam() ?: return@post
                    if (!call.writeAllowed(userId)) return@post
                    val outcome = transaction {
                        val row = Amends.select { (Amends.id eq id) and (Amends.coupleId eq access.coupleId) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                        val allowed = if (byDebtor) row[Amends.debtorId] == userId else row[Amends.proposerId] == userId
                        if (!allowed || row[Amends.status] != from) return@transaction "state"
                        val now = Instant.now()
                        Amends.update({ Amends.id eq id }) {
                            it[status] = to
                            if (to == "reported") it[reportedAt] = now
                            if (to == "confirmed") it[confirmedAt] = now
                        }
                        if (award) {
                            val kindKey = row[Amends.kind]
                            val titleText = row[Amends.title]
                            val pts = row[Amends.points]
                            val debtor = row[Amends.debtorId]
                            PointEntries.insert {
                                it[coupleId] = access.coupleId
                                it[PointEntries.userId] = debtor
                                it[actorId] = userId
                                it[kind] = "amends"
                                it[amount] = pts
                                it[reason] = titleText
                                it[ref] = "amends:$id:$kindKey"
                            }
                        }
                        "ok"
                    }
                    when (outcome) {
                        "missing" -> return@post call.bad("Wiedergutmachung nicht gefunden", HttpStatusCode.NotFound)
                        "state" -> return@post call.bad("Das ist gerade nicht möglich", HttpStatusCode.Conflict)
                    }
                    recordEvent(access.coupleId, userId, "points_$action")
                    if (action != "amends_cancelled") notifyPartner(access, userId, action)
                    call.respond(overviewOf(userId, access))
                }
            }
            transition("/report", "open", "reported", byDebtor = true, action = "amends_reported")
            transition("/confirm", "reported", "confirmed", byDebtor = false, action = "amends_confirmed", award = true)
            transition("/decline", "reported", "open", byDebtor = false, action = "amends_declined")
            transition("/cancel", "open", "cancelled", byDebtor = false, action = "amends_cancelled")
        }

        route("/shop") {
            get {
                val (userId, access) = call.pointsAccess() ?: return@get
                call.respond(shopOf(userId, access))
            }

            // Eigene Angebote für den Partner
            post("/offers") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val request = call.receive<OfferRequest>()
                val title = (sanitizeText(request.title, PointRules.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@post call.bad("Der Titel darf nicht leer sein und höchstens ${PointRules.TITLE_MAX} Zeichen haben")
                if (request.price !in PointRules.PRICE_MIN..PointRules.PRICE_MAX) return@post call.bad("Der Preis muss zwischen ${PointRules.PRICE_MIN} und ${PointRules.PRICE_MAX} Punkten liegen")
                if (!call.writeAllowed(userId)) return@post
                val full = transaction { ShopOffers.select { (ShopOffers.coupleId eq access.coupleId) and (ShopOffers.ownerId eq userId) }.count() >= PointRules.OFFERS_MAX }
                if (full) return@post call.bad("Du hast schon ${PointRules.OFFERS_MAX} Angebote")
                transaction {
                    ShopOffers.insert {
                        it[coupleId] = access.coupleId
                        it[ownerId] = userId
                        it[ShopOffers.title] = title
                        it[price] = request.price
                        it[voucher] = request.voucher ?: false
                    }
                }
                call.respond(shopOf(userId, access))
            }
            put("/offers/{id}") {
                val (userId, access) = call.pointsAccess() ?: return@put
                val id = call.idParam() ?: return@put
                val request = call.receive<OfferRequest>()
                val title = (sanitizeText(request.title, PointRules.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@put call.bad("Der Titel darf nicht leer sein und höchstens ${PointRules.TITLE_MAX} Zeichen haben")
                if (request.price !in PointRules.PRICE_MIN..PointRules.PRICE_MAX) return@put call.bad("Der Preis muss zwischen ${PointRules.PRICE_MIN} und ${PointRules.PRICE_MAX} Punkten liegen")
                if (!call.writeAllowed(userId)) return@put
                val updated = transaction {
                    ShopOffers.update({ (ShopOffers.id eq id) and (ShopOffers.coupleId eq access.coupleId) and (ShopOffers.ownerId eq userId) }) {
                        it[ShopOffers.title] = title
                        it[price] = request.price
                        // Ohne Angabe bleibt das Kennzeichen, wie es ist (ältere App-Versionen kennen es nicht)
                        request.voucher?.let { v -> it[voucher] = v }
                    }
                }
                if (updated == 0) return@put call.bad("Angebot nicht gefunden", HttpStatusCode.NotFound)
                call.respond(shopOf(userId, access))
            }
            delete("/offers/{id}") {
                val (userId, access) = call.pointsAccess() ?: return@delete
                val id = call.idParam() ?: return@delete
                val owner = userId
                val couple = access.coupleId
                val deleted = transaction { ShopOffers.deleteWhere { it.run { (ShopOffers.id eq id) and (ShopOffers.coupleId eq couple) and (ShopOffers.ownerId eq owner) } } }
                if (deleted == 0) return@delete call.bad("Angebot nicht gefunden", HttpStatusCode.NotFound)
                call.respond(shopOf(userId, access))
            }

            // Ein Angebot des Partners kaufen: die Punkte sind sofort abgebucht, der Partner bestätigt oder gibt den Kauf zurück
            post("/buy") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val request = call.receive<BuyRequest>()
                val offerId = runCatching { UUID.fromString(request.offerId) }.getOrNull() ?: return@post call.bad("Angebot nicht gefunden", HttpStatusCode.NotFound)
                if (!call.writeAllowed(userId)) return@post
                val outcome = transaction {
                    lockUser(userId)
                    val offer = ShopOffers.select { (ShopOffers.id eq offerId) and (ShopOffers.coupleId eq access.coupleId) }.singleOrNull() ?: return@transaction "missing"
                    if (offer[ShopOffers.ownerId] != access.partnerId) return@transaction "own"
                    val price = offer[ShopOffers.price]
                    if (balanceIn(access.coupleId, userId) < price) return@transaction "poor"
                    val title = offer[ShopOffers.title]
                    val purchaseId = ShopPurchases.insert {
                        it[coupleId] = access.coupleId
                        it[buyerId] = userId
                        it[ownerId] = access.partnerId
                        it[ShopPurchases.title] = title
                        it[ShopPurchases.price] = price
                        it[ShopPurchases.voucher] = offer[ShopOffers.voucher]
                    }[ShopPurchases.id].value
                    PointEntries.insert {
                        it[coupleId] = access.coupleId
                        it[PointEntries.userId] = userId
                        it[kind] = "purchase"
                        it[amount] = -price
                        it[reason] = title
                        it[ref] = "purchase:$purchaseId"
                    }
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Angebot nicht gefunden", HttpStatusCode.NotFound)
                    "own" -> return@post call.bad("Dein eigenes Angebot kannst du nicht kaufen")
                    "poor" -> return@post call.bad("Zu wenig Punkte", HttpStatusCode.Conflict)
                }
                recordEvent(access.coupleId, userId, "shop_purchase")
                notifyPartner(access, userId, "purchase")
                call.respond(shopOf(userId, access))
            }

            // Der Anbietende bestätigt, dass er es eingelöst hat, oder gibt den Kauf zurück (die Punkte kommen zurück)
            for ((path, to) in listOf("fulfill" to "fulfilled", "return" to "returned")) {
                post("/purchases/{id}/$path") {
                    val (userId, access) = call.pointsAccess() ?: return@post
                    val id = call.idParam() ?: return@post
                    if (!call.writeAllowed(userId)) return@post
                    val outcome = transaction {
                        val row = ShopPurchases.select { (ShopPurchases.id eq id) and (ShopPurchases.coupleId eq access.coupleId) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                        if (row[ShopPurchases.ownerId] != userId || row[ShopPurchases.status] != "open") return@transaction "state"
                        ShopPurchases.update({ ShopPurchases.id eq id }) {
                            it[status] = to
                            it[resolvedAt] = Instant.now()
                        }
                        if (to == "returned") {
                            val buyer = row[ShopPurchases.buyerId]
                            val pts = row[ShopPurchases.price]
                            val titleText = row[ShopPurchases.title]
                            PointEntries.insert {
                                it[coupleId] = access.coupleId
                                it[PointEntries.userId] = buyer
                                it[actorId] = userId
                                it[kind] = "refund"
                                it[amount] = pts
                                it[reason] = titleText
                                it[ref] = "refund:$id"
                            }
                        }
                        "ok"
                    }
                    when (outcome) {
                        "missing" -> return@post call.bad("Kauf nicht gefunden", HttpStatusCode.NotFound)
                        "state" -> return@post call.bad("Das ist gerade nicht möglich", HttpStatusCode.Conflict)
                    }
                    notifyPartner(access, userId, if (to == "fulfilled") "purchase_done" else "purchase_returned")
                    call.respond(shopOf(userId, access))
                }
            }

            // Zubehör fürs Wohnzimmer: gehört dem Paar, bezahlt wird vom eigenen Stand
            post("/items/{key}/buy") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val key = call.parameters["key"].orEmpty()
                val price = PointRules.ITEMS[key] ?: return@post call.bad("Dieses Zubehör gibt es nicht", HttpStatusCode.NotFound)
                if (!call.writeAllowed(userId)) return@post
                val outcome = transaction {
                    lockUser(userId)
                    if (CoupleItems.select { (CoupleItems.coupleId eq access.coupleId) and (CoupleItems.itemKey eq key) }.count() > 0) return@transaction "owned"
                    if (balanceIn(access.coupleId, userId) < price) return@transaction "poor"
                    CoupleItems.insert {
                        it[coupleId] = access.coupleId
                        it[itemKey] = key
                        it[buyerId] = userId
                        it[CoupleItems.price] = price
                    }
                    PointEntries.insert {
                        it[coupleId] = access.coupleId
                        it[PointEntries.userId] = userId
                        it[kind] = "purchase"
                        it[amount] = -price
                        it[ref] = "item:$key"
                    }
                    "ok"
                }
                when (outcome) {
                    "owned" -> return@post call.bad("Dieses Zubehör habt ihr schon", HttpStatusCode.Conflict)
                    "poor" -> return@post call.bad("Zu wenig Punkte", HttpStatusCode.Conflict)
                }
                recordEvent(access.coupleId, userId, "shop_item", "item" to key)
                call.respond(shopOf(userId, access))
            }
        }
    }
}
