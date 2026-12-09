package de.nicgeon.couplesapp.mood

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.nicgeon.couplesapp.core.network.MoodResponse
import de.nicgeon.couplesapp.core.network.MoodStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

internal const val MOOD_OWNER_SELF = "self"
internal const val MOOD_OWNER_PARTNER = "partner"

@Entity(tableName = "mood_cache")
data class MoodCacheEntity(
    @PrimaryKey val owner: String,
    val moodId: String,
    val updatedAt: Instant,
    val pending: Boolean = false,
    /** Was gerade hilft (Roadmap Punkt 27), null = nichts angegeben */
    val help: String? = null
)

@Dao
interface MoodDao {
    @Upsert
    suspend fun upsert(entity: MoodCacheEntity)

    @Query("SELECT * FROM mood_cache WHERE owner = :owner")
    fun observe(owner: String): Flow<MoodCacheEntity?>

    @Query("DELETE FROM mood_cache WHERE owner = :owner")
    suspend fun clear(owner: String)
}

internal fun MoodCacheEntity.toStatus(): MoodStatus =
    MoodStatus.Found(MoodResponse(userId = owner, mood = moodId, updatedAt = updatedAt.toString(), help = help))

internal fun MoodResponse.toEntity(owner: String, pending: Boolean = false) = MoodCacheEntity(
    owner = owner,
    moodId = mood,
    updatedAt = runCatching { Instant.parse(updatedAt) }.getOrDefault(Instant.now()),
    pending = pending,
    help = help
)
