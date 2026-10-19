package de.nicgeon.couplesapp.pairing

import de.nicgeon.couplesapp.core.network.PartnerResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartnerLabelTest {
    private fun partner(nick: String? = null, name: String? = "Ben", email: String = "ben.meier@example.org") =
        PartnerResponse("p1", email, displayName = name, pairedAt = "2026-01-01T00:00:00Z", nickname = nick)

    @Test fun `der Spitzname geht vor dem Anzeigenamen`() {
        assertEquals("Bärchen", partner(nick = "Bärchen").shownName())
        assertEquals("Ben", partner().shownName())
    }

    @Test fun `ohne Anzeigenamen der Teil der E-Mail vor dem At`() {
        assertEquals("ben.meier", partner(name = null).shownName())
        assertEquals("ben.meier", partner(name = "   ").shownName())
    }

    @Test fun `leerer oder blanker Spitzname zaehlt nicht`() {
        assertEquals("Ben", partner(nick = "").shownName())
        assertEquals("Ben", partner(nick = "  ").shownName())
    }

    @Test fun `ohne alles null`() {
        assertNull(partnerLabel(null, null, null))
        assertNull(partnerLabel(null, " ", ""))
    }

    @Test fun `Eingabe wird wie im Backend bereinigt`() {
        assertEquals("Kleine Maus", cleanNickname("  Kleine \n\t Maus "))
        assertEquals("Schatz", cleanNickname("Sch\u0000atz"))
        assertEquals("", cleanNickname("   "))
    }

    @Test fun `zu lange Eingabe wird auf 24 Zeichen gekuerzt, auch mit Emojis`() {
        assertEquals("a".repeat(NICKNAME_MAX), cleanNickname("a".repeat(40)))
        val emojis = cleanNickname("💜".repeat(40))
        assertEquals(NICKNAME_MAX, emojis.codePointCount(0, emojis.length))
        assertEquals("💜".repeat(NICKNAME_MAX), emojis)
    }
}
