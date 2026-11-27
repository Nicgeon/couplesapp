package de.nicgeon.couplesapp.dreams

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class DreamsLogicTest {
    @Before fun setUp() = TestStrings.install()

    private val today = LocalDate.of(2026, 11, 27)
    private fun dream(id: String, horizon: String = "year", status: String = "dream", planDate: String? = null, livedOn: String? = null) =
        Dream(id, "Traum $id", horizon = horizon, status = status, planDate = planDate, livedOn = livedOn)

    @Test fun `offene Traeume nach Horizont, leere Gruppen fallen weg, erlebte getrennt`() {
        val all = listOf(dream("a", "someday"), dream("b", "year"), dream("c", "year", "lived", livedOn = "2026-06-01"), dream("d", "year", "plan", "2027-02-14"), dream("e", "five", "lived", livedOn = "2026-09-01"))
        assertEquals(listOf("year" to listOf("b", "d"), "someday" to listOf("a")), DreamsLogic.grouped(all).map { (h, l) -> h to l.map { it.id } })
        assertEquals(listOf("e", "c"), DreamsLogic.lived(all).map { it.id })
    }

    @Test fun `Stand als Text mit Tagen bis zum Termin`() {
        assertEquals("geträumt", DreamsLogic.stateLine(dream("a"), today))
        assertEquals("geplant · 14. Feb. 2027 · noch 79 Tage", DreamsLogic.stateLine(dream("a", status = "plan", planDate = "2027-02-14"), today, Locale.GERMAN))
        assertEquals("geplant · 28. Nov. · morgen", DreamsLogic.stateLine(dream("a", status = "plan", planDate = "2026-11-28"), today, Locale.GERMAN))
        assertEquals("geplant · 27. Nov. · heute", DreamsLogic.stateLine(dream("a", status = "plan", planDate = "2026-11-27"), today, Locale.GERMAN))
        assertEquals("erlebt · 1. Juni", DreamsLogic.stateLine(dream("a", status = "lived", livedOn = "2026-06-01"), today, Locale.GERMAN))
        assertEquals("Feb 14, 2027 · noch 79 Tage", DreamsLogic.planLine(dream("a", status = "plan", planDate = "2027-02-14"), today, Locale.ENGLISH))
        assertEquals("geplant", DreamsLogic.stateLine(dream("a", status = "plan", planDate = "kaputt"), today))
        assertEquals(79, DreamsLogic.daysUntil("2027-02-14", today))
        assertNull(DreamsLogic.daysUntil(null, today))
    }

    @Test fun `geschafft im Monat, im Vorjahr mit Jahr`() {
        val now = Instant.parse("2026-11-27T12:00:00Z")
        val zone = ZoneId.of("Europe/Berlin")
        assertEquals("im Juni", DreamsLogic.doneWhen("2026-06-10T10:00:00Z", now, zone, Locale.GERMAN))
        assertEquals("im Dezember 2025", DreamsLogic.doneWhen("2025-12-10T10:00:00Z", now, zone, Locale.GERMAN))
        assertEquals("", DreamsLogic.doneWhen(null, now, zone, Locale.GERMAN))
    }

    @Test fun `Anfeuerungen heute, gestern, sonst das Datum`() {
        val now = Instant.parse("2026-11-27T12:00:00Z")
        val zone = ZoneId.of("Europe/Berlin")
        assertEquals("heute", DreamsLogic.cheerWhen("2026-11-27T08:00:00Z", now, zone, Locale.GERMAN))
        assertEquals("gestern", DreamsLogic.cheerWhen("2026-11-26T08:00:00Z", now, zone, Locale.GERMAN))
        assertEquals("20. Nov.", DreamsLogic.cheerWhen("2026-11-20T08:00:00Z", now, zone, Locale.GERMAN))
    }

    @Test fun `Vorschlaege fuers Jahresgespraech ohne dieses Jahr und ohne Erlebtes`() {
        val all = listOf(dream("a", "someday"), dream("b", "year"), dream("c", "five"), dream("d", "five", "lived", livedOn = "2026-01-01"))
        assertEquals(listOf("c", "a"), DreamsLogic.talkCandidates(all).map { it.id })
    }

    @Test fun `jede Art, jeder Horizont und jede Reaktion hat einen Namen`() {
        assertTrue(DreamsLogic.CATEGORIES.map { de.nicgeon.couplesapp.core.i18n.t(DreamsLogic.categoryLabel(it)) }.all { it.isNotBlank() })
        assertEquals(listOf("Dieses Jahr", "In fünf Jahren", "Irgendwann"), DreamsLogic.HORIZONS.map { de.nicgeon.couplesapp.core.i18n.t(DreamsLogic.horizonLabel(it)) })
        assertEquals(listOf("Du schaffst das", "Stolz auf dich", "Ich helf dir"), DreamsLogic.CHEERS.map { de.nicgeon.couplesapp.core.i18n.t(DreamsLogic.cheerLabel(it)) })
    }
}
