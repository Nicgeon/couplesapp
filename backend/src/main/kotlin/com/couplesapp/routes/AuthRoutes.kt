package com.couplesapp.routes

import com.couplesapp.email.EmailSender
import com.couplesapp.models.AuthResponse
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.ForgotPasswordRequest
import com.couplesapp.models.LoginRequest
import com.couplesapp.models.PasswordResetTokens
import com.couplesapp.models.RefreshRequest
import com.couplesapp.models.RegisterRequest
import com.couplesapp.models.ResetPasswordRequest
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.Users
import com.couplesapp.security.AuthLimits
import com.couplesapp.security.PasswordHasher
import com.couplesapp.security.PasswordPolicy
import com.couplesapp.security.RefreshOutcome
import com.couplesapp.security.SessionService
import com.couplesapp.security.clientIp
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

private const val RESET_CODE_VALIDITY_MINUTES = 15L
private const val MAX_EMAIL_LENGTH = 255

private val secureRandom = SecureRandom()

private fun generateResetCode(): String = (100000 + secureRandom.nextInt(900000)).toString()

/** Für unbekannte E-Mails wird trotzdem gerechnet, damit die Antwortzeit nicht verrät, ob es das Konto gibt. */
private val DUMMY_HASH: String by lazy { PasswordHasher.hash("dummy-password-for-timing") }

/**
 * Eine Adresse wie `name@domain.tld`: Buchstaben, Ziffern und die üblichen Sonderzeichen vor dem @, Domain mit Punkt. Komma, Strichpunkt, Klammern und
 * Anführungszeichen sind nicht erlaubt: Sie machten aus einer „Adresse“ mehrere Empfänger der Mail mit dem Reset-Code.
 */
private val EMAIL_PATTERN = Regex("^[\\p{L}\\p{N}.!#\$%&'*+/=?^_`{|}~-]+@[\\p{L}\\p{N}-]+(\\.[\\p{L}\\p{N}-]+)+\$")

/**
 * Darf sich jemand neu registrieren? Ein privates Backend für ein Paar schließt die Registrierung, sobald beide Konten da sind (`REGISTRATION_OPEN=false`):
 * Dann gibt es keine Antwort mehr, die verrät, ob eine Adresse ein Konto hat, und niemand Fremdes legt Konten an. Anmelden geht weiter.
 */
internal fun registrationOpen(env: Map<String, String?> = System.getenv()): Boolean =
    env["REGISTRATION_OPEN"]?.trim()?.lowercase() !in setOf("false", "0", "no")

internal fun isPlausibleEmail(email: String) = email.length in 3..MAX_EMAIL_LENGTH && EMAIL_PATTERN.matches(email)

private fun authResponse(userId: UUID, email: String, deviceName: String?): AuthResponse {
    val issued = SessionService.start(userId, email, deviceName)
    return AuthResponse(issued.accessToken, userId.toString(), email, issued.refreshToken, issued.expiresInSeconds)
}

