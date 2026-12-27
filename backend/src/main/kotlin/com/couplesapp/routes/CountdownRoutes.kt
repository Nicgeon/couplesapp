package com.couplesapp.routes

import com.couplesapp.models.Adventures
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Dreams
import com.couplesapp.models.Couples
import com.couplesapp.models.ErrorResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.CountdownSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.webSocket
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

private const val MAX_CUSTOM = 30
private const val MAX_TITLE = 60
private const val KIND_CUSTOM = "custom"
private const val KIND_ANNIVERSARY = "anniversary"
private val ICONS = setOf("heart", "ring", "plane", "gift", "cake", "home", "ticket", "star")
private val MIN_DATE: LocalDate = LocalDate.of(1900, 1, 1)
private val MAX_DATE: LocalDate = LocalDate.of(2100, 12, 31)
private val writeLimiter = RateLimiter(120, Duration.ofHours(1))
private val anniversaryLock = Any()
private const val CHANGED = """{"type":"countdowns_changed"}"""

/**
 * Ein Countdown für die App. [title] ist beim Jahrestag leer (die App schreibt „Jahrestag“ in ihrer Sprache). [nextDate] ist der nächste Termin,
 * [daysLeft] die Tage bis dahin nach der Tagesgrenze des Servers (die App rechnet für die Anzeige selbst aus [nextDate]). [years] zählt, wie oft sich der
 * Termin dann gejährt hat (nur bei jährlichen). [past] ist nur bei einmaligen Terminen wahr, die schon vorbei sind. [by] ist „me“, „partner“ oder null (Jahrestag).
 * [createdAt] (ISO-Zeitpunkt) dient der App für den Fortschrittsbalken bei einmaligen Terminen: Wartezeit seit dem Anlegen.
 */
@Serializable data class CountdownDto(
    val id: String, val kind: String, val title: String, val date: String, val nextDate: String, val daysLeft: Int,
    val linkKind: String? = null, val linkId: String? = null,
    val yearly: Boolean, val icon: String, val remind: List<Int>, val years: Int, val past: Boolean, val by: String?, val createdAt: String
)
@Serializable data class CountdownsResponse(val countdowns: List<CountdownDto>, val today: String)
@Serializable data class CreateCountdownRequest(val title: String, val date: String, val icon: String = "heart", val yearly: Boolean = false, val remind: List<Int> = listOf(7))
@Serializable data class PatchCountdownRequest(val title: String? = null, val date: String? = null, val icon: String? = null, val yearly: Boolean? = null, val remind: List<Int>? = null)

private class CountdownAccess(val coupleId: UUID, val partnerId: UUID)

private fun countdownAccessOf(userId: UUID): CountdownAccess? = findPartner(userId)?.let { CountdownAccess(it.coupleId, it.partnerId) }

private fun parseUuid(s: String?) = runCatching { UUID.fromString(s) }.getOrNull()

private fun cleanText(s: String?, max: Int): String? = s?.trim()?.takeIf { it.isNotEmpty() && it.length <= max }

private fun parseDate(s: String?): LocalDate? =
    try { LocalDate.parse(s?.trim().orEmpty()).takeIf { it in MIN_DATE..MAX_DATE } } catch (e: DateTimeException) { null }

private fun rowOf(id: UUID, couple: UUID): ResultRow? =
    transaction { Countdowns.select { (Countdowns.id eq id) and (Countdowns.coupleId eq couple) }.singleOrNull() }

private suspend fun notifyPartner(partnerId: UUID) = CountdownSocketRegistry.sendToUser(partnerId, CHANGED)

private fun isYearly(r: ResultRow) = r[Countdowns.kind] == KIND_ANNIVERSARY || r[Countdowns.yearly]

