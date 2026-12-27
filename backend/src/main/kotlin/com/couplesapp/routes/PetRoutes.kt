package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Events
import com.couplesapp.models.PetHistoryItem
import com.couplesapp.models.PetHistoryResponse
import com.couplesapp.models.PetEvent
import com.couplesapp.models.PetResponse
import com.couplesapp.models.PetsResponse
import com.couplesapp.models.OtherPetEvent
import com.couplesapp.models.AdoptPetRequest
import com.couplesapp.models.Pets
import com.couplesapp.models.UpdatePetNameRequest
import com.couplesapp.models.UpdatePetSpeciesRequest
import com.couplesapp.push.PushDispatcher
import org.jetbrains.exposed.sql.or
import com.couplesapp.security.respondRateLimited
import com.couplesapp.security.RateLimiter
import com.couplesapp.models.PointEntries
import com.couplesapp.security.currentUserId
import com.couplesapp.ws.PetSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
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
    val id: UUID,
    val ord: Int,
    val coat: String,
    val outfit: String,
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
) {
    val first: Boolean get() = ord == 0
}

/** Fell und Outfit: beim ersten Tier aus dem Look des Paars, bei den weiteren aus ihrer eigenen Zeile. Innerhalb einer Transaktion aufrufen. */
private fun ResultRow.toPetState(): PetState {
    val look = if (this[Pets.ord] == 0) lookIn(this[Pets.coupleId].value) else emptyMap()
    fun wears(slot: String, own: String?) = (if (this[Pets.ord] == 0) look[slot] else own) ?: ShopCatalog.slot(slot)?.default.orEmpty()
    return toPetState(wears("coat", this[Pets.coat]), wears("outfit", this[Pets.outfit]))
}

private fun ResultRow.toPetState(coat: String, outfit: String) = PetState(
    id = this[Pets.id].value,
    ord = this[Pets.ord],
    coat = coat,
    outfit = outfit,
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
        ageDays = growthOf(growth, adoptedAt).second,
        id = id.toString(),
        first = first,
        coat = coat,
        outfit = outfit
    )
}

/** Die Tiere eines Paars, das erste zuerst. */
internal fun petsOf(coupleId: UUID): List<PetState> = transaction {
    Pets.select { Pets.coupleId eq coupleId }.orderBy(Pets.ord, SortOrder.ASC).map { it.toPetState() }
}

private fun petById(petId: UUID): PetState = transaction { Pets.select { Pets.id eq petId }.single().toPetState() }

/** Die Kennung des ersten Tiers (null, solange keins da ist): An seiner Zeile hängt, was dem Paar gehört, etwa der Streak-Abzug. */
internal fun firstPetId(coupleId: UUID): UUID? = transaction {
    Pets.select { (Pets.coupleId eq coupleId) and (Pets.ord eq 0) }.singleOrNull()?.get(Pets.id)?.value
}

/** Neue Zeile für ein Tier, das heute einzieht (in der Transaktion des Aufrufers, der vorher das Paar gesperrt hat). */
private fun insertPet(coupleId: UUID, ord: Int, species: String? = null, name: String? = null): UUID = Pets.insert {
    it[Pets.coupleId] = coupleId
    it[Pets.ord] = ord
    if (species != null) it[Pets.species] = species
    if (name != null) it[Pets.name] = name
    it[lastCareAt] = Instant.now()
    it[adoptedAt] = Instant.now()
    it[growthDay] = streakToday().minusDays(1)
}[Pets.id].value

/** Das erste Haustier fürs Paar, bei Bedarf neu ("Adoptieren" passiert implizit beim ersten Aufruf). Die Sperre auf dem Paar verhindert, dass zwei Handys gleichzeitig zwei anlegen. */
internal fun getOrCreatePet(coupleId: UUID): PetState = transaction {
    fun first() = Pets.select { (Pets.coupleId eq coupleId) and (Pets.ord eq 0) }.singleOrNull()?.toPetState()
    first() ?: run {
        lockCouple(coupleId)
        first() ?: petById(insertPet(coupleId, 0))
    }
}

/**
 * Früher gab es genau ein Tier je Paar, gesichert durch einen eindeutigen Index. Exposed ergänzt nur und entfernt nichts, deshalb fällt er hier (beim Start,
 * danach ändert es nichts mehr). Scheitert das, startet der Server trotzdem, nur ein weiteres Tier könnte dann nicht einziehen.
 */
