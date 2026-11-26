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
        assertEquals(EntrySource.GAME, entry("activity", "game:abc", reason = "connect4").source())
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
        assertEquals(EntrySource.DEBUG, entry("debug").source())
        assertEquals(EntrySource.SURPRISE, entry("purchase", "gift:1").source())
        assertEquals(EntrySource.SURPRISE_BACK, entry("refund", "giftrefund:1").source())
        assertEquals(EntrySource.OTHER, entry("unbekannt").source())
    }

    @Test fun `Texte im Verlauf`() {
        assertEquals("Euer Tag ist erfüllt", entry("activity", "streak:x").title())
        assertEquals("Frage des Tages beantwortet", entry("activity", "daily:x").title())
        assertEquals("Vier gewinnt zu Ende gespielt", entry("activity", "game:x", reason = "connect4").title())
        assertEquals("Partie zu Ende gespielt", entry("activity", "game:x").title())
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
        assertTrue(entry("purchase", "item:lights", byPartner = true, at = "2026-10-18T19:05:00Z").subtitle("Ben", now, zone).startsWith("Ben hat es ausgesucht · Gestern, "))
        // Gemeinsames nennt niemanden, auch wenn der Server es dem Partner zuordnet
        assertTrue(entry("activity", "game:x", byPartner = true).subtitle("Ben", now, zone).startsWith("Heute, "))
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
    }

    @Test fun `alte Wiedergutmachungen bleiben im Verlauf lesbar`() {
        assertEquals("Date planen", amendsLabel("date", ""))
        assertEquals("Eis kaufen", amendsLabel("custom", "Eis kaufen"))
        assertEquals("Wiedergutmachung", amendsLabel("zukunft", ""))
    }

    @Test fun `alle Zubehoerteile haben Namen`() {
        assertTrue(ACCESSORY_KEYS.all { itemNameRes(it) != 0 })
    }

    @Test fun `Text wird bereinigt und gekuerzt`() {
        assertEquals("Danke fürs Kochen", de.nicgeon.couplesapp.points.cleanText("  Danke \n fürs  Kochen ", 60))
        assertEquals("a".repeat(60), de.nicgeon.couplesapp.points.cleanText("a".repeat(100), 60))
        assertEquals("💜".repeat(40), de.nicgeon.couplesapp.points.cleanText("💜".repeat(50), 40))
    }

    @Test fun `Gutschein-Entwurf aus dem Text des Wunsches`() {
        val d = voucherDraftFor("  Kinoabend  ")
        assertEquals("Kinoabend", d.title)
        assertEquals("", d.description)
        assertEquals(null, d.validUntil)
        // BonBon verlangt mindestens zwei Zeichen
        assertTrue(voucherDraftFor("x").title.codePointCount(0, voucherDraftFor("x").title.length) >= 2)
        assertEquals("Ab", voucherDraftFor("Ab").title)
    }

    @Test fun `Woche - nur die Teile, zu denen es etwas gibt`() {
        assertEquals("Diese Woche ist noch nichts dazugekommen. Euer gemeinsamer Tag bringt 10.", weekLine(PointsWeek(), 10))
        assertEquals("Diese Woche +48 aus 5 gemeinsamen Tagen, 3 Antworten und 2 Spielen", weekLine(PointsWeek(48, days = 5, daily = 3, games = 2), 10))
        assertEquals("Diese Woche +10 aus einem gemeinsamen Tag", weekLine(PointsWeek(10, days = 1), 10))
        assertEquals("Diese Woche +8 aus einer Antwort und einem Quiz", weekLine(PointsWeek(8, daily = 1, quiz = 1), 10))
        assertEquals("Diese Woche +3", weekLine(PointsWeek(3), 10))
    }

    @Test fun `Besitzform des Namens`() {
        assertEquals("Bens", possessive("Ben", "de"))
        assertEquals("Jonas’", possessive("Jonas", "de"))
        assertEquals("Max’", possessive("Max", "de"))
        assertEquals("Ben’s", possessive("Ben", "en"))
        assertEquals("James’", possessive("James", "en"))
    }

    @Test fun `seit wann ein Wunsch auf dem Zettel steht`() {
        assertEquals("seit heute", wishSince("2026-10-19T06:00:00Z", now, zone))
        assertEquals("seit gestern", wishSince("2026-10-18T10:00:00Z", now, zone))
        assertEquals("seit 3 Tagen", wishSince("2026-10-16T10:00:00Z", now, zone))
        assertEquals("seit einer Woche", wishSince("2026-10-12T10:00:00Z", now, zone))
        assertEquals("seit 2 Wochen", wishSince("2026-10-05T10:00:00Z", now, zone))
        assertEquals("seit 3 Monaten", wishSince("2026-07-19T10:00:00Z", now, zone))
        assertEquals("", wishSince("kaputt", now, zone))
    }

    @Test fun `wer einen Wunsch erfuellt hat und wann`() {
        fun wish(byMe: Boolean, voucher: Boolean, at: String) = Wish("1", "Massage", mine = !byMe, status = "fulfilled", voucher = voucher, fulfilledByMe = byMe, fulfilledAt = at)
        assertEquals("von dir · heute", wish(true, false, "2026-10-19T09:00:00Z").fulfilledLine("Ben", now, zone, java.util.Locale.GERMAN))
        assertEquals("von dir, als Gutschein · gestern", wish(true, true, "2026-10-18T09:00:00Z").fulfilledLine("Ben", now, zone, java.util.Locale.GERMAN))
        assertEquals("von Ben · Donnerstag", wish(false, false, "2026-10-15T09:00:00Z").fulfilledLine("Ben", now, zone, java.util.Locale.GERMAN))
        assertEquals("von Ben, als Gutschein · 01.10.2026", wish(false, true, "2026-10-01T09:00:00Z").fulfilledLine("Ben", now, zone, java.util.Locale.GERMAN))
    }

    @Test fun `Ideen fuer Wuensche passen ins Feld`() {
        assertTrue(WISH_IDEAS.isNotEmpty())
        assertTrue(WISH_IDEAS.all { de.nicgeon.couplesapp.core.i18n.t(it).length in 2..40 })
    }
}
