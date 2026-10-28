package com.couplesapp.routes

import com.couplesapp.models.Couples
import com.couplesapp.models.CoupleMembers
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.InviteCodeResponse
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.JoinRequest
import com.couplesapp.models.PartnerResponse
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.UpdateAnniversaryRequest
import com.couplesapp.models.Users
import com.couplesapp.push.PushDispatcher
import com.couplesapp.models.SetGameLanguageRequest
import com.couplesapp.models.SetNicknameRequest
import com.couplesapp.security.AuthLimits
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.security.SecureRandom
import java.util.UUID

/** Geht die cause-Kette hoch und prüft auf Postgres' "unique_violation" (SQLState 23505). */
private fun isUniqueViolation(e: Throwable): Boolean {
    var cause: Throwable? = e
    while (cause != null) {
        if (cause is java.sql.SQLException && cause.sqlState == "23505") return true
        cause = cause.cause
    }
    return false
}

private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private const val CODE_LENGTH = 6
private const val CODE_VALIDITY_MINUTES = 15L

// Ein Einladungscode verbindet zwei Konten zu einem Paar (voller Datenaustausch): Er muss unvorhersehbar sein, also
// SecureRandom statt des vorhersagbaren kotlin.random.Random (wie beim Reset-Code und den Sitzungs-Geheimnissen).
private val codeRandom = SecureRandom()

private fun generateCode(): String =
    (1..CODE_LENGTH).map { CODE_CHARS[codeRandom.nextInt(CODE_CHARS.length)] }.joinToString("")

private fun partnerResponseFor(viewerId: UUID, partnerInfo: PartnerInfo): PartnerResponse {
    val row = transaction { Users.select { Users.id eq partnerInfo.partnerId }.single() }
    return PartnerResponse(
        partnerId = partnerInfo.partnerId.toString(),
        email = row[Users.email],
        displayName = row[Users.displayName],
        pairedAt = partnerInfo.pairedAt.toString(),
        anniversaryDate = partnerInfo.anniversaryDate?.toString(),
        nickname = nicknameFor(viewerId, partnerInfo.partnerId),
        gameLanguage = partnerInfo.gameLanguage
    )
}

/** Spitzname setzen oder entfernen: wenige Änderungen je Stunde reichen, mehr wäre Durchprobieren oder ein Fehler der App. */
private val nicknameChanges = RateLimiter(30, java.time.Duration.ofHours(1))
private val languageChanges = RateLimiter(30, java.time.Duration.ofHours(1))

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
            AuthLimits.joinFailures.blockedFor(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val normalizedCode = request.code.trim().uppercase().take(32)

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
                AuthLimits.joinFailures.hit(userId.toString())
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

            val conflict = try {
                transaction {
                    val coupleId = Couples.insert {
                        it[userAId] = ownerId
                        it[userBId] = userId
                    } get Couples.id

                    // Unique-Index auf CoupleMembers.userId ist die eigentliche
                    // Absicherung gegen doppeltes Pairing bei gleichzeitigen Requests.
                    CoupleMembers.insert {
                        it[CoupleMembers.userId] = ownerId
                        it[CoupleMembers.coupleId] = coupleId
                    }
                    CoupleMembers.insert {
                        it[CoupleMembers.userId] = userId
                        it[CoupleMembers.coupleId] = coupleId
                    }

                    InviteCodes.update({ InviteCodes.id eq inviteRow[InviteCodes.id].value }) {
                        it[usedAt] = Instant.now()
                    }
                }
                false
            } catch (e: ExposedSQLException) {
                if (isUniqueViolation(e)) true else throw e
            }

            if (conflict) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse("Du oder dein Partner seid in der Zwischenzeit bereits verknüpft worden")
                )
                return@post
            }

            val partnerInfo = findPartner(userId)!!
            PushDispatcher.notify(partnerInfo.partnerId, "partner_joined", from = userId)
            call.respond(partnerResponseFor(userId, partnerInfo))
        }

        get("/me") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@get
                }

            call.respond(partnerResponseFor(userId, partnerInfo))
        }

        patch("/anniversary") {
            val userId = call.currentUserId()
            val request = call.receive<UpdateAnniversaryRequest>()

            val parsedDate = try {
                LocalDate.parse(request.date.trim())
            } catch (e: DateTimeParseException) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Datum muss im Format JJJJ-MM-TT sein"))
                return@patch
            }

            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@patch
                }

            transaction {
                Couples.update({ Couples.id eq partnerInfo.coupleId }) {
                    it[anniversaryDate] = parsedDate
                }
            }
            // Der Jahrestag ist ein Standard-Countdown und zieht das neue Datum nach
            ensureAnniversary(partnerInfo.coupleId)
            notifyCountdownsChanged(partnerInfo.partnerId)

            call.respond(partnerResponseFor(userId, findPartner(userId)!!))
        }

        // Spitzname für den Partner: nur die vergebende Person sieht ihn (PartnerResponse.nickname und ihre Meldungen)
        put("/nickname") {
            val userId = call.currentUserId()
            val request = call.receive<SetNicknameRequest>()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@put
                }
            val input = sanitizeNickname(request.nickname)
            if (input is NicknameInput.TooLong) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Der Spitzname darf höchstens $NICKNAME_MAX Zeichen lang sein"))
                return@put
            }
            nicknameChanges.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            when (input) {
                is NicknameInput.Ok -> setNickname(userId, partnerInfo.partnerId, input.value)
                else -> clearNickname(userId, partnerInfo.partnerId)
            }
            call.respond(partnerResponseFor(userId, partnerInfo))
        }

        // Sprache des Paars für Spiele mit Wörtern: gilt für beide, jede Person darf sie ändern, ohne dass die andere zustimmt. Sie belegt nur die Wahl beim Einladen vor.
        put("/language") {
            val userId = call.currentUserId()
            val request = call.receive<SetGameLanguageRequest>()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@put
                }
            val language = request.language?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (language != null && language !in com.couplesapp.i18n.Localization.SUPPORTED) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Sprache"))
                return@put
            }
            languageChanges.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            transaction { Couples.update({ Couples.id eq partnerInfo.coupleId }) { it[gameLanguage] = language } }
            call.respond(partnerResponseFor(userId, findPartner(userId)!!))
        }

        post("/unpair") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@post
                }

            transaction {
                // Sofort als getrennt markieren (findPartner ignoriert das ab
                // jetzt) und die CoupleMembers-Einträge löschen, damit beide
                // sich direkt wieder neu verbinden können. Die Couples-Zeile
                // selbst bleibt für die Aufbewahrungsfrist stehen (siehe
                // CleanupScheduler) und wird danach endgültig gelöscht.
                Couples.update({ Couples.id eq partnerInfo.coupleId }) {
                    it[dissolvedAt] = Instant.now()
                }
                CoupleMembers.deleteWhere { it.run { CoupleMembers.coupleId eq partnerInfo.coupleId } }
            }
            // Spitznamen gelten nur für dieses Paar
            deleteNicknamesBetween(userId, partnerInfo.partnerId)

            call.respond(StatusResponse("ok"))
        }
    }
}