fun dropSinglePetConstraint() {
    runCatching { transaction { exec("ALTER TABLE pets DROP CONSTRAINT IF EXISTS pets_couple_id_unique") } }
        .onFailure { org.slf4j.LoggerFactory.getLogger("Pets").error("Der alte Index auf pets.couple_id ließ sich nicht entfernen, weitere Haustiere sind so nicht möglich", it) }
}

/** Zusatz für Ereignisse und Meldungen: welches Tier. Beim ersten nichts, so bleiben alte Einträge und Apps richtig. */
private fun petRef(state: PetState): Array<Pair<String, String>> = if (state.first) emptyArray() else arrayOf("pet" to state.id.toString())

/** Zu welchem Tier ein Eintrag im Protokoll gehört (null = zum ersten). */
internal fun petOfEvent(dataJson: String?): String? = dataJson?.let { Regex("\"pet\"\\s*:\\s*\"([0-9a-f-]{36})\"").find(it)?.groupValues?.get(1) }

private suspend fun sendPet(userId: UUID, action: String, state: PetState, now: Instant) {
    val response = state.toResponse(userId, now)
    PetSocketRegistry.sendToUser(
        userId,
        if (state.first) Json.encodeToString(PetEvent.serializer(), PetEvent(action, response))
        else Json.encodeToString(OtherPetEvent.serializer(), OtherPetEvent(action, response))
    )
}

/** Die Liste der Tiere (oder was eines trägt) hat sich geändert: Die andere Person lädt still nach. */
private suspend fun sendPetsChanged(userId: UUID) = PetSocketRegistry.sendToUser(userId, Json.encodeToString(OtherPetEvent.serializer(), OtherPetEvent("PETS")))

private fun membersOf(coupleId: UUID): List<UUID> = transaction {
    Couples.select { Couples.id eq coupleId }.singleOrNull()?.let { listOf(it[Couples.userAId].value, it[Couples.userBId].value) } ?: emptyList()
}

/**
 * Prüft, ob eines der Tiere inzwischen hungrig, traurig oder weggelaufen ist, und meldet jede Stufe genau einmal an beide. Haben mehrere Tiere zugleich eine neue
 * Stufe, kommt trotzdem nur eine Meldung (die dringendste): Mehr Tiere sollen nicht mehr Mahnungen heißen.
 * Läuft stündlich für alle Paare und zusätzlich beim Abrufen. Zeitlogik gehört auf den Server (eine Wahrheit).
 */
fun petTick(coupleId: UUID, now: Instant = Instant.now()) {
    val pets = petsOf(coupleId)
    val grown = pets.filter { runCatching { growPet(coupleId, it.id) }.getOrDefault(false) }
    val noticed = pets.mapNotNull { pet -> tickOne(pet.id, now)?.let { pet to it } }
    noticed.filter { it.second == PetStatus.AWAY }.forEach { (pet, _) -> recordEvent(coupleId, null, "pet_away", *petRef(pet)) }

    val members = membersOf(coupleId)
    if (grown.isNotEmpty()) members.forEach { PushDispatcher.notify(it, "pet_state", "action" to "grew", *petRef(grown.first())) }
    val worst = noticed.maxOfOrNull { it.second.level } ?: return
    val affected = noticed.filter { it.second.level == worst }
    val action = when (affected.first().second) {
        PetStatus.HUNGRY -> "hungry"
        PetStatus.SAD -> "sad"
        PetStatus.AWAY -> "left"
        PetStatus.OK -> return
    }
    val count = if (affected.size > 1) arrayOf("count" to affected.size.toString()) else emptyArray()
    members.forEach { PushDispatcher.notify(it, "pet_state", "action" to action, *petRef(affected.first().first), *count) }
}

/** Ein Tier prüfen; liefert die Stufe, wenn sie neu ist. */
private fun tickOne(petId: UUID, now: Instant): PetStatus? = transaction {
    val row = Pets.select { Pets.id eq petId }.forUpdate().singleOrNull() ?: return@transaction null
    val last = row[Pets.lastCareAt]
    if (last == null) {
        Pets.update({ Pets.id eq petId }) { it[lastCareAt] = now }
        return@transaction null
    }
    val status = petStatus(last, row[Pets.awaySince], now)
    if (status.level <= row[Pets.warnedStage]) return@transaction null
    Pets.update({ Pets.id eq petId }) {
        it[warnedStage] = status.level
        if (status == PetStatus.AWAY) {
            it[awaySince] = now
            it[activity] = null
            it[activityEndsAt] = null
            it[busyUntil] = null
        }
    }
    status
}

private sealed interface LureOutcome {
    data object NotAway : LureOutcome
    data object NoPlant : LureOutcome
    /** [returned]: alle Tiere, die zurückkamen (das gelockte ist dabei). */
    data class Done(val returned: List<PetState>, val brokenStage: Int) : LureOutcome
}

