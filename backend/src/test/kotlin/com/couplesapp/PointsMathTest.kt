package com.couplesapp

import com.couplesapp.routes.PointRules
import com.couplesapp.routes.ResetEntry
import com.couplesapp.routes.TextInput
import com.couplesapp.routes.cappedActivity
import com.couplesapp.routes.resetCandidates
import com.couplesapp.routes.sanitizeText
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PointsMathTest {
    private val me = UUID.randomUUID()
    private val ben = UUID.randomUUID()
    private val now = Instant.parse("2026-10-19T12:00:00Z")

    private fun e(kind: String, amount: Int, actor: UUID?, hoursAgo: Long, reverted: Boolean = false) =
        ResetEntry(UUID.randomUUID(), kind, amount, actor, now.minus(Duration.ofHours(hoursAgo)), reverted)

    @Test
    fun `Aktivitaetspunkte werden am Tag gedeckelt`() {
        assertEquals(5, cappedActivity(5, 0))
        assertEquals(5, cappedActivity(5, 15))
        assertEquals(3, cappedActivity(5, 17))
        assertEquals(0, cappedActivity(5, 20))
        assertEquals(0, cappedActivity(5, 99))
    }

    @Test
    fun `Zuruecksetzen nimmt nur eigene Geschenke, Abzuege und Wiedergutmachungen der letzten 24 Stunden zurueck`() {
        val gift = e("gift", 20, me, 2)
        val deduct = e("deduct", -10, me, 20)
        val amends = e("amends", 15, me, 23)
        val chosen = resetCandidates(listOf(gift, deduct, amends), me, now)
        assertEquals(setOf(gift.id, deduct.id, amends.id), chosen.map { it.id }.toSet())
    }

    @Test
    fun `zu alte, fremde, schon zurueckgenommene und andere Arten bleiben`() {
        val old = e("gift", 20, me, 25)
        val foreign = e("gift", 20, ben, 1)
        val done = e("deduct", -5, me, 1, reverted = true)
        val activity = e("activity", 5, null, 1)
        val purchase = e("purchase", -50, null, 1)
        val refund = e("refund", 50, me, 1)
        val reset = e("reset", -5, me, 1)
        assertTrue(resetCandidates(listOf(old, foreign, done, activity, purchase, refund, reset), me, now).isEmpty())
    }

    @Test
    fun `genau 24 Stunden alt zaehlt noch`() {
        val edge = e("gift", 10, me, PointRules.RESET_HOURS)
        assertEquals(1, resetCandidates(listOf(edge), me, now).size)
    }

    @Test
    fun `Text wird bereinigt und begrenzt`() {
        assertEquals(TextInput.Ok("Danke fürs Kochen"), sanitizeText("  Danke \n fürs\tKochen ", 60))
        assertEquals(TextInput.Empty, sanitizeText("  ", 60))
        assertEquals(TextInput.Empty, sanitizeText(null, 60))
        assertEquals(TextInput.TooLong, sanitizeText("x".repeat(61), 60))
        assertEquals(TextInput.Ok("💜".repeat(40)), sanitizeText("💜".repeat(40), 40))
        assertEquals(TextInput.Ok("ab"), sanitizeText("a\u0000b", 40))
    }

    @Test
    fun `Regeln sind stimmig`() {
        assertTrue(PointRules.ITEMS.values.all { it in PointRules.PRICE_MIN..PointRules.PRICE_MAX })
        assertTrue(PointRules.PET * PointRules.PET_PER_DAY <= PointRules.ACTIVITY_CAP_PER_DAY)
        assertTrue(PointRules.GIFT_MAX <= PointRules.MANUAL_DAILY_MAX)
        assertTrue("custom" in PointRules.AMENDS_KINDS)
    }
}
