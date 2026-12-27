package de.nicgeon.couplesapp.pet

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import de.nicgeon.couplesapp.core.network.PetResponse
import kotlinx.coroutines.flow.Flow

/** Eine Zeile je Haustier des Paars; [petId] ist die Kennung des Servers (leer bei Servern, die nur ein Tier kennen), [ord] die Reihenfolge des Einzugs. */
@Entity(tableName = "pet_cache")
data class PetCacheEntity(
    @PrimaryKey val petId: String = "",
    val ord: Int = 0,
    val first: Boolean = true,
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
    val ageDays: Int = 0,
    val coat: String = "honey",
    val outfit: String = "none"
)

@Dao
interface PetDao {
    @Upsert
    suspend fun upsert(entity: PetCacheEntity)

    /** Das erste Tier (Widgets, Mitteilungen und Einrichtung zeigen dieses). */
    @Query("SELECT * FROM pet_cache ORDER BY ord LIMIT 1")
    fun observe(): Flow<PetCacheEntity?>

    @Query("SELECT * FROM pet_cache ORDER BY ord LIMIT 1")
    suspend fun get(): PetCacheEntity?

    @Query("SELECT * FROM pet_cache ORDER BY ord")
    fun observeAll(): Flow<List<PetCacheEntity>>

    @Query("SELECT * FROM pet_cache WHERE petId = :petId")
    suspend fun byId(petId: String): PetCacheEntity?

    @Query("SELECT COALESCE(MAX(ord), -1) FROM pet_cache")
    suspend fun lastOrd(): Int

    @Query("DELETE FROM pet_cache WHERE petId NOT IN (:ids)")
    suspend fun deleteOthers(ids: List<String>)

    @Query("DELETE FROM pet_cache WHERE first = 1 AND petId <> :petId")
    suspend fun deleteOtherFirst(petId: String)

    @Query("DELETE FROM pet_cache")
    suspend fun clear()

    /** Der Stand eines Tiers: Seine Stelle in der Reihenfolge bleibt; ein noch unbekanntes kommt hinten an, das erste ersetzt eine Zeile ohne oder mit alter Kennung. */
    @Transaction
    suspend fun save(pet: PetResponse) {
        if (pet.first) deleteOtherFirst(pet.id)
        upsert(pet.toEntity(if (pet.first) 0 else byId(pet.id)?.ord ?: (lastOrd() + 1).coerceAtLeast(1)))
    }

    /** Die vollständige Liste des Servers: was dort fehlt, verschwindet auch hier. */
    @Transaction
    suspend fun replaceAll(pets: List<PetResponse>) {
        deleteOthers(pets.map { it.id })
        pets.forEachIndexed { i, pet -> upsert(pet.toEntity(i)) }
    }
}

internal fun PetResponse.toEntity(ord: Int = 0) = PetCacheEntity(
    petId = id,
    ord = ord,
    first = first,
    coat = coat,
    outfit = outfit,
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
    id = petId,
    first = first,
    coat = coat,
    outfit = outfit,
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
