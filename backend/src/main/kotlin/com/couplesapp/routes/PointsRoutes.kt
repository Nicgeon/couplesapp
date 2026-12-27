package com.couplesapp.routes

import com.couplesapp.models.Amends
import com.couplesapp.models.CoupleItems
import com.couplesapp.models.CoupleLook
import com.couplesapp.models.Couples
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.PointEntries
import com.couplesapp.models.ShopGifts
import com.couplesapp.models.ShopOffers
import com.couplesapp.models.ShopPurchases
import com.couplesapp.models.Wishes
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
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.count
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.sum
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.temporal.TemporalAdjusters
import java.util.UUID

// Das Sparschwein gehört dem Paar (Roadmap Punkt 20): ein Stand für beide (Summe aller Buchungen des Paars), gefüllt nur durch gemeinsames Tun, geleert für das
// gemeinsame Zuhause. Schenken, Abziehen, Zurücksetzen, Wiedergutmachungen und Angebote mit Preis gibt es nicht mehr; dafür den Wunschzettel ohne Preis.

// ---------------------------------------------------------------------------------------------------------------- Antworten und Anfragen

/** Die Regeln für die App. Felder früherer Fassungen (Haustier, Umarmung, Schenken, Preise, Zurücksetzen) bleiben für ältere Apps und stehen auf 0. */
@Serializable data class PointRulesDto(
    val streak: Int, val daily: Int, val quiz: Int, val pet: Int, val petPerDay: Int, val hug: Int, val activityCap: Int,
    val giftMax: Int, val priceMin: Int, val priceMax: Int, val offersMax: Int, val reasonMax: Int, val titleMax: Int, val resetHours: Int,
    val game: Int = 0, val wishesMax: Int = 0, val adventure: Int = 0
)

/** [byPartner]: die Buchung geht auf den Partner zurück (z. B. er hat etwas gekauft); bei gemeinsamen Aktivitäten false. [ref] siehe [PointEntries]. */
@Serializable data class PointEntryDto(
    val id: String, val kind: String, val amount: Int, val reason: String, val joke: Boolean, val byPartner: Boolean,
    val ref: String?, val reverted: Boolean, val createdAt: String
)

/** Nur noch für ältere Apps: Wiedergutmachungen und Zurücksetzen gibt es nicht mehr, die Listen bleiben leer. */
@Serializable data class AmendsDto(val id: String, val kind: String, val title: String, val points: Int, val status: String, val mine: Boolean, val createdAt: String)
@Serializable data class ResetPreviewDto(val current: Int, val after: Int, val entries: List<PointEntryDto>)

/** [balance] ist der Stand des Sparschweins (für beide gleich, [partnerBalance] wiederholt ihn für ältere Apps). [week]: was diese Woche dazukam. */
@Serializable data class PointsOverview(
    val balance: Int, val partnerBalance: Int, val history: List<PointEntryDto>, val amends: List<AmendsDto>,
    val resetPreview: ResetPreviewDto?, val rules: PointRulesDto, val items: List<String>,
    val look: Map<String, String> = emptyMap(), val gifts: List<GiftDto> = emptyList(), val week: PointsWeekDto = PointsWeekDto()
)

/** Eine ungeöffnete Überraschung: [fromMe] habe ich sie gekauft (sonst ist sie für mich); [key] sieht nur, wer sie auspackt oder zurücknimmt, die Szene zeigt nur das Paket. */
@Serializable data class GiftDto(val id: String, val key: String, val fromMe: Boolean, val message: String, val createdAt: String)

/** Stand, gekauftes Zubehör und Einträge, der gewählte Look je Rubrik (Standard fehlt) und die Pakete im Zimmer: genug für die Startseite. */
@Serializable data class PointsSummary(val balance: Int, val items: List<String>, val look: Map<String, String> = emptyMap(), val gifts: List<GiftDto> = emptyList())

