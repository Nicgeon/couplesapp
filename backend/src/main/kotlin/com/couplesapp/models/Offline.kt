package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Eine Zeit „Zusammen offline“ (Roadmap Punkt 29): [fromId] fragt [toId] für [minutes] Minuten; mit „Bin dabei“ beginnt sie für beide. [state]:
 * `invited` (offen), `declined` („Nicht jetzt“), `withdrawn` (zurückgenommen), `running` (läuft), `done` (vorbei, planmäßig oder früher beendet,
 * dann steht in [endedBy], wer aufgehört hat). Bewusst ohne Fremdschlüssel (wie Events): `deleteOfflineData` räumt mit dem Paar auf.
 */
object OfflineTimes : UUIDTable("offline_times") {
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val toId = uuid("to_id")
    val minutes = integer("minutes")
    val state = varchar("state", 10).default("invited")
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val startedAt = timestamp("started_at").nullable()
    val endsAt = timestamp("ends_at").nullable()
    val endedAt = timestamp("ended_at").nullable()
    val endedBy = uuid("ended_by").nullable()
}
