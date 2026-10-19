package com.couplesapp

import com.couplesapp.routes.HugStore
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HugStoreTest {
    private val couple = UUID.randomUUID(); private val a = UUID.randomUUID(); private val b = UUID.randomUUID()
    private var now = 1_000_000L
    private val store = HugStore { now }

    @Test fun inviteShowsSentAndInvited() {
        assertTrue(store.invite(couple, a))
        assertEquals("sent", store.snapshot(couple, a, b).state)
        assertEquals("invited", store.snapshot(couple, b, a).state)
        assertFalse(store.invite(couple, b), "zweite Einladung ändert nichts")
    }

    @Test fun bothHoldingForThreeSecondsCompletes() {
        store.invite(couple, a)
        repeat(3) { store.hold(couple, a, b); store.hold(couple, b, a); now += 1000 }
        assertEquals("both", store.snapshot(couple, a, b).state)
        assertEquals("done", store.hold(couple, a, b).state)
        assertEquals("none", store.snapshot(couple, a, b).state)
    }

    @Test fun releasingResetsTheTimer() {
        store.invite(couple, a)
        store.hold(couple, a, b); store.hold(couple, b, a); now += 2000
        store.hold(couple, a, b); store.release(couple, b, a); now += 1500
        store.hold(couple, a, b)
        assertEquals("holding", store.snapshot(couple, a, b).state)
        assertEquals("invited", store.snapshot(couple, b, a).state)
    }

    @Test fun staleHoldCountsAsReleased() {
        store.invite(couple, a)
        store.hold(couple, a, b); now += 3000
        assertEquals("sent", store.snapshot(couple, a, b).state)
    }

    @Test fun inviteExpiresAfterThirtyMinutes() {
        store.invite(couple, a); now += HugStore.TTL_MS + 1
        assertEquals("none", store.snapshot(couple, a, b).state)
        assertTrue(store.invite(couple, b))
    }

    @Test fun presenceShowsWhetherThePartnerIsStillThere() {
        store.invite(couple, a)
        assertFalse(store.snapshot(couple, b, a).partnerHere, "die einladende Person war nie auf dem Bildschirm")
        store.here(couple, a, b)
        assertTrue(store.snapshot(couple, b, a).partnerHere)
        now += HugStore.HERE_MS + 1
        assertFalse(store.snapshot(couple, b, a).partnerHere, "nach einigen Sekunden ohne Meldung gilt sie als weg")
        store.here(couple, a, b)
        store.leave(couple, a, b)
        assertFalse(store.snapshot(couple, b, a).partnerHere, "wer die Verbindung beendet, ist sofort weg")
        assertEquals("invited", store.snapshot(couple, b, a).state, "die Einladung selbst bleibt offen")
    }

    @Test fun holdingCountsAsBeingThere() {
        store.invite(couple, a)
        store.hold(couple, a, b)
        assertTrue(store.snapshot(couple, b, a).partnerHere)
    }

    @Test fun reminderOnlyWhenHoldingAndThePartnerIsAway_withGapAndLimit() {
        store.invite(couple, a)
        assertFalse(store.waitDue(couple, a, b), "ohne zu halten wartet niemand")
        store.hold(couple, a, b)
        assertFalse(store.waitDue(couple, a, b), "gerade erst eingeladen, die Einladungsmeldung ging schon raus")
        now += HugStore.WAIT_GAP_MS; store.hold(couple, a, b)
        assertTrue(store.waitDue(couple, a, b))
        now += 1000; store.hold(couple, a, b)
        assertFalse(store.waitDue(couple, a, b), "Abstand")
        // Partner auf dem Bildschirm: keine Erinnerung nötig
        now += HugStore.WAIT_GAP_MS; store.hold(couple, a, b); store.here(couple, b, a)
        assertFalse(store.waitDue(couple, a, b))
        // höchstens dreimal
        var sent = 1
        repeat(6) { now += HugStore.WAIT_GAP_MS + HugStore.HERE_MS; store.hold(couple, a, b); if (store.waitDue(couple, a, b)) sent++ }
        assertEquals(HugStore.WAIT_MAX, sent)
    }

    @Test fun inviteeHoldingWhileInviterIsAwayGetsTheInviterReminded() {
        store.invite(couple, a)
        now += HugStore.WAIT_GAP_MS + 1_000
        store.hold(couple, b, a)
        assertTrue(store.waitDue(couple, b, a))
    }
}

