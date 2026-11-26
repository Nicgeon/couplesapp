package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.models.PetHistoryItem
import com.couplesapp.models.PetHistoryResponse
import com.couplesapp.models.PetEvent
import com.couplesapp.models.PetResponse
import com.couplesapp.models.Pets
import com.couplesapp.models.UpdatePetNameRequest
import com.couplesapp.models.UpdatePetSpeciesRequest
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.currentUserId
import com.couplesapp.ws.PetSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.pipeline.PipelineContext
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

private const val MAX_STAT = 100
/** Werte, mit denen ein zurückgekehrtes Tier wieder da ist: nicht voll, aber zufrieden genug. */
private const val RETURN_STAT = 50

private val VALID_SPECIES = setOf("cat", "dog")

internal data class PetState(
    val name: String,
    val species: String,
    val hunger: Int,
    val happiness: Int,
    val lastFedAt: Instant?,
    val lastPlayedAt: Instant?,
    val lastPetAt: Instant?,
    val activity: String?,
    val activityBy: UUID?,
    val activityEndsAt: Instant?,
    val busyUntil: Instant?,
    val lastCareAt: Instant?,
    val awaySince: Instant?,
    val growth: Int = 0,
    val adoptedAt: Instant? = null
)

private fun ResultRow.toPetState() = PetState(
    name = this[Pets.name],
    species = this[Pets.species],
    hunger = this[Pets.hunger],
    happiness = this[Pets.happiness],
    lastFedAt = this[Pets.lastFedAt],
    lastPlayedAt = this[Pets.lastPlayedAt],
    lastPetAt = this[Pets.lastPetAt],
    activity = this[Pets.activity],
    activityBy = this[Pets.activityBy],
    activityEndsAt = this[Pets.activityEndsAt],
    busyUntil = this[Pets.busyUntil],
    lastCareAt = this[Pets.lastCareAt],
    awaySince = this[Pets.awaySince],
    growth = this[Pets.growth],
    adoptedAt = this[Pets.adoptedAt]
)

private fun PetState.lastAt(action: PetAction): Instant? = when (action) {
    PetAction.FEED -> lastFedAt
    PetAction.PLAY -> lastPlayedAt
    PetAction.PAT -> lastPetAt
}

internal fun PetState.status(now: Instant): PetStatus = petStatus(lastCareAt ?: now, awaySince, now)

/** Antwort aus Sicht von [viewerId]: "me"/"partner" bei der laufenden Aktion. */
internal fun PetState.toResponse(viewerId: UUID, now: Instant = Instant.now()): PetResponse {
    fun cooldownEndOrNull(action: PetAction): String? {
        val availableAt = lastAt(action)?.plus(action.cooldown) ?: return null
        return if (availableAt.isAfter(now)) availableAt.toString() else null
    }
    val running = activityEndsAt?.isAfter(now) == true
    val busy = busyUntil?.isAfter(now) == true
    return PetResponse(
        name = name,
        species = species,
        hunger = hunger,
        happiness = happiness,
        canFeedAgainAt = cooldownEndOrNull(PetAction.FEED),
        canPlayAgainAt = cooldownEndOrNull(PetAction.PLAY),
        canPetAgainAt = cooldownEndOrNull(PetAction.PAT),
        activity = if (running) activity else null,
        activityBy = if (running) (if (activityBy == viewerId) "me" else "partner") else null,
        activityEndsAt = if (running) activityEndsAt.toString() else null,
        busyUntil = if (busy) busyUntil.toString() else null,
        status = status(now).name,
        awaySince = awaySince?.toString(),
        lastCareAt = lastCareAt?.toString(),
        phase = growthOf(growth, adoptedAt).first,
        ageDays = growthOf(growth, adoptedAt).second
    )
}

/** Geht die cause-Kette hoch und prüft auf Postgres' "unique_violation" (SQLState 23505). */
private fun isUniqueViolation(e: Throwable): Boolean {
    var cause: Throwable? = e
    while (cause != null) {
        if (cause is java.sql.SQLException && cause.sqlState == "23505") return true
        cause = cause.cause
    }
    return false
}

