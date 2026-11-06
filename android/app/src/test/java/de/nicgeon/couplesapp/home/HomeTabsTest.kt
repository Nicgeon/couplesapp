package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die Seiten des Startbildschirms: zu welchem Platz der Leiste sie gehören und wohin „Zurück“ führt. */
class HomeTabsTest {
    @Test fun `jede Seite hat eine eigene Nummer, und es gibt keine Lücke`() {
        assertEquals(ALL_TABS.size, ALL_TABS.toSet().size)
        assertEquals((0 until ALL_TABS.size).toList(), ALL_TABS.sorted())
    }

    @Test fun `die Seiten gehören nach ihrem Inhalt zu einem Platz der Leiste`() {
        assertEquals(NavSlot.HOME, navSlotOf(TAB_START))
        listOf(TAB_TOGETHER, TAB_DAILY, TAB_PET, TAB_QUIZ, TAB_GAMES, TAB_LISTS, TAB_COUNTDOWN, TAB_POINTS, TAB_VOUCHERS).forEach {
            assertEquals("Seite $it", NavSlot.TOGETHER, navSlotOf(it))
        }
        listOf(TAB_MEMORY_HUB, TAB_MEMORIES, TAB_REVIEW, TAB_RECAP, TAB_MOOD_HISTORY).forEach {
            assertEquals("Seite $it", NavSlot.MEMORIES, navSlotOf(it))
        }
        assertEquals(NavSlot.ACCOUNT, navSlotOf(TAB_ACCOUNT))
    }

    @Test fun `jeder Platz der Leiste führt auf seine Seite und diese leuchtet ihn wieder an`() {
        NavSlot.entries.forEach { assertEquals(it, navSlotOf(tabOf(it))) }
        assertEquals(TAB_START, tabOf(NavSlot.HOME))
        assertEquals(TAB_TOGETHER, tabOf(NavSlot.TOGETHER))
        assertEquals(TAB_MEMORY_HUB, tabOf(NavSlot.MEMORIES))
    }

    @Test fun `nur die beiden Verteiler sind Verteiler`() {
        assertEquals(listOf(TAB_TOGETHER, TAB_MEMORY_HUB), ALL_TABS.filter { isHub(it) })
        assertFalse(isHub(TAB_START))
        assertFalse(isHub(TAB_ACCOUNT))
    }

    @Test fun `Zurueck fuehrt von einer Seite ueber einen Verteiler wieder dorthin, sonst auf die Startseite`() {
        // Seite über „Ihr zwei“ geöffnet
        assertEquals(TAB_TOGETHER, backTarget(TAB_DAILY, returnToFor(TAB_TOGETHER)))
        assertEquals(TAB_MEMORY_HUB, backTarget(TAB_MOOD_HISTORY, returnToFor(TAB_MEMORY_HUB)))
        // über ein Möbel, eine Meldung oder ein Widget geöffnet: zur Startseite
        assertEquals(TAB_START, backTarget(TAB_DAILY, returnToFor(TAB_START)))
        assertEquals(TAB_START, backTarget(TAB_PET, returnToFor(TAB_ACCOUNT)))
    }

    @Test fun `Verteiler und Konto fuehren immer auf die Startseite zurueck`() {
        assertEquals(TAB_START, backTarget(TAB_TOGETHER, TAB_MEMORY_HUB))
        assertEquals(TAB_START, backTarget(TAB_MEMORY_HUB, TAB_TOGETHER))
        assertEquals(TAB_START, backTarget(TAB_ACCOUNT, TAB_TOGETHER))
        assertEquals(TAB_START, backTarget(TAB_START, TAB_TOGETHER))
    }

    @Test fun `nur ein Verteiler wird als Rueckweg gemerkt`() {
        assertEquals(TAB_TOGETHER, returnToFor(TAB_TOGETHER))
        assertEquals(TAB_START, returnToFor(TAB_DAILY))
        assertTrue(ALL_TABS.filter { !isHub(it) }.all { returnToFor(it) == TAB_START })
    }

