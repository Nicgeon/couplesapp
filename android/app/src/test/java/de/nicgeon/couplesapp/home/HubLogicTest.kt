package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Die Verteiler-Seiten: Gruppen, Zeilen, Stand und Kennzeichen. */
class HubLogicTest {
    @Before fun strings() = TestStrings.install()

    private val ben = HubFacts(partnerName = "Ben", petName = "Mimi")
    private fun rows(f: HubFacts) = togetherGroups(f).flatMap { it.rows }.associateBy { it.target }

    @Test fun `Ihr zwei hat fuenf Gruppen in fester Reihenfolge`() {
        val groups = togetherGroups(ben)
        assertEquals(listOf(t(R.string.hub_group_daily), t(R.string.hub_group_care), t(R.string.hub_group_play), t(R.string.hub_group_plan), t(R.string.hub_group_reward)), groups.map { it.label })
        assertEquals(
            listOf(
                listOf(HubTarget.DAILY, HubTarget.STREAK, HubTarget.PET, HubTarget.THANKS),
                listOf(HubTarget.GOOD_NEWS, HubTarget.OFFLINE, HubTarget.QUARREL),
                listOf(HubTarget.QUIZ, HubTarget.GAMES),
                listOf(HubTarget.LISTS, HubTarget.DREAMS, HubTarget.ADVENTURES, HubTarget.COUNTDOWN),
                listOf(HubTarget.POINTS, HubTarget.VOUCHERS)
            ),
            groups.map { g -> g.rows.map { it.target } }
        )
    }

    @Test fun `Nichts ist offen, also tragen die Zeilen kein Kennzeichen`() {
        assertTrue(rows(ben.copy(streakDays = 3)).values.all { it.chip == null })
    }

    @Test fun `die Frage des Tages zeigt Offen, solange sie auf Antwort wartet`() {
        assertEquals(t(R.string.hub_chip_open), rows(ben.copy(dailyOpen = true)).getValue(HubTarget.DAILY).chip)
        assertEquals(t(R.string.hub_daily_open), rows(ben.copy(dailyOpen = true)).getValue(HubTarget.DAILY).sub)
        assertNull(rows(ben).getValue(HubTarget.DAILY).chip)
    }

    @Test fun `das Dankbarkeitsglas zeigt Neu, solange ein Zettel an mich gefaltet ist`() {
        val fresh = rows(ben.copy(thanksUnread = 2)).getValue(HubTarget.THANKS)
        assertEquals(t(R.string.hub_chip_new), fresh.chip)
        assertEquals(t(R.string.thanks_new_from, "Ben"), fresh.sub)
        val quiet = rows(ben).getValue(HubTarget.THANKS)
        assertNull(quiet.chip)
        assertEquals(t(R.string.thanks_list_subtitle), quiet.sub)
    }

    @Test fun `gute Nachrichten zeigen Neu, solange eine auf meine Antwort wartet`() {
        val fresh = rows(ben.copy(goodNewsWaiting = 1)).getValue(HubTarget.GOOD_NEWS)
        assertEquals(t(R.string.hub_chip_new), fresh.chip)
        assertEquals(t(R.string.today_goodnews_title, "Ben"), fresh.sub)
        val quiet = rows(ben).getValue(HubTarget.GOOD_NEWS)
        assertNull(quiet.chip)
        assertEquals(t(R.string.goodnews_list_subtitle), quiet.sub)
    }

    @Test fun `Wenn's knirscht zeigt Neu, solange ein Satz an mich auf Antwort wartet`() {
        val fresh = rows(ben.copy(quarrelWaiting = 1)).getValue(HubTarget.QUARREL)
        assertEquals(t(R.string.hub_chip_new), fresh.chip)
        assertEquals("Ben reicht dir die Hand", fresh.sub)
        val quiet = rows(ben).getValue(HubTarget.QUARREL)
        assertNull(quiet.chip)
        assertEquals(t(R.string.quarrel_list_subtitle), quiet.sub)
    }

