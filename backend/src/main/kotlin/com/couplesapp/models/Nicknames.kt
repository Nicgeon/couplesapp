package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Spitzname, den [giverId] für [targetId] vergeben hat. Ihn sieht nur die vergebende Person (in ihrer App, ihren Widgets und
 * Meldungen); [targetId] bekommt ihn nie zu sehen und er steht nur im Export der vergebenden Person. Je Paar von Personen höchstens
 * ein Eintrag. Bewusst ohne Fremdschlüssel (wie Events und Listen): Trennen und Kontolöschung räumen gezielt auf (siehe deleteNicknames).
 */
object PartnerNicknames : UUIDTable("partner_nicknames") {
    val giverId = uuid("giver_id")
    val targetId = uuid("target_id")
    val nickname = varchar("nickname", 24)
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())

    init {
        uniqueIndex(giverId, targetId)
    }
}
