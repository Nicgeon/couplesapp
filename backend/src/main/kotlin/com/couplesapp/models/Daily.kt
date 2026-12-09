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

/**
 * Eine eigene Frage, die eine Person für das Paar geschrieben hat. Sie wartet ([usedDay] null), bis sie an der Reihe ist; dann steht sie als Frage des
 * Tages im Verlauf. Wartende Fragen sieht nur, wer sie geschrieben hat (der Partner soll sich nicht vorab spoilern lassen). Bewusst ohne Fremdschlüssel.
 */
object CoupleQuestions : UUIDTable("couple_questions") {
    val coupleId = uuid("couple_id").index()
    val authorId = uuid("author_id")
    val text = varchar("text", 300)
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
    val usedDay = date("used_day").nullable()
}

/** Die Frage, die ein Paar an einem Tag bekommen hat. Bewusst ohne Fremdschlüssel (wie Events): Löschen räumt gezielt auf. */
object CoupleDailyQuestions : UUIDTable("couple_daily_questions") {
    val coupleId = uuid("couple_id").index()
    val day = date("day")
    val questionKey = varchar("question_key", 16)
    /** Bei einer eigenen Frage des Paars ([CoupleQuestions]) ist der Schlüssel "own" und hier steht ihre Kennung. */
    val ownQuestionId = uuid("own_question_id").nullable()
    // Ob die Morgen-Meldung schon rausgegangen ist
    val notified = bool("notified").default(false)
    /** Eine Frage von damals (Roadmap Punkt 28): die Kennung des Tages, an dem das Paar sie zuerst beantwortet hat; null bei einer neuen Frage. */
    val repeatOf = uuid("repeat_of").nullable()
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
    /** Die Reaktion der anderen Person auf diese Antwort (Roadmap Punkt 27): `new`, `heart` oder `more`; eine je Antwort, ersetzbar. */
    val reaction = varchar("reaction", 8).nullable()
    val reactionAt = timestamp("reaction_at").nullable()

    init {
        uniqueIndex(coupleDayId, userId)
    }
}
