package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Der Brief einer Person zum Wochengespräch (Roadmap Punkt 22): je Paar, Woche ([weekStart], Montag) und Person höchstens einer. Drei Dinge, die ich
 * an dir geschätzt habe, was gut lief, ein Wunsch, ein Plan für ein Date. Bis [sealedAt] ist es ein Entwurf; die andere Person sieht den Brief erst,
 * wenn beide versiegelt haben.
 */
object WeekTalks : UUIDTable("week_talks") {
    val coupleId = uuid("couple_id").index()
    val weekStart = date("week_start")
    val userId = uuid("user_id")
    val thanks1 = varchar("thanks1", 200).default("")
    val thanks2 = varchar("thanks2", 200).default("")
    val thanks3 = varchar("thanks3", 200).default("")
    val wentWell = varchar("went_well", 200).default("")
    val wish = varchar("wish", 200).default("")
    val datePlan = varchar("date_plan", 200).default("")
    val sealedAt = timestamp("sealed_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(coupleId, weekStart, userId)
    }
}
