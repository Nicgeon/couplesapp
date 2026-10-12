package com.couplesapp.routes

import com.couplesapp.models.AuthResponse
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.SessionResponse
import com.couplesapp.models.SessionsResponse
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.Users
import com.couplesapp.security.SessionService
import com.couplesapp.security.currentUserId
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receiveNullable
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

@Serializable
private data class DeviceBody(val deviceName: String? = null)

/** Sitzung hinter dem Zugriffs-Token dieser Anfrage; null bei alten Tokens ohne Sitzung. */
internal fun ApplicationCall.currentSessionId(): UUID? =
    principal<JWTPrincipal>()?.payload?.getClaim("sid")?.asString()?.let { runCatching { UUID.fromString(it) }.getOrNull() }

fun Route.sessionRoutes() {
    route("/auth") {
        // Alte Tokens (ohne Sitzung) gegen eine richtige Sitzung mit Refresh-Token tauschen
        post("/upgrade") {
            val userId = call.currentUserId()
            val email = transaction { Users.select { Users.id eq userId }.singleOrNull()?.get(Users.email) }
            if (email == null) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Konto nicht gefunden"))
                return@post
            }
            val device = call.receiveNullable<DeviceBody>()?.deviceName
            val issued = SessionService.start(userId, email, device)
            call.respond(AuthResponse(issued.accessToken, userId.toString(), email, issued.refreshToken, issued.expiresInSeconds))
        }

        post("/logout") {
            val userId = call.currentUserId()
            call.currentSessionId()?.let { SessionService.revoke(userId, it) }
            call.respond(StatusResponse("ok"))
        }

        post("/logout-all") {
            SessionService.revokeAll(call.currentUserId())
            call.respond(StatusResponse("ok"))
        }
    }

    route("/account/sessions") {
        get {
            val userId = call.currentUserId()
            val current = call.currentSessionId()
            call.respond(
                SessionsResponse(SessionService.list(userId).map {
                    SessionResponse(it.id.toString(), it.deviceName, it.createdAt.toString(), it.lastUsedAt.toString(), it.id == current)
                })
            )
        }

        delete("/{id}") {
            val userId = call.currentUserId()
            val id = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
            if (id == null || !SessionService.revoke(userId, id)) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden."))
                return@delete
            }
            call.respond(StatusResponse("ok"))
        }
    }
}
