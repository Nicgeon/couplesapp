package de.nicgeon.couplesapp.export

import android.content.Context
import android.os.StatFs
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.ExportException
import de.nicgeon.couplesapp.core.network.ExportSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.time.LocalDate

/** Wo der Export gerade steht (Entwurf „Daten-Export“). */
sealed interface ExportState {
    data object Idle : ExportState
    /** [received] Bytes sind geladen, [total] ist die Schätzung des Servers (0 = unbekannt). */
    data class Building(val received: Long, val total: Long) : ExportState
    data class Done(val file: File, val bytes: Long, val modifiedAt: Long) : ExportState
    /** Mitten im Laden abgebrochen (Verbindung weg): nichts wurde gespeichert. */
    data class Failed(val message: String?) : ExportState
}

/** Reine Rechenhilfen, ohne Android (getestet). */
object ExportMath {
    /** Wartezeit bis zum nächsten Export als Text-Teile: Stunden und Minuten (Minuten aufgerundet), mindestens eine Minute. */
    fun waitParts(seconds: Long): Pair<Int, Int> {
        val minutes = ((seconds.coerceAtLeast(1) + 59) / 60).toInt()
        return minutes / 60 to minutes % 60
    }

    /** Fortschritt 0..1; ohne Schätzung null (unbestimmt). Nie ganz voll, solange die Datei noch lädt. */
    fun progress(received: Long, total: Long): Float? = if (total <= 0) null else (received.toFloat() / total).coerceIn(0f, 0.99f)

    /** Wie viel Platz fehlt, damit [needed] Bytes (mit einem Puffer) auf das Handy passen; 0 = reicht. */
    fun missingBytes(needed: Long, free: Long): Long {
        val withBuffer = needed + needed / 10 + 8L * 1024 * 1024
        return (withBuffer - free).coerceAtLeast(0)
    }

    fun fileName(date: LocalDate) = "couplesapp-export-$date.zip"
}

/**
 * Hält den Export am Leben, auch wenn man die Seite verlässt: lädt die ZIP-Datei in den Zwischenspeicher (nie ins Netz oder auf den Server zurück),
 * merkt sich die fertige Datei bis man sie speichert, teilt oder entfernt, und wird beim Abmelden geleert.
 */
class ExportController(private val context: Context, private val scope: CoroutineScope, private val api: () -> ApiClient, private val token: () -> String?) {
    var state by mutableStateOf<ExportState>(ExportState.Idle)
        private set
    var summary by mutableStateOf<ExportSummary?>(null)
        private set
    private var job: Job? = null

    private val dir: File get() = File(context.cacheDir, "export")

    /** Eine schon fertige Datei aus einem früheren Start wiederfinden (der Zwischenspeicher bleibt, solange Android ihn nicht räumt). */
    fun restore() {
        if (state is ExportState.Building) return
        val file = dir.listFiles { f -> f.isFile && f.name.endsWith(".zip") }?.maxByOrNull { it.lastModified() }
        state = if (file != null) ExportState.Done(file, file.length(), file.lastModified()) else if (state is ExportState.Done) ExportState.Idle else state
    }

    /** Größe und Sperre vom Server holen; null bei Fehler (offline): die Karte zeigt dann nur den Knopf. */
    suspend fun loadSummary() {
        val t = token() ?: return
        api().exportSummary(t).onSuccess { summary = it }
    }

    fun freeBytes(): Long = runCatching { StatFs(context.cacheDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /**
     * Startet den Export. Kommt der Server nicht an (falsches Passwort, zu früh, ausgelastet), steht der Fehler im Rückgabewert und der Zustand bleibt
     * [ExportState.Idle]; sonst null und der Export läuft im Hintergrund weiter ([state]).
     */
    suspend fun start(password: String, photos: Boolean): ExportException? {
        val t = token() ?: return ExportException(ExportException.Kind.FAILED)
        val expected = (summary?.let { if (photos) it.estimateBytes else it.estimateBytesWithoutPhotos } ?: 0L)
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, ExportMath.fileName(LocalDate.now()))
        val part = File(dir, target.name + ".part")
        val answered = CompletableDeferred<ExportException?>()
        state = ExportState.Building(0, expected)
        job = scope.launch {
            val result = api().downloadExport(t, password, photos, part, onStarted = { answered.complete(null) }, onProgress = { state = ExportState.Building(it, expected) })
            result.onSuccess { bytes ->
                if (part.renameTo(target)) state = ExportState.Done(target, bytes, target.lastModified()).also { answered.complete(null) }
                else { part.delete(); state = ExportState.Failed(null); answered.complete(null) }
            }.onFailure { e ->
                part.delete()
                val ex = e as? ExportException ?: ExportException(ExportException.Kind.FAILED, 0, e.message)
                if (answered.isCompleted) {
                    // Mitten im Laden abgebrochen
                    state = ExportState.Failed(ex.message)
                } else {
                    state = ExportState.Idle
                    if (ex.kind == ExportException.Kind.TOO_SOON) summary = summary?.copy(retryAfterSec = ex.retryAfterSec)
                    answered.complete(ex)
                }
            }
        }
        return answered.await()
    }

    /** Abbrechen: das Laden endet, die Teildatei wird gelöscht (der Server zählt den Versuch nicht, wenn die Verbindung abbricht). */
    fun cancel() {
        job?.cancel()
        dir.listFiles()?.forEach { if (it.name.endsWith(".part")) it.delete() }
        state = ExportState.Idle
    }

    /** Die fertige Datei aus der App entfernen. */
    fun discard() {
        dir.listFiles()?.forEach { it.delete() }
        state = ExportState.Idle
    }

    fun failureDismissed() { if (state is ExportState.Failed) state = ExportState.Idle }

    /** Beim Abmelden: nichts von den Daten des Paars bleibt auf dem Gerät. */
    fun clear() {
        job?.cancel()
        dir.deleteRecursively()
        summary = null
        state = ExportState.Idle
    }

    fun errorText(e: ExportException): String = when (e.kind) {
        ExportException.Kind.WRONG_PASSWORD -> t(R.string.export_err_password)
        ExportException.Kind.TOO_SOON -> t(R.string.export_soon_text, waitText(e.retryAfterSec))
        ExportException.Kind.BUSY -> t(R.string.export_err_busy)
        ExportException.Kind.FAILED -> t(R.string.export_err_conn)
    }

    companion object {
        fun waitText(seconds: Long): String {
            val (h, m) = ExportMath.waitParts(seconds)
            return if (h > 0) t(R.string.export_wait_hm, h, m) else t(R.string.export_wait_m, m)
        }
    }
}
