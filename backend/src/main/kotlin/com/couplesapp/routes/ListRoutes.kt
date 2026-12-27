package com.couplesapp.routes

import com.couplesapp.i18n.Localization
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ListItems
import com.couplesapp.models.SharedLists
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.ListSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.webSocket
import kotlinx.serialization.Serializable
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
import java.util.UUID

private const val MAX_LISTS = 20
private const val MAX_ITEMS = 300
private const val MAX_TEXT = 200
private const val MAX_NOTE = 500
private const val MAX_TITLE = 100
private val KINDS = setOf("wish", "dates", "bucket", "free")
private val writeLimiter = RateLimiter(300, Duration.ofHours(1))

/** Höchstens eine Meldung „neu auf der Liste“ je Liste und Person in 30 Minuten: wer mehrere Punkte hintereinander einträgt, stört den Partner nicht mehrfach. */
private val newItemPush = RateLimiter(1, Duration.ofMinutes(30))

@Serializable data class ListSummary(val id: String, val kind: String, val title: String, val open: Int, val done: Int, val mine: Int = 0, val partner: Int = 0, val partnerNew: Boolean = false, val updatedAt: String)
@Serializable data class ListsResponse(val lists: List<ListSummary>)
@Serializable data class CreateListRequest(val kind: String, val title: String, val withSuggestions: Boolean = false)
@Serializable data class PatchListRequest(val title: String)
@Serializable data class ListItemDto(
    val id: String, val text: String, val note: String? = null,
    /** Wunschliste: der Wunsch gehört mir */
    val mine: Boolean = false,
    /** von wem der Punkt stammt: "me" | "partner" */
    val by: String,
    val done: Boolean = false, val doneAt: String? = null, val doneBy: String? = null,
    val photoId: String? = null,
    /** nur bei fremden Wünschen: "me" (von mir reserviert) | "partner" (schon vergeben) | null; bei eigenen nie gesetzt */
    val reserved: String? = null,
    val createdAt: String
)
@Serializable data class ListDetail(val id: String, val kind: String, val title: String, val items: List<ListItemDto>)
@Serializable data class CreateItemRequest(val text: String, val note: String? = null)
@Serializable data class PatchItemRequest(val text: String? = null, val note: String? = null, val done: Boolean? = null, val photoId: String? = null, val clearPhoto: Boolean = false)
@Serializable data class ReserveRequest(val reserved: Boolean)
@Serializable data class SuggestionsResponse(val items: List<String>)

private class Access(val coupleId: UUID, val partnerId: UUID)

private fun accessOf(userId: UUID): Access? = findPartner(userId)?.let { Access(it.coupleId, it.partnerId) }

private fun listRow(id: UUID, coupleId: UUID) =
    transaction { SharedLists.select { (SharedLists.id eq id) and (SharedLists.coupleId eq coupleId) }.singleOrNull() }

private fun touch(listId: UUID) = transaction { SharedLists.update({ SharedLists.id eq listId }) { it[updatedAt] = Instant.now() } }

private suspend fun notifyPartner(partnerId: UUID, listId: UUID) = ListSocketRegistry.sendToUser(partnerId, """{"type":"lists_changed","listId":"$listId"}""")

private fun parseUuid(s: String?) = runCatching { UUID.fromString(s) }.getOrNull()

private fun clean(s: String?, max: Int): String? = s?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.length > max) null else it }

internal fun listItemDto(row: org.jetbrains.exposed.sql.ResultRow, kind: String, viewer: UUID): ListItemDto {
    val owner = row[ListItems.ownerId]
    val mine = kind == "wish" && owner == viewer
    val reservedBy = row[ListItems.reservedBy]
    return ListItemDto(
        id = row[ListItems.id].value.toString(), text = row[ListItems.text], note = row[ListItems.note], mine = mine,
        by = if (row[ListItems.addedBy] == viewer) "me" else "partner",
        done = row[ListItems.doneAt] != null, doneAt = row[ListItems.doneAt]?.toString(), doneBy = row[ListItems.doneBy]?.let { if (it == viewer) "me" else "partner" },
        photoId = row[ListItems.photoId],
        // Die Reservierung bleibt vor der Person verborgen, der der Wunsch gehört
        reserved = if (kind == "wish" && !mine && reservedBy != null) (if (reservedBy == viewer) "me" else "partner") else null,
        createdAt = row[ListItems.createdAt].toString()
    )
}

