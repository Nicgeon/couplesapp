package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Ein Minispiel eines Paars (Punkt „Minispiele“). [creatorId] sitzt auf Platz 0, [partnerId] (der Eingeladene) auf Platz 1. Ablauf: „invited“ (Einladung,
 * der Zustand ist noch leer), nach der Annahme „active“, am Ende „finished“. [stateJson] gehört der Regelklasse des Spiels (`games/`) und enthält
 * auch Geheimnisse (Schiffe, verdeckte Karten, das gesuchte Wort): Die Routen geben ihn nur durch `GameEngine.view` für den jeweiligen Platz heraus.
 * Bewusst ohne Fremdschlüssel: Löschen von Konto oder Paar räumt gezielt auf (siehe AccountRoutes, CleanupScheduler).
 */
object Games : UUIDTable("games") {
    val coupleId = uuid("couple_id").index()
    val kind = varchar("kind", 20)
    val status = varchar("status", 12).default("invited")
    val creatorId = uuid("creator_id")
    val partnerId = uuid("partner_id")
    // Wer am Zug ist (0 oder 1); null, wenn beide gleichzeitig spielen oder das Spiel nicht läuft
    val turnSeat = integer("turn_seat").nullable()
    val optionsJson = text("options_json").default("{}")
    val stateJson = text("state_json").default("{}")
    // „win“ (winnerSeat gesetzt), „draw“ oder „done“ (gemeinsames Ende ohne Sieger)
    val result = varchar("result", 8).nullable()
    val winnerSeat = integer("winner_seat").nullable()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())
    val finishedAt = timestamp("finished_at").nullable()
}

/**
 * Das Ergebnis einer beendeten Partie für den Verlauf (Erinnerungen, Minispiele, Wochenrückblick). Es bleibt, auch wenn das Spiel aus der Liste entfernt
 * wird, und enthält nie etwas aus dem Spiel (keine Wörter, Karten, Antworten): nur Art, Ausgang und Zeitpunkt. [result] ist „win“ ([winnerId] gesetzt),
 * „draw“ oder „done“ (gemeinsames Ende). Ohne Fremdschlüssel; Konto- und Paarlöschung räumen mit [deleteGameData] auf.
 */
object GameResults : UUIDTable("game_results") {
    val coupleId = uuid("couple_id").index()
    val gameId = uuid("game_id").uniqueIndex()
    val kind = varchar("kind", 20)
    val creatorId = uuid("creator_id")
    val partnerId = uuid("partner_id")
    val result = varchar("result", 8)
    val winnerId = uuid("winner_id").nullable()
    val finishedAt = timestamp("finished_at")
}
