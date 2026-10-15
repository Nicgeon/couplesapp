package de.nicgeon.couplesapp.export

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportMathTest {
    @Test
    fun `Wartezeit in Stunden und Minuten, Minuten aufgerundet`() {
        assertEquals(24 to 0, ExportMath.waitParts(86_400))
        assertEquals(23 to 12, ExportMath.waitParts(23 * 3600 + 11 * 60 + 5))
        assertEquals(0 to 8, ExportMath.waitParts(8 * 60))
        assertEquals(0 to 1, ExportMath.waitParts(1))
        assertEquals(0 to 1, ExportMath.waitParts(0))
    }

    @Test
    fun `Fortschritt ohne Schaetzung ist unbestimmt, nie ganz voll`() {
        assertNull(ExportMath.progress(100, 0))
        assertEquals(0.5f, ExportMath.progress(50, 100)!!, 0.001f)
        assertEquals(0.99f, ExportMath.progress(500, 100)!!, 0.001f)
        assertEquals(0f, ExportMath.progress(0, 100)!!, 0.001f)
    }

    @Test
    fun `fehlender Platz mit Puffer`() {
        val mb = 1024L * 1024
        assertEquals(0L, ExportMath.missingBytes(100 * mb, 500 * mb))
        assertEquals(0L, ExportMath.missingBytes(0, 9 * mb))
        // 200 MB brauchen 200 + 20 (10 %) + 8 MB Puffer
        assertEquals(28 * mb, ExportMath.missingBytes(200 * mb, 200 * mb))
        assertTrue(ExportMath.missingBytes(218 * mb, 50 * mb) > 180 * mb)
    }

    @Test
    fun `Dateiname mit Datum, wie auf dem Server`() {
        assertEquals("couplesapp-export-2026-10-15.zip", ExportMath.fileName(LocalDate.of(2026, 10, 15)))
    }

    private fun keys(path: String): Set<String> {
        val file = listOf("src/main/res/$path", "app/src/main/res/$path").map(::File).first { it.exists() }
        return Regex("<(?:string|plurals) name=\"(export_\\w+)\"").findAll(file.readText()).map { it.groupValues[1] }.toSet()
    }

    @Test
    fun `alle Export-Texte gibt es auf deutsch und englisch`() {
        val de = keys("values-de/strings.xml")
        val en = keys("values/strings.xml")
        assertTrue(de.size > 50)
        assertEquals("nur in de: ${de - en}, nur in en: ${en - de}", emptySet<String>(), (de - en) + (en - de))
    }
}
