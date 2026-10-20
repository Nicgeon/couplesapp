package com.couplesapp.routes

import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.GameResults
import com.couplesapp.models.Games
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Eine beendete Partie im Verlauf, aus Sicht der Person: [result] ist „win“, „lose“, „draw“ oder „done“ (gemeinsames Ende). */
@Serializable
data class GameHistoryItem(val id: String, val kind: String, val finishedAt: String, val result: String)

@Serializable
data class GameKindTotal(val kind: String, val played: Int, val won: Int, val lost: Int)

/** Alle bisher gespielten Partien des Paars aus Sicht der Person, auch die schon aus der Liste entfernten. */
@Serializable
data class GameTotals(val played: Int = 0, val won: Int = 0, val lost: Int = 0, val draw: Int = 0, val done: Int = 0, val kinds: List<GameKindTotal> = emptyList())

@Serializable
data class GameHistoryResponse(val items: List<GameHistoryItem>, val hasMore: Boolean, val totals: GameTotals)

/** Reine Rechenregeln des Verlaufs (getrennt von der Datenbank, damit sie sich testen lassen). */
object GameHistoryMath {
    /** Ein Ergebnis, soweit der Verlauf es braucht. */
    data class Row(val kind: String, val result: String, val winnerId: UUID?)

    /** Der Ausgang aus Sicht von [viewer]: „win“, „lose“, „draw“ oder „done“. */
    fun viewerResult(result: String, winnerId: UUID?, viewer: UUID): String =
        if (result == "win") (if (winnerId == viewer) "win" else "lose") else result

    /** Summen über alle Partien und je Art (die häufigsten Arten zuerst, bei Gleichstand nach Namen). */
    fun totals(rows: List<Row>, viewer: UUID): GameTotals {
        val mine = rows.map { it to viewerResult(it.result, it.winnerId, viewer) }
        val kinds = mine.groupBy { it.first.kind }.map { (kind, list) ->
            GameKindTotal(kind, list.size, list.count { it.second == "win" }, list.count { it.second == "lose" })
        }.sortedWith(compareByDescending<GameKindTotal> { it.played }.thenBy { it.kind })
        return GameTotals(
            played = mine.size, won = mine.count { it.second == "win" }, lost = mine.count { it.second == "lose" },
            draw = mine.count { it.second == "draw" }, done = mine.count { it.second == "done" }, kinds = kinds
        )
    }
}

private val historyLimiter = RateLimiter(60, Duration.ofMinutes(10))

/** Hält das Ergebnis einer eben beendeten Partie fest (innerhalb der Transaktion, die das Spiel beendet). Mehrfach aufgerufen bleibt es bei einem Eintrag. */
internal fun recordGameResult(row: ResultRow, result: String, winnerSeat: Int?, finishedAt: Instant) {
    GameResults.insertIgnore {
        it[coupleId] = row[Games.coupleId]
        it[gameId] = row[Games.id].value
        it[kind] = row[Games.kind]
        it[creatorId] = row[Games.creatorId]
        it[partnerId] = row[Games.partnerId]
        it[GameResults.result] = result
        it[winnerId] = when (winnerSeat) { 0 -> row[Games.creatorId]; 1 -> row[Games.partnerId]; else -> null }
        it[GameResults.finishedAt] = finishedAt
    }
}

/** Trägt für beendete Spiele ohne Ergebnis eins nach (beim Start; Spiele aus der Zeit vor dem Verlauf). */
fun backfillGameResults() {
    transaction {
        val have = GameResults.selectAll().map { it[GameResults.gameId] }.toSet()
        Games.select { Games.status eq "finished" }.forEach { g ->
            if (g[Games.id].value in have) return@forEach
            val result = g[Games.result] ?: return@forEach
            recordGameResult(g, result, g[Games.winnerSeat], g[Games.finishedAt] ?: g[Games.updatedAt])
        }
    }
}

/** Die Ergebnisse des Paars, neueste zuerst. */
internal fun gameResultsOf(coupleId: UUID, before: Instant? = null, limit: Int? = null): List<ResultRow> = transaction {
    val query = GameResults.select { (GameResults.coupleId eq coupleId) and (if (before != null) GameResults.finishedAt less before else (GameResults.coupleId eq coupleId)) }
        .orderBy(GameResults.finishedAt, SortOrder.DESC)
    (if (limit != null) query.limit(limit) else query).toList()
}

/** GET /games/history: die letzten Partien (30 je Seite, `before` = Zeitpunkt der letzten gezeigten) und die Summen über alle. */
internal suspend fun handleGameHistory(call: ApplicationCall) {
    val userId = call.currentUserId()
    val partner = findPartner(userId) ?: return call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für Minispiele"))
    historyLimiter.hit(userId.toString())?.let { return call.respondRateLimited(it) }
    val before = call.request.queryParameters["before"]?.let { runCatching { Instant.parse(it) }.getOrNull() }
    val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 30).coerceIn(1, 60)
    val all = gameResultsOf(partner.coupleId)
    val totals = GameHistoryMath.totals(all.map { GameHistoryMath.Row(it[GameResults.kind], it[GameResults.result], it[GameResults.winnerId]) }, userId)
    val page = all.filter { before == null || it[GameResults.finishedAt] < before }.take(limit + 1)
    val items = page.take(limit).map {
        GameHistoryItem(it[GameResults.id].value.toString(), it[GameResults.kind], it[GameResults.finishedAt].toString(), GameHistoryMath.viewerResult(it[GameResults.result], it[GameResults.winnerId], userId))
    }
    call.respond(GameHistoryResponse(items, hasMore = page.size > limit, totals = totals))
}
