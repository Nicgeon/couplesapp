package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp

/** Frage des Tages: ein Eintrag je Frage, die Texte stehen je Sprache in [DailyQuestionTexts]. [key] ist stabil ("q001"). */
object DailyQuestions : UUIDTable("daily_questions") {
    val key = varchar("key", 16).uniqueIndex()
    val category = varchar("category", 24)
}

object DailyQuestionTexts : Table("daily_question_texts") {
    val questionKey = varchar("question_key", 16)
    val language = varchar("language", 8)
    val text = varchar("text", 400)
    override val primaryKey = PrimaryKey(questionKey, language)
}

/** Die Frage, die ein Paar an einem Tag bekommen hat. Bewusst ohne Fremdschlüssel (wie Events): Löschen räumt gezielt auf. */
object CoupleDailyQuestions : UUIDTable("couple_daily_questions") {
    val coupleId = uuid("couple_id").index()
    val day = date("day")
    val questionKey = varchar("question_key", 16)
    // Ob die Morgen-Meldung schon rausgegangen ist
    val notified = bool("notified").default(false)
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())

    init {
        uniqueIndex(coupleId, day)
    }
}

/** Antwort einer Person auf die Tagesfrage. Sehr persönlich: nie in Meldungen oder Logs, nur für das eigene Paar lesbar. */
object DailyAnswers : UUIDTable("daily_answers") {
    val coupleDayId = uuid("couple_day_id").index()
    val userId = uuid("user_id")
    val text = varchar("text", 1000)
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())

    init {
        uniqueIndex(coupleDayId, userId)
    }
}
