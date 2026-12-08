package de.nicgeon.couplesapp.thanks

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.random.Random

/** Die reinen Regeln des Dankbarkeitsglases. */
class ThanksLogicTest {
    @Before fun strings() = TestStrings.install()

    private val now = Instant.parse("2026-12-08T12:00:00Z")
    private fun note(id: String, mine: Boolean, read: Boolean, daysAgo: Long = 0, heart: Boolean = false) =
        ThanksNote(id, text = if (mine || read) "Danke $id" else "", mine = mine, read = read, heart = heart, createdAt = now.minusSeconds(daysAgo * 86_400).toString())

    @Test fun `gefaltet an mich, im Glas und Zurücknehmen`() {
        val o = ThanksOverview(listOf(note("a", false, false), note("b", false, true), note("c", true, false), note("d", true, true)))
        assertEquals(listOf("a"), ThanksLogic.unreadForMe(o).map { it.id })
        assertEquals(listOf("b", "c", "d"), ThanksLogic.inJar(o).map { it.id })
        assertTrue(ThanksLogic.canWithdraw(o.notes[2]))
        assertFalse(ThanksLogic.canWithdraw(o.notes[3])) // schon aufgefaltet
        assertFalse(ThanksLogic.canWithdraw(o.notes[1])) // nicht meiner
        assertTrue(ThanksLogic.unreadForMe(null).isEmpty())
    }

    @Test fun `schreiben bis zur Tagesgrenze, ziehen ab zwei Zetteln zum Wiederlesen`() {
        assertTrue(ThanksLogic.canWrite(ThanksOverview(writtenToday = 9, perDay = 10)))
        assertFalse(ThanksLogic.canWrite(ThanksOverview(writtenToday = 10, perDay = 10)))
        assertFalse(ThanksLogic.canDraw(ThanksOverview(listOf(note("a", true, false), note("b", false, false)))))
        assertTrue(ThanksLogic.canDraw(ThanksOverview(listOf(note("a", true, false), note("b", false, true)))))
    }

    @Test fun `ziehen nimmt lieber alte Zettel, nie gefaltete und nicht zweimal denselben hintereinander`() {
        val notes = listOf(note("neu", true, false, 2), note("alt", false, true, 40), note("gefaltet", false, false, 90))
        repeat(20) { assertEquals("alt", ThanksLogic.draw(notes, now, Random(it))?.id) }
        // ist der alte gerade gezogen, kommt der andere
        repeat(20) { assertEquals("neu", ThanksLogic.draw(notes, now, Random(it), exclude = "alt")?.id) }
        // nur einer im Glas: der darf wiederkommen
        assertEquals("neu", ThanksLogic.draw(listOf(note("neu", true, false)), now, Random(1), exclude = "neu")?.id)
        assertNull(ThanksLogic.draw(listOf(note("gefaltet", false, false)), now, Random(1)))
    }

    @Test fun `ohne alte Zettel zieht es aus allen`() {
        val notes = listOf(note("x", true, false, 1), note("y", false, true, 3))
        val seen = (0 until 40).mapNotNull { ThanksLogic.draw(notes, now, Random(it))?.id }.toSet()
        assertEquals(setOf("x", "y"), seen)
    }

    @Test fun `das Glas zeigt so viele Zettel wie darin liegen, höchstens vierzehn`() {
        assertEquals(0, ThanksLogic.papers(ThanksOverview()))
        assertEquals(3, ThanksLogic.papers(ThanksOverview(List(3) { note("$it", true, false) })))
        assertEquals(14, ThanksLogic.papers(ThanksOverview(List(40) { note("$it", true, false) })))
    }

    @Test fun `Tage heißen heute, gestern, Wochentag oder Datum`() {
        val today = LocalDate.of(2026, 12, 8)
        assertEquals("heute", ThanksLogic.dayOf(today, today, Locale.GERMAN))
        assertEquals("gestern", ThanksLogic.dayOf(today.minusDays(1), today, Locale.GERMAN))
        assertEquals("Samstag", ThanksLogic.dayOf(today.minusDays(3), today, Locale.GERMAN))
        assertNotEquals("", ThanksLogic.dayOf(today.minusDays(20), today, Locale.GERMAN))
        assertEquals("heute", ThanksLogic.dayLabel("2026-12-08T09:00:00Z", now, ZoneId.of("Europe/Berlin"), Locale.GERMAN))
        assertEquals("", ThanksLogic.dayLabel("kaputt", now))
        assertEquals("Di.", ThanksLogic.weekDay("2026-12-08", Locale.GERMAN))
        assertEquals("Tue", ThanksLogic.weekDay("2026-12-08", Locale.ENGLISH))
        assertEquals("", ThanksLogic.weekDay("", Locale.GERMAN))
    }

    @Test fun `von dir, von Ben und Anfänge zum Weiterschreiben`() {
        assertEquals("von dir", ThanksLogic.fromLine(true, "Ben"))
        assertEquals("von Ben", ThanksLogic.fromLine(false, "Ben"))
        assertEquals("Danke, dass du ", ThanksLogic.ideaStart("Danke, dass du …"))
        assertEquals("Ohne dich hätte ich ", ThanksLogic.ideaStart("Ohne dich hätte ich ..."))
        assertEquals(3, ThanksLogic.IDEAS.size)
        assertEquals(listOf("honey", "rose", "sage", "sky", "lilac"), ThanksLogic.COLORS)
    }
}
