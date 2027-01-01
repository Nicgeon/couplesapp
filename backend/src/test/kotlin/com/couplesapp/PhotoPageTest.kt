package com.couplesapp

import com.couplesapp.photos.PhotoContent
import com.couplesapp.photos.PhotoItem
import com.couplesapp.photos.PhotoSource
import com.couplesapp.photos.page
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoPageTest {
    private class Fake(times: List<Int>) : PhotoSource {
        val all = times.mapIndexed { i, t -> PhotoItem("p$i", Instant.ofEpochSecond(t.toLong()).toString()) }
        override val type = "fake"
        override val canUpload = false
        override fun list(before: Instant?, limit: Int) = all.filter { before == null || Instant.parse(it.takenAt).isBefore(before) }.take(limit)
        override fun count() = all.size
        override fun content(id: String, thumb: Boolean): PhotoContent? = null
        override fun add(bytes: ByteArray, caption: String?, takenAt: Instant?) = throw UnsupportedOperationException()
        override fun remove(id: String) = false
        override fun setCaption(id: String, caption: String?) = false
    }

    @Test
    fun `Fotos derselben Sekunde bleiben zusammen, damit keines zwischen zwei Seiten verloren geht`() {
        val source = Fake(listOf(50, 40, 40, 40, 30, 20))
        val first = source.page(null, 2)
        assertEquals(listOf("p0", "p1", "p2", "p3"), first.items.map { it.id })
        assertTrue(first.hasMore)
        assertEquals(6, first.total)
        val second = source.page(Instant.parse(first.items.last().takenAt), 2)
        assertEquals(listOf("p4", "p5"), second.items.map { it.id })
        assertFalse(second.hasMore)
    }

    @Test
    fun `sehr viele Fotos derselben Sekunde beenden das Blaettern nicht`() {
        val source = Fake(listOf(50) + List(80) { 40 } + listOf(30))
        val first = source.page(null, 2)
        assertTrue(first.hasMore)
        assertEquals("p81", source.page(Instant.parse(first.items.last().takenAt), 2).items.single().id)
    }

    @Test
    fun `leer und genau voll`() {
        assertEquals(0, Fake(emptyList()).page(null, 2).total)
        assertFalse(Fake(emptyList()).page(null, 2).hasMore)
        assertFalse(Fake(listOf(2, 1)).page(null, 2).hasMore)
    }
}
