package com.couplesapp.routes

import com.couplesapp.models.Events
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

/** Schreibt einen Eintrag ins gemeinsame Ereignisprotokoll. Fehler beim Protokollieren dürfen nie die eigentliche Aktion stören. */
fun recordEvent(coupleId: UUID, userId: UUID?, kind: String, vararg data: Pair<String, String>) {
    runCatching {
        transaction {
            Events.insert {
                it[Events.coupleId] = coupleId
                it[Events.userId] = userId
                it[Events.kind] = kind
                it[dataJson] = if (data.isEmpty()) null else JsonObject(data.associate { p -> p.first to JsonPrimitive(p.second) }).toString()
            }
        }
    }
}
