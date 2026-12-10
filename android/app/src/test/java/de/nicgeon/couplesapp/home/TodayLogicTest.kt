package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.games.GameKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Die „Heute“-Karte: was offen ist, in welcher Rangfolge und in welchem Raum. */
class TodayLogicTest {
    @Before fun strings() = TestStrings.install()

    private fun kinds(input: TodayInput) = todayEntries(input).map { it.kind }
    private val ben = TodayInput(partnerName = "Ben")

    @Test fun `nichts offen ergibt eine leere Liste`() {
        assertTrue(todayEntries(ben).isEmpty())
        assertTrue(todayEntries(ben.copy(petStatus = "OK", plantWilt = 0, countdownDays = 5, countdownName = "Urlaub")).isEmpty())
    }

    @Test fun `alles offen steht in der Rangfolge der Karte`() {
        val all = ben.copy(
            gameInvites = 1, gameTurns = 1, dailyOpen = true, petName = "Mimi", petStatus = "HUNGRY", plantWilt = 1, reviewNew = true,
            vouchersToConfirm = 1, countdownDays = 0, countdownName = "Urlaub", yearTalkYears = 3, weekTalkWaiting = true, adventureWaiting = 1,
            thanksUnread = 2, goodNewsWaiting = 1, quarrelWaiting = 1, offlineMinutesLeft = 30
        )
        assertEquals(
            listOf(TodayKind.OFFLINE, TodayKind.QUARREL, TodayKind.GOOD_NEWS, TodayKind.GAME, TodayKind.DAILY, TodayKind.THANKS, TodayKind.PET, TodayKind.STREAK, TodayKind.REVIEW, TodayKind.WEEK_TALK, TodayKind.ADVENTURE, TodayKind.YEAR_TALK, TodayKind.VOUCHER, TodayKind.COUNTDOWN),
            kinds(all)
        )
        assertEquals(TodayKind.entries, kinds(all))
    }

    @Test fun `das Wochengespraech nur, wenn die andere Person schon versiegelt hat`() {
        val e = todayEntries(ben.copy(weekTalkWaiting = true)).single()
        assertEquals(TodayKind.WEEK_TALK, e.kind)
        assertEquals("Ben wartet auf dein Wochengespräch", e.title)
        assertEquals(0, e.room)
        assertTrue(todayEntries(ben.copy(weekTalkWaiting = false)).isEmpty())
    }

    @Test fun `ein Abenteuer-Vorschlag wartet im Wohnzimmer`() {
        val e = todayEntries(ben.copy(adventureWaiting = 1)).single()
        assertEquals(TodayKind.ADVENTURE, e.kind)
        assertEquals("Ben schlägt ein Abenteuer vor", e.title)
        assertEquals(0, e.room)
    }

    @Test fun `ein neuer Danke-Zettel liegt im Glas in der Kueche, bis er aufgefaltet ist`() {
        val e = todayEntries(ben.copy(thanksUnread = 1)).single()
        assertEquals(TodayKind.THANKS, e.kind)
        assertEquals("Ben hat dir einen Danke-Zettel geschrieben", e.title)
        assertEquals("Er liegt im Glas auf der Arbeitsplatte", e.sub)
        assertEquals(1, e.room)
        // mehrere Zettel: trotzdem nur ein Eintrag, ohne Zahl
        assertEquals(listOf(TodayKind.THANKS), kinds(ben.copy(thanksUnread = 3)))
        assertTrue(todayEntries(ben.copy(thanksUnread = 0)).isEmpty())
    }

    @Test fun `eine gute Nachricht wartet auf Antwort ganz vorn, ohne Raum und ohne Zahl`() {
        val e = todayEntries(ben.copy(goodNewsWaiting = 1, gameTurns = 1)).first()
        assertEquals(TodayKind.GOOD_NEWS, e.kind)
        assertEquals("Ben hat eine gute Nachricht", e.title)
        assertEquals("Frag nach und freu dich mit", e.sub)
        assertEquals(-1, e.room)
        assertEquals(listOf(TodayKind.GOOD_NEWS), kinds(ben.copy(goodNewsWaiting = 3)))
        assertTrue(todayEntries(ben.copy(goodNewsWaiting = 0)).isEmpty())
    }

