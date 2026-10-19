package de.nicgeon.couplesapp.points

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class PointsLogicTest {
    @Before fun setUp() = TestStrings.install()

    private val zone = ZoneId.of("Europe/Berlin")
    private val now = Instant.parse("2026-10-19T16:00:00Z") // 18:00 in Berlin

    private fun entry(kind: String, ref: String? = null, reason: String = "", amount: Int = 5, byPartner: Boolean = false, at: String = "2026-10-19T10:12:00Z", joke: Boolean = false, reverted: Boolean = false) =
        PointEntry("id", kind, amount, reason, joke, byPartner, ref, reverted, at)

    @Test fun `Herkunft einer Buchung aus Art und Referenz`() {
        assertEquals(EntrySource.STREAK, entry("activity", "streak:2026-10-19").source())
        assertEquals(EntrySource.DAILY, entry("activity", "daily:2026-10-19").source())
        assertEquals(EntrySource.QUIZ, entry("activity", "quiz:abc").source())
        assertEquals(EntrySource.PET, entry("activity", "pet:2026-10-19:2").source())
        assertEquals(EntrySource.HUG, entry("activity", "hug:2026-10-19T10:12:00Z").source())
        assertEquals(EntrySource.OTHER, entry("activity", "zukunft:1").source())
        assertEquals(EntrySource.GIFT, entry("gift").source())
        assertEquals(EntrySource.DEDUCT, entry("deduct").source())
        assertEquals(EntrySource.BOUGHT, entry("purchase", "purchase:1").source())
        assertEquals(EntrySource.ITEM, entry("purchase", "item:monstera").source())
        assertEquals(EntrySource.REFUND, entry("refund", "refund:1").source())
        assertEquals(EntrySource.AMENDS, entry("amends", "amends:1:breakfast").source())
        assertEquals(EntrySource.RESET, entry("reset").source())
        assertEquals(EntrySource.OTHER, entry("unbekannt").source())
    }

    @Test fun `Texte im Verlauf`() {
        assertEquals("Euer Tag ist erfüllt", entry("activity", "streak:x").title())
        assertEquals("Danke fürs Kochen", entry("gift", reason = "Danke fürs Kochen").title())
        assertEquals("Geschenk", entry("gift").title())
        assertEquals("Abzug", entry("deduct", reason = " ").title())
        assertEquals("Massage gekauft", entry("purchase", "purchase:1", reason = "Massage").title())
        assertEquals("Zubehör gekauft: Monstera", entry("purchase", "item:monstera").title())
        assertEquals("Massage zurückgegeben", entry("refund", "refund:1", reason = "Massage").title())
        assertEquals("Wiedergutmachung: Frühstück machen", entry("amends", "amends:1:breakfast").title())
        assertEquals("Wiedergutmachung: Eis kaufen", entry("amends", "amends:1:custom", reason = "Eis kaufen").title())
        assertEquals("Stand zurückgesetzt", entry("reset").title())
    }

    @Test fun `unbekanntes Zubehör zeigt seinen Schluessel`() {
        assertEquals("ufo", itemName("ufo"))
        assertEquals("Monstera", itemName("monstera"))
    }

    @Test fun `Wann und von wem`() {
        assertTrue(entry("activity", "streak:x", at = "2026-10-19T10:12:00Z").subtitle("Ben", now, zone).startsWith("Heute, 12:12"))
        assertTrue(entry("gift", byPartner = true, at = "2026-10-18T19:05:00Z").subtitle("Ben", now, zone).startsWith("Von Ben · Gestern, "))
        assertTrue(entry("reset", byPartner = true).subtitle("Ben", now, zone).startsWith("Von Ben, auf den Stand von vor 24 Stunden"))
        assertEquals("", pointsWhen("kaputt", now, zone))
    }

    @Test fun `Vorzeichen`() {
        assertEquals("+20", pointsSigned(20))
        assertEquals("−10", pointsSigned(-10))
        assertEquals("+0", pointsSigned(0))
        assertEquals("20 Punkte", pointsSpoken(20))
        assertEquals("minus 10 Punkte", pointsSpoken(-10))
    }

    @Test fun `fehlende Punkte und Stand danach`() {
        assertEquals(30, missingPoints(120, 150))
        assertEquals(0, missingPoints(150, 150))
        assertEquals(0, missingPoints(200, 150))
        assertEquals(105, balanceAfter(85, 20, deduct = false))
        assertEquals(75, balanceAfter(85, 10, deduct = true))
    }

    @Test fun `Wiedergutmachungen, bei denen ich etwas tun soll, zaehlen und stehen vorn`() {
        val list = listOf(
            Amends("1", "date", "", 20, "open", mine = true, createdAt = "2026-10-17T10:00:00Z"),
            Amends("2", "breakfast", "", 15, "reported", mine = false, createdAt = "2026-10-16T10:00:00Z"),
            Amends("3", "dishes", "", 10, "reported", mine = true, createdAt = "2026-10-18T10:00:00Z"),
            Amends("4", "flowers", "", 10, "open", mine = false, createdAt = "2026-10-19T10:00:00Z")
        )
        assertEquals(2, list.actionCount()) // 1: ich soll melden, 2: ich soll bestätigen
        assertEquals(listOf("3", "2", "4", "1"), list.sortedForDisplay().map { it.id }) // gemeldete zuerst, je neuester vorn
    }

    @Test fun `Katalog der Wiedergutmachungen`() {
        assertEquals("Date planen", amendsLabel("date", ""))
        assertEquals("Eis kaufen", amendsLabel("custom", "Eis kaufen"))
        assertEquals("Wiedergutmachung", amendsLabel("custom", ""))
        assertEquals("Wiedergutmachung", amendsLabel("zukunft", ""))
        assertTrue(AMENDS_SUGGESTIONS.all { it.second in 1..100 })
    }

    @Test fun `alle Zubehoerteile haben Namen`() {
        assertTrue(ACCESSORY_KEYS.all { itemNameRes(it) != 0 })
    }

    @Test fun `Text wird bereinigt und gekuerzt`() {
        assertEquals("Danke fürs Kochen", de.nicgeon.couplesapp.points.cleanText("  Danke \n fürs  Kochen ", 60))
        assertEquals("a".repeat(60), de.nicgeon.couplesapp.points.cleanText("a".repeat(100), 60))
        assertEquals("💜".repeat(40), de.nicgeon.couplesapp.points.cleanText("💜".repeat(50), 40))
    }

    @Test fun `Gutschein-Entwurf aus dem Titel des Angebots`() {
        val d = voucherDraftFor("  Kinoabend  ")
        assertEquals("Kinoabend", d.title)
        assertEquals("", d.description)
        assertEquals(null, d.validUntil)
        // BonBon verlangt mindestens zwei Zeichen
        assertTrue(voucherDraftFor("x").title.codePointCount(0, voucherDraftFor("x").title.length) >= 2)
        assertEquals("Ab", voucherDraftFor("Ab").title)
    }

    @Test fun `Angebote nach Versprechen und Gutscheinen getrennt`() {
        val offers = listOf(Offer("1", "Massage", 50), Offer("2", "Kino", 20, voucher = true), Offer("3", "Film", 10), Offer("4", "Essen", 30, voucher = true))
        assertEquals(listOf("1", "3"), offers.promises().map { it.id })
        assertEquals(listOf("2", "4"), offers.voucherOffers().map { it.id })
        assertEquals(offers.size, offers.promises().size + offers.voucherOffers().size)
    }
}