    @Test fun `Zusammen offline zeigt Laeuft, eine Frage an mich Neu und meine Frage ohne Kennzeichen`() {
        val running = rows(ben.copy(offlineStage = de.nicgeon.couplesapp.offline.OfflineStage.RUNNING, offlineMinutesLeft = 12)).getValue(HubTarget.OFFLINE)
        assertEquals(t(R.string.hub_chip_running), running.chip)
        assertEquals("Läuft · noch 12 Min.", running.sub)
        val invited = rows(ben.copy(offlineStage = de.nicgeon.couplesapp.offline.OfflineStage.INVITED)).getValue(HubTarget.OFFLINE)
        assertEquals(t(R.string.hub_chip_new), invited.chip)
        assertEquals("Ben möchte offline sein, mit dir", invited.sub)
        val asked = rows(ben.copy(offlineStage = de.nicgeon.couplesapp.offline.OfflineStage.ASKED)).getValue(HubTarget.OFFLINE)
        assertNull(asked.chip)
        assertEquals("Wartet auf Ben", asked.sub)
        val idle = rows(ben).getValue(HubTarget.OFFLINE)
        assertNull(idle.chip)
        assertEquals(t(R.string.offline_list_subtitle), idle.sub)
    }

    @Test fun `der Streak nennt die Tage, und nur eine welkende Pflanze bekommt ein Kennzeichen`() {
        assertNull(rows(ben.copy(streakDays = 12, plantWilt = 0)).getValue(HubTarget.STREAK).chip)
        assertEquals(t(R.string.hub_chip_wilting), rows(ben.copy(streakDays = 12, plantWilt = 1)).getValue(HubTarget.STREAK).chip)
        assertEquals(t(R.string.hub_chip_wilting), rows(ben.copy(streakDays = 12, plantWilt = 2)).getValue(HubTarget.STREAK).chip)
        // zerfallen: nichts mehr zu retten, der Text sagt es, ein Kennzeichen braucht es nicht
        val crumbled = rows(ben.copy(plantWilt = 3)).getValue(HubTarget.STREAK)
        assertNull(crumbled.chip)
        assertEquals(t(R.string.streak_zerfallen_short), crumbled.sub)
    }

    @Test fun `das Haustier meldet Hunger, Traurigkeit und Weglaufen`() {
        assertEquals(t(R.string.hub_chip_hungry), rows(ben.copy(petStatus = "HUNGRY")).getValue(HubTarget.PET).chip)
        assertEquals(t(R.string.hub_chip_sad), rows(ben.copy(petStatus = "SAD")).getValue(HubTarget.PET).chip)
        assertEquals(t(R.string.hub_chip_away), rows(ben.copy(petStatus = "AWAY")).getValue(HubTarget.PET).chip)
        val ok = rows(ben).getValue(HubTarget.PET)
        assertNull(ok.chip)
        assertEquals(t(R.string.hub_pet_ok, "Mimi"), ok.sub)
    }

    @Test fun `Spiele - Einladung vor Zug, sonst ruhig`() {
        assertEquals(t(R.string.hub_chip_invite), rows(ben.copy(gameInvites = 1, gameTurns = 1)).getValue(HubTarget.GAMES).chip)
        assertEquals(t(R.string.hub_chip_turn), rows(ben.copy(gameTurns = 2)).getValue(HubTarget.GAMES).chip)
        val quiet = rows(ben).getValue(HubTarget.GAMES)
        assertNull(quiet.chip)
        assertEquals(t(R.string.games_list_subtitle), quiet.sub)
    }

    @Test fun `ein Termin heute oder morgen bekommt ein Kennzeichen, spaeter nur die Zeile`() {
        val today = rows(ben.copy(countdownName = "Urlaub", countdownDays = 0)).getValue(HubTarget.COUNTDOWN)
        assertEquals(t(R.string.hub_chip_today), today.chip)
        assertTrue(today.sub.startsWith("Urlaub"))
        assertEquals(t(R.string.hub_chip_tomorrow), rows(ben.copy(countdownName = "Urlaub", countdownDays = 1)).getValue(HubTarget.COUNTDOWN).chip)
        assertNull(rows(ben.copy(countdownName = "Urlaub", countdownDays = 17)).getValue(HubTarget.COUNTDOWN).chip)
        assertEquals(t(R.string.countdown_list_subtitle), rows(ben).getValue(HubTarget.COUNTDOWN).sub)
    }