@Serializable data class OfferDto(val id: String, val title: String, val price: Int, val voucher: Boolean)
@Serializable data class PurchaseDto(val id: String, val title: String, val price: Int, val status: String, val mine: Boolean, val createdAt: String, val voucher: Boolean)
@Serializable data class ShopItemDto(val key: String, val price: Int, val owned: Boolean, val boughtByMe: Boolean)
/** Der Shop: Stand des Sparschweins und das Zubehör samt Look. Angebote und Käufe beim Partner gibt es nicht mehr (die Listen bleiben für ältere Apps leer). */
@Serializable data class ShopOverview(
    val balance: Int, val partnerOffers: List<OfferDto>, val myOffers: List<OfferDto>, val purchases: List<PurchaseDto>,
    val items: List<ShopItemDto>, val rules: PointRulesDto, val look: Map<String, String> = emptyMap(), val gifts: List<GiftDto> = emptyList()
)
@Serializable data class LookRequest(val slot: String, val item: String = "")
/** Zubehör oder Eintrag kaufen: ohne Angaben für das Paar, mit [gift] als Überraschung für die andere Person (mit einem Gruß von höchstens 60 Zeichen). */
@Serializable data class ItemBuyRequest(val gift: Boolean = false, val message: String = "")

/** Ein Wunsch: [mine] ist meiner (sonst der des Partners); erfüllt hat ihn [fulfilledByMe] ich oder der Partner, mit [voucher] als Gutschein. */
@Serializable data class WishDto(
    val id: String, val title: String, val mine: Boolean, val status: String, val voucher: Boolean, val fulfilledByMe: Boolean,
    val createdAt: String, val fulfilledAt: String? = null
)
/** Der Wunschzettel: meine offenen Wünsche, die offenen des Partners und die zuletzt erfüllten beider (neueste zuerst). */
@Serializable data class WishesOverview(val mine: List<WishDto>, val partner: List<WishDto>, val fulfilled: List<WishDto>, val max: Int, val titleMax: Int)
@Serializable data class WishRequest(val title: String)
@Serializable data class FulfillRequest(val voucher: Boolean = false)

// ---------------------------------------------------------------------------------------------------------------- Zugriff und Rechnen

private class PointsAccess(val coupleId: UUID, val partnerId: UUID)

private fun accessOf(userId: UUID): PointsAccess? = findPartner(userId)?.let { PointsAccess(it.coupleId, it.partnerId) }

/** Käufe und Wünsche: wenige je Stunde reichen, mehr wäre ein Fehler der App oder Spielerei. */
private val writeLimiter = RateLimiter(120, Duration.ofHours(1))

private fun dayStart(): Instant = streakToday().atStartOfDay(STREAK_ZONE).toInstant()
private fun weekStart(): Instant = streakToday().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(STREAK_ZONE).toInstant()

private fun rulesDto() = PointRulesDto(
    PointRules.STREAK_DAY, PointRules.DAILY, PointRules.QUIZ, 0, 0, 0, PointRules.ACTIVITY_CAP_PER_DAY,
    0, 0, 0, 0, PointRules.REASON_MAX, PointRules.TITLE_MAX, 0, game = PointRules.GAME, wishesMax = PointRules.WISHES_OPEN_MAX,
    adventure = PointRules.ADVENTURE
)

private fun entryDto(row: ResultRow, partnerId: UUID) = PointEntryDto(
    id = row[PointEntries.id].value.toString(), kind = row[PointEntries.kind], amount = row[PointEntries.amount], reason = row[PointEntries.reason],
    joke = row[PointEntries.joke], byPartner = (row[PointEntries.actorId] ?: row[PointEntries.userId]) == partnerId, ref = row[PointEntries.ref],
    reverted = row[PointEntries.reverted], createdAt = row[PointEntries.createdAt].toString()
)

/** Der Stand des Sparschweins: alle Buchungen des Paars. Muss in einer Transaktion laufen. */
internal fun balanceIn(coupleId: UUID): Int =
    PointEntries.slice(PointEntries.amount.sum()).select { PointEntries.coupleId eq coupleId }.single()[PointEntries.amount.sum()] ?: 0

private fun ownedItems(coupleId: UUID): List<String> = transaction {
    CoupleItems.select { CoupleItems.coupleId eq coupleId }.map { it[CoupleItems.itemKey] }
}

