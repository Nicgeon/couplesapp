package com.couplesapp.routes

import com.couplesapp.models.Couples
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.UUID

data class PartnerInfo(val partnerId: UUID, val pairedAt: Instant)

/** Liefert Partner-ID und Zeitpunkt der Verknüpfung, oder null falls kein Partner existiert. */
fun findPartner(userId: UUID): PartnerInfo? {
    val coupleRow = transaction {
        Couples.select { (Couples.userAId eq userId) or (Couples.userBId eq userId) }.singleOrNull()
    } ?: return null

    val partnerId = if (coupleRow[Couples.userAId].value == userId) {
        coupleRow[Couples.userBId].value
    } else {
        coupleRow[Couples.userAId].value
    }

    return PartnerInfo(partnerId, coupleRow[Couples.createdAt])
}

/** Bequemlichkeits-Variante, wenn nur die Partner-ID gebraucht wird. */
fun findPartnerId(userId: UUID): UUID? = findPartner(userId)?.partnerId
