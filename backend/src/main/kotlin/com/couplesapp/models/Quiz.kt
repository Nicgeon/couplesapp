package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Vorerst nur MULTIPLE_CHOICE nutzbar (Routen/UI dafür existieren). TEXT_JUDGED
 * (Freitext-Antwort, vom Partner als richtig/falsch bewertet) ist hier und in
 * QuizAnswers unten schon als Schema vorgesehen, aber noch ohne Routen/UI.
 */
val ALLOWED_QUIZ_QUESTION_TYPES = setOf("MULTIPLE_CHOICE", "TEXT_JUDGED")

object QuizPacks : UUIDTable("quiz_packs") {
    val title = varchar("title", 200)
    val description = varchar("description", 500).nullable()
    val position = integer("position").default(0)
    // Sprache eines globalen Seed-Pakets ("de"/"en"); null = ältere Pakete (deutsch) und eigene Pakete (sprachunabhängig).
    val language = varchar("language", 8).nullable()
    // Verbindet die Sprachfassungen eines globalen Pakets (gleiche Fragen und Antworten in gleicher Reihenfolge); null bei eigenen Paketen.
    val variantKey = varchar("variant_key", 32).nullable()
    // null = globales Seed-Paket (für alle sichtbar), gesetzt = von einem
    // Paar selbst erstelltes Paket (nur für dieses Paar sichtbar).
    val coupleId = reference("couple_id", Couples).nullable()
    // defaultExpression (echter SQL-DEFAULT) statt clientDefault: Letzteres
    // wird nur von Exposeds eigenem insert{}-DSL angewendet, nicht von der
    // Datenbank selbst - "ALTER TABLE ... NOT NULL" schlägt dann bei schon
    // vorhandenen Zeilen fehl, weil Postgres keinen Wert zum Auffüllen hat.
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
}

object QuizQuestions : UUIDTable("quiz_questions") {
    val packId = reference("pack_id", QuizPacks)
    val type = varchar("type", 32)
    val prompt = varchar("prompt", 500)
    // JSON-Array der Auswahlmöglichkeiten - null bei künftigen TEXT_JUDGED-Fragen.
    val optionsJson = text("options_json").nullable()
    val position = integer("position").default(0)
}

object QuizAnswers : UUIDTable("quiz_answers") {
    val questionId = reference("question_id", QuizQuestions)
    val userId = reference("user_id", Users)
    val selectedOptionIndex = integer("selected_option_index").nullable()
    // Für künftige TEXT_JUDGED-Fragen: eigene Freitext-Antwort + Bewertung durch den Partner.
    val freeText = text("free_text").nullable()
    val verdict = bool("verdict").nullable()
    val answeredAt = timestamp("answered_at").defaultExpression(CurrentTimestamp())

    init {
        uniqueIndex(questionId, userId)
    }
}
