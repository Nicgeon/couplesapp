package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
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
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

private const val FEED_AMOUNT = 30
private const val PLAY_AMOUNT = 30
private const val PAT_AMOUNT = 10
private const val MAX_STAT = 100
private val COOLDOWN: Duration = Duration.ofMinutes(30)
// Kürzer als Füttern/Spielen - Streicheln soll sich nach einer schnellen,
// häufigen Zuneigungsgeste anfühlen statt einer echten Spiel-Session.
private val PAT_COOLDOWN: Duration = Duration.ofMinutes(10)

private val VALID_SPECIES = setOf("cat", "dog")

private data class PetState(
    val name: String,
    val species: String,
    val hunger: Int,
    val happiness: Int,
    val lastFedAt: Instant?,
    val lastPlayedAt: Instant?,
    val lastPetAt: Instant?
)

private fun ResultRow.toPetState() = PetState(
    name = this[Pets.name],
    species = this[Pets.species],
    hunger = this[Pets.hunger],
    happiness = this[Pets.happiness],
    lastFedAt = this[Pets.lastFedAt],
    lastPlayedAt = this[Pets.lastPlayedAt],
    lastPetAt = this[Pets.lastPetAt]
)

private fun PetState.toResponse(): PetResponse {
    val now = Instant.now()
    fun cooldownEndOrNull(lastAt: Instant?, cooldown: Duration): String? {
        val availableAt = lastAt?.plus(cooldown) ?: return null
        return if (availableAt.isAfter(now)) availableAt.toString() else null
    }
    return PetResponse(
        name = name,
        species = species,
        hunger = hunger,
        happiness = happiness,
        canFeedAgainAt = cooldownEndOrNull(lastFedAt, COOLDOWN),
        canPlayAgainAt = cooldownEndOrNull(lastPlayedAt, COOLDOWN),
        canPetAgainAt = cooldownEndOrNull(lastPetAt, PAT_COOLDOWN)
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
private fun getOrCreatePet(coupleId: UUID): PetState = transaction {
    Pets.select { Pets.coupleId eq coupleId }.singleOrNull()?.let { return@transaction it.toPetState() }

    try {
        Pets.insert { it[Pets.coupleId] = coupleId }
    } catch (e: ExposedSQLException) {
        if (!isUniqueViolation(e)) throw e
        // Ein paralleler Request hat es gerade eben angelegt - einfach neu lesen.
    }
    Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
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
            call.respond(getOrCreatePet(coupleId).toResponse())
        }

        post("/feed") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@post
                }
            val coupleId = partnerInfo.coupleId

            val current = getOrCreatePet(coupleId)
            val now = Instant.now()
            if (current.lastFedAt != null && current.lastFedAt.plus(COOLDOWN).isAfter(now)) {
                call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Noch nicht wieder hungrig - später nochmal versuchen"))
                return@post
            }

            val updated = transaction {
                Pets.update({ Pets.coupleId eq coupleId }) {
                    it[hunger] = (current.hunger + FEED_AMOUNT).coerceAtMost(MAX_STAT)
                    it[lastFedAt] = now
                }
                Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
            }
            val response = updated.toResponse()
            PushDispatcher.notify(partnerInfo.partnerId, "partner_pet", "action" to "feed")
            PetSocketRegistry.sendToUser(partnerInfo.partnerId, Json.encodeToString(PetEvent.serializer(), PetEvent("FEED", response)))
            call.respond(response)
        }

        post("/play") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@post
                }
            val coupleId = partnerInfo.coupleId

            val current = getOrCreatePet(coupleId)
            val now = Instant.now()
            if (current.lastPlayedAt != null && current.lastPlayedAt.plus(COOLDOWN).isAfter(now)) {
                call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Noch nicht wieder spiellustig - später nochmal versuchen"))
                return@post
            }

            val updated = transaction {
                Pets.update({ Pets.coupleId eq coupleId }) {
                    it[happiness] = (current.happiness + PLAY_AMOUNT).coerceAtMost(MAX_STAT)
                    it[lastPlayedAt] = now
                }
                Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
            }
            val response = updated.toResponse()
            PushDispatcher.notify(partnerInfo.partnerId, "partner_pet", "action" to "play")
            PetSocketRegistry.sendToUser(partnerInfo.partnerId, Json.encodeToString(PetEvent.serializer(), PetEvent("PLAY", response)))
            call.respond(response)
        }

        post("/pat") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für ein gemeinsames Haustier"))
                    return@post
                }
            val coupleId = partnerInfo.coupleId

            val current = getOrCreatePet(coupleId)
            val now = Instant.now()
            if (current.lastPetAt != null && current.lastPetAt.plus(PAT_COOLDOWN).isAfter(now)) {
                call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Noch nicht wieder kuschelbedürftig - später nochmal versuchen"))
                return@post
            }

            val updated = transaction {
                Pets.update({ Pets.coupleId eq coupleId }) {
                    it[happiness] = (current.happiness + PAT_AMOUNT).coerceAtMost(MAX_STAT)
                    it[lastPetAt] = now
                }
                Pets.select { Pets.coupleId eq coupleId }.single().toPetState()
            }
            recordActivity(userId)
            val response = updated.toResponse()
            PushDispatcher.notify(partnerInfo.partnerId, "partner_pet", "action" to "pat")
            PetSocketRegistry.sendToUser(partnerInfo.partnerId, Json.encodeToString(PetEvent.serializer(), PetEvent("PAT", response)))
            call.respond(response)
        }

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
            call.respond(updated.toResponse())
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
            call.respond(updated.toResponse())
        }
    }
}
