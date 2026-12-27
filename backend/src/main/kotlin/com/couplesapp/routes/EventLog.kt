package com.couplesapp.routes

import com.couplesapp.models.Events
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.temporal.ChronoUnit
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

/**
 * So lange bleibt ein Eintrag im Ereignisprotokoll eines verbundenen Paars (`EVENT_RETENTION_DAYS`, Standard 400 Tage). Das reicht über alles hinaus, was die App
 * je aus dem Protokoll liest (Wochenrückblick 52 Wochen, Stimmungsverlauf 92 Tage, Haustier-Verlauf die letzten Einträge); `0` heißt: nie kürzen.
 * Länger gewünschte Verläufe lassen sich aus dem Export (`activity.json`, `moods.json`) sichern, bevor sie älter werden.
 */
internal fun eventRetentionDays(env: Map<String, String?> = System.getenv()): Long =
    env["EVENT_RETENTION_DAYS"]?.trim()?.toLongOrNull()?.takeIf { it >= 0 } ?: DEFAULT_EVENT_RETENTION_DAYS

internal const val DEFAULT_EVENT_RETENTION_DAYS = 400L

/** Einträge, die für die Zeitleiste der Erinnerungen gebraucht werden, solange das Paar besteht (Haustier weggelaufen und zurückgekehrt: selten, aber Erinnerungen). */
internal val EVENT_KINDS_KEPT = listOf("pet_away", "pet_returned", "pet_grew", "pet_adopted")

/** Löscht Einträge, die älter als die Aufbewahrungsfrist sind (außer den Erinnerungen der Zeitleiste); liefert die Zahl der gelöschten. */
internal fun pruneEvents(now: Instant = Instant.now(), retentionDays: Long = eventRetentionDays()): Int {
    if (retentionDays <= 0) return 0
    val cutoff = now.minus(retentionDays, ChronoUnit.DAYS)
    return transaction { Events.deleteWhere { it.run { (Events.createdAt less cutoff) and (Events.kind notInList EVENT_KINDS_KEPT) } } }
}
