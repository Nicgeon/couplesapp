package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.network.ReviewCountdown
import de.nicgeon.couplesapp.core.network.ReviewListHighlight
import de.nicgeon.couplesapp.core.network.ReviewLists
import de.nicgeon.couplesapp.core.network.ReviewGameKind
import de.nicgeon.couplesapp.core.network.ReviewGames
import de.nicgeon.couplesapp.core.network.ReviewPoints
import de.nicgeon.couplesapp.core.network.ReviewTouches
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.review.ReviewTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReviewTextsTest {
    @Before fun strings() = TestStrings.install()

    private fun week(touches: ReviewTouches = ReviewTouches(), lists: ReviewLists = ReviewLists()) =
        ReviewWeek(weekStart = "2026-10-05", weekEnd = "2026-10-11", weekNumber = 41, touches = touches, lists = lists)

    @Test
    fun `ohne Zeichen kein Satz, mit Zeichen Summe, Verteilung und gemeinsame Umarmungen`() {
        assertNull(ReviewTexts.touchStory(week(), "Anna", "Ben"))
        val s = ReviewTexts.touchStory(week(touches = ReviewTouches(sentMe = 17, sentPartner = 15, hugsTogether = 2)), "Anna", "Ben")!!
        assertEquals("Ihr habt euch 32 kleine Zeichen geschickt (Anna 17, Ben 15). 2 Umarmungen habt ihr gemeinsam bis zum Ende gehalten.", s)
        assertEquals("Ihr habt euch 1 kleines Zeichen geschickt (Anna 1, Ben 0).", ReviewTexts.touchStory(week(touches = ReviewTouches(sentMe = 1)), "Anna", "Ben"))
    }

    @Test
    fun `Listenarten, nur was erledigt wurde`() {
        assertEquals("", ReviewTexts.listKinds(week()))
        assertEquals("3× Date-Ideen · 1× Wunschliste", ReviewTexts.listKinds(week(lists = ReviewLists(done = 4, dates = 3, wish = 1))))
    }

    @Test
    fun `Wartezeit erst ab einer Woche, ab 60 Tagen in Monaten`() {
        assertNull(ReviewTexts.waited(6))
        assertEquals("stand 1 Woche auf eurer Liste", ReviewTexts.waited(7))
        assertEquals("stand 3 Wochen auf eurer Liste", ReviewTexts.waited(25))
        assertEquals("stand 2 Monate auf eurer Liste", ReviewTexts.waited(60))
        assertEquals("stand 5 Monate auf eurer Liste", ReviewTexts.waited(170))
    }

    @Test
    fun `Zusatz zu einem hervorgehobenen Punkt`() {
        assertNull(ReviewTexts.highlightNote(ReviewListHighlight("Brunch", "dates", hasPhoto = false, waitedDays = 2)))
        assertEquals("mit einem Foto in euren Erinnerungen", ReviewTexts.highlightNote(ReviewListHighlight("Minigolf", "dates", hasPhoto = true, waitedDays = 3)))
        assertEquals("mit einem Foto in euren Erinnerungen, stand 2 Wochen auf eurer Liste", ReviewTexts.highlightNote(ReviewListHighlight("Minigolf", "dates", hasPhoto = true, waitedDays = 15)))
    }

    @Test
    fun `erreichte Termine und der naechste`() {
        assertEquals("Es war so weit: Konzert.", ReviewTexts.reachedLine(ReviewCountdown(title = "Konzert")))
        val anniv = ReviewTexts.reachedLine(ReviewCountdown(kind = "anniversary", title = "", years = 3))
        assertTrue(anniv, anniv.contains("Jahrestag") && anniv.contains("3 Jahre"))
        assertEquals("Es war so weit: Jahrestag.", ReviewTexts.reachedLine(ReviewCountdown(kind = "anniversary", title = "", years = 0)))
        assertEquals("Als Nächstes: Urlaub, in 17 Tagen.", ReviewTexts.nextLine(ReviewCountdown(title = "Urlaub", daysLeft = 17)))
        assertNotNull(ReviewTexts.countdownTitle(ReviewCountdown()))
    }

    @Test
    fun `Punkte der Woche - nur was es gibt, nie ein Grund`() {
        fun story(p: ReviewPoints) = ReviewTexts.pointsStory(week().copy(points = p), "Ben")
        assertNull(story(ReviewPoints()))
        assertEquals("Eure gemeinsamen Tage haben dir 23 Punkte gebracht.", story(ReviewPoints(earned = 23)))
        assertEquals("Eure gemeinsamen Tage haben dir 1 Punkt gebracht.", story(ReviewPoints(earned = 1)))
        assertEquals("Du hast Ben 20 geschenkt, und Ben dir 7.", story(ReviewPoints(gave = 20, received = 7)))
        assertEquals("Du hast Ben 20 Punkte geschenkt.", story(ReviewPoints(gave = 20)))
        assertEquals("Ben hat dir 7 Punkte geschenkt.", story(ReviewPoints(received = 7)))
        assertEquals("Eure gemeinsamen Tage haben dir 5 Punkte gebracht. Ben hat dir 3 Punkte geschenkt. 2 Käufe im Shop.", story(ReviewPoints(earned = 5, received = 3, purchases = 2)))
        assertEquals("1 Kauf im Shop.", story(ReviewPoints(purchases = 1)))
    }

    @Test
    fun `Spiele der Woche - Arten und Ausgang, nie ein Inhalt`() {
        fun story(g: ReviewGames) = ReviewTexts.gamesStory(week().copy(games = g), "Ben")
        assertNull(story(ReviewGames()))
        assertEquals(
            "Ihr habt 4 Partien zu Ende gespielt: Tic-Tac-Toe 2×, Memory 1×, Wörter-Duell 1×. Du hast 2 gewonnen, Ben 1. 1 Partie ging ohne Sieger aus.",
            story(ReviewGames(4, 2, 1, 1, 0, listOf(ReviewGameKind("tictactoe", 2), ReviewGameKind("memory", 1), ReviewGameKind("wordle", 1))))
        )
        assertEquals("Ihr habt 1 Partie zu Ende gespielt: Wahrheit oder Pflicht 1×. 1 Partie ging ohne Sieger aus.", story(ReviewGames(1, 0, 0, 0, 1, listOf(ReviewGameKind("truthdare", 1)))))
        assertEquals("Ihr habt 2 Partien zu Ende gespielt: Vier gewinnt 2×. Du hast 0 gewonnen, Ben 2.", story(ReviewGames(2, 0, 2, 0, 0, listOf(ReviewGameKind("connect4", 2)))))
        // Unbekannte Arten fallen weg, die Zahl bleibt
        assertEquals("Ihr habt 1 Partie zu Ende gespielt. Du hast 1 gewonnen, Ben 0.", story(ReviewGames(1, 1, 0, 0, 0, listOf(ReviewGameKind("neu", 1)))))
    }
}
