package com.couplesapp.routes

import com.couplesapp.models.Couples
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class PartnerInfo(
    val coupleId: UUID,
    val partnerId: UUID,
    val pairedAt: Instant,
    val anniversaryDate: LocalDate?,
    /** Die Sprache, die das Paar für Spiele mit Wörtern vorgibt („de“ oder „en“), null = keine Vorgabe. */
    val gameLanguage: String? = null
)

/** Liefert Partner-Infos, oder null falls kein (noch aktiver) Partner existiert. */
fun findPartner(userId: UUID): PartnerInfo? {
    val coupleRow = transaction {
        Couples.select {
            ((Couples.userAId eq userId) or (Couples.userBId eq userId)) and Couples.dissolvedAt.isNull()
        }.singleOrNull()
    } ?: return null

    val partnerId = if (coupleRow[Couples.userAId].value == userId) {
        coupleRow[Couples.userBId].value
    } else {
        coupleRow[Couples.userAId].value
    }

    return PartnerInfo(
        coupleId = coupleRow[Couples.id].value,
        partnerId = partnerId,
        pairedAt = coupleRow[Couples.createdAt],
        anniversaryDate = coupleRow[Couples.anniversaryDate],
        gameLanguage = coupleRow[Couples.gameLanguage]
    )
}

/** Bequemlichkeits-Variante, wenn nur die Partner-ID gebraucht wird. */
fun findPartnerId(userId: UUID): UUID? = findPartner(userId)?.partnerId
