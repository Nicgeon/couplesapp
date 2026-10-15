package com.couplesapp.export

import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Schreibt den Export als ZIP in einen Strom, ohne ihn vorher ganz im Speicher zu halten: die JSON-Dateien zuerst, dann ein Foto nach dem anderen. */
object ExportZip {
    /**
     * [readPhoto] liefert die entschlüsselten Bytes eines Fotos oder null, wenn die Datei fehlt (dann steht sie in `photos/missing.txt`).
     * Fotos sind schon komprimiert und werden nur abgelegt. Gibt zurück, wie viele Fotos tatsächlich in der Datei gelandet sind.
     */
    fun write(out: OutputStream, bundle: ExportBundle, includePhotos: Boolean, readPhoto: (ExportPhoto) -> ByteArray?): Int {
        val zip = ZipOutputStream(out)
        var written = 0
        try {
            zip.setLevel(Deflater.DEFAULT_COMPRESSION)
            val files = if (includePhotos) bundle.files else bundle.files.filterNot { it.first.startsWith("photos/") }
            // Ohne Fotos bleibt der Index weg, der sonst auf nicht vorhandene Dateien zeigt
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            if (includePhotos) {
                zip.setLevel(Deflater.NO_COMPRESSION)
                val missing = ArrayList<String>()
                bundle.photos.forEach { photo ->
                    val bytes = readPhoto(photo)
                    if (bytes == null) {
                        missing += photo.path
                    } else {
                        zip.putNextEntry(ZipEntry(photo.path))
                        zip.write(bytes)
                        zip.closeEntry()
                        written++
                    }
                }
                if (missing.isNotEmpty()) {
                    zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                    zip.putNextEntry(ZipEntry("photos/missing.txt"))
                    zip.write(("Diese Fotos waren auf dem Server nicht lesbar / These photos could not be read on the server:\n" + missing.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
        } finally {
            zip.finish()
        }
        return written
    }

    /** Dateiname des Downloads, mit Datum. */
    fun fileName(date: java.time.LocalDate) = "couplesapp-export-$date.zip"
}
