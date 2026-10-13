package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Gemeinsame Listen eines Paars: Wunschliste, Date-Ideen, Bucket List, freie Liste ([kind]: wish, dates, bucket, free).
 * Bewusst ohne Fremdschlüssel (wie Events): Löschen von Konto oder Paar räumt gezielt auf (siehe deleteListData).
 */
object SharedLists : UUIDTable("shared_lists") {
    val coupleId = uuid("couple_id").index()
    val kind = varchar("kind", 10)
    val title = varchar("title", 100)
    val createdBy = uuid("created_by")
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())
}

/**
 * Ein Punkt einer Liste. [ownerId] ist bei Wunschlisten die Person, deren Wunsch es ist: Nur die andere sieht und setzt
 * [reservedBy] (Reservierung), die Wünschende erfährt davon nie etwas. [photoId] verweist auf ein Foto der Erinnerungen (eigener Speicher oder Immich).
 */
object ListItems : UUIDTable("list_items") {
    val listId = uuid("list_id").index()
    val text = varchar("text", 200)
    val note = varchar("note", 500).nullable()
    val ownerId = uuid("owner_id").nullable()
    val addedBy = uuid("added_by")
    val doneAt = timestamp("done_at").nullable()
    val doneBy = uuid("done_by").nullable()
    val photoId = varchar("photo_id", 64).nullable()
    val reservedBy = uuid("reserved_by").nullable()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())
}
