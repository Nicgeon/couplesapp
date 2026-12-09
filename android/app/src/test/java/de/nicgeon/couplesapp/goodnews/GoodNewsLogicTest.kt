package de.nicgeon.couplesapp.goodnews

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Die reinen Regeln der guten Nachrichten (Roadmap Punkt 25). */
class GoodNewsLogicTest {
    @Before fun strings() = TestStrings.install()

    private val now = Instant.parse("2026-12-09T12:00:00Z")
    private val zone = ZoneId.of("Europe/Berlin")
    private fun item(id: String, mine: Boolean, reply: String? = null, minutesAgo: Long = 0, story: Long? = null) = GoodNewsItem(
        id, text = "Text $id", mine = mine, reply = reply, createdAt = now.minusSeconds(minutesAgo * 60).toString(),
        video = story?.let { GoodNewsVideo(1000, now.plusSeconds(it * 60).toString()) }
    )

    @Test fun `nur nach einem Gefuehl der Freude bietet das Stimmungsblatt die gute Nachricht an`() {
        assertTrue(GoodNewsLogic.offersAfterMood("PROUD"))
        assertTrue(GoodNewsLogic.offersAfterMood("HAPPY"))
        assertTrue(GoodNewsLogic.offersAfterMood("EXCITED"))
        assertFalse(GoodNewsLogic.offersAfterMood("SAD"))
        assertFalse(GoodNewsLogic.offersAfterMood("COZY"))
        assertFalse(GoodNewsLogic.offersAfterMood(null))
        assertFalse(GoodNewsLogic.offersAfterMood("UNBEKANNT"))
    }

    @Test fun `ein Anfang fuellt nur ein leeres Feld, ohne Auslassungspunkte`() {
        assertEquals("Rate mal ", GoodNewsLogic.withStarter("", "Rate mal …"))
        assertEquals("Endlich ", GoodNewsLogic.withStarter("  ", "Endlich …"))
        assertEquals("Ich habe es geschafft", GoodNewsLogic.withStarter("Ich habe es geschafft", "Endlich …"))
    }

    @Test fun `ein Anstoss steht vorn, ersetzt einen anderen und nimmt sich beim zweiten Tippen heraus`() {
        val prompts = listOf("Wie hat sich das angefühlt?", "Wie feiern wir das?")
        val a = GoodNewsLogic.withPrompt("", prompts[0], prompts)
        assertEquals("Wie hat sich das angefühlt? ", a)
        assertEquals(prompts[0], GoodNewsLogic.activePrompt(a, prompts))
        val b = GoodNewsLogic.withPrompt("${a}Ich freu mich so!", prompts[1], prompts)
        assertEquals("Wie feiern wir das? Ich freu mich so!", b)
        assertEquals(prompts[1], GoodNewsLogic.activePrompt(b, prompts))
        assertEquals("Ich freu mich so!", GoodNewsLogic.withPrompt(b, prompts[1], prompts))
        assertEquals("Wie hat sich das angefühlt? Super", GoodNewsLogic.withPrompt("Super", prompts[0], prompts))
        assertNull(GoodNewsLogic.activePrompt("Super", prompts))
    }

    @Test fun `bereinigt wie der Server und zaehlt Zeichen statt UTF-16-Einheiten`() {
        assertEquals("Endlich frei", GoodNewsLogic.clean("  Endlich \n\n frei\t "))
        assertEquals("", GoodNewsLogic.clean(" \n "))
        assertEquals(3, GoodNewsLogic.length("a🎉b"))
    }

    @Test fun `warten auf meine Antwort nur Nachrichten an mich ohne Antwort`() {
        val o = GoodNewsOverview(listOf(item("a", false), item("b", false, reply = "Toll!"), item("c", true)))
        assertEquals(listOf("a"), GoodNewsLogic.waiting(o).map { it.id })
    }

    @Test fun `die Story laeuft bis zum Ablauf und nennt die Stunden aufgerundet`() {
        assertTrue(GoodNewsLogic.storyActive(item("a", false, story = 90), now))
        assertEquals(2, GoodNewsLogic.storyHoursLeft(item("a", false, story = 90), now))
        assertEquals(1, GoodNewsLogic.storyHoursLeft(item("a", false, story = 5), now))
        assertEquals(24, GoodNewsLogic.storyHoursLeft(item("a", false, story = 24 * 60), now))
        assertFalse(GoodNewsLogic.storyActive(item("a", false, story = -1), now))
        assertNull(GoodNewsLogic.storyHoursLeft(item("a", false, story = -1), now))
        assertFalse(GoodNewsLogic.storyActive(item("a", false), now))
        assertNull(GoodNewsLogic.storyHoursLeft(item("a", false), now))
    }

    @Test fun `wann - gerade eben, Minuten, Stunden am selben Tag, sonst Tag`() {
        assertEquals("gerade eben", GoodNewsLogic.whenLabel(now.toString(), now, zone, Locale.GERMAN))
        assertEquals("vor 5 Min.", GoodNewsLogic.whenLabel(now.minusSeconds(300).toString(), now, zone, Locale.GERMAN))
        assertEquals("vor 3 Std.", GoodNewsLogic.whenLabel(now.minusSeconds(3 * 3600).toString(), now, zone, Locale.GERMAN))
        assertEquals("gestern", GoodNewsLogic.whenLabel(now.minusSeconds(20 * 3600).toString(), now, zone, Locale.GERMAN).lowercase())
        assertEquals("", GoodNewsLogic.whenLabel("kaputt", now, zone, Locale.GERMAN))
    }

    @Test fun `die Zeile unter der Nachricht nennt wer, das Gefuehl klein und wann`() {
        val partner = item("a", false, minutesAgo = 5).copy(mood = "PROUD")
        assertEquals("von Ben · stolz · vor 5 Min.", GoodNewsLogic.metaLine(partner, "Ben", now, zone))
        assertEquals("von dir · gerade eben", GoodNewsLogic.metaLine(item("b", true), "Ben", now, zone))
    }

    @Test fun `Videos werden auf 720p an der kurzen Seite verkleinert, gerade Masse, Drehung beachtet`() {
        assertEquals(720 to 1280, StoryVideo.targetSize(1080, 1920, 0))
        assertEquals(1280 to 720, StoryVideo.targetSize(1920, 1080, 0))
        // Hochkant aufgenommen, aber quer gespeichert mit Drehung 90
        assertEquals(720 to 1280, StoryVideo.targetSize(1920, 1080, 90))
        assertEquals(720 to 960, StoryVideo.targetSize(1440, 1920, 0))
        assertEquals(720 to 1558, StoryVideo.targetSize(1080, 2337, 0)) // 2337 · 2/3 = 1558
        assertNull(StoryVideo.targetSize(720, 1280, 0))
        assertNull(StoryVideo.targetSize(480, 640, 0))
        assertNull(StoryVideo.targetSize(0, 0, 0))
    }
}
