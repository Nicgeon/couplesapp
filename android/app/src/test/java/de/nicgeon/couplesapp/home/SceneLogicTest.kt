package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.voucher.Voucher
import de.nicgeon.couplesapp.voucher.VoucherCan
import de.nicgeon.couplesapp.voucher.VoucherStatus
import de.nicgeon.couplesapp.voucher.VoucherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Lebendige Möbel: wie voll das Glas aussieht, Rucksack, Spielbrett, Päckchen, Kerze, Veränderungen und die Texte für Bildschirmleser und Liste. */
class SceneLogicTest {
    @Before fun strings() = TestStrings.install()

    @Test fun `das Glas füllt sich erst einzeln, dann langsamer und ist bei 40 voll`() {
        assertEquals(0, SceneLogic.jarPapers(0))
        assertEquals(0, SceneLogic.jarPapers(-3))
        assertEquals((1..6).toList(), (1..6).map { SceneLogic.jarPapers(it) })
        assertEquals(7, SceneLogic.jarPapers(7))
        assertEquals(SceneLogic.JAR_SPOTS, SceneLogic.jarPapers(40))
        assertEquals(SceneLogic.JAR_SPOTS, SceneLogic.jarPapers(500))
        // nie weniger Zettel, wenn einer dazukommt
        (0 until 60).forEach { assertTrue(SceneLogic.jarPapers(it + 1) >= SceneLogic.jarPapers(it)) }
        assertEquals(JarFill.EMPTY, SceneLogic.jarFill(0))
        assertEquals(JarFill.FEW, SceneLogic.jarFill(3))
        assertEquals(JarFill.HALF, SceneLogic.jarFill(12))
        assertEquals(JarFill.FULL, SceneLogic.jarFill(40))
    }

    @Test fun `der Rucksack zeigt Karte, gepackt und Aufnäher`() {
        assertEquals(PackView(), SceneLogic.pack(null, 0))
        assertTrue(SceneLogic.pack(null, 2).card)
        assertTrue(SceneLogic.pack(ScenePack(waiting = true), 0).card)
        val packed = SceneLogic.pack(ScenePack(accepted = true, days = 3, patches = (1..9).map { "k$it" }), 0)
        assertTrue(packed.packed)
        assertFalse(packed.card)
        assertEquals(3, packed.days)
        assertEquals(6, packed.patches.size)
        // Tage gibt es nur, wenn etwas angenommen ist
        assertNull(SceneLogic.pack(ScenePack(days = 3), 0).days)
    }

    @Test fun `auf dem Spielbrett geht Einladung vor meinem Zug vor dem der anderen Person`() {
        assertEquals(BoardGame.IDLE, SceneLogic.gameBoard(0, 0, 0))
        assertEquals(BoardGame.INVITE, SceneLogic.gameBoard(1, 1, 1))
        assertEquals(BoardGame.MY_TURN, SceneLogic.gameBoard(0, 2, 1))
        assertEquals(BoardGame.THEIR_TURN, SceneLogic.gameBoard(0, 0, 1))
    }

    private fun voucher(status: VoucherStatus, recipient: Boolean = true, expired: Boolean = false, confirm: Boolean = false) = Voucher(
        id = "v", title = "", description = "", emoji = "", theme = VoucherTheme.entries.first(), validUntil = null, status = status, createdAt = 0,
        requestedAt = null, redeemedAt = null, expired = expired, isGiver = !recipient, isRecipient = recipient,
        can = VoucherCan(redeem = false, withdraw = false, confirm = confirm, decline = false, cancel = false)
    )

    @Test fun `Päckchen zählen offene Gutscheine an mich, höchstens drei`() {
        assertEquals(0 to false, SceneLogic.gifts(emptyList()))
        assertEquals(1 to false, SceneLogic.gifts(listOf(voucher(VoucherStatus.OPEN), voucher(VoucherStatus.REDEEMED), voucher(VoucherStatus.OPEN, expired = true))))
        // Gutscheine, die ich verschenkt habe, liegen nicht auf meinem Tisch
        assertEquals(0 to false, SceneLogic.gifts(listOf(voucher(VoucherStatus.OPEN, recipient = false))))
        assertEquals(3 to false, SceneLogic.gifts(List(5) { voucher(VoucherStatus.OPEN) }))
        // Wartet einer auf meine Bestätigung, steht mindestens ein Päckchen offen da
        assertEquals(1 to true, SceneLogic.gifts(listOf(voucher(VoucherStatus.REQUESTED, recipient = false, confirm = true))))
    }

