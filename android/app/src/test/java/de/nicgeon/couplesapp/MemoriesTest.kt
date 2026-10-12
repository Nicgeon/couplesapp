package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.memories.PhotoPrep
import de.nicgeon.couplesapp.memories.groupByMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class MemoriesTest {
    private fun photo(id: String, at: String) = PhotoItem(id, at)

    @Test fun `Fotos werden nach Monat gruppiert und behalten die Reihenfolge`() {
        val groups = groupByMonth(
            listOf(photo("a", "2026-10-14T10:00:00Z"), photo("b", "2026-10-02T10:00:00Z"), photo("c", "2026-09-30T10:00:00Z")),
            Locale.GERMAN, ZoneId.of("UTC")
        )
        assertEquals(listOf("2026-10", "2026-09"), groups.map { it.key })
        assertEquals(listOf("a", "b"), groups[0].items.map { it.id })
        assertEquals("Oktober 2026", groups[0].label)
        assertEquals("September 2026", groups[1].label)
    }

    @Test fun `Unlesbare Zeiten werden uebersprungen`() {
        assertEquals(0, groupByMonth(listOf(photo("x", "kaputt")), Locale.ENGLISH).size)
    }

    @Test fun `EXIF-Zeit wird gelesen`() {
        assertNotNull(PhotoPrep.parseExifTime("2026:10:01 18:30:00"))
        assertNull(PhotoPrep.parseExifTime("unbekannt"))
    }
}
