package com.couplesapp.db

import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

internal data class SeedQuestion(val prompt: String, val options: List<String>)
// [key] verbindet die Sprachfassungen eines Pakets: gleiche Fragen in gleicher Reihenfolge, gleiche Reihenfolge der Antworten (siehe QuizLinks).
internal data class SeedPack(val title: String, val key: String, val description: String, val questions: List<SeedQuestion>, val language: String = "de")

// Bewusst ohne "richtige" Antwort - Ziel ist der Vergleich zwischen den
// Partnern, nicht Punkte (siehe Plan/Inspiration lovebirdz.app).
internal val SEED_PACKS = listOf(
    SeedPack(
        title = "Unsere Beziehung",
        key = "relationship",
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
        key = "love",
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
        key = "everyday",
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
        key = "fun",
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
        key = "deep",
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
        key = "future",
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
        key = "spicy",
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

internal val SEED_PACKS_EN = listOf(
    SeedPack(
        title = "Our Relationship",
        key = "relationship",
        description = "What your relationship is really about.",
        language = "en",
        questions = listOf(
            SeedQuestion("What matters most to you in a relationship?", listOf("Trust", "Humor", "Passion", "Communication")),
            SeedQuestion("How do you like to plan?", listOf("Everything planned out", "Totally spontaneous", "A rough direction is enough", "I'll leave it to you")),
            SeedQuestion("What do you appreciate most about our relationship?", listOf("How we laugh together", "How we support each other", "How we grow", "How we make up after a fight")),
            SeedQuestion("How do you like to show affection?", listOf("Kind words", "Touch", "Small gifts", "Time together")),
            SeedQuestion("What do you wish for most for our future?", listOf("More adventure", "More calm", "A home of our own", "More trips together")),
            SeedQuestion("How do you prefer to handle an argument?", listOf("Sort it out right away", "Cool off first", "Sleep on it", "Find a compromise"))
        )
    ),
    SeedPack(
        title = "Love",
        key = "love",
        description = "Romance, affection and what connects you.",
        language = "en",
        questions = listOf(
            SeedQuestion("Your dream vacation?", listOf("Beach & sea", "City trip", "Mountains & hiking", "As long as it's with you")),
            SeedQuestion("What is the perfect evening for two for you?", listOf("Netflix & chill", "Going out with friends", "A good book", "Cooking & music")),
            SeedQuestion("What makes you fall in love with me?", listOf("Your laugh", "The way you listen", "How you're there for me", "Everything together")),
            SeedQuestion("Your favorite romantic ritual?", listOf("Cuddling before sleep", "A good-morning message", "Date night", "Spontaneous hugs")),
            SeedQuestion("When do you feel most loved?", listOf("Through words", "Through actions", "Through gifts", "Through physical closeness")),
            SeedQuestion("What was your most beautiful moment together?", listOf("The first vacation", "A quiet evening at home", "A special celebration", "A completely ordinary day"))
        )
    ),
    SeedPack(
        title = "Everyday Life",
        key = "everyday",
        description = "Perfectly normal days, answered honestly.",
        language = "en",
        questions = listOf(
            SeedQuestion("How stressed are you in everyday life right now?", listOf("Totally relaxed", "So-so", "Pretty stressed", "At my absolute limit")),
            SeedQuestion("What do you need after a stressful day?", listOf("Peace & quiet", "Talking about it", "Distraction", "A hug")),
            SeedQuestion("Your favorite weekend?", listOf("Relaxing at home", "Being active outdoors", "Going away", "Meeting friends")),
            SeedQuestion("Who tidies up more often at your place?", listOf("Me", "You", "Both equally", "Actually nobody")),
            SeedQuestion("How do you like to start the day?", listOf("Up early", "Sleeping in", "Coffee first", "Breakfast together")),
            SeedQuestion("What annoys you most in everyday life?", listOf("Too little time", "Housework", "Phone distraction", "Traffic/commuting"))
        )
    ),
    SeedPack(
        title = "Fun & Humor",
        key = "fun",
        description = "Don't take it so seriously - just laugh.",
        language = "en",
        questions = listOf(
            SeedQuestion("If you were an animal, which one?", listOf("Dog", "Cat", "Owl", "Sloth")),
            SeedQuestion("Your guilty pleasure?", listOf("Trash TV", "Fast food", "Scrolling for hours", "Afternoon nap")),
            SeedQuestion("Which superpower would you like most?", listOf("Flying", "Reading minds", "Stopping time", "Invisibility")),
            SeedQuestion("Your quirkiest habit?", listOf("Talking to myself", "Laughing too loud", "Planning everything", "Being chaotic")),
            SeedQuestion("Pineapple on pizza?", listOf("Absolutely", "Never", "Depends", "I'll just watch")),
            SeedQuestion("The talent you're proudest of?", listOf("Cooking", "Singing in the shower", "Parking perfectly", "Nothing special"))
        )
    ),
    SeedPack(
        title = "Deep Thoughts",
        key = "deep",
        description = "For the quieter, more honest moments.",
        language = "en",
        questions = listOf(
            SeedQuestion("What really makes you happy?", listOf("Small moments", "Big achievements", "People around me", "Peace & quiet")),
            SeedQuestion("What are you most afraid of in life?", listOf("Loss", "Standstill", "Rejection", "Failure")),
            SeedQuestion("What shaped you the most?", listOf("Family", "A friendship", "A setback", "A journey")),
            SeedQuestion("How do you define success?", listOf("Contentment", "Career", "Relationships", "Freedom")),
            SeedQuestion("What would you like to do more often?", listOf("Say no", "Let go", "Enjoy", "Be braver")),
            SeedQuestion("What does home mean to you?", listOf("A place", "A person", "A feeling", "Wherever my things are"))
        )
    ),
    SeedPack(
        title = "Future & Dreams",
        key = "future",
        description = "Where the journey as a couple should lead.",
        language = "en",
        questions = listOf(
            SeedQuestion("Where do you see yourselves in 5 years?", listOf("Same place", "New city", "Abroad", "No idea, as long as we're together")),
            SeedQuestion("Your biggest dream?", listOf("Traveling", "My own business", "Family", "Inner peace")),
            SeedQuestion("What's next on your bucket list?", listOf("A vacation together", "A new hobby", "Moving", "Something crazy")),
            SeedQuestion("What does your perfect retirement look like?", listOf("By the sea", "In the countryside", "Traveling", "Near family")),
            SeedQuestion("What do you still want to achieve this year?", listOf("Advance professionally", "Live healthier", "More time for us", "Learn something new")),
            SeedQuestion("What are you looking forward to most?", listOf("The next vacation", "The weekend", "A special date", "Ordinary days with you"))
        )
    ),
    SeedPack(
        title = "Just for Us 😏",
        key = "spicy",
        description = "A little spicier - not for the family chat.",
        language = "en",
        questions = listOf(
            SeedQuestion("What's your favorite place for a kiss?", listOf("Lips", "Neck", "Nape", "Surprise me")),
            SeedQuestion("What drives you craziest about me?", listOf("The way I look at you", "The way I tease you", "The way I touch you", "Everything")),
            SeedQuestion("Your dream of a seductive date night?", listOf("Candlelight dinner", "A weekend just for us", "Dancing until late", "Let yourself be surprised")),
            SeedQuestion("How does the perfect, sparkling evening begin for you?", listOf("A glass of wine for two", "A massage", "Showering together", "Cuddling that turns into more")),
            SeedQuestion("Your favorite flirt move of mine?", listOf("A wink", "An accidental touch", "A whispered compliment", "A kiss out of nowhere")),
            SeedQuestion("What do you like to wear when only I'm watching?", listOf("Nothing special - just me", "Something fancy", "What you pick for me", "Better not ask"))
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
        (SEED_PACKS + SEED_PACKS_EN).forEachIndexed { index, pack ->
            if (pack.title in existingTitles) {
                // Ältere Pakete tragen den Schlüssel der Sprachfassung noch nicht
                QuizPacks.update({ (QuizPacks.title eq pack.title) and QuizPacks.coupleId.isNull() and QuizPacks.variantKey.isNull() }) { it[variantKey] = pack.key }
                return@forEachIndexed
            }
            insertSeedPack(pack, position = index)
        }
    }
}

private fun insertSeedPack(pack: SeedPack, position: Int) {
    val packId = QuizPacks.insert {
        it[title] = pack.title
        it[description] = pack.description
        it[language] = pack.language
        it[variantKey] = pack.key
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
