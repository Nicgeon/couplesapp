package de.nicgeon.couplesapp.goodnews

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Duration
import kotlin.coroutines.resume

/**
 * Video-Stories der guten Nachrichten: aufnehmen lässt die Kamera-App (ohne Kamera-Recht der App, über [RecordStory]), auswählen die Galerie.
 * [StoryVideo.prepare] kürzt auf höchstens 20 Sekunden und verkleinert auf 720p (kurze Seite) mit etwa 2,5 Mbit/s, damit eine Story um 6 MB groß ist.
 * Geladene Stories liegen nur im Zwischenspeicher und werden nach 25 Stunden weggeräumt.
 */
object StoryVideo {
    const val SHORT_SIDE = 720
    private const val VIDEO_BITRATE = 2_500_000

    /** Ordner für die Aufnahme der Kamera-App und das verkleinerte Video (FileProvider-Pfad `story`). */
    fun workDir(context: Context): File = File(context.cacheDir, "story").apply { mkdirs() }

    /** Eine neue Zieldatei für die Kamera-App samt Adresse, die sie beschreiben darf. */
    fun captureTarget(context: Context): Pair<File, Uri> {
        val file = File(workDir(context), "capture-${System.currentTimeMillis()}.mp4")
        return file to FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Zielgröße mit kurzer Seite [SHORT_SIDE] (gerade Zahlen); null, wenn das Video schon klein genug ist. Rein, getestet. */
    fun targetSize(width: Int, height: Int, rotation: Int): Pair<Int, Int>? {
        if (width <= 0 || height <= 0) return null
        val (w, h) = if (rotation == 90 || rotation == 270) height to width else width to height
        val short = minOf(w, h)
        if (short <= SHORT_SIDE) return null
        val scale = SHORT_SIDE.toDouble() / short
        fun even(v: Double) = (Math.round(v / 2.0) * 2).toInt()
        return even(w * scale) to even(h * scale)
    }

    /** Länge, Breite, Höhe und Drehung eines Videos; null, wenn Android es nicht lesen kann. */
    private fun probe(context: Context, uri: Uri): IntArray? = runCatching {
        // Erst ab Android 10 AutoCloseable, deshalb von Hand freigeben
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            intArrayOf(
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull() ?: 0,
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            )
        } finally {
            r.release()
        }
    }.getOrNull()

    /** Das erste Bild eines Videos als Standbild (Vorschau vor dem Abspielen); null, wenn es sich nicht lesen lässt. */
    fun poster(file: File): android.graphics.Bitmap? = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            r.getFrameAtTime(0)
        } finally {
            r.release()
        }
    }.getOrNull()

    /**
     * Kürzt [uri] auf [maxSeconds] und verkleinert es; liefert die fertige MP4-Datei im Zwischenspeicher. Läuft auf dem Hauptthread
     * (Transformer braucht einen Looper), die Arbeit selbst macht Media3 im Hintergrund.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    suspend fun prepare(context: Context, uri: Uri, maxSeconds: Int): Result<File> = withContext(Dispatchers.Main) {
        val info = withContext(Dispatchers.IO) { probe(context, uri) } ?: return@withContext Result.failure(IllegalArgumentException("unreadable"))
        val out = File(workDir(context), "story-${System.currentTimeMillis()}.mp4")
        val item = MediaItem.Builder().setUri(uri)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(maxSeconds * 1000L).build())
            .build()
        val effects = targetSize(info[1], info[2], info[3])?.let { (w, h) ->
            Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT)))
        } ?: Effects.EMPTY
        val edited = EditedMediaItem.Builder(item).setEffects(effects).build()
        val encoders = DefaultEncoderFactory.Builder(context.applicationContext)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VIDEO_BITRATE).build())
            .build()
        suspendCancellableCoroutine { cont ->
            val transformer = Transformer.Builder(context.applicationContext)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoders)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(Result.success(out))
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        out.delete()
                        if (cont.isActive) cont.resume(Result.failure(exportException))
                    }
                })
                .build()
            // Transformer darf nur auf seinem Thread (hier dem Hauptthread) abgebrochen werden
            cont.invokeOnCancellation { android.os.Handler(android.os.Looper.getMainLooper()).post { runCatching { transformer.cancel() }; out.delete() } }
            transformer.start(edited, out.absolutePath)
        }
    }

    /** Länge eines fertigen Videos in ganzen Sekunden (aufgerundet, mindestens 1); 0, wenn es sich nicht lesen lässt. */
    fun seconds(file: File): Int = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (ms <= 0) 0 else ((ms + 999) / 1000).toInt().coerceAtLeast(1)
        } finally {
            r.release()
        }
    }.getOrDefault(0)

    /** Ordner der geladenen Stories. */
    private fun cacheDir(context: Context): File = File(context.cacheDir, "stories").apply { mkdirs() }

    fun cached(context: Context, id: String): File = File(cacheDir(context), "${id.filter { it.isLetterOrDigit() || it == '-' }}.mp4")

    /** Räumt geladene Stories und Arbeitsdateien weg, die älter als 25 Stunden sind (die Story selbst läuft 24). */
    fun sweep(context: Context, now: Long = System.currentTimeMillis()) {
        val limit = Duration.ofHours(25).toMillis()
        listOf(cacheDir(context), workDir(context)).forEach { dir ->
            dir.listFiles()?.forEach { f -> if (now - f.lastModified() > limit) f.delete() }
        }
    }
}

/** Aufnahme über die Kamera-App: höchstens [StoryVideo]-Sekunden, in die übergebene Datei; die App selbst braucht kein Kamera-Recht. */
class RecordStory(private val maxSeconds: Int) : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri): Intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
        .putExtra(MediaStore.EXTRA_OUTPUT, input)
        .putExtra(MediaStore.EXTRA_DURATION_LIMIT, maxSeconds)
        .putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1)
        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)

    override fun parseResult(resultCode: Int, intent: Intent?): Boolean = resultCode == android.app.Activity.RESULT_OK
}
