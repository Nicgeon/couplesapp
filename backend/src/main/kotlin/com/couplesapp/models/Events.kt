package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Gemeinsames Ereignisprotokoll eines Paars: wer hat wann was getan (Haustier, Stimmung, Quiz, Tageserfüllung ...).
 * Grundlage für Verlauf, Erinnerungen, Stimmungsverlauf und Wochenrückblick. [kind] ist ein kurzer Schlüssel
 * ("pet_feed", "mood_set" ...), [dataJson] optionale kleine Zusatzfelder. Bewusst ohne Fremdschlüssel, damit das
 * Protokoll beim Löschen von Konto oder Paar gezielt aufgeräumt wird (siehe AccountRoutes, CleanupScheduler).
 */
object Events : UUIDTable("events") {
    val coupleId = uuid("couple_id").index()
    // null = vom System ausgelöst (z. B. Haustier läuft weg)
    val userId = uuid("user_id").nullable()
    val kind = varchar("kind", 40)
    val dataJson = text("data_json").nullable()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
}
