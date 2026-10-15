package com.couplesapp

import com.couplesapp.export.ExportBuilder
import com.couplesapp.export.ExportBundle
import com.couplesapp.export.ExportPhoto
import com.couplesapp.export.ExportZip
import com.couplesapp.security.RateLimiter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExportTest {
    private val photoA = ExportPhoto(UUID.fromString("11111111-2222-3333-4444-555555555555"), "photos/2026-10/2026-10-12_11111111.jpg", 3)
    private val photoB = ExportPhoto(UUID.fromString("aaaaaaaa-2222-3333-4444-555555555555"), "photos/2026-10/2026-10-13_aaaaaaaa.jpg", 4)
    private val bundle = ExportBundle(
        files = listOf("account.json" to "{\"a\":1}", "photos/index.json" to "[]", "README.txt" to "hallo ü"),
        photos = listOf(photoA, photoB), coupleId = UUID.randomUUID()
    )

    private fun entries(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) { val e = z.nextEntry ?: break; out[e.name] = z.readBytes() }
        }
        return out
    }

    @Test
    fun `ZIP enthaelt JSON-Dateien und Fotos, Umlaute bleiben`() {
        val out = ByteArrayOutputStream()
        val n = ExportZip.write(out, bundle, includePhotos = true) { byteArrayOf(1, 2, 3) }
        val e = entries(out.toByteArray())
        assertEquals(2, n)
        assertEquals(setOf("account.json", "photos/index.json", "README.txt", photoA.path, photoB.path), e.keys)
        assertEquals("hallo ü", String(e.getValue("README.txt"), Charsets.UTF_8))
        assertEquals(listOf<Byte>(1, 2, 3), e.getValue(photoA.path).toList())
    }

    @Test
    fun `ohne Fotos fehlen die Bilder und der Index`() {
        val out = ByteArrayOutputStream()
        var reads = 0
        val n = ExportZip.write(out, bundle, includePhotos = false) { reads++; byteArrayOf(1) }
        assertEquals(0, n)
        assertEquals(0, reads)
        assertEquals(setOf("account.json", "README.txt"), entries(out.toByteArray()).keys)
    }

    @Test
    fun `ein nicht lesbares Foto stoppt den Export nicht und steht in missing-txt`() {
        val out = ByteArrayOutputStream()
        val n = ExportZip.write(out, bundle, includePhotos = true) { if (it == photoA) null else byteArrayOf(9) }
        val e = entries(out.toByteArray())
        assertEquals(1, n)
        assertFalse(photoA.path in e.keys)
        assertTrue(photoB.path in e.keys)
        assertTrue(String(e.getValue("photos/missing.txt")).contains(photoA.path))
    }

    @Test
    fun `Fotopfad nach Monat mit Datum und Kurz-ID`() {
        val id = UUID.fromString("deadbeef-0000-0000-0000-000000000000")
        assertEquals("photos/2026-03/2026-03-09_deadbeef.jpg", ExportBuilder.photoPath(Instant.parse("2026-03-09T23:59:00Z"), id))
    }

    @Test
    fun `README gibt es deutsch und englisch, ohne Partner kurz`() {
        val de = ExportBuilder.readme("de", paired = true)
        val en = ExportBuilder.readme("en", paired = true)
        assertTrue(de.contains("Gutscheine") && de.contains("moods.json"))
        assertTrue(en.contains("vouchers") && en.contains("moods.json"))
        assertFalse(ExportBuilder.readme("de", paired = false).contains("moods.json"))
    }

    @Test
    fun `Dateiname mit Datum`() {
        assertEquals("couplesapp-export-2026-10-15.zip", ExportZip.fileName(LocalDate.of(2026, 10, 15)))
    }

    @Test
    fun `ein Export alle 24 Stunden, ein Abbruch gibt den Platz zurueck`() {
        var now = 0L
        val limiter = RateLimiter(1, Duration.ofHours(24)) { now }
        assertEquals(null, limiter.hit("u"))
        now += Duration.ofHours(23).toMillis()
        val wait = limiter.hit("u")
        assertTrue(wait != null && wait in 3500..3600)
        limiter.reset("u")
        assertEquals(null, limiter.hit("u"))
        now += Duration.ofHours(24).toMillis() + 1
        assertEquals(null, limiter.hit("u"))
    }
}