/**
 * Das Tier kommt zurück, wenn die Pflanze eine Stufe hergibt: Die oberste Stufe wird abgebrochen, der Streak fällt auf
 * den letzten Tag der Stufe darunter (Bestwert bleibt) und wächst danach normal weiter. Sind mehrere Tiere weg, kommen mit
 * demselben Stück alle zurück, sonst kostete jedes weitere Tier euch mehr Pflanze. Der Abzug steht immer beim ersten Tier.
 */
private fun lureBack(coupleId: UUID, petId: UUID, now: Instant): LureOutcome = transaction {
    val rows = Pets.select { Pets.coupleId eq coupleId }.orderBy(Pets.ord, SortOrder.ASC).forUpdate().toList()
    val away = rows.filter { it[Pets.awaySince] != null }
    if (away.none { it[Pets.id].value == petId }) return@transaction LureOutcome.NotAway
    val first = rows.first()

    val today = streakToday()
    val joint = membersOf(coupleId)
        .map { id -> DailyActivities.select { DailyActivities.userId eq id }.map { it[DailyActivities.day] }.toSet() }
        .reduceOrNull { a, b -> a.intersect(b) } ?: emptySet()
    val raw = computeStreak(joint, today)
    val effective = effectiveStreak(raw, first[Pets.streakSpent], first[Pets.streakSpentDay])
    val stage = plantStage(effective.current)
    if (stage < 1) return@transaction LureOutcome.NoPlant

    val newCurrent = plantStageStart(stage) - 1
    // Frühere Abzüge zählen nur weiter, wenn sie in dieser Serie wirkten (sonst war die Serie schon neu)
    val activeSpent = raw.current - effective.current
    val firstId = first[Pets.id].value
    Pets.update({ Pets.id eq firstId }) {
        it[streakSpent] = activeSpent + (effective.current - newCurrent)
        it[streakSpentDay] = today
    }
    val returned = away.map { row ->
        val id = row[Pets.id].value
        Pets.update({ Pets.id eq id }) {
            it[awaySince] = null
            it[warnedStage] = 0
            it[lastCareAt] = now
            it[hunger] = maxOf(row[Pets.hunger], RETURN_STAT)
            it[happiness] = maxOf(row[Pets.happiness], RETURN_STAT)
        }
        petById(id)
    }
    LureOutcome.Done(returned, stage)
}

/** Bisheriger Abzug fürs Locken (Tage, Tag) oder null, wenn es noch kein Haustier gibt. */
internal fun petStreakSpend(coupleId: UUID): Pair<Int, java.time.LocalDate?>? = transaction {
    Pets.select { (Pets.coupleId eq coupleId) and (Pets.ord eq 0) }.singleOrNull()?.let { it[Pets.streakSpent] to it[Pets.streakSpentDay] }
}

private sealed interface ActionOutcome {
    data class Done(val state: PetState) : ActionOutcome
    data class Denied(val denial: PetDenial) : ActionOutcome
}

