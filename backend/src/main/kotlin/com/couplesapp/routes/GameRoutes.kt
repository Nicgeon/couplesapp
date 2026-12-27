package com.couplesapp.routes

import com.couplesapp.games.GameEngine
import com.couplesapp.games.GameRegistry
import com.couplesapp.games.Outcome
import com.couplesapp.games.other
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Games
import com.couplesapp.models.StatusResponse
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import com.couplesapp.ws.GameSocketRegistry
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.webSocket
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

/** Ein Spiel in der Liste und im Detail. [seat] ist mein Platz (0 = ich habe eingeladen), [result] aus meiner Sicht: „win“, „lose“, „draw“ oder „done“. */
@Serializable
data class GameDto(
    val id: String, val kind: String, val status: String, val seat: Int, val turnMine: Boolean, val result: String? = null,
    val createdAt: String, val updatedAt: String,
    /** Die Sprache der Wörter („de“ oder „en“) bei Spielen, die eine für die ganze Partie haben (Wörter-Duell), sonst null: Dort sieht jede Person das Spiel in ihrer App-Sprache. */
    val lang: String? = null
)

@Serializable
data class GameListResponse(val games: List<GameDto>)

/** Das Spiel samt dem Zustand, den mein Platz sehen darf. */
@Serializable
data class GameDetailDto(val game: GameDto, val state: JsonObject)

@Serializable
data class CreateGameRequest(val kind: String, val options: JsonObject = JsonObject(emptyMap()))

@Serializable
data class GameMoveRequest(val move: JsonObject)

/** Wie viele Spiele ein Paar gleichzeitig offen haben kann (Einladungen und laufende), und wie lange abgeschlossene Spiele in der Liste bleiben. */
internal object GameLimits {
    const val MAX_OPEN = 8
    const val MAX_FINISHED_LISTED = 10
    const val MAX_OPTIONS_CHARS = 2_000
    const val MAX_MOVE_CHARS = 4_000
    /** Spiele ohne Bewegung werden nach so vielen Tagen aufgeräumt. */
    const val STALE_DAYS = 30L
}

private val createLimiter = RateLimiter(30, Duration.ofHours(1))
private val moveLimiter = RateLimiter(240, Duration.ofMinutes(10))
private val acceptLimiter = RateLimiter(60, Duration.ofMinutes(10))
private val json = Json { ignoreUnknownKeys = true }

private fun ResultRow.seatOf(userId: UUID): Int? = when (userId) {
    this[Games.creatorId] -> 0
    this[Games.partnerId] -> 1
    else -> null
}

private fun ResultRow.userAt(seat: Int): UUID = if (seat == 0) this[Games.creatorId] else this[Games.partnerId]

private fun ResultRow.toDto(userId: UUID): GameDto {
    val seat = seatOf(userId) ?: 0
    val winner = this[Games.winnerSeat]
    return GameDto(
        id = this[Games.id].value.toString(), kind = this[Games.kind], status = this[Games.status], seat = seat,
        // „Dran“ ist man auch, wenn beide gleichzeitig spielen (Zug-Platz leer), solange das Spiel läuft
        turnMine = this[Games.status] == "active" && (this[Games.turnSeat] == seat || this[Games.turnSeat] == null),
        result = when (this[Games.result]) {
            "win" -> if (winner == seat) "win" else "lose"
            else -> this[Games.result]
        },
        createdAt = this[Games.createdAt].toString(), updatedAt = this[Games.updatedAt].toString(),
        lang = if (GameRegistry.engine(this[Games.kind])?.choosesLanguage == true) gameLanguageOf(this) else null
    )
}

/** Die beim Einladen gewählte Sprache der Wörter. */
private fun gameLanguageOf(row: ResultRow): String = if (optionsOf(row).stringOr("lang", "de") == "en") "en" else "de"

private fun stateOf(row: ResultRow): JsonObject = runCatching { json.parseToJsonElement(row[Games.stateJson]).jsonObject }.getOrDefault(JsonObject(emptyMap()))

/** Das Spiel, wenn die Person eines der beiden Plätze hat; fremde Spiele verhalten sich wie nicht vorhanden. */
private fun loadGame(id: UUID, userId: UUID, lock: Boolean = false): ResultRow? = transaction {
    val query = Games.select { Games.id eq id }
    (if (lock) query.forUpdate() else query).singleOrNull()?.takeIf { it.seatOf(userId) != null }
}

/** Sagt beiden Plätzen, dass sich bei diesem Spiel etwas geändert hat (die App holt den Stand selbst). */
private fun announce(row: ResultRow) {
    val message = """{"type":"game","id":"${row[Games.id].value}","status":"${row[Games.status]}"}"""
    scopeLaunch {
        GameSocketRegistry.sendToUser(row[Games.creatorId], message)
        GameSocketRegistry.sendToUser(row[Games.partnerId], message)
    }
}

