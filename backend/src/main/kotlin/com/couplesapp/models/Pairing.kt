package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

object InviteCodes : UUIDTable("invite_codes") {
    val code = varchar("code", 8).uniqueIndex()
    val userId = reference("user_id", Users)
    val expiresAt = timestamp("expires_at")
    val usedAt = timestamp("used_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}

object Couples : UUIDTable("couples") {
    val userAId = reference("user_a_id", Users)
    val userBId = reference("user_b_id", Users)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}
