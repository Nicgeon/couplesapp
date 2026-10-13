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
}
