package de.nicgeon.couplesapp.auth

import de.nicgeon.couplesapp.core.session.serverUrlFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAddressTest {
    @Test fun `Eingabe wird zur Adresse, https kommt selbst davor`() {
        assertEquals("https://cp.beispiel.de", ServerAddress.normalize("cp.beispiel.de"))
        assertEquals("https://cp.beispiel.de", ServerAddress.normalize("  https://cp.beispiel.de/  "))
        assertEquals("https://cp.beispiel.de:8443/api", ServerAddress.normalize("cp.beispiel.de:8443/api"))
        assertEquals("http://192.168.1.5:8080", ServerAddress.normalize("http://192.168.1.5:8080"))
    }

    @Test fun `keine Adresse ohne Host, mit Leerzeichen oder anderem Schema`() {
        assertNull(ServerAddress.normalize(""))
        assertNull(ServerAddress.normalize("https://"))
        assertNull(ServerAddress.normalize("cp beispiel.de"))
        assertNull(ServerAddress.normalize("ftp://cp.beispiel.de"))
        assertNull(ServerAddress.normalize("https://cp.beispiel.de/?x=1"))
    }

    @Test fun `Vorab-Pruefung ohne Netz`() {
        assertEquals(ServerAddress.Check.INVALID, ServerAddress.precheck(null, httpAllowed = false))
        assertEquals(ServerAddress.Check.HTTPS_ONLY, ServerAddress.precheck("http://cp.beispiel.de", httpAllowed = false))
        assertNull(ServerAddress.precheck("http://cp.beispiel.de", httpAllowed = true))
        assertNull(ServerAddress.precheck("https://cp.beispiel.de", httpAllowed = false))
    }

    @Test fun `Hinweis auf https nur beim Tippen ohne Schema`() {
        assertTrue(ServerAddress.addsScheme("cp.beispiel.de"))
        assertFalse(ServerAddress.addsScheme("https://cp.beispiel.de"))
        assertFalse(ServerAddress.addsScheme(""))
    }

    @Test fun `Host fuer Verbunden mit`() {
        assertEquals("cp.beispiel.de", ServerAddress.hostOf("https://cp.beispiel.de"))
        assertEquals("cp.beispiel.de:8443", ServerAddress.hostOf("https://cp.beispiel.de:8443/api"))
        assertEquals("kaputt", ServerAddress.hostOf("kaputt"))
    }

    @Test fun `nur ein CouplesApp-Server besteht die Pruefung`() {
        assertTrue(ServerAddress.isCouplesPing("""{"status":"ok","message":"Couples-App-Backend läuft!","service":"couplesapp"}"""))
        // ältere Server ohne das Feld
        assertTrue(ServerAddress.isCouplesPing("""{"status":"ok","message":"Couples-App-Backend läuft!"}"""))
        assertFalse(ServerAddress.isCouplesPing("""{"status":"ok"}"""))
        assertFalse(ServerAddress.isCouplesPing("""{"status":"down","service":"couplesapp"}"""))
        assertFalse(ServerAddress.isCouplesPing("<html><body>Willkommen</body></html>"))
        assertFalse(ServerAddress.isCouplesPing(""))
    }

    @Test fun `bestehende Installationen behalten den alten Server, neue haben keinen`() {
        assertEquals("https://eigener.server", serverUrlFor("https://eigener.server", hasLogin = true))
        assertEquals("https://cp-be.g3on.de", serverUrlFor(null, hasLogin = true))
        assertNull(serverUrlFor(null, hasLogin = false))
    }
}
