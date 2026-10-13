package com.couplesapp

import com.couplesapp.photos.PhotoFileCrypto
import com.couplesapp.photos.PhotoFiles
import java.io.File
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoFileCryptoTest {
    private val couple = UUID.randomUUID()
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + ByteArray(500) { (it * 7).toByte() }

    @Test
    fun `Rundreise und Klartext ist nicht mehr zu sehen`() {
        val enc = PhotoFileCrypto.encrypt(couple, "a.jpg", jpeg, "geheim")
        assertTrue(PhotoFileCrypto.isEncrypted(enc))
        assertFalse(enc.toList().windowed(8).any { it == jpeg.toList().subList(10, 18) })
        assertContentEquals(jpeg, PhotoFileCrypto.decrypt(couple, "a.jpg", enc, "geheim"))
    }

    @Test
    fun `falscher Schluessel, anderes Paar, anderer Name und Manipulation scheitern`() {
        val enc = PhotoFileCrypto.encrypt(couple, "a.jpg", jpeg, "geheim")
        assertNull(PhotoFileCrypto.decrypt(couple, "a.jpg", enc, "anders"))
        assertNull(PhotoFileCrypto.decrypt(UUID.randomUUID(), "a.jpg", enc, "geheim"))
        assertNull(PhotoFileCrypto.decrypt(couple, "b.jpg", enc, "geheim"))
        val broken = enc.clone().also { it[it.size - 3] = (it[it.size - 3] + 1).toByte() }
        assertNull(PhotoFileCrypto.decrypt(couple, "a.jpg", broken, "geheim"))
    }

    @Test
    fun `aeltere unverschluesselte Dateien werden unveraendert gelesen`() {
        assertContentEquals(jpeg, PhotoFileCrypto.decrypt(couple, "a.jpg", jpeg, "geheim"))
    }

    @Test
    fun `Start verschluesselt alte Fotos und erkennt einen geaenderten Schluessel`() {
        val root = File.createTempFile("photos", "").also { it.delete(); it.mkdirs() }
        try {
            val dir = File(root, couple.toString()).also { it.mkdirs() }
            File(dir, "x.jpg").writeBytes(jpeg)
            assertEquals(1, PhotoFiles.startup(root, "geheim"))
            assertTrue(PhotoFileCrypto.isEncrypted(File(dir, "x.jpg").readBytes()))
            assertContentEquals(jpeg, PhotoFileCrypto.decrypt(couple, "x.jpg", File(dir, "x.jpg").readBytes(), "geheim"))
            assertEquals(0, PhotoFiles.startup(root, "geheim"))
            assertFailsWith<IllegalStateException> { PhotoFiles.startup(root, "anders") }
        } finally {
            root.deleteRecursively()
        }
    }
}
