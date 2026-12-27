package com.couplesapp.routes

import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import java.time.Instant
import java.util.UUID

/*
 * Globale Quiz-Pakete gibt es je Sprache. Haben die beiden einer Paarung verschiedene App-Sprachen, sollen sie trotzdem dasselbe Quiz spielen:
 * Die Sprachfassungen eines Pakets tragen denselben `variantKey`, ihre Fragen stehen an derselben Stelle und ihre Antworten in derselben Reihenfolge
 * (geprüft von QuizSeedTest). Die Antwort auf „Frage 3, Antwort 2“ gilt deshalb in jeder Sprachfassung. Eigene Pakete eines Paars stehen für sich.
 * Alle Funktionen laufen innerhalb einer Transaktion des Aufrufers.
 */

/** Das Paket selbst und seine Sprachfassungen; bei eigenen Paketen und Paketen ohne Schlüssel nur das Paket. */
internal fun siblingPackIds(packId: UUID): List<UUID> {
    val row = QuizPacks.select { QuizPacks.id eq packId }.singleOrNull() ?: return listOf(packId)
    val key = row[QuizPacks.variantKey]
    if (key == null || row[QuizPacks.coupleId] != null) return listOf(packId)
    return QuizPacks.select { (QuizPacks.variantKey eq key) and QuizPacks.coupleId.isNull() }.map { it[QuizPacks.id].value }
}

/** Die Frage selbst und dieselbe Frage in den anderen Sprachfassungen ihres Pakets. */
internal fun siblingQuestionIds(questionId: UUID): List<UUID> {
    val q = QuizQuestions.select { QuizQuestions.id eq questionId }.singleOrNull() ?: return listOf(questionId)
    val packs = siblingPackIds(q[QuizQuestions.packId].value)
    if (packs.size == 1) return listOf(questionId)
    return QuizQuestions.select { (QuizQuestions.packId inList packs) and (QuizQuestions.position eq q[QuizQuestions.position]) }.map { it[QuizQuestions.id].value }
}

/**
 * Die jüngste Antwort der Person auf eine dieser Fragen (in irgendeiner Sprachfassung). Antworten auf die allgemeinen Quizze gehören der Person, nicht dem
 * Paar: Mit [since] (Beginn der Verbindung) gelten nur die für dieses Paar, sonst sähe ein neuer Partner die aus einer früheren Beziehung.
 */
internal fun answerOn(questionIds: List<UUID>, userId: UUID, since: Instant?): ResultRow? =
    QuizAnswers.select { (QuizAnswers.questionId inList questionIds) and (QuizAnswers.userId eq userId) and (QuizAnswers.answeredAt greaterEq (since ?: Instant.EPOCH)) }
        .orderBy(QuizAnswers.answeredAt, SortOrder.DESC).firstOrNull()

/** Wie viele Fragen des Pakets die Person beantwortet hat, über alle Sprachfassungen gezählt (jede Stelle nur einmal); [since] wie bei [answerOn]. */
internal fun answeredCount(packIds: List<UUID>, userId: UUID, since: Instant?): Int =
    (QuizQuestions innerJoin QuizAnswers)
        .select { (QuizQuestions.packId inList packIds) and (QuizAnswers.userId eq userId) and (QuizAnswers.answeredAt greaterEq (since ?: Instant.EPOCH)) }
        .map { it[QuizQuestions.position] }.toSet().size
