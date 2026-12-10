package com.couplesapp.routes

import com.couplesapp.models.Events
import com.couplesapp.models.PhotoSourceProposals
import com.couplesapp.models.PhotoSources
import com.couplesapp.models.Pets
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

/**
 * Löscht alles, was an einem Paar hängt (Haustier, eigene Quizze, Ereignisse, Fotos, Fragen, Listen, Countdowns, Spiele, Punkte), aber nicht die Zeilen
 * des Paars selbst. Die eine Stelle für Kontolöschung und das Aufräumen getrennter Paare nach der Aufbewahrungsfrist: Ein neues Feature mit Paardaten
 * hängt sich hier ein (und in den Export), damit die beiden Wege nicht auseinanderlaufen.
 */
fun deleteCoupleData(coupleId: UUID) {
    transaction {
        // Selbst erstellte Quizze des Paars samt Fragen und Antworten
        val packIds = QuizPacks.select { QuizPacks.coupleId eq coupleId }.map { it[QuizPacks.id].value }
        if (packIds.isNotEmpty()) {
            val questionIds = QuizQuestions.select { QuizQuestions.packId inList packIds }.map { it[QuizQuestions.id].value }
            if (questionIds.isNotEmpty()) {
                QuizAnswers.deleteWhere { it.run { QuizAnswers.questionId inList questionIds } }
                QuizQuestions.deleteWhere { it.run { QuizQuestions.id inList questionIds } }
            }
            QuizPacks.deleteWhere { it.run { QuizPacks.id inList packIds } }
        }
        Pets.deleteWhere { it.run { Pets.coupleId eq coupleId } }
        Events.deleteWhere { it.run { Events.coupleId eq coupleId } }
        PhotoSources.deleteWhere { it.run { PhotoSources.coupleId eq coupleId } }
        PhotoSourceProposals.deleteWhere { it.run { PhotoSourceProposals.coupleId eq coupleId } }
        com.couplesapp.photos.PhotoFiles.deleteAll(coupleId)
        deleteDailyData(coupleId)
        deleteListData(coupleId)
        deleteCountdownData(coupleId)
        deleteGameData(coupleId)
        deletePointsData(coupleId)
        deleteDreamsData(coupleId)
        deleteWeekTalkData(coupleId)
        deleteAdventureData(coupleId)
        deleteThanksData(coupleId)
        deleteGoodNewsData(coupleId)
        deleteQuarrelData(coupleId)
        deleteGestureData(coupleId)
        deleteOfflineData(coupleId)
    }
}

/** Die Paare, die noch verbunden sind (nicht getrennt); nur für sie laufen die zeitgesteuerten Arbeiten (Haustier, Streak, Fragen, Countdowns). */
fun activeCoupleIds(): Set<UUID> = transaction {
    com.couplesapp.models.Couples.select { com.couplesapp.models.Couples.dissolvedAt.isNull() }.map { it[com.couplesapp.models.Couples.id].value }.toSet()
}
