package de.nicgeon.couplesapp.update

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.userMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

/** Was der Server an App mitbringt ([version] null: keine, z. B. ein selbst gebautes Image ohne APK). */
@Serializable
data class AppUpdateInfo(val version: String? = null, val size: Long = 0, val sha256: String = "")

/** Reine Regeln (getestet): Versionen vergleichen, Fortschritt, wann wieder gefragt wird. */
object AppVersions {
    private val SEMVER = Regex("""^\s*v?(\d{1,4})\.(\d{1,4})\.(\d{1,4})(?:-([0-9A-Za-z.]+))?\s*$""")
    private val BETA = Regex("""beta\.(\d{1,2})""")

    /** „0.5.1“ → (0, 5, 1); der Anhang („-beta.2“) zählt hier nicht, Unlesbares ist null. */
    fun parse(v: String?): List<Int>? = v?.let { SEMVER.find(it) }?.destructured?.let { (a, b, c, _) -> listOf(a.toInt(), b.toInt(), c.toInt()) }

    /**
     * Rang des Anhangs (Semantic Versioning): eine stabile Version (ohne Anhang) steht über allen Vorversionen derselben Nummer, Vorversionen
     * zählen nach ihrer Nummer (`-beta.1` < `-beta.2`). Jeder andere Anhang (`-dev` der selbst gebauten App) ist null.
     */
    fun rank(v: String?): Int? {
        val suffix = v?.let { SEMVER.find(it) }?.groupValues?.get(4) ?: return null
        if (suffix.isEmpty()) return Int.MAX_VALUE
        return BETA.matchEntire(suffix)?.groupValues?.get(1)?.toInt()
    }

    /**
     * Ist [remote] neuer als [local]? Unlesbare Versionen nie, und eine selbst gebaute App (`0.0.0-dev`) bekommt nie ein Angebot (sie ließe
     * sich mit anderem Schlüssel ohnehin nicht überinstallieren). 1.1.0-beta.2 ist neuer als 1.1.0-beta.1, 1.1.0 neuer als beide.
     */
    fun isNewer(remote: String?, local: String?): Boolean {
        val r = parse(remote) ?: return false
        val l = parse(local) ?: return false
        val rr = rank(remote) ?: return false
        val lr = rank(local) ?: return false
        for (i in 0..2) if (r[i] != l[i]) return r[i] > l[i]
        return rr > lr
    }

    /** Fortschritt 0..1, nie ganz voll, solange noch geladen wird; ohne bekannte Größe null. */
    fun progress(received: Long, total: Long): Float? = if (total <= 0) null else (received.toFloat() / total).coerceIn(0f, 0.99f)

    /** Höchstens alle sechs Stunden beim Server nachfragen (beim Start und beim Zurückkehren in die App), von Hand jederzeit. */
    const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
    fun due(lastCheck: Long, now: Long): Boolean = lastCheck == 0L || now - lastCheck >= CHECK_EVERY_MS || now < lastCheck

    /** Die Karte auf der Startseite zeigt sich, solange eine neuere Version da ist und genau diese nicht weggeklickt wurde. */
    fun showCard(available: AppUpdateInfo?, dismissed: String?): Boolean = available?.version != null && available.version != dismissed
}

/** Wo die Aktualisierung gerade steht. */
sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    /** [received] Bytes von [total] sind geladen. */
    data class Loading(val received: Long, val total: Long) : UpdatePhase
    /** Die Datei liegt geprüft bereit; Android fragt beim Installieren noch einmal nach. */
    data class Ready(val file: File) : UpdatePhase
    /** Android braucht die Erlaubnis „Unbekannte Apps installieren“ für diese App; danach noch einmal tippen. */
    data object NeedsPermission : UpdatePhase
    data class Failed(val message: String) : UpdatePhase
}

/**
 * Die Aktualisierung in der App: fragt den eigenen Server, ob er eine neuere APK mitbringt (das Release legt sie ins Server-Image, `GET /app/update`), lädt
 * sie in den Zwischenspeicher, prüft Größe und SHA-256 und übergibt sie dem Paket-Installer von Android. Android installiert nur über die bestehende App,
 * wenn die neue mit demselben Schlüssel signiert ist; installiert wird nie ohne Bestätigung der Person.
 */
