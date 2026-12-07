package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Ein Danke-Zettel im Dankbarkeitsglas (Roadmap Punkt 24): von [fromId] an die andere Person, kurzer Text auf Papier in einer Farbe ([color]).
 * [readAt]: die andere Person hat ihn aufgefaltet (bis dahin kann ihn die schreibende Person zurücknehmen); [heartAt]: sie hat mit einem Herz
 * geantwortet. Nie gezählt, keine Punkte.
 */
object ThanksNotes : UUIDTable("thanks_notes") {
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val text = varchar("text", 140)
    val color = varchar("color", 8).default("honey")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val readAt = timestamp("read_at").nullable()
    val heartAt = timestamp("heart_at").nullable()
}
