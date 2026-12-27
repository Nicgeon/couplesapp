package de.nicgeon.couplesapp.pet

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.nicgeon.couplesapp.core.network.PetResponse
import kotlinx.coroutines.flow.Flow

/** Eine Zeile für das Paar-Haustier des aktuell eingeloggten Nutzers - feste id, kein eigener Schlüssel nötig. */
@Entity(tableName = "pet_cache")
data class PetCacheEntity(
    @PrimaryKey val id: Int = 0,
    val name: String,
    val species: String,
    val hunger: Int,
    val happiness: Int,
    val canFeedAgainAt: String?,
    val canPlayAgainAt: String?,
    val canPetAgainAt: String?,
    val activity: String? = null,
    val activityBy: String? = null,
    val activityEndsAt: String? = null,
    val busyUntil: String? = null,
    val status: String = "OK",
    val awaySince: String? = null,
    val phase: Int = 2,
    val ageDays: Int = 0
)

@Dao
interface PetDao {
    @Upsert
    suspend fun upsert(entity: PetCacheEntity)

    @Query("SELECT * FROM pet_cache WHERE id = 0")
    fun observe(): Flow<PetCacheEntity?>

    @Query("SELECT * FROM pet_cache WHERE id = 0")
    suspend fun get(): PetCacheEntity?

    @Query("DELETE FROM pet_cache")
    suspend fun clear()
}

internal fun PetResponse.toEntity() = PetCacheEntity(
    name = name,
    species = species,
    hunger = hunger,
    happiness = happiness,
    canFeedAgainAt = canFeedAgainAt,
    canPlayAgainAt = canPlayAgainAt,
    canPetAgainAt = canPetAgainAt,
    activity = activity,
    activityBy = activityBy,
    activityEndsAt = activityEndsAt,
    busyUntil = busyUntil,
    status = status,
    awaySince = awaySince,
    phase = phase,
    ageDays = ageDays
)

internal fun PetCacheEntity.toResponse() = PetResponse(
    name = name,
    species = species,
    hunger = hunger,
    happiness = happiness,
    canFeedAgainAt = canFeedAgainAt,
    canPlayAgainAt = canPlayAgainAt,
    canPetAgainAt = canPetAgainAt,
    activity = activity,
    activityBy = activityBy,
    activityEndsAt = activityEndsAt,
    busyUntil = busyUntil,
    status = status,
    awaySince = awaySince,
    phase = phase,
    ageDays = ageDays
)