/** Legt das Haustier fürs Paar bei Bedarf an ("Adoptieren" passiert implizit beim ersten Aufruf). */
internal fun getOrCreatePet(coupleId: UUID): PetState = transaction {
    Pets.select { Pets.coupleId eq coupleId }.singleOrNull()?.let { return@transaction it.toPetState() }

    try {
        Pets.insert {
            it[Pets.coupleId] = coupleId
            it[lastCareAt] = Instant.now()
            it[adoptedAt] = Instant.now()
            it[growthDay] = streakToday().minusDays(1)
        }
    } catch (e: ExposedSQLException) {
        if (!isUniqueViolation(e)) throw e
        // Ein paralleler Request hat es gerade eben angelegt - einfach neu lesen.
    }
    Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
}

private fun membersOf(coupleId: UUID): List<UUID> = transaction {
    Couples.select { Couples.id eq coupleId }.singleOrNull()?.let { listOf(it[Couples.userAId].value, it[Couples.userBId].value) } ?: emptyList()
}

/**
 * Prüft, ob das Tier inzwischen hungrig, traurig oder weggelaufen ist, und meldet jede Stufe genau einmal an beide.
 * Läuft stündlich für alle Tiere und zusätzlich beim Abrufen. Zeitlogik gehört auf den Server (eine Wahrheit).
 */
fun petTick(coupleId: UUID, now: Instant = Instant.now()) {
    runCatching { growPet(coupleId) }
    val notice = transaction {
        val row = Pets.select { Pets.coupleId eq coupleId }.forUpdate().singleOrNull() ?: return@transaction null
        val last = row[Pets.lastCareAt]
        if (last == null) {
            Pets.update({ Pets.coupleId eq coupleId }) { it[lastCareAt] = now }
            return@transaction null
        }
        val status = petStatus(last, row[Pets.awaySince], now)
        if (status.level <= row[Pets.warnedStage]) return@transaction null
        Pets.update({ Pets.coupleId eq coupleId }) {
            it[warnedStage] = status.level
            if (status == PetStatus.AWAY) {
                it[awaySince] = now
                it[activity] = null
                it[activityEndsAt] = null
                it[busyUntil] = null
            }
        }
        status
    } ?: return
    val members = membersOf(coupleId)
    when (notice) {
        PetStatus.HUNGRY -> members.forEach { PushDispatcher.notify(it, "pet_state", "action" to "hungry") }
        PetStatus.SAD -> members.forEach { PushDispatcher.notify(it, "pet_state", "action" to "sad") }
        PetStatus.AWAY -> {
            recordEvent(coupleId, null, "pet_away")
            members.forEach { PushDispatcher.notify(it, "pet_state", "action" to "left") }
        }
        PetStatus.OK -> Unit
    }
}

private sealed interface LureOutcome {
    data object NotAway : LureOutcome
    data object NoPlant : LureOutcome
    data class Done(val state: PetState, val brokenStage: Int) : LureOutcome
}

/**
 * Das Tier kommt zurück, wenn die Pflanze eine Stufe hergibt: Die oberste Stufe wird abgebrochen, der Streak fällt auf
 * den letzten Tag der Stufe darunter (Bestwert bleibt) und wächst danach normal weiter.
 */
private fun lureBack(coupleId: UUID, now: Instant): LureOutcome = transaction {
    val row = Pets.select { Pets.coupleId eq coupleId }.forUpdate().single()
    if (row[Pets.awaySince] == null) return@transaction LureOutcome.NotAway

    val today = streakToday()
    val joint = membersOf(coupleId)
        .map { id -> DailyActivities.select { DailyActivities.userId eq id }.map { it[DailyActivities.day] }.toSet() }
        .reduceOrNull { a, b -> a.intersect(b) } ?: emptySet()
    val raw = computeStreak(joint, today)
    val spent = row[Pets.streakSpent]
    val effective = effectiveStreak(raw, spent, row[Pets.streakSpentDay])
    val stage = plantStage(effective.current)
    if (stage < 1) return@transaction LureOutcome.NoPlant

    val newCurrent = plantStageStart(stage) - 1
    // Frühere Abzüge zählen nur weiter, wenn sie in dieser Serie wirkten (sonst war die Serie schon neu)
    val activeSpent = raw.current - effective.current
    Pets.update({ Pets.coupleId eq coupleId }) {
        it[streakSpent] = activeSpent + (effective.current - newCurrent)
        it[streakSpentDay] = today
        it[awaySince] = null
        it[warnedStage] = 0
        it[lastCareAt] = now
        it[hunger] = maxOf(row[Pets.hunger], RETURN_STAT)
        it[happiness] = maxOf(row[Pets.happiness], RETURN_STAT)
    }
    LureOutcome.Done(Pets.select { Pets.coupleId eq coupleId }.single().toPetState(), stage)
}

