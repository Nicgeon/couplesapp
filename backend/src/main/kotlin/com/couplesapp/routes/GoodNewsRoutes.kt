package com.couplesapp.routes

import io.ktor.utils.io.readAvailable
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.GoodNews
import com.couplesapp.photos.Mp4Info
import com.couplesapp.photos.OwnPhotoSource
import com.couplesapp.photos.PhotoFileCrypto
import com.couplesapp.photos.PhotoFiles
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.contentLength
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.sum
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// Gute Nachricht teilen (Roadmap Punkt 25, „Freu dich mit mir!“): eine kurze gute Nachricht an die andere Person, auf Wunsch mit einem kurzen
// Video als Story, das nach 24 Stunden verschwindet. Die andere Person antwortet einmal, am liebsten mit einer Nachfrage. Nie gezählt, keine
// Punkte (Leitlinie 10); Meldungen tragen nie den Text.

@Serializable data class GoodNewsVideoDto(val bytes: Int, val expiresAt: String)

/** Eine gute Nachricht aus Sicht der Person. [mine]: ich habe sie geschrieben; [video] nur, solange die Story noch läuft. */
@Serializable data class GoodNewsDto(
    val id: String, val text: String, val mood: String? = null, val mine: Boolean, val createdAt: String, val read: Boolean,
    val reply: String? = null, val replyAt: String? = null, val video: GoodNewsVideoDto? = null
)

/** Alle guten Nachrichten beider (neueste zuerst), was an mich noch ungelesen und unbeantwortet ist, und die Grenzen. */
@Serializable data class GoodNewsOverview(
    val items: List<GoodNewsDto>, val unread: Int, val unanswered: Int, val textMax: Int, val replyMax: Int, val perDay: Int, val sentToday: Int,
    val videoMaxSeconds: Int, val videoMaxBytes: Int
)

@Serializable data class GoodNewsRequest(val text: String? = null, val mood: String? = null, val videoId: String? = null)
@Serializable data class GoodNewsReplyRequest(val text: String? = null)
@Serializable data class GoodNewsVideoResponse(val videoId: String)

/** Reine Regeln der guten Nachrichten (getestet in `GoodNewsMathTest`). */
object GoodNewsMath {
    const val TEXT_MAX = 200
    const val REPLY_MAX = 300
    /** Höchstens so viele gute Nachrichten schreibt eine Person am Tag (gegen versehentliches Fluten, nicht als Ziel). */
    const val PER_DAY = 10
    const val LISTED = 300
    /** Ein Video ist höchstens 20 Sekunden lang (eine halbe Sekunde Spielraum für die Umrechnung) und höchstens 12 MB groß. */
    const val VIDEO_MAX_SECONDS = 20
    const val VIDEO_MAX_MS = VIDEO_MAX_SECONDS * 1000L + 500
    const val VIDEO_MAX_BYTES = 12 * 1024 * 1024
    val STORY_TTL: Duration = Duration.ofHours(24)
    /** So lange wartet ein hochgeladenes Video darauf, an eine Nachricht gehängt zu werden. */
    val PENDING_TTL: Duration = Duration.ofMinutes(30)

    /** Antworten darf nur, wer die Nachricht bekommen hat, und nur einmal. */
    fun canReply(mine: Boolean, replied: Boolean): Boolean = !mine && !replied

    /** Die Story läuft noch, solange ihr Ablauf in der Zukunft liegt. */
    fun storyActive(expiresAt: Instant?, now: Instant): Boolean = expiresAt != null && expiresAt.isAfter(now)

    /** Was am Video zu beanstanden ist (deutscher Fehlertext) oder null, wenn es passt. */
    fun videoProblem(data: ByteArray): String? {
        if (data.size > VIDEO_MAX_BYTES) return "Das Video ist zu groß (höchstens 12 MB)"
        val ms = Mp4Info.durationMs(data) ?: return "Das ist kein lesbares MP4-Video"
        if (ms > VIDEO_MAX_MS) return "Das Video ist zu lang (höchstens $VIDEO_MAX_SECONDS Sekunden)"
        return null
    }
}

