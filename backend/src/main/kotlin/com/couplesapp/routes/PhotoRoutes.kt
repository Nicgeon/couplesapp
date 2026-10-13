package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.PhotoSources
import com.couplesapp.models.StatusResponse
import com.couplesapp.photos.ImageProcessing
import com.couplesapp.photos.ImmichAlbumsRequest
import com.couplesapp.photos.ImmichAlbumsResponse
import com.couplesapp.photos.ImmichClient
import com.couplesapp.photos.ImmichPhotoSource
import com.couplesapp.photos.InvalidImageException
import com.couplesapp.photos.OwnPhotoSource
import com.couplesapp.photos.PatchPhotoRequest
import com.couplesapp.photos.PhotoCrypto
import com.couplesapp.photos.PhotoFiles
import com.couplesapp.photos.PhotoListResponse
import com.couplesapp.photos.PhotoSource
import com.couplesapp.photos.PhotoSourceResponse
import com.couplesapp.photos.QuotaExceededException
import com.couplesapp.photos.SetPhotoSourceRequest
import com.couplesapp.photos.SourceUnavailableException
import com.couplesapp.push.UrlGuard
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.http.content.streamProvider
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.pipeline.PipelineContext
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

private const val MAX_UPLOAD_BYTES = 15 * 1024 * 1024
private const val MAX_CAPTION = 200

private val uploadLimiter = RateLimiter(60, Duration.ofHours(1))

internal data class Resolved(val coupleId: UUID, val source: PhotoSource, val problem: String? = null)

/** Quelle des Paars: eigener Speicher, solange nichts anderes gewählt ist. */
internal fun resolveSource(userId: UUID): Resolved? {
    val coupleId = findPartner(userId)?.coupleId ?: return null
    val row = transaction { PhotoSources.select { PhotoSources.coupleId eq coupleId }.singleOrNull() }
    if (row != null && row[PhotoSources.type] == "immich") {
        val url = row[PhotoSources.immichUrl]
        val key = row[PhotoSources.immichKeyEnc]?.let { PhotoCrypto.open(it) }
        val album = row[PhotoSources.immichAlbumId]
        if (url != null && key != null && album != null) return Resolved(coupleId, ImmichPhotoSource(coupleId, ImmichClient(url, key), album))
    }
    return Resolved(coupleId, OwnPhotoSource(coupleId, userId))
}

private suspend fun PipelineContext<Unit, ApplicationCall>.requireSource(): Pair<UUID, Resolved>? {
    val userId = call.currentUserId()
    val resolved = resolveSource(userId)
    if (resolved == null) {
        call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für gemeinsame Erinnerungen"))
        return null
    }
    return userId to resolved
}

private suspend fun ApplicationCall.respondSourceProblem(e: SourceUnavailableException) =
    respond(HttpStatusCode.BadGateway, ErrorResponse(e.message ?: "Quelle nicht erreichbar", code = "SOURCE_UNAVAILABLE"))

private fun readLimited(stream: java.io.InputStream): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    stream.use {
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_UPLOAD_BYTES) return null
        }
    }
    return out.toByteArray()
}

