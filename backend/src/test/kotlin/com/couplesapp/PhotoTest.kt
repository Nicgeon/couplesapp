package com.couplesapp

import com.couplesapp.photos.ImageProcessing
import com.couplesapp.photos.ImmichClient
import com.couplesapp.photos.InvalidImageException
import com.couplesapp.photos.PhotoCrypto
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoTest {
    private fun png(w: Int, h: Int, alpha: Boolean = false): ByteArray {
        val img = BufferedImage(w, h, if (alpha) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics(); g.color = java.awt.Color(200, 80, 120); g.fillRect(0, 0, w, h); g.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    @Test
    fun `Bild wird verkleinert und als JPEG neu kodiert`() {
        val r = ImageProcessing.process(png(4000, 3000, alpha = true))
        assertEquals(ImageProcessing.MAX_LONG_EDGE, r.width)
        assertEquals(1920, r.height)
        val full = ImageIO.read(ByteArrayInputStream(r.jpeg))
        val thumb = ImageIO.read(ByteArrayInputStream(r.thumb))
        assertEquals(ImageProcessing.THUMB_LONG_EDGE, thumb.width)
        assertTrue(r.jpeg.size > 0 && full.width == r.width)
        // JPEG beginnt mit FF D8, ohne EXIF-Segment (APP1) direkt nach dem Kopf
        assertEquals(0xFF, r.jpeg[0].toInt() and 0xFF)
        assertEquals(0xD8, r.jpeg[1].toInt() and 0xFF)
        assertTrue(String(r.jpeg, Charsets.ISO_8859_1).indexOf("Exif") < 0)
    }

    @Test
    fun `Kleine Bilder bleiben klein`() {
        val r = ImageProcessing.process(png(100, 80))
        assertEquals(100, r.width); assertEquals(80, r.height)
    }

    @Test
    fun `Kaputte und fremde Dateien werden abgelehnt`() {
        assertFailsWith<InvalidImageException> { ImageProcessing.process("das ist kein Bild".toByteArray()) }
        assertFailsWith<InvalidImageException> { ImageProcessing.process(ByteArray(0)) }
        // GIF ist erkannt, aber nicht erlaubt
        val gif = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "gif", it) }.toByteArray()
        assertFailsWith<InvalidImageException> { ImageProcessing.process(gif) }
    }

    @Test
    fun `Geheimnisse werden verschluesselt und lassen sich lesen`() {
        val sealed = PhotoCrypto.seal("geheimer-schluessel")
        assertTrue(sealed.startsWith("v1:"))
        assertTrue(!sealed.contains("geheimer"))
        assertEquals("geheimer-schluessel", PhotoCrypto.open(sealed))
        assertNotEquals(sealed, PhotoCrypto.seal("geheimer-schluessel"))
        assertNull(PhotoCrypto.open("v1:Zm9v"))
        assertNull(PhotoCrypto.open("klartext"))
    }

    @Test
    fun `Immich-Kennungen werden streng geprueft`() {
        assertTrue(ImmichClient.isValidId("3f2b8c1e-5d4a-4b7e-9c1d-0a1b2c3d4e5f"))
        assertTrue(!ImmichClient.isValidId("../../etc/passwd"))
        assertTrue(!ImmichClient.isValidId("abc/def"))
        assertTrue(!ImmichClient.isValidId(""))
    }
}
