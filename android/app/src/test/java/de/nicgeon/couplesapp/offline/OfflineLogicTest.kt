package de.nicgeon.couplesapp.offline

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** Zusammen offline (Roadmap Punkt 29): Stand, Minuten, Ring, „Danach“ und die Zeilen. */
class OfflineLogicTest {
    @Before fun strings() = TestStrings.install()

    private val now = Instant.parse("2026-12-10T18:00:00Z")
    private fun at(minutes: Long) = now.plusSeconds(minutes * 60).toString()
    private fun invite(mine: Boolean, expiresIn: Long = 30) = OfflineInvite("i1", mine, 60, at(-30), at(expiresIn))
    private fun run(startedAgo: Long, minutes: Int = 60) = OfflineRun("r1", true, minutes, at(-startedAgo), at(minutes - startedAgo))

    @Test fun `ohne Stand und ohne Offenes ist nichts los`() {
        assertEquals(OfflineStage.IDLE, OfflineLogic.stage(null, now))
        assertEquals(OfflineStage.IDLE, OfflineLogic.stage(OfflineOverview(), now))
    }

    @Test fun `meine Frage wartet, die Frage an mich laedt ein, eine abgelaufene zaehlt nicht mehr`() {
        assertEquals(OfflineStage.ASKED, OfflineLogic.stage(OfflineOverview(invite = invite(mine = true)), now))
        assertEquals(OfflineStage.INVITED, OfflineLogic.stage(OfflineOverview(invite = invite(mine = false)), now))
        assertEquals(invite(mine = false), OfflineLogic.inviteToMe(OfflineOverview(invite = invite(mine = false)), now))
        assertNull(OfflineLogic.inviteToMe(OfflineOverview(invite = invite(mine = true)), now))
        assertEquals(OfflineStage.IDLE, OfflineLogic.stage(OfflineOverview(invite = invite(mine = false, expiresIn = -1)), now))
        assertNull(OfflineLogic.inviteToMe(OfflineOverview(invite = invite(mine = false, expiresIn = -1)), now))
    }

    @Test fun `die laufende Zeit geht vor und endet mit ihrem Ende`() {
        val o = OfflineOverview(running = run(startedAgo = 20))
        assertEquals(OfflineStage.RUNNING, OfflineLogic.stage(o, now))
        assertEquals(o.running, OfflineLogic.runningNow(o, now))
        assertEquals(OfflineStage.IDLE, OfflineLogic.stage(o, now.plusSeconds(41 * 60)))
        assertNull(OfflineLogic.runningNow(o, now.plusSeconds(41 * 60)))
        assertEquals(Instant.parse(at(40)), OfflineLogic.quietUntil(o, now))
        assertNull(OfflineLogic.quietUntil(OfflineOverview(), now))
    }

    @Test fun `die Minuten werden aufgerundet und fallen nie unter eins, solange die Zeit laeuft`() {
        val r = run(startedAgo = 20)
        assertEquals(40, OfflineLogic.minutesLeft(r, now))
        assertEquals(40, OfflineLogic.minutesLeft(r, now.plusSeconds(10)))
        assertEquals(1, OfflineLogic.minutesLeft(r, now.plusSeconds(40 * 60 - 5)))
        assertEquals(0, OfflineLogic.minutesLeft(r, now.plusSeconds(40 * 60)))
        assertEquals(0, OfflineLogic.minutesLeft(null, now))
    }

    @Test fun `der Ring zeigt den abgelaufenen Teil`() {
        assertEquals(1f / 3f, OfflineLogic.progress(run(startedAgo = 20), now), 0.001f)
        assertEquals(0f, OfflineLogic.progress(null, now), 0f)
        assertEquals(1f, OfflineLogic.progress(run(startedAgo = 90), now), 0f)
    }

    @Test fun `Danach steht einmal da, bis es gesehen ist, und nie waehrend einer neuen Zeit`() {
        val done = OfflineDone("d1", minutes = 60, planned = 60, endedAt = at(-1), counts = true)
        assertEquals(done, OfflineLogic.doneToShow(OfflineOverview(last = done), null, now))
        assertNull(OfflineLogic.doneToShow(OfflineOverview(last = done), "d1", now))
        assertNull(OfflineLogic.doneToShow(OfflineOverview(last = done, running = run(startedAgo = 1)), null, now))
    }

    @Test fun `Titel und Satz von Danach, ohne Vorwurf`() {
        val planned = OfflineDone("d1", minutes = 60, planned = 60, counts = true)
        assertEquals("60 Minuten zusammen offline", OfflineLogic.doneTitle(planned))
        assertEquals(R.string.offline_done_sub, OfflineLogic.doneSub(planned))
        val early = OfflineDone("d2", minutes = 25, planned = 60, early = true, counts = true)
        assertEquals("Ihr wart 25 Minuten offline", OfflineLogic.doneTitle(early))
        assertEquals(R.string.offline_done_sub_early, OfflineLogic.doneSub(early))
        val short = OfflineDone("d3", minutes = 1, planned = 30, early = true, counts = false)
        assertEquals("Ihr wart 1 Minute offline", OfflineLogic.doneTitle(short))
        assertEquals(R.string.offline_done_sub_short, OfflineLogic.doneSub(short))
        assertTrue(t(OfflineLogic.doneSub(short)).contains("15"))
    }

    @Test fun `die Zeile nennt den Stand`() {
        assertEquals("Läuft · noch 40 Min.", OfflineLogic.hubLine(OfflineOverview(running = run(startedAgo = 20)), "Ben", now))
        assertEquals("Ben möchte offline sein, mit dir", OfflineLogic.hubLine(OfflineOverview(invite = invite(mine = false)), "Ben", now))
        assertEquals("Wartet auf Ben", OfflineLogic.hubLine(OfflineOverview(invite = invite(mine = true)), "Ben", now))
        assertEquals(t(R.string.offline_list_subtitle), OfflineLogic.hubLine(OfflineOverview(), "Ben", now))
    }

    @Test fun `vier Ideen, nichts zum Antippen`() {
        assertEquals(listOf("Spazieren gehen", "Zusammen kochen", "Ein Brettspiel", "Einfach reden"), OfflineLogic.IDEAS.map { t(it) })
    }
}
