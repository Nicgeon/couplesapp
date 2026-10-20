package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.memories.TimelineFilter
import de.nicgeon.couplesapp.memories.TimelineRow
import de.nicgeon.couplesapp.memories.buildTimeline
import de.nicgeon.couplesapp.memories.momentNote
import de.nicgeon.couplesapp.memories.momentTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/** Die Zeitleiste der Erinnerungen: Fotos und Momente nach Tag gemischt, gegliedert nach Monaten, mit Filtern. */
class TimelineTest {
    @Before fun setUp() = TestStrings.install()

    private val zone = ZoneId.of("UTC")
    private fun photo(id: String, at: String) = PhotoItem(id, at)
    private fun daily(day: String) = MomentItem(kind = "daily", day = day, text = "Frage?", myAnswer = "ja", partnerAnswer = "nein")
    private fun streak(day: String, n: Int) = MomentItem(kind = "milestone", day = day, code = "streak", n = n)
    private fun pet(day: String, code: String, name: String? = "Mimi") = MomentItem(kind = "pet", day = day, code = code, petName = name)
    private fun build(photos: List<PhotoItem>, moments: List<MomentItem>, filter: TimelineFilter = TimelineFilter.ALL) =
        buildTimeline(photos, moments, filter, Locale.GERMAN, zone)

    @Test fun `Momente stehen vor den Fotos desselben Tages, neueste Tage zuerst`() {
        val rows = build(
            listOf(photo("a", "2026-10-14T10:00:00Z"), photo("b", "2026-10-02T10:00:00Z")),
            listOf(daily("2026-10-14"), streak("2026-10-02", 7))
        )
        val kinds = rows.map { it::class.simpleName }
        assertEquals(listOf("Header", "Moment", "Photos", "Moment", "Photos"), kinds)
        assertEquals("daily", (rows[1] as TimelineRow.Moment).item.kind)
        assertEquals("a", (rows[2] as TimelineRow.Photos).items.single().id)
    }

    @Test fun `Monate werden gegliedert und zaehlen Fotos und Momente`() {
        val rows = build(
            listOf(photo("a", "2026-10-14T10:00:00Z"), photo("b", "2026-10-13T10:00:00Z"), photo("c", "2026-09-30T10:00:00Z")),
            listOf(daily("2026-10-14"), streak("2026-09-29", 30))
        )
        val headers = rows.filterIsInstance<TimelineRow.Header>()
        assertEquals(listOf("2026-10", "2026-09"), headers.map { it.key })
        assertEquals(listOf("Oktober 2026", "September 2026"), headers.map { it.label })
        assertEquals(listOf(3, 2), headers.map { it.count })
    }

    @Test fun `Fotos bilden Reihen zu je drei, ein Moment unterbricht die Reihe`() {
        val photos = (1..4).map { photo("p$it", "2026-10-1${it}T10:00:00Z") } // 11. bis 14.
        val rows = build(photos, listOf(daily("2026-10-12")))
        // 14., 13. (zwei Fotos), dann der Moment vom 12. unterbricht, danach 12.-Foto und 11.-Foto
        val photoRows = rows.filterIsInstance<TimelineRow.Photos>()
        assertEquals(listOf(2, 2), photoRows.map { it.items.size })
        assertEquals(1, rows.filterIsInstance<TimelineRow.Moment>().size)
    }

    @Test fun `Viele Fotos in Folge werden zu Reihen von drei`() {
        val photos = (1..7).map { photo("p$it", "2026-10-%02dT10:00:00Z".format(it)) }
        val rows = build(photos, emptyList(), TimelineFilter.PHOTOS)
        assertEquals(listOf(3, 3, 1), rows.filterIsInstance<TimelineRow.Photos>().map { it.items.size })
        assertEquals(7, rows.filterIsInstance<TimelineRow.Header>().single().count)
    }

    @Test fun `Filter zeigen nur ihre Art`() {
        val photos = listOf(photo("a", "2026-10-14T10:00:00Z"))
        val moments = listOf(daily("2026-10-13"), streak("2026-10-12", 7), pet("2026-10-11", "away"))
        assertTrue(build(photos, moments, TimelineFilter.PHOTOS).none { it is TimelineRow.Moment })
        assertEquals(listOf("daily"), build(photos, moments, TimelineFilter.QUESTIONS).filterIsInstance<TimelineRow.Moment>().map { it.item.kind })
        assertTrue(build(photos, moments, TimelineFilter.QUESTIONS).none { it is TimelineRow.Photos })
        assertEquals(listOf("milestone", "pet"), build(photos, moments, TimelineFilter.MILESTONES).filterIsInstance<TimelineRow.Moment>().map { it.item.kind })
        assertEquals(3, build(photos, moments, TimelineFilter.ALL).filterIsInstance<TimelineRow.Moment>().size)
    }

