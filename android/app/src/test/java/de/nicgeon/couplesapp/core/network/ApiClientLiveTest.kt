package de.nicgeon.couplesapp.core.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Der echte Client der App gegen ein laufendes Backend (nur mit `APP_IT_BASE_URL`, sonst übersprungen; nie gegen den Live-Server, er legt
 * Wegwerf-Konten an): Registrieren, Verknüpfen, Stimmung über den WebSocket empfangen, Foto als Multipart hochladen. So fällt auf, wenn
 * App und Server nach einem Update der Netzbibliothek (Ktor) nicht mehr zueinander passen.
 *
 * `APP_IT_BASE_URL=http://localhost:8080 ./gradlew :app:testDebugUnitTest --tests '*ApiClientLiveTest*'`
 */
class ApiClientLiveTest {
    private val base = System.getenv("APP_IT_BASE_URL")?.trimEnd('/')

    /** Ein kleines gültiges JPEG (1 × 1 Pixel), wie es die App nach dem Verkleinern schickt. */
    private fun tinyJpeg(): ByteArray {
        val image = java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val out = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(image, "jpg", out)
        return out.toByteArray()
    }

    @Test fun `App-Client und Server passen zusammen`() = runBlocking {
        assumeTrue("APP_IT_BASE_URL nicht gesetzt", base != null)
        val api = ApiClient(base!!)
        val stamp = System.currentTimeMillis()
        val a = api.register("it-a-$stamp@example.org", "Geheim-$stamp-Aa1!").getOrThrow()
        val b = api.register("it-b-$stamp@example.org", "Geheim-$stamp-Bb2!").getOrThrow()

        val code = api.invite(a.token).getOrThrow().code
        api.join(b.token, code).getOrThrow()
        assertTrue(api.partnerStatus(a.token) is PartnerStatus.Found)

        // B hört über den WebSocket mit, A setzt eine Stimmung
        val received = CompletableDeferred<MoodResponse>()
        val listener = launch { runCatching { api.connectMoodSocket(b.token) { if (it.userId == a.userId) received.complete(it) } } }
        delay(1_500)
        api.setMood(a.token, "HAPPY").getOrThrow()
        val update = withTimeout(10_000) { received.await() }
        assertEquals("HAPPY", update.mood)
        listener.cancel()

        // Multipart-Upload (Fotos) kommt beim Server an
        val photo = api.uploadPhoto(a.token, tinyJpeg(), "IT", null).getOrThrow()
        assertTrue(photo.id.isNotBlank())
        assertTrue(api.photos(b.token).getOrThrow().items.any { it.id == photo.id })
    }
}
