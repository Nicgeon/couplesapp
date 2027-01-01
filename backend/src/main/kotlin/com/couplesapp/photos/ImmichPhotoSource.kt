package com.couplesapp.photos

import com.couplesapp.push.UrlGuard
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Immich-Anbindung: Adresse und API-Schlüssel kommen vom Paar, die Aufrufe macht das Backend (der Schlüssel erreicht nie ein Gerät). */
class ImmichClient(baseUrl: String, private val apiKey: String) {
    private val base = baseUrl.trim().trimEnd('/')

    companion object {
        private val http: HttpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8))
            .build()
        private val json = Json { ignoreUnknownKeys = true }
        /** Immich-Kennungen sind UUIDs; nur so etwas darf in eine Adresse eingesetzt werden */
        private val ID_REGEX = Regex("^[0-9a-fA-F-]{32,36}$")
        const val MAX_RESPONSE_BYTES = 25 * 1024 * 1024

        fun isValidId(id: String) = ID_REGEX.matches(id)

        fun checkUrl(url: String): UrlGuard.Check = UrlGuard.check(
            url, allowHttp = System.getenv("IMMICH_ALLOW_HTTP") == "1", allowPrivate = System.getenv("IMMICH_ALLOW_PRIVATE") == "1"
        )
    }

    private fun request(path: String): HttpRequest.Builder {
        // Vor jedem Aufruf erneut prüfen, nicht nur beim Speichern
        (checkUrl(base) as? UrlGuard.Check.Bad)?.let { throw SourceUnavailableException(it.message) }
        return HttpRequest.newBuilder(URI.create("$base$path")).header("x-api-key", apiKey).timeout(Duration.ofSeconds(20))
    }

    private fun <T> send(builder: HttpRequest, handler: HttpResponse.BodyHandler<T>): HttpResponse<T> = try {
        http.send(builder, handler)
    } catch (e: Exception) {
        throw SourceUnavailableException("Immich ist nicht erreichbar")
    }

    private fun bytes(request: HttpRequest): Pair<ByteArray, String?> {
        val response = send(request, HttpResponse.BodyHandlers.ofInputStream())
        response.body().use { input ->
            if (response.statusCode() == 401) throw SourceUnavailableException("Immich lehnt den Schlüssel ab")
            // 403: Der Schlüssel ist gültig, darf aber das Gewünschte nicht (siehe Liste der nötigen Berechtigungen in der README)
            if (response.statusCode() == 403) throw SourceUnavailableException("Dem Schlüssel fehlen Berechtigungen in Immich")
            if (response.statusCode() !in 200..299) throw SourceUnavailableException("Immich antwortet mit ${response.statusCode()}")
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_RESPONSE_BYTES) throw SourceUnavailableException("Antwort zu groß")
            }
            return out.toByteArray() to response.headers().firstValue("content-type").orElse(null)
        }
    }

    private fun jsonOf(request: HttpRequest): JsonElement =
        try { json.parseToJsonElement(String(bytes(request).first)) } catch (e: SourceUnavailableException) { throw e } catch (e: Exception) { throw SourceUnavailableException("Unerwartete Antwort von Immich") }

    fun albums(): List<ImmichAlbum> =
        jsonOf(request("/api/albums").GET().build()).jsonArray.mapNotNull { a ->
            val o = a.jsonObject
            ImmichAlbum(o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null, o["albumName"]?.jsonPrimitive?.contentOrNull ?: "?", o["assetCount"]?.jsonPrimitive?.intOrNull ?: 0)
        }

    fun createAlbum(name: String): ImmichAlbum {
        val body = JsonObject(mapOf("albumName" to JsonPrimitive(name))).toString()
        val o = jsonOf(request("/api/albums").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build()).jsonObject
        return ImmichAlbum(o["id"]?.jsonPrimitive?.contentOrNull ?: throw SourceUnavailableException("Album konnte nicht angelegt werden"), name, 0)
    }

    /**
     * Alle Bilder des Albums, neueste zuerst. Liefert die Albumabfrage keine Bilder (neuere Immich-Versionen geben sie nicht
     * immer mit), fragt der Ersatzweg die Suche nach den Bildern des Albums.
     */
    fun albumAssets(albumId: String): List<PhotoItem> {
        require(isValidId(albumId))
        val fromAlbum = parseAssets(jsonOf(request("/api/albums/$albumId").GET().build()).jsonObject["assets"]?.jsonArray ?: JsonArray(emptyList()))
        if (fromAlbum.isNotEmpty()) return fromAlbum
        return searchAlbum(albumId)
    }

    /** Bilder eines Albums über die Metadaten-Suche (braucht die Berechtigung asset.read), seitenweise. */
    private fun searchAlbum(albumId: String): List<PhotoItem> {
        val out = mutableListOf<PhotoItem>()
        var page = 1
        while (page <= 20) {
            val body = JsonObject(mapOf(
                "albumIds" to JsonArray(listOf(JsonPrimitive(albumId))), "type" to JsonPrimitive("IMAGE"),
                "size" to JsonPrimitive(250), "page" to JsonPrimitive(page), "order" to JsonPrimitive("desc"), "withExif" to JsonPrimitive(true)
            )).toString()
            val result = try {
                jsonOf(request("/api/search/metadata").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build()).jsonObject["assets"]?.jsonObject
            } catch (e: SourceUnavailableException) {
                // Ohne Berechtigung für die Suche bleibt die Albumabfrage das Ergebnis (leer)
                return out
            }
            out += parseAssets(result?.get("items")?.jsonArray ?: JsonArray(emptyList()))
            val next = result?.get("nextPage")?.jsonPrimitive?.contentOrNull
            if (next.isNullOrEmpty() || next == "null") break
            page++
        }
        return out.sortedByDescending { it.takenAt }
    }

    private fun parseAssets(assets: JsonArray): List<PhotoItem> {
        return assets.mapNotNull { a ->
            val o = a.jsonObject
            if (o["type"]?.jsonPrimitive?.contentOrNull?.uppercase() != "IMAGE") return@mapNotNull null
            val id = o["id"]?.jsonPrimitive?.contentOrNull?.takeIf { isValidId(it) } ?: return@mapNotNull null
            val taken = (o["fileCreatedAt"] ?: o["localDateTime"])?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() } ?: Instant.EPOCH
            val exif = o["exifInfo"] as? JsonObject
            PhotoItem(id, taken.toString(), null, exif?.get("description")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.take(200),
                exif?.get("exifImageWidth")?.jsonPrimitive?.intOrNull ?: 0, exif?.get("exifImageHeight")?.jsonPrimitive?.intOrNull ?: 0)
        }.sortedByDescending { it.takenAt }
    }

    /** Anzahl der Einträge eines Albums laut Albumliste (für die Fehlersuche), oder null. */
    fun albumCount(albumId: String): Int? = albums().firstOrNull { it.id == albumId }?.count

    fun thumbnail(assetId: String, preview: Boolean): PhotoContent {
        require(isValidId(assetId))
        val (data, type) = bytes(request("/api/assets/$assetId/thumbnail?size=${if (preview) "preview" else "thumbnail"}").GET().build())
        return PhotoContent(data, type?.substringBefore(';')?.takeIf { it.startsWith("image/") } ?: "image/jpeg")
    }

    /** Lädt ein Bild hoch und legt es ins Album. */
    fun upload(albumId: String, jpeg: ByteArray, takenAt: Instant): String {
        require(isValidId(albumId))
        val boundary = "----couples" + UUID.randomUUID().toString().replace("-", "")
        val nowIso = Instant.now().toString()
        val taken = takenAt.toString()
        val name = UUID.randomUUID().toString()
        val out = ByteArrayOutputStream()
        fun field(n: String, v: String) { out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$n\"\r\n\r\n$v\r\n".toByteArray()) }
        field("deviceAssetId", "couples-$name")
        field("deviceId", "couples-app")
        field("fileCreatedAt", taken)
        field("fileModifiedAt", nowIso)
        out.write("--$boundary\r\nContent-Disposition: form-data; name=\"assetData\"; filename=\"$name.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
        out.write(jpeg)
        out.write("\r\n--$boundary--\r\n".toByteArray())
        val created = jsonOf(request("/api/assets").header("Content-Type", "multipart/form-data; boundary=$boundary").POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build()).jsonObject
        val assetId = created["id"]?.jsonPrimitive?.contentOrNull?.takeIf { isValidId(it) } ?: throw SourceUnavailableException("Unerwartete Antwort von Immich")
        val body = JsonObject(mapOf("ids" to JsonArray(listOf(JsonPrimitive(assetId))))).toString()
        bytes(request("/api/albums/$albumId/assets").header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(body)).build())
        return assetId
    }

    /** Nimmt ein Bild aus dem Album; das Foto selbst bleibt in der Immich-Bibliothek. */
    fun removeFromAlbum(albumId: String, assetId: String) {
        require(isValidId(albumId) && isValidId(assetId))
        val body = JsonObject(mapOf("ids" to JsonArray(listOf(JsonPrimitive(assetId))))).toString()
        bytes(request("/api/albums/$albumId/assets").header("Content-Type", "application/json").method("DELETE", HttpRequest.BodyPublishers.ofString(body)).build())
    }
}