    @Test fun `ueber einen Verteiler geoeffnet leuchtet dessen Platz, sonst der Platz des Inhalts`() {
        // „Spielverlauf“ in den Erinnerungen öffnet die Minispiele: „Erinnerungen“ bleibt an
        assertEquals(NavSlot.MEMORIES, effectiveNavSlot(TAB_GAMES, TAB_MEMORY_HUB))
        assertEquals(NavSlot.TOGETHER, effectiveNavSlot(TAB_GAMES, TAB_TOGETHER))
        // über ein Möbel oder eine Meldung: nach dem Inhalt
        assertEquals(NavSlot.TOGETHER, effectiveNavSlot(TAB_GAMES, TAB_START))
        assertEquals(NavSlot.MEMORIES, effectiveNavSlot(TAB_MEMORIES, TAB_START))
        // ein Verteiler leuchtet immer sich selbst an, egal woher man kam
        assertEquals(NavSlot.TOGETHER, effectiveNavSlot(TAB_TOGETHER, TAB_MEMORY_HUB))
        assertEquals(NavSlot.HOME, effectiveNavSlot(TAB_START, TAB_TOGETHER))
        assertEquals(NavSlot.ACCOUNT, effectiveNavSlot(TAB_ACCOUNT, TAB_START))
    }

    @Test fun `jede Zeile der Verteiler fuehrt auf eine Seite, und diese gehoert zum Verteiler`() {
        fun checkRows(rows: List<HubRow>, hub: Int, expected: NavSlot, exceptions: Map<HubTarget, NavSlot> = emptyMap()) {
            rows.forEach { row ->
                val tab = hubTab(row.target) ?: error("${row.target} hat keine Seite")
                assertTrue(tab in ALL_TABS)
                // geöffnet über den Verteiler: dessen Platz leuchtet, auch wenn der Inhalt woanders wohnt
                // (die Streak-Zeile landet auf Zuhause, dort leuchtet „Start“)
                assertEquals("${row.target} über den Verteiler", if (tab == TAB_START) NavSlot.HOME else expected, effectiveNavSlot(tab, hub))
                // und aus Sicht des Inhalts: derselbe Platz, außer bei den bekannten Ausnahmen
                assertEquals("${row.target} nach Inhalt", exceptions[row.target] ?: expected, navSlotOf(tab))
            }
        }
        TestStrings.install()
        val facts = HubFacts(partnerName = "Ben")
        checkRows(togetherGroups(facts).flatMap { it.rows }, TAB_TOGETHER, NavSlot.TOGETHER, exceptions = mapOf(HubTarget.STREAK to NavSlot.HOME))
        // Spielverlauf liegt inhaltlich bei den Minispielen, steht aber unter „Erinnerungen“
        checkRows(memoryLooks(facts).rows, TAB_MEMORY_HUB, NavSlot.MEMORIES, exceptions = mapOf(HubTarget.GAMES_HISTORY to NavSlot.TOGETHER))
        listOf(HubTarget.MEMORIES, HubTarget.MEMORY_SETTINGS).forEach { assertEquals(TAB_MEMORIES, hubTab(it)) }
    }

    @Test fun `die Zeilen des Kontos oeffnet das Konto selbst`() {
        listOf(
            HubTarget.ACCOUNT_PROFILE, HubTarget.ACCOUNT_COUPLE, HubTarget.ACCOUNT_APPEARANCE, HubTarget.ACCOUNT_NOTIFICATIONS, HubTarget.ACCOUNT_WIDGETS,
            HubTarget.ACCOUNT_SECURITY, HubTarget.ACCOUNT_DATA, HubTarget.ACCOUNT_CONNECTION, HubTarget.ACCOUNT_ABOUT
        ).forEach { assertEquals(null, hubTab(it)) }
    }
}
