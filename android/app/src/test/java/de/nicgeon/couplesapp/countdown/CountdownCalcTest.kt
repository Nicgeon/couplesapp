package de.nicgeon.couplesapp.countdown

import de.nicgeon.couplesapp.core.network.CountdownItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CountdownCalcTest {
    private val today = LocalDate.of(2026, 10, 14)
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    private fun item(id: String, date: String, title: String = id, kind: String = "custom", yearly: Boolean = false, created: String = "2026-10-01T08:00:00Z") =
        CountdownItem(id = id, kind = kind, title = title, date = date, yearly = yearly, createdAt = created)

    @Test fun `einmaliger Termin bleibt bei seinem Datum, auch wenn er vorbei ist`() {
        assertEquals(d(2026, 12, 5), CountdownCalc.nextOccurrence(d(2026, 12, 5), false, today))
        assertEquals(d(2026, 10, 5), CountdownCalc.nextOccurrence(d(2026, 10, 5), false, today))
    }

    @Test fun `jaehrlicher Termin springt aufs naechste Mal, heute zaehlt mit`() {
        assertEquals(d(2027, 2, 14), CountdownCalc.nextOccurrence(d(2024, 2, 14), true, today))
        assertEquals(today, CountdownCalc.nextOccurrence(d(2024, 10, 14), true, today))
        assertEquals(d(2026, 10, 15), CountdownCalc.nextOccurrence(d(2024, 10, 15), true, today))
        assertEquals(d(2027, 10, 13), CountdownCalc.nextOccurrence(d(2024, 10, 13), true, today))
        assertEquals(d(2027, 5, 1), CountdownCalc.nextOccurrence(d(2027, 5, 1), true, today)) // in der Zukunft erst ab seinem Datum
    }

    @Test fun `der 29 Februar faellt in Jahren ohne Schalttag auf den 28`() {
        assertEquals(d(2027, 2, 28), CountdownCalc.nextOccurrence(d(2024, 2, 29), true, today))
        assertEquals(d(2028, 2, 29), CountdownCalc.nextOccurrence(d(2024, 2, 29), true, d(2027, 10, 14)))
    }

    @Test fun `Tage und Jahre`() {
        assertEquals(17, CountdownCalc.daysLeft(d(2026, 10, 31), today))
        assertEquals(0, CountdownCalc.daysLeft(today, today))
        assertEquals(-9, CountdownCalc.daysLeft(d(2026, 10, 5), today))
        assertEquals(3, CountdownCalc.years(d(2024, 2, 14), d(2027, 2, 14)))
        assertEquals(0, CountdownCalc.years(d(2030, 5, 1), d(2027, 5, 1)))
    }

    @Test fun `Fortschritt bei jaehrlichen Terminen laeuft ueber das Jahr`() {
        // Jahrestag am 14.01.: letztes Mal 14.01.2026, nächstes 14.01.2027; am 14.10. sind 273 von 365 Tagen vorbei
        val p = CountdownCalc.progress(d(2024, 1, 14), d(2027, 1, 14), true, today, null)
        assertEquals(273f / 365f, p, 0.001f)
        assertEquals(1f, CountdownCalc.progress(d(2024, 10, 14), today, true, today, null), 0f) // am Tag selbst voll
    }

    @Test fun `Fortschritt bei einmaligen Terminen laeuft seit dem Anlegen`() {
        // angelegt am 4.10., Termin am 3.11. (30 Tage), heute am 14.10.: 10 von 30 Tagen vorbei
        assertEquals(10f / 30f, CountdownCalc.progress(d(2026, 11, 3), d(2026, 11, 3), false, today, d(2026, 10, 4)), 0.001f)
        assertEquals(0f, CountdownCalc.progress(d(2026, 11, 3), d(2026, 11, 3), false, today, null), 0f) // ohne Start bleibt der Balken leer
        assertEquals(1f, CountdownCalc.progress(d(2026, 10, 14), d(2026, 10, 14), false, today, d(2026, 10, 14)), 0f)
        assertEquals(0f, CountdownCalc.progress(d(2026, 11, 3), d(2026, 11, 3), false, today, today), 0f) // heute angelegt: noch nichts vorbei
    }

    @Test fun `erste Wiederkehr in der Zukunft rechnet seit dem Anlegen`() {
        // jährlich, aber das erste Datum liegt noch vor uns: kein Vorjahr, also zählt das Anlegen
        assertEquals(0.5f, CountdownCalc.progress(d(2026, 10, 24), d(2026, 10, 24), true, today, d(2026, 10, 4)), 0.001f)
    }

    @Test fun `Anlegedatum aus dem Zeitpunkt des Servers in der Zeitzone des Geraets`() {
        assertEquals(d(2026, 10, 14), CountdownCalc.createdDate("2026-10-14T01:30:00Z", ZoneOffset.UTC))
        assertEquals(d(2026, 10, 14), CountdownCalc.createdDate("2026-10-13T23:30:00Z", ZoneOffset.ofHours(2)))
        assertNull(CountdownCalc.createdDate("kaputt"))
        assertNull(CountdownCalc.createdDate(""))
    }

    @Test fun `Liste ordnet bevorstehende nach Tagen, den Jahrestag vor gleichem Tag und Vergangenes zuletzt`() {
        val items = listOf(
            item("a", "2026-12-05", "Konzert"),
            item("b", "2026-10-05", "Wochenende am See"),
            item("c", "2024-12-05", "", kind = KIND_ANNIVERSARY),
            item("d", "2024-10-20", "Geburtstag", yearly = true),
            item("e", "2026-10-09", "Altes"),
            item("f", "2026-10-31", "Urlaub")
        )
        val views = items.toViews(today)
        assertEquals(listOf("d", "f", "c", "a", "e", "b"), views.map { it.id })
        assertEquals(listOf(false, false, false, false, true, true), views.map { it.past })
        assertEquals(listOf(6, 17, 52, 52, -5, -9), views.map { it.days })
        val anniversary = views.first { it.isAnniversary }
        assertEquals(2, anniversary.years)
        assertEquals(d(2026, 12, 5), anniversary.next)
        assertEquals(0, views.first { it.id == "a" }.years)
    }

    @Test fun `Jahrestag und eigener Termin am selben Tag, der Jahrestag steht vorn`() {
        val views = listOf(item("x", "2026-12-05", "Aaa"), item("y", "2023-12-05", "", kind = KIND_ANNIVERSARY)).toViews(today)
        assertEquals(listOf("y", "x"), views.map { it.id })
    }

    @Test fun `naechster bevorstehender Termin`() {
        val views = listOf(item("a", "2026-10-05"), item("b", "2026-10-14"), item("c", "2026-11-01")).toViews(today)
        assertEquals("b", views.nextUpcoming()?.id)
        assertEquals(0, views.nextUpcoming()?.days)
        assertNull(listOf(item("a", "2026-10-05")).toViews(today).nextUpcoming())
        assertNull(emptyList<CountdownItem>().toViews(today).nextUpcoming())
    }

    @Test fun `kaputte Daten werden uebersprungen statt abzustuerzen`() {
        val views = listOf(item("a", "kein-datum"), item("b", "2026-11-01")).toViews(today)
        assertEquals(listOf("b"), views.map { it.id })
    }

    @Test fun `der Tag wechselt mit der Uhr des Geraets, nicht mit dem Stand des Servers`() {
        // Der Server hat gestern gerechnet (nextDate = 14.10., 0 Tage), das Gerät ist schon am 15.10.: jährlich springt aufs nächste Jahr
        val serverStale = CountdownItem(id = "j", kind = "custom", title = "Geburtstag", date = "2024-10-14", nextDate = "2026-10-14", daysLeft = 0, yearly = true)
        val v = listOf(serverStale).toViews(d(2026, 10, 15)).single()
        assertEquals(d(2027, 10, 14), v.next)
        assertEquals(364, v.days)
        assertFalse(v.past)
        // Einmalig: gestern war es, heute ist es vorbei
        val once = CountdownItem(id = "o", kind = "custom", title = "Konzert", date = "2026-10-14", nextDate = "2026-10-14", daysLeft = 0)
        assertTrue(listOf(once).toViews(d(2026, 10, 15)).single().past)
    }

    @Test fun `Kalender zeigt den naechsten Termin, beim Jahrestag dessen Bezeichnung`() {
        val views = listOf(
            item("a", "2026-12-05", "Konzert").copy(icon = "ticket"),
            item("b", "2023-10-20", "", kind = KIND_ANNIVERSARY).copy(icon = "ring"),
            item("c", "2026-10-05", "Vorbei")
        ).toViews(today)
        val cal = views.toCalendar("Jahrestag") as CountdownCalendar.Next
        assertEquals(CountdownCalendar.Next("Jahrestag", "ring", 6, true, 3), cal)
        assertEquals(CountdownCalendar.Empty, listOf(item("c", "2026-10-05")).toViews(today).toCalendar("Jahrestag"))
        assertEquals(CountdownCalendar.Empty, emptyList<CountdownView>().toCalendar("Jahrestag"))
        val heute = listOf(item("h", "2026-10-14", "Urlaub")).toViews(today).toCalendar("Jahrestag") as CountdownCalendar.Next
        assertEquals(0, heute.days)
        assertFalse(heute.anniversary)
    }

    @Test fun `Dekoration waechst Tag fuer Tag auf den Jahrestag zu`() {
        // Jahrestag am 14.12. (der dritte 2026)
        fun deco(todayIs: LocalDate) = listOf(item("a", "2023-12-14", "", kind = KIND_ANNIVERSARY)).toViews(todayIs).anniversaryDeco()
        assertEquals(AnniversaryDeco(), deco(d(2026, 10, 14)))   // noch 61 Tage
        assertEquals(AnniversaryDeco(), deco(d(2026, 12, 5)))    // noch 9 Tage
        assertEquals(AnniversaryDeco(1, 3), deco(d(2026, 12, 7)))    // noch 7 Tage: Wimpelkette
        assertEquals(AnniversaryDeco(1, 3), deco(d(2026, 12, 10)))   // noch 4 Tage
        assertEquals(AnniversaryDeco(2, 3), deco(d(2026, 12, 11)))   // noch 3 Tage: plus Ballons
        assertEquals(AnniversaryDeco(2, 3), deco(d(2026, 12, 13)))   // morgen
        assertEquals(AnniversaryDeco(3, 3), deco(d(2026, 12, 14)))   // heute: alles
        assertEquals(AnniversaryDeco(), deco(d(2026, 12, 15)))   // am Tag danach ist alles weg
    }

    @Test fun `Stufen der Dekoration nach den Tagen bis zum Jahrestag`() {
        assertEquals(0, AnniversaryDeco.stageFor(8))
        assertEquals(1, AnniversaryDeco.stageFor(7))
        assertEquals(1, AnniversaryDeco.stageFor(4))
        assertEquals(2, AnniversaryDeco.stageFor(3))
        assertEquals(2, AnniversaryDeco.stageFor(1))
        assertEquals(3, AnniversaryDeco.stageFor(0))
        assertEquals(0, AnniversaryDeco.stageFor(364))   // am Tag danach ist alles wieder weg
        assertEquals(0, AnniversaryDeco.stageFor(-1))
        assertEquals(false, AnniversaryDeco(0, 3).active)
        assertEquals(true, AnniversaryDeco(1, 3).active)
    }

    @Test fun `nur der Jahrestag schmueckt, eigene Termine und fehlender Jahrestag nicht`() {
        val custom = listOf(item("k", "2026-10-15", "Konzert"), item("j", "2025-10-16", "Geburtstag", yearly = true)).toViews(today)
        assertEquals(AnniversaryDeco(), custom.anniversaryDeco())
        assertEquals(AnniversaryDeco(), emptyList<CountdownView>().anniversaryDeco())
        // Jahrestag in 5 Tagen (der dritte), daneben ein eigener Termin morgen: es schmückt nur der Jahrestag
        val both = listOf(item("a", "2023-10-19", "", kind = KIND_ANNIVERSARY), item("k", "2026-10-15", "Konzert")).toViews(today)
        assertEquals(AnniversaryDeco(1, 3), both.anniversaryDeco())
    }

    @Test fun `am Tag selbst traegt die Dekoration die Zahl des Jahrestags`() {
        val views = listOf(item("a", "2023-10-14", "", kind = KIND_ANNIVERSARY)).toViews(today)
        assertEquals(AnniversaryDeco(3, 3), views.anniversaryDeco())
        // Datum liegt noch in der Zukunft (noch kein Jahrestag gefeiert): Schild ohne Zahl
        val planned = listOf(item("a", "2026-10-14", "", kind = KIND_ANNIVERSARY)).toViews(today)
        assertEquals(AnniversaryDeco(3, 0), planned.anniversaryDeco())
        // am Tag danach ist alles weg
        assertEquals(AnniversaryDeco(), listOf(item("a", "2023-10-14", "", kind = KIND_ANNIVERSARY)).toViews(today.plusDays(1)).anniversaryDeco())
    }
}
