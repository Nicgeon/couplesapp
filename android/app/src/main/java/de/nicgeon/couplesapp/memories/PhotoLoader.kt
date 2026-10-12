package de.nicgeon.couplesapp.memories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import de.nicgeon.couplesapp.core.network.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lädt Fotos vom Backend (mit Anmeldung, darum kein Standard-Bildlader) und hält sie im Arbeitsspeicher und in einem kleinen
 * Datei-Zwischenspeicher. Der Zwischenspeicher liegt im Cache-Ordner der App und wird beim Abmelden geleert.
 */
object PhotoLoader {
    private const val DISK_LIMIT_BYTES = 150L * 1024 * 1024

    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun dir(context: Context) = File(context.cacheDir, "photos").also { it.mkdirs() }

    private fun key(id: String, thumb: Boolean) = id + if (thumb) "_t" else "_f"

    /** [maxSide]: längste Kante in Pixeln, auf die beim Dekodieren verkleinert wird (spart Speicher). */
    suspend fun load(context: Context, api: ApiClient, token: String, id: String, thumb: Boolean, maxSide: Int): Bitmap? {
        val k = key(id, thumb)
        memory.get(k)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = File(dir(context), "$k.jpg")
            val bytes = if (file.isFile) {
                file.setLastModified(System.currentTimeMillis())
                file.readBytes()
            } else {
                val fetched = api.photoBytes(token, id, thumb).getOrNull() ?: return@withContext null
                runCatching { file.writeBytes(fetched); trim(context) }
                fetched
            }
            decode(bytes, maxSide)?.also { memory.put(k, it) }
        }
    }

    private fun decode(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Älteste Dateien löschen, bis der Zwischenspeicher wieder unter dem Limit liegt. */
    private fun trim(context: Context) {
        val files = dir(context).listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= DISK_LIMIT_BYTES) break
            total -= f.length()
            f.delete()
        }
    }

    /** Beim Abmelden: nichts Persönliches auf dem Gerät lassen. */
    fun clear(context: Context) {
        memory.evictAll()
        runCatching { File(context.cacheDir, "photos").deleteRecursively() }
    }
}