/** Bisheriger Abzug fürs Locken (Tage, Tag) oder null, wenn es noch kein Haustier gibt. */
internal fun petStreakSpend(coupleId: UUID): Pair<Int, java.time.LocalDate?>? = transaction {
    Pets.select { Pets.coupleId eq coupleId }.singleOrNull()?.let { it[Pets.streakSpent] to it[Pets.streakSpentDay] }
}

private sealed interface ActionOutcome {
    data class Done(val state: PetState) : ActionOutcome
    data class Denied(val denial: PetDenial) : ActionOutcome
}

private fun applyAction(coupleId: UUID, userId: UUID, action: PetAction, now: Instant): ActionOutcome = transaction {
    val row = Pets.select { Pets.coupleId eq coupleId }.forUpdate().single()
    val state = row.toPetState()
    denialFor(action, state.status(now), state.busyUntil, state.lastAt(action), now)?.let { return@transaction ActionOutcome.Denied(it) }
    val endsAt = now.plus(action.duration)
    Pets.update({ Pets.coupleId eq coupleId }) {
        it[hunger] = (state.hunger + action.amountHunger).coerceAtMost(MAX_STAT)
        it[happiness] = (state.happiness + action.amountHappiness).coerceAtMost(MAX_STAT)
        when (action) {
            PetAction.FEED -> it[lastFedAt] = now
            PetAction.PLAY -> it[lastPlayedAt] = now
            PetAction.PAT -> it[lastPetAt] = now
        }
        it[activity] = action.wire
        it[activityBy] = userId
        it[activityEndsAt] = endsAt
        it[busyUntil] = endsAt.plus(PET_SETTLE)
        it[lastCareAt] = now
        it[warnedStage] = 0
    }
    countCare(coupleId)
    ActionOutcome.Done(Pets.select { Pets.coupleId eq coupleId }.single().toPetState())
}

private suspend fun ApplicationCall.respondDenied(denial: PetDenial, action: PetAction) {
    when (denial) {
        PetDenial.Away -> respond(HttpStatusCode.Conflict, ErrorResponse("Dein Haustier ist weggelaufen. Lockt es mit einem Stück eurer Pflanze zurück.", code = "PET_AWAY"))
        is PetDenial.Busy -> respond(HttpStatusCode.Conflict, ErrorResponse("Das Haustier ist gerade beschäftigt", code = "PET_BUSY", retryAt = denial.until.toString()))
        is PetDenial.Cooldown -> respond(
            HttpStatusCode.TooManyRequests,
            ErrorResponse(
                when (action) {
                    PetAction.FEED -> "Noch nicht wieder hungrig - später nochmal versuchen"
                    PetAction.PLAY -> "Noch nicht wieder spiellustig - später nochmal versuchen"
                    PetAction.PAT -> "Noch nicht wieder kuschelbedürftig - später nochmal versuchen"
                },
                code = "PET_COOLDOWN", retryAt = denial.until.toString()
            )
        )
    }
}

private suspend fun PipelineContext<Unit, ApplicationCall>.handleAction(action: PetAction) {
    val userId = call.currentUserId()
    val partnerInfo = findPartner(userId)
        ?: run {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
            return
        }
    val coupleId = partnerInfo.coupleId
    getOrCreatePet(coupleId)
    petTick(coupleId)

    val now = Instant.now()
    when (val outcome = applyAction(coupleId, userId, action, now)) {
        is ActionOutcome.Denied -> call.respondDenied(outcome.denial, action)
        is ActionOutcome.Done -> {
            recordEvent(coupleId, userId, action.eventKind)
            if (action == PetAction.PAT) recordActivity(userId)
            PointsEngine.awardPet(coupleId, userId)
            val partnerResponse = outcome.state.toResponse(partnerInfo.partnerId, now)
            PushDispatcher.notify(partnerInfo.partnerId, "partner_pet", "action" to action.name.lowercase(), from = userId)
            PetSocketRegistry.sendToUser(partnerInfo.partnerId, Json.encodeToString(PetEvent.serializer(), PetEvent(action.wire, partnerResponse)))
            call.respond(outcome.state.toResponse(userId, now))
        }
    }
}

