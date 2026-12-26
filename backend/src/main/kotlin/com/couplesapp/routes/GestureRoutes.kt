package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.LampGestures
import com.couplesapp.models.MoodResponse
import com.couplesapp.models.Moods
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.MoodSocketRegistry
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID

// Auf Gesten antworten (Roadmap Punkt 27): An der Lampe der anderen Person kann man fragen („Erzähl mir davon“, „Brauchst du was?“), die Antwort ist ein
// Tipp auf einen festen Satz. Bei belastenden Gefühlen sagt man, was gerade hilft; die andere Person sieht es an der Lampe. Reaktionen auf die Antwort zur
// Frage des Tages stehen in DailyRoutes. Alles ohne Texte, ohne Punkte, ohne Ereignisprotokoll; Meldungen tragen nur Schlüssel.

/** Eine Geste aus Sicht der Person. [answer] ist der Schlüssel der Antwort oder null. */
@Serializable data class GestureDto(val id: String, val kind: String, val createdAt: String, val answer: String? = null, val answeredAt: String? = null)

/** [toMe]: die neueste offene Geste an mich (noch ohne Antwort, höchstens [GestureMath.OPEN_HOURS] alt); [fromMe]: meine neueste in dieser Zeit samt Antwort. */
@Serializable data class GesturesOverview(val toMe: GestureDto? = null, val fromMe: GestureDto? = null)

@Serializable data class GestureRequest(val kind: String? = null)
@Serializable data class GestureAnswerRequest(val answer: String? = null)
@Serializable data class MoodHelpRequest(val help: String? = null)

/** Reine Regeln und die Sätze für den Export (getestet in `GestureMathTest`). */
object GestureMath {
    /** Was gerade hilft: zuhören, ablenken, anpacken, Ruhe. */
    val HELPS = listOf("listen", "distract", "tackle", "rest")
    val KINDS = listOf("tell", "need")
    /** Die festen Antworten je Geste: auf „Brauchst du was?“ eines der vier Dinge oder „Alles gut, danke“, auf „Erzähl mir davon“ ein Zeitpunkt oder Dank. */
    val ANSWERS: Map<String, List<String>> = mapOf("need" to HELPS + listOf("fine", "unsure"), "tell" to listOf("tonight", "call", "thanks"))
    /** Reaktionen auf eine Antwort zur Frage des Tages: „Das wusste ich nicht“, Herz, „Erzähl mehr“. */
    val REACTIONS = listOf("new", "heart", "more")
    /** So lange steht eine Geste ohne Antwort oben auf der Startseite. */
    const val OPEN_HOURS = 24L
    /** So viele Gesten hebt der Server je Paar auf (für den Export), ältere fallen weg. */
    const val KEEP = 100

    fun validKind(kind: String?): Boolean = kind in KINDS
    fun validHelp(help: String?): Boolean = help == null || help in HELPS
    fun validAnswer(kind: String, answer: String?): Boolean = answer != null && answer in ANSWERS[kind].orEmpty()
    fun validReaction(reaction: String?): Boolean = reaction == null || reaction in REACTIONS

    /** Offen ist eine Geste ohne Antwort, die höchstens [OPEN_HOURS] alt ist. */
    fun open(createdAt: Instant, answered: Boolean, now: Instant): Boolean = !answered && !createdAt.isBefore(now.minus(Duration.ofHours(OPEN_HOURS)))

    /** Wer auf „Brauchst du was?“ eines der vier Dinge wählt, hat damit auch gesagt, was gerade hilft: Es steht gleich an der eigenen Lampe. */
    fun helpFromAnswer(kind: String, answer: String): String? = answer.takeIf { kind == "need" && it in HELPS }

    /** Der Satz zu einem Schlüssel in der Sprache des Exports (Geste, Antwort, Hilfe, Reaktion); unbekannt = der Schlüssel selbst. */
    fun text(key: String?, language: String): String? {
        key ?: return null
        val de = language == "de"
        return when (key) {
            "tell" -> if (de) "Erzähl mir davon" else "Tell me about it"
            "need" -> if (de) "Brauchst du was?" else "Do you need anything?"
            "listen" -> if (de) "Zuhören" else "Listening"
            "distract" -> if (de) "Ablenken" else "Distraction"
            "tackle" -> if (de) "Anpacken" else "Tackling it together"
            "rest" -> if (de) "Ruhe" else "Quiet"
            "fine" -> if (de) "Alles gut, danke" else "All good, thanks"
            "unsure" -> if (de) "Ich weiß gerade selbst nicht" else "I'm not sure yet"
            "tonight" -> if (de) "Heute Abend" else "Tonight"
            "call" -> if (de) "Ruf mich kurz an" else "Give me a quick call"
            "thanks" -> if (de) "Danke" else "Thanks"
            "new" -> if (de) "Das wusste ich nicht" else "I didn't know that"
            "heart" -> if (de) "Herz" else "Heart"
            "more" -> if (de) "Erzähl mehr" else "Tell me more"
            else -> key
        }
    }
}

