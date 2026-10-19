package de.nicgeon.couplesapp.onboarding

import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.push.PushProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OnboardingPlanTest {
    private val full = OnboardingMode.FULL

    @Test fun `Rundgang ohne Partner hat kein Haustier`() {
        assertEquals(
            listOf(OnboardingStep.WELCOME, OnboardingStep.NOTIFS, OnboardingStep.PRIVACY, OnboardingStep.LOOK, OnboardingStep.WIDGETS, OnboardingStep.PARTNER, OnboardingStep.DONE),
            OnboardingPlan.steps(full, paired = false)
        )
    }

    @Test fun `Rundgang mit Partner fragt nach dem Haustier, direkt nach der Verknüpfung`() {
        val steps = OnboardingPlan.steps(full, paired = true)
        assertEquals(OnboardingStep.PET, steps[steps.indexOf(OnboardingStep.PARTNER) + 1])
        assertEquals(OnboardingStep.DONE, steps.last())
        assertEquals(8, steps.size)
    }

    @Test fun `Kurzfassung und Haustier-Wiedereinstieg sind einzelne Schritte`() {
        assertEquals(listOf(OnboardingStep.SHORT), OnboardingPlan.steps(OnboardingMode.SHORT, paired = true))
        assertEquals(listOf(OnboardingStep.PET), OnboardingPlan.steps(OnboardingMode.PET, paired = true))
        assertTrue(OnboardingPlan.steps(OnboardingMode.DONE, paired = true).isEmpty())
        assertEquals(OnboardingStep.SHORT, OnboardingPlan.start(OnboardingMode.SHORT))
        assertEquals(OnboardingStep.PET, OnboardingPlan.start(OnboardingMode.PET))
        assertNull(OnboardingPlan.start(OnboardingMode.DONE))
    }

    @Test fun `Weiter geht Schritt für Schritt bis zum Ende`() {
        var step: OnboardingStep? = OnboardingPlan.start(full)
        val seen = mutableListOf<OnboardingStep>()
        while (step != null) { seen += step; step = OnboardingPlan.next(full, paired = true, current = step) }
        assertEquals(OnboardingPlan.steps(full, paired = true), seen)
        assertNull(OnboardingPlan.next(OnboardingMode.SHORT, true, OnboardingStep.SHORT))
        assertNull(OnboardingPlan.next(OnboardingMode.PET, true, OnboardingStep.PET))
    }

    @Test fun `Nach dem Partner-Schritt kommt ohne Verknüpfung gleich das Ende`() {
        assertEquals(OnboardingStep.DONE, OnboardingPlan.next(full, paired = false, current = OnboardingStep.PARTNER))
        assertEquals(OnboardingStep.PET, OnboardingPlan.next(full, paired = true, current = OnboardingStep.PARTNER))
    }

    @Test fun `Ein Schritt außerhalb der Folge springt zum nächsten späteren`() {
        // Das Paar hat sich gelöst, während der Rundgang im Haustier-Schritt stand
        assertEquals(OnboardingStep.DONE, OnboardingPlan.next(full, paired = false, current = OnboardingStep.PET))
        assertEquals(OnboardingStep.PARTNER, OnboardingPlan.back(full, paired = false, current = OnboardingStep.PET))
    }

    @Test fun `Zurück geht einen Schritt, am Anfang und in Einzelschritten gibt es keins`() {
        assertNull(OnboardingPlan.back(full, true, OnboardingStep.WELCOME))
        assertEquals(OnboardingStep.WELCOME, OnboardingPlan.back(full, true, OnboardingStep.NOTIFS))
        assertEquals(OnboardingStep.PET, OnboardingPlan.back(full, true, OnboardingStep.DONE))
        assertEquals(OnboardingStep.PARTNER, OnboardingPlan.back(full, false, OnboardingStep.DONE))
        assertNull(OnboardingPlan.back(OnboardingMode.SHORT, true, OnboardingStep.SHORT))
        assertNull(OnboardingPlan.back(OnboardingMode.PET, true, OnboardingStep.PET))
    }

    @Test fun `Zählung Schritt N von 8 bleibt gleich, auch ohne Haustier`() {
        assertEquals(1 to 8, OnboardingPlan.position(full, OnboardingStep.WELCOME))
        assertEquals(6 to 8, OnboardingPlan.position(full, OnboardingStep.PARTNER))
        assertEquals(7 to 8, OnboardingPlan.position(full, OnboardingStep.PET))
        assertEquals(8 to 8, OnboardingPlan.position(full, OnboardingStep.DONE))
        assertNull(OnboardingPlan.position(OnboardingMode.SHORT, OnboardingStep.SHORT))
        assertNull(OnboardingPlan.position(OnboardingMode.PET, OnboardingStep.PET))
    }

    @Test fun `Welcher Durchgang nach der Anmeldung beginnt`() {
        assertEquals(OnboardingMode.FULL, OnboardingPlan.afterLogin(registered = true, knownOnThisDevice = false))
        assertEquals(OnboardingMode.FULL, OnboardingPlan.afterLogin(registered = true, knownOnThisDevice = true))
        assertEquals(OnboardingMode.SHORT, OnboardingPlan.afterLogin(registered = false, knownOnThisDevice = false))
        assertEquals(OnboardingMode.DONE, OnboardingPlan.afterLogin(registered = false, knownOnThisDevice = true))
    }

    @Test fun `Der Haustier-Schritt ist erst nach Verknüpfung und Rundgang fällig`() {
        assertTrue(OnboardingPlan.petStepDue(OnboardingMode.DONE, paired = true, petChosen = false))
        assertFalse(OnboardingPlan.petStepDue(OnboardingMode.DONE, paired = false, petChosen = false))
        assertFalse(OnboardingPlan.petStepDue(OnboardingMode.DONE, paired = true, petChosen = true))
        // Im Rundgang selbst steht das Haustier schon in der Folge
        assertFalse(OnboardingPlan.petStepDue(OnboardingMode.FULL, paired = true, petChosen = false))
        assertFalse(OnboardingPlan.petStepDue(OnboardingMode.SHORT, paired = true, petChosen = false))
    }

    @Test fun `Fehlender oder unbekannter Stand heißt eingerichtet`() {
        assertEquals(OnboardingMode.DONE, OnboardingMode.fromWire(null))
        assertEquals(OnboardingMode.DONE, OnboardingMode.fromWire("quatsch"))
        OnboardingMode.entries.forEach { assertEquals(it, OnboardingMode.fromWire(it.wire)) }
    }

    @Test fun `Konto-Schlüssel ignoriert Groß- und Kleinschreibung und Leerraum, verrät aber die Adresse nicht`() {
        val key = OnboardingPlan.accountKey("Anna@Example.com")
        assertEquals(key, OnboardingPlan.accountKey("  anna@example.com "))
        assertNotEquals(key, OnboardingPlan.accountKey("ben@example.com"))
        assertEquals(16, key.length)
        assertFalse(key.contains("anna"))
    }

    @Test fun `Die Liste der bekannten Konten bleibt begrenzt und ohne Doppelte`() {
        var known = emptyList<String>()
        repeat(12) { known = OnboardingPlan.remember(known, "k$it") }
        assertEquals(OnboardingPlan.KNOWN_ACCOUNTS_MAX, known.size)
        assertEquals("k11", known.last())
        assertFalse("k0" in known)
        known = OnboardingPlan.remember(known, "k5")
        assertEquals(1, known.count { it == "k5" })
        assertEquals("k5", known.last())
    }

    @Test fun `Abgeschaltete Systemanimationen schalten Bewegung reduzieren ein`() {
        assertTrue(OnboardingPlan.systemReducesMotion(0f))
        assertFalse(OnboardingPlan.systemReducesMotion(1f))
        assertFalse(OnboardingPlan.systemReducesMotion(0.5f))
    }

    // --- Meldungsgruppen ---

    @Test fun `Jede Meldungsart gehört zu genau einer Gruppe`() {
        // Alle Schalter aus: keine Gruppe an; jede Gruppe schaltet nur ihre eigenen ein
        val off = NotifGroup.entries.fold(NotifPrefs()) { p, g -> p.withGroup(g, false) }
        assertFalse(off.wantsAny())
        NotifGroup.entries.forEach { group ->
            val on = off.withGroup(group, true)
            assertTrue(on.isOn(group))
            NotifGroup.entries.filter { it != group }.forEach { other -> assertFalse("$group schaltet $other mit", on.isOn(other)) }
        }
    }

    @Test fun `Gruppen decken alle Meldungsschalter ab`() {
        val allOff = NotifGroup.entries.fold(NotifPrefs()) { p, g -> p.withGroup(g, false) }
        assertEquals(
            NotifPrefs(
                streak = false, partnerMood = false, partnerQuiz = false, vouchers = false, pet = false, daily = false, review = false, touch = false,
                anniversary = false, countdown = false, points = false, lists = false
            ),
            allOff
        )
        // Was nicht zu den Meldungsarten gehört, bleibt unberührt
        val kept = NotifPrefs(enabled = true, streakHour = 20, lockNames = true).let { p -> NotifGroup.entries.fold(p) { acc, g -> acc.withGroup(g, true) } }
        assertEquals(true, kept.enabled); assertEquals(20, kept.streakHour); assertEquals(true, kept.lockNames)
    }

    @Test fun `Eine Gruppe gilt als an, sobald eine ihrer Meldungen an ist`() {
        val p = NotifPrefs().withGroup(NotifGroup.MORE, false).copy(points = true)
        assertTrue(p.isOn(NotifGroup.MORE))
        assertTrue(p.copy(points = false).withGroup(NotifGroup.CARE, false).isOn(NotifGroup.CARE).not())
    }
}

