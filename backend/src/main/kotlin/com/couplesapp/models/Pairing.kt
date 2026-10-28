package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date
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
    // Frei wählbares Jubiläumsdatum ("zusammen seit"), unabhängig davon,
    // wann das Pairing in der App stattgefunden hat. Null = noch nicht gesetzt,
    // Client fällt dann auf createdAt zurück.
    val anniversaryDate = date("anniversary_date").nullable()
    // Gesetzt, wenn sich das Paar getrennt hat. Ab dann gilt das Paar sofort
    // als nicht mehr verknüpft (siehe findPartner) - die Zeile selbst bleibt
    // aber noch für eine Aufbewahrungsfrist stehen, bevor der CleanupScheduler
    // sie endgültig löscht (siehe COUPLE_RETENTION_DAYS dort).
    val dissolvedAt = timestamp("dissolved_at").nullable()
    // Die Sprache, die das Paar für Spiele mit Wörtern vorgibt ("de" oder "en"; null = keine Vorgabe). Beide dürfen sie jederzeit ändern. Sie belegt nur die
    // Wahl beim Einladen vor; Stimmung, Quiz, Fragen und Meldungen bleiben in der App-Sprache jeder Person.
    val gameLanguage = varchar("game_language", 2).nullable()
}

/**
 * Ein Datensatz pro Nutzer, sobald er Teil eines Couples-Eintrags ist.
 * Der Unique-Index auf userId ist die eigentliche Absicherung gegen doppeltes
 * Pairing: Zwei gleichzeitige "/pairing/join"-Requests für denselben Nutzer
 * können beide die Applikations-Prüfung (findPartnerId == null) passieren,
 * bevor der jeweils andere committet hat. Der Insert hier schlägt für einen
 * der beiden auf DB-Ebene fehl, egal wie die Transaktionen verschachtelt laufen.
 */
object CoupleMembers : UUIDTable("couple_members") {
    val userId = reference("user_id", Users).uniqueIndex()
    val coupleId = reference("couple_id", Couples)
}
