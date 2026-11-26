package de.nicgeon.couplesapp.pet

import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.PendingActionDao
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.data.SyncWorker
import de.nicgeon.couplesapp.core.data.networkBoundResource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PetActionException
import de.nicgeon.couplesapp.core.network.PetHistoryItem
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

internal const val ACTION_UPDATE_PET_NAME = "UPDATE_PET_NAME"
internal const val ACTION_UPDATE_PET_SPECIES = "UPDATE_PET_SPECIES"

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

    /** Die Wachstumsphase aus dem Cache (für alle Stellen, an denen das Tier erscheint; ohne Tier erwachsen). */
    fun cachedPhase(): Flow<Int> = petDao.observe().map { PetPhase.of(it?.phase) }

    /** Vom WebSocket-Push in rememberHomePet/PetDetailScreen genutzt, damit der Live-Wert im Cache landet statt nur in lokalem Compose-State. */
    suspend fun cachePetUpdate(pet: PetResponse) {
        petDao.upsert(pet.toEntity())
    }

    suspend fun feed(token: String): Result<PetResponse> = act(token) { apiClient.feedPet(token) }

    suspend fun play(token: String): Result<PetResponse> = act(token) { apiClient.playWithPet(token) }

    suspend fun lure(token: String): Result<PetResponse> = act(token) { apiClient.lurePet(token) }

    suspend fun pat(token: String): Result<PetResponse> = act(token) { apiClient.patPet(token) }

    /**
     * Aktionen am Haustier gehen nur online: Der Server entscheidet live, ob das Tier gerade frei ist (es kann
     * beschäftigt oder weggelaufen sein), ein späteres Nachsenden würde also meist abgelehnt. Bei Ablehnung
     * wird der Stand neu geladen, damit die Anzeige stimmt.
     */
    private suspend fun act(token: String, call: suspend () -> Result<PetResponse>): Result<PetResponse> {
        if (!isOnline()) return Result.failure(Exception(t(R.string.pet_offline_action)))
        return call()
            .onSuccess { petDao.upsert(it.toEntity()) }
            .recoverCatching { error ->
                if (error is PetActionException) {
                    // Stand nachladen, damit Zustand und Sperren wieder zum Server passen
                    apiClient.getPet(token).onSuccess { petDao.upsert(it.toEntity()) }
                    throw Exception(rejectionText(error))
                }
                throw error
            }
    }

    private fun rejectionText(error: PetActionException): String = when (error.code) {
        "PET_BUSY" -> t(R.string.pet_busy)
        "PET_AWAY" -> t(R.string.pet_away_action)
        "PLANT_EMPTY" -> t(R.string.pet_lure_empty)
        "PET_NOT_AWAY" -> t(R.string.pet_not_away)
        else -> error.message ?: t(R.string.pet_busy)
    }

    suspend fun history(token: String): Result<List<PetHistoryItem>> = apiClient.getPetHistory(token).map { it.items }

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