fun Route.authRoutes() {
    route("/auth") {

        post("/register") {
            if (!registrationOpen()) {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Die Registrierung ist auf diesem Server geschlossen"))
                return@post
            }
            AuthLimits.registerPerIp.hit(call.clientIp())?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<RegisterRequest>()
            // E-Mails case-insensitiv behandeln (Trim + Lowercase), sonst
            // könnten "Test@x.de" und "test@x.de" als zwei verschiedene
            // Accounts durchgehen und später zu verwirrenden
            // "falsches Passwort"-Fehlern führen.
            val normalizedEmail = request.email.trim().lowercase()

            if (!isPlausibleEmail(normalizedEmail)) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige E-Mail-Adresse"))
                return@post
            }
            (PasswordPolicy.check(request.password, normalizedEmail) as? PasswordPolicy.Result.Bad)?.let {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message))
                return@post
            }
            val displayName = request.displayName?.trim()?.takeIf { it.isNotEmpty() }
            if (displayName != null && displayName.length > 100) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Anzeigename muss zwischen 1 und 100 Zeichen lang sein"))
                return@post
            }

            val emailExists = transaction {
                !Users.select { Users.email eq normalizedEmail }.empty()
            }
            if (emailExists) {
                // Die Antwort „schon registriert“ ist nur wenige Male zu haben (siehe AuthLimits.registerConflictsPerIp)
                (AuthLimits.registerConflictsPerIp.hit(call.clientIp()) ?: AuthLimits.registerConflictsTotal.hit("all"))?.let { call.respondRateLimited(it); return@post }
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Diese E-Mail ist bereits registriert"))
                return@post
            }

            val newUserId = transaction {
                Users.insert {
                    it[email] = normalizedEmail
                    it[passwordHash] = PasswordHasher.hash(request.password)
                    it[Users.displayName] = displayName
                } get Users.id
            }

            call.respond(HttpStatusCode.Created, authResponse(newUserId.value, normalizedEmail, request.deviceName))
        }

        post("/login") {
            val ip = call.clientIp()
            AuthLimits.loginPerIp.hit(ip)?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<LoginRequest>()
            val normalizedEmail = request.email.trim().lowercase().take(MAX_EMAIL_LENGTH)

            // Zu viele Fehlversuche für diese E-Mail: Pause, auch wenn das Passwort diesmal stimmt
            AuthLimits.loginFailuresPerEmail.blockedFor(normalizedEmail)?.let { call.respondRateLimited(it); return@post }

            val userRow = transaction {
                Users.select { Users.email eq normalizedEmail }.singleOrNull()
            }

            val ok = PasswordHasher.verify(request.password.take(200), userRow?.get(Users.passwordHash) ?: DUMMY_HASH) && userRow != null
            if (!ok) {
                AuthLimits.loginFailuresPerEmail.hit(normalizedEmail)
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("E-Mail oder Passwort falsch"))
                return@post
            }
            AuthLimits.loginFailuresPerEmail.reset(normalizedEmail)

            call.respond(authResponse(userRow!![Users.id].value, normalizedEmail, request.deviceName))
        }

        // Neues Zugriffs-Token gegen das Refresh-Token; das Refresh-Token wird dabei ausgetauscht
        post("/refresh") {
            AuthLimits.refreshPerIp.hit(call.clientIp())?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<RefreshRequest>()
            val outcome = SessionService.refresh(request.refreshToken) { id ->
                transaction { Users.select { Users.id eq id }.singleOrNull()?.get(Users.email) }
            }
            when (outcome) {
                is RefreshOutcome.Ok -> call.respond(AuthResponse(outcome.tokens.accessToken, outcome.tokens.userId.toString(), outcome.tokens.email, outcome.tokens.refreshToken, outcome.tokens.expiresInSeconds))
                RefreshOutcome.Rejected -> call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Sitzung abgelaufen. Bitte neu anmelden.", code = "SESSION_INVALID"))
            }
        }

        post("/forgot-password") {
            AuthLimits.forgotPerIp.hit(call.clientIp())?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<ForgotPasswordRequest>()
            val normalizedEmail = request.email.trim().lowercase().take(MAX_EMAIL_LENGTH)

            // Je E-Mail nur wenige Codes pro Stunde; die Antwort bleibt gleich, damit nichts verraten wird
            val allowed = AuthLimits.forgotPerEmail.hit(normalizedEmail) == null
            val userRow = if (allowed) transaction { Users.select { Users.email eq normalizedEmail }.singleOrNull() } else null

            if (userRow != null) {
                val userId = userRow[Users.id].value
                val code = generateResetCode()
                val expiresAt = Instant.now().plus(RESET_CODE_VALIDITY_MINUTES, ChronoUnit.MINUTES)

                transaction {
                    // Immer nur ein offener Code: neue Anfrage macht die alten ungültig
                    PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.userId eq userId } }
                    PasswordResetTokens.insert {
                        it[PasswordResetTokens.userId] = userId
                        it[PasswordResetTokens.code] = code
                        it[PasswordResetTokens.expiresAt] = expiresAt
                    }
                }

                // Ein Mailfehler darf nicht verraten, dass es das Konto gibt (sonst 500 nur bei bestehenden Adressen), und der Versand läuft im
                // Hintergrund, damit auch seine Dauer nichts verrät
                EmailSender.sendPasswordResetCodeAsync(normalizedEmail, code, com.couplesapp.i18n.Localization.languageOf(call))
            }

            // Immer dieselbe Antwort, egal ob die E-Mail existiert - so lässt
            // sich von außen nicht erraten, welche E-Mails registriert sind.
            call.respond(StatusResponse("ok"))
        }

        post("/reset-password") {
            AuthLimits.resetPerIp.hit(call.clientIp())?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<ResetPasswordRequest>()
            val normalizedEmail = request.email.trim().lowercase().take(MAX_EMAIL_LENGTH)

            (PasswordPolicy.check(request.newPassword, normalizedEmail) as? PasswordPolicy.Result.Bad)?.let {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message))
                return@post
            }
            AuthLimits.resetFailuresPerEmail.blockedFor(normalizedEmail)?.let { call.respondRateLimited(it); return@post }

            val userRow = transaction { Users.select { Users.email eq normalizedEmail }.singleOrNull() }
            if (userRow == null) {
                AuthLimits.resetFailuresPerEmail.hit(normalizedEmail)
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Code ungültig oder abgelaufen"))
                return@post
            }
            val userId = userRow[Users.id].value

            val tokenRow = transaction {
                PasswordResetTokens
                    .select { (PasswordResetTokens.userId eq userId) and (PasswordResetTokens.code eq request.code.trim()) }
                    .orderBy(PasswordResetTokens.createdAt, SortOrder.DESC)
                    .firstOrNull()
            }

            if (tokenRow == null ||
                tokenRow[PasswordResetTokens.usedAt] != null ||
                tokenRow[PasswordResetTokens.expiresAt].isBefore(Instant.now())
            ) {
                // Nach fünf falschen Codes wird der offene Code ungültig, damit man die sechs Stellen nicht durchprobieren kann
                val blocked = AuthLimits.resetFailuresPerEmail.hit(normalizedEmail)
                if (blocked != null) transaction { PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.userId eq userId } } }
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Code ungültig oder abgelaufen"))
                return@post
            }
            AuthLimits.resetFailuresPerEmail.reset(normalizedEmail)

            transaction {
                Users.update({ Users.id eq userId }) {
                    it[passwordHash] = PasswordHasher.hash(request.newPassword)
                }
                PasswordResetTokens.update({ PasswordResetTokens.id eq tokenRow[PasswordResetTokens.id].value }) {
                    it[usedAt] = Instant.now()
                }
            }
            // Wer das Passwort zurücksetzt, will meist ein verlorenes Gerät aussperren: alle Sitzungen beenden
            SessionService.revokeAll(userId)

            call.respond(StatusResponse("ok"))
        }
    }
}