/** Die Zusammenfassung am Ende: Texte nach Wahl, Offenes mit Uhr statt Haken. */
class OnboardingDoneRowsTest {
    @Before fun setUp() = TestStrings.install()

    private fun rows(partner: String? = "Ben", pet: String? = "Mimi", notif: NotifPrefs = NotifPrefs(enabled = true), push: PushProvider = PushProvider.UNIFIEDPUSH) =
        doneRows("de", notif, push, "dark" to "room", partner, "cat", pet)

    @Test fun `Alles gewählt`() {
        val r = rows()
        assertEquals(5, r.size)
        assertTrue(r.all { it.done })
        assertEquals("An, über UnifiedPush", r[1].value)
        assertEquals("Dunkel, Wohnzimmer", r[2].value)
        assertEquals("Mit Ben verbunden", r[3].value)
        assertEquals("Katze „Mimi“", r[4].value)
    }

    @Test fun `Ohne Partner bleiben Partner und Haustier offen`() {
        val r = rows(partner = null)
        assertFalse(r[3].done); assertFalse(r[4].done)
        assertEquals("Noch nicht verknüpft", r[3].value)
        assertEquals("Nach der Verknüpfung", r[4].value)
    }

    @Test fun `Meldungen aus oder ohne Verteil-Weg`() {
        assertEquals("Aus", rows(notif = NotifPrefs(enabled = false))[1].value)
        assertFalse(rows(notif = NotifPrefs(enabled = false))[1].done)
        // Eingeschaltet, aber keine Gruppe gewählt: gilt als aus
        val none = NotifGroup.entries.fold(NotifPrefs(enabled = true)) { p, g -> p.withGroup(g, false) }
        assertEquals("Aus", rows(notif = none)[1].value)
        assertEquals("An, die App prüft im Hintergrund", rows(push = PushProvider.OFF)[1].value)
        assertEquals("An, über Google", rows(push = PushProvider.FCM)[1].value)
    }
}
