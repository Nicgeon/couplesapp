package com.couplesapp.routes

import com.couplesapp.email.EmailSender
import com.couplesapp.models.AuthResponse
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ForgotPasswordRequest
import com.couplesapp.models.LoginRequest
import com.couplesapp.models.PasswordResetTokens
import com.couplesapp.models.RegisterRequest
import com.couplesapp.models.ResetPasswordRequest
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.Users
import com.couplesapp.security.JwtConfig
import com.couplesapp.security.PasswordHasher
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val RESET_CODE_VALIDITY_MINUTES = 15L

private fun generateResetCode(): String = (100000..999999).random().toString()

fun Route.authRoutes() {
    route("/auth") {

        post("/register") {
            val request = call.receive<RegisterRequest>()
            // E-Mails case-insensitiv behandeln (Trim + Lowercase), sonst
            // könnten "Test@x.de" und "test@x.de" als zwei verschiedene
            // Accounts durchgehen und später zu verwirrenden
            // "falsches Passwort"-Fehlern führen.
            val normalizedEmail = request.email.trim().lowercase()

            if (!normalizedEmail.contains("@") || request.password.length < 8) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Ungültige E-Mail oder Passwort zu kurz (mindestens 8 Zeichen)")
                )
                return@post
            }

            val emailExists = transaction {
                !Users.select { Users.email eq normalizedEmail }.empty()
            }
            if (emailExists) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Diese E-Mail ist bereits registriert"))
                return@post
            }

            val newUserId = transaction {
                Users.insert {
                    it[email] = normalizedEmail
                    it[passwordHash] = PasswordHasher.hash(request.password)
                    it[displayName] = request.displayName
                } get Users.id
            }

            val token = JwtConfig.generateToken(newUserId.value.toString(), normalizedEmail)
            call.respond(HttpStatusCode.Created, AuthResponse(token, newUserId.value.toString(), normalizedEmail))
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            val normalizedEmail = request.email.trim().lowercase()

            val userRow = transaction {
                Users.select { Users.email eq normalizedEmail }.singleOrNull()
            }

            if (userRow == null || !PasswordHasher.verify(request.password, userRow[Users.passwordHash])) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("E-Mail oder Passwort falsch"))
                return@post
            }

            val userId = userRow[Users.id].value.toString()
            val token = JwtConfig.generateToken(userId, normalizedEmail)
            call.respond(AuthResponse(token, userId, normalizedEmail))
        }

        post("/forgot-password") {
            val request = call.receive<ForgotPasswordRequest>()
            val normalizedEmail = request.email.trim().lowercase()

            val userRow = transaction { Users.select { Users.email eq normalizedEmail }.singleOrNull() }

            if (userRow != null) {
                val userId = userRow[Users.id].value
                val code = generateResetCode()
                val expiresAt = Instant.now().plus(RESET_CODE_VALIDITY_MINUTES, ChronoUnit.MINUTES)

                transaction {
                    PasswordResetTokens.insert {
                        it[PasswordResetTokens.userId] = userId
                        it[PasswordResetTokens.code] = code
                        it[PasswordResetTokens.expiresAt] = expiresAt
                    }
                }

                EmailSender.sendPasswordResetCode(normalizedEmail, code, com.couplesapp.i18n.Localization.languageOf(call))
            }

            // Immer dieselbe Antwort, egal ob die E-Mail existiert - so lässt
            // sich von außen nicht erraten, welche E-Mails registriert sind.
            call.respond(StatusResponse("ok"))
        }

        post("/reset-password") {
            val request = call.receive<ResetPasswordRequest>()
            val normalizedEmail = request.email.trim().lowercase()

            if (request.newPassword.length < 8) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Neues Passwort muss mindestens 8 Zeichen lang sein")
                )
                return@post
            }

            val userRow = transaction { Users.select { Users.email eq normalizedEmail }.singleOrNull() }
            if (userRow == null) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Code ungültig oder abgelaufen"))
                return@post
            }
            val userId = userRow[Users.id].value

            val tokenRow = transaction {
                PasswordResetTokens
                    .select { (PasswordResetTokens.userId eq userId) and (PasswordResetTokens.code eq request.code) }
                    .orderBy(PasswordResetTokens.createdAt, SortOrder.DESC)
                    .firstOrNull()
            }

            if (tokenRow == null ||
                tokenRow[PasswordResetTokens.usedAt] != null ||
                tokenRow[PasswordResetTokens.expiresAt].isBefore(Instant.now())
            ) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Code ungültig oder abgelaufen"))
                return@post
            }

            transaction {
                Users.update({ Users.id eq userId }) {
                    it[passwordHash] = PasswordHasher.hash(request.newPassword)
                }
                PasswordResetTokens.update({ PasswordResetTokens.id eq tokenRow[PasswordResetTokens.id].value }) {
                    it[usedAt] = Instant.now()
                }
            }

            call.respond(StatusResponse("ok"))
        }
    }
}
