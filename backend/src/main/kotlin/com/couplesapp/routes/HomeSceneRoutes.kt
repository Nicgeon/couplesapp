package com.couplesapp.routes

import com.couplesapp.models.Adventures
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Dreams
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.GoalCheers
import com.couplesapp.models.Goals
import com.couplesapp.models.ListItems
import com.couplesapp.models.SharedLists
import com.couplesapp.models.ThanksNotes
import com.couplesapp.security.RateLimiter
import com.couplesapp.security.currentUserId
import com.couplesapp.security.respondRateLimited
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Duration
import java.util.UUID

// Lebendige Möbel: ein Abruf für das Zuhause der App (beim Start, beim Zurückkehren und nach Meldungen zu Pinnwand, Abenteuern, Glas und Listen).
// Rechnung in HomeSceneMath; hier nur das Zusammentragen. Liest nur, speichert nichts.

private val sceneReads = RateLimiter(120, Duration.ofMinutes(10))

/** Stand der Möbel für [userId] im Paar [p]. */
fun homeSceneOf(userId: UUID, p: PartnerInfo): HomeSceneDto {
    val couple = p.coupleId
    val today = streakToday()
    val board = transaction {
        val rows = Dreams.select { Dreams.coupleId eq couple }.orderBy(Dreams.createdAt, SortOrder.ASC).toList()
        val cdIds = rows.mapNotNull { it[Dreams.countdownId] }.toSet()
        val withDate = if (cdIds.isEmpty()) emptySet() else Countdowns.select { Countdowns.coupleId eq couple }.map { it[Countdowns.id].value }.filter { it in cdIds }.toSet()
        val dreams = rows.map {
            HomeSceneMath.DreamFact(it[Dreams.category], DreamsMath.effectiveStatus(it[Dreams.status], it[Dreams.countdownId]?.let { id -> id in withDate } == true))
        }
        val openGoals = Goals.select { (Goals.coupleId eq couple) and (Goals.status eq "open") }.map { it[Goals.id].value }
        val cheered = openGoals.isNotEmpty() && GoalCheers.select { (GoalCheers.goalId inList openGoals) and (GoalCheers.day eq today) }.limit(1).count() > 0
        dreams to (openGoals.isNotEmpty() to cheered)
    }.let { (dreams, goals) -> HomeSceneMath.board(dreams, goals.first, goals.second, yearTalkDue(userId, p)) }
    val pack = transaction {
        val rows = Adventures.select { Adventures.coupleId eq couple }.toList()
        val cdIds = rows.mapNotNull { it[Adventures.countdownId] }.toSet()
        val planDates = if (cdIds.isEmpty()) emptyMap() else
            Countdowns.select { Countdowns.coupleId eq couple }.associate { it[Countdowns.id].value to it[Countdowns.eventDate] }.filterKeys { it in cdIds }
        rows.map {
            HomeSceneMath.AdventureFact(
                status = it[Adventures.status], proposedByMe = it[Adventures.status] == "proposed" && it[Adventures.proposedBy] == userId,
                category = it[Adventures.category], planDate = it[Adventures.countdownId]?.let { id -> planDates[id] }, livedOn = it[Adventures.livedOn]
            )
        }
    }.let { HomeSceneMath.pack(it, today) }
    val thanks = transaction {
        val all = ThanksNotes.select { ThanksNotes.coupleId eq couple }.count()
        val unread = ThanksNotes.select { (ThanksNotes.coupleId eq couple) and (ThanksNotes.fromId neq userId) and ThanksNotes.readAt.isNull() }.count()
        HomeSceneMath.thanks(all, unread)
    }
    val ideas = transaction {
        val lists = SharedLists.select { SharedLists.coupleId eq couple }.map { it[SharedLists.id].value }
        HomeSceneMath.ideas(if (lists.isEmpty()) 0 else ListItems.select { (ListItems.listId inList lists) and ListItems.doneAt.isNull() }.count())
    }
    return HomeSceneDto(board, pack, thanks, ideas)
}

fun Route.homeSceneRoutes() {
    get("/home/scene") {
        val userId = call.currentUserId()
        sceneReads.hit(userId.toString())?.let { return@get call.respondRateLimited(it) }
        val p = findPartner(userId) ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für das Zuhause"))
        call.respond(homeSceneOf(userId, p))
    }
}
