package de.nicgeon.couplesapp.memories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Ein zum Hochladen vorbereitetes Foto: JPEG ohne Metadaten, plus die Aufnahmezeit (falls bekannt). */
class PreparedPhoto(val jpeg: ByteArray, val takenAtIso: String?)

/**
 * Bereitet ein gewähltes Foto vor: richtig drehen (EXIF-Ausrichtung), auf höchstens 2560 px verkleinern, als JPEG kodieren.
 * Das Gerät sendet so nie die Original-Metadaten (Standort); die Aufnahmezeit wird gesondert und freiwillig mitgegeben.
 */
object PhotoPrep {
    private const val MAX_SIDE = 2560
    private const val MAX_BYTES = 12 * 1024 * 1024

    suspend fun prepare(context: Context, uri: Uri): PreparedPhoto? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                ?: return@runCatching null

            var orientation = ExifInterface.ORIENTATION_NORMAL
            var taken: String? = null
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                taken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let(::parseExifTime)
            }

            var bitmap = rotated(decoded, orientation)
            val longEdge = maxOf(bitmap.width, bitmap.height)
            if (longEdge > MAX_SIDE) {
                val k = MAX_SIDE.toFloat() / longEdge
                bitmap = Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt().coerceAtLeast(1), (bitmap.height * k).toInt().coerceAtLeast(1), true)
            }
            var quality = 85
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 10
            } while (bytes.size > MAX_BYTES && quality > 40)
            PreparedPhoto(bytes, taken)
        }.getOrNull()
    }

    private fun rotated(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /** EXIF-Zeit ("2026:10:01 18:30:00", Ortszeit des Geräts) als ISO-Zeitpunkt. */
    internal fun parseExifTime(value: String): String? = runCatching {
        LocalDateTime.parse(value.trim(), DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")).atZone(ZoneId.systemDefault()).toInstant().toString()
    }.getOrNull()
}