private fun applyAction(petId: UUID, userId: UUID, action: PetAction, now: Instant): ActionOutcome = transaction {
    val row = Pets.select { Pets.id eq petId }.forUpdate().single()
    val state = row.toPetState()
    denialFor(action, state.status(now), state.busyUntil, state.lastAt(action), now)?.let { return@transaction ActionOutcome.Denied(it) }
    val endsAt = now.plus(action.duration)
    Pets.update({ Pets.id eq petId }) {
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
    countCare(petId)
    ActionOutcome.Done(Pets.select { Pets.id eq petId }.single().toPetState())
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

private const val NO_PARTNER = "Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"

private class PetAccess(val userId: UUID, val coupleId: UUID, val partnerId: UUID, val petId: UUID)

/**
 * Wer fragt, und um welches Tier geht es? Ohne `{id}` im Pfad (Wege `/pet/…` für Apps, die nur ein Tier kennen) das erste. Bringt vorher den Zustand aller
 * Tiere auf den Stand der Zeit. null = schon beantwortet; das Tier eines anderen Paars gibt es für den Aufrufer nicht (404).
 */
private suspend fun ApplicationCall.petAccess(): PetAccess? {
    val userId = currentUserId()
    val info = findPartner(userId)
        ?: run { respond(HttpStatusCode.BadRequest, ErrorResponse(NO_PARTNER)); return null }
    val first = getOrCreatePet(info.coupleId)
    petTick(info.coupleId)
    val raw = parameters["id"] ?: return PetAccess(userId, info.coupleId, info.partnerId, first.id)
    val petId = runCatching { UUID.fromString(raw) }.getOrNull()?.takeIf { id -> petsOf(info.coupleId).any { it.id == id } }
        ?: run { respond(HttpStatusCode.NotFound, ErrorResponse("Dieses Haustier gibt es nicht")); return null }
    return PetAccess(userId, info.coupleId, info.partnerId, petId)
}

private suspend fun RoutingContext.handleAction(action: PetAction) {
    val a = call.petAccess() ?: return
    val now = Instant.now()
    when (val outcome = applyAction(a.petId, a.userId, action, now)) {
        is ActionOutcome.Denied -> call.respondDenied(outcome.denial, action)
        is ActionOutcome.Done -> {
            recordEvent(a.coupleId, a.userId, action.eventKind, *petRef(outcome.state))
            if (action == PetAction.PAT) recordActivity(a.userId)
            PushDispatcher.notify(a.partnerId, "partner_pet", "action" to action.name.lowercase(), *petRef(outcome.state), from = a.userId)
            sendPet(a.partnerId, action.wire, outcome.state, now)
            call.respond(outcome.state.toResponse(a.userId, now))
        }
    }
}

private fun historyBy(userId: UUID?, viewerId: UUID): String = when (userId) {
    null -> "system"
    viewerId -> "me"
    else -> "partner"
}

/** Die Wege zu einem Tier: unter `/pet` das erste, unter `/pets/{id}` das genannte. */
private fun Route.onePetRoutes() {
    get("/history") {
        val a = call.petAccess() ?: return@get
        val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 20).coerceIn(1, 50)
        val items = transaction {
            val first = petById(a.petId).first
            Events.select {
                // Einträge des ersten Tiers tragen keine Kennung
                val mine = if (first) Events.dataJson.isNull() or (Events.dataJson notLike "%\"pet\":%") else Events.dataJson like "%${a.petId}%"
                (Events.coupleId eq a.coupleId) and (Events.kind like "pet\\_%") and mine
            }
                .orderBy(Events.createdAt, SortOrder.DESC)
                .limit(limit)
                .map { PetHistoryItem(it[Events.kind], historyBy(it[Events.userId], a.userId), it[Events.createdAt].toString()) }
        }
        call.respond(PetHistoryResponse(items))
    }

    // Weggelaufenes Tier mit einem Stück der Pflanze zurücklocken: die oberste Stufe der Pflanze wird abgebrochen, alle weggelaufenen Tiere kommen zurück
    post("/lure") {
        val a = call.petAccess() ?: return@post
        val now = Instant.now()
        when (val outcome = lureBack(a.coupleId, a.petId, now)) {
            is LureOutcome.NotAway -> call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Haustier ist gar nicht weg", code = "PET_NOT_AWAY"))
            is LureOutcome.NoPlant -> call.respond(HttpStatusCode.Conflict, ErrorResponse("Eure Pflanze ist noch leer. Es gibt nichts zum Locken.", code = "PLANT_EMPTY"))
            is LureOutcome.Done -> {
                val lured = outcome.returned.first { it.id == a.petId }
                recordEvent(a.coupleId, a.userId, "pet_lure", "stage" to outcome.brokenStage.toString(), *petRef(lured))
                outcome.returned.forEach { recordEvent(a.coupleId, null, "pet_returned", *petRef(it)); sendPet(a.partnerId, "RETURN", it, now) }
                val count = if (outcome.returned.size > 1) arrayOf("count" to outcome.returned.size.toString()) else emptyArray()
                PushDispatcher.notify(a.partnerId, "pet_state", "action" to "returned", *petRef(lured), *count)
                call.respond(lured.toResponse(a.userId, now))
            }
        }
    }

    post("/feed") { handleAction(PetAction.FEED) }
    post("/play") { handleAction(PetAction.PLAY) }
    post("/pat") { handleAction(PetAction.PAT) }

    patch("/name") {
        val a = call.petAccess() ?: return@patch
        val trimmedName = call.receive<UpdatePetNameRequest>().name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > PET_NAME_MAX) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Name muss zwischen 1 und 50 Zeichen lang sein"))
            return@patch
        }
        transaction { Pets.update({ Pets.id eq a.petId }) { it[name] = trimmedName } }
        sendPetsChanged(a.partnerId)
        call.respond(petById(a.petId).toResponse(a.userId))
    }

    patch("/species") {
        val a = call.petAccess() ?: return@patch
        val request = call.receive<UpdatePetSpeciesRequest>()
        if (request.species !in VALID_SPECIES) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Tierart"))
            return@patch
        }
        transaction { Pets.update({ Pets.id eq a.petId }) { it[species] = request.species } }
        sendPetsChanged(a.partnerId)
        call.respond(petById(a.petId).toResponse(a.userId))
    }
}

