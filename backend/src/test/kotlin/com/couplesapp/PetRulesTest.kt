package com.couplesapp

import com.couplesapp.routes.PetAction
import com.couplesapp.routes.PetDenial
import com.couplesapp.routes.PetStatus
import com.couplesapp.routes.denialFor
import com.couplesapp.routes.petStatus
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PetRulesTest {
    private val now = Instant.parse("2026-01-10T12:00:00Z")

    @Test
    fun `Stufen folgen der Zeit seit der letzten Zuwendung`() {
        assertEquals(PetStatus.OK, petStatus(now.minus(Duration.ofHours(23)), null, now))
        assertEquals(PetStatus.HUNGRY, petStatus(now.minus(Duration.ofHours(24)), null, now))
        assertEquals(PetStatus.SAD, petStatus(now.minus(Duration.ofHours(49)), null, now))
        assertEquals(PetStatus.AWAY, petStatus(now.minus(Duration.ofHours(72)), null, now))
    }

    @Test
    fun `weggelaufen bleibt weg bis es zurueckgeholt wird`() {
        assertEquals(PetStatus.AWAY, petStatus(now, now.minusSeconds(5), now))
    }

    @Test
    fun `ein weggelaufenes Tier nimmt keine Aktion an`() {
        assertIs<PetDenial.Away>(denialFor(PetAction.FEED, PetStatus.AWAY, null, null, now))
    }

    @Test
    fun `waehrend einer Aktion sind alle anderen gesperrt`() {
        val until = now.plusSeconds(20)
        val denial = denialFor(PetAction.PAT, PetStatus.OK, until, null, now)
        assertEquals(PetDenial.Busy(until), denial)
        assertNull(denialFor(PetAction.PAT, PetStatus.OK, now.minusSeconds(1), null, now))
    }

    @Test
    fun `dieselbe Aktion hat eine eigene Wartezeit`() {
        val fed = now.minus(Duration.ofMinutes(10))
        assertEquals(PetDenial.Cooldown(fed.plus(PetAction.FEED.cooldown)), denialFor(PetAction.FEED, PetStatus.OK, null, fed, now))
        assertNull(denialFor(PetAction.PLAY, PetStatus.OK, null, null, now))
        assertNull(denialFor(PetAction.FEED, PetStatus.HUNGRY, null, now.minus(Duration.ofMinutes(25)), now))
    }

    @Test
    fun `die Wartezeiten sind 24 Minuten und beim Streicheln 8`() {
        // Die App spiegelt sie in PetAct.cooldown (Ring auf der Kachel)
        assertEquals(listOf(24L, 24L, 8L), listOf(PetAction.FEED, PetAction.PLAY, PetAction.PAT).map { it.cooldown.toMinutes() })
    }
}

class LureStreakTest {
    private val today = java.time.LocalDate.parse("2026-02-20")
    private fun days(n: Int) = (0 until n).map { today.minusDays(it.toLong()) }.toSet()

    @Test
    fun `Stufen und ihr Beginn passen zusammen`() {
        assertEquals(4, com.couplesapp.routes.plantStage(14))
        assertEquals(3, com.couplesapp.routes.plantStage(13))
        assertEquals(13, com.couplesapp.routes.plantStageStart(4) - 1)
        assertEquals(0, com.couplesapp.routes.plantStageStart(1) - 1)
    }

    @Test
    fun `Abzug gilt nur in der Serie, in der er passierte`() {
        val run = com.couplesapp.routes.computeStreak(days(16), today)
        assertEquals(16, run.current)
        assertEquals(13, com.couplesapp.routes.effectiveStreak(run, 3, today).current)
        // Neue, spaetere Serie: der alte Abzug ist hinfaellig
        val newRun = com.couplesapp.routes.computeStreak(days(2), today)
        assertEquals(2, com.couplesapp.routes.effectiveStreak(newRun, 3, today.minusDays(10)).current)
        assertEquals(16, com.couplesapp.routes.effectiveStreak(run, 0, null).current)
    }
}
