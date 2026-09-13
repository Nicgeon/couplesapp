package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.InviteCodeResponse
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.JoinRequest
import com.couplesapp.models.PartnerResponse
import com.couplesapp.models.Users
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private const val CODE_LENGTH = 6
private const val CODE_VALIDITY_MINUTES = 15L

private fun generateCode(): String =
    (1..CODE_LENGTH).map { CODE_CHARS.random(Random) }.joinToString("")

private fun partnerResponseFor(partnerId: UUID, pairedAt: Instant): PartnerResponse {
    val row = transaction { Users.select { Users.id eq partnerId }.single() }
    return PartnerResponse(
        partnerId = partnerId.toString(),
        email = row[Users.email],
        displayName = row[Users.displayName],
        pairedAt = pairedAt.toString()
    )
}

fun Route.pairingRoutes() {
    route("/pairing") {

        post("/invite") {
            val userId = call.currentUserId()

            if (findPartnerId(userId) != null) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Du hast bereits einen verknüpften Partner"))
                return@post
            }

            val expiresAt = Instant.now().plus(CODE_VALIDITY_MINUTES, ChronoUnit.MINUTES)
            val code = transaction {
                var candidate: String
                do {
                    candidate = generateCode()
                } while (!InviteCodes.select { InviteCodes.code eq candidate }.empty())

                InviteCodes.insert {
                    it[InviteCodes.code] = candidate
                    it[InviteCodes.userId] = userId
                    it[InviteCodes.expiresAt] = expiresAt
                }
                candidate
            }

            call.respond(HttpStatusCode.Created, InviteCodeResponse(code, expiresAt.toString()))
        }

        post("/join") {
            val userId = call.currentUserId()
            val request = call.receive<JoinRequest>()
            val normalizedCode = request.code.trim().uppercase()

            if (findPartnerId(userId) != null) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Du hast bereits einen verknüpften Partner"))
                return@post
            }

            val inviteRow = transaction {
                InviteCodes.select { InviteCodes.code eq normalizedCode }.singleOrNull()
            }

            if (inviteRow == null ||
                inviteRow[InviteCodes.usedAt] != null ||
                inviteRow[InviteCodes.expiresAt].isBefore(Instant.now())
            ) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Code ungültig oder abgelaufen"))
                return@post
            }

            val ownerId = inviteRow[InviteCodes.userId].value

            if (ownerId == userId) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du kannst nicht deinen eigenen Code einlösen"))
                return@post
            }

            if (findPartnerId(ownerId) != null) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Der Ersteller dieses Codes hat bereits einen Partner"))
                return@post
            }

            transaction {
                Couples.insert {
                    it[userAId] = ownerId
                    it[userBId] = userId
                }
                InviteCodes.update({ InviteCodes.id eq inviteRow[InviteCodes.id].value }) {
                    it[usedAt] = Instant.now()
                }
            }

            val partnerInfo = findPartner(userId)!!
            call.respond(partnerResponseFor(partnerInfo.partnerId, partnerInfo.pairedAt))
        }

        get("/me") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@get
                }

            call.respond(partnerResponseFor(partnerInfo.partnerId, partnerInfo.pairedAt))
        }
    }
}
