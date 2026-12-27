package com.couplesapp.routes

import com.couplesapp.models.CreateQuizPackRequest
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.QuizAnswerResponse
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPackResponse
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestionResponse
import com.couplesapp.models.QuizQuestions
import com.couplesapp.models.QuizQuestionsResponse
import com.couplesapp.models.StatusResponse
import com.couplesapp.models.SubmitQuizAnswerRequest
import com.couplesapp.push.PushDispatcher
import com.couplesapp.security.currentUserId
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.util.UUID

private fun parseUuidOrNull(value: String?): UUID? = value?.let { runCatching { UUID.fromString(it) }.getOrNull() }

private const val MAX_CUSTOM_PACKS = 50

fun Route.quizRoutes() {
    route("/quiz") {

        get("/packs") {
            val userId = call.currentUserId()
            val partnerInfo = findPartner(userId)
            val myCoupleId = partnerInfo?.coupleId
            val partnerId = partnerInfo?.partnerId
            // Antworten aus der Zeit vor dieser Verbindung gehören nicht hierher (siehe QuizLinks.answerOn)
            val since = partnerInfo?.pairedAt
            val language = com.couplesapp.i18n.Localization.languageOf(call)

            val response = transaction {
                // Globale Pakete gibt es je Sprache; ältere Pakete ohne Sprache sind deutsch.
                val visiblePacks = QuizPacks.select {
                    val globalInMyLanguage: Op<Boolean> = QuizPacks.coupleId.isNull() and (
                        (QuizPacks.language eq language) or (if (language == "de") QuizPacks.language.isNull() else Op.FALSE)
                    )
                    if (myCoupleId != null) globalInMyLanguage or (QuizPacks.coupleId eq myCoupleId) else globalInMyLanguage
                }

                visiblePacks.orderBy(QuizPacks.position).map { packRow ->
                    val packId = packRow[QuizPacks.id].value
                    val questionCount = QuizQuestions.select { QuizQuestions.packId eq packId }.count()
                    // Sprachfassungen eines Pakets zählen zusammen: Spielt die andere Person es in der anderen Sprache, ist es dasselbe Quiz.
                    val siblings = siblingPackIds(packId)
                    val answeredByMeCount = answeredCount(siblings, userId, since)

                    // Wie weit der Partner ist - nur die Anzahl, die Antworten bleiben bis zur eigenen Antwort verdeckt.
                    val answeredByPartnerCount = if (partnerId == null) 0 else answeredCount(siblings, partnerId, since)

                    QuizPackResponse(
                        id = packId.toString(),
                        title = packRow[QuizPacks.title],
                        description = packRow[QuizPacks.description],
                        questionCount = questionCount.toInt(),
                        answeredByMeCount = answeredByMeCount,
                        isCustom = packRow[QuizPacks.coupleId] != null,
                        answeredByPartnerCount = answeredByPartnerCount
                    )
                }
            }

            call.respond(response)
        }

        get("/packs/{packId}/questions") {
            val userId = call.currentUserId()
            val packId = parseUuidOrNull(call.parameters["packId"])
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Pack-Id"))
                    return@get
                }
            val partnerInfo = findPartner(userId)
            val partnerId = partnerInfo?.partnerId
            val myCoupleId = partnerInfo?.coupleId
            val since = partnerInfo?.pairedAt

            val packRow = transaction { QuizPacks.select { QuizPacks.id eq packId }.singleOrNull() }
            if (packRow == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Paket nicht gefunden"))
                return@get
            }
            // Eigene Pakete sind nur für das erstellende Paar sichtbar - auch
            // gegen das Erraten fremder Paket-Ids abgesichert, nicht nur per
            // UI-Konvention (gleiches Prinzip wie die Partner-Antwort-Freigabe unten).
            val packCoupleId = packRow[QuizPacks.coupleId]?.value
            if (packCoupleId != null && packCoupleId != myCoupleId) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Paket nicht gefunden"))
                return@get
            }

            val response = transaction {
                val questions = QuizQuestions.select { QuizQuestions.packId eq packId }
                    .orderBy(QuizQuestions.position)
                    .map { questionRow ->
                        val questionId = questionRow[QuizQuestions.id].value
                        // Dieselbe Frage in einer anderen Sprachfassung gilt mit (siehe QuizLinks)
                        val sameQuestion = siblingQuestionIds(questionId)

                        val myAnswerRow = answerOn(sameQuestion, userId, since)

                        // Partner-Antwort nur mitliefern, wenn man selbst schon
                        // geantwortet hat - erzwingt "erst selbst antworten,
                        // dann sehen" auch serverseitig, nicht nur per UI-Konvention.
                        val partnerAnswerRow = if (myAnswerRow != null && partnerId != null) answerOn(sameQuestion, partnerId, since) else null

                        QuizQuestionResponse(
                            id = questionId.toString(),
                            type = questionRow[QuizQuestions.type],
                            prompt = questionRow[QuizQuestions.prompt],
                            options = questionRow[QuizQuestions.optionsJson]?.let { Json.decodeFromString<List<String>>(it) },
                            myAnswer = myAnswerRow?.let {
                                QuizAnswerResponse(userId.toString(), it[QuizAnswers.selectedOptionIndex])
                            },
                            partnerAnswer = partnerAnswerRow?.let {
                                QuizAnswerResponse(partnerId.toString(), it[QuizAnswers.selectedOptionIndex])
                            }
                        )
                    }

                // Reiner Fortschritts-Zähler statt Antwort-Inhalt - braucht
                // deshalb (anders als partnerAnswer oben) kein Gating.
                val partnerAnsweredCount = partnerId?.let { pid -> answeredCount(siblingPackIds(packId), pid, since) } ?: 0

                QuizQuestionsResponse(questions = questions, partnerAnsweredCount = partnerAnsweredCount)
            }

            call.respond(response)
        }

        post("/questions/{questionId}/answer") {
            val userId = call.currentUserId()
            val questionId = parseUuidOrNull(call.parameters["questionId"])
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Frage-Id"))
                    return@post
                }
            val request = call.receive<SubmitQuizAnswerRequest>()

            // Fremde Pakete (eines anderen Paars) verhalten sich wie nicht vorhanden
            val partnerInfo = findPartner(userId)
            val myCoupleId = partnerInfo?.coupleId
            val question = transaction {
                QuizQuestions.select { QuizQuestions.id eq questionId }.singleOrNull()?.let { q ->
                    val owner = QuizPacks.select { QuizPacks.id eq q[QuizQuestions.packId].value }.singleOrNull()?.get(QuizPacks.coupleId)?.value
                    if (owner == null || owner == myCoupleId) q else null
                }
            }
            if (question == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Frage nicht gefunden"))
                return@post
            }
            val optionCount = question[QuizQuestions.optionsJson]?.let { runCatching { Json.decodeFromString<List<String>>(it).size }.getOrNull() }
            if (optionCount != null && request.selectedOptionIndex !in 0 until optionCount) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Antwort"))
                return@post
            }

            transaction {
                // Hat die Person dieselbe Frage schon in einer anderen Sprachfassung beantwortet, gilt nur die neue Antwort
                val others = siblingQuestionIds(questionId).filter { it != questionId }
                if (others.isNotEmpty()) QuizAnswers.deleteWhere { it.run { (QuizAnswers.questionId inList others) and (QuizAnswers.userId eq userId) } }
                val existing = QuizAnswers
                    .select { (QuizAnswers.questionId eq questionId) and (QuizAnswers.userId eq userId) }
                    .singleOrNull()

                if (existing == null) {
                    QuizAnswers.insert {
                        it[QuizAnswers.questionId] = questionId
                        it[QuizAnswers.userId] = userId
                        it[selectedOptionIndex] = request.selectedOptionIndex
                    }
                } else {
                    QuizAnswers.update({ QuizAnswers.id eq existing[QuizAnswers.id].value }) {
                        it[selectedOptionIndex] = request.selectedOptionIndex
                        // Neu beantwortet: Eine Antwort aus einer früheren Beziehung zählt ab jetzt für diese
                        it[answeredAt] = Instant.now()
                    }
                }
            }

            // Zählt als Tagesaktivität, sobald die Person das ganze Quiz beantwortet hat
            val finishedPack = transaction {
                val packId = QuizQuestions.select { QuizQuestions.id eq questionId }.single()[QuizQuestions.packId].value
                val total = QuizQuestions.select { QuizQuestions.packId eq packId }.count()
                val siblings = siblingPackIds(packId)
                val answered = answeredCount(siblings, userId, partnerInfo?.pairedAt)
                // Die Punkte hängen am Paket, nicht an seiner Sprachfassung: sonst gäbe ein Wechsel der Sprache sie zweimal
                if (total > 0 && answered >= total) siblings.minOf { it.toString() } else null
            }
            if (finishedPack != null) {
                recordActivity(userId)
                findPartner(userId)?.let {
                    recordEvent(it.coupleId, userId, "quiz_finished")
                    PointsEngine.award(it.coupleId, userId, "quiz:$finishedPack", PointRules.QUIZ)
                    PushDispatcher.notify(it.partnerId, "partner_quiz", from = userId)
                }
            }

            call.respond(HttpStatusCode.OK, QuizAnswerResponse(userId.toString(), request.selectedOptionIndex))
        }

        post("/packs") {
            val userId = call.currentUserId()
            val request = call.receive<CreateQuizPackRequest>()

            val coupleId = findPartner(userId)?.coupleId
                ?: run {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("Du brauchst einen verknüpften Partner, um ein eigenes Quiz zu erstellen")
                    )
                    return@post
                }

            val title = request.title.trim()
            if (title.isEmpty() || title.length > 200) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Titel muss zwischen 1 und 200 Zeichen lang sein"))
                return@post
            }
            val description = request.description?.trim()?.takeIf { it.isNotEmpty() }
            if (description != null && description.length > 500) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Beschreibung darf höchstens 500 Zeichen lang sein"))
                return@post
            }
            if (request.questions.isEmpty() || request.questions.size > 50) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ein Quiz braucht 1 bis 50 Fragen"))
                return@post
            }
            val cleanedQuestions = request.questions.map { question ->
                val prompt = question.prompt.trim()
                val options = question.options.map { it.trim() }.filter { it.isNotEmpty() }
                if (prompt.isEmpty() || prompt.length > 500) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Jede Frage braucht einen Text (max. 500 Zeichen)"))
                    return@post
                }
                if (options.any { it.length > 200 }) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Jede Antwortmöglichkeit darf höchstens 200 Zeichen lang sein"))
                    return@post
                }
                if (options.size < 2 || options.size > 6) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Jede Frage braucht 2 bis 6 Antwortmöglichkeiten"))
                    return@post
                }
                prompt to options
            }

            if (transaction { QuizPacks.select { QuizPacks.coupleId eq coupleId }.count() } >= MAX_CUSTOM_PACKS) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ihr habt schon $MAX_CUSTOM_PACKS eigene Quizze. Löscht zuerst eins."))
                return@post
            }

            val newPackId = transaction {
                val existingCustomCount = QuizPacks.select { QuizPacks.coupleId eq coupleId }.count()
                val packId = QuizPacks.insert {
                    it[QuizPacks.title] = title
                    it[QuizPacks.description] = description
                    it[QuizPacks.position] = 1000 + existingCustomCount.toInt()
                    it[QuizPacks.coupleId] = coupleId
                } get QuizPacks.id

                cleanedQuestions.forEachIndexed { index, (prompt, options) ->
                    QuizQuestions.insert {
                        it[QuizQuestions.packId] = packId
                        it[type] = "MULTIPLE_CHOICE"
                        it[QuizQuestions.prompt] = prompt
                        it[optionsJson] = Json.encodeToString(options)
                        it[QuizQuestions.position] = index
                    }
                }
                packId
            }

            call.respond(
                HttpStatusCode.Created,
                QuizPackResponse(
                    id = newPackId.value.toString(),
                    title = title,
                    description = description,
                    questionCount = cleanedQuestions.size,
                    answeredByMeCount = 0,
                    isCustom = true,
                    answeredByPartnerCount = 0
                )
            )
        }

        post("/packs/{packId}/reset") {
            val userId = call.currentUserId()
            val packId = parseUuidOrNull(call.parameters["packId"])
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Pack-Id"))
                    return@post
                }
            val partnerId = findPartnerId(userId)

            val myCoupleId = findPartner(userId)?.coupleId
            val packExists = transaction {
                QuizPacks.select { QuizPacks.id eq packId }.singleOrNull()
                    ?.let { it[QuizPacks.coupleId]?.value == null || it[QuizPacks.coupleId]?.value == myCoupleId } == true
            }
            if (!packExists) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Paket nicht gefunden"))
                return@post
            }

            transaction {
                // Alle Sprachfassungen des Pakets, sonst blieben die Antworten in der anderen Sprache stehen
                val questionIds = QuizQuestions.select { QuizQuestions.packId inList siblingPackIds(packId) }.map { it[QuizQuestions.id].value }
                // Nur die Antworten des eigenen Paars löschen - bei geteilten
                // (nicht-custom) Paketen bleiben die Antworten anderer Paare
                // zu denselben Fragen unberührt.
                val userIds = listOfNotNull(userId, partnerId)
                QuizAnswers.deleteWhere { it.run { (QuizAnswers.questionId inList questionIds) and (QuizAnswers.userId inList userIds) } }
            }

            call.respond(HttpStatusCode.OK, StatusResponse("ok"))
        }

        delete("/packs/{packId}") {
            val userId = call.currentUserId()
            val packId = parseUuidOrNull(call.parameters["packId"])
                ?: run {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Pack-Id"))
                    return@delete
                }
            val myCoupleId = findPartner(userId)?.coupleId

            val deleted = transaction {
                val packRow = QuizPacks.select { QuizPacks.id eq packId }.singleOrNull() ?: return@transaction false
                val packCoupleId = packRow[QuizPacks.coupleId]?.value
                if (packCoupleId == null || packCoupleId != myCoupleId) {
                    return@transaction false
                }

                val questionIds = QuizQuestions.select { QuizQuestions.packId eq packId }.map { it[QuizQuestions.id].value }
                QuizAnswers.deleteWhere { it.run { QuizAnswers.questionId inList questionIds } }
                QuizQuestions.deleteWhere { it.run { QuizQuestions.packId eq packId } }
                QuizPacks.deleteWhere { it.run { QuizPacks.id eq packId } }
                true
            }

            if (!deleted) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Paket nicht gefunden"))
                return@delete
            }

            call.respond(HttpStatusCode.OK, StatusResponse("ok"))
        }
    }
}
