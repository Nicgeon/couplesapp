package com.couplesapp.routes

import com.couplesapp.models.AccountResponse
import com.couplesapp.models.ChangePasswordRequest
import com.couplesapp.models.CoupleMembers
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.PushSubscriptions
import com.couplesapp.models.DeleteAccountRequest
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.Moods
import com.couplesapp.models.PasswordResetTokens
import com.couplesapp.models.Events
import com.couplesapp.models.Pets
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.UpdateProfileRequest
import com.couplesapp.models.Users
import com.couplesapp.models.AuthSessions
import com.couplesapp.security.AuthLimits
import com.couplesapp.security.PasswordHasher
import com.couplesapp.security.PasswordPolicy
import com.couplesapp.security.SessionService
import com.couplesapp.security.respondRateLimited
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.util.UUID

private fun accountResponseFor(userId: UUID): AccountResponse {
    val row = transaction { Users.select { Users.id eq userId }.single() }
    return AccountResponse(
        email = row[Users.email],
        displayName = row[Users.displayName],
        notificationsEnabled = row[Users.notificationsEnabled]
    )
}

fun Route.accountRoutes() {
    route("/account") {

        get {
            call.respond(accountResponseFor(call.currentUserId()))
        }

        patch("/profile") {
            val userId = call.currentUserId()
            val request = call.receive<UpdateProfileRequest>()

            val trimmedName = request.displayName?.trim()
            if (trimmedName != null && (trimmedName.isEmpty() || trimmedName.length > 100)) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Anzeigename muss zwischen 1 und 100 Zeichen lang sein")
                )
                return@patch
            }

            // Ohne Änderung gibt es nichts zu schreiben (ein leeres UPDATE ist ein SQL-Fehler)
            if (trimmedName != null || request.notificationsEnabled != null) transaction {
                Users.update({ Users.id eq userId }) { statement ->
                    if (trimmedName != null) statement[displayName] = trimmedName
                    if (request.notificationsEnabled != null) {
                        statement[notificationsEnabled] = request.notificationsEnabled
                    }
                }
            }

            call.respond(accountResponseFor(userId))
        }

        patch("/password") {
            val userId = call.currentUserId()
            val request = call.receive<ChangePasswordRequest>()

            AuthLimits.passwordChangeFailures.blockedFor(userId.toString())?.let { call.respondRateLimited(it); return@patch }

            val (currentHash, email) = transaction {
                Users.select { Users.id eq userId }.single().let { it[Users.passwordHash] to it[Users.email] }
            }

            if (!PasswordHasher.verify(request.currentPassword.take(200), currentHash)) {
                AuthLimits.passwordChangeFailures.hit(userId.toString())
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Aktuelles Passwort ist falsch"))
                return@patch
            }
            AuthLimits.passwordChangeFailures.reset(userId.toString())

            (PasswordPolicy.check(request.newPassword, email) as? PasswordPolicy.Result.Bad)?.let {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message))
                return@patch
            }

            transaction {
                Users.update({ Users.id eq userId }) {
                    it[passwordHash] = PasswordHasher.hash(request.newPassword)
                }
            }
            // Andere Geräte müssen sich neu anmelden, dieses bleibt angemeldet
            SessionService.revokeAll(userId, except = call.currentSessionId())

            call.respond(HttpStatusCode.OK, StatusResponse("ok"))
        }

        // Konto endgültig löschen. Das Passwort wird zur Bestätigung verlangt (ein geklautes Token allein
        // reicht nicht). Alles, was am Konto hängt, verschwindet sofort - auch getrennte Paare, die noch in
        // der Aufbewahrungsfrist stehen, weil deren Zeilen auf den Nutzer verweisen. Der Partner behält sein
        // Konto und ist danach ohne Partner.
        post("/delete") {
            val userId = call.currentUserId()
            val request = call.receive<DeleteAccountRequest>()

            val currentHash = transaction {
                Users.select { Users.id eq userId }.singleOrNull()?.get(Users.passwordHash)
            }
            if (currentHash == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Konto nicht gefunden"))
                return@post
            }
            AuthLimits.passwordChangeFailures.blockedFor(userId.toString())?.let { call.respondRateLimited(it); return@post }
            if (!PasswordHasher.verify(request.password.take(200), currentHash)) {
                AuthLimits.passwordChangeFailures.hit(userId.toString())
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Passwort ist falsch"))
                return@post
            }

            transaction {
                val coupleIds = Couples
                    .select { (Couples.userAId eq userId) or (Couples.userBId eq userId) }
                    .map { it[Couples.id].value }

                coupleIds.forEach { coupleId ->
                    // Selbst erstellte Quizzes des Paars samt Fragen und Antworten
                    val packIds = QuizPacks.select { QuizPacks.coupleId eq coupleId }.map { it[QuizPacks.id].value }
                    if (packIds.isNotEmpty()) {
                        val questionIds = QuizQuestions.select { QuizQuestions.packId inList packIds }.map { it[QuizQuestions.id].value }
                        if (questionIds.isNotEmpty()) {
                            QuizAnswers.deleteWhere { it.run { QuizAnswers.questionId inList questionIds } }
                            QuizQuestions.deleteWhere { it.run { QuizQuestions.id inList questionIds } }
                        }
                        QuizPacks.deleteWhere { it.run { QuizPacks.id inList packIds } }
                    }
                    Pets.deleteWhere { it.run { Pets.coupleId eq coupleId } }
                    Events.deleteWhere { it.run { Events.coupleId eq coupleId } }
                    com.couplesapp.models.PhotoSources.deleteWhere { it.run { com.couplesapp.models.PhotoSources.coupleId eq coupleId } }
                    com.couplesapp.models.PhotoSourceProposals.deleteWhere { it.run { com.couplesapp.models.PhotoSourceProposals.coupleId eq coupleId } }
                    com.couplesapp.photos.PhotoFiles.deleteAll(coupleId)
                    deleteDailyData(coupleId)
                    deleteListData(coupleId)
                    deleteCountdownData(coupleId)
                    deleteGameData(coupleId)
                    deletePointsData(coupleId)
                    CoupleMembers.deleteWhere { it.run { CoupleMembers.coupleId eq coupleId } }
                    Couples.deleteWhere { it.run { Couples.id eq coupleId } }
                }

                QuizAnswers.deleteWhere { it.run { QuizAnswers.userId eq userId } }
                com.couplesapp.models.DailyAnswers.deleteWhere { it.run { com.couplesapp.models.DailyAnswers.userId eq userId } }
                Moods.deleteWhere { it.run { Moods.userId eq userId } }
                DailyActivities.deleteWhere { it.run { DailyActivities.userId eq userId } }
                PushSubscriptions.deleteWhere { it.run { PushSubscriptions.userId eq userId } }
                AuthSessions.deleteWhere { it.run { AuthSessions.userId eq userId } }
                InviteCodes.deleteWhere { it.run { InviteCodes.userId eq userId } }
                PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.userId eq userId } }
                deleteNicknamesOf(userId)
                CoupleMembers.deleteWhere { it.run { CoupleMembers.userId eq userId } }
                Users.deleteWhere { it.run { Users.id eq userId } }
            }

            call.respond(HttpStatusCode.OK, StatusResponse("ok"))
        }
    }
}
