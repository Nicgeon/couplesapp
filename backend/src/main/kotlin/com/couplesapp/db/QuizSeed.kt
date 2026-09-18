package com.couplesapp.db

import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

private data class SeedQuestion(val prompt: String, val options: List<String>)

// Bewusst ohne "richtige" Antwort - Ziel ist der Vergleich zwischen den
// Partnern, nicht Punkte (siehe Plan/Inspiration lovebirdz.app).
private val STARTER_QUESTIONS = listOf(
    SeedQuestion(
        "Was ist für dich der perfekte Abend zu zweit?",
        listOf("Netflix & Chill", "Ausgehen mit Freunden", "Ein gutes Buch", "Kochen & Musik")
    ),
    SeedQuestion(
        "Dein Traumurlaub?",
        listOf("Strand & Meer", "Städtetrip", "Berge & Wandern", "Hauptsache mit dir")
    ),
    SeedQuestion(
        "Wie zeigst du am liebsten Zuneigung?",
        listOf("Liebe Worte", "Berührungen", "Kleine Geschenke", "Gemeinsame Zeit")
    ),
    SeedQuestion(
        "Was brauchst du nach einem stressigen Tag?",
        listOf("Ruhe & Stille", "Drüber reden", "Ablenkung", "Eine Umarmung")
    ),
    SeedQuestion(
        "Dein Lieblings-Wochenende?",
        listOf("Zuhause entspannen", "Draußen aktiv sein", "Verreisen", "Freunde treffen")
    ),
    SeedQuestion(
        "Wie planst du am liebsten?",
        listOf("Alles durchgeplant", "Ganz spontan", "Grobe Richtung reicht", "Überlasse ich dir")
    ),
    SeedQuestion(
        "Was ist dir in einer Beziehung am wichtigsten?",
        listOf("Vertrauen", "Humor", "Leidenschaft", "Kommunikation")
    ),
    SeedQuestion(
        "Wie gestresst bist du gerade im Alltag?",
        listOf("Ganz entspannt", "Geht so", "Ziemlich gestresst", "Am absoluten Limit")
    )
)

/** Legt ein Startpack an, falls noch keine Quiz-Packs existieren - es gibt kein Admin-Panel, das das sonst tun würde. */
fun seedQuizContentIfEmpty() {
    transaction {
        if (!QuizPacks.selectAll().empty()) return@transaction

        val packId = QuizPacks.insert {
            it[title] = "Wie gut kennt ihr euch?"
            it[description] = "Beantwortet unabhängig und vergleicht dann - es gibt keine falschen Antworten."
            it[position] = 0
        } get QuizPacks.id

        STARTER_QUESTIONS.forEachIndexed { index, question ->
            QuizQuestions.insert {
                it[QuizQuestions.packId] = packId
                it[type] = "MULTIPLE_CHOICE"
                it[prompt] = question.prompt
                it[optionsJson] = Json.encodeToString(question.options)
                it[position] = index
            }
        }
    }
}