/** Wo die Videos liegen: verschlüsselt im Ordner des Paars bei den Fotos, als `<id>.story.mp4` (die Kennung ist die der Nachricht). */
object StoryFiles {
    fun name(id: UUID) = "$id.story.mp4"
    fun file(coupleId: UUID, id: UUID) = File(PhotoFiles.dir(coupleId), name(id))

    fun write(coupleId: UUID, id: UUID, plain: ByteArray) {
        val target = file(coupleId, id)
        target.parentFile.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(PhotoFileCrypto.encrypt(coupleId, name(id), plain))
        java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }

    fun read(coupleId: UUID, id: UUID): ByteArray? {
        val f = file(coupleId, id)
        if (!f.isFile) return null
        return PhotoFileCrypto.decrypt(coupleId, name(id), f.readBytes())
    }

    fun delete(coupleId: UUID, id: UUID) {
        runCatching { file(coupleId, id).delete() }
    }

    /** Alle Story-Dateien eines Paars (auch halb geschriebene). */
    fun all(coupleId: UUID): List<File> =
        PhotoFiles.dir(coupleId).listFiles { f -> f.isFile && (f.name.endsWith(".story.mp4") || f.name.endsWith(".story.mp4.tmp")) }?.toList().orEmpty()
}

/** Hochgeladen, aber noch an keine Nachricht gehängt (nur im Speicher; nach einem Neustart räumt [expireStories] die Datei weg). */
private data class PendingVideo(val userId: UUID, val coupleId: UUID, val bytes: Int, val at: Instant)

private val pendingVideos = ConcurrentHashMap<UUID, PendingVideo>()
private val goodNewsWrites = RateLimiter(60, Duration.ofHours(1))
private val goodNewsReads = RateLimiter(240, Duration.ofMinutes(10))
private val videoUploads = RateLimiter(12, Duration.ofHours(1))
private val videoReads = RateLimiter(60, Duration.ofHours(1))

private suspend fun ApplicationCall.newsBad(message: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond(status, ErrorResponse(message))

private fun newsDto(r: ResultRow, me: UUID, now: Instant): GoodNewsDto {
    val expires = r[GoodNews.videoExpiresAt]
    val bytes = r[GoodNews.videoBytes]
    return GoodNewsDto(
        id = r[GoodNews.id].value.toString(), text = r[GoodNews.text], mood = r[GoodNews.mood], mine = r[GoodNews.fromId] == me,
        createdAt = r[GoodNews.createdAt].toString(), read = r[GoodNews.readAt] != null, reply = r[GoodNews.reply], replyAt = r[GoodNews.replyAt]?.toString(),
        video = if (bytes != null && GoodNewsMath.storyActive(expires, now)) GoodNewsVideoDto(bytes, expires.toString()) else null
    )
}

private fun goodNewsOf(userId: UUID, coupleId: UUID): GoodNewsOverview = transaction {
    val now = Instant.now()
    val rows = GoodNews.select { GoodNews.coupleId eq coupleId }.orderBy(GoodNews.createdAt, SortOrder.DESC).limit(GoodNewsMath.LISTED).toList()
    val today = streakToday().atStartOfDay(STREAK_ZONE).toInstant()
    val sent = GoodNews.select { (GoodNews.coupleId eq coupleId) and (GoodNews.fromId eq userId) and (GoodNews.createdAt greaterEq today) }.count().toInt()
    val unread = GoodNews.select { (GoodNews.coupleId eq coupleId) and (GoodNews.fromId neq userId) and GoodNews.readAt.isNull() }.count().toInt()
    val unanswered = GoodNews.select { (GoodNews.coupleId eq coupleId) and (GoodNews.fromId neq userId) and GoodNews.reply.isNull() }.count().toInt()
    GoodNewsOverview(
        rows.map { newsDto(it, userId, now) }, unread, unanswered, GoodNewsMath.TEXT_MAX, GoodNewsMath.REPLY_MAX, GoodNewsMath.PER_DAY, sent,
        GoodNewsMath.VIDEO_MAX_SECONDS, GoodNewsMath.VIDEO_MAX_BYTES
    )
}

/** Wie viel Platz die laufenden Stories eines Paars belegen. */
private fun storyBytes(coupleId: UUID, now: Instant): Long = transaction {
    GoodNews.slice(GoodNews.videoBytes.sum()).select { (GoodNews.coupleId eq coupleId) and (GoodNews.videoExpiresAt greater now) }
        .single()[GoodNews.videoBytes.sum()]?.toLong() ?: 0L
} + pendingVideos.values.filter { it.coupleId == coupleId }.sumOf { it.bytes.toLong() }

/** Liest den Rumpf bis höchstens [max] Bytes (suspendierend, ohne den Ktor-Thread zu blockieren); null, wenn er größer ist. */
private suspend fun readUpTo(channel: io.ktor.utils.io.ByteReadChannel, max: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val n = channel.readAvailable(buffer, 0, buffer.size)
        if (n < 0) break
        out.write(buffer, 0, n)
        if (out.size() > max) return null
    }
    return out.toByteArray()
}