/** Löscht alle Listen und Punkte eines Paars (Konto- und Paarlöschung). */
fun deleteListData(coupleId: UUID) {
    transaction {
        val ids = SharedLists.select { SharedLists.coupleId eq coupleId }.map { it[SharedLists.id].value }
        if (ids.isNotEmpty()) ListItems.deleteWhere { it.run { ListItems.listId inList ids } }
        SharedLists.deleteWhere { it.run { SharedLists.coupleId eq coupleId } }
    }
}

fun Route.listRoutes() {
    webSocket("/ws/lists") {
        val userId = call.currentUserId()
        ListSocketRegistry.register(userId, this, call.currentSessionId())
        try { for (frame in incoming) { /* vom Client erwarten wir nichts */ } } catch (e: kotlinx.coroutines.channels.ClosedReceiveChannelException) { } catch (e: java.io.IOException) { } finally { ListSocketRegistry.unregister(userId, this) }
    }

    route("/lists") {
        get {
            val userId = call.currentUserId()
            val access = accessOf(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für gemeinsame Listen"))
            val now = Instant.now()
            val result = transaction {
                SharedLists.select { SharedLists.coupleId eq access.coupleId }.orderBy(SharedLists.createdAt to SortOrder.ASC).map { l ->
                    val kind = l[SharedLists.kind]
                    val items = ListItems.select { ListItems.listId eq l[SharedLists.id].value }.toList()
                    // Bei Wunschlisten zählen nur offene Wünsche; „mine“/„partner“ trennt, wessen Wünsche es sind
                    val open = items.count { it[ListItems.doneAt] == null }
                    ListSummary(
                        id = l[SharedLists.id].value.toString(), kind = kind, title = l[SharedLists.title], open = open, done = items.size - open,
                        mine = if (kind == "wish") items.count { it[ListItems.ownerId] == userId && it[ListItems.doneAt] == null } else 0,
                        partner = if (kind == "wish") items.count { it[ListItems.ownerId] == access.partnerId && it[ListItems.doneAt] == null } else 0,
                        partnerNew = items.any { it[ListItems.addedBy] == access.partnerId && it[ListItems.doneAt] == null && Duration.between(it[ListItems.createdAt], now).toHours() < 48 },
                        updatedAt = l[SharedLists.updatedAt].toString()
                    )
                }
            }
            call.respond(ListsResponse(result))
        }

        get("/suggestions") {
            call.currentUserId()
            call.respond(SuggestionsResponse(ListSuggestions.forKind(call.request.queryParameters["kind"].orEmpty(), Localization.languageOf(call))))
        }

        post {
            val userId = call.currentUserId()
            val access = accessOf(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für gemeinsame Listen"))
            writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val req = call.receive<CreateListRequest>()
            val title = clean(req.title, MAX_TITLE)
            if (req.kind !in KINDS || title == null) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Liste"))
            if (transaction { SharedLists.select { SharedLists.coupleId eq access.coupleId }.count() } >= MAX_LISTS)
                return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ihr habt schon $MAX_LISTS Listen. Löscht zuerst eine."))
            val suggestions = if (req.withSuggestions) ListSuggestions.forKind(req.kind, Localization.languageOf(call)) else emptyList()
            val id = transaction {
                val listId = SharedLists.insert { it[coupleId] = access.coupleId; it[kind] = req.kind; it[SharedLists.title] = title; it[createdBy] = userId }[SharedLists.id].value
                suggestions.forEach { s -> ListItems.insert { it[ListItems.listId] = listId; it[text] = s; it[addedBy] = userId } }
                listId
            }
            notifyPartner(access.partnerId, id)
            call.respond(HttpStatusCode.Created, ListSummary(id.toString(), req.kind, title, suggestions.size, 0, updatedAt = Instant.now().toString()))
        }

        route("/{id}") {
            get {
                val userId = call.currentUserId()
                val access = accessOf(userId) ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val row = parseUuid(call.parameters["id"])?.let { listRow(it, access.coupleId) } ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val kind = row[SharedLists.kind]
                val items = transaction { ListItems.select { ListItems.listId eq row[SharedLists.id].value }.orderBy(ListItems.createdAt to SortOrder.DESC).map { listItemDto(it, kind, userId) } }
                call.respond(ListDetail(row[SharedLists.id].value.toString(), kind, row[SharedLists.title], items))
            }

            patch {
                val userId = call.currentUserId()
                val access = accessOf(userId) ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val id = parseUuid(call.parameters["id"])?.takeIf { listRow(it, access.coupleId) != null } ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@patch }
                val title = clean(call.receive<PatchListRequest>().title, MAX_TITLE) ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Liste"))
                transaction { SharedLists.update({ SharedLists.id eq id }) { it[SharedLists.title] = title; it[updatedAt] = Instant.now() } }
                notifyPartner(access.partnerId, id)
                call.respond(HttpStatusCode.OK, mapOf("status" to "ok"))
            }

            delete {
                val userId = call.currentUserId()
                val access = accessOf(userId) ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val id = parseUuid(call.parameters["id"])?.takeIf { listRow(it, access.coupleId) != null } ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val owner = access.coupleId
                transaction {
                    ListItems.deleteWhere { it.run { ListItems.listId eq id } }
                    SharedLists.deleteWhere { it.run { (SharedLists.id eq id) and (SharedLists.coupleId eq owner) } }
                }
                notifyPartner(access.partnerId, id)
                call.respond(HttpStatusCode.OK, mapOf("status" to "ok"))
            }

            get("/random") {
                val userId = call.currentUserId()
                val access = accessOf(userId) ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val row = parseUuid(call.parameters["id"])?.let { listRow(it, access.coupleId) } ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val kind = row[SharedLists.kind]
                if (kind == "wish") return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Liste"))
                val pick = transaction { ListItems.select { (ListItems.listId eq row[SharedLists.id].value) and ListItems.doneAt.isNull() }.toList().randomOrNull()?.let { listItemDto(it, kind, userId) } }
                if (pick == null) call.respond(HttpStatusCode.NoContent) else call.respond(pick)
            }

            post("/items") {
                val userId = call.currentUserId()
                val access = accessOf(userId) ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                val row = parseUuid(call.parameters["id"])?.let { listRow(it, access.coupleId) } ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Liste nicht gefunden"))
                writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val req = call.receive<CreateItemRequest>()
                val text = clean(req.text, MAX_TEXT)
                val note = req.note?.let { clean(it, MAX_NOTE) ?: if (it.isBlank()) null else return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Eintrag")) }
                if (text == null) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Eintrag"))
                val listId = row[SharedLists.id].value
                if (transaction { ListItems.select { ListItems.listId eq listId }.count() } >= MAX_ITEMS)
                    return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Diese Liste ist voll ($MAX_ITEMS Punkte)."))
                val kind = row[SharedLists.kind]
                val newId = transaction {
                    ListItems.insert {
                        it[ListItems.listId] = listId; it[ListItems.text] = text; it[ListItems.note] = note; it[addedBy] = userId
                        if (kind == "wish") it[ownerId] = userId
                    }[ListItems.id].value
                }
                touch(listId); notifyPartner(access.partnerId, listId)
                // Nur der Typ und der Absender, nie der Text des Punkts (auch nicht die Liste); gedrosselt je Liste und Person
                if (newItemPush.hit("$listId:$userId") == null) PushDispatcher.notify(access.partnerId, "partner_list", from = userId)
                val dto = transaction { listItemDto(ListItems.select { ListItems.id eq newId }.single(), kind, userId) }
                call.respond(HttpStatusCode.Created, dto)
            }

            route("/items/{itemId}") {
                suspend fun ApplicationCall.resolve(userId: UUID): Triple<Access, org.jetbrains.exposed.sql.ResultRow, org.jetbrains.exposed.sql.ResultRow>? {
                    val access = accessOf(userId) ?: return null
                    val list = parseUuid(parameters["id"])?.let { listRow(it, access.coupleId) } ?: return null
                    val itemId = parseUuid(parameters["itemId"]) ?: return null
                    val item = transaction { ListItems.select { (ListItems.id eq itemId) and (ListItems.listId eq list[SharedLists.id].value) }.singleOrNull() } ?: return null
                    return Triple(access, list, item)
                }

                patch {
                    val userId = call.currentUserId()
                    val (access, list, item) = call.resolve(userId) ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Eintrag nicht gefunden"))
                    writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@patch }
                    val kind = list[SharedLists.kind]
                    val req = call.receive<PatchItemRequest>()
                    // Fremde Wünsche gehören der anderen Person: nur sie ändert oder hakt sie ab
                    if (kind == "wish" && item[ListItems.ownerId] != userId) return@patch call.respond(HttpStatusCode.Forbidden, ErrorResponse("Das ist ein Wunsch deines Partners"))
                    val text = req.text?.let { clean(it, MAX_TEXT) ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Eintrag")) }
                    val note = req.note?.let { clean(it, MAX_NOTE) ?: if (it.isBlank()) "" else return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Eintrag")) }
                    val photo = req.photoId?.let { parseUuid(it)?.toString() ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Eintrag")) }
                    val itemId = item[ListItems.id].value
                    transaction {
                        ListItems.update({ ListItems.id eq itemId }) {
                            if (text != null) it[ListItems.text] = text
                            if (note != null) it[ListItems.note] = note.ifEmpty { null }
                            if (photo != null) it[photoId] = photo
                            if (req.clearPhoto) it[photoId] = null
                            when (req.done) {
                                true -> if (item[ListItems.doneAt] == null) { it[doneAt] = Instant.now(); it[doneBy] = userId }
                                false -> { it[doneAt] = null; it[doneBy] = null }
                                null -> {}
                            }
                            it[updatedAt] = Instant.now()
                        }
                    }
                    if (req.done == true && item[ListItems.doneAt] == null) findPartner(userId)?.let { recordEvent(it.coupleId, userId, "list_item_done", "kind" to kind) }
                    touch(list[SharedLists.id].value); notifyPartner(access.partnerId, list[SharedLists.id].value)
                    call.respond(transaction { listItemDto(ListItems.select { ListItems.id eq itemId }.single(), kind, userId) })
                }

                delete {
                    val userId = call.currentUserId()
                    val (access, list, item) = call.resolve(userId) ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Eintrag nicht gefunden"))
                    val kind = list[SharedLists.kind]
                    if (kind == "wish" && item[ListItems.ownerId] != userId) return@delete call.respond(HttpStatusCode.Forbidden, ErrorResponse("Das ist ein Wunsch deines Partners"))
                    val itemId = item[ListItems.id].value
                    transaction { ListItems.deleteWhere { it.run { ListItems.id eq itemId } } }
                    touch(list[SharedLists.id].value); notifyPartner(access.partnerId, list[SharedLists.id].value)
                    call.respond(HttpStatusCode.OK, mapOf("status" to "ok"))
                }

                put("/reserve") {
                    val userId = call.currentUserId()
                    val (_, list, item) = call.resolve(userId) ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Eintrag nicht gefunden"))
                    if (list[SharedLists.kind] != "wish" || item[ListItems.ownerId] == userId)
                        return@put call.respond(HttpStatusCode.Forbidden, ErrorResponse("Das kannst du nicht reservieren"))
                    val want = call.receive<ReserveRequest>().reserved
                    val current = item[ListItems.reservedBy]
                    if (want && current != null && current != userId) return@put call.respond(HttpStatusCode.Conflict, ErrorResponse("Schon reserviert"))
                    val itemId = item[ListItems.id].value
                    transaction { ListItems.update({ ListItems.id eq itemId }) { it[reservedBy] = if (want) userId else null } }
                    // Bewusst keine Live-Meldung an die wünschende Person: Sie soll von der Reservierung nichts merken
                    call.respond(transaction { listItemDto(ListItems.select { ListItems.id eq itemId }.single(), "wish", userId) })
                }
            }
        }
    }
}