private fun historyBy(userId: UUID?, viewerId: UUID): String = when (userId) {
    null -> "system"
    viewerId -> "me"
    else -> "partner"
}

fun Route.petRoutes() {
    route("/pet") {

        get {
            val userId = call.currentUserId()
            val coupleId = findPartner(userId)?.coupleId
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@get
                }
            getOrCreatePet(coupleId)
            petTick(coupleId)
            call.respond(getOrCreatePet(coupleId).toResponse(userId))
        }

        get("/history") {
            val userId = call.currentUserId()
            val coupleId = findPartner(userId)?.coupleId
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@get
                }
            val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 20).coerceIn(1, 50)
            val items = transaction {
                Events.select { (Events.coupleId eq coupleId) and (Events.kind like "pet\\_%") }
                    .orderBy(Events.createdAt, SortOrder.DESC)
                    .limit(limit)
                    .map { PetHistoryItem(it[Events.kind], historyBy(it[Events.userId], userId), it[Events.createdAt].toString()) }
            }
            call.respond(PetHistoryResponse(items))
        }

        // Weggelaufenes Tier mit einem Stück der Pflanze zurücklocken: die oberste Stufe der Pflanze wird abgebrochen
        post("/lure") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@post
                }
            val coupleId = partnerInfo.coupleId
            getOrCreatePet(coupleId)
            petTick(coupleId)
            val now = Instant.now()
            when (val outcome = lureBack(coupleId, now)) {
                is LureOutcome.NotAway -> call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Haustier ist gar nicht weg", code = "PET_NOT_AWAY"))
                is LureOutcome.NoPlant -> call.respond(HttpStatusCode.Conflict, ErrorResponse("Eure Pflanze ist noch leer. Es gibt nichts zum Locken.", code = "PLANT_EMPTY"))
                is LureOutcome.Done -> {
                    recordEvent(coupleId, userId, "pet_lure", "stage" to outcome.brokenStage.toString())
                    recordEvent(coupleId, null, "pet_returned")
                    PushDispatcher.notify(partnerInfo.partnerId, "pet_state", "action" to "returned")
                    PetSocketRegistry.sendToUser(partnerInfo.partnerId, Json.encodeToString(PetEvent.serializer(), PetEvent("RETURN", outcome.state.toResponse(partnerInfo.partnerId, now))))
                    call.respond(outcome.state.toResponse(userId, now))
                }
            }
        }

        post("/feed") { handleAction(PetAction.FEED) }
        post("/play") { handleAction(PetAction.PLAY) }
        post("/pat") { handleAction(PetAction.PAT) }

        patch("/name") {
            val userId = call.currentUserId()
            val coupleId = findPartner(userId)?.coupleId
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@patch
                }
            val request = call.receive<UpdatePetNameRequest>()
            val trimmedName = request.name.trim()
            if (trimmedName.isEmpty() || trimmedName.length > 50) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Name muss zwischen 1 und 50 Zeichen lang sein"))
                return@patch
            }

            getOrCreatePet(coupleId)
            val updated = transaction {
                Pets.update({ Pets.coupleId eq coupleId }) { it[name] = trimmedName }
                Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
            }
            call.respond(updated.toResponse(userId))
        }

        patch("/species") {
            val userId = call.currentUserId()
            val coupleId = findPartner(userId)?.coupleId
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@patch
                }
            val request = call.receive<UpdatePetSpeciesRequest>()
            if (request.species !in VALID_SPECIES) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Tierart"))
                return@patch
            }

            getOrCreatePet(coupleId)
            val updated = transaction {
                Pets.update({ Pets.coupleId eq coupleId }) { it[species] = request.species }
                Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
            }
            call.respond(updated.toResponse(userId))
        }
    }
}