class UpdateController(
    private val context: Context, private val scope: CoroutineScope, private val api: () -> ApiClient, private val token: () -> String?,
    private val localVersion: String, private val loadDismissed: suspend () -> String?, private val saveDismissed: suspend (String) -> Unit
) {
    /** Die neuere Version, die der Server anbietet; null = aktuell oder unbekannt. */
    var available by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var phase by mutableStateOf<UpdatePhase>(UpdatePhase.Idle)
        private set
    /** Die Version, deren Karte auf der Startseite weggeklickt wurde (gilt auf diesem Gerät, auch über das Abmelden hinaus). */
    var dismissed by mutableStateOf<String?>(null)
        private set
    /** Ob die letzte Nachfrage geklappt hat (für „Du hast die neueste Version“ in Über). */
    var checkedOk by mutableStateOf(false)
        private set
    private var lastCheck = 0L
    private var job: Job? = null

    private val dir: File get() = File(context.cacheDir, "update")

    init {
        scope.launch { dismissed = runCatching { loadDismissed() }.getOrNull() }
    }

    /** Beim Server nachfragen; ohne [force] höchstens alle sechs Stunden. */
    fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && !AppVersions.due(lastCheck, now)) return
        val t = token() ?: return
        lastCheck = now
        scope.launch {
            api().appUpdate(t).onSuccess { info ->
                checkedOk = true
                available = info.takeIf { AppVersions.isNewer(it.version, localVersion) }
                if (available == null) cleanup()
            }.onFailure { checkedOk = false }
        }
    }

    fun dismiss() {
        val v = available?.version ?: return
        dismissed = v
        scope.launch { runCatching { saveDismissed(v) } }
    }

    /** Laden (oder die schon geladene Datei nehmen) und installieren. */
    fun start(activity: Context) {
        val info = available ?: return
        val version = info.version ?: return
        if (phase is UpdatePhase.Loading) return
        val file = File(dir, "CouplesApp-$version.apk")
        if (file.isFile && file.length() == info.size) { phase = UpdatePhase.Ready(file); install(activity, file); return }
        val t = token() ?: return
        job = scope.launch {
            phase = UpdatePhase.Loading(0, info.size)
            val result = withContext(Dispatchers.IO) {
                dir.mkdirs()
                dir.listFiles()?.forEach { if (it.name != file.name) it.delete() }
                val part = File(dir, file.name + ".part")
                api().downloadAppUpdate(t, part) { received -> phase = UpdatePhase.Loading(received, info.size) }.mapCatching { size ->
                    check(size == info.size) { t(R.string.update_error_size) }
                    check(sha256(part).equals(info.sha256, ignoreCase = true)) { t(R.string.update_error_checksum) }
                    check(part.renameTo(file)) { t(R.string.update_error_save) }
                    file
                }.onFailure { part.delete() }
            }
            result.onSuccess { phase = UpdatePhase.Ready(it); install(activity, it) }
                .onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) phase = UpdatePhase.Failed(e.message ?: e.userMessage()) }
        }
    }

    /** Übergibt die Datei dem Installer; fehlt die Erlaubnis, öffnet es die Einstellung dafür. */
    fun install(activity: Context, file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            phase = UpdatePhase.NeedsPermission
            runCatching {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        phase = UpdatePhase.Ready(file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activity.startActivity(intent) }.onFailure { phase = UpdatePhase.Failed(t(R.string.update_error_install)) }
    }

    /** Nach der Erlaubnis oder einem Fehler wieder von vorn. */
    fun reset() { if (phase !is UpdatePhase.Loading) phase = UpdatePhase.Idle }

    /** Abmelden: nichts mehr anbieten, geladene Dateien bleiben nicht liegen. */
    fun clear() {
        job?.cancel(); available = null; phase = UpdatePhase.Idle; lastCheck = 0L; checkedOk = false
        cleanup()
    }

    private fun cleanup() { runCatching { dir.listFiles()?.forEach { it.delete() } } }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
