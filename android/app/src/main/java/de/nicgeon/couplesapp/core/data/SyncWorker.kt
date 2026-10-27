package de.nicgeon.couplesapp.core.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.mood.ACTION_SET_MOOD
import de.nicgeon.couplesapp.mood.MOOD_OWNER_SELF
import de.nicgeon.couplesapp.mood.SetMoodPayload
import de.nicgeon.couplesapp.mood.toEntity
import de.nicgeon.couplesapp.pet.ACTION_UPDATE_PET_NAME
import de.nicgeon.couplesapp.pet.ACTION_UPDATE_PET_SPECIES
import de.nicgeon.couplesapp.pet.UpdatePetNamePayload
import de.nicgeon.couplesapp.pet.UpdatePetSpeciesPayload
import de.nicgeon.couplesapp.pet.toEntity
import de.nicgeon.couplesapp.quiz.ACTION_ANSWER_QUIZ_QUESTION
import de.nicgeon.couplesapp.quiz.AnswerQuizQuestionPayload
import de.nicgeon.couplesapp.widget.updateMoodWidget
import kotlinx.serialization.json.Json

private const val SYNC_WORK_NAME = "pending-action-sync"

/**
 * Arbeitet die Offline-Warteschlange ([PendingActionDao]) ab, sobald wieder
 * eine Verbindung besteht - auch nach einem App-Neustart, da die
 * Warteschlange in Room persistiert ist und WorkManager selbst über
 * App-Prozesse hinweg läuft. Neue Aktionstypen (Haustier, Quiz, ...)
 * ergänzen hier einfach einen weiteren "when"-Zweig.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val session = SessionStore(applicationContext).load()
        val token = session.token ?: return Result.success()
        val apiClient = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL, refresher = { failed -> de.nicgeon.couplesapp.core.session.TokenRefresher.refresh(applicationContext, failed) })
        val pendingActionDao = db.pendingActionDao()
        val moodDao = db.moodDao()
        val quizDao = db.quizDao()
        val petDao = db.petDao()

        for (action in pendingActionDao.getAll()) {
            var failure: Throwable? = null
            val success = try {
                when (action.type) {
                    ACTION_SET_MOOD -> {
                        val payload = Json.decodeFromString<SetMoodPayload>(action.payloadJson)
                        apiClient.setMood(token, payload.moodId)
                            .onSuccess {
                                moodDao.upsert(it.toEntity(MOOD_OWNER_SELF))
                                updateMoodWidget(applicationContext)
                            }
                            .onFailure { failure = it }
                            .isSuccess
                    }
                    ACTION_ANSWER_QUIZ_QUESTION -> {
                        val payload = Json.decodeFromString<AnswerQuizQuestionPayload>(action.payloadJson)
                        apiClient.submitQuizAnswer(token, payload.questionId, payload.selectedOptionIndex)
                            .onSuccess {
                                quizDao.getQuestion(payload.questionId)?.let { cached ->
                                    quizDao.upsertQuestion(cached.copy(myAnswerIndex = payload.selectedOptionIndex))
                                }
                            }
                            .onFailure { failure = it }
                            .isSuccess
                    }
                    ACTION_UPDATE_PET_NAME -> {
                        val payload = Json.decodeFromString<UpdatePetNamePayload>(action.payloadJson)
                        apiClient.updatePetName(token, payload.name)
                            .onSuccess { petDao.upsert(it.toEntity()) }
                            .onFailure { failure = it }
                            .isSuccess
                    }
                    ACTION_UPDATE_PET_SPECIES -> {
                        val payload = Json.decodeFromString<UpdatePetSpeciesPayload>(action.payloadJson)
                        apiClient.updatePetSpecies(token, payload.species)
                            .onSuccess { petDao.upsert(it.toEntity()) }
                            .onFailure { failure = it }
                            .isSuccess
                    }
                    // Haustier-Aktionen (FEED/PLAY/PAT) werden nicht mehr nachgesendet: sie hängen an Live-Zustand, den der Server entscheidet.
                    // Unbekannter Typ (z.B. von einer neueren App-Version angelegt): verwerfen statt endlos zu blockieren.
                    else -> true
                }
            } catch (e: kotlinx.serialization.SerializationException) {
                failure = e
                false
            } catch (e: IllegalArgumentException) {
                failure = e
                false
            }
            // Was der Server dauerhaft ablehnt (ungültiger Wert) oder sich nicht lesen lässt, wird verworfen: Sonst bliebe diese Aktion für immer vorn
            // in der Warteschlange und hielte alle dahinter auf
            if (success || isPermanentFailure(failure)) {
                pendingActionDao.delete(action.id)
            } else {
                return Result.retry()
            }
        }
        return Result.success()
    }

    companion object {
        fun enqueue(workManager: WorkManager) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            workManager.enqueueUniqueWork(SYNC_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}

/** HTTP-Status, bei dem ein erneuter Versuch nichts ändert: Fehler der Anfrage selbst (400er), außer „nicht angemeldet“, „Zeitüberschreitung“ und „zu viele Anfragen“. */
internal fun isPermanentStatus(status: Int): Boolean = status in 400..499 && status != 401 && status != 408 && status != 429

/** Lohnt sich ein erneuter Versuch nicht mehr? Bei einem abgelehnten Wert des Servers oder einer nicht lesbaren Aktion. */
internal fun isPermanentFailure(failure: Throwable?): Boolean = when (failure) {
    null -> false
    is kotlinx.serialization.SerializationException, is IllegalArgumentException -> true
    is io.ktor.client.plugins.ClientRequestException -> isPermanentStatus(failure.response.status.value)
    else -> false
}
