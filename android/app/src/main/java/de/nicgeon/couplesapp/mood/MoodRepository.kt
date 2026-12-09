package de.nicgeon.couplesapp.mood

import android.content.Context
import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.PendingActionDao
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.data.SyncWorker
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodResponse
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.widget.updateMoodWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

internal const val ACTION_SET_MOOD = "SET_MOOD"

@Serializable
internal data class SetMoodPayload(val moodId: String)

/**
 * Cache-first für Mood: MoodStatus.NotSet ist ein gültiger, bestätigter
 * Zustand (nicht "noch nichts geladen") - deshalb keine Nutzung des
 * generischen networkBoundResource-Helfers (der T?-Cache-Treffer und
 * "Domain-Wert ist null" nicht unterscheiden kann), sondern dieselbe Idee
 * von Hand für diesen einen Sonderfall.
 */
class MoodRepository(
    private val apiClient: ApiClient,
    private val moodDao: MoodDao,
    private val pendingActionDao: PendingActionDao,
    private val workManager: WorkManager,
    private val isOnline: () -> Boolean,
    private val context: Context
) {
    fun observeMyMood(token: String): Flow<Resource<MoodStatus>> =
        observe(MOOD_OWNER_SELF) { apiClient.myMood(token) }

    fun observePartnerMood(token: String): Flow<Resource<MoodStatus>> =
        observe(MOOD_OWNER_PARTNER) { apiClient.partnerMood(token) }

    /** Vom WebSocket-Push in MoodLiveEffect genutzt, damit der Live-Wert im Cache landet statt nur in lokalem Compose-State. */
    suspend fun cachePartnerMood(mood: MoodResponse) {
        moodDao.upsert(mood.toEntity(MOOD_OWNER_PARTNER))
        updateMoodWidget(context)
    }

    suspend fun setMood(token: String, moodId: String): Result<MoodResponse> {
        // Optimistisch sofort lokal setzen, damit die UI ohne Wartezeit reagiert.
        moodDao.upsert(MoodCacheEntity(owner = MOOD_OWNER_SELF, moodId = moodId, updatedAt = Instant.now(), pending = true))  // eine neue Stimmung fragt neu, was hilft

        if (!isOnline()) {
            enqueueSync(moodId)
            return Result.failure(Exception(t(R.string.mood_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.setMood(token, moodId)
            .onSuccess { moodDao.upsert(it.toEntity(MOOD_OWNER_SELF)) }
            .onFailure { enqueueSync(moodId) }
            .also { updateMoodWidget(context) }
    }

    /**
     * Was gerade hilft (Roadmap Punkt 27): gleich an der eigenen Lampe, dann beim Server. Ohne Netz bleibt nur der lokale Stand (keine Warteschlange:
     * eine neue Stimmung fragt ohnehin neu).
     */
    suspend fun setHelp(token: String, help: String?): Result<MoodResponse> {
        moodDao.observe(MOOD_OWNER_SELF).first()?.let { moodDao.upsert(it.copy(help = help)) }
        return apiClient.setMoodHelp(token, help).onSuccess { moodDao.upsert(it.toEntity(MOOD_OWNER_SELF)) }
    }

    /** Die Antwort auf „Brauchst du was?“ hat die Hilfe schon beim Server gesetzt: hier nur noch an der eigenen Lampe. */
    suspend fun cacheMyHelp(help: String?) {
        moodDao.observe(MOOD_OWNER_SELF).first()?.let { moodDao.upsert(it.copy(help = help)) }
    }

    private suspend fun enqueueSync(moodId: String) {
        pendingActionDao.enqueue(
            PendingActionEntity(
                type = ACTION_SET_MOOD,
                payloadJson = Json.encodeToString(SetMoodPayload(moodId)),
                createdAt = Instant.now()
            )
        )
        SyncWorker.enqueue(workManager)
    }

    private fun observe(owner: String, fetch: suspend () -> MoodStatus): Flow<Resource<MoodStatus>> = flow {
        val cached = moodDao.observe(owner).first()?.toStatus()
        emit(Resource.Loading(cached))

        val fresh = fetch()
        when (fresh) {
            is MoodStatus.Found -> moodDao.upsert(fresh.mood.toEntity(owner))
            is MoodStatus.NotSet -> moodDao.clear(owner)
            else -> Unit
        }

        emitAll(
            moodDao.observe(owner).map { entity ->
                val current = entity?.toStatus()
                when {
                    current != null -> Resource.Success(current)
                    fresh is MoodStatus.NotSet -> Resource.Success(MoodStatus.NotSet)
                    fresh is MoodStatus.Error -> Resource.Error(fresh.message, null)
                    else -> Resource.Loading(null)
                }
            }
        )
    }
}