internal fun countdownDto(r: ResultRow, viewer: UUID, today: LocalDate): CountdownDto {
    val date = r[Countdowns.eventDate]
    val yearly = isYearly(r)
    val next = CountdownMath.nextOccurrence(date, yearly, today)
    val creator = r[Countdowns.createdBy]
    return CountdownDto(
        id = r[Countdowns.id].value.toString(), kind = r[Countdowns.kind], title = r[Countdowns.title], date = date.toString(), nextDate = next.toString(),
        daysLeft = CountdownMath.daysLeft(next, today), yearly = yearly, icon = r[Countdowns.icon], remind = CountdownMath.daysOf(r[Countdowns.remind]),
        years = if (yearly) CountdownMath.years(date, next) else 0, past = !yearly && date < today,
        by = when (creator) { null -> null; viewer -> "me"; else -> "partner" }, createdAt = r[Countdowns.createdAt].toString()
    )
}

/** Bevorstehende zuerst nach Tagen (Jahrestag vor gleichem Tag), dann die vergangenen einmaligen, jüngste zuerst. */
private fun sorted(items: List<CountdownDto>): List<CountdownDto> =
    items.filter { !it.past }.sortedWith(compareBy<CountdownDto> { it.daysLeft }.thenBy { if (it.kind == KIND_ANNIVERSARY) 0 else 1 }.thenBy { it.title.lowercase() }) +
        items.filter { it.past }.sortedByDescending { it.date }

/**
 * Gleicht den Standard-Countdown „Jahrestag“ mit dem Paar-Datum ab: legt ihn an, zieht das Datum nach und entfernt ihn, wenn kein Datum mehr
 * gesetzt ist. Läuft beim Lesen, beim Ändern des Datums und im stündlichen Tick, damit auch Paare mit schon gesetztem Datum ihn bekommen.
 */
fun ensureAnniversary(couple: UUID) {
    synchronized(anniversaryLock) { transaction {
        val date = Couples.select { Couples.id eq couple }.singleOrNull()?.get(Couples.anniversaryDate)
        val rows = Countdowns.select { (Countdowns.coupleId eq couple) and (Countdowns.kind eq KIND_ANNIVERSARY) }.orderBy(Countdowns.createdAt to SortOrder.ASC).toList()
        if (date == null) {
            if (rows.isNotEmpty()) Countdowns.deleteWhere { it.run { (Countdowns.coupleId eq couple) and (Countdowns.kind eq KIND_ANNIVERSARY) } }
        } else if (rows.isEmpty()) {
            Countdowns.insert {
                it[coupleId] = couple; it[kind] = KIND_ANNIVERSARY; it[title] = ""; it[eventDate] = date
                it[icon] = "ring"; it[yearly] = true; it[remind] = CountdownMath.ANNIVERSARY_DEFAULT
            }
        } else {
            val keep = rows.first()[Countdowns.id].value
            rows.drop(1).forEach { dup -> val dupId = dup[Countdowns.id].value; Countdowns.deleteWhere { it.run { Countdowns.id eq dupId } } }
            if (rows.first()[Countdowns.eventDate] != date) {
                Countdowns.update({ Countdowns.id eq keep }) { it[eventDate] = date; it[notifiedKey] = null; it[updatedAt] = Instant.now() }
            }
        }
        Unit
    } }
}

/** Löscht alle Countdowns eines Paars (Konto- und Paarlöschung). */
fun deleteCountdownData(couple: UUID) {
    transaction { Countdowns.deleteWhere { it.run { Countdowns.coupleId eq couple } } }
}

/** Live-Meldung an den Partner, dass sich Countdowns geändert haben (zum Beispiel nach einer Änderung des Paar-Datums). */
suspend fun notifyCountdownsChanged(partnerId: UUID) = notifyPartner(partnerId)

