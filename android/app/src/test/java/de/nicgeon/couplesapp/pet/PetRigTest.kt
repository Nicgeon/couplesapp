package de.nicgeon.couplesapp.pet

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.math.abs

class PetRigTest {
    @Before fun strings() = TestStrings.install()

    /** Die Farben der Pfade einer Grafik in Datei-Reihenfolge (Füllung, sonst Linie). */
    private fun colors(dir: String, name: String): List<String> {
        val file = listOf("src/main/res/$dir/$name.xml", "app/src/main/res/$dir/$name.xml").map { File(it) }.first { it.exists() }
        return Regex("<path(.*?)/>", RegexOption.DOT_MATCHES_ALL).findAll(file.readText()).map { m ->
            Regex("(?:fill|stroke)Color=\"#([0-9A-Fa-f]{6,8})\"").find(m.groupValues[1])!!.groupValues[1].takeLast(6).uppercase()
        }.toList()
    }

    private val body = mapOf(("cat" to "drawable") to "E9A23B", ("cat" to "drawable-night") to "F2B75B", ("dog" to "drawable") to "D9803A", ("dog" to "drawable-night") to "E9A05A")
    private val poses = listOf(PetPose.IDLE, PetPose.HAPPY, PetPose.EATING, PetPose.PLAYING, PetPose.SLEEPY)

    @Test fun `die Teile passen zu den echten Grafiken, Tag und Nacht`() {
        for (species in listOf("cat", "dog")) for (pose in poses) {
            val name = "pet_${species}_${pose.name.lowercase()}"
            val day = colors("drawable", name)
            val night = colors("drawable-night", name)
            assertEquals("$name: Tag und Nacht haben gleich viele Pfade", day.size, night.size)
            val rig = petRig(species, pose)!!
            for ((dir, cols) in listOf("drawable" to day, "drawable-night" to night)) {
                assertTrue("$name: Kopf liegt in der Grafik", rig.head.last < cols.size)
                // Der Kopf beginnt mit einem Ohr (Fell oder dunkle Zeichnung), nicht mit Pfoten oder Bauch
                assertTrue("$name ($dir): Kopf beginnt nicht mit Creme", cols[rig.head.first] != "FFF3E0")
                for ((part, entry) in rig.parts) {
                    for (i in entry.first) assertTrue("$name: $part Pfad $i liegt in der Grafik", i < cols.size)
                    when (part) {
                        PetPart.TAIL -> entry.first.forEach { assertEquals("$name ($dir): der Schwanz hat Fellfarbe", body.getValue(species to dir), cols[it]) }
                        PetPart.EYES -> entry.first.forEach { assertTrue("$name ($dir): Augen sind dunkel oder weiß, nicht ${cols[it]}", cols[it] == "251B3A" || cols[it] == "FFFFFF") }
                        PetPart.EAR, PetPart.EYES -> Unit
                        else -> entry.first.forEach { assertTrue("$name: $part gehört nicht zum Kopf", it !in rig.head) }
                    }
                    if (part == PetPart.EAR || part == PetPart.EYES) entry.first.forEach { assertTrue("$name: $part sitzt am Kopf", it in rig.head) }
                }
            }
        }
        assertNull(petRig("cat", PetPose.AWAY))
        assertNull(petRig("dog", PetPose.AWAY))
    }

    @Test fun `Phasen - Baby klein mit grossem Kopf, Jungtier dazwischen, Erwachsen und Alt wie heute`() {
        val (babyS, babyH) = phaseShape(PetPhase.BABY)
        val (youngS, youngH) = phaseShape(PetPhase.YOUNG)
        assertTrue(babyS < youngS && youngS < 1f)
        assertTrue(babyH > youngH && youngH > 1f)
        assertEquals(1f to 1f, phaseShape(PetPhase.ADULT))
        assertEquals(1f to 1f, phaseShape(PetPhase.OLD))
        // ältere Server senden keine Phase: erwachsen; Unsinn wird begrenzt
        assertEquals(PetPhase.ADULT, PetPhase.of(null))
        assertEquals(PetPhase.OLD, PetPhase.of(9))
        assertEquals(PetPhase.BABY, PetPhase.of(-1))
    }

    @Test fun `Bewegung bleibt ruhig, wiederholt sich und blinzelt nur kurz`() {
        val samples = (0 until 1200).map { it * 0.05f } // eine Minute
        for (pose in poses) for (part in PetPart.entries) {
            for (t in samples) {
                val m = petPartMove(pose, part, t)
                assertTrue("$pose/$part dreht höchstens 25 Grad", abs(m.rot) <= 25f)
                assertTrue("$pose/$part verschiebt höchstens 10", abs(m.dx) <= 10f && abs(m.dy) <= 10f)
                assertTrue("$pose/$part streckt sanft", m.sx in 0.1f..1.1f && m.sy in 0.1f..1.1f)
            }
        }
        // Blinzeln: die Augen sind höchstens ein Zehntel der Zeit zu
        val closed = samples.count { petPartMove(PetPose.IDLE, PetPart.EYES, it).sy < 0.5f }
        assertTrue("Augen zu in $closed von ${samples.size}", closed in 1..samples.size / 10)
        // Kopf: wippt beim Glücklichsein, taucht beim Fressen höchstens 6 nach unten, sonst still
        assertTrue(samples.all { petHeadMove(PetPose.EATING, it).dy in 0f..6.01f })
        assertTrue(samples.any { petHeadMove(PetPose.HAPPY, it).dy < -2f })
        assertTrue(samples.all { petHeadMove(PetPose.IDLE, it).isIdentity && petHeadMove(PetPose.SLEEPY, it).isIdentity })
        // Die Zzz steigen nach oben
        assertTrue(samples.any { petPartMove(PetPose.SLEEPY, PetPart.ZZZ, it).dy < -8f })
        // Wiederholung: nach der Periode wieder gleich (Atmen 3,4 s)
        assertEquals(petPartMove(PetPose.IDLE, PetPart.BODY, 1.3f).sy, petPartMove(PetPose.IDLE, PetPart.BODY, 1.3f + 3.4f).sy, 1e-4f)
        // Wer weg ist, bewegt sich nicht
        assertTrue(PetPart.entries.all { petPartMove(PetPose.AWAY, it, 2f).isIdentity })
    }

    @Test fun `Alter in Worten und Namen der Phasen`() {
        assertEquals("Neu bei euch", petAgeText(0))
        assertEquals("1 Tag", petAgeText(1))
        assertEquals("23 Tage", petAgeText(23))
        assertEquals("59 Tage", petAgeText(59))
        assertEquals("2 Monate", petAgeText(60))
        assertEquals("12 Monate", petAgeText(364))
        assertEquals("1 Jahr", petAgeText(365))
        assertEquals("1 Jahr, 1 Monat", petAgeText(400))
        assertEquals("2 Jahre, 2 Monate", petAgeText(800))
        assertEquals(listOf("Baby", "Jungtier", "Erwachsen", "Alt"), (0..3).map { petPhaseLabel(it) })
    }
}