/** Der gewählte Look des Paars: Rubrik zu Eintrag; Rubriken ohne Zeile gelten als Standard und fehlen. Läuft in einer Transaktion. */
internal fun lookIn(coupleId: UUID): Map<String, String> =
    CoupleLook.select { CoupleLook.coupleId eq coupleId }.associate { it[CoupleLook.slot] to it[CoupleLook.pick] }

/** Die ungeöffneten Überraschungen des Paars, die älteste zuerst. Läuft in einer Transaktion. */
/** Ein Stück der Rubrik wählen (in der Transaktion des Aufrufers, der geprüft hat, dass es dem Paar gehört). Der Standard ist die Abwesenheit einer Zeile, so bleibt die Tabelle klein und neue Rubriken brauchen nichts. */
internal fun setLook(couple: UUID, by: UUID, slot: ShopCatalog.Slot, slotKey: String, chosen: String) {
    val existing = CoupleLook.select { (CoupleLook.coupleId eq couple) and (CoupleLook.slot eq slotKey) }.count() > 0
    if (chosen == slot.default) {
        if (existing) CoupleLook.deleteWhere { it.run { (CoupleLook.coupleId eq couple) and (CoupleLook.slot eq slotKey) } }
    } else if (existing) {
        CoupleLook.update({ (CoupleLook.coupleId eq couple) and (CoupleLook.slot eq slotKey) }) {
            it[CoupleLook.pick] = chosen
            it[updatedBy] = by
            it[updatedAt] = Instant.now()
        }
    } else {
        CoupleLook.insert {
            it[coupleId] = couple
            it[CoupleLook.slot] = slotKey
            it[CoupleLook.pick] = chosen
            it[updatedBy] = by
        }
    }
}

private fun giftsIn(coupleId: UUID, me: UUID): List<GiftDto> =
    ShopGifts.select { (ShopGifts.coupleId eq coupleId) and (ShopGifts.status eq "open") }.orderBy(ShopGifts.createdAt, SortOrder.ASC).map {
        GiftDto(it[ShopGifts.id].value.toString(), it[ShopGifts.itemKey], it[ShopGifts.giverId] == me, it[ShopGifts.message], it[ShopGifts.createdAt].toString())
    }

/** Sperrt die Zeile des Paars, damit zwei gleichzeitige Käufe das Sparschwein nicht doppelt ausgeben. */
internal fun lockCouple(coupleId: UUID) { Couples.select { Couples.id eq coupleId }.forUpdate().single() }

/** Punkte für etwas, das ihr gemeinsam macht. Gleiche Ursache zählt je Person nur einmal ([ref]), und je Person gibt es am Tag höchstens [PointRules.ACTIVITY_CAP_PER_DAY]. */
object PointsEngine {
    /** Der Stand des Sparschweins des Paars. */
    fun balance(coupleId: UUID): Int = transaction { balanceIn(coupleId) }

    /** [reason]: eine feste Kennung zur Anzeige (bei Partien die Art des Spiels), nie ein Text der Nutzer. */
    fun award(coupleId: UUID, userId: UUID, ref: String, points: Int, reason: String = ""): Boolean = runCatching {
        transaction {
            if (PointEntries.select { (PointEntries.userId eq userId) and (PointEntries.ref eq ref) }.count() > 0) return@transaction false
            val today = PointEntries.slice(PointEntries.amount.sum()).select {
                (PointEntries.userId eq userId) and (PointEntries.kind eq "activity") and (PointEntries.createdAt greaterEq dayStart()) and
                    (PointEntries.reason neq PointRules.ADVENTURE_REASON)
            }.single()[PointEntries.amount.sum()] ?: 0
            val give = cappedActivity(points, today)
            if (give <= 0) return@transaction false
            PointEntries.insert {
                it[PointEntries.coupleId] = coupleId
                it[PointEntries.userId] = userId
                it[kind] = "activity"
                it[amount] = give
                it[PointEntries.ref] = ref
                it[PointEntries.reason] = reason.take(60)
            }
            true
        }
    }.getOrDefault(false)

