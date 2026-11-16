package com.couplesapp

import com.couplesapp.routes.PointRules
import com.couplesapp.routes.ShopCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShopCatalogTest {
    @Test
    fun `Rubriken und Kennungen passen in die Spalten`() {
        // couple_items.item_key hat 24 Zeichen, couple_look.slot 12 und .pick 16
        ShopCatalog.SLOTS.forEach { s ->
            assertTrue(s.key.length <= 12, s.key)
            assertTrue(s.default.length <= 16, s.default)
            s.items.keys.forEach { id ->
                assertTrue(id.length <= 16, id)
                assertTrue(ShopCatalog.key(s.key, id).length <= 24, ShopCatalog.key(s.key, id))
            }
        }
    }

    @Test
    fun `Rubriken sind eindeutig, der Standard ist nie kaufbar`() {
        assertEquals(ShopCatalog.SLOTS.size, ShopCatalog.SLOTS.map { it.key }.toSet().size)
        ShopCatalog.SLOTS.forEach { s ->
            assertFalse(s.default in s.items, "${s.key}: der Standard ${s.default} darf nichts kosten und nicht im Shop stehen")
            assertTrue(s.items.isNotEmpty(), s.key)
        }
    }

    @Test
    fun `Preise liegen im erlaubten Bereich und kein Schluessel doppelt sich mit dem Zubehoer`() {
        assertTrue(ShopCatalog.PRICES.values.all { it in PointRules.PRICE_MIN..PointRules.PRICE_MAX })
        assertEquals(ShopCatalog.SLOTS.sumOf { it.items.size }, ShopCatalog.PRICES.size)
        assertTrue(ShopCatalog.PRICES.keys.none { it in PointRules.ITEMS })
        // der frühere Zubehör-Teppich ist jetzt ein Teppich der Rubrik
        assertFalse("rug" in PointRules.ITEMS)
        assertEquals(30, ShopCatalog.price("rug:rosy"))
    }

    @Test
    fun `Preis eines Zubehoers oder Eintrags, sonst null`() {
        assertEquals(60, ShopCatalog.price("monstera"))
        assertEquals(40, ShopCatalog.price("wall:sage"))
        assertEquals(120, ShopCatalog.price("chair:boucle"))
        assertNull(ShopCatalog.price("wall:lilac"))
        assertNull(ShopCatalog.price("wall:neon"))
        assertNull(ShopCatalog.price("unsinn"))
    }

    @Test
    fun `gewaehlt werden kann der Standard oder was dem Paar gehoert`() {
        val owned = setOf("wall:sage", "coat:silver", "monstera")
        assertTrue(ShopCatalog.pickable("wall", "lilac", owned))
        assertTrue(ShopCatalog.pickable("wall", "sage", owned))
        assertFalse(ShopCatalog.pickable("wall", "blush", owned))
        assertFalse(ShopCatalog.pickable("wall", "silver", owned), "silver ist ein Fell, keine Wand")
        assertTrue(ShopCatalog.pickable("coat", "honey", emptySet()))
        assertFalse(ShopCatalog.pickable("chair", "wing", owned))
        assertFalse(ShopCatalog.pickable("monstera", "monstera", owned), "Zubehör hat keine Rubrik")
        assertNotNull(ShopCatalog.slot("outfit"))
        assertNull(ShopCatalog.slot("shoes"))
    }
}
