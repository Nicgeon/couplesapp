package com.couplesapp

import com.couplesapp.security.Hardening
import com.couplesapp.security.StartupChecks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StartupChecksTest {
    private val good = "0123456789abcdef0123456789abcdef"

    @Test
    fun `fehlendes oder Entwicklungs-Geheimnis verhindert den Start`() {
        assertFailsWith<IllegalStateException> { StartupChecks.run(mapOf("DB_PASSWORD" to "x")) }
        assertFailsWith<IllegalStateException> { StartupChecks.run(mapOf("JWT_SECRET" to StartupChecks.DEV_SECRET)) }
        assertFailsWith<IllegalStateException> { StartupChecks.run(mapOf("JWT_SECRET" to "  ")) }
        // Beispielwerte aus früheren Vorlagen stehen öffentlich in der Historie
        assertFailsWith<IllegalStateException> { StartupChecks.run(mapOf("JWT_SECRET" to "bitte_noch_aendern_in_einen_langen_zufallsstring")) }
        assertFailsWith<IllegalStateException> { StartupChecks.run(mapOf("JWT_SECRET" to "CHANGE_ME_0123456789012345678901234567890123")) }
    }

    @Test
    fun `Entwicklungsmodus erlaubt es mit Warnung`() {
        val w = StartupChecks.run(mapOf("ALLOW_INSECURE_DEV" to "true", "DB_PASSWORD" to "x"))
        assertTrue(w.any { "JWT_SECRET" in it })
    }

    @Test
    fun `kurzes Geheimnis und Standard-Datenbankpasswort warnen nur`() {
        val w = StartupChecks.run(mapOf("JWT_SECRET" to "kurz-aber-gesetzt", "DB_PASSWORD" to "change_me"))
        assertEquals(2, w.size)
        assertEquals(emptyList(), StartupChecks.run(mapOf("JWT_SECRET" to good, "DB_PASSWORD" to "anderes-Passwort")))
    }

    @Test
    fun `nur der Foto-Upload darf groß sein`() {
        assertEquals(Hardening.MAX_UPLOAD_BODY_BYTES, Hardening.maxBodyFor("/photos"))
        assertEquals(Hardening.MAX_BODY_BYTES, Hardening.maxBodyFor("/daily/answer"))
        assertEquals(Hardening.MAX_BODY_BYTES, Hardening.maxBodyFor("/photos/source"))
    }
}
