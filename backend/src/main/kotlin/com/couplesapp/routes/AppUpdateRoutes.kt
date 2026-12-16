package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest
import java.time.Duration

/**
 * Die App-Aktualisierung über den eigenen Server: Das Release legt die signierte APK mit ins (private) Server-Image (`/app/app-dist`, siehe
 * `.github/workflows/release.yml`), und die App fragt hier, ob es eine neuere Version gibt. So braucht die App keinen Schlüssel für das private Repo, und sie
 * bekommt nie eine Version, die neuer ist als der Server, mit dem sie spricht. Wer selbst baut, legt eine APK `CouplesApp-<x.y.z>.apk` in [APP_DIST_DIR].
 */
object AppDist {
    private val NAME = Regex("""CouplesApp-(\d{1,4})\.(\d{1,4})\.(\d{1,4})(?:-beta\.(\d{1,2}))?\.apk""")

    /** Eine Version nach Semantic Versioning; [beta] null = stabil (steht über allen Vorversionen derselben Nummer). Vergleichbar. */
    data class Version(val major: Int, val minor: Int, val patch: Int, val beta: Int? = null) : Comparable<Version> {
        override fun compareTo(other: Version) = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch }, { it.beta ?: Int.MAX_VALUE })
        override fun toString() = "$major.$minor.$patch" + (beta?.let { "-beta.$it" } ?: "")
    }

    data class Apk(val file: File, val version: Version, val size: Long, val sha256: String)

    /** Die Version aus dem Dateinamen `CouplesApp-1.1.0.apk` oder `CouplesApp-1.1.0-beta.2.apk`; andere Namen zählen nicht. */
    fun versionOf(fileName: String): Version? =
        NAME.matchEntire(fileName)?.destructured?.let { (a, b, c, beta) -> Version(a.toInt(), b.toInt(), c.toInt(), beta.toIntOrNull()) }

    /** Von mehreren APKs gilt die mit der höchsten Version. */
    fun newest(names: List<String>): String? = names.mapNotNull { n -> versionOf(n)?.let { n to it } }.maxByOrNull { it.second }?.first

    /** Die Prüfsumme aus der Datei daneben (`….apk.sha256`, Ausgabe von `sha256sum`), sonst selbst gerechnet. */
    internal fun sha256Of(file: File): String {
        val side = File(file.parentFile, file.name + ".sha256")
        side.takeIf { it.isFile && it.length() < 1_000 }?.readText()?.trim()?.substringBefore(' ')?.lowercase()
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }?.let { return it }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Volatile private var cached: Pair<Long, Apk?>? = null

    /** Die neueste APK im Verzeichnis; das Ergebnis gilt fünf Minuten, damit eine von Hand abgelegte Datei ohne Neustart erscheint. */
    fun current(dir: File = File(System.getenv("APP_DIST_DIR")?.takeIf { it.isNotBlank() } ?: DEFAULT_DIR), now: Long = System.currentTimeMillis()): Apk? {
        cached?.let { (at, apk) -> if (now - at < CACHE_MS && (apk == null || apk.file.isFile)) return apk }
        val apk = runCatching {
            val names = dir.listFiles()?.filter { it.isFile }?.map { it.name } ?: emptyList()
            newest(names)?.let { name ->
                val file = File(dir, name)
                Apk(file, versionOf(name)!!, file.length(), sha256Of(file))
            }
        }.getOrNull()
        cached = now to apk
        return apk
    }

    internal fun resetCache() { cached = null }

    const val DEFAULT_DIR = "/app/app-dist"
    private const val CACHE_MS = 5 * 60 * 1000L
}

/** [version] null: der Server hat keine APK dabei (selbst gebaut ohne APK). */
@Serializable data class AppUpdateDto(val version: String? = null, val size: Long = 0, val sha256: String = "")

/** Herunterladen ist groß: wenige Male je Stunde genügen (ein Abbruch darf wiederholt werden). */
private val apkLimiter = RateLimiter(6, Duration.ofHours(1))

fun Route.appUpdateRoutes() {
    route("/app/update") {
        get {
            val apk = AppDist.current()
            call.respond(if (apk == null) AppUpdateDto() else AppUpdateDto(apk.version.toString(), apk.size, apk.sha256))
        }

        get("/apk") {
            val userId = call.currentUserId()
            val apk = AppDist.current() ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("Keine App-Version auf dem Server"))
            apkLimiter.hit(userId.toString())?.let { return@get call.respondRateLimited(it) }
            call.response.header(
                HttpHeaders.ContentDisposition,
                ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, apk.file.name).toString()
            )
            call.response.header("X-Content-SHA256", apk.sha256)
            call.respondFile(apk.file)
        }
    }
}