    @Test fun `Unlesbare Zeiten und Tage fallen weg, leer bleibt leer`() {
        assertTrue(build(listOf(photo("x", "kaputt")), listOf(daily("gestern"))).isEmpty())
        assertTrue(build(emptyList(), emptyList()).isEmpty())
    }

    @Test fun `Die Zeitzone entscheidet, an welchem Tag ein spaetes Foto steht`() {
        // 23:30 UTC am 31.10. ist in Berlin schon der 1.11.
        val rows = buildTimeline(listOf(photo("a", "2026-10-31T23:30:00Z")), emptyList(), TimelineFilter.ALL, Locale.GERMAN, ZoneId.of("Europe/Berlin"))
        assertEquals("2026-11", rows.filterIsInstance<TimelineRow.Header>().single().key)
    }

    @Test fun `Schluessel der Zeilen sind eindeutig`() {
        val photos = (1..6).map { photo("p$it", "2026-10-%02dT10:00:00Z".format(it)) }
        val rows = build(photos, listOf(daily("2026-10-03"), daily("2026-10-03"), streak("2026-09-01", 7)))
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test fun `Titel der Meilensteine und Haustier-Ereignisse`() {
        assertEquals("30 Tage in Folge", momentTitle(streak("2026-10-01", 30)))
        assertEquals("Ihr habt euch in der App verbunden", momentTitle(MomentItem("milestone", "2026-10-01", code = "joined")))
        assertEquals("Mimi ist weggelaufen", momentTitle(pet("2026-10-01", "away")))
        assertEquals("Mimi ist zurückgekommen", momentTitle(pet("2026-10-01", "returned")))
        assertEquals("Das Haustier ist weggelaufen", momentTitle(pet("2026-10-01", "away", name = null)))
        assertEquals("Frage?", momentTitle(daily("2026-10-01")))
    }

    @Test fun `Jahrestage nennen die Jahre, Fragen tragen keinen Zusatz`() {
        assertTrue(momentTitle(MomentItem("milestone", "2026-10-01", code = "anniversary", n = 1)).contains("1"))
        assertTrue(momentTitle(MomentItem("milestone", "2026-10-01", code = "anniversary", n = 2)).contains("2"))
        assertNull(momentNote(daily("2026-10-01")))
        assertNull(momentNote(pet("2026-10-01", "away")))
        assertEquals("Die Pflanze wächst weiter", momentNote(streak("2026-10-01", 7)))
    }

    @Test fun `Spiele-Filter zeigt nur Partien, die Meilensteine nie`() {
        val moments = listOf(
            MomentItem(kind = "game", day = "2026-10-10", code = "tictactoe", result = "win"), MomentItem(kind = "game", day = "2026-10-09", code = "wordle", result = "lose"),
            MomentItem(kind = "milestone", day = "2026-10-08", code = "streak", n = 7), MomentItem(kind = "pet", day = "2026-10-07", code = "away"),
            MomentItem(kind = "daily", day = "2026-10-06", text = "Frage?")
        )
        fun kinds(f: TimelineFilter) = build(emptyList(), moments, f).filterIsInstance<TimelineRow.Moment>().map { it.item.kind }
        assertEquals(listOf("game", "game"), kinds(TimelineFilter.GAMES))
        assertEquals(listOf("milestone", "pet"), kinds(TimelineFilter.MILESTONES))
        assertEquals(listOf("daily"), kinds(TimelineFilter.QUESTIONS))
        assertEquals(listOf("game", "game", "milestone", "pet", "daily"), kinds(TimelineFilter.ALL))
        // Eine Partie behält Art und Ausgang für die Karte
        val card = build(emptyList(), moments, TimelineFilter.GAMES).filterIsInstance<TimelineRow.Moment>().first().item
        assertEquals("tictactoe", card.code); assertEquals("win", card.result)
    }
}
