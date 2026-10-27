package de.nicgeon.couplesapp.core.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SyncFailureTest {
    @Test fun `Abgelehnte Anfragen werden verworfen, voruebergehende Fehler wiederholt`() {
        listOf(400, 403, 404, 409, 422).forEach { assertTrue("$it", isPermanentStatus(it)) }
        // nicht angemeldet, Zeitüberschreitung, zu viele Anfragen und Serverfehler: später noch einmal
        listOf(200, 401, 408, 429, 500, 502, 503).forEach { assertFalse("$it", isPermanentStatus(it)) }
    }

    @Test fun `Nicht lesbare Aktionen werden verworfen, Netzfehler nicht`() {
        assertTrue(isPermanentFailure(kotlinx.serialization.SerializationException("kaputt")))
        assertTrue(isPermanentFailure(IllegalArgumentException("kaputt")))
        assertFalse(isPermanentFailure(IOException("kein Netz")))
        assertFalse(isPermanentFailure(null))
    }
}
