package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.pairing.JoinLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JoinLinkTest {
    @Test
    fun `gueltiger Link liefert den Code in Grossbuchstaben`() {
        assertEquals("ABC123", JoinLink.codeFrom("couplesapp", "join", listOf("abc123")))
    }

    @Test
    fun `fremde Schemata, Hosts, Pfade und Zeichen werden abgelehnt`() {
        assertNull(JoinLink.codeFrom("https", "join", listOf("ABC123")))
        assertNull(JoinLink.codeFrom("couplesapp", "evil", listOf("ABC123")))
        assertNull(JoinLink.codeFrom("couplesapp", "join", emptyList()))
        assertNull(JoinLink.codeFrom("couplesapp", "join", listOf("ABC123", "x")))
        assertNull(JoinLink.codeFrom("couplesapp", "join", listOf("AB")))
        assertNull(JoinLink.codeFrom("couplesapp", "join", listOf("A".repeat(40))))
        assertNull(JoinLink.codeFrom("couplesapp", "join", listOf("AB C1")))
        assertNull(JoinLink.codeFrom("couplesapp", "join", listOf("<script>")))
        assertNull(JoinLink.codeFrom(null, null, null))
    }
}
