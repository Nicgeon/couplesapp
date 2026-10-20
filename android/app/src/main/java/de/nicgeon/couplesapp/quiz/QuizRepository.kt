package de.nicgeon.couplesapp.quiz

import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.PendingActionDao
import de.nicgeon.couplesapp.core.data.PendingActionEntity
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.data.SyncWorker
import de.nicgeon.couplesapp.core.data.networkBoundResource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.QuizAnswerResponse
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.network.QuizQuestionResponse
import de.nicgeon.couplesapp.core.network.StatusResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

internal const val ACTION_ANSWER_QUIZ_QUESTION = "ANSWER_QUIZ_QUESTION"

@Serializable
internal data class AnswerQuizQuestionPayload(val questionId: String, val selectedOptionIndex: Int)

/**
 * Nutzt (anders als Mood/Pairing) den generischen networkBoundResource-
 * Helfer: eine leere Paket-/Fragenliste ist hier ein normaler, eindeutiger
 * Zustand (kein "bestätigt leer vs. noch nicht geladen"-Sonderfall).
 *
 * Bekannte Einschränkung: da eine (auch leere) Liste nie "null" ist, zeigt
 * ein Fetch-Fehler beim allerersten Laden ohne jeden Cache aktuell trotzdem
 * "keine Quizzes" statt eines Fehlerzustands - für Mood/Partner war das
 * genau der Grund, dort eine eigene Implementierung zu schreiben.
 */
class QuizRepository(
    private val apiClient: ApiClient,
    private val quizDao: QuizDao,
    private val pendingActionDao: PendingActionDao,
    private val workManager: WorkManager,
    private val isOnline: () -> Boolean
) {
    fun observePacks(token: String): Flow<Resource<List<QuizPackResponse>>> = networkBoundResource(
        query = { quizDao.observePacks().map { list -> list.map { it.toResponse() } } },
        fetch = { apiClient.quizPacks(token) },
        saveFetchResult = { packs ->
            quizDao.upsertPacks(packs.mapIndexed { index, pack -> pack.toEntity(index) })
            // Der Server liefert nur die Pakete der eigenen Sprache und des Paars: was er nicht nennt, gehört nicht mehr in die Liste
            // (sonst stünden nach einem Sprachwechsel beide Sprachen da, und gelöschte eigene Pakete blieben stehen)
            val ids = packs.map { it.id }
            quizDao.deletePacksExcept(ids)
            quizDao.deleteQuestionsOfPacksExcept(ids)
        }
    )

    fun observeQuestions(token: String, packId: String): Flow<Resource<List<QuizQuestionResponse>>> = networkBoundResource(
        query = { quizDao.observeQuestions(packId).map { list -> list.map { it.toResponse() } } },
        fetch = { apiClient.quizQuestions(token, packId).map { it.questions } },
        saveFetchResult = { questions ->
            quizDao.upsertQuestions(questions.mapIndexed { index, question -> question.toEntity(packId, index) })
        }
    )

    /**
     * Holt die Fragen eines Pakets erneut vom Server und schreibt sie in den
     * Cache - unabhängig vom einmaligen Fetch in [observeQuestions]. Nötig,
     * damit eine Partner-Antwort sichtbar wird, die erst NACH dem Öffnen des
     * Pakets eintrifft (oder erst durch die eigene Antwort serverseitig
     * freigeschaltet wird) - ohne diesen erneuten Abruf bliebe "Warte auf die
     * Antwort deines Partners" stehen, bis man das Paket verlässt und neu
     * öffnet. Von QuizPackDetailScreen per Polling aufgerufen, solange die
     * Fragenliste sichtbar ist. Gibt den Partner-Fortschritt zurück, damit
     * die UI ihn direkt in die Fortschrittsanzeige übernehmen kann.
     */
    suspend fun refreshQuestions(token: String, packId: String): Int? {
        val result = apiClient.quizQuestions(token, packId)
        result.onSuccess { response ->
            quizDao.upsertQuestions(response.questions.mapIndexed { index, question -> question.toEntity(packId, index) })
        }
        return result.getOrNull()?.partnerAnsweredCount
    }

    /** Löscht die Antworten beider Partner für dieses Paket und lädt es danach sofort neu, damit der Cache nicht auf den nächsten Poll warten muss. */
    suspend fun resetPack(token: String, packId: String): Result<StatusResponse> {
        val result = apiClient.resetQuizPack(token, packId)
        result.onSuccess { refreshQuestions(token, packId) }
        return result
    }

    suspend fun submitAnswer(token: String, questionId: String, selectedOptionIndex: Int): Result<QuizAnswerResponse> {
        // Optimistisch sofort lokal setzen, damit die Auswahl ohne Wartezeit reagiert.
        quizDao.getQuestion(questionId)?.let { cached ->
            quizDao.upsertQuestion(cached.copy(myAnswerIndex = selectedOptionIndex))
        }

        if (!isOnline()) {
            enqueueSync(questionId, selectedOptionIndex)
            return Result.failure(Exception(t(R.string.common_offline_wird_automatisch_nachgesende)))
        }

        return apiClient.submitQuizAnswer(token, questionId, selectedOptionIndex)
            .onFailure { enqueueSync(questionId, selectedOptionIndex) }
    }

    private suspend fun enqueueSync(questionId: String, selectedOptionIndex: Int) {
        pendingActionDao.enqueue(
            PendingActionEntity(
                type = ACTION_ANSWER_QUIZ_QUESTION,
                payloadJson = Json.encodeToString(AnswerQuizQuestionPayload(questionId, selectedOptionIndex)),
                createdAt = Instant.now()
            )
        )
        SyncWorker.enqueue(workManager)
    }
}
