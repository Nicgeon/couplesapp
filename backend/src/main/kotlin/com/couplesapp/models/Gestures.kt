package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Eine Geste an der Lampe der anderen Person (Roadmap Punkt 27): „Erzähl mir davon“ (`tell`) oder „Brauchst du was?“ (`need`). Die Antwort ist ein
 * fester Schlüssel, nie ein Text. Bewusst ohne Fremdschlüssel (wie Events): `deleteGestureData` räumt mit dem Paar auf.
 */
object LampGestures : UUIDTable("lamp_gestures") {
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val kind = varchar("kind", 8)
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val answer = varchar("answer", 10).nullable()
    val answeredAt = timestamp("answered_at").nullable()
}
