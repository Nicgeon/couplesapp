package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Countdowns eines Paars. [kind] ist „custom“ (von einer Person angelegt) oder „anniversary“ (Standard-Countdown, der sich mit dem
 * Paar-Datum `Couples.anniversaryDate` abgleicht, siehe ensureAnniversary). [eventDate] ist das Datum des Termins; bei [yearly] und
 * beim Jahrestag zählt das nächste Mal davon. [remind] ist eine Bitmaske der Vorlaufzeiten (1 = 1 Tag, 2 = 7 Tage, 4 = 30 Tage),
 * am Tag selbst gibt es immer eine Meldung. [notifiedKey] merkt sich „Datum/Meldung“ der zuletzt versandten Meldung, damit keine doppelt kommt.
 * Bewusst ohne Fremdschlüssel (wie Events und Listen): Löschen von Konto oder Paar räumt gezielt auf (siehe deleteCountdownData).
 */
object Countdowns : UUIDTable("countdowns") {
    val coupleId = uuid("couple_id").index()
    val kind = varchar("kind", 12).default("custom")
    val title = varchar("title", 60).default("")
    val eventDate = date("event_date")
    val icon = varchar("icon", 12).default("heart")
    val yearly = bool("yearly").default(false)
    val remind = integer("remind").default(2)
    val createdBy = uuid("created_by").nullable()
    val notifiedKey = varchar("notified_key", 24).nullable()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())
}
