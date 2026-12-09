package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * „Wenn’s knirscht“ (Roadmap Punkt 26), Versöhnen: ein Satz von [fromId] an die andere Person, der die Hand reicht (eigener Text, die festen Sätze
 * sind nur Anfänge). [readAt]: die andere Person hat ihn gesehen; [reply]: ihre eine Antwort als fester Schlüssel (`yes`, `later`, `thanks`).
 * Erscheint nie im Rückblick, in der Zeitleiste oder einer Statistik; die Auszeit liegt bewusst nur im Speicher (`QuarrelPauses`).
 */
object ReconcileNotes : UUIDTable("reconcile_notes") {
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val text = varchar("text", 300)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val readAt = timestamp("read_at").nullable()
    val reply = varchar("reply", 10).nullable()
    val replyAt = timestamp("reply_at").nullable()
}