/** Fotos aus einem Immich-Album (Quelle "immich"). */
class ImmichPhotoSource(private val coupleId: UUID, private val client: ImmichClient, private val albumId: String) : PhotoSource {
    override val type = "immich"
    override val canUpload = true

    companion object {
        // Albumliste kurz merken, damit das Blättern nicht jedes Mal ganz Immich abfragt
        private val cache = ConcurrentHashMap<UUID, Pair<Long, List<PhotoItem>>>()
        private const val CACHE_MS = 30_000L
        fun forget(coupleId: UUID) { cache.remove(coupleId) }
    }

    private fun items(): List<PhotoItem> {
        val now = System.currentTimeMillis()
        cache[coupleId]?.takeIf { now - it.first < CACHE_MS }?.let { return it.second }
        return client.albumAssets(albumId).also { cache[coupleId] = now to it }
    }

    override fun list(before: Instant?, limit: Int): List<PhotoItem> =
        items().filter { before == null || Instant.parse(it.takenAt).isBefore(before) }.take(limit)

    override fun count(): Int = items().size

    override fun content(id: String, thumb: Boolean): PhotoContent? =
        if (!ImmichClient.isValidId(id)) null else client.thumbnail(id, preview = !thumb)

    override fun add(bytes: ByteArray, caption: String?, takenAt: Instant?): PhotoItem {
        // Auch hier Metadaten entfernen und Größe begrenzen, bevor etwas das Backend verlässt
        val processed = ImageProcessing.process(bytes)
        val taken = takenAt ?: Instant.now()
        val id = client.upload(albumId, processed.jpeg, taken)
        forget(coupleId)
        return PhotoItem(id, taken.toString(), "me", caption, processed.width, processed.height)
    }

    override fun remove(id: String): Boolean {
        if (!ImmichClient.isValidId(id)) return false
        client.removeFromAlbum(albumId, id)
        forget(coupleId)
        return true
    }

    override fun setCaption(id: String, caption: String?) = false

    /**
     * Fehlersuche für die Einstellungen: Warum erscheinen keine Bilder? Gibt eine kurze Erklärung zurück oder null, wenn alles in
     * Ordnung ist (Album lesbar, Bilder gefunden, Vorschau abrufbar).
     */
    fun diagnose(): String? = try {
        forget(coupleId)
        val photos = items()
        if (photos.isEmpty()) {
            val count = client.albumCount(albumId)
            if (count != null && count > 0) "Das Album enthält $count Einträge, aber Immich liefert keine Bilder. Prüft die Berechtigungen asset.read und album.read." else null
        } else {
            try { client.thumbnail(photos.first().id, preview = false); null } catch (e: SourceUnavailableException) {
                "Die Bilder sind aufgelistet, aber die Vorschau lässt sich nicht abrufen (${e.message}). Prüft die Berechtigung asset.view."
            }
        }
    } catch (e: SourceUnavailableException) {
        e.message
    }
}
