package com.couplesapp.routes

import com.couplesapp.models.AccountResponse
import com.couplesapp.models.ChangePasswordRequest
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.UpdateProfileRequest
import com.couplesapp.models.Users
import com.couplesapp.security.PasswordHasher
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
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

            transaction {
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

            if (request.newPassword.length < 8) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Neues Passwort muss mindestens 8 Zeichen lang sein")
                )
                return@patch
            }

            val currentHash = transaction {
                Users.select { Users.id eq userId }.single()[Users.passwordHash]
            }

            if (!PasswordHasher.verify(request.currentPassword, currentHash)) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Aktuelles Passwort ist falsch"))
                return@patch
            }

            transaction {
                Users.update({ Users.id eq userId }) {
                    it[passwordHash] = PasswordHasher.hash(request.newPassword)
                }
            }

            call.respond(HttpStatusCode.OK, StatusResponse("ok"))
        }
    }
}
