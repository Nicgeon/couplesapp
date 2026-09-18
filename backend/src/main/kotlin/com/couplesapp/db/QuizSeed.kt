package com.couplesapp.db

import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

private data class SeedQuestion(val prompt: String, val options: List<String>)
private data class SeedPack(val title: String, val description: String, val questions: List<SeedQuestion>)

// Bewusst ohne "richtige" Antwort - Ziel ist der Vergleich zwischen den
// Partnern, nicht Punkte (siehe Plan/Inspiration lovebirdz.app).
private val SEED_PACKS = listOf(
    SeedPack(
        title = "Unsere Beziehung",
        description = "Worum es bei euch als Paar wirklich geht.",
        questions = listOf(
            SeedQuestion(
                "Was ist dir in einer Beziehung am wichtigsten?",
                listOf("Vertrauen", "Humor", "Leidenschaft", "Kommunikation")
            ),
            SeedQuestion(
                "Wie planst du am liebsten?",
                listOf("Alles durchgeplant", "Ganz spontan", "Grobe Richtung reicht", "Überlasse ich dir")
            ),
            SeedQuestion(
                "Was schätzt du an unserer Beziehung am meisten?",
                listOf("Wie wir zusammen lachen", "Wie wir uns unterstützen", "Wie wir wachsen", "Wie wir uns nach Streit vertragen")
            ),
            SeedQuestion(
                "Wie zeigst du am liebsten Zuneigung?",
                listOf("Liebe Worte", "Berührungen", "Kleine Geschenke", "Gemeinsame Zeit")
            ),
            SeedQuestion(
                "Was wünschst du dir am meisten für unsere Zukunft?",
                listOf("Mehr Abenteuer", "Mehr Ruhe", "Ein eigenes Zuhause", "Mehr gemeinsame Reisen")
            ),
            SeedQuestion(
                "Wie gehst du am liebsten mit Streit um?",
                listOf("Sofort klären", "Erst abkühlen", "Erstmal drüber schlafen", "Kompromiss finden")
            )
        )
    ),
    SeedPack(
        title = "Liebe",
        description = "Romantik, Zuneigung und was euch verbindet.",
        questions = listOf(
            SeedQuestion(
                "Dein Traumurlaub?",
                listOf("Strand & Meer", "Städtetrip", "Berge & Wandern", "Hauptsache mit dir")
            ),
            SeedQuestion(
                "Was ist für dich der perfekte Abend zu zweit?",
                listOf("Netflix & Chill", "Ausgehen mit Freunden", "Ein gutes Buch", "Kochen & Musik")
            ),
            SeedQuestion(
                "Was macht dich in mich verliebt?",
                listOf("Dein Lachen", "Deine Art zuzuhören", "Wie du für mich da bist", "Einfach alles zusammen")
            ),
            SeedQuestion(
                "Dein liebstes romantisches Ritual?",
                listOf("Kuscheln vor dem Schlafen", "Eine Guten-Morgen-Nachricht", "Date Night", "Spontane Umarmungen")
            ),
            SeedQuestion(
                "Wie fühlst du dich am meisten geliebt?",
                listOf("Durch Worte", "Durch Taten", "Durch Geschenke", "Durch körperliche Nähe")
            ),
            SeedQuestion(
                "Was war euer schönster gemeinsamer Moment?",
                listOf("Der erste Urlaub", "Ein ruhiger Abend zuhause", "Ein besonderes Fest", "Ein ganz normaler Tag")
            )
        )
    ),
    SeedPack(
        title = "Alltagssituationen",
        description = "Ganz normale Tage, ganz ehrlich beantwortet.",
        questions = listOf(
            SeedQuestion(
                "Wie gestresst bist du gerade im Alltag?",
                listOf("Ganz entspannt", "Geht so", "Ziemlich gestresst", "Am absoluten Limit")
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
                "Wer räumt bei euch öfter auf?",
                listOf("Ich", "Du", "Beide gleich viel", "Eigentlich keiner")
            ),
            SeedQuestion(
                "Wie startest du am liebsten in den Tag?",
                listOf("Früh raus", "Ausschlafen", "Erstmal Kaffee", "Zusammen frühstücken")
            ),
            SeedQuestion(
                "Was nervt dich am meisten im Alltag?",
                listOf("Zu wenig Zeit", "Haushalt", "Handy-Ablenkung", "Verkehr/Pendeln")
            )
        )
    )
)

private const val LEGACY_PACK_TITLE = "Wie gut kennt ihr euch?"

/**
 * Legt die Startpakete an, falls noch keine Quiz-Packs existieren - es gibt
 * kein Admin-Panel, das das sonst tun würde. Falls stattdessen noch genau
 * das alte einzelne Startpaket (vor der Aufteilung in Kategorien) existiert,
 * wird einmalig darauf migriert - spätere, echte Nutzer-Pakete blieben
 * dagegen unberührt, da diese Bedingung dann nicht mehr zutrifft.
 */
fun seedQuizContentIfEmpty() {
    transaction {
        val existingTitles = QuizPacks.selectAll().map { it[QuizPacks.title] }

        if (existingTitles.isEmpty()) {
            insertSeedPacks()
            return@transaction
        }

        if (existingTitles == listOf(LEGACY_PACK_TITLE)) {
            val legacyPackId = QuizPacks.select { QuizPacks.title eq LEGACY_PACK_TITLE }.single()[QuizPacks.id].value
            val legacyQuestionIds = QuizQuestions.select { QuizQuestions.packId eq legacyPackId }.map { it[QuizQuestions.id].value }
            QuizAnswers.deleteWhere { it.run { QuizAnswers.questionId inList legacyQuestionIds } }
            QuizQuestions.deleteWhere { it.run { QuizQuestions.packId eq legacyPackId } }
            QuizPacks.deleteWhere { it.run { QuizPacks.id eq legacyPackId } }
            insertSeedPacks()
        }
    }
}

private fun insertSeedPacks() {
    SEED_PACKS.forEachIndexed { packIndex, pack ->
        val packId = QuizPacks.insert {
            it[title] = pack.title
            it[description] = pack.description
            it[position] = packIndex
        } get QuizPacks.id

        pack.questions.forEachIndexed { index, question ->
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