fun Route.photoRoutes() {
    route("/photos") {

        get("/source") {
            val (userId, resolved) = requireSource() ?: return@get
            val row = transaction { PhotoSources.select { PhotoSources.coupleId eq resolved.coupleId }.singleOrNull() }
            val own = resolved.source as? OwnPhotoSource
            call.respond(
                PhotoSourceResponse(
                    type = resolved.source.type,
                    canUpload = resolved.source.canUpload,
                    usedBytes = own?.usedBytes(),
                    limitBytes = if (own != null) PhotoFiles.quotaBytes else null,
                    immichHost = if (own == null) row?.get(PhotoSources.immichUrl)?.let { runCatching { java.net.URI(it).host }.getOrNull() } else null,
                    immichAlbum = if (own == null) row?.get(PhotoSources.immichAlbumName) else null,
                    problem = (resolved.source as? ImmichPhotoSource)?.diagnose()
                )
            )
        }

        // Alben einer Immich-Instanz auflisten, bevor sie gespeichert wird (Schritt 1 der Einrichtung)
        post("/immich/albums") {
            requireSource() ?: return@post
            val request = call.receive<ImmichAlbumsRequest>()
            (ImmichClient.checkUrl(request.url.trim()) as? UrlGuard.Check.Bad)?.let {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message))
                return@post
            }
            try {
                call.respond(ImmichAlbumsResponse(ImmichClient(request.url, request.apiKey.trim()).albums()))
            } catch (e: SourceUnavailableException) {
                call.respondSourceProblem(e)
            }
        }

        put("/source") {
            val (userId, resolved) = requireSource() ?: return@put
            val request = call.receive<SetPhotoSourceRequest>()
            val coupleId = resolved.coupleId
            when (request.type) {
                "own" -> transaction {
                    PhotoSources.deleteWhere { it.run { PhotoSources.coupleId eq coupleId } }
                }
                "immich" -> {
                    val url = request.url?.trim().orEmpty()
                    val key = request.apiKey?.trim().orEmpty()
                    (ImmichClient.checkUrl(url) as? UrlGuard.Check.Bad)?.let {
                        call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message))
                        return@put
                    }
                    if (key.isEmpty() || key.length > 200) {
                        call.respond(HttpStatusCode.BadRequest, ErrorResponse("API-Schlüssel fehlt"))
                        return@put
                    }
                    val client = ImmichClient(url, key)
                    val album = try {
                        when {
                            !request.newAlbumName.isNullOrBlank() -> client.createAlbum(request.newAlbumName.trim().take(100))
                            request.albumId != null && ImmichClient.isValidId(request.albumId) -> client.albums().firstOrNull { it.id == request.albumId }
                            else -> null
                        }
                    } catch (e: SourceUnavailableException) {
                        call.respondSourceProblem(e)
                        return@put
                    }
                    if (album == null) {
                        call.respond(HttpStatusCode.BadRequest, ErrorResponse("Album nicht gefunden"))
                        return@put
                    }
                    transaction {
                        val existing = PhotoSources.select { PhotoSources.coupleId eq coupleId }.singleOrNull()
                        if (existing == null) {
                            PhotoSources.insert {
                                it[PhotoSources.coupleId] = coupleId
                                it[type] = "immich"
                                it[immichUrl] = url
                                it[immichKeyEnc] = PhotoCrypto.seal(key)
                                it[immichAlbumId] = album.id
                                it[immichAlbumName] = album.name.take(200)
                            }
                        } else {
                            PhotoSources.update({ PhotoSources.coupleId eq coupleId }) {
                                it[type] = "immich"
                                it[immichUrl] = url
                                it[immichKeyEnc] = PhotoCrypto.seal(key)
                                it[immichAlbumId] = album.id
                                it[immichAlbumName] = album.name.take(200)
                            }
                        }
                    }
                    ImmichPhotoSource.forget(coupleId)
                }
                else -> {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("type muss own oder immich sein"))
                    return@put
                }
            }
            call.respond(StatusResponse("ok"))
        }

        get {
            val (_, resolved) = requireSource() ?: return@get
            val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 60).coerceIn(1, 100)
            val before = call.request.queryParameters["before"]?.let { runCatching { Instant.parse(it) }.getOrNull() }
            try {
                val items = resolved.source.list(before, limit + 1)
                call.respond(PhotoListResponse(items.take(limit), items.size > limit))
            } catch (e: SourceUnavailableException) {
                call.respondSourceProblem(e)
            }
        }

        // Ein zufälliges Foto für den Bilderrahmen auf dem Startbildschirm (204, wenn es noch keins gibt)
        get("/random") {
            val (_, resolved) = requireSource() ?: return@get
            try {
                val item = resolved.source.random()
                if (item == null) call.respond(HttpStatusCode.NoContent) else call.respond(item)
            } catch (e: SourceUnavailableException) {
                call.respondSourceProblem(e)
            }
        }

        get("/{id}/thumb") { serveImage(thumb = true) }
        get("/{id}/file") { serveImage(thumb = false) }

        post {
            val (userId, resolved) = requireSource() ?: return@post
            uploadLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val length = call.request.contentLength()
            if (length != null && length > MAX_UPLOAD_BYTES + 64 * 1024) {
                call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Das Foto ist zu groß (höchstens 15 MB)", code = "PHOTO_TOO_LARGE"))
                return@post
            }
            var data: ByteArray? = null
            var tooLarge = false
            var caption: String? = null
            var takenAt: Instant? = null
            call.receiveMultipart().forEachPart { part ->
                when (part) {
                    is PartData.FileItem -> if (data == null) { data = readLimited(part.streamProvider()); if (data == null) tooLarge = true }
                    is PartData.FormItem -> when (part.name) {
                        "caption" -> caption = part.value.trim().take(MAX_CAPTION).ifEmpty { null }
                        "takenAt" -> takenAt = runCatching { Instant.parse(part.value.trim()) }.getOrNull()?.takeIf { it.isBefore(Instant.now().plusSeconds(86_400)) && it.isAfter(Instant.parse("1990-01-01T00:00:00Z")) }
                    }
                    else -> Unit
                }
                part.dispose()
            }
            if (tooLarge) {
                call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Das Foto ist zu groß (höchstens 15 MB)", code = "PHOTO_TOO_LARGE"))
                return@post
            }
            val bytes = data
            if (bytes == null || bytes.isEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Kein Foto übermittelt"))
                return@post
            }
            try {
                val item = resolved.source.add(bytes, caption, takenAt)
                recordEvent(resolved.coupleId, userId, "photo_added")
                call.respond(HttpStatusCode.Created, item)
            } catch (e: InvalidImageException) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Dieses Bild kann nicht verwendet werden (nur JPEG oder PNG, nicht zu groß)", code = "PHOTO_INVALID"))
            } catch (e: QuotaExceededException) {
                call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Euer Speicher für Fotos ist voll", code = "PHOTO_QUOTA"))
            } catch (e: SourceUnavailableException) {
                call.respondSourceProblem(e)
            }
        }

        patch("/{id}") {
            val (_, resolved) = requireSource() ?: return@patch
            val request = call.receive<PatchPhotoRequest>()
            val caption = request.caption?.trim()?.take(MAX_CAPTION)?.ifEmpty { null }
            if (!resolved.source.setCaption(call.parameters["id"].orEmpty(), caption)) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden."))
                return@patch
            }
            call.respond(StatusResponse("ok"))
        }

        delete("/{id}") {
            val (_, resolved) = requireSource() ?: return@delete
            try {
                if (!resolved.source.remove(call.parameters["id"].orEmpty())) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden."))
                    return@delete
                }
            } catch (e: SourceUnavailableException) {
                call.respondSourceProblem(e)
                return@delete
            }
            call.respond(StatusResponse("ok"))
        }
    }
}

private suspend fun PipelineContext<Unit, ApplicationCall>.serveImage(thumb: Boolean) {
    val (_, resolved) = requireSource() ?: return
    try {
        val content = resolved.source.content(call.parameters["id"].orEmpty(), thumb)
        if (content == null) {
            call.respond(HttpStatusCode.NotFound, ErrorResponse("Nicht gefunden."))
            return
        }
        call.response.header(HttpHeaders.CacheControl, "private, max-age=86400")
        // Inhalte nie ausführen oder einbetten lassen
        call.response.header("X-Content-Type-Options", "nosniff")
        call.respondBytes(content.bytes, ContentType.parse(content.contentType))
    } catch (e: SourceUnavailableException) {
        call.respondSourceProblem(e)
    }
}
