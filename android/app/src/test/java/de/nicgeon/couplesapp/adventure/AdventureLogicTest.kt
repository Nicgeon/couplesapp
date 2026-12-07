package de.nicgeon.couplesapp.adventure

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class AdventureLogicTest {
    @Before fun setUp() = TestStrings.install()

    private val today = LocalDate.of(2026, 12, 7)
    private fun adv(id: String, status: String, byMe: Boolean = false, plan: String? = null, lived: String? = null, category: String = "cook") =
        Adventure(id, title = "Abenteuer $id", category = category, status = status, proposedByMe = byMe, planDate = plan, livedOn = lived)

    private val overview = AdventuresOverview(
        cycleStart = "2026-12-07", nextCycle = "2026-12-21",
        active = listOf(adv("a", "proposed", byMe = false), adv("b", "proposed", byMe = true), adv("c", "accepted", plan = "2026-12-16"), adv("d", "saved"), adv("e", "accepted")),
        lived = listOf(adv("f", "lived", lived = "2026-11-22", category = "outdoor")),
        livedTotal = 7, stamps = mapOf("outdoor" to 3, "cook" to 2, "culture" to 1, "thrill" to 1)
    )

    @Test fun `was auf mich wartet, was ansteht, was gemerkt ist`() {
        assertEquals(listOf("a"), AdventureLogic.waitingForMe(overview).map { it.id })
        assertEquals(listOf("b", "c", "e"), AdventureLogic.upcoming(overview).map { it.id })
        assertEquals(listOf("d"), AdventureLogic.saved(overview).map { it.id })
        assertEquals(emptyList<Adventure>(), AdventureLogic.waitingForMe(null))
    }

    @Test fun `Stand als Text`() {
        assertEquals("gemerkt", AdventureLogic.stateLine(adv("x", "saved"), "Ben", today))
        assertEquals("wartet auf Ben", AdventureLogic.stateLine(adv("x", "proposed", byMe = true), "Ben", today))
        assertEquals("Ben schlägt es vor", AdventureLogic.stateLine(adv("x", "proposed"), "Ben", today))
        assertEquals("angenommen", AdventureLogic.stateLine(adv("x", "accepted"), "Ben", today))
        assertEquals("geplant · 16. Dez. · noch 9 Tage", AdventureLogic.stateLine(adv("x", "accepted", plan = "2026-12-16"), "Ben", today, Locale.GERMAN))
        assertEquals("erlebt · 22. Nov.", AdventureLogic.stateLine(adv("x", "lived", lived = "2026-11-22"), "Ben", today, Locale.GERMAN))
    }

    @Test fun `neue Karten und der Pass`() {
        assertEquals("neue in 14 Tagen", AdventureLogic.nextCardsLine("2026-12-21", today))
        assertEquals("neue morgen", AdventureLogic.nextCardsLine("2026-12-21", LocalDate.of(2026, 12, 20)))
        assertEquals(listOf("learn" to 0, "outdoor" to 3, "cook" to 2, "culture" to 1, "thrill" to 1, "home" to 0), AdventureLogic.stamps(overview))
        assertEquals(4, AdventureLogic.kindsDone(overview))
        assertEquals("7 Abenteuer erlebt, 4 von 6 Arten", AdventureLogic.passLine(overview))
        assertTrue(AdventureLogic.passLine(AdventuresOverview()).startsWith("Noch kein Stempel"))
    }

    @Test fun `Zeile in Liste und Verteiler`() {
        assertEquals("Ben schlägt ein Abenteuer vor", AdventureLogic.homeLine(overview, "Ben", today))
        val noWaiting = overview.copy(active = overview.active.filter { it.id != "a" })
        assertTrue(AdventureLogic.homeLine(noWaiting, "Ben", today).startsWith("Abenteuer c · "))
        assertEquals("Drei Ideen für etwas Neues zu zweit", AdventureLogic.homeLine(AdventuresOverview(), "Ben", today))
    }

    @Test fun `jede Art, Dauer und Kosten hat einen Namen`() {
        val names = AdventureLogic.CATEGORIES.map { AdventureLogic.categoryLabel(it) }
        assertEquals(names.size, names.toSet().size)
        assertEquals(3, AdventureLogic.DURATIONS.map { AdventureLogic.durationLabel(it) }.toSet().size)
        assertEquals(3, AdventureLogic.COSTS.map { AdventureLogic.costLabel(it) }.toSet().size)
    }
}
