package com.couplesapp.security

import com.couplesapp.models.ErrorResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.request.contentLength
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import java.time.Duration

/**
 * Härtung, die für alle Routen gilt: Sicherheits-Header, `no-store` für Antworten ohne eigene Cache-Regel, eine Obergrenze für die
 * Größe von Anfragen (Foto-Uploads haben ihre eigene) und eine großzügige Begrenzung je Adresse gegen Dauerfeuer.
 */
object Hardening {
    /** JSON-Anfragen sind klein (längste Eingabe: ein Quiz mit 50 Fragen); alles darüber ist kein normaler Client. */
    const val MAX_BODY_BYTES = 256 * 1024L
    const val MAX_UPLOAD_BODY_BYTES = 16 * 1024 * 1024L

    /** Je Adresse und Minute; die App löst auf der Startseite einige Dutzend Abrufe aus, Foto-Vorschauen eingerechnet. */
    val perIp = RateLimiter(900, Duration.ofMinutes(1))

    fun maxBodyFor(path: String): Long = if (path == "/photos" || path == "/goodnews/video") MAX_UPLOAD_BODY_BYTES else MAX_BODY_BYTES
}

fun Application.installHardening() {
    install(createApplicationPlugin("ResponseHardening") {
        onCallRespond { call, _ ->
            if (!call.response.headers.contains(HttpHeaders.CacheControl)) call.response.header(HttpHeaders.CacheControl, "no-store")
        }
    })
    intercept(ApplicationCallPipeline.Plugins) {
        val h = call.response
        h.header("X-Content-Type-Options", "nosniff")
        h.header("X-Frame-Options", "DENY")
        h.header("Referrer-Policy", "no-referrer")
        h.header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")

        val path = call.request.path()
        if (path != "/ping") {
            Hardening.perIp.hit(call.clientIp())?.let {
                call.respondRateLimited(it)
                finish()
                return@intercept
            }
        }
        // Ohne Content-Length (chunked) ließe sich die Größe nicht vorab prüfen; nur der Foto-Upload darf so ankommen (er zählt selbst mit)
        if (path != "/photos" && call.request.headers[HttpHeaders.TransferEncoding]?.contains("chunked", ignoreCase = true) == true) {
            call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Anfrage ist zu groß"))
            finish()
            return@intercept
        }
        val length = call.request.contentLength()
        if (length != null && length > Hardening.maxBodyFor(path)) {
            call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Anfrage ist zu groß"))
            finish()
        }
    }
}

/** Prüft beim Start, ob das Geheimnis für die Tokens gesetzt ist; mit dem Entwicklungswert wären Tokens fälschbar. */
object StartupChecks {
    const val DEV_SECRET = "dev-secret-bitte-in-produktion-aendern"

    /** Beispielwerte aus Vorlagen und der Git-Historie sind öffentlich bekannt: Wer damit startet, dessen Tokens kann jeder fälschen. */
    internal fun isPublicPlaceholder(secret: String): Boolean = secret == DEV_SECRET || secret.trim().lowercase().let { it.startsWith("bitte") || it.startsWith("change_me") || it.startsWith("changeme") }

    /** Gibt Warnungen zurück; wirft bei einem unbrauchbaren JWT_SECRET, außer `ALLOW_INSECURE_DEV=true` ist gesetzt. */
    fun run(env: Map<String, String?> = System.getenv()): List<String> {
        val warnings = mutableListOf<String>()
        val insecureOk = env["ALLOW_INSECURE_DEV"]?.lowercase() == "true"
        val secret = env["JWT_SECRET"]
        if (secret.isNullOrBlank() || isPublicPlaceholder(secret)) {
            if (!insecureOk) error("JWT_SECRET fehlt oder ist ein öffentlich bekannter Beispielwert. Mit `openssl rand -hex 32` einen setzen; liegen schon Fotos, den bisherigen Wert dabei als SECRETS_KEY eintragen (nur zum Entwickeln: ALLOW_INSECURE_DEV=true).")
            warnings += "JWT_SECRET ist der Entwicklungswert (ALLOW_INSECURE_DEV)."
        } else if (secret.length < 32) {
            warnings += "JWT_SECRET ist kürzer als 32 Zeichen; besser `openssl rand -hex 32` verwenden."
        }
        if ((env["DB_PASSWORD"] ?: "change_me") == "change_me") warnings += "DB_PASSWORD ist noch der Standardwert `change_me`."
        return warnings
    }
}
