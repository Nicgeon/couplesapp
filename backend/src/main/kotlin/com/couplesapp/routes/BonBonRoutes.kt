package com.couplesapp.routes

import com.couplesapp.models.BonBonAssertionResponse
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.Users
import com.couplesapp.security.BonBonSso
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

/** Anzeigename für BonBon: Profilname, sonst der Teil vor dem @ - die volle E-Mail-Adresse geht nie an BonBon. */
private fun bonbonNameOf(userId: UUID): String = transaction {
    val row = Users.select { Users.id eq userId }.single()
    row[Users.displayName]?.trim()?.takeIf { it.isNotEmpty() } ?: row[Users.email].substringBefore("@")
}.ifBlank { "Ohne Namen" }

fun Route.bonbonRoutes() {
    route("/integrations/bonbon") {

        // POST statt GET und no-store, weil hier eine Zugangsberechtigung ausgestellt wird,
        // die nie von einem Cache ausgeliefert werden darf. Die Assertion wird nicht geloggt.
        post("/assertion") {
            call.response.header(HttpHeaders.CacheControl, "no-store")

            if (!BonBonSso.enabled) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Die Gutschein-Anbindung ist auf diesem Server nicht eingerichtet"))
                return@post
            }

            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Du brauchst einen verknüpften Partner für gemeinsame Gutscheine"))
                    return@post
                }

            val assertion = BonBonSso.createAssertion(
                userId = userId,
                name = bonbonNameOf(userId),
                coupleId = partnerInfo.coupleId,
                partnerId = partnerInfo.partnerId,
                partnerName = bonbonNameOf(partnerInfo.partnerId)
            )
            call.respond(
                BonBonAssertionResponse(
                    assertion = assertion,
                    baseUrl = BonBonSso.baseUrl,
                    partnerId = partnerInfo.partnerId.toString(),
                    pairedAt = partnerInfo.pairedAt.toString()
                )
            )
        }
    }
}