    @Test fun `die Kerze brennt herunter`() {
        assertEquals(1f, SceneLogic.candleLeft(30, 30), 0.001f)
        assertEquals(0.5f, SceneLogic.candleLeft(15, 30), 0.001f)
        assertEquals(0f, SceneLogic.candleLeft(-2, 30), 0.001f)
        assertEquals(1f, SceneLogic.candleLeft(5, 0), 0.001f)
    }

    @Test fun `Bewegungen nur bei echten Veränderungen, nie beim ersten Laden`() {
        val a = HomeScene(board = SceneBoard(listOf("travel")), thanks = SceneThanks(3), ideas = 2)
        assertEquals(SceneLogic.Changes(), SceneLogic.changes(null, a))
        assertEquals(SceneLogic.Changes(), SceneLogic.changes(a, a))
        val b = a.copy(
            board = SceneBoard(listOf("travel", "home"), goal = true, cheered = true), thanks = SceneThanks(4), ideas = 3, pack = ScenePack(accepted = true)
        )
        assertEquals(SceneLogic.Changes(newDream = true, cheer = true, newNote = true, newIdea = true, packed = true), SceneLogic.changes(a, b))
        // Weniger ist keine Bewegung (etwas erledigt oder entfernt)
        assertEquals(SceneLogic.Changes(), SceneLogic.changes(b.copy(pack = ScenePack()), a))
    }

    @Test fun `Texte nennen den Stand ohne Inhalte`() {
        assertEquals("noch leer", LivelyTexts.board(SceneBoard()))
        assertNull(LivelyTexts.board(null))
        assertEquals(
            "3 Träume angepinnt, einer mit Termin, ein Ziel wurde heute angefeuert",
            LivelyTexts.board(SceneBoard(listOf("a", "b", "c"), planned = 0, goal = true, cheered = true))
        )
        assertEquals("nichts geplant", LivelyTexts.pack(PackView(), "Ben"))
        assertEquals("gepackt, morgen geht’s los, ein Aufnäher für Erlebtes", LivelyTexts.pack(PackView(packed = true, days = 1, patches = listOf("cook")), "Ben"))
        assertEquals("gepackt, heute geht’s los", LivelyTexts.pack(PackView(packed = true, days = 0), "Ben"))
        assertEquals("das Glas ist halb voll", LivelyTexts.jar(SceneThanks(10), 0, "Ben"))
        assertNull(LivelyTexts.jar(null, 0, "Ben"))
        assertNull(LivelyTexts.ideas(0))
        assertEquals("eine offene Idee im Glas", LivelyTexts.ideas(1))
        assertEquals("das Glas ist voller Ideen", LivelyTexts.ideas(10))
        assertEquals("noch 12 Minuten", LivelyTexts.candle(true, 12))
        assertNull(LivelyTexts.candle(false, 12))
        assertEquals("ein Gutschein wartet auf deine Bestätigung", LivelyTexts.gifts(1, true))
        assertEquals("2 offene Gutscheine für dich", LivelyTexts.gifts(2, false))
        assertEquals("Ben ist dran", LivelyTexts.games(BoardGame.THEIR_TURN, "Ben"))
        assertNull(LivelyTexts.games(BoardGame.IDLE, "Ben"))
        assertEquals("Pinnwand. Noch leer", LivelyTexts.describe("Pinnwand.", "noch leer"))
        assertEquals("Pinnwand", LivelyTexts.describe("Pinnwand", null))
        assertEquals("Noch leer", LivelyTexts.subtitle("noch leer", "x"))
        assertEquals("x", LivelyTexts.subtitle(null, "x"))
    }
}
