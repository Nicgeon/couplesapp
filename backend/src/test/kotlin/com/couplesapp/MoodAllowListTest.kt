package com.couplesapp

import com.couplesapp.routes.ALLOWED_MOODS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoodAllowListTest {
    /** Die 21 Gefühle der ersten Fassung: bereits gespeicherte Stimmungen und ältere App-Versionen dürfen nicht brechen. */
    private val legacy = setOf(
        "HAPPY", "SAD", "TIRED", "EXCITED", "IN_LOVE", "STRESSED", "ANGRY", "SICK", "NEUTRAL", "RELAXED", "AMAZING",
        "GRATEFUL", "FLIRTY", "CUDDLY", "CUTE", "ANXIOUS", "LONELY", "BORED", "OKAY", "PLAYFUL", "PROUD"
    )

    @Test
    fun `alle 43 Gefuehle sind erlaubt, die bisherigen bleiben`() {
        assertEquals(43, ALLOWED_MOODS.size)
        assertTrue(ALLOWED_MOODS.containsAll(legacy), "fehlt: ${legacy - ALLOWED_MOODS}")
    }

    @Test
    fun `Bezeichner sind GROSS_MIT_UNTERSTRICH`() {
        val bad = ALLOWED_MOODS.filterNot { Regex("[A-Z]+(_[A-Z]+)*").matches(it) }
        assertTrue(bad.isEmpty(), "ungültig: $bad")
    }
}
