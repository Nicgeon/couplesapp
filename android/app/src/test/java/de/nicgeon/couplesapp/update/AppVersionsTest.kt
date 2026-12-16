package de.nicgeon.couplesapp.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionsTest {
    @Test fun `Versionen werden als Zahlen verglichen`() {
        assertTrue(AppVersions.isNewer("0.5.1", "0.5.0"))
        assertTrue(AppVersions.isNewer("0.5.10", "0.5.9"))
        assertTrue(AppVersions.isNewer("0.6.0", "0.5.99"))
        assertFalse(AppVersions.isNewer("0.5.0", "0.5.0"))
        assertFalse(AppVersions.isNewer("0.4.9", "0.5.0"))
    }

    @Test fun `Unlesbares bietet nie etwas an, die selbst gebaute App auch nicht`() {
        assertFalse(AppVersions.isNewer(null, "0.5.0"))
        assertFalse(AppVersions.isNewer("kaputt", "0.5.0"))
        assertFalse(AppVersions.isNewer("0.5.1", "dev"))
        assertFalse(AppVersions.isNewer("1.0.0", "0.0.0-dev"))
        assertFalse(AppVersions.isNewer("v0.5.2", "0.5.1-debug"))
        assertFalse(AppVersions.isNewer("1.0.1-rc.1", "1.0.0"))
        assertTrue(AppVersions.isNewer("v0.5.2", "0.5.1"))
        assertEquals(listOf(0, 5, 1), AppVersions.parse("0.5.1"))
        assertEquals(listOf(1, 1, 0), AppVersions.parse("1.1.0-beta.2"))
        assertNull(AppVersions.parse("0.5"))
    }

    @Test fun `Vorversionen nach Semantic Versioning`() {
        assertTrue(AppVersions.isNewer("1.0.0", "0.5.11"))
        assertTrue(AppVersions.isNewer("1.1.0-beta.2", "1.1.0-beta.1"))
        assertTrue(AppVersions.isNewer("1.1.0", "1.1.0-beta.2"))
        assertTrue(AppVersions.isNewer("1.1.0-beta.1", "1.0.3"))
        assertTrue(AppVersions.isNewer("1.0.0-beta.10", "1.0.0-beta.9"))
        assertFalse(AppVersions.isNewer("1.1.0-beta.2", "1.1.0"))
        assertFalse(AppVersions.isNewer("1.0.3", "1.1.0-beta.1"))
        assertEquals(Int.MAX_VALUE, AppVersions.rank("1.0.0"))
        assertEquals(3, AppVersions.rank("1.0.0-beta.3"))
        assertNull(AppVersions.rank("0.0.0-dev"))
    }

    @Test fun `Fortschritt nie ganz voll, ohne Groesse unbestimmt`() {
        assertEquals(0.5f, AppVersions.progress(50, 100)!!, 0.0001f)
        assertEquals(0.99f, AppVersions.progress(100, 100)!!, 0.0001f)
        assertNull(AppVersions.progress(10, 0))
    }

    @Test fun `hoechstens alle sechs Stunden fragen`() {
        assertTrue(AppVersions.due(0, 1_000))
        assertFalse(AppVersions.due(1_000, 1_000 + AppVersions.CHECK_EVERY_MS - 1))
        assertTrue(AppVersions.due(1_000, 1_000 + AppVersions.CHECK_EVERY_MS))
        // Uhr zurückgestellt: lieber einmal mehr fragen
        assertTrue(AppVersions.due(10_000, 5_000))
    }

    @Test fun `die Karte bleibt weg fuer die weggeklickte Version, die naechste zeigt sich wieder`() {
        val v = AppUpdateInfo("0.5.2", 10, "x")
        assertTrue(AppVersions.showCard(v, null))
        assertFalse(AppVersions.showCard(v, "0.5.2"))
        assertTrue(AppVersions.showCard(v, "0.5.1"))
        assertFalse(AppVersions.showCard(null, null))
        assertFalse(AppVersions.showCard(AppUpdateInfo(), null))
    }
}
