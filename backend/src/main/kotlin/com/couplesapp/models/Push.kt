package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Wohin Live-Meldungen für ein Gerät gehen. Jede Person wählt ihren Zustellweg selbst: "unifiedpush" (Endpoint-URL
 * einer frei wählbaren Verteil-App) oder "fcm" (Firebase-Token, nur wenn der Betreiber ein Dienstkonto hinterlegt hat).
 */
object PushSubscriptions : UUIDTable("push_subscriptions") {
    val userId = reference("user_id", Users)
    val deviceId = varchar("device_id", 100)
    val type = varchar("type", 16)
    val target = varchar("target", 1100)
    // Schlüsselsatz für die Web-Push-Verschlüsselung (RFC 8291), nur bei unifiedpush und nur wenn die App ihn liefert
    val p256dh = varchar("p256dh", 200).nullable()
    val auth = varchar("auth", 100).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(userId, deviceId)
    }
}
