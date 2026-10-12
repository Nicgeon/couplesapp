package com.couplesapp

import com.couplesapp.security.PasswordPolicy
import com.couplesapp.security.RateLimiter
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SecurityTest {
    @Test
    fun `Begrenzung sperrt nach dem Limit und gibt nach dem Fenster wieder frei`() {
        var now = 0L
        val limiter = RateLimiter(3, Duration.ofSeconds(60)) { now }
        repeat(3) { assertNull(limiter.hit("a")) }
        val wait = limiter.hit("a")
        assertNotNull(wait)
        assertEquals(60L, wait)
        assertNull(limiter.hit("b"))
        now += 61_000
        assertNull(limiter.hit("a"))
    }

    @Test
    fun `blockedFor zaehlt nicht mit und reset hebt die Sperre auf`() {
        val limiter = RateLimiter(2, Duration.ofMinutes(5))
        assertNull(limiter.blockedFor("x"))
        limiter.hit("x"); limiter.hit("x")
        assertNotNull(limiter.blockedFor("x"))
        limiter.reset("x")
        assertNull(limiter.blockedFor("x"))
    }

    @Test
    fun `Passwortregeln`() {
        assertIs<PasswordPolicy.Result.Bad>(PasswordPolicy.check("kurz", null))
        assertIs<PasswordPolicy.Result.Bad>(PasswordPolicy.check("password", null))
        assertIs<PasswordPolicy.Result.Bad>(PasswordPolicy.check("aaaaaaaaaa", null))
        assertIs<PasswordPolicy.Result.Bad>(PasswordPolicy.check("anna@example.com", "anna@example.com"))
        assertIs<PasswordPolicy.Result.Bad>(PasswordPolicy.check("x".repeat(40) + "ä".repeat(20), null))
        assertIs<PasswordPolicy.Result.Ok>(PasswordPolicy.check("Kaffee-am-Morgen", "anna@example.com"))
    }
}
