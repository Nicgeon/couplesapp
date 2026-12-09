package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

object Moods : UUIDTable("moods") {
    val userId = reference("user_id", Users).uniqueIndex()
    val mood = varchar("mood", 32)
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    /** Was gerade hilft (Roadmap Punkt 27): `listen`, `distract`, `tackle`, `rest` oder null. Eine neue Stimmung setzt es zurück. */
    val help = varchar("help", 10).nullable()
}
