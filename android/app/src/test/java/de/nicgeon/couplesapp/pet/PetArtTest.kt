package de.nicgeon.couplesapp.pet

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PetArtTest {
    private val ink = Color(0xFF251B3A)

    /** Ein Pfad der Vektorgrafik: Farbe, erste Y-Koordinate des ersten Befehls und ob danach ein kleiner Bogen kommt. */
    private class P(val color: Color, val firstY: Float?, val smallArc: Boolean)

    private fun paths(dir: String, name: String): List<P> {
        val file = listOf("src/main/res/$dir/$name.xml", "app/src/main/res/$dir/$name.xml").map { File(it) }.first { it.exists() }
        val xml = file.readText()
        return Regex("<path(.*?)/>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val body = m.groupValues[1]
            val color = Regex("(?:fill|stroke)Color=\"#([0-9A-Fa-f]{6})\"").find(body)?.groupValues?.get(1)?.let { Color(0xFF000000L or it.toLong(16)) } ?: return@mapNotNull null
            val data = Regex("pathData=\"([^\"]*)\"").find(body)!!.groupValues[1].trim()
            val first = Regex("^M\\s*(-?[0-9.]+)[ ,]+(-?[0-9.]+)").find(data)
            val arc = Regex("^M[^a-zA-Z]*a\\s*([0-9.]+)").find(data)?.groupValues?.get(1)?.toFloat()
            P(color, first?.groupValues?.get(2)?.toFloat(), arc != null && arc <= 2.5f)
        }.toList()
    }

    private val poses = listOf(
        // Name der Grafik, ist es die Schlaf-Pose, erwartete Zahl der Augen-Pfade und der Lichtpunkte
        Triple("pet_cat_idle", false, 2 to 2), Triple("pet_cat_happy", false, 1 to 0), Triple("pet_cat_sleepy", true, 1 to 0),
        Triple("pet_cat_eating", false, 1 to 0), Triple("pet_cat_playing", false, 2 to 2),
        Triple("pet_dog_idle", false, 2 to 2), Triple("pet_dog_happy", false, 1 to 0), Triple("pet_dog_sleepy", true, 1 to 0),
        Triple("pet_dog_eating", false, 1 to 0), Triple("pet_dog_playing", false, 2 to 2)
    )

    @Test fun `die Augen werden in jeder Pose genau gefunden, in Tag- und Nachtgrafik`() {
        for (dir in listOf("drawable", "drawable-night")) for ((name, sleepy, expected) in poses) {
            val all = paths(dir, name)
            assertEquals("$dir/$name Augen", expected.first, all.count { isEyePath(it.color, it.firstY, sleepy) })
            assertEquals("$dir/$name Lichtpunkte", expected.second, all.count { isGlintPath(it.color, it.firstY, it.smallArc) })
        }
    }

    @Test fun `Nase und Mund zaehlen nicht als Auge`() {
        assertFalse(isEyePath(ink, 94f, false))
        assertFalse(isEyePath(ink, 99f, false))
        assertFalse(isEyePath(ink, 154f, true))
        assertFalse(isEyePath(Color(0xFFE9A23B), 86f, false))
        assertFalse(isEyePath(ink, null, false))
    }

    @Test fun `das Standardfell ist keine Palette, alle anderen haben je Thema eine`() {
        assertNull(coatPalette("cat", "honey", false))
        assertNull(coatPalette("dog", "honey", true))
        listOf("cinnamon", "silver", "cream", "night", "lavender", "mint", "rose").forEach { coat ->
            for (species in listOf("cat", "dog")) for (dark in listOf(false, true)) {
                val p = coatPalette(species, coat, dark)!!
                assertTrue("$species $coat $dark", p.body != p.dark)
            }
        }
    }

    @Test fun `das Nachtfell hat gelbe Augen, das Rosenfell dunkleres Rosa`() {
        val night = coatPalette("cat", "night", false)!!
        assertEquals(Color(0xFFF2C14E), night.eye)
        assertEquals(ink, night.glint)
        assertEquals(Color(0xFFC45678), coatPalette("dog", "rose", true)!!.rose)
        assertNull(coatPalette("cat", "mint", false)!!.eye)
    }

    @Test fun `Nachtfell ist im dunklen Thema heller als im hellen`() {
        fun lum(c: Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
        assertTrue(lum(coatPalette("cat", "night", true)!!.body) > lum(coatPalette("cat", "night", false)!!.body))
        assertTrue(lum(coatPalette("dog", "night", true)!!.body) > lum(coatPalette("dog", "night", false)!!.body))
    }
}
