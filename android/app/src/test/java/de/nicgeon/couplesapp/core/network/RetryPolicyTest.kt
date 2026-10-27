package de.nicgeon.couplesapp.core.network

import io.ktor.http.HttpMethod
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class RetryPolicyTest {
    @Test fun `Lesen, Ersetzen und Loeschen werden bei Serverfehlern wiederholt, Buchungen nicht`() {
        listOf(HttpMethod.Get, HttpMethod.Put, HttpMethod.Delete, HttpMethod.Head).forEach { assertTrue(it.value, RetryPolicy.retryStatus(it, 503)) }
        listOf(HttpMethod.Post, HttpMethod.Patch).forEach { assertFalse(it.value, RetryPolicy.retryStatus(it, 503)) }
        // Fehler des Aufrufers und Erfolge gibt es nie noch einmal
        listOf(200, 201, 400, 401, 403, 404, 409, 429).forEach { assertFalse("$it", RetryPolicy.retryStatus(HttpMethod.Get, it)) }
    }

    @Test fun `Bei einer Zeitueberschreitung wird nur Wiederholbares noch einmal gesendet`() {
        val timeout = SocketTimeoutException("Read timed out")
        assertTrue(RetryPolicy.retryException(HttpMethod.Get, timeout))
        assertTrue(RetryPolicy.retryException(HttpMethod.Put, IOException("Broken pipe")))
        // ein verlorenes Antwortpaket darf keine zweite Buchung, keinen zweiten Kauf und kein zweites Foto auslösen
        assertFalse(RetryPolicy.retryException(HttpMethod.Post, timeout))
        assertFalse(RetryPolicy.retryException(HttpMethod.Post, IOException("Broken pipe")))
        assertFalse(RetryPolicy.retryException(HttpMethod.Patch, timeout))
    }

    @Test fun `Kam die Anfrage nie beim Server an, ist auch ein Post gefahrlos zu wiederholen`() {
        listOf(ConnectException("refused"), UnknownHostException("host"), java.net.NoRouteToHostException("no route")).forEach {
            assertTrue(it.javaClass.simpleName, RetryPolicy.retryException(HttpMethod.Post, it))
        }
        // auch wenn die Ursache eingewickelt ist
        assertTrue(RetryPolicy.retryException(HttpMethod.Post, IOException("wrapped", ConnectException("refused"))))
    }

    @Test fun `Abbruch der Coroutine wird nie wiederholt`() {
        assertFalse(RetryPolicy.retryException(HttpMethod.Get, kotlinx.coroutines.CancellationException("weg")))
        assertFalse(RetryPolicy.retryException(HttpMethod.Post, kotlinx.coroutines.CancellationException("weg")))
    }
}