    @Test fun `Gutscheine zum Bestaetigen sind neu, Punkte nennen den Stand`() {
        assertEquals(t(R.string.hub_chip_new), rows(ben.copy(vouchersToConfirm = 1)).getValue(HubTarget.VOUCHERS).chip)
        assertEquals(t(R.string.today_voucher_sub), rows(ben.copy(vouchersToConfirm = 1)).getValue(HubTarget.VOUCHERS).sub)
        assertNull(rows(ben).getValue(HubTarget.VOUCHERS).chip)
        assertEquals(t(R.string.points_list_sub, 27), rows(ben.copy(points = 27)).getValue(HubTarget.POINTS).sub)
        assertEquals(t(R.string.points_shop), rows(ben).getValue(HubTarget.POINTS).sub)
    }

    @Test fun `ohne Namen des Partners steht Partner statt einer leeren Stelle`() {
        val sub = rows(HubFacts(gameInvites = 1)).getValue(HubTarget.GAMES).sub
        assertTrue(sub, sub.contains(t(R.string.common_partner)))
    }

    @Test fun `der Satz fuer den Bildschirmleser nennt Titel, Stand und Kennzeichen`() {
        val row = HubRow(HubTarget.DAILY, "Frage des Tages", "Noch nicht beantwortet", "Offen")
        assertEquals("Frage des Tages, Noch nicht beantwortet, Offen", row.description)
        assertEquals("Quiz", HubRow(HubTarget.QUIZ, "Quiz", "").description)
    }

    @Test fun `Erinnerungen - vier Rueckblicke, der Wochenrueckblick ist neu, wenn er bereitliegt`() {
        val g = memoryLooks(ben)
        assertEquals(t(R.string.hub_group_looks), g.label)
        assertEquals(listOf(HubTarget.REVIEW, HubTarget.WEEK_TALK, HubTarget.MOOD_HISTORY, HubTarget.GAMES_HISTORY), g.rows.map { it.target })
        assertTrue(g.rows.all { it.chip == null })
        assertEquals(t(R.string.hub_chip_new), memoryLooks(ben.copy(reviewNew = true)).rows.first().chip)
    }

    @Test fun `Wochengespraech - Stand ohne Texte, offen nur solange mein Brief fehlt`() {
        val base = de.nicgeon.couplesapp.talk.WeekTalk(week = "2026-12-07", opensAt = "2026-12-13T17:00:00Z", closesAt = "2026-12-20T17:00:00Z")
        // Noch nicht geladen oder außerhalb des Fensters: wann es öffnet
        assertEquals(t(R.string.hub_talk_soon), weekTalkRow(ben).sub)
        assertEquals(t(R.string.hub_talk_soon), weekTalkRow(ben.copy(weekTalk = base)).sub)
        // Schreiben: Dauer und Kennzeichen; ist Ben schon fertig, steht das dabei
        val write = weekTalkRow(ben.copy(weekTalk = base.copy(open = true)))
        assertEquals(t(R.string.talk_card_minutes), write.sub)
        assertEquals(t(R.string.hub_chip_open), write.chip)
        val benDone = weekTalkRow(ben.copy(weekTalk = base.copy(open = true, partnerSealed = true)))
        assertEquals(t(R.string.talk_card_minutes) + " · " + t(R.string.talk_card_partner_done, "Ben"), benDone.sub)
        // Versiegelt und offen: ohne Kennzeichen
        val sealed = weekTalkRow(ben.copy(weekTalk = base.copy(open = true, mineSealed = true)))
        assertEquals(t(R.string.talk_card_sealed), sealed.sub)
        assertEquals(null, sealed.chip)
        val both = weekTalkRow(ben.copy(weekTalk = base.copy(mineSealed = true, partnerSealed = true)))
        assertEquals(t(R.string.talk_card_open), both.sub)
        assertEquals(null, both.chip)
        assertEquals(t(R.string.talk_title), both.title)
    }

    @Test fun `Frage des Tages - eine Frage von damals sagt das in der Zeile`() {
        val daily = rows(ben.copy(dailyOpen = true, dailyRepeat = true))[HubTarget.DAILY]!!
        assertEquals(t(R.string.hub_daily_repeat), daily.sub)
        assertEquals(t(R.string.hub_chip_open), daily.chip)
        // Beantwortet: die gewohnte Zeile, auch wenn es eine von damals war
        assertEquals(t(R.string.daily_list_subtitle), rows(ben.copy(dailyRepeat = true))[HubTarget.DAILY]!!.sub)
    }
}
