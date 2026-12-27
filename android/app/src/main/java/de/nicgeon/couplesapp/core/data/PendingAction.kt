package de.nicgeon.couplesapp.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import java.time.Instant

/**
 * Generische Offline-Warteschlange (Outbox-Muster): Typ-Discriminator +
 * JSON-Payload statt einer eigenen Tabelle pro Aktion, damit künftige
 * Features (Haustier, Quiz, ...) eigene [type]-Fälle in [SyncWorker]
 * ergänzen können, ohne das Schema zu ändern.
 */
@Entity(tableName = "pending_actions")
data class PendingActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val payloadJson: String,
    val createdAt: Instant
)

@Dao
interface PendingActionDao {
    @Insert
    suspend fun enqueue(action: PendingActionEntity): Long

    @Query("SELECT * FROM pending_actions ORDER BY id ASC")
    suspend fun getAll(): List<PendingActionEntity>

    @Query("SELECT COUNT(*) FROM pending_actions")
    suspend fun count(): Int

    @Query("DELETE FROM pending_actions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM pending_actions WHERE type IN (:types)")
    suspend fun deleteTypes(types: List<String>)
}
