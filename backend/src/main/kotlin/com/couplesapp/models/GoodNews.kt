package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Eine gute Nachricht (Roadmap Punkt 25, „Freu dich mit mir!“): von [fromId] an die andere Person, kurzer Text, dazu freiwillig das Gefühl,
 * mit dem sie geteilt wurde ([mood], fester Bezeichner). [readAt]: die andere Person hat sie geöffnet; [reply]: ihre eine Antwort.
 * [videoBytes]/[videoExpiresAt]: ein kurzes Video als Story (verschlüsselt im Foto-Verzeichnis), das nach 24 Stunden verschwindet;
 * danach bleibt nur der Text. Nie gezählt, keine Punkte.
 */
object GoodNews : UUIDTable("good_news") {
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val text = varchar("text", 200)
    val mood = varchar("mood", 30).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val readAt = timestamp("read_at").nullable()
    val reply = varchar("reply", 300).nullable()
    val replyAt = timestamp("reply_at").nullable()
    val videoBytes = integer("video_bytes").nullable()
    val videoExpiresAt = timestamp("video_expires_at").nullable()
}
