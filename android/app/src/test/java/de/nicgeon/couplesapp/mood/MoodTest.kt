package de.nicgeon.couplesapp.mood

import de.nicgeon.couplesapp.core.theme.moodColorNameOf
import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.MoodColors
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.MoodIdsByFamily
import de.nicgeon.couplesapp.core.theme.MoodOnColor
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import java.io.File
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoodTest {
    private fun assertTrue(condition: Boolean, message: String = "") = org.junit.Assert.assertTrue(message, condition)
    private fun assertNotNull(value: Any?, message: String = "") = org.junit.Assert.assertNotNull(message, value)
    private fun assertNotEquals(a: Any?, b: Any?, message: String = "") = org.junit.Assert.assertNotEquals(message, a, b)

    // ---------------------------------------------------------------- Farben (OKLab-Abstand, WCAG-Kontrast)
    private fun lin(c: Float): Double = c.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }

    private fun oklab(c: Color): Triple<Double, Double, Double> {
        val r = lin(c.red); val g = lin(c.green); val b = lin(c.blue)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return Triple(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }

    private fun distance(a: Color, b: Color): Double {
        val (l1, a1, b1) = oklab(a); val (l2, a2, b2) = oklab(b)
        return sqrt((l1 - l2).pow(2) + (a1 - a2).pow(2) + (b1 - b2).pow(2))
    }

    private fun luminance(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)

    private fun contrast(a: Color, b: Color): Double {
        val x = luminance(a); val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    @Test
    fun `48 Gefuehle in sechs Bereichen, jedes in genau einem`() {
        assertEquals(6, MoodFamily.entries.size)
        assertEquals(listOf(7, 8, 6, 7, 7, 13), MoodFamily.entries.map { MoodIdsByFamily.getValue(it).size })
        val all = MoodIdsByFamily.values.flatten()
        assertEquals(48, all.size)
        assertEquals(48, all.toSet().size)
        assertEquals(all, MOOD_OPTIONS.map { it.id })
        all.forEach { assertNotNull(moodFamilyOf(it), it); assertNotNull(moodColorOf(it), it) }
    }

    @Test
    fun `die 21 bisherigen Bezeichner bleiben`() {
        val legacy = setOf(
            "HAPPY", "SAD", "TIRED", "EXCITED", "IN_LOVE", "STRESSED", "ANGRY", "SICK", "NEUTRAL", "RELAXED", "AMAZING",
            "GRATEFUL", "FLIRTY", "CUDDLY", "CUTE", "ANXIOUS", "LONELY", "BORED", "OKAY", "PLAYFUL", "PROUD"
        )
        assertTrue(MoodColors.keys.containsAll(legacy), "fehlt: ${legacy - MoodColors.keys}")
    }

    @Test
    fun `unbekannte Gefuehle (neuere Server-Version) fallen sauber zurueck`() {
        assertNull(moodColorOf("FUTURE_MOOD"))
        assertNull(moodFamilyOf("FUTURE_MOOD"))
        assertNull(moodColorOf(null))
    }

    @Test
    fun `jedes Gefuehl hat einen eigenen, deutlich anderen Ton`() {
        assertEquals(48, MoodColors.values.toSet().size)
        // innerhalb eines Bereichs: Nachbarn und alle anderen Paare gut zu unterscheiden
        MoodFamily.entries.forEach { family ->
            val colors = MoodIdsByFamily.getValue(family).map { it to MoodColors.getValue(it) }
            colors.forEachIndexed { i, (idA, a) ->
                colors.drop(i + 1).forEach { (idB, b) -> assertTrue(distance(a, b) >= 0.04, "$idA und $idB sind zu ähnlich: ${distance(a, b)}") }
            }
        }
        // und über Bereiche hinweg, sonst verschwimmt der Bereich
        val all = MoodColors.entries.toList()
        all.forEachIndexed { i, a -> all.drop(i + 1).forEach { b -> assertTrue(distance(a.value, b.value) >= 0.04, "${a.key} und ${b.key}: ${distance(a.value, b.value)}") } }
    }

    @Test
    fun `dunkle Schrift traegt auf jedem Ton mit mindestens 4,5 zu 1`() {
        MoodColors.forEach { (id, c) -> assertTrue(contrast(c, MoodOnColor) >= 4.5, "$id: ${contrast(c, MoodOnColor)}") }
    }

    // ---------------------------------------------------------------- Texte
    private fun strings(path: String): Map<String, String> {
        val file = listOf("src/main/res/$path", "app/src/main/res/$path").map(::File).first { it.exists() }
        return Regex("<string name=\"(\\w+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private val names: Map<Int, String> by lazy { R.string::class.java.fields.associate { (it.get(null) as Int) to it.name } }

    @Test
    fun `alle Gefuehle haben deutschen und englischen Namen, ohne Fremdwort in der anderen Sprache`() {
        val de = strings("values-de/strings.xml")
        val en = strings("values/strings.xml")
        // in beiden Sprachen dasselbe Wort
        val same = setOf("OKAY", "NEUTRAL")
        MOOD_OPTIONS.forEach { option ->
            val key = names.getValue(option.labelRes)
            val d = de.getValue(key); val e = en.getValue(key)
            assertTrue(d.isNotBlank() && e.isNotBlank(), option.id)
            if (option.id !in same) assertNotEquals(d, e, "${option.id}: „$d“ steht in beiden Sprachen gleich (englisches Wort in der deutschen App?)")
        }
        // die früheren Fremdwörter in der deutschen App
        val deLabels = MOOD_OPTIONS.map { de.getValue(names.getValue(it.labelRes)) }
        listOf("Happy", "Relaxed", "Flirty").forEach { assertTrue(it !in deLabels, "„$it“ in der deutschen Fassung") }
    }

    @Test
    fun `Bereiche haben Namen und Beschreibung in beiden Sprachen`() {
        val de = strings("values-de/strings.xml")
        val en = strings("values/strings.xml")
        MoodFamily.entries.forEach { f ->
            listOf(f.nameRes, f.descRes).forEach { res -> assertTrue(de.getValue(names.getValue(res)).isNotBlank() && en.getValue(names.getValue(res)).isNotBlank()) }
        }
        assertTrue(de.containsKey("review_fam_wonder") && en.containsKey("review_fam_wonder"))
    }

    @Test
    fun `jedes Gefuehl hat einen Farbnamen in beiden Sprachen, je Sprache verschieden`() {
        val de = strings("values-de/strings.xml")
        val en = strings("values/strings.xml")
        val deNames = MOOD_OPTIONS.map { option ->
            val res = moodColorNameOf(option.id)
            assertNotNull(res, "${option.id} ohne Farbnamen")
            val key = names.getValue(res!!)
            assertTrue(en.getValue(key).isNotBlank(), "${option.id}: englischer Farbname fehlt")
            de.getValue(key)
        }
        assertEquals(deNames.size, deNames.toSet().size)
        val enNames = MOOD_OPTIONS.map { en.getValue(names.getValue(moodColorNameOf(it.id)!!)) }
        assertEquals(enNames.size, enNames.toSet().size)
        assertEquals(null, moodColorNameOf("GONE"))
    }

    // ---------------------------------------------------------------- Zuletzt
    @Test
    fun `Zuletzt - neueste zuerst, ohne Doppelte, hoechstens vier`() {
        var list = emptyList<String>()
        listOf("HAPPY", "SAD", "HAPPY", "COZY", "TIRED", "CURIOUS").forEach { list = MoodRecents.push(list, it) }
        assertEquals(listOf("CURIOUS", "TIRED", "COZY", "HAPPY"), list)
        assertEquals(listOf("SAD", "CURIOUS", "TIRED", "COZY"), MoodRecents.push(list, "SAD"))
    }

    @Test
    fun `Zuletzt - Speichern und Lesen, Unbekanntes faellt heraus`() {
        val list = listOf("IN_LOVE", "COZY", "TIRED")
        assertEquals(list, MoodRecents.decode(MoodRecents.encode(list)))
        assertEquals(emptyList<String>(), MoodRecents.decode(null))
        assertEquals(emptyList<String>(), MoodRecents.decode(""))
        assertEquals(listOf("COZY"), MoodRecents.decode("GONE, COZY,COZY"))
    }
}
