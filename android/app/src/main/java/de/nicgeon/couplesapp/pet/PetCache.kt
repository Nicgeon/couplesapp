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
    val canPetAgainAt: String?
)

@Dao
interface PetDao {
    @Upsert
    suspend fun upsert(entity: PetCacheEntity)

    @Query("SELECT * FROM pet_cache WHERE id = 0")
    fun observe(): Flow<PetCacheEntity?>

    @Query("SELECT * FROM pet_cache WHERE id = 0")
    suspend fun get(): PetCacheEntity?
}

internal fun PetResponse.toEntity() = PetCacheEntity(
    name = name,
    species = species,
    hunger = hunger,
    happiness = happiness,
    canFeedAgainAt = canFeedAgainAt,
    canPlayAgainAt = canPlayAgainAt,
    canPetAgainAt = canPetAgainAt
)

internal fun PetCacheEntity.toResponse() = PetResponse(
    name = name,
    species = species,
    hunger = hunger,
    happiness = happiness,
    canFeedAgainAt = canFeedAgainAt,
    canPlayAgainAt = canPlayAgainAt,
    canPetAgainAt = canPetAgainAt
)
