package de.nicgeon.couplesapp.render

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpServer
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.mood.MOOD_OWNER_PARTNER
import de.nicgeon.couplesapp.mood.MOOD_OWNER_SELF
import de.nicgeon.couplesapp.mood.MoodCacheEntity
import de.nicgeon.couplesapp.pet.toEntity
import de.nicgeon.couplesapp.pairing.PairingRepository
import de.nicgeon.couplesapp.pairing.clearCoupleCache
import de.nicgeon.couplesapp.quiz.QuizPackCacheEntity
import de.nicgeon.couplesapp.quiz.QuizQuestionCacheEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.time.Instant

/** Endet eine Beziehung oder beginnt eine andere, bleibt nichts von der alten im Zwischenspeicher (echte Datenbank, echter Client gegen einen kleinen Server). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoupleSwitchTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    private var status = 200
    private var type = "application/json"
    private var body = ""
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/pairing/me") { x ->
            val bytes = body.toByteArray()
            x.responseHeaders.add("Content-Type", type); x.sendResponseHeaders(status, bytes.size.toLong()); x.responseBody.use { it.write(bytes) }
        }
        start()
    }
    private var ended = 0
    private val repo = PairingRepository(ApiClient("http://127.0.0.1:${server.address.port}"), db.partnerDao(), { clearCoupleCache(db, it) }, { ended++ })

    @After fun close() { server.stop(0); db.close() }

    private fun partner(id: String, since: String) { status = 200; type = "application/json"; body = """{"partnerId":"$id","email":"$id@test.invalid","displayName":"$id","pairedAt":"$since"}""" }
    private suspend fun ask() = repo.observePartnerStatus("t").first { it !is Resource.Loading }
    private suspend fun fill() {
        db.petDao().upsert(PetResponse(name = "Altes Tier", species = "cat", hunger = 50, happiness = 50, canFeedAgainAt = null, canPlayAgainAt = null, canPetAgainAt = null).toEntity())
        db.quizDao().upsertPacks(listOf(QuizPackCacheEntity("q", "Quiz", null, 1, 1, 1, 0, true)))
        db.quizDao().upsertQuestions(listOf(QuizQuestionCacheEntity("f", "q", "MULTIPLE_CHOICE", "?", null, 0, 0, 1)))
        for (o in listOf(MOOD_OWNER_SELF, MOOD_OWNER_PARTNER)) db.moodDao().upsert(MoodCacheEntity(o, "HAPPY", Instant.EPOCH))
        for (t in listOf("UPDATE_PET_NAME", "UPDATE_PET_SPECIES", "ANSWER_QUIZ_QUESTION", "SET_MOOD")) db.pendingActionDao().enqueue(PendingActionEntity(type = t, payloadJson = "{}", createdAt = Instant.EPOCH))
    }
    private suspend fun assertCleared() {
        assertNull("kein Tier", db.petDao().get()); assertTrue(db.quizDao().observePacks().first().isEmpty()); assertNull(db.quizDao().getQuestion("f"))
        assertNull("keine Stimmung der anderen Person", db.moodDao().observe(MOOD_OWNER_PARTNER).first())
        assertNotNull("die eigene Stimmung bleibt", db.moodDao().observe(MOOD_OWNER_SELF).first())
        assertEquals("nur die eigene Stimmung wird noch nachgesendet", listOf("SET_MOOD"), db.pendingActionDao().getAll().map { it.type })
    }

    @Test fun `in derselben Beziehung bleibt alles`() = runBlocking {
        partner("a", "2026-01-10T10:00:00.123456789Z"); ask(); fill()
        partner("a", "2026-01-10T10:00:00.123457Z"); ask()
        // Das Debug-Werkzeug verlegt den Beginn zurück: weiter dieselbe Beziehung
        partner("a", "2025-01-10T10:00:00Z"); ask()
        assertEquals("Altes Tier", db.petDao().get()!!.name); assertEquals(4, db.pendingActionDao().count()); assertEquals(0, ended)
    }

    @Test fun `eine andere Person oder dieselbe nach einer Trennung beginnt leer`() = runBlocking {
        partner("a", "2026-01-10T10:00:00Z"); ask(); fill()
        partner("b", "2026-02-10T10:00:00Z"); ask()
        assertCleared(); assertEquals(1, ended)
        ask(); assertEquals("nur einmal", 1, ended)
        db.pendingActionDao().deleteTypes(listOf("SET_MOOD")); fill()
        partner("b", "2026-03-10T10:00:00Z"); ask()
        assertCleared(); assertEquals(2, ended)
    }

    @Test fun `trennt die andere Person, wird auch hier alles geleert`() = runBlocking {
        partner("a", "2026-01-10T10:00:00Z"); ask(); fill()
        status = 404; body = """{"error":"Kein Partner verknüpft"}"""
        assertEquals(PartnerStatus.None, ask().data)
        assertCleared(); assertEquals(1, ended)
    }

    @Test fun `ohne Partner verschwinden alte Reste, das eigene Quiz bleibt spielbar`() = runBlocking {
        fill(); status = 404; body = """{"error":"Kein Partner verknüpft"}"""; ask()
        assertNull(db.petDao().get()); assertNull(db.moodDao().observe(MOOD_OWNER_PARTNER).first())
        assertEquals(1, db.quizDao().observePacks().first().size); assertNotNull(db.quizDao().getQuestion("f"))
        assertEquals(listOf("ANSWER_QUIZ_QUESTION", "SET_MOOD"), db.pendingActionDao().getAll().map { it.type }); assertEquals(0, ended)
    }

    @Test fun `ein 404 vom Proxy davor ist keine Trennung`() = runBlocking {
        partner("a", "2026-01-10T10:00:00Z"); ask(); fill()
        status = 404; type = "text/plain"; body = "404 page not found"; ask()
        assertEquals("Altes Tier", db.petDao().get()!!.name); assertEquals("a", db.partnerDao().observe().first()!!.partnerId); assertEquals(0, ended)
    }
}