fun Route.countdownRoutes() {
    webSocket("/ws/countdowns") {
        val userId = call.currentUserId()
        CountdownSocketRegistry.register(userId, this, call.currentSessionId())
        try { for (frame in incoming) { /* vom Client erwarten wir nichts */ } } catch (e: kotlinx.coroutines.channels.ClosedReceiveChannelException) { } catch (e: java.io.IOException) { } finally { CountdownSocketRegistry.unregister(userId, this) }
    }

    route("/countdowns") {
        get {
            val userId = call.currentUserId()
            val access = countdownAccessOf(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Countdowns"))
            ensureAnniversary(access.coupleId)
            val today = streakToday()
            val items = transaction {
                val rows = Countdowns.select { Countdowns.coupleId eq access.coupleId }.toList()
                // Rückwärts: welcher Countdown gehört zu einem Abenteuer oder Traum? (Nur Arten und IDs, keine Inhalte.)
                val advLink = Adventures.select { Adventures.coupleId eq access.coupleId }
                    .mapNotNull { r -> r[Adventures.countdownId]?.let { it to r[Adventures.id].value.toString() } }.toMap()
                val dreamLink = Dreams.select { Dreams.coupleId eq access.coupleId }
                    .mapNotNull { r -> r[Dreams.countdownId]?.let { it to r[Dreams.id].value.toString() } }.toMap()
                rows.map { r ->
                    val dto = countdownDto(r, userId, today)
                    val cid = r[Countdowns.id].value
                    when {
                        advLink[cid] != null -> dto.copy(linkKind = "adventure", linkId = advLink[cid])
                        dreamLink[cid] != null -> dto.copy(linkKind = "dream", linkId = dreamLink[cid])
                        else -> dto
                    }
                }
            }
            call.respond(CountdownsResponse(sorted(items), today.toString()))
        }

        post {
            val userId = call.currentUserId()
            val access = countdownAccessOf(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Countdowns"))
            writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val req = call.receive<CreateCountdownRequest>()
            val title = cleanText(req.title, MAX_TITLE)
            if (title == null || req.icon !in ICONS) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Countdown"))
            val date = parseDate(req.date) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiges Datum"))
            val mask = CountdownMath.maskOf(req.remind) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Erinnerung"))
            if (transaction { Countdowns.select { (Countdowns.coupleId eq access.coupleId) and (Countdowns.kind eq KIND_CUSTOM) }.count() } >= MAX_CUSTOM)
                return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ihr habt schon $MAX_CUSTOM Countdowns. Löscht zuerst einen."))
            val id = transaction {
                Countdowns.insert {
                    it[coupleId] = access.coupleId; it[kind] = KIND_CUSTOM; it[Countdowns.title] = title; it[eventDate] = date
                    it[icon] = req.icon; it[yearly] = req.yearly; it[remind] = mask; it[createdBy] = userId
                }[Countdowns.id].value
            }
            recordEvent(access.coupleId, userId, "countdown_created")
            notifyPartner(access.partnerId)
            val row = rowOf(id, access.coupleId)!!
            call.respond(HttpStatusCode.Created, countdownDto(row, userId, streakToday()))
        }

        route("/{id}") {
            patch {
                val userId = call.currentUserId()
                val access = countdownAccessOf(userId) ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                val id = parseUuid(call.parameters["id"]) ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                val row = rowOf(id, access.coupleId) ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                writeLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@patch }
                val req = call.receive<PatchCountdownRequest>()
                // Der Jahrestag gehört zum Paar-Datum: Nur die Erinnerungen lassen sich hier ändern
                if (row[Countdowns.kind] == KIND_ANNIVERSARY && (req.title != null || req.date != null || req.icon != null || req.yearly != null))
                    return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Der Jahrestag lässt sich hier nicht ändern. Lege das Datum unter Konto > Paar fest."))
                val newTitle = req.title?.let { cleanText(it, MAX_TITLE) ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Countdown")) }
                val newDate = req.date?.let { parseDate(it) ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiges Datum")) }
                val newIcon = req.icon?.also { if (it !in ICONS) return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Countdown")) }
                val newMask = req.remind?.let { CountdownMath.maskOf(it) ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Erinnerung")) }
                transaction {
                    Countdowns.update({ Countdowns.id eq id }) {
                        if (newTitle != null) it[Countdowns.title] = newTitle
                        if (newDate != null) it[eventDate] = newDate
                        if (newIcon != null) it[Countdowns.icon] = newIcon
                        req.yearly?.let { y -> it[yearly] = y }
                        if (newMask != null) it[remind] = newMask
                        // Nach einer neuen Vorlaufzeit oder einem neuen Datum darf die nächste Meldung wieder kommen
                        if (newDate != null || newMask != null) it[notifiedKey] = null
                        it[updatedAt] = Instant.now()
                    }
                }
                notifyPartner(access.partnerId)
                call.respond(countdownDto(rowOf(id, access.coupleId)!!, userId, streakToday()))
            }

            delete {
                val userId = call.currentUserId()
                val access = countdownAccessOf(userId) ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                val id = parseUuid(call.parameters["id"]) ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                val row = rowOf(id, access.coupleId) ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("Countdown nicht gefunden"))
                if (row[Countdowns.kind] == KIND_ANNIVERSARY) return@delete call.respond(HttpStatusCode.BadRequest, ErrorResponse("Der Jahrestag lässt sich nicht löschen."))
                val owner = access.coupleId
                transaction { Countdowns.deleteWhere { it.run { (Countdowns.id eq id) and (Countdowns.coupleId eq owner) } } }
                notifyPartner(access.partnerId)
                call.respond(HttpStatusCode.OK, mapOf("status" to "ok"))
            }
        }
    }
}

/**
 * Läuft stündlich (ab 9 Uhr der Tagesgrenze): schickt beiden Personen die fällige Meldung („noch 30/7/1 Tage“ je nach Wahl, am Tag selbst immer).
 * Die Nutzlast enthält nie den Namen: nur `action` (d0, d1, d7, d30) und beim Jahrestag `kind` und `years`. Jede Meldung kommt je Termin und Datum genau einmal.
 * [now] ist nur für Tests austauschbar.
 */
fun countdownTickAll(now: java.time.ZonedDateTime = java.time.ZonedDateTime.now(java.time.ZoneId.of(System.getenv("STREAK_ZONE") ?: "Europe/Berlin"))) {
    if (now.hour < 9) return
    val today = now.toLocalDate()
    val couples = transaction {
        Couples.select { Couples.dissolvedAt.isNull() }.map { Triple(it[Couples.id].value, it[Couples.userAId].value, it[Couples.userBId].value) }
    }
    couples.forEach { (couple, a, b) ->
        runCatching {
            ensureAnniversary(couple)
            val rows = transaction { Countdowns.select { Countdowns.coupleId eq couple }.toList() }
            rows.forEach rowLoop@{ r ->
                val date = r[Countdowns.eventDate]
                val next = CountdownMath.nextOccurrence(date, isYearly(r), today)
                val action = CountdownMath.dueAction(CountdownMath.daysLeft(next, today), r[Countdowns.remind]) ?: return@rowLoop
                val key = "$next/$action"
                val rowId = r[Countdowns.id].value
                val claimed = transaction {
                    Countdowns.update({ (Countdowns.id eq rowId) and (Countdowns.notifiedKey.isNull() or (Countdowns.notifiedKey neq key)) }) { it[notifiedKey] = key } > 0
                }
                if (!claimed) return@rowLoop
                val kind = r[Countdowns.kind]
                val extra: Array<Pair<String, String>> =
                    if (kind == KIND_ANNIVERSARY) arrayOf("kind" to "anniversary", "years" to CountdownMath.years(date, next).toString()) else emptyArray()
                listOf(a, b).forEach { PushDispatcher.notify(it, "countdown", "action" to action, *extra) }
                if (action == "d0") recordEvent(couple, null, "countdown_reached", "kind" to kind)
            }
        }
    }
}
