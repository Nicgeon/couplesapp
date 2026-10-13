package com.couplesapp.photos

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/** Ergebnis der Aufbereitung: neu kodierte Bilder ohne Metadaten. */
class ProcessedImage(val jpeg: ByteArray, val thumb: ByteArray, val width: Int, val height: Int)

class InvalidImageException(message: String) : Exception(message)

/**
 * Prüft ein hochgeladenes Bild und kodiert es neu: Dadurch verschwinden EXIF und Standort, kaputte oder getarnte Dateien
 * fallen durch, und Größe und Speicherbedarf sind begrenzt. Erlaubt sind JPEG und PNG (die App wandelt andere Formate vorher um).
 */
object ImageProcessing {
    const val MAX_LONG_EDGE = 2560
    const val THUMB_LONG_EDGE = 480
    /** Schutz vor „Dekompressionsbomben“: kleine Datei, riesige Pixelzahl */
    const val MAX_PIXELS = 24_000_000L

    /** Höchstens zwei Bilder gleichzeitig dekodieren (jedes belegt bis ~100 MB Arbeitsspeicher). */
    private val decodeSlots = java.util.concurrent.Semaphore(2)

    fun process(data: ByteArray): ProcessedImage {
        decodeSlots.acquire()
        try { return processLocked(data) } finally { decodeSlots.release() }
    }

    private fun processLocked(data: ByteArray): ProcessedImage {
        val image = readChecked(data)
        val full = scaleDown(image, MAX_LONG_EDGE)
        val thumb = scaleDown(image, THUMB_LONG_EDGE)
        return ProcessedImage(encodeJpeg(full, 0.85f), encodeJpeg(thumb, 0.8f), full.width, full.height)
    }

    private fun readChecked(data: ByteArray): BufferedImage {
        val stream = ImageIO.createImageInputStream(ByteArrayInputStream(data)) ?: throw InvalidImageException("Kein Bild")
        stream.use {
            val readers = ImageIO.getImageReaders(it)
            if (!readers.hasNext()) throw InvalidImageException("Kein Bild")
            val reader = readers.next()
            try {
                val format = reader.formatName.lowercase()
                if (format != "jpeg" && format != "png") throw InvalidImageException("Nur JPEG und PNG")
                // Metadaten-Blöcke (z. B. komprimierte PNG-Textchunks) werden gar nicht erst gelesen
                reader.setInput(it, true, true)
                val w = reader.getWidth(0)
                val h = reader.getHeight(0)
                if (w <= 0 || h <= 0 || w.toLong() * h > MAX_PIXELS) throw InvalidImageException("Bild zu groß")
                return reader.read(0) ?: throw InvalidImageException("Kein Bild")
            } catch (e: InvalidImageException) {
                throw e
            } catch (e: Exception) {
                throw InvalidImageException("Bild nicht lesbar")
            } finally {
                reader.dispose()
            }
        }
    }

    private fun scaleDown(src: BufferedImage, longEdge: Int): BufferedImage {
        val scale = minOf(1.0, longEdge.toDouble() / maxOf(src.width, src.height))
        val w = maxOf(1, (src.width * scale).toInt())
        val h = maxOf(1, (src.height * scale).toInt())
        // RGB ohne Alphakanal; transparente Flächen werden weiß
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.color = Color.WHITE
            g.fillRect(0, 0, w, h)
            g.drawImage(src, 0, 0, w, h, null)
        } finally {
            g.dispose()
        }
        return out
    }

    private fun encodeJpeg(image: BufferedImage, quality: Float): ByteArray {
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val params = writer.defaultWriteParam.apply {
            compressionMode = ImageWriteParam.MODE_EXPLICIT
            compressionQuality = quality
        }
        val out = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(out).use { ios ->
            writer.output = ios
            // Keine Metadaten schreiben: IIOImage ohne Metadata
            writer.write(null, IIOImage(image, null, null), params)
        }
        writer.dispose()
        return out.toByteArray()
    }
}
