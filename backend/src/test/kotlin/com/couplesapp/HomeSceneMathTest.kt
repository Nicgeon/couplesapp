package com.couplesapp

import com.couplesapp.routes.HomeSceneMath
import com.couplesapp.routes.HomeSceneMath.AdventureFact
import com.couplesapp.routes.HomeSceneMath.DreamFact
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeSceneMathTest {
    private val today = LocalDate.of(2026, 12, 10)

    @Test fun emptyBoard() {
        val b = HomeSceneMath.board(emptyList(), goalOpen = false, cheeredToday = true, yearTalk = false)
        assertEquals(emptyList(), b.dreams)
        assertEquals(-1, b.planned)
        assertEquals(0, b.lived)
        assertFalse(b.goal)
        // Ohne offenes Ziel gibt es keinen Stern, auch wenn heute angefeuert wurde (etwa ein Ziel, das danach erledigt wurde)
        assertFalse(b.cheered)
    }

    @Test fun boardShowsNewestSixOpenDreamsAndFirstPlan() {
        val dreams = listOf("travel", "exp", "home", "learn", "family", "other", "travel").mapIndexed { i, c -> DreamFact(c, if (i == 4) "plan" else "dream") } +
            listOf(DreamFact("home", "lived"), DreamFact("exp", "lived"), DreamFact("learn", "lived"))
        val b = HomeSceneMath.board(dreams, goalOpen = true, cheeredToday = true, yearTalk = true)
        assertEquals(listOf("exp", "home", "learn", "family", "other", "travel"), b.dreams)
        assertEquals(3, b.planned)
        assertEquals(2, b.lived)
        assertTrue(b.goal && b.cheered && b.yearTalk)
    }

    @Test fun packWaitingAcceptedDaysAndPatches() {
        val list = listOf(
            AdventureFact("proposed", proposedByMe = true, category = "cook", planDate = null, livedOn = null),
            AdventureFact("accepted", false, "outdoor", today.plusDays(9), null),
            AdventureFact("accepted", false, "culture", today.plusDays(5), null),
            AdventureFact("accepted", false, "thrill", today.minusDays(1), null),
            AdventureFact("lived", false, "learn", null, today.minusDays(3)),
            AdventureFact("lived", false, "cook", null, today.minusDays(30)),
            AdventureFact("lived", false, "learn", null, today.minusDays(1))
        )
        val p = HomeSceneMath.pack(list, today)
        // Mein eigener Vorschlag wartet nicht auf mich
        assertFalse(p.waiting)
        assertTrue(p.accepted)
        assertEquals(5, p.days)
        assertEquals(listOf("cook", "learn"), p.patches)
        assertTrue(HomeSceneMath.pack(listOf(AdventureFact("proposed", false, "cook", null, null)), today).waiting)
    }

    @Test fun packWithoutDateHasNoDays() {
        val p = HomeSceneMath.pack(listOf(AdventureFact("accepted", false, "home", null, null), AdventureFact("saved", false, "cook", null, null)), today)
        assertTrue(p.accepted)
        assertNull(p.days)
        assertFalse(HomeSceneMath.pack(listOf(AdventureFact("saved", false, "cook", null, null)), today).accepted)
    }

    @Test fun countsAreCapped() {
        assertEquals(HomeSceneMath.NOTES_FULL, HomeSceneMath.thanks(500, 0).notes)
        assertEquals(3, HomeSceneMath.thanks(3, 1).notes)
        assertEquals(HomeSceneMath.IDEAS_MAX, HomeSceneMath.ideas(57))
        assertEquals(0, HomeSceneMath.ideas(0))
    }
}
