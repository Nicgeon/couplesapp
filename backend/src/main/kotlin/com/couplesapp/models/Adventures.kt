package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Ein Abenteuer des Paars (Roadmap Punkt 23), sobald jemand eine Karte merkt, vorschlägt oder eine eigene anlegt. [cardKey] verweist auf den Katalog
 * (`AdventureCatalog`); ohne sie ist es eine eigene Karte mit [title]. [status]: `saved` (gemerkt), `proposed` (von [proposedBy] vorgeschlagen, die andere
 * Person nimmt an oder nicht), `accepted` (mit Termin als Countdown [countdownId]) oder `lived` (an [livedOn], mit einem Foto der Erinnerungen [photoId]).
 * Nichts läuft ab.
 */
object Adventures : UUIDTable("adventures") {
    val coupleId = uuid("couple_id").index()
    val cardKey = varchar("card_key", 16).nullable()
    val title = varchar("title", 80).default("")
    val category = varchar("category", 10).default("home")
    val duration = varchar("duration", 8).default("short")
    val cost = varchar("cost", 8).default("free")
    val status = varchar("status", 10).default("saved")
    val createdBy = uuid("created_by")
    val proposedBy = uuid("proposed_by").nullable()
    val acceptedAt = timestamp("accepted_at").nullable()
    val countdownId = uuid("countdown_id").nullable()
    val livedOn = date("lived_on").nullable()
    val photoId = varchar("photo_id", 64).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}

/** Die drei Karten eines Zeitraums von zwei Wochen ([cycleStart], ein Montag), einmal gezogen und dann fest; frühere Züge zeigen, was schon zu sehen war. */
object AdventureHands : UUIDTable("adventure_hands") {
    val coupleId = uuid("couple_id").index()
    val cycleStart = date("cycle_start")
    val cards = varchar("cards", 64)

    init {
        uniqueIndex(coupleId, cycleStart)
    }
}
