package com.couplesapp

import com.couplesapp.routes.isPlausibleEmail
import com.couplesapp.routes.registrationOpen
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Als E-Mail-Adresse gilt nur `name@domain.tld`: Eine Kommaliste würde die Mail mit dem Reset-Code an mehrere Empfänger schicken. */
class EmailAddressTest {
    @Test fun `Gewoehnliche Adressen werden angenommen`() {
        listOf("anna@example.com", "vor.name+tag@sub.example.de", "o'brien@example.ie", "ünal@exämple.de", "a_b-c@my-host.example.org").forEach {
            assertTrue(isPlausibleEmail(it), it)
        }
    }

    @Test fun `Mehrere Empfaenger, Klammern, Anfuehrungszeichen und Leerraum werden abgelehnt`() {
        listOf(
            "a,victim@example.com", "a;victim@example.com", "<a>@example.com", "\"a\"@example.com", "a b@example.com", "a@example.com ", " a@example.com",
            "a@b", "a@@example.com", "@example.com", "a@", "a@.example.com", "a@example..com", "a@example.com,b@example.com", "a(b)@example.com",
            "a\r\nBcc: x@example.com", "a@example.com\n", "x".repeat(300) + "@example.com"
        ).forEach { assertFalse(isPlausibleEmail(it), it) }
    }

    @Test fun `Die Registrierung ist offen, solange sie nicht ausdruecklich geschlossen wird`() {
        assertTrue(registrationOpen(emptyMap()))
        assertTrue(registrationOpen(mapOf("REGISTRATION_OPEN" to "")))
        assertTrue(registrationOpen(mapOf("REGISTRATION_OPEN" to "true")))
        listOf("false", "FALSE", " false ", "0", "no").forEach { assertFalse(registrationOpen(mapOf("REGISTRATION_OPEN" to it)), it) }
    }
}