/** Fragen kosten die andere Person Aufmerksamkeit: ein paar je Stunde, dazu ein Abstand, damit ein Doppeltipp nicht zwei Meldungen schickt. */
private val gestureLimiter = RateLimiter(12, Duration.ofHours(1))
private val gestureGap = RateLimiter(1, Duration.ofSeconds(5))
private val answerLimiter = RateLimiter(60, Duration.ofHours(1))
private val gestureReadLimiter = RateLimiter(240, Duration.ofMinutes(10))

private fun ResultRow.dto() = GestureDto(
    this[LampGestures.id].value.toString(), this[LampGestures.kind], this[LampGestures.createdAt].toString(),
    this[LampGestures.answer], this[LampGestures.answeredAt]?.toString()
)

private fun overview(coupleId: UUID, me: UUID, now: Instant = Instant.now()): GesturesOverview = transaction {
    val since = now.minus(Duration.ofHours(GestureMath.OPEN_HOURS))
    val recent = LampGestures.select { LampGestures.coupleId eq coupleId }.orderBy(LampGestures.createdAt, SortOrder.DESC).limit(20).toList()
        .filter { !it[LampGestures.createdAt].isBefore(since) }
    GesturesOverview(
        toMe = recent.firstOrNull { it[LampGestures.fromId] != me && GestureMath.open(it[LampGestures.createdAt], it[LampGestures.answer] != null, now) }?.dto(),
        fromMe = recent.firstOrNull { it[LampGestures.fromId] == me }?.dto()
    )
}

/** Setzt, was gerade hilft, und schickt die Lampe live an die andere Person. Null, wenn noch keine Stimmung gesetzt ist. */
internal suspend fun setMoodHelp(userId: UUID, help: String?): MoodResponse? {
    val changed = transaction { Moods.update({ Moods.userId eq userId }) { it[Moods.help] = help } } > 0
    if (!changed) return null
    val response = transaction { Moods.select { Moods.userId eq userId }.single() }.let {
        MoodResponse(userId.toString(), it[Moods.mood], it[Moods.updatedAt].toString(), it[Moods.help])
    }
    findPartnerId(userId)?.let { MoodSocketRegistry.sendToUser(it, Json.encodeToString(MoodResponse.serializer(), response)) }
    return response
}

/** Löscht alle Gesten eines Paars (Konto- und Paarlöschung). */
fun deleteGestureData(coupleId: UUID) {
    transaction { LampGestures.deleteWhere { it.run { LampGestures.coupleId eq coupleId } } }
}

fun Route.gestureRoutes() {
    route("/gestures") {
        get {
            val userId = call.currentUserId()
            gestureReadLimiter.hit(userId.toString())?.let { return@get call.respondRateLimited(it) }
            val p = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Gesten"))
            call.respond(overview(p.coupleId, userId))
        }

        post {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Gesten"))
            val kind = call.receive<GestureRequest>().kind?.trim()
            if (!GestureMath.validKind(kind)) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Unbekannte Geste"))
            gestureGap.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            gestureLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            val couple = p.coupleId
            transaction {
                LampGestures.insert {
                    it[LampGestures.coupleId] = couple
                    it[fromId] = userId
                    it[LampGestures.kind] = kind!!
                }
                // Nur die letzten [KEEP] Gesten bleiben (für den Export reicht das, alles Ältere hat keinen Zweck mehr)
                val old = LampGestures.select { LampGestures.coupleId eq couple }.orderBy(LampGestures.createdAt, SortOrder.DESC)
                    .drop(GestureMath.KEEP).map { it[LampGestures.id].value }
                if (old.isNotEmpty()) LampGestures.deleteWhere { it.run { LampGestures.id inList old } }
            }
            PushDispatcher.notify(p.partnerId, "gesture", "action" to kind!!, from = userId)
            call.respond(overview(couple, userId))
        }

        post("/{id}/answer") {
            val userId = call.currentUserId()
            val p = findPartner(userId) ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Gesten"))
            answerLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            val id = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Geste nicht gefunden"))
            val answer = call.receive<GestureAnswerRequest>().answer?.trim()
            val couple = p.coupleId
            val row = transaction { LampGestures.select { (LampGestures.id eq id) and (LampGestures.coupleId eq couple) }.singleOrNull() }
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("Geste nicht gefunden"))
            if (row[LampGestures.fromId] == userId) return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Auf deine eigene Frage kannst du nicht antworten"))
            val kind = row[LampGestures.kind]
            if (!GestureMath.validAnswer(kind, answer)) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Unbekannte Antwort"))
            // Nur einmal: wer zweimal tippt, bekommt den Stand, aber keine zweite Meldung
            val first = transaction {
                LampGestures.update({ (LampGestures.id eq id) and LampGestures.answer.isNull() }) {
                    it[LampGestures.answer] = answer
                    it[answeredAt] = Instant.now()
                }
            } > 0
            if (!first) return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Du hast schon geantwortet"))
            GestureMath.helpFromAnswer(kind, answer!!)?.let { setMoodHelp(userId, it) }
            PushDispatcher.notify(row[LampGestures.fromId], "gesture", "action" to "answer", "answer" to answer, from = userId)
            call.respond(overview(couple, userId))
        }
    }
}