/** Die guten Nachrichten als Momente der Zeitleiste: Text, Gefühl als [MomentDto.code], wer sie geschrieben hat, und die Antwort. */
fun goodNewsMoments(coupleId: UUID, viewerId: UUID): List<MomentDto> = transaction {
    GoodNews.select { GoodNews.coupleId eq coupleId }.orderBy(GoodNews.createdAt, SortOrder.DESC).limit(1000).map { r ->
        val mine = r[GoodNews.fromId] == viewerId
        MomentDto(
            kind = "good_news", day = r[GoodNews.createdAt].atZone(STREAK_ZONE).toLocalDate().toString(), code = r[GoodNews.mood], text = r[GoodNews.text],
            askedBy = if (mine) "me" else "partner",
            myAnswer = if (mine) null else r[GoodNews.reply], partnerAnswer = if (mine) r[GoodNews.reply] else null
        )
    }
}

/** Abgelaufene Stories löschen (Datei weg, nur der Text bleibt) und Dateien ohne laufende Nachricht wegräumen; stündlich. */
fun expireStories(now: Instant = Instant.now()): Int {
    val expired = transaction {
        GoodNews.select { GoodNews.videoExpiresAt lessEq now }.map { it[GoodNews.coupleId] to it[GoodNews.id].value }
    }
    expired.forEach { (couple, id) ->
        StoryFiles.delete(couple, id)
        transaction { GoodNews.update({ GoodNews.id eq id }) { it[videoBytes] = null; it[videoExpiresAt] = null } }
    }
    pendingVideos.entries.removeIf { (id, p) ->
        val old = Duration.between(p.at, now) > GoodNewsMath.PENDING_TTL
        if (old) StoryFiles.delete(p.coupleId, id)
        old
    }
    // Verwaiste Dateien (etwa nach einem Neustart zwischen Hochladen und Absenden): älter als zwei Stunden und keine laufende Story dazu
    val active = transaction { GoodNews.select { GoodNews.videoExpiresAt greater now }.map { it[GoodNews.id].value }.toSet() }
    var orphans = 0
    PhotoFiles.root.listFiles { f -> f.isDirectory }?.forEach { dir ->
        val couple = runCatching { UUID.fromString(dir.name) }.getOrNull() ?: return@forEach
        StoryFiles.all(couple).forEach { f ->
            val id = runCatching { UUID.fromString(f.name.substringBefore(".story")) }.getOrNull()
            val fresh = now.toEpochMilli() - f.lastModified() < Duration.ofHours(2).toMillis()
            if ((id == null || (id !in active && id !in pendingVideos.keys)) && !fresh) { f.delete(); orphans++ }
        }
    }
    return expired.size + orphans
}

/** Löscht alle guten Nachrichten eines Paars samt Videos (Konto- und Paarlöschung). */
fun deleteGoodNewsData(couple: UUID) {
    transaction { GoodNews.deleteWhere { it.run { GoodNews.coupleId eq couple } } }
    StoryFiles.all(couple).forEach { runCatching { it.delete() } }
    pendingVideos.entries.removeIf { it.value.coupleId == couple }
}

