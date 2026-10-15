package com.couplesapp.routes

import com.couplesapp.export.ExportBuilder
import com.couplesapp.export.ExportZip
import com.couplesapp.i18n.Localization
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Users
import com.couplesapp.photos.PhotoFiles
import com.couplesapp.security.AuthLimits
import com.couplesapp.security.PasswordHasher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.util.concurrent.Semaphore

@Serializable data class ExportRequest(val password: String, val photos: Boolean = true)

/** [estimateBytes] mit und ohne Fotos (die ZIP ist ungefähr so groß), [retryAfterSec] > 0: der nächste Export ist erst dann wieder möglich. */
@Serializable data class ExportSummary(val photos: Int, val photoBytes: Long, val jsonBytes: Long, val estimateBytes: Long, val estimateBytesWithoutPhotos: Long, val retryAfterSec: Long = 0)

/** Ein Export je Person und 24 Stunden; bricht er ab, wird der Platz zurückgegeben. */
internal val exportLimiter = RateLimiter(1, Duration.ofHours(24))
private val summaryLimiter = RateLimiter(60, Duration.ofHours(1))
/** Höchstens zwei Exporte gleichzeitig (Rechenzeit und Plattenzugriffe). */
private val exportSlots = Semaphore(2)

fun Route.exportRoutes() {
    route("/account/export") {

        // Größe und Stand vor dem Erstellen: die App zeigt „Etwa 218 MB bei 48 Fotos“ und ob der nächste Export schon möglich ist
        get("/summary") {
            val userId = call.currentUserId()
            summaryLimiter.hit(userId.toString())?.let { return@get call.respondRateLimited(it) }
            val bundle = ExportBuilder.collect(userId, Localization.languageOf(call))
            val json = bundle.jsonBytes
            call.respond(
                ExportSummary(
                    photos = bundle.photos.size, photoBytes = bundle.photoBytes, jsonBytes = json,
                    estimateBytes = json + bundle.photoBytes, estimateBytesWithoutPhotos = json,
                    retryAfterSec = exportLimiter.blockedFor(userId.toString()) ?: 0
                )
            )
        }

        // Erstellt die ZIP-Datei und liefert sie als Strom. Das Passwort ist wie beim Löschen des Kontos nötig (ein geklautes Token allein reicht nicht).
        post {
            val userId = call.currentUserId()
            val request = call.receive<ExportRequest>()
            val hash = transaction { Users.select { Users.id eq userId }.singleOrNull()?.get(Users.passwordHash) }
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Konto nicht gefunden"))
            AuthLimits.passwordChangeFailures.blockedFor(userId.toString())?.let { return@post call.respondRateLimited(it) }
            if (!PasswordHasher.verify(request.password.take(200), hash)) {
                AuthLimits.passwordChangeFailures.hit(userId.toString())
                // 403 statt 401: ein falsches Passwort ist keine ungültige Sitzung (die App würde sonst das Token erneuern oder abmelden)
                return@post call.respond(HttpStatusCode.Forbidden, ErrorResponse("Passwort ist falsch"))
            }
            val key = userId.toString()
            exportLimiter.hit(key)?.let { return@post call.respondRateLimited(it) }
            if (!exportSlots.tryAcquire()) {
                exportLimiter.reset(key)
                return@post call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Der Export ist gerade ausgelastet. Bitte in ein paar Minuten erneut versuchen.", code = "EXPORT_BUSY"))
            }
            try {
                val bundle = ExportBuilder.collect(userId, Localization.languageOf(call))
                call.response.header(HttpHeaders.ContentDisposition, ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, ExportZip.fileName(streakToday())).toString())
                call.response.header("X-Export-Photos", (if (request.photos) bundle.photos.size else 0).toString())
                call.respondOutputStream(ContentType.Application.Zip) {
                    try {
                        ExportZip.write(this, bundle, request.photos) { photo ->
                            bundle.coupleId?.let { PhotoFiles.read(it, photo.id, thumb = false) }
                        }
                    } catch (e: Exception) {
                        // Abgebrochen (Verbindung weg, Platte): der Versuch zählt nicht für das Tageslimit
                        exportLimiter.reset(key)
                        throw e
                    }
                }
            } finally {
                exportSlots.release()
            }
        }
    }
}
