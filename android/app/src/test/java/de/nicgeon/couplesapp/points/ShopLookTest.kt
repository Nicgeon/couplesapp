package de.nicgeon.couplesapp.points

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShopLookTest {
    @Before fun setUp() = TestStrings.install()

    @Test fun `ohne Wahl gilt in jeder Rubrik der Standard`() {
        val look = ShopLook.Default
        ShopSlots.ALL.forEach { assertEquals(it.default, look.pick(it.key)) }
        assertEquals("lilac", look.wall)
        assertEquals("classic", look.chair)
        assertEquals("none", look.outfit)
    }

    @Test fun `gewaehlte Eintraege werden gelesen, Unbekanntes faellt auf den Standard`() {
        val look = ShopLook(mapOf("wall" to "sage", "chair" to "zukunft", "gibtsnicht" to "x"))
        assertEquals("sage", look.wall)
        assertEquals("classic", look.chair)
        assertEquals("", look.pick("gibtsnicht"))
    }

    @Test fun `with ersetzt nur die Rubrik`() {
        val look = ShopLook(mapOf("wall" to "sage")).with("floor", "oak")
        assertEquals("sage", look.wall)
        assertEquals("oak", look.floor)
    }

    @Test fun `alter Zubehoer-Teppich gilt als Rosé, solange der Server keinen Teppich meldet`() {
        assertEquals("rosy", ShopLook.of(emptyMap(), listOf("rug", "lights")).rug)
        assertEquals("round", ShopLook.of(mapOf("rug" to "round"), listOf("rug")).rug)
        assertEquals("oval", ShopLook.of(emptyMap(), listOf("lights")).rug)
    }

    @Test fun `die Zusammenfassung liefert den Look`() {
        val s = PointsSummary(10, listOf("wall:sage"), mapOf("wall" to "sage"))
        assertEquals("sage", s.shopLook.wall)
    }

    @Test fun `Katalog der App hat keine doppelten Kennungen und der Standard steht nie unter den kaufbaren`() {
        val slots = ShopSlots.ALL.map { it.key }
        assertEquals(slots.size, slots.toSet().size)
        ShopSlots.ALL.forEach {
            assertEquals(it.ids.size, it.ids.toSet().size)
            assertTrue(it.default !in it.ids)
        }
    }

    @Test fun `jeder Eintrag und jede Rubrik hat einen Namen in beiden Sprachen`() {
        ShopSlots.ALL.forEach { slot ->
            assertNotEquals("Rubrik ${slot.key}", 0, slotNameRes(slot.key))
            slot.all.forEach { id ->
                assertNotEquals("${slot.key}:$id", 0, slotItemNameRes(slot.key, id))
                assertNotEquals("${slot.key}:$id", 0, itemNameRes(ShopSlots.itemKey(slot.key, id)))
            }
        }
    }

    @Test fun `Namen der Stuecke kommen aus der Sprache der App`() {
        assertEquals("Salbei", itemName("wall:sage"))
        assertEquals("Ohrensessel", itemName("chair:wing"))
        // ein unbekannter Schluessel (neuere Server-Version) zeigt sich selbst
        assertEquals("wall:neu", itemName("wall:neu"))
        assertEquals("zukunft", itemName("zukunft"))
    }

    @Test fun `Verlauf kennt Ueberraschungen`() {
        fun entry(kind: String, ref: String) = PointEntry("id", kind, -40, "", false, false, ref, false, "2026-10-19T10:12:00Z")
        assertEquals(EntrySource.SURPRISE, entry("purchase", "gift:abc").source())
        assertEquals(EntrySource.SURPRISE_BACK, entry("refund", "giftrefund:abc").source())
        assertEquals(EntrySource.REFUND, entry("refund", "refund:1").source())
        assertEquals(EntrySource.ITEM, entry("purchase", "item:wall:sage").source())
        assertEquals("wall:sage", entry("purchase", "item:wall:sage").itemKey())
    }
}