private val socketScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
private fun scopeLaunch(block: suspend () -> Unit) { socketScope.launch { runCatching { block() } } }

private suspend fun ApplicationCall.noPartner() =
    respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Minispiele"))

private suspend fun ApplicationCall.notFound() = respond(HttpStatusCode.NotFound, ErrorResponse("Spiel nicht gefunden"))

private fun idParam(call: ApplicationCall): UUID? = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()

/** Wer das Spiel beendet und warum, für das Ereignisprotokoll und die Meldungen. */
private fun finish(row: ResultRow, winner: Int?, cooperative: Boolean): Triple<String, Int?, Instant> =
    Triple(if (cooperative) "done" else if (winner != null) "win" else "draw", winner, Instant.now())

fun Route.gameRoutes() {
    route("/games") {

        get {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: return@get call.noPartner()
            val rows = transaction { Games.select { Games.coupleId eq partner.coupleId }.orderBy(Games.updatedAt, SortOrder.DESC).toList() }
            val open = rows.filter { it[Games.status] != "finished" }
            val finished = rows.filter { it[Games.status] == "finished" }.take(GameLimits.MAX_FINISHED_LISTED)
            call.respond(GameListResponse((open + finished).map { it.toDto(userId) }))
        }

        // Zu einem Spiel einladen: Der Zustand entsteht erst, wenn die andere Person annimmt
        post {
            val userId = call.currentUserId()
            val partner = findPartner(userId) ?: return@post call.noPartner()
            createLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            val request = call.receive<CreateGameRequest>()
            if (GameRegistry.engine(request.kind) == null) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Unbekanntes Spiel"))
            if (request.options.toString().length > GameLimits.MAX_OPTIONS_CHARS) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Anfrage"))
            // Die Sprache der Wörter: die Wahl der App, sonst die Vorgabe des Paars, sonst die App-Sprache der einladenden Person
            val language = request.options.stringOr("lang", "").takeIf { it in com.couplesapp.i18n.Localization.SUPPORTED }
                ?: partner.gameLanguage ?: com.couplesapp.i18n.Localization.languageOf(call)
            val created = transaction {
                val open = Games.select { (Games.coupleId eq partner.coupleId) and (Games.status neq "finished") }.toList()
                when {
                    open.size >= GameLimits.MAX_OPEN -> "full"
                    open.any { it[Games.kind] == request.kind } -> "same"
                    else -> {
                        val options = JsonObject(request.options + ("lang" to JsonPrimitive(language)))
                        Games.insert {
                            it[coupleId] = partner.coupleId
                            it[kind] = request.kind
                            it[creatorId] = userId
                            it[partnerId] = partner.partnerId
                            it[optionsJson] = options.toString()
                        }.get(Games.id).value.toString()
                    }
                }
            }
            when (created) {
                "full" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Es laufen schon zu viele Spiele. Beendet zuerst eins."))
                "same" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Von diesem Spiel läuft schon eins oder wartet auf Antwort"))
            }
            val row = loadGame(UUID.fromString(created), userId)!!
            PushDispatcher.notify(partner.partnerId, "game", "action" to "invite", "kind" to request.kind, from = userId)
            announce(row)
            call.respond(HttpStatusCode.Created, GameDetailDto(row.toDto(userId), JsonObject(emptyMap())))
        }

        // Verlauf aller beendeten Partien (muss vor /{id} stehen, ist aber ein fester Pfad und geht dem Platzhalter ohnehin vor)
        get("/history") { handleGameHistory(call) }

        get("/{id}") {
            val userId = call.currentUserId()
            val id = idParam(call) ?: return@get call.notFound()
            val row = loadGame(id, userId) ?: return@get call.notFound()
            call.respond(detailOf(row, userId, com.couplesapp.i18n.Localization.languageOf(call)))
        }

        // Die Einladung annehmen: Jetzt entsteht der Zustand, und das Spiel läuft
        post("/{id}/accept") {
            val userId = call.currentUserId()
            val id = idParam(call) ?: return@post call.notFound()
            val engineRow = loadGame(id, userId) ?: return@post call.notFound()
            val engine = GameRegistry.engine(engineRow[Games.kind]) ?: return@post call.notFound()
            // Erst prüfen, ob die Annahme überhaupt möglich ist: Die Vorbereitung (beim Memory eine Abfrage der Fotoquelle) soll nicht jeder beliebige Aufruf auslösen
            if (engineRow.seatOf(userId) != 1) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Die Einladung gilt nur für die eingeladene Person"))
            if (engineRow[Games.status] != "invited") return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Spiel läuft schon oder ist vorbei"))
            acceptLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            val prepared = GameSetup.prepare(engine.kind, userId, optionsOf(engineRow))
            val outcome = transaction {
                val row = Games.select { Games.id eq id }.forUpdate().singleOrNull() ?: return@transaction "missing"
                when {
                    row.seatOf(userId) != 1 -> "not-invited"
                    row[Games.status] != "invited" -> "not-open"
                    else -> {
                        val options = prepared
                        val created = engine.create(options, options.stringOr("lang", "de"), Random.Default)
                        Games.update({ Games.id eq id }) {
                            it[status] = "active"
                            it[optionsJson] = options.toString()
                            it[stateJson] = created.state.toString()
                            it[turnSeat] = created.turn
                            it[updatedAt] = Instant.now()
                        }
                        "ok"
                    }
                }
            }
            when (outcome) {
                "missing" -> return@post call.notFound()
                "not-invited" -> return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Die Einladung gilt nur für die eingeladene Person"))
                "not-open" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Spiel läuft schon oder ist vorbei"))
            }
            val row = loadGame(id, userId)!!
            announce(row)
            // Gemeinsam zu spielen zählt für den Streak (wie Stimmung, Quiz, Haustier und Frage des Tages)
            recordActivity(userId)
            // Wer das Spiel mit der Annahme beginnt, hat die Einladung ausgelöst: Die Einladende wird bei Spielen, die mit ihrem Zug beginnen, benachrichtigt
            if (row[Games.turnSeat] == 0 || row[Games.turnSeat] == null) PushDispatcher.notify(row[Games.creatorId], "game", "action" to "turn", "kind" to row[Games.kind], from = userId)
            call.respond(detailOf(row, userId, com.couplesapp.i18n.Localization.languageOf(call)))
        }

        // Eine Einladung ablehnen (die eingeladene Person) oder zurückziehen (die einladende)
        post("/{id}/decline") {
            val userId = call.currentUserId()
            val id = idParam(call) ?: return@post call.notFound()
            val row = loadGame(id, userId) ?: return@post call.notFound()
            if (row[Games.status] != "invited") return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Spiel läuft schon oder ist vorbei"))
            val seat = row.seatOf(userId)!!
            transaction { Games.deleteWhere { it.run { Games.id eq id } } }
            if (seat == 1) PushDispatcher.notify(row[Games.creatorId], "game", "action" to "declined", "kind" to row[Games.kind], from = userId)
            announce(row)
            call.respond(StatusResponse("ok"))
        }

        post("/{id}/move") {
            val userId = call.currentUserId()
            val id = idParam(call) ?: return@post call.notFound()
            moveLimiter.hit(userId.toString())?.let { return@post call.respondRateLimited(it) }
            val request = call.receive<GameMoveRequest>()
            if (request.move.toString().length > GameLimits.MAX_MOVE_CHARS) return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültiger Zug"))
            val first = loadGame(id, userId) ?: return@post call.notFound()
            val engine = GameRegistry.engine(first[Games.kind]) ?: return@post call.notFound()
            // Der Zug wird unter Sperre der Zeile angewendet, damit zwei gleichzeitige Züge nicht denselben Stand lesen
            val applied: Any = transaction {
                val row = Games.select { Games.id eq id }.forUpdate().singleOrNull() ?: return@transaction "missing"
                val seat = row.seatOf(userId) ?: return@transaction "missing"
                if (row[Games.status] != "active") return@transaction "not-active"
                val turn = row[Games.turnSeat]
                if (turn != null && turn != seat) return@transaction "not-your-turn"
                when (val outcome = engine.move(stateOf(row), seat, request.move, Random.Default)) {
                    is Outcome.Rejected -> outcome
                    is Outcome.Applied -> {
                        val end = outcome.result?.let { finish(row, it.winner, it.cooperative) }
                        Games.update({ Games.id eq id }) {
                            it[stateJson] = outcome.state.toString()
                            it[turnSeat] = outcome.turn
                            it[updatedAt] = Instant.now()
                            if (end != null) {
                                it[status] = "finished"; it[result] = end.first; it[winnerSeat] = end.second; it[finishedAt] = end.third
                            }
                        }
                        // Das Ergebnis bleibt im Verlauf, auch wenn das Spiel später aus der Liste entfernt wird
                        if (end != null) recordGameResult(row, end.first, end.second, end.third)
                        outcome
                    }
                }
            }
            when (applied) {
                "missing" -> return@post call.notFound()
                "not-active" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Das Spiel läuft nicht (mehr)"))
                "not-your-turn" -> return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Du bist gerade nicht dran"))
                is Outcome.Rejected -> return@post call.respond(HttpStatusCode.BadRequest, ErrorResponse(applied.message))
            }
            val row = loadGame(id, userId)!!
            val partnerId = row.userAt(other(row.seatOf(userId)!!))
            // Ein gültiger Zug zählt für den Streak; ein abgelehnter (falscher Zug, nicht dran) kam nie bis hierher
            recordActivity(userId)
            if (row[Games.status] == "finished") {
                recordEvent(row[Games.coupleId], userId, "game_finished", "kind" to row[Games.kind])
                // Eine zu Ende gespielte Partie füllt das Sparschwein für beide, egal wer gewonnen hat
                PointsEngine.awardGame(row[Games.coupleId], row[Games.id].value, row[Games.kind], listOf(row.userAt(0), row.userAt(1)))
                PushDispatcher.notify(partnerId, "game", "action" to "finished", "kind" to row[Games.kind], from = userId)
            } else if (row[Games.turnSeat] == null || row[Games.turnSeat] != row.seatOf(userId)) {
                PushDispatcher.notify(partnerId, "game", "action" to "turn", "kind" to row[Games.kind], from = userId)
            }
            announce(row)
            call.respond(detailOf(row, userId, com.couplesapp.i18n.Localization.languageOf(call)))
        }

        // Ein Spiel beenden oder eine abgeschlossene Runde aus der Liste nehmen: beide Personen dürfen das jederzeit
        delete("/{id}") {
            val userId = call.currentUserId()
            val id = idParam(call) ?: return@delete call.notFound()
            val row = loadGame(id, userId) ?: return@delete call.notFound()
            transaction { Games.deleteWhere { it.run { Games.id eq id } } }
            announce(row)
            call.respond(StatusResponse("ok"))
        }
    }
}

