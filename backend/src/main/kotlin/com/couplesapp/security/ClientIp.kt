package com.couplesapp.security

import com.couplesapp.models.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.response.header
import io.ktor.server.response.respond
import java.time.Instant

/**
 * Adresse des Clients für die Begrenzungen. Hinter einem Reverse-Proxy (der übliche Betrieb) steht sie im letzten Eintrag von
 * `X-Forwarded-For`; wer das Backend direkt ohne Proxy betreibt, setzt `TRUST_PROXY=false`.
 */
fun ApplicationCall.clientIp(): String {
    if (System.getenv("TRUST_PROXY")?.lowercase() != "false") {
        request.header("X-Forwarded-For")?.split(',')?.lastOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.take(64) }
    }
    return request.origin.remoteHost
}

/** Antwortet mit 429 und `Retry-After`, wenn eine Begrenzung greift. */
suspend fun ApplicationCall.respondRateLimited(retryAfterSeconds: Long) {
    response.header("Retry-After", retryAfterSeconds.toString())
    respond(
        HttpStatusCode.TooManyRequests,
        ErrorResponse("Zu viele Versuche. Bitte später erneut versuchen.", code = "RATE_LIMITED", retryAt = Instant.now().plusSeconds(retryAfterSeconds).toString())
    )
}