fun Route.goodNewsRoutes() {
    route("/goodnews") {
        get {
            val userId = call.currentUserId()
            goodNewsReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
            val p = findPartner(userId) ?: return@get call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
            call.respond(goodNewsOf(userId, p.coupleId))
        }

        // Ein Video für die nächste Nachricht hochladen (MP4, höchstens 20 Sekunden und 12 MB); es wartet 30 Minuten auf die Nachricht
        post("/video") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
            videoUploads.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val length = call.request.contentLength()
            if (length != null && length > GoodNewsMath.VIDEO_MAX_BYTES) return@post call.newsBad("Das Video ist zu groß (höchstens 12 MB)", HttpStatusCode.PayloadTooLarge)
            val data = readUpTo(call.receiveChannel(), GoodNewsMath.VIDEO_MAX_BYTES)
                ?: return@post call.newsBad("Das Video ist zu groß (höchstens 12 MB)", HttpStatusCode.PayloadTooLarge)
            GoodNewsMath.videoProblem(data)?.let { return@post call.newsBad(it) }
            val now = Instant.now()
            val used = runCatching { OwnPhotoSource(p.coupleId, userId).usedBytes() }.getOrDefault(0L) + storyBytes(p.coupleId, now)
            if (used + data.size > PhotoFiles.quotaBytes) return@post call.newsBad("Euer Speicher ist voll", HttpStatusCode.InsufficientStorage)
            // Ein Video je Person wartet höchstens; ein neues ersetzt das alte
            pendingVideos.entries.removeIf { (id, v) -> (v.userId == userId).also { if (it) StoryFiles.delete(v.coupleId, id) } }
            val id = UUID.randomUUID()
            StoryFiles.write(p.coupleId, id, data)
            pendingVideos[id] = PendingVideo(userId, p.coupleId, data.size, now)
            call.respond(GoodNewsVideoResponse(id.toString()))
        }

        // Eine gute Nachricht teilen: die andere Person bekommt eine Meldung ohne den Text; zählt für den Streak wie eine Berührung
        post {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
            val req = call.receive<GoodNewsRequest>()
            val text = (sanitizeText(req.text, GoodNewsMath.TEXT_MAX) as? TextInput.Ok)?.value
                ?: return@post call.newsBad("Die Nachricht braucht einen Text von höchstens ${GoodNewsMath.TEXT_MAX} Zeichen")
            val mood = req.mood?.takeIf { it.isNotBlank() }
            if (mood != null && mood !in ALLOWED_MOODS) return@post call.newsBad("Unbekannte Stimmung")
            val now = Instant.now()
            val videoId = req.videoId?.let { raw -> runCatching { UUID.fromString(raw) }.getOrNull() ?: return@post call.newsBad("Video nicht gefunden", HttpStatusCode.NotFound) }
            val video = videoId?.let { pendingVideos[it] }
            if (videoId != null && (video == null || video.userId != userId || video.coupleId != p.coupleId || Duration.between(video.at, now) > GoodNewsMath.PENDING_TTL)) {
                return@post call.newsBad("Video nicht gefunden", HttpStatusCode.NotFound)
            }
            goodNewsWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val couple = p.coupleId
            val today = streakToday().atStartOfDay(STREAK_ZONE).toInstant()
            val newsId = videoId ?: UUID.randomUUID()
            val ok = transaction {
                val sent = GoodNews.select { (GoodNews.coupleId eq couple) and (GoodNews.fromId eq userId) and (GoodNews.createdAt greaterEq today) }.count()
                if (sent >= GoodNewsMath.PER_DAY) return@transaction false
                GoodNews.insert {
                    it[GoodNews.id] = EntityID(newsId, GoodNews)
                    it[coupleId] = couple; it[fromId] = userId; it[GoodNews.text] = text; it[GoodNews.mood] = mood; it[createdAt] = now
                    if (video != null) { it[videoBytes] = video.bytes; it[videoExpiresAt] = now.plus(GoodNewsMath.STORY_TTL) }
                }
                true
            }
            if (!ok) return@post call.newsBad("Heute hast du schon ${GoodNewsMath.PER_DAY} gute Nachrichten geteilt", HttpStatusCode.TooManyRequests)
            if (videoId != null) pendingVideos.remove(videoId)
            recordActivity(userId)
            recordEvent(couple, userId, "good_news")
            PushDispatcher.notify(p.partnerId, "good_news", "action" to "new", from = userId)
            call.respond(goodNewsOf(userId, couple))
        }

        route("/{id}") {
            /** Lädt die Nachricht des Paars oder antwortet selbst mit 404. */
            suspend fun ApplicationCall.news(coupleId: UUID): ResultRow? {
                val id = runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
                val row = id?.let { nid -> transaction { GoodNews.select { (GoodNews.id eq nid) and (GoodNews.coupleId eq coupleId) }.singleOrNull() } }
                if (row == null) newsBad("Nachricht nicht gefunden", HttpStatusCode.NotFound)
                return row
            }

            // Geöffnet: die schreibende Person sieht still, dass sie angekommen ist
            post("/read") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
                val row = call.news(p.coupleId) ?: return@post
                goodNewsWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                if (row[GoodNews.fromId] != userId && row[GoodNews.readAt] == null) {
                    val id = row[GoodNews.id].value
                    transaction { GoodNews.update({ GoodNews.id eq id }) { it[readAt] = Instant.now() } }
                    PushDispatcher.notify(p.partnerId, "good_news", "action" to "changed", from = userId)
                }
                call.respond(goodNewsOf(userId, p.coupleId))
            }

            // Die eine Antwort: nur, wer die Nachricht bekommen hat; zählt für den Streak
            post("/reply") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@post call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
                val row = call.news(p.coupleId) ?: return@post
                val mine = row[GoodNews.fromId] == userId
                if (mine) return@post call.newsBad("Diese Nachricht hast du selbst geschrieben", HttpStatusCode.Conflict)
                if (!GoodNewsMath.canReply(mine, row[GoodNews.reply] != null)) return@post call.newsBad("Du hast schon geantwortet", HttpStatusCode.Conflict)
                val text = (sanitizeText(call.receive<GoodNewsReplyRequest>().text, GoodNewsMath.REPLY_MAX) as? TextInput.Ok)?.value
                    ?: return@post call.newsBad("Die Antwort braucht einen Text von höchstens ${GoodNewsMath.REPLY_MAX} Zeichen")
                goodNewsWrites.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
                val id = row[GoodNews.id].value
                val now = Instant.now()
                val updated = transaction {
                    GoodNews.update({ (GoodNews.id eq id) and GoodNews.reply.isNull() }) {
                        it[reply] = text; it[replyAt] = now
                        if (row[GoodNews.readAt] == null) it[readAt] = now
                    }
                }
                if (updated == 0) return@post call.newsBad("Du hast schon geantwortet", HttpStatusCode.Conflict)
                recordActivity(userId)
                recordEvent(p.coupleId, userId, "good_news_reply")
                PushDispatcher.notify(p.partnerId, "good_news", "action" to "reply", from = userId)
                call.respond(goodNewsOf(userId, p.coupleId))
            }

            // Das Video der Story, solange sie läuft (für beide)
            get("/video") {
                val userId = call.currentUserId()
                val p = findPartner(userId) ?: return@get call.newsBad("Du brauchst einen verknüpften Partner für gute Nachrichten")
                videoReads.hit(userId.toString())?.let { call.respondRateLimited(it); return@get }
                val row = call.news(p.coupleId) ?: return@get
                if (!GoodNewsMath.storyActive(row[GoodNews.videoExpiresAt], Instant.now())) return@get call.newsBad("Das Video ist nicht mehr da", HttpStatusCode.Gone)
                val data = StoryFiles.read(p.coupleId, row[GoodNews.id].value) ?: return@get call.newsBad("Das Video ist nicht mehr da", HttpStatusCode.Gone)
                call.response.header(HttpHeaders.CacheControl, "private, no-store")
                call.response.header("X-Content-Type-Options", "nosniff")
                call.respondBytes(data, ContentType("video", "mp4"))
            }
        }
    }
}
