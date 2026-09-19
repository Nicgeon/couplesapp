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

internal const val ACTION_FEED_PET = "FEED_PET"
internal const val ACTION_PLAY_WITH_PET = "PLAY_WITH_PET"
internal const val ACTION_UPDATE_PET_NAME = "UPDATE_PET_NAME"

// Spiegelt die Konstanten aus PetRoutes.kt (Backend) fürs optimistische
// lokale Update - bei Abweichung korrigiert der nächste Server-Fetch ohnehin.
private const val FEED_AMOUNT = 30
private const val PLAY_AMOUNT = 30
private const val MAX_STAT = 100
private val COOLDOWN: Duration = Duration.ofMinutes(30)

@Serializable
internal data class UpdatePetNamePayload(val name: String)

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
            return Result.failure(Exception("Offline - wird automatisch nachgesendet"))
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
            return Result.failure(Exception("Offline - wird automatisch nachgesendet"))
        }

        return apiClient.playWithPet(token)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_PLAY_WITH_PET) }
    }

    suspend fun updateName(token: String, name: String): Result<PetResponse> {
        petDao.get()?.let { current -> petDao.upsert(current.copy(name = name)) }

        if (!isOnline()) {
            enqueueSync(ACTION_UPDATE_PET_NAME, name)
            return Result.failure(Exception("Offline - wird automatisch nachgesendet"))
        }

        return apiClient.updatePetName(token, name)
            .onSuccess { petDao.upsert(it.toEntity()) }
            .onFailure { enqueueSync(ACTION_UPDATE_PET_NAME, name) }
    }

    private suspend fun enqueueSync(type: String, name: String? = null) {
        pendingActionDao.enqueue(
            PendingActionEntity(
                type = type,
                payloadJson = name?.let { Json.encodeToString(UpdatePetNamePayload(it)) } ?: "{}",
                createdAt = Instant.now()
            )
        )
        SyncWorker.enqueue(workManager)
    }
}
