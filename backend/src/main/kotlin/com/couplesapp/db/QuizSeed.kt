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
    ),
    SeedPack(
        title = "Spaß & Humor",
        description = "Nicht so ernst nehmen - einfach lachen.",
        questions = listOf(
            SeedQuestion(
                "Wenn du ein Tier wärst, welches?",
                listOf("Hund", "Katze", "Eule", "Faultier")
            ),
            SeedQuestion(
                "Dein Guilty Pleasure?",
                listOf("Trash-TV", "Fast Food", "Stundenlang scrollen", "Mittagsschlaf")
            ),
            SeedQuestion(
                "Welche Superkraft hättest du am liebsten?",
                listOf("Fliegen", "Gedanken lesen", "Zeit anhalten", "Unsichtbarkeit")
            ),
            SeedQuestion(
                "Deine schrägste Angewohnheit?",
                listOf("Selbstgespräche", "Zu laut lachen", "Alles durchplanen", "Chaotisch sein")
            ),
            SeedQuestion(
                "Ananas auf Pizza?",
                listOf("Auf jeden Fall", "Niemals", "Kommt drauf an", "Ich schau erstmal zu")
            ),
            SeedQuestion(
                "Dein Talent, auf das du am meisten stolz bist?",
                listOf("Kochen", "Singen unter der Dusche", "Perfekt einparken", "Nichts Besonderes")
            )
        )
    ),
    SeedPack(
        title = "Tiefgründiges",
        description = "Für die ruhigeren, ehrlicheren Momente.",
        questions = listOf(
            SeedQuestion(
                "Was macht dich wirklich glücklich?",
                listOf("Kleine Momente", "Große Erfolge", "Menschen um mich", "Ruhe & Frieden")
            ),
            SeedQuestion(
                "Wovor hast du im Leben am meisten Angst?",
                listOf("Verlust", "Stillstand", "Ablehnung", "Scheitern")
            ),
            SeedQuestion(
                "Was hat dich am meisten geprägt?",
                listOf("Familie", "Eine Freundschaft", "Ein Rückschlag", "Eine Reise")
            ),
            SeedQuestion(
                "Wie definierst du Erfolg?",
                listOf("Zufriedenheit", "Karriere", "Beziehungen", "Freiheit")
            ),
            SeedQuestion(
                "Was würdest du gerne öfter tun?",
                listOf("Nein sagen", "Loslassen", "Genießen", "Mutiger sein")
            ),
            SeedQuestion(
                "Was bedeutet Zuhause für dich?",
                listOf("Ein Ort", "Eine Person", "Ein Gefühl", "Wo meine Sachen sind")
            )
        )
    ),
    SeedPack(
        title = "Zukunft & Träume",
        description = "Wohin die Reise als Paar gehen soll.",
        questions = listOf(
            SeedQuestion(
                "Wo seht ihr euch in 5 Jahren?",
                listOf("Gleicher Ort", "Neue Stadt", "Ausland", "Keine Ahnung, Hauptsache zusammen")
            ),
            SeedQuestion(
                "Dein größter Traum?",
                listOf("Reisen", "Eigenes Business", "Familie", "Innere Ruhe")
            ),
            SeedQuestion(
                "Was steht als Nächstes auf eurer Bucket List?",
                listOf("Gemeinsamer Urlaub", "Neues Hobby", "Umzug", "Etwas Verrücktes")
            ),
            SeedQuestion(
                "Wie stellst du dir einen perfekten Ruhestand vor?",
                listOf("Am Meer", "Auf dem Land", "Reisend", "Bei der Familie")
            ),
            SeedQuestion(
                "Was möchtest du dieses Jahr noch erreichen?",
                listOf("Beruflich weiterkommen", "Gesünder leben", "Mehr Zeit für uns", "Etwas Neues lernen")
            ),
            SeedQuestion(
                "Worauf freust du dich am meisten?",
                listOf("Nächster Urlaub", "Das Wochenende", "Ein besonderes Datum", "Ganz normale Tage mit dir")
            )
        )
    ),
    SeedPack(
        title = "Nur für uns 😏",
        description = "Etwas prickelnder - nichts für die Familien-Gruppe.",
        questions = listOf(
            SeedQuestion(
                "Was ist dein Lieblingsort für einen Kuss?",
                listOf("Lippen", "Hals", "Nacken", "Überrasch mich")
            ),
            SeedQuestion(
                "Was macht dich an mir am meisten verrückt?",
                listOf("Wie ich dich anschaue", "Wie ich dich necke", "Wie ich dich berühre", "Einfach alles")
            ),
            SeedQuestion(
                "Dein Traum für eine verführerische Date Night?",
                listOf("Candle-Light-Dinner", "Ein Wochenende nur für uns", "Tanzen bis spät", "Lass dich überraschen")
            ),
            SeedQuestion(
                "Wie beginnt für dich der perfekte, prickelnde Abend?",
                listOf("Ein Glas Wein zu zweit", "Eine Massage", "Gemeinsam duschen", "Kuscheln, das mehr wird")
            ),
            SeedQuestion(
                "Dein liebster Flirt-Move von mir?",
                listOf("Ein Augenzwinkern", "Eine zufällige Berührung", "Ein geflüstertes Kompliment", "Ein Kuss aus dem Nichts")
            ),
            SeedQuestion(
                "Was trägst du am liebsten, wenn nur ich zusehe?",
                listOf("Nichts Besonderes - einfach ich", "Etwas Schickes", "Was du mir aussuchst", "Frag lieber nicht")
            )
        )
    )
)

private const val LEGACY_PACK_TITLE = "Wie gut kennt ihr euch?"

/**
 * Räumt einmalig das alte einzelne Startpaket (vor der Aufteilung in
 * Kategorien) weg, falls es noch existiert, und legt dann jedes Paket aus
 * SEED_PACKS an, das (per Titel) noch fehlt - so kommen neue Einträge in
 * SEED_PACKS bei jedem weiteren Deploy automatisch dazu, ohne bestehende
 * (oder später echte, von Nutzern erstellte) Pakete anzufassen.
 */
fun seedQuizContentIfEmpty() {
    transaction {
        val legacyPack = QuizPacks.select { QuizPacks.title eq LEGACY_PACK_TITLE }.singleOrNull()
        if (legacyPack != null) {
            val legacyPackId = legacyPack[QuizPacks.id].value
            val legacyQuestionIds = QuizQuestions.select { QuizQuestions.packId eq legacyPackId }.map { it[QuizQuestions.id].value }
            QuizAnswers.deleteWhere { it.run { QuizAnswers.questionId inList legacyQuestionIds } }
            QuizQuestions.deleteWhere { it.run { QuizQuestions.packId eq legacyPackId } }
            QuizPacks.deleteWhere { it.run { QuizPacks.id eq legacyPackId } }
        }

        val existingTitles = QuizPacks.selectAll().map { it[QuizPacks.title] }.toSet()
        SEED_PACKS.forEachIndexed { index, pack ->
            if (pack.title in existingTitles) return@forEachIndexed
            insertSeedPack(pack, position = index)
        }
    }
}

private fun insertSeedPack(pack: SeedPack, position: Int) {
    val packId = QuizPacks.insert {
        it[title] = pack.title
        it[description] = pack.description
        it[QuizPacks.position] = position
    } get QuizPacks.id

    pack.questions.forEachIndexed { index, question ->
        QuizQuestions.insert {
            it[QuizQuestions.packId] = packId
            it[type] = "MULTIPLE_CHOICE"
            it[prompt] = question.prompt
            it[optionsJson] = Json.encodeToString(question.options)
            it[QuizQuestions.position] = index
        }
    }
}