    /** Eine Partie ist zu Ende: beide bekommen [PointRules.GAME], egal wer gewonnen hat (gewetteifert wird im Spiel, nicht um Punkte). [kind] steht als Grund im Verlauf. */
    fun awardGame(coupleId: UUID, gameId: UUID, kind: String, players: List<UUID>) {
        players.distinct().forEach { award(coupleId, it, "game:$gameId", PointRules.GAME, kind) }
    }

    /**
     * Ein Abenteuer ist erlebt: beide bekommen [PointRules.ADVENTURE], einmal je Abenteuer und Person (über `ref`), höchstens
     * [PointRules.ADVENTURES_PER_DAY] am Tag; außerhalb der Grenze der täglichen Aktivitäten (siehe [award]).
     */
    fun awardAdventure(coupleId: UUID, adventureId: UUID, players: List<UUID>) {
        val ref = "adventure:$adventureId"
        players.distinct().forEach { user ->
            runCatching {
                transaction {
                    if (PointEntries.select { (PointEntries.userId eq user) and (PointEntries.ref eq ref) }.count() > 0) return@transaction
                    val today = PointEntries.select {
                        (PointEntries.userId eq user) and (PointEntries.reason eq PointRules.ADVENTURE_REASON) and (PointEntries.createdAt greaterEq dayStart())
                    }.count()
                    if (today >= PointRules.ADVENTURES_PER_DAY) return@transaction
                    PointEntries.insert {
                        it[PointEntries.coupleId] = coupleId; it[userId] = user; it[kind] = "activity"; it[amount] = PointRules.ADVENTURE
                        it[PointEntries.ref] = ref; it[reason] = PointRules.ADVENTURE_REASON
                    }
                }
            }
        }
    }
}

/** Löscht alle Punkte-Daten eines Paars (Konto- und Paarlöschung). */
fun deletePointsData(couple: UUID) {
    transaction {
        PointEntries.deleteWhere { it.run { PointEntries.coupleId eq couple } }
        ShopOffers.deleteWhere { it.run { ShopOffers.coupleId eq couple } }
        ShopPurchases.deleteWhere { it.run { ShopPurchases.coupleId eq couple } }
        CoupleItems.deleteWhere { it.run { CoupleItems.coupleId eq couple } }
        CoupleLook.deleteWhere { it.run { CoupleLook.coupleId eq couple } }
        ShopGifts.deleteWhere { it.run { ShopGifts.coupleId eq couple } }
        Amends.deleteWhere { it.run { Amends.coupleId eq couple } }
        Wishes.deleteWhere { it.run { Wishes.coupleId eq couple } }
    }
}

/**
 * Übergang zum gemeinsamen Sparschwein (beim Start, wiederholbar): offene Wiedergutmachungen werden geschlossen; gekaufte, noch nicht eingelöste Angebote werden
 * Wünsche der Person, die sie gekauft hat, und die Punkte gehen zurück ins Sparschwein; Angebote fallen weg. Die beiden Stände sind von selbst eins, weil der
 * Stand jetzt die Summe aller Buchungen des Paars ist.
 */
