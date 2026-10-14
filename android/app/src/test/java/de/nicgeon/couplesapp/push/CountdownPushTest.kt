package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CountdownPushTest {
    @Before fun setUp() = TestStrings.install()

    private fun event(action: String, kind: String? = null, years: String? = null) =
        PushPayload.parse(buildMap { put("type", "countdown"); put("action", action); kind?.let { put("kind", it) }; years?.let { put("years", it) } })!!

    @Test fun `eigener Termin, Titel nennt die Stufe und der Text bleibt allgemein`() {
        val d30 = event("d30"); val d7 = event("d7"); val d1 = event("d1"); val d0 = event("d0")
        assertTrue(d7.isCountdown); assertFalse(d7.isAnniversary)
        assertEquals("Noch 30 Tage", d30.title())
        assertEquals("Noch 7 Tage", d7.title())
        assertEquals("Morgen ist es so weit", d1.title())
        assertEquals("Heute ist es so weit! 🎉", d0.title())
        assertEquals("Ein Countdown von euch rückt näher.", d30.body())
        assertEquals("Ein Countdown von euch rückt näher.", d7.body())
        assertEquals("Ein Countdown von euch ist morgen dran.", d1.body())
        assertEquals("Ein Countdown von euch ist heute fällig.", d0.body())
    }

    @Test fun `Jahrestag, Titel wie beim Countdown, Text mit den Jahren`() {
        assertTrue(event("d7", "anniversary", "3").isAnniversary)
        assertEquals("Noch 30 Tage", event("d30", "anniversary", "3").title())
        assertEquals("Bis zu eurem Jahrestag.", event("d7", "anniversary", "3").body())
        assertEquals("Morgen ist euer Jahrestag 💜", event("d1", "anniversary", "3").title())
        assertEquals("Morgen seid ihr 3 Jahre zusammen.", event("d1", "anniversary", "3").body())
        assertEquals("Morgen seid ihr 1 Jahr zusammen.", event("d1", "anniversary", "1").body())
        assertEquals(t(R.string.notify_anniversary_title), event("d0", "anniversary", "3").title())
        assertEquals("Heute seid ihr 3 Jahre zusammen.", event("d0", "anniversary", "3").body())
    }

    @Test fun `Jahrestag ohne Jahre bleibt freundlich statt null Jahre zu behaupten`() {
        assertEquals("Heute ist euer besonderer Tag.", event("d0", "anniversary", "0").body())
        assertEquals("Heute ist euer besonderer Tag.", event("d0", "anniversary").body())
        assertEquals("Morgen ist euer besonderer Tag.", event("d1", "anniversary", "0").body())
    }

    @Test fun `Jahre und Art werden begrenzt und Unbrauchbares ignoriert`() {
        assertEquals(999, event("d0", "anniversary", "99999").years)
        assertEquals(0, event("d0", "anniversary", "x").years)
        assertEquals(0, event("d0", "anniversary", "-4").years)
        assertEquals(null, PushPayload.parse(mapOf("type" to "countdown", "kind" to "x".repeat(40)))!!.kind)
    }

    @Test fun `unbekannte Stufe zeigt die allgemeine Meldung, nie einen Absturz`() {
        val e = event("d99")
        assertEquals("Noch 7 Tage", e.title()) // Auffangzweig
        assertNotEquals("", e.body())
    }

    @Test fun `ein Name in der Nutzlast wird nie angezeigt`() {
        val e = PushPayload.parse("""{"type":"countdown","action":"d7","title":"Geheimer Urlaub","name":"Geheimer Urlaub"}""")!!
        assertFalse(e.title().contains("Geheim")); assertFalse(e.body().contains("Geheim"))
    }

    @Test fun `andere Ereignisse behalten den App-Namen als Titel`() {
        val mood = PushPayload.parse("""{"type":"partner_mood"}""")!!
        assertEquals(t(R.string.app_name), mood.title())
        assertEquals(t(R.string.push_partner_mood), mood.body())
        assertFalse(mood.isCountdown)
    }
}
