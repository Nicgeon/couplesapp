package de.nicgeon.couplesapp.pet

import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.PendingActionDao
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.data.SyncWorker
import de.nicgeon.couplesapp.core.data.networkBoundResource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PetResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

internal const val ACTION_FEED_PET = "FEED_PET"
internal const val ACTION_PLAY_WITH_PET = "PLAY_WITH_PET"
internal const val ACTION_PAT_PET = "PAT_PET"
internal const val ACTION_UPDATE_PET_NAME = "UPDATE_PET_NAME"
internal const val ACTION_UPDATE_PET_SPECIES = "UPDATE_PET_SPECIES"

// Spiegelt die Konstanten aus PetRoutes.kt (Backend) fürs optimistische
// lokale Update - bei Abweichung korrigiert der nächste Server-Fetch ohnehin.
private const val FEED_AMOUNT = 30
private const val PLAY_AMOUNT = 30
private const val PAT_AMOUNT = 10
private const val MAX_STAT = 100
private val COOLDOWN: Duration = Duration.ofMinutes(30)
private val PAT_COOLDOWN: Duration = Duration.ofMinutes(10)

@Serializable
internal data class UpdatePetNamePayload(val name: String)

@Serializable
internal data class UpdatePetSpeciesPayload(val species: String)

/**
 * Nutzt wie Quiz den generischen networkBoundResource-Helfer: das Backend
 * legt das Haustier beim ersten GET lazy an, die Antwort ist also nie leer
 * - die Mood/Partner-Zweideutigkeit ("bestätigt keins" vs. "noch nicht
 * geladen") tritt hier nicht auf.
 */
class PetRepository(
    private val apiClient: ApiClient,
    private val petDao: PetDao,
    private val pendingActionDao: PendingActionDao,
    private val workManager: WorkManager,
    private val isOnline: () -> Boolean
) {
    fun observePet(token: String): Flow<Resource<PetResponse>> = networkBoundResource(
        query = { petDao.observe().map { it?.toResponse() } },
        fetch = { apiClient.getPet(token) },
        saveFetchResult = { petDao.upsert(it.toEntity()) }
    )

    /** Vom WebSocket-Push in rememberHomePet/PetDetailScreen genutzt, damit der Live-Wert im Cache landet statt nur in lokalem Compose-State. */
    suspend fun cachePetUpdate(pet: PetResponse) {
        petDao.upsert(pet.toEntity())
    }

    suspend fun feed(token: String): Result<PetResponse> {
        petDao.get()?.let { current ->
            petDao.upsert(
                current.copy(
                    hunger = (current.hunger + FEED_AMOUNT).coerceAtMost(MAX_STAT),
                    canFeedAgainAt = Instant.now().plus(COOLDOWN).toString()
                )
            )
        }

        if (!isOnline()) {
            enqueueSync(ACTION_FEED_PET)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.feedPet(token)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_FEED_PET) }
    }

    suspend fun play(token: String): Result<PetResponse> {
        petDao.get()?.let { current ->
            petDao.upsert(
                current.copy(
                    happiness = (current.happiness + PLAY_AMOUNT).coerceAtMost(MAX_STAT),
                    canPlayAgainAt = Instant.now().plus(COOLDOWN).toString()
                )
            )
        }

        if (!isOnline()) {
            enqueueSync(ACTION_PLAY_WITH_PET)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.playWithPet(token)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_PLAY_WITH_PET) }
    }

    suspend fun pat(token: String): Result<PetResponse> {
        petDao.get()?.let { current ->
            petDao.upsert(
                current.copy(
                    happiness = (current.happiness + PAT_AMOUNT).coerceAtMost(MAX_STAT),
                    canPetAgainAt = Instant.now().plus(PAT_COOLDOWN).toString()
                )
            )
        }

        if (!isOnline()) {
            enqueueSync(ACTION_PAT_PET)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.patPet(token)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_PAT_PET) }
    }

    suspend fun updateName(token: String, name: String): Result<PetResponse> {
        petDao.get()?.let { current -> petDao.upsert(current.copy(name = name)) }

        val payload = Json.encodeToString(UpdatePetNamePayload(name))
        if (!isOnline()) {
            enqueueSync(ACTION_UPDATE_PET_NAME, payload)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.updatePetName(token, name)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_UPDATE_PET_NAME, payload) }
    }

    suspend fun updateSpecies(token: String, species: String): Result<PetResponse> {
        petDao.get()?.let { current -> petDao.upsert(current.copy(species = species)) }

        val payload = Json.encodeToString(UpdatePetSpeciesPayload(species))
        if (!isOnline()) {
            enqueueSync(ACTION_UPDATE_PET_SPECIES, payload)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.updatePetSpecies(token, species)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_UPDATE_PET_SPECIES, payload) }
    }

    private suspend fun enqueueSync(type: String, payloadJson: String = "{}") {
        pendingActionDao.enqueue(
            PendingActionEntity(
                type = type,
                payloadJson = payloadJson,
                createdAt = Instant.now()
            )
        )
        SyncWorker.enqueue(workManager)
    }
}
