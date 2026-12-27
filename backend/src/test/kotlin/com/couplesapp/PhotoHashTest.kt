package com.couplesapp

import com.couplesapp.photos.PhotoHash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PhotoHashTest {
    @Test
    fun `gleicher Inhalt ergibt denselben Hash`() {
        val a = byteArrayOf(1, 2, 3, 4, 5)
        val b = byteArrayOf(1, 2, 3, 4, 5)
        assertEquals(PhotoHash.of(a), PhotoHash.of(b))
        assertEquals(64, PhotoHash.of(a).length)
    }

    @Test
    fun `anderer Inhalt ergibt anderen Hash`() {
        assertNotEquals(PhotoHash.of(byteArrayOf(1, 2, 3)), PhotoHash.of(byteArrayOf(1, 2, 4)))
    }

    @Test
    fun `bekannter Vektor`() {
        // SHA-256 der leeren Eingabe
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", PhotoHash.of(ByteArray(0)))
    }
}