fun migrateSharedPoints() {
    transaction {
        Amends.update({ Amends.status inList listOf("open", "reported") }) { it[status] = "closed" }
        ShopPurchases.select { ShopPurchases.status eq "open" }.toList().forEach { row ->
            val id = row[ShopPurchases.id].value
            val couple = row[ShopPurchases.coupleId]
            val buyer = row[ShopPurchases.buyerId]
            val title = row[ShopPurchases.title]
            val price = row[ShopPurchases.price]
            Wishes.insert {
                it[coupleId] = couple
                it[ownerId] = buyer
                it[Wishes.title] = title
            }
            if (PointEntries.select { PointEntries.ref eq "refund:$id" }.empty()) {
                PointEntries.insert {
                    it[coupleId] = couple
                    it[userId] = buyer
                    it[kind] = "refund"
                    it[amount] = price
                    it[reason] = title
                    it[ref] = "refund:$id"
                }
            }
            ShopPurchases.update({ ShopPurchases.id eq id }) { it[status] = "converted"; it[resolvedAt] = Instant.now() }
        }
        ShopOffers.deleteWhere { it.run { ShopOffers.id.isNotNull() } }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Übersichten

private fun overviewOf(userId: UUID, access: PointsAccess): PointsOverview = transaction {
    val balance = balanceIn(access.coupleId)
    val rows = PointEntries.select { PointEntries.coupleId eq access.coupleId }.orderBy(PointEntries.createdAt, SortOrder.DESC).limit(120).map { entryDto(it, access.partnerId) }
    val week = PointEntries.select { (PointEntries.coupleId eq access.coupleId) and (PointEntries.kind eq "activity") and (PointEntries.createdAt greaterEq weekStart()) }
        .map { it[PointEntries.ref] to it[PointEntries.amount] }
    PointsOverview(
        balance, balance, mergeHistory(rows).take(60), emptyList(), null, rulesDto(), ownedItemsIn(access.coupleId),
        lookIn(access.coupleId), giftsIn(access.coupleId, userId), weekOf(week)
    )
}

internal fun ownedItemsIn(coupleId: UUID): List<String> = CoupleItems.select { CoupleItems.coupleId eq coupleId }.map { it[CoupleItems.itemKey] }

private fun shopOf(userId: UUID, access: PointsAccess): ShopOverview = transaction {
    val owned = CoupleItems.select { CoupleItems.coupleId eq access.coupleId }.associate { it[CoupleItems.itemKey] to it[CoupleItems.buyerId] }
    ShopOverview(
        balanceIn(access.coupleId), emptyList(), emptyList(), emptyList(),
        (PointRules.ITEMS + ShopCatalog.PRICES).map { (key, price) -> ShopItemDto(key, price, key in owned, owned[key] == userId) }, rulesDto(),
        lookIn(access.coupleId), giftsIn(access.coupleId, userId)
    )
}

private fun wishDto(row: ResultRow, me: UUID) = WishDto(
    id = row[Wishes.id].value.toString(), title = row[Wishes.title], mine = row[Wishes.ownerId] == me, status = row[Wishes.status], voucher = row[Wishes.voucher],
    fulfilledByMe = row[Wishes.fulfilledBy] == me, createdAt = row[Wishes.createdAt].toString(), fulfilledAt = row[Wishes.fulfilledAt]?.toString()
)

private fun wishesOf(userId: UUID, access: PointsAccess): WishesOverview = transaction {
    val open = Wishes.select { (Wishes.coupleId eq access.coupleId) and (Wishes.status eq "open") }.orderBy(Wishes.createdAt, SortOrder.DESC).map { wishDto(it, userId) }
    val done = Wishes.select { (Wishes.coupleId eq access.coupleId) and (Wishes.status eq "fulfilled") }.orderBy(Wishes.fulfilledAt, SortOrder.DESC)
        .limit(PointRules.WISHES_FULFILLED_LISTED).map { wishDto(it, userId) }
    WishesOverview(open.filter { it.mine }, open.filter { !it.mine }, done, PointRules.WISHES_OPEN_MAX, PointRules.TITLE_MAX)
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

/** Wege früherer Fassungen (Schenken, Abziehen, Zurücksetzen, Wiedergutmachung, Angebote): ältere Apps bekommen einen Hinweis statt eines Fehlers. */
private suspend fun ApplicationCall.gone() = respond(HttpStatusCode.Gone, ErrorResponse("Diese Funktion gibt es nicht mehr. Bitte aktualisiere die App."))

private fun Route.goneRoutes() {
    for (path in listOf("/give", "/reset", "/amends/{id}/{action}", "/shop/offers", "/shop/buy", "/shop/purchases/{id}/{action}")) post(path) { call.gone() }
    get("/reset-preview") { call.gone() }
    put("/shop/offers/{id}") { call.gone() }
    delete("/shop/offers/{id}") { call.gone() }
}

fun Route.pointsRoutes() {
    route("/points") {
        get {
            val (userId, access) = call.pointsAccess() ?: return@get
            call.respond(overviewOf(userId, access))
        }

        // Kurzfassung für die Startseite: Stand und gekauftes Zubehör
        get("/summary") {
            val (userId, access) = call.pointsAccess() ?: return@get
            val (look, gifts) = transaction { lookIn(access.coupleId) to giftsIn(access.coupleId, userId) }
            call.respond(PointsSummary(PointsEngine.balance(access.coupleId), ownedItems(access.coupleId), look, gifts))
        }

        // Den Look wählen: je Rubrik ein Eintrag, den das Paar besitzt (oder der Standard, mit leerem [LookRequest.item]). Beide dürfen, die letzte Wahl gilt.
        put("/look") {
            val (userId, access) = call.pointsAccess() ?: return@put
            val request = call.receive<LookRequest>()
            val slotKey = request.slot
            val slot = ShopCatalog.slot(slotKey) ?: return@put call.bad("Diese Rubrik gibt es nicht", HttpStatusCode.NotFound)
            val chosen = request.item.ifEmpty { slot.default }
            if (!call.writeAllowed(userId)) return@put
            val outcome = transaction {
                val owned = ownedItemsIn(access.coupleId).toSet()
                if (!ShopCatalog.pickable(slotKey, chosen, owned)) return@transaction "unavailable"
                setLook(access.coupleId, userId, slot, slotKey, chosen)
                "ok"
            }
            if (outcome != "ok") return@put call.bad("Das gehört euch noch nicht", HttpStatusCode.Conflict)
            notifyPartner(access, userId, "look")
            call.respond(transaction { lookIn(access.coupleId) })
        }

        goneRoutes()

        // Der Wunschzettel: was jede Person sich wünscht und was der andere erfüllt hat. Ohne Preis, nie gezählt oder verglichen.
        route("/wishes") {
            get {
                val (userId, access) = call.pointsAccess() ?: return@get
                call.respond(wishesOf(userId, access))
            }

            post {
                val (userId, access) = call.pointsAccess() ?: return@post
                val title = (sanitizeText(call.receive<WishRequest>().title, PointRules.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@post call.bad("Der Wunsch braucht einen Text von höchstens ${PointRules.TITLE_MAX} Zeichen")
                if (!call.writeAllowed(userId)) return@post
                val couple = access.coupleId
                val added = transaction {
                    val open = Wishes.select { (Wishes.coupleId eq couple) and (Wishes.ownerId eq userId) and (Wishes.status eq "open") }.count()
                    if (open >= PointRules.WISHES_OPEN_MAX) return@transaction false
                    Wishes.insert {
                        it[coupleId] = couple
                        it[ownerId] = userId
                        it[Wishes.title] = title
                    }
                    true
                }
                if (!added) return@post call.bad("Du hast schon ${PointRules.WISHES_OPEN_MAX} offene Wünsche", HttpStatusCode.Conflict)
                recordEvent(couple, userId, "wish_added")
                // Still: die App des Partners lädt den Wunschzettel neu, ohne Meldung
                notifyPartner(access, userId, "wishes")
                call.respond(wishesOf(userId, access))
            }

            put("/{id}") {
                val (userId, access) = call.pointsAccess() ?: return@put
                val id = call.idParam() ?: return@put
                val title = (sanitizeText(call.receive<WishRequest>().title, PointRules.TITLE_MAX) as? TextInput.Ok)?.value
                    ?: return@put call.bad("Der Wunsch braucht einen Text von höchstens ${PointRules.TITLE_MAX} Zeichen")
                if (!call.writeAllowed(userId)) return@put
                val couple = access.coupleId
                val changed = transaction {
                    Wishes.update({ (Wishes.id eq id) and (Wishes.coupleId eq couple) and (Wishes.ownerId eq userId) and (Wishes.status eq "open") }) { it[Wishes.title] = title }
                }
                if (changed == 0) return@put call.bad("Wunsch nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(access, userId, "wishes")
                call.respond(wishesOf(userId, access))
            }

            delete("/{id}") {
                val (userId, access) = call.pointsAccess() ?: return@delete
                val id = call.idParam() ?: return@delete
                if (!call.writeAllowed(userId)) return@delete
                val couple = access.coupleId
                val deleted = transaction {
                    Wishes.deleteWhere { it.run { (Wishes.id eq id) and (Wishes.coupleId eq couple) and (Wishes.ownerId eq userId) and (Wishes.status eq "open") } }
                }
                if (deleted == 0) return@delete call.bad("Wunsch nicht gefunden", HttpStatusCode.NotFound)
                notifyPartner(access, userId, "wishes")
                call.respond(wishesOf(userId, access))
            }

            // Einen Wunsch der anderen Person erfüllen (als erledigt oder als Gutschein, den die App vorher über BonBon ausgestellt hat)
            post("/{id}/fulfill") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val id = call.idParam() ?: return@post
                val voucher = runCatching { call.receive<FulfillRequest>() }.getOrNull()?.voucher ?: false
                if (!call.writeAllowed(userId)) return@post
                val couple = access.coupleId
                val outcome = transaction {
                    val row = Wishes.select { (Wishes.id eq id) and (Wishes.coupleId eq couple) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                    if (row[Wishes.ownerId] == userId) return@transaction "own"
                    if (row[Wishes.status] != "open") return@transaction "state"
                    Wishes.update({ Wishes.id eq id }) {
                        it[status] = "fulfilled"
                        it[Wishes.voucher] = voucher
                        it[fulfilledBy] = userId
                        it[fulfilledAt] = Instant.now()
                    }
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Wunsch nicht gefunden", HttpStatusCode.NotFound)
                    "own" -> return@post call.bad("Deinen eigenen Wunsch erfüllt die andere Person")
                    "state" -> return@post call.bad("Dieser Wunsch ist schon erfüllt", HttpStatusCode.Conflict)
                }
                recordEvent(couple, userId, "wish_fulfilled")
                // Ohne Text: der Wunsch steht nie in der Meldung
                notifyPartner(access, userId, "wish_fulfilled")
                call.respond(wishesOf(userId, access))
            }
        }

        route("/shop") {
            get {
                val (userId, access) = call.pointsAccess() ?: return@get
                call.respond(shopOf(userId, access))
            }

            // Zubehör oder einen Eintrag der Rubriken kaufen: gehört dem Paar, bezahlt wird aus dem gemeinsamen Sparschwein. Mit gift = true als Überraschung (siehe unten).
            post("/items/{key}/buy") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val key = call.parameters["key"].orEmpty()
                val price = ShopCatalog.price(key) ?: return@post call.bad("Dieses Zubehör gibt es nicht", HttpStatusCode.NotFound)
                // Ältere Apps schicken keinen Text mit: dann ein ganz normaler Kauf
                val request = runCatching { call.receive<ItemBuyRequest>() }.getOrNull() ?: ItemBuyRequest()
                val message = when (val m = sanitizeText(request.message, PointRules.REASON_MAX)) {
                    is TextInput.Ok -> m.value
                    TextInput.Empty -> ""
                    TextInput.TooLong -> return@post call.bad("Der Gruß darf höchstens ${PointRules.REASON_MAX} Zeichen haben")
                }
                if (!call.writeAllowed(userId)) return@post
                val outcome = transaction {
                    lockCouple(access.coupleId)
                    if (CoupleItems.select { (CoupleItems.coupleId eq access.coupleId) and (CoupleItems.itemKey eq key) }.count() > 0) return@transaction "owned"
                    val pending = ShopGifts.select { (ShopGifts.coupleId eq access.coupleId) and (ShopGifts.status eq "open") }.map { it[ShopGifts.itemKey] }
                    if (key in pending) return@transaction "pending"
                    if (request.gift && pending.size >= PointRules.GIFTS_OPEN_MAX) return@transaction "full"
                    if (balanceIn(access.coupleId) < price) return@transaction "poor"
                    if (request.gift) {
                        val id = ShopGifts.insert {
                            it[coupleId] = access.coupleId
                            it[giverId] = userId
                            it[receiverId] = access.partnerId
                            it[itemKey] = key
                            it[ShopGifts.price] = price
                            it[ShopGifts.message] = message
                        }[ShopGifts.id].value
                        PointEntries.insert {
                            it[coupleId] = access.coupleId
                            it[PointEntries.userId] = userId
                            it[kind] = "purchase"
                            it[amount] = -price
                            it[ref] = "gift:$id"
                        }
                        return@transaction "gift"
                    }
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
                    "pending" -> return@post call.bad("Dafür liegt schon eine Überraschung im Zimmer", HttpStatusCode.Conflict)
                    "full" -> return@post call.bad("Es liegen schon zu viele Überraschungen im Zimmer", HttpStatusCode.Conflict)
                    "poor" -> return@post call.bad("Zu wenig Punkte", HttpStatusCode.Conflict)
                }
                if (outcome == "gift") {
                    recordEvent(access.coupleId, userId, "shop_gift")
                    // Neutral: der Gruß und das Stück stehen nie in der Meldung
                    notifyPartner(access, userId, "surprise")
                } else {
                    recordEvent(access.coupleId, userId, "shop_item", "item" to key)
                }
                call.respond(shopOf(userId, access))
            }

            // Eine Überraschung auspacken (nur wer sie bekommt): das Stück gehört jetzt dem Paar, die andere Person erfährt es
            post("/gifts/{id}/open") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val id = call.idParam() ?: return@post
                if (!call.writeAllowed(userId)) return@post
                var opened: String? = null
                val outcome = transaction {
                    val row = ShopGifts.select { (ShopGifts.id eq id) and (ShopGifts.coupleId eq access.coupleId) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                    if (row[ShopGifts.receiverId] != userId || row[ShopGifts.status] != "open") return@transaction "state"
                    val key = row[ShopGifts.itemKey]
                    val giver = row[ShopGifts.giverId]
                    val have = CoupleItems.select { (CoupleItems.coupleId eq access.coupleId) and (CoupleItems.itemKey eq key) }.count() > 0
                    if (!have) {
                        val paid = row[ShopGifts.price]
                        CoupleItems.insert {
                            it[coupleId] = access.coupleId
                            it[itemKey] = key
                            it[buyerId] = giver
                            it[CoupleItems.price] = paid
                        }
                    }
                    ShopGifts.update({ ShopGifts.id eq id }) {
                        it[status] = "opened"
                        it[resolvedAt] = Instant.now()
                    }
                    opened = key
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Überraschung nicht gefunden", HttpStatusCode.NotFound)
                    "state" -> return@post call.bad("Das ist gerade nicht möglich", HttpStatusCode.Conflict)
                }
                recordEvent(access.coupleId, userId, "shop_item", "item" to opened.orEmpty())
                notifyPartner(access, userId, "surprise_opened")
                call.respond(shopOf(userId, access))
            }

            // Eine Überraschung zurücknehmen (nur wer sie gekauft hat, solange sie zu ist): die Punkte kommen zurück ins Sparschwein
            post("/gifts/{id}/cancel") {
                val (userId, access) = call.pointsAccess() ?: return@post
                val id = call.idParam() ?: return@post
                if (!call.writeAllowed(userId)) return@post
                val outcome = transaction {
                    val row = ShopGifts.select { (ShopGifts.id eq id) and (ShopGifts.coupleId eq access.coupleId) }.forUpdate().singleOrNull() ?: return@transaction "missing"
                    if (row[ShopGifts.giverId] != userId || row[ShopGifts.status] != "open") return@transaction "state"
                    val paid = row[ShopGifts.price]
                    ShopGifts.update({ ShopGifts.id eq id }) {
                        it[status] = "cancelled"
                        it[resolvedAt] = Instant.now()
                    }
                    PointEntries.insert {
                        it[coupleId] = access.coupleId
                        it[PointEntries.userId] = userId
                        it[kind] = "refund"
                        it[amount] = paid
                        it[ref] = "giftrefund:$id"
                    }
                    "ok"
                }
                when (outcome) {
                    "missing" -> return@post call.bad("Überraschung nicht gefunden", HttpStatusCode.NotFound)
                    "state" -> return@post call.bad("Das ist gerade nicht möglich", HttpStatusCode.Conflict)
                }
                call.respond(shopOf(userId, access))
            }
        }
    }
}