fun Route.gameSocketRoutes() {
    webSocket("/ws/games") {
        val userId = call.currentUserId()
        GameSocketRegistry.register(userId, this, call.currentSessionId())
        try {
            for (frame in incoming) {
                // Vom Client kommt nichts; Züge gehen über POST /games/{id}/move
            }
        } catch (e: kotlinx.coroutines.channels.ClosedReceiveChannelException) {
            // Die andere Seite hat die Verbindung geschlossen – kein Fehler
        } catch (e: java.io.IOException) {
            // z. B. „Ping timeout“, wenn die App im Hintergrund nicht mehr antwortet – kein Fehler
        } finally {
            GameSocketRegistry.unregister(userId, this)
        }
    }
}

private fun optionsOf(row: ResultRow): JsonObject = runCatching { json.parseToJsonElement(row[Games.optionsJson]).jsonObject }.getOrDefault(JsonObject(emptyMap()))

private fun JsonObject.stringOr(key: String, fallback: String): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: fallback

/** Das Spiel mit dem Zustand, den mein Platz sehen darf, in meiner App-Sprache ([language]; die Texte mancher Spiele hängen daran). */
private fun detailOf(row: ResultRow, userId: UUID, language: String): GameDetailDto {
    val seat = row.seatOf(userId) ?: 0
    val engine = GameRegistry.engine(row[Games.kind])
    val state = if (row[Games.status] == "invited" || engine == null) JsonObject(emptyMap()) else engine.view(stateOf(row), seat, language)
    return GameDetailDto(row.toDto(userId), state)
}

