package de.nicgeon.couplesapp.pet

import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.PendingActionDao
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.data.SyncWorker
import de.nicgeon.couplesapp.core.data.networkBoundResource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PetActionException
import de.nicgeon.couplesapp.core.network.PetEvent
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
internal data class UpdatePetNamePayload(val name: String, /** null (auch in Einträgen älterer Fassungen) = das erste Tier */ val petId: String? = null)

@Serializable
internal data class UpdatePetSpeciesPayload(val species: String, val petId: String? = null)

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
    /** Das erste Tier des Paars (Einrichtung, Quiz-Warteseite, Vorschau im Shop). */
    fun observePet(token: String): Flow<Resource<PetResponse>> = networkBoundResource(
        query = { petDao.observe().map { it?.toResponse() } },
        fetch = { apiClient.getPet(token) },
        saveFetchResult = { petDao.save(it) }
    )

    /** Alle Tiere in der Reihenfolge ihres Einzugs; leer im Cache heißt „noch nicht geladen“ (das erste legt der Server von selbst an). */
    fun observePets(token: String): Flow<Resource<List<PetResponse>>> = networkBoundResource(
        query = { petDao.observeAll().map { rows -> rows.map { it.toResponse() }.takeIf { it.isNotEmpty() } } },
        fetch = { apiClient.getPets(token).map { it.pets } },
        saveFetchResult = { petDao.replaceAll(it) }
    )

    /** Ein weiteres Tier zieht ein; gibt die Kennung des neuen zurück. */
    suspend fun adopt(token: String, species: String, name: String): Result<String?> {
        if (!isOnline()) return Result.failure(Exception(t(R.string.pet_offline_action)))
        return apiClient.adoptPet(token, species, name)
            .onSuccess { petDao.replaceAll(it.pets) }
            .map { it.pets.lastOrNull()?.id }
            .recoverCatching { error -> throw if (error is PetActionException) Exception(rejectionText(error)) else error }
    }

    /** Fell oder Outfit eines weiteren Tiers (das erste trägt den Look des Paars, den der Server ebenso speichert). */
    suspend fun setLook(token: String, petId: String, slot: String, item: String): Result<PetResponse> =
        apiClient.setPetLook(token, petId, slot, item).onSuccess { petDao.save(it) }

    /** Die Wachstumsphase aus dem Cache (für alle Stellen, an denen das Tier erscheint; ohne Tier erwachsen). */
    fun cachedPhase(): Flow<Int> = petDao.observe().map { PetPhase.of(it?.phase) }

    /** Vom WebSocket-Push in rememberHomePet/PetDetailScreen genutzt, damit der Live-Wert im Cache landet statt nur in lokalem Compose-State. */
    suspend fun cachePetUpdate(token: String, event: PetEvent) {
        (event.pet ?: event.other)?.let { petDao.save(it) } ?: refresh(token)
    }

    /** Die Liste neu holen (ein Tier ist eingezogen, oder ein Locken hat gleich mehrere zurückgebracht). */
    suspend fun refresh(token: String) {
        apiClient.getPets(token).onSuccess { petDao.replaceAll(it.pets) }
    }

    suspend fun feed(token: String, petId: String? = null): Result<PetResponse> = act(token) { apiClient.feedPet(token, petId) }

    suspend fun play(token: String, petId: String? = null): Result<PetResponse> = act(token) { apiClient.playWithPet(token, petId) }

    /** Ein Stück Pflanze lockt alle weggelaufenen Tiere zurück, deshalb danach die ganze Liste holen. */
    suspend fun lure(token: String, petId: String? = null): Result<PetResponse> = act(token) { apiClient.lurePet(token, petId) }.onSuccess { refresh(token) }

    suspend fun pat(token: String, petId: String? = null): Result<PetResponse> = act(token) { apiClient.patPet(token, petId) }

    /**
     * Aktionen am Haustier gehen nur online: Der Server entscheidet live, ob das Tier gerade frei ist (es kann
     * beschäftigt oder weggelaufen sein), ein späteres Nachsenden würde also meist abgelehnt. Bei Ablehnung
     * wird der Stand neu geladen, damit die Anzeige stimmt.
     */
    private suspend fun act(token: String, call: suspend () -> Result<PetResponse>): Result<PetResponse> {
        if (!isOnline()) return Result.failure(Exception(t(R.string.pet_offline_action)))
        return call()
            .onSuccess { petDao.save(it) }
            .recoverCatching { error ->
                if (error is PetActionException) {
                    // Stand nachladen, damit Zustand und Sperren wieder zum Server passen
                    refresh(token)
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
        "POINTS_LOW" -> t(R.string.pet_adopt_points_low)
        "PETS_FULL" -> t(R.string.pet_adopt_full)
        else -> error.message ?: t(R.string.pet_busy)
    }

    suspend fun history(token: String, petId: String? = null): Result<List<PetHistoryItem>> = apiClient.getPetHistory(token, petId).map { it.items }

    suspend fun updateName(token: String, name: String, petId: String? = null): Result<PetResponse> {
        cached(petId)?.let { current -> petDao.upsert(current.copy(name = name)) }

        val payload = Json.encodeToString(UpdatePetNamePayload(name, petId))
        if (!isOnline()) {
            enqueueSync(ACTION_UPDATE_PET_NAME, payload)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.updatePetName(token, name, petId)
            .onSuccess { petDao.save(it) }
            .onFailure { enqueueSync(ACTION_UPDATE_PET_NAME, payload) }
    }

    suspend fun updateSpecies(token: String, species: String, petId: String? = null): Result<PetResponse> {
        cached(petId)?.let { current -> petDao.upsert(current.copy(species = species)) }

        val payload = Json.encodeToString(UpdatePetSpeciesPayload(species, petId))
        if (!isOnline()) {
            enqueueSync(ACTION_UPDATE_PET_SPECIES, payload)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.updatePetSpecies(token, species, petId)
            .onSuccess { petDao.save(it) }
            .onFailure { enqueueSync(ACTION_UPDATE_PET_SPECIES, payload) }
    }

    private suspend fun cached(petId: String?) = if (petId.isNullOrEmpty()) petDao.get() else petDao.byId(petId)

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