    @Test fun `eine gereichte Hand steht noch vor allem anderen, ohne Raum und ohne Zahl, nie mit dem Satz`() {
        val e = todayEntries(ben.copy(quarrelWaiting = 2, goodNewsWaiting = 1, gameTurns = 1)).first()
        assertEquals(TodayKind.QUARREL, e.kind)
        assertEquals("Ben reicht dir die Hand", e.title)
        assertEquals("Ein Satz wartet auf deine Antwort", e.sub)
        assertEquals(-1, e.room)
        assertEquals(listOf(TodayKind.QUARREL), kinds(ben.copy(quarrelWaiting = 3)))
        assertTrue(todayEntries(ben.copy(quarrelWaiting = 0)).isEmpty())
    }

    @Test fun `eine laufende Offline-Zeit steht ganz vorn im Wohnzimmer, mit den Minuten`() {
        val e = todayEntries(ben.copy(offlineMinutesLeft = 42, quarrelWaiting = 1)).first()
        assertEquals(TodayKind.OFFLINE, e.kind)
        assertEquals("Ihr seid offline", e.title)
        assertEquals("noch 42 Minuten · die Kerze brennt", e.sub)
        assertEquals(0, e.room)
        assertEquals("noch 1 Minute · die Kerze brennt", todayEntries(ben.copy(offlineMinutesLeft = 1)).single().sub)
        assertTrue(todayEntries(ben.copy(offlineMinutesLeft = null)).isEmpty())
    }

    @Test fun `das Jahresgespraech steht in der Kueche mit den Jahren`() {
        val e = todayEntries(ben.copy(yearTalkYears = 3)).single()
        assertEquals(TodayKind.YEAR_TALK, e.kind)
        assertEquals(1, e.room)
        assertEquals("3 Jahre zusammen", e.sub)
        assertTrue(todayEntries(ben.copy(yearTalkYears = 0)).isEmpty())
    }

    @Test fun `ein Spiel nennt die Art, mehrere nennen die Zahl`() {
        val one = todayEntries(ben.copy(gameTurns = 1, gameKind = GameKind.TICTACTOE.wire)).single()
        assertEquals(t(R.string.today_game_turn, "Ben"), one.title)
        assertEquals(t(GameKind.TICTACTOE.title), one.sub)
        val two = todayEntries(ben.copy(gameInvites = 1, gameTurns = 1)).single()
        // eine Einladung geht vor „du bist dran“
        assertEquals(t(R.string.today_game_invite, "Ben"), two.title)
        assertEquals("2 Spiele warten", two.sub)
        // eine unbekannte Art fällt auf die Zahl zurück
        assertEquals("1 Spiel wartet", todayEntries(ben.copy(gameTurns = 1, gameKind = "neu")).single().sub)
    }

    @Test fun `das Haustier meldet sich bei Hunger, Traurigkeit und Weglaufen, nicht wenn es ihm gut geht`() {
        assertEquals(t(R.string.pet_notice_hungry_title, "Mimi"), todayEntries(ben.copy(petName = "Mimi", petStatus = "HUNGRY")).single().title)
        assertEquals(t(R.string.pet_notice_sad_title, "Mimi"), todayEntries(ben.copy(petName = "Mimi", petStatus = "SAD")).single().title)
        assertEquals(t(R.string.pet_notice_away_title, "Mimi"), todayEntries(ben.copy(petName = "Mimi", petStatus = "AWAY")).single().title)
        assertTrue(todayEntries(ben.copy(petName = "Mimi", petStatus = "OK")).isEmpty())
        // ohne Namen steht das Wort „Haustier“
        assertEquals(t(R.string.pet_notice_hungry_title, t(R.string.common_haustier)), todayEntries(ben.copy(petStatus = "HUNGRY")).single().title)
    }