/** Räumt alle Spiele eines Paars weg (Konto oder Paar gelöscht). */
fun deleteGameData(coupleId: UUID) {
    transaction {
        Games.deleteWhere { it.run { Games.coupleId eq coupleId } }
        com.couplesapp.models.GameResults.deleteWhere { it.run { com.couplesapp.models.GameResults.coupleId eq coupleId } }
    }
}

/** Räumt Spiele auf, die lange niemand angefasst hat (stündlicher Tick). */
fun deleteStaleGames(now: Instant = Instant.now()) {
    val cutoff = now.minus(Duration.ofDays(GameLimits.STALE_DAYS))
    transaction { Games.deleteWhere { it.run { Games.updatedAt less cutoff } } }
}

/** Vorbereitung, die ein Spiel vor dem Start braucht und nur die Route kann (zum Beispiel Fotos des Paars für das Memory). */
internal object GameSetup {
    fun prepare(kind: String, userId: UUID, options: JsonObject): JsonObject {
        if (kind != "memory") return options
        // Memory spielt mit Fotos aus der Quelle des Paars (eigener Speicher oder Immich); ist sie nicht erreichbar oder zu klein, gibt es Symbole
        val ids = runCatching { resolveSource(userId)?.source?.list(null, 100)?.map { it.id } }.getOrNull().orEmpty()
        return JsonObject(options + ("photos" to kotlinx.serialization.json.JsonArray(ids.shuffled().take(com.couplesapp.games.Memory.PAIRS).map { JsonPrimitive(it) })))
    }
}
