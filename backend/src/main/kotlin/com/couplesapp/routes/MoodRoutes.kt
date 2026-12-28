package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.MoodResponse
import com.couplesapp.models.Moods
import com.couplesapp.models.SetMoodRequest
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.MoodSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Jede Änderung geht als Meldung an den Partner und ins Ereignisprotokoll: wenige je Stunde reichen, mehr wäre ein Fehler der App oder Spielerei. */
private val moodLimiter = RateLimiter(120, Duration.ofHours(1))

// Muss zur MOOD_OPTIONS-Liste im Android-Client (mood/MoodScreen.kt) passen: 48 Gefühle in sechs Bereichen
// (Zuneigung, Freude, Neugier, Ruhe, Stille, Anspannung). Die Namen je Sprache stehen nur in der App.
internal val ALLOWED_MOODS = setOf(
    // Zuneigung
    "LONGING", "GRATEFUL", "CUTE", "CUDDLY", "IN_LOVE", "LOVED", "FLIRTY",
    // Freude
    "HOPEFUL", "SILLY", "HAPPY", "PLAYFUL", "AMAZING", "PROUD", "EXCITED", "MOTIVATED",
    // Neugier
    "CONFUSED", "FOCUSED", "SURPRISED", "CURIOUS", "INSPIRED", "ADVENTUROUS",
    // Ruhe
    "COZY", "OKAY", "NEUTRAL", "CONTENT", "RELAXED", "PEACEFUL", "SAFE",
    // Stille
    "PENSIVE", "EMPTY", "SAD", "LONELY", "BORED", "TIRED", "DISAPPOINTED",
    // Anspannung
    "ANGRY", "JEALOUS", "ANNOYED", "FRUSTRATED", "STRESSED", "OVERWHELMED", "ANXIOUS", "SICK",
    "EXHAUSTED", "DRAINED", "RUN_DOWN", "UNWELL", "IN_PAIN"
)

private fun moodResponseFor(userId: UUID): MoodResponse? {
    val row = transaction { Moods.select { Moods.userId eq userId }.singleOrNull() } ?: return null
    return MoodResponse(
        userId = userId.toString(),
        mood = row[Moods.mood],
        updatedAt = row[Moods.updatedAt].toString(),
        help = row[Moods.help]
    )
}

fun Route.moodRoutes() {
    route("/mood") {

        post {
            val userId = call.currentUserId()
            moodLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@post }
            val request = call.receive<SetMoodRequest>()
            val normalizedMood = request.mood.trim().uppercase()

            if (normalizedMood !in ALLOWED_MOODS) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("Ungültige Stimmung. Erlaubt: ${ALLOWED_MOODS.joinToString(", ")}")
                )
                return@post
            }

            transaction {
                val existing = Moods.select { Moods.userId eq userId }.singleOrNull()
                val now = Instant.now()
                if (existing == null) {
                    Moods.insert {
                        it[Moods.userId] = userId
                        it[mood] = normalizedMood
                        it[updatedAt] = now
                    }
                } else {
                    Moods.update({ Moods.userId eq userId }) {
                        it[mood] = normalizedMood
                        it[updatedAt] = now
                        // Eine neue Stimmung fragt neu, was hilft (Roadmap Punkt 27)
                        it[help] = null
                    }
                }
            }

            recordActivity(userId)
            findPartner(userId)?.let { recordEvent(it.coupleId, userId, "mood_set", "mood" to normalizedMood) }
            val response = moodResponseFor(userId)!!

            findPartnerId(userId)?.let { partnerId ->
                PushDispatcher.notify(partnerId, "partner_mood", from = userId, privateFields = mapOf("mood" to normalizedMood))
                MoodSocketRegistry.sendToUser(partnerId, Json.encodeToString(MoodResponse.serializer(), response))
            }

            call.respond(response)
        }

        // Was gerade hilft (Roadmap Punkt 27): steht an der eigenen Lampe, die andere Person sieht es live; bewusst ohne Meldung (die Stimmung kam schon)
        put("/help") {
            val userId = call.currentUserId()
            moodLimiter.hit(userId.toString())?.let { call.respondRateLimited(it); return@put }
            val help = call.receive<MoodHelpRequest>().help?.trim()?.takeIf { it.isNotEmpty() }
            if (!GestureMath.validHelp(help)) return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Angabe, was hilft"))
            val response = setMoodHelp(userId, help) ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Noch keine Stimmung gesetzt"))
            call.respond(response)
        }

        get("/me") {
            val userId = call.currentUserId()
            val response = moodResponseFor(userId)
            if (response == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Noch keine Stimmung gesetzt"))
            } else {
                call.respond(response)
            }
        }

        get("/partner") {
            val userId = call.currentUserId()
            val partnerId = findPartnerId(userId)
                ?: run {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Kein Partner verknüpft"))
                    return@get
                }

            val response = moodResponseFor(partnerId)
            if (response == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Partner hat noch keine Stimmung gesetzt"))
            } else {
                call.respond(response)
            }
        }
    }
}
