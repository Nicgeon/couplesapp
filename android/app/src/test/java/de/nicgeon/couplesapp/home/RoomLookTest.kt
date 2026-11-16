package de.nicgeon.couplesapp.home

import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.core.theme.couplesExtras
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.points.ShopSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomLookTest {
    @Test fun `der Standard-Look ergibt genau die bisherigen Farben`() {
        listOf(false, true).forEach { dark ->
            val base = couplesExtras(dark)
            assertEquals("dark=$dark", base, base.withLook(ShopLook.Default))
        }
    }

    @Test fun `eine Wandfarbe aendert nur die Wand`() {
        val base = couplesExtras(false)
        val sage = base.withLook(ShopLook(mapOf(ShopSlots.WALL to "sage")))
        assertNotEquals(base.wall, sage.wall)
        assertNotEquals(base.wallLow, sage.wallLow)
        assertEquals(base.floor, sage.floor)
        assertEquals(base.rug, sage.rug)
        assertEquals(base.honey, sage.honey)
    }

    @Test fun `jeder Eintrag der Rubriken hat eine Palette in beiden Themen`() {
        listOf(false, true).forEach { dark ->
            ShopSlots.slot(ShopSlots.WALL)!!.all.forEach { assertNotNull("$it $dark", wallPaletteOrNull(it, dark)) }
            ShopSlots.slot(ShopSlots.FLOOR)!!.all.forEach { assertNotNull("$it $dark", floorPaletteOrNull(it, dark)) }
            ShopSlots.slot(ShopSlots.RUG)!!.all.forEach { assertNotNull("$it $dark", rugPaletteOrNull(it, dark)) }
        }
    }

    @Test fun `Tapeten haben ein Muster, die Wandfarben nicht`() {
        val stripes = wallPalette("stripes", false)
        val dots = wallPalette("dots", false)
        assertNotNull(stripes.stripe); assertNull(stripes.dot)
        assertNotNull(dots.dot); assertNull(dots.stripe)
        ShopSlots.slot(ShopSlots.WALL)!!.all.filter { it != "stripes" && it != "dots" }.forEach {
            assertNull(it, wallPalette(it, false).stripe); assertNull(it, wallPalette(it, false).dot)
        }
    }

    @Test fun `ein Schachbrett-Boden hat eine zweite Farbe`() {
        assertNotNull(floorPalette("checker", false).alt)
        assertNotNull(floorPalette("checker", true).alt)
        assertNull(floorPalette("planks", false).alt)
    }

    @Test fun `eine unbekannte Kennung faellt auf den Standard zurueck`() {
        assertEquals(wallPalette("lilac", false).wall, wallPalette("zukunft", false).wall)
        assertEquals(floorPalette("planks", true).floor, floorPalette("zukunft", true).floor)
        assertEquals(rugPalette("oval", false).fill, rugPalette("zukunft", false).fill)
    }

    @Test fun `der Holzrahmen sieht aus wie immer`() {
        val light = frameStyle("wood", false)
        assertEquals(Color(0xFFB07A4E), light.outer); assertEquals(Color(0xFF7E5233), light.inner); assertEquals(Color(0xFFFFFFFF), light.mat)
        val dark = frameStyle("wood", true)
        assertEquals(Color(0xFF8A5C3C), dark.outer); assertEquals(Color(0xFF4A2F22), dark.inner); assertEquals(Color(0xFF251C42), dark.mat)
        assertEquals(frameStyle("wood", false).outer, frameStyle("zukunft", false).outer)
    }

    @Test fun `nur der Polaroid hat Klebeband`() {
        ShopSlots.slot(ShopSlots.FRAME)!!.all.forEach { assertEquals(it == "polaroid", frameStyle(it, false).tape) }
    }

    @Test fun `das Tier sitzt je nach Sessel tiefer oder hoeher`() {
        assertEquals(0f, chairPetDy("classic"), 0f)
        assertEquals(0f, chairPetDy("wing"), 0f)
        assertEquals(10f, chairPetDy("beanbag"), 0f)
        assertEquals(2f, chairPetDy("rocker"), 0f)
        assertEquals(0f, chairPetDy("zukunft"), 0f)
    }

    @Test fun `die Szenerie dunkelt nachts stark, abends leicht und tags gar nicht ab`() {
        assertEquals(0f, sceneryDim(TimeOfDay.DAY).second, 0f)
        val evening = sceneryDim(TimeOfDay.EVENING).second
        val night = sceneryDim(TimeOfDay.NIGHT).second
        assertTrue(evening in 0.1f..0.35f)
        // Nacht muss wirklich dunkel sein: mindestens zwei Drittel der Szenerie liegen unter der Abdunklung
        assertTrue(night >= 0.66f)
    }

    @Test fun `es gibt Platz fuer drei Pakete auf dem Teppich`() {
        assertEquals(3, GIFT_SPOTS.size)
        GIFT_SPOTS.forEach { assertTrue(it.x >= 134f && it.x + GIFT_W <= 380f) }
    }
}
