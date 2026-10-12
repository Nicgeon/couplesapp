package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Eine Anmeldung auf einem Gerät. Das Zugriffs-Token (JWT, kurz gültig) trägt die Sitzungs-ID (`sid`); das Refresh-Token
 * wird nur als Hash gespeichert und bei jeder Erneuerung ausgetauscht. Ist eine Sitzung widerrufen, ist auch ihr
 * Zugriffs-Token sofort ungültig.
 */
object AuthSessions : UUIDTable("auth_sessions") {
    val userId = reference("user_id", Users)
    val refreshHash = varchar("refresh_hash", 64)
    // Das vorherige Refresh-Token gilt kurz weiter, falls die Antwort einer Erneuerung unterwegs verloren ging
    val prevRefreshHash = varchar("prev_refresh_hash", 64).nullable()
    val rotatedAt = timestamp("rotated_at").clientDefault { Instant.now() }
    val deviceName = varchar("device_name", 100).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val lastUsedAt = timestamp("last_used_at").clientDefault { Instant.now() }
    val expiresAt = timestamp("expires_at")
    val revokedAt = timestamp("revoked_at").nullable()
}