private const val PET_NAME_MAX = 50

private val adoptLimiter = RateLimiter(20, java.time.Duration.ofHours(1))
private val petLookLimiter = RateLimiter(120, java.time.Duration.ofHours(1))

private fun petsResponse(coupleId: UUID, viewerId: UUID): PetsResponse {
    val pets = petsOf(coupleId)
    return PetsResponse(pets.map { it.toResponse(viewerId) }, PointRules.PET, pets.size < PointRules.PETS_MAX)
}

fun Route.petRoutes() {
    route("/pet") {
        get {
            val a = call.petAccess() ?: return@get
            call.respond(petById(a.petId).toResponse(a.userId))
        }
        onePetRoutes()
    }

    route("/pets") {
        get {
            val a = call.petAccess() ?: return@get
            call.respond(petsResponse(a.coupleId, a.userId))
        }

        // Ein weiteres Tier zieht ein: bezahlt aus dem gemeinsamen Sparschwein, es kommt als Baby
        post {
            val a = call.petAccess() ?: return@post
            val request = call.receive<AdoptPetRequest>()
            if (request.species !in VALID_SPECIES) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Tierart"))
            val name = (sanitizeText(request.name, PET_NAME_MAX) as? TextInput.Ok)?.value
                ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Name muss zwischen 1 und 50 Zeichen lang sein"))
            adoptLimiter.hit(a.userId.toString())?.let { return@post call.respondRateLimited(it) }
            val outcome = transaction {
                lockCouple(a.coupleId)
                val ords = Pets.select { Pets.coupleId eq a.coupleId }.map { it[Pets.ord] }
                if (ords.size >= PointRules.PETS_MAX) return@transaction "full"
                if (balanceIn(a.coupleId) < PointRules.PET) return@transaction "poor"
                val petId = insertPet(a.coupleId, ords.max() + 1, request.species, name)
                PointEntries.insert {
                    it[coupleId] = a.coupleId
                    it[userId] = a.userId
                    it[kind] = "purchase"
                    it[amount] = -PointRules.PET
                    it[ref] = "adopt:$petId"
                }
                petId.toString()
            }
            when (outcome) {
                "full" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Mehr Haustiere passen nicht in eure Wohnung", code = "PETS_FULL"))
                "poor" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Zu wenig Punkte", code = "POINTS_LOW"))
            }
            recordEvent(a.coupleId, a.userId, "pet_adopted", "pet" to outcome)
            // Neutral: Name und Art stehen nie in der Meldung
            PushDispatcher.notify(a.partnerId, "pet_state", "action" to "adopted", "pet" to outcome, from = a.userId)
            sendPetsChanged(a.partnerId)
            call.respond(petsResponse(a.coupleId, a.userId))
        }

        route("/{id}") {
            onePetRoutes()

            // Fell und Outfit eines Tiers: nur was dem Paar gehört (ein gekauftes Stück dürfen alle Tiere tragen) oder der Standard (leer)
            put("/look") {
                val a = call.petAccess() ?: return@put
                val request = call.receive<LookRequest>()
                val slot = ShopCatalog.slot(request.slot)?.takeIf { request.slot in PET_SLOTS }
                    ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Diese Rubrik gibt es nicht"))
                val chosen = request.item.ifEmpty { slot.default }
                petLookLimiter.hit(a.userId.toString())?.let { return@put call.respondRateLimited(it) }
                val ok = transaction {
                    if (!ShopCatalog.pickable(request.slot, chosen, ownedItemsIn(a.coupleId).toSet())) return@transaction false
                    if (petById(a.petId).first) setLook(a.coupleId, a.userId, slot, request.slot, chosen)
                    else Pets.update({ Pets.id eq a.petId }) {
                        val value = chosen.takeIf { c -> c != slot.default }
                        if (request.slot == "coat") it[coat] = value else it[outfit] = value
                    }
                    true
                }
                if (!ok) return@put call.respond(HttpStatusCode.Conflict, ErrorResponse("Das gehört euch noch nicht"))
                val state = petById(a.petId)
                if (state.first) PushDispatcher.notify(a.partnerId, "points", "action" to "look", from = a.userId)
                sendPetsChanged(a.partnerId)
                call.respond(state.toResponse(a.userId))
            }
        }
    }
}

private val PET_SLOTS = setOf("coat", "outfit")