    @Test fun `die Pflanze zählt nur, solange sie noch zu retten ist`() {
        assertTrue(kinds(ben.copy(plantWilt = 1)).contains(TodayKind.STREAK))
        assertTrue(kinds(ben.copy(plantWilt = 2)).contains(TodayKind.STREAK))
        assertFalse(kinds(ben.copy(plantWilt = 3)).contains(TodayKind.STREAK))
        assertFalse(kinds(ben.copy(plantWilt = 0)).contains(TodayKind.STREAK))
    }

    @Test fun `Gutscheine nennen den Partner und die Zahl`() {
        val one = todayEntries(ben.copy(vouchersToConfirm = 1)).single()
        assertEquals(t(R.string.today_voucher_title, "Ben"), one.title)
        assertEquals(t(R.string.today_voucher_sub), one.sub)
        assertEquals("3 Gutscheine warten", todayEntries(ben.copy(vouchersToConfirm = 3)).single().sub)
    }

    @Test fun `ein Termin steht heute und morgen auf der Karte, heute nur bis zum Wegtippen`() {
        assertEquals(t(R.string.today_countdown_today), todayEntries(ben.copy(countdownDays = 0, countdownName = "Urlaub")).single().title)
        assertTrue(todayEntries(ben.copy(countdownDays = 0, countdownName = "Urlaub", countdownDismissed = true)).isEmpty())
        val tomorrow = todayEntries(ben.copy(countdownDays = 1, countdownName = "Urlaub")).single()
        assertEquals(t(R.string.today_countdown_tomorrow), tomorrow.title)
        assertEquals("Urlaub", tomorrow.sub)
        assertTrue(todayEntries(ben.copy(countdownDays = 2, countdownName = "Urlaub")).isEmpty())
        assertTrue(todayEntries(ben.copy(countdownDays = 0, countdownName = null)).isEmpty())
    }

    @Test fun `die Räume - Küche für Frage, Spiele und Gutscheine, Wohnzimmer für den Rest`() {
        val all = todayEntries(
            ben.copy(
                gameTurns = 1, dailyOpen = true, petStatus = "SAD", plantWilt = 1, reviewNew = true, vouchersToConfirm = 1,
                countdownDays = 1, countdownName = "Urlaub"
            )
        )
        val room = all.associate { it.kind to it.room }
        assertEquals(1, room.getValue(TodayKind.GAME))
        assertEquals(1, room.getValue(TodayKind.DAILY))
        assertEquals(1, room.getValue(TodayKind.VOUCHER))
        listOf(TodayKind.PET, TodayKind.STREAK, TodayKind.REVIEW, TodayKind.COUNTDOWN).forEach { assertEquals("$it", 0, room.getValue(it)) }
        assertTrue(all.hasOpenIn(0))
        assertTrue(all.hasOpenIn(1))
        assertFalse(todayEntries(ben.copy(dailyOpen = true)).hasOpenIn(0))
        assertFalse(todayEntries(ben.copy(reviewNew = true)).hasOpenIn(1))
        assertFalse(emptyList<TodayEntry>().hasOpenIn(0))
    }

    @Test fun `ohne Namen steht das Wort Partner`() {
        assertEquals(t(R.string.today_game_turn, t(R.string.common_partner)), todayEntries(TodayInput(partnerName = " ", gameTurns = 1)).single().title)
    }

    @Test fun `Eine Frage von damals hat ihren eigenen Satz`() {
        val plain = todayEntries(TodayInput("Ben", dailyOpen = true)).single()
        assertEquals("Frage des Tages", plain.title)
        assertEquals(false, plain.repeat)
        val repeat = todayEntries(TodayInput("Ben", dailyOpen = true, dailyRepeat = true)).single()
        assertEquals(TodayKind.DAILY, repeat.kind)
        assertEquals("Eine Frage von damals", repeat.title)
        assertEquals("Wie würdest du heute antworten?", repeat.sub)
        assertEquals(true, repeat.repeat)
        assertEquals(emptyList<TodayEntry>(), todayEntries(TodayInput("Ben", dailyRepeat = true)))
    }
}
