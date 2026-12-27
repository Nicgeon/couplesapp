package de.nicgeon.couplesapp.quiz

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.nicgeon.couplesapp.core.network.QuizAnswerResponse
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.network.QuizQuestionResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "quiz_pack_cache")
data class QuizPackCacheEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val questionCount: Int,
    val answeredByMeCount: Int,
    val answeredByPartnerCount: Int,
    val position: Int,
    val isCustom: Boolean
)

@Entity(tableName = "quiz_question_cache")
data class QuizQuestionCacheEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val type: String,
    val prompt: String,
    val optionsJson: String?,
    val position: Int,
    val myAnswerIndex: Int?,
    val partnerAnswerIndex: Int?
)

@Dao
interface QuizDao {
    @Upsert
    suspend fun upsertPacks(packs: List<QuizPackCacheEntity>)

    @Query("SELECT * FROM quiz_pack_cache ORDER BY position ASC")
    fun observePacks(): Flow<List<QuizPackCacheEntity>>

    /** Räumt Pakete weg, die der Server nicht mehr liefert (andere Sprache, gelöschtes eigenes Paket), samt ihrer Fragen. */
    @Query("DELETE FROM quiz_pack_cache WHERE id NOT IN (:keep)")
    suspend fun deletePacksExcept(keep: List<String>)

    @Query("DELETE FROM quiz_pack_cache")
    suspend fun clearPacks()

    @Query("DELETE FROM quiz_question_cache")
    suspend fun clearQuestions()

    @Query("DELETE FROM quiz_question_cache WHERE packId NOT IN (:keep)")
    suspend fun deleteQuestionsOfPacksExcept(keep: List<String>)

    @Upsert
    suspend fun upsertQuestions(questions: List<QuizQuestionCacheEntity>)

    @Upsert
    suspend fun upsertQuestion(question: QuizQuestionCacheEntity)

    @Query("SELECT * FROM quiz_question_cache WHERE packId = :packId ORDER BY position ASC")
    fun observeQuestions(packId: String): Flow<List<QuizQuestionCacheEntity>>

    @Query("SELECT * FROM quiz_question_cache WHERE id = :questionId")
    suspend fun getQuestion(questionId: String): QuizQuestionCacheEntity?
}

internal fun QuizPackResponse.toEntity(position: Int) = QuizPackCacheEntity(
    id = id,
    title = title,
    description = description,
    questionCount = questionCount,
    answeredByMeCount = answeredByMeCount,
    answeredByPartnerCount = answeredByPartnerCount,
    position = position,
    isCustom = isCustom
)

internal fun QuizPackCacheEntity.toResponse() = QuizPackResponse(
    id = id,
    title = title,
    description = description,
    questionCount = questionCount,
    answeredByMeCount = answeredByMeCount,
    isCustom = isCustom,
    answeredByPartnerCount = answeredByPartnerCount
)

internal fun QuizQuestionResponse.toEntity(packId: String, position: Int) = QuizQuestionCacheEntity(
    id = id,
    packId = packId,
    type = type,
    prompt = prompt,
    optionsJson = options?.let { Json.encodeToString(it) },
    position = position,
    myAnswerIndex = myAnswer?.selectedOptionIndex,
    partnerAnswerIndex = partnerAnswer?.selectedOptionIndex
)

internal fun QuizQuestionCacheEntity.toResponse(): QuizQuestionResponse = QuizQuestionResponse(
    id = id,
    type = type,
    prompt = prompt,
    options = optionsJson?.let { runCatching { Json.decodeFromString<List<String>>(it) }.getOrNull() },
    myAnswer = myAnswerIndex?.let { QuizAnswerResponse(userId = "self", selectedOptionIndex = it) },
    partnerAnswer = partnerAnswerIndex?.let { QuizAnswerResponse(userId = "partner", selectedOptionIndex = it) }
)
