package com.couplesapp.db

import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

/** Eine Frage des Tages mit ihren Texten in allen unterstützten Sprachen. Weitere Sprache: Spalte ergänzen und in [LANGUAGES] aufnehmen. */
data class DailyQuestionSeed(val key: String, val category: String, val texts: Map<String, String>)

private fun Seed(key: String, category: String, de: String, en: String) = DailyQuestionSeed(key, category, mapOf("de" to de, "en" to en))

// Bewusst ohne richtige Antwort: Gesprächsanlass, kein Test. Neue Fragen hinten anfügen (Schlüssel nie ändern oder wiederverwenden).
val DAILY_QUESTIONS: List<DailyQuestionSeed> = listOf(
    Seed("q001", "love", "Was liebst du am meisten an deinem Schatz?", "What do you love most about your sweetheart?"),
    Seed("q002", "love", "Wann hast du dich zuletzt besonders geliebt gefühlt?", "When did you last feel especially loved?"),
    Seed("q003", "love", "Welche Eigenschaft von deinem Schatz bewunderst du?", "Which quality of your sweetheart do you admire?"),
    Seed("q004", "love", "Was war dein erster Gedanke, als du deinen Schatz kennengelernt hast?", "What was your first thought when you met your sweetheart?"),
    Seed("q005", "love", "Was macht dich an deinem Schatz zum Lachen?", "What makes you laugh about your sweetheart?"),
    Seed("q006", "love", "Wofür bist du deinem Schatz gerade dankbar?", "What are you grateful to your sweetheart for right now?"),
    Seed("q007", "love", "Welche kleine Geste von deinem Schatz berührt dich am meisten?", "Which small gesture from your sweetheart touches you most?"),
    Seed("q008", "love", "Was gibt dir bei deinem Schatz das Gefühl von Zuhause?", "What makes you feel at home with your sweetheart?"),
    Seed("q009", "love", "Welches Kompliment von deinem Schatz hast du nie vergessen?", "Which compliment from your sweetheart have you never forgotten?"),
    Seed("q010", "love", "Was würdest du deinem Schatz heute gern sagen, wenn du ganz ehrlich bist?", "What would you like to tell your sweetheart today, if you're completely honest?"),
    Seed("q011", "love", "Wie zeigst du deinem Schatz am liebsten, dass du ihn liebst?", "How do you like to show your sweetheart that you love them?"),
    Seed("q012", "love", "Was ist das Beste daran, mit deinem Schatz zusammen zu sein?", "What is the best thing about being with your sweetheart?"),
    Seed("q013", "love", "In welchem Moment warst du besonders stolz auf deinen Schatz?", "When were you especially proud of your sweetheart?"),
    Seed("q014", "love", "Was hat dich an deinem Schatz zuerst überrascht?", "What surprised you first about your sweetheart?"),
    Seed("q015", "love", "Welches Lied erinnert dich an euch?", "Which song reminds you of the two of you?"),
    Seed("q016", "love", "Was ist dein liebstes gemeinsames Ritual?", "What is your favorite ritual together?"),
    Seed("q017", "love", "Wann merkst du, dass dein Schatz dich wirklich versteht?", "When do you notice that your sweetheart truly understands you?"),
    Seed("q018", "love", "Was würdest du an unserer Beziehung nie ändern wollen?", "What would you never want to change about our relationship?"),
    Seed("q019", "love", "Welche drei Wörter beschreiben deinen Schatz am besten?", "Which three words describe your sweetheart best?"),
    Seed("q020", "love", "Wofür möchtest du deinem Schatz heute danken?", "What would you like to thank your sweetheart for today?"),
    Seed("q021", "memories", "Was ist deine schönste Erinnerung an uns?", "What is your most beautiful memory of us?"),
    Seed("q022", "memories", "Woran erinnerst du dich bei unserem ersten Date am liebsten?", "What do you remember most fondly about our first date?"),
    Seed("q023", "memories", "Welcher gemeinsame Urlaub war für dich der schönste und warum?", "Which vacation together was the best for you, and why?"),
    Seed("q024", "memories", "Welchen gemeinsamen Moment würdest du gern noch einmal erleben?", "Which moment together would you like to relive?"),
    Seed("q025", "memories", "Was war der lustigste Moment, den wir zusammen hatten?", "What was the funniest moment we had together?"),
    Seed("q026", "memories", "Wann hast du zum ersten Mal gemerkt, dass es etwas Besonderes ist?", "When did you first realize this was something special?"),
    Seed("q027", "memories", "Welches gemeinsame Foto magst du am liebsten?", "Which photo of us do you like best?"),
    Seed("q028", "memories", "Welche Situation hat uns als Paar am meisten zusammengeschweißt?", "Which situation brought us closest together as a couple?"),
    Seed("q029", "memories", "Was war das beste Essen, das wir je zusammen hatten?", "What was the best meal we ever had together?"),
    Seed("q030", "memories", "An welchen Ort denkst du bei uns zuerst?", "Which place do you think of first when you think of us?"),
    Seed("q031", "memories", "Welche Kleinigkeit aus unserer Anfangszeit vermisst du manchmal?", "Which little thing from our early days do you sometimes miss?"),
    Seed("q032", "memories", "Welchen Streit sehen wir heute mit einem Lächeln?", "Which argument do we look back on with a smile today?"),
    Seed("q033", "memories", "Was hast du bei unserem ersten Treffen angehabt, woran du dich erinnerst?", "What do you remember about what you wore when we first met?"),
    Seed("q034", "memories", "Welche gemeinsame Überraschung bleibt dir im Kopf?", "Which surprise together stays in your mind?"),
    Seed("q035", "memories", "Welcher Tag mit uns war einfach perfekt?", "Which day with us was simply perfect?"),
    Seed("q036", "future", "Wo wohnen wir in zehn Jahren, wenn alles gut läuft?", "Where do we live in ten years, if all goes well?"),
    Seed("q037", "future", "Welche Reise wollen wir unbedingt zusammen machen?", "Which trip do we absolutely want to take together?"),
    Seed("q038", "future", "Was möchtest du im nächsten Jahr mit mir erleben?", "What would you like to experience with me next year?"),
    Seed("q039", "future", "Wie sieht für dich ein perfekter gemeinsamer Alltag aus?", "What does a perfect everyday life together look like to you?"),
    Seed("q040", "future", "Welches Ziel wollen wir als Paar gemeinsam erreichen?", "Which goal do we want to reach together as a couple?"),
    Seed("q041", "future", "Was möchtest du mit mir lernen?", "What would you like to learn with me?"),
    Seed("q042", "future", "Welche Tradition möchtest du mit uns beginnen?", "Which tradition would you like us to start?"),
    Seed("q043", "future", "Wie stellst du dir unser Zuhause in einigen Jahren vor?", "How do you picture our home in a few years?"),
    Seed("q044", "future", "Welchen Traum von dir kann ich dir helfen zu verwirklichen?", "Which dream of yours can I help you make come true?"),
    Seed("q045", "future", "Was soll unbedingt noch auf unsere gemeinsame Löffelliste?", "What absolutely has to go on our shared bucket list?"),
    Seed("q046", "future", "Welches Abenteuer würdest du gern mit mir wagen?", "Which adventure would you like to dare with me?"),
    Seed("q047", "future", "Worauf freust du dich bei uns am meisten?", "What are you looking forward to most about us?"),
    Seed("q048", "future", "Wie möchten wir unseren nächsten Geburtstag oder Jahrestag feiern?", "How would we like to celebrate our next birthday or anniversary?"),
    Seed("q049", "future", "Welches gemeinsame Projekt könnten wir als Nächstes starten?", "Which project could we start together next?"),
    Seed("q050", "future", "Was wünschst du dir für uns zum Jahresende?", "What do you wish for us by the end of the year?"),
    Seed("q051", "fun", "Welches Tier wäre dein Schatz und warum?", "Which animal would your sweetheart be, and why?"),
    Seed("q052", "fun", "Welchen Film sollten wir als Nächstes zusammen schauen?", "Which movie should we watch together next?"),
    Seed("q053", "fun", "Was ist die seltsamste Angewohnheit deines Schatzes, die du liebst?", "What is the oddest habit of your sweetheart that you love?"),
    Seed("q054", "fun", "Mit welchem Spiel würdest du mich herausfordern?", "Which game would you challenge me to?"),
    Seed("q055", "fun", "Was würden wir tun, wenn wir einen Tag unbegrenzt Geld hätten?", "What would we do if we had unlimited money for a day?"),
    Seed("q056", "fun", "Welche Superkraft wünschst du deinem Schatz?", "Which superpower do you wish for your sweetheart?"),
    Seed("q057", "fun", "Welches Essen sollten wir zusammen kochen?", "Which dish should we cook together?"),
    Seed("q058", "fun", "Wenn wir einen Podcast hätten, wie hieße er?", "If we had a podcast, what would it be called?"),
    Seed("q059", "fun", "Welches Lied singen wir beide am schlechtesten, aber am liebsten?", "Which song do we both sing the worst but love the most?"),
    Seed("q060", "fun", "Welche Verkleidung würde uns als Paar perfekt stehen?", "Which costume would suit us perfectly as a couple?"),
    Seed("q061", "fun", "Was ist dein Lieblingswitz über uns?", "What is your favorite joke about us?"),
    Seed("q062", "fun", "Welches Brettspiel gewinnst du immer, welches ich?", "Which board game do you always win, and which do I?"),
    Seed("q063", "fun", "Welchen Spitznamen für mich magst du am liebsten?", "Which nickname for me do you like best?"),
    Seed("q064", "fun", "Was würdest du an einem freien Tag mit mir als Erstes tun?", "What would you do first on a day off with me?"),
    Seed("q065", "fun", "Welche Serie könnten wir zusammen durchbingen?", "Which series could we binge together?"),
    Seed("q066", "deep", "Was bedeutet Vertrauen für dich?", "What does trust mean to you?"),
    Seed("q067", "deep", "Wann fühlst du dich bei mir am sichersten?", "When do you feel safest with me?"),
    Seed("q068", "deep", "Was brauchst du von mir, wenn es dir schlecht geht?", "What do you need from me when you are feeling down?"),
    Seed("q069", "deep", "Was würdest du gern öfter laut aussprechen?", "What would you like to say out loud more often?"),
    Seed("q070", "deep", "Wovor hast du manchmal Angst, worüber wir nie reden?", "What are you sometimes afraid of that we never talk about?"),
    Seed("q071", "deep", "Wie gehen wir am besten miteinander um, wenn wir uns streiten?", "What is the best way for us to treat each other when we argue?"),
    Seed("q072", "deep", "Was hat dich in diesem Jahr am meisten verändert?", "What has changed you most this year?"),
    Seed("q073", "deep", "Wofür möchtest du dich bei mir entschuldigen oder mir verzeihen?", "What would you like to apologize for or forgive me for?"),
    Seed("q074", "deep", "Was gibt dir Kraft, wenn alles zu viel wird?", "What gives you strength when everything gets too much?"),
    Seed("q075", "deep", "Was bedeutet für dich Nähe, ganz ohne Worte?", "What does closeness mean to you, without any words?"),
    Seed("q076", "deep", "Welchen Wert teilen wir beide am stärksten?", "Which value do we share most strongly?"),
    Seed("q077", "deep", "Was wünschst du dir, dass ich besser verstehe?", "What do you wish I understood better?"),
    Seed("q078", "deep", "Welche Entscheidung in deinem Leben hat dich am meisten stolz gemacht?", "Which decision in your life made you most proud?"),
    Seed("q079", "deep", "Wie möchtest du, dass ich dich in schweren Zeiten unterstütze?", "How would you like me to support you in hard times?"),
    Seed("q080", "deep", "Was bedeutet für dich ein gutes Leben?", "What does a good life mean to you?"),
    Seed("q081", "daily", "Was hat dich heute zum Lächeln gebracht?", "What made you smile today?"),
    Seed("q082", "daily", "Wofür bist du heute dankbar?", "What are you grateful for today?"),
    Seed("q083", "daily", "Was war heute der schönste Moment deines Tages?", "What was the best moment of your day today?"),
    Seed("q084", "daily", "Was würdest du heute Abend gern mit mir machen?", "What would you like to do with me tonight?"),
    Seed("q085", "daily", "Wie war dein Tag in drei Wörtern?", "How was your day in three words?"),
    Seed("q086", "daily", "Was kann ich heute tun, damit dein Tag leichter wird?", "What can I do today to make your day easier?"),
    Seed("q087", "daily", "Worauf freust du dich morgen?", "What are you looking forward to tomorrow?"),
    Seed("q088", "daily", "Welche Kleinigkeit würde dir heute eine Freude machen?", "Which little thing would make you happy today?"),
    Seed("q089", "daily", "Was hat dich diese Woche überrascht?", "What surprised you this week?"),
    Seed("q090", "daily", "Was möchtest du am Wochenende unbedingt machen?", "What do you absolutely want to do this weekend?"),
    Seed("q091", "daily", "Welche Gewohnheit tut dir gerade gut?", "Which habit is good for you right now?"),
    Seed("q092", "daily", "Was war dein Lieblingsmoment in dieser Woche mit mir?", "What was your favorite moment with me this week?"),
    Seed("q093", "daily", "Welches Gericht soll es als Nächstes bei uns geben?", "Which dish should we have next?"),
    Seed("q094", "daily", "Was würdest du an unserem Alltag gern ein bisschen ändern?", "What would you like to change a little about our everyday life?"),
    Seed("q095", "daily", "Welche Aufgabe würdest du gern mit mir gemeinsam erledigen?", "Which chore would you like to do together with me?"),
    Seed("q096", "romance", "Wie sieht für dich ein perfektes Date mit mir aus?", "What does a perfect date with me look like to you?"),
    Seed("q097", "romance", "Was würde dich an einem Abend zu zweit richtig glücklich machen?", "What would make you really happy on an evening for two?"),
    Seed("q098", "romance", "Welche kleine romantische Geste wünschst du dir öfter?", "Which small romantic gesture do you wish for more often?"),
    Seed("q099", "romance", "Wie möchtest du morgens von mir geweckt werden?", "How would you like me to wake you in the morning?"),
    Seed("q100", "romance", "Welcher Ort wäre für uns der romantischste?", "Which place would be the most romantic for us?"),
    Seed("q101", "romance", "Welche Überraschung würde dich zum Strahlen bringen?", "Which surprise would make you glow?"),
    Seed("q102", "romance", "Was ist für dich der schönste Moment beim Kuscheln?", "What is the nicest moment when we cuddle?"),
    Seed("q103", "romance", "Welche Worte tun dir am meisten gut, wenn ich sie sage?", "Which words do you like most when I say them?"),
    Seed("q104", "romance", "Wie möchtest du, dass ich dich heute berühre: sanft, fest oder gar nicht?", "How would you like me to touch you today: gently, firmly, or not at all?"),
    Seed("q105", "romance", "Was ist dein liebster Moment kurz vor dem Einschlafen?", "What is your favorite moment just before falling asleep?"),
    Seed("q106", "romance", "Welcher Duft erinnert dich an mich?", "Which scent reminds you of me?"),
    Seed("q107", "romance", "Wo würdest du gern mit mir einen Sonnenuntergang erleben?", "Where would you like to watch a sunset with me?"),
    Seed("q108", "romance", "Was war der romantischste Moment, den wir hatten?", "What was the most romantic moment we had?"),
    Seed("q109", "romance", "Welchen Liebesbrief würdest du mir heute schreiben, in einem Satz?", "What love letter would you write me today, in one sentence?"),
    Seed("q110", "romance", "Wofür würdest du einen ganzen Tag mit mir freinehmen?", "What would you take a whole day off for with me?"),
    Seed("q111", "growth", "Was habe ich von dir gelernt?", "What have I learned from you?"),
    Seed("q112", "growth", "Was hast du durch uns über dich selbst gelernt?", "What have you learned about yourself through us?"),
    Seed("q113", "growth", "Worin sind wir als Paar in diesem Jahr gewachsen?", "How have we grown as a couple this year?"),
    Seed("q114", "growth", "Was können wir besser machen, damit wir noch glücklicher werden?", "What can we do better to become even happier?"),
    Seed("q115", "growth", "Welches Hindernis haben wir gemeinsam gemeistert?", "Which obstacle did we overcome together?"),
    Seed("q116", "growth", "Was bewunderst du daran, wie ich mit Stress umgehe?", "What do you admire about how I handle stress?"),
    Seed("q117", "growth", "Welche Eigenschaft von mir hat dich am meisten überrascht?", "Which quality of mine surprised you most?"),
    Seed("q118", "growth", "Wofür wünschst du dir mehr Zeit mit mir?", "What do you wish for more time with me for?"),
    Seed("q119", "growth", "Was würdest du jemandem sagen, der unsere Beziehung beschreiben soll?", "What would you say to someone asked to describe our relationship?"),
    Seed("q120", "growth", "Was ist dein größter Wunsch für uns beide?", "What is your greatest wish for the two of us?"),
)

/** Legt Fragen an, die es noch nicht gibt, und ergänzt fehlende Sprachtexte. Bestehende Zeilen bleiben unverändert. */
fun seedDailyQuestions() {
    transaction {
        val existing = DailyQuestions.selectAll().map { it[DailyQuestions.key] }.toSet()
        DAILY_QUESTIONS.forEach { q ->
            if (q.key !in existing) DailyQuestions.insert { it[key] = q.key; it[category] = q.category }
            val haveLangs = DailyQuestionTexts.select { DailyQuestionTexts.questionKey eq q.key }.map { it[DailyQuestionTexts.language] }.toSet()
            q.texts.forEach { (lang, text) ->
                if (lang !in haveLangs) DailyQuestionTexts.insert { it[questionKey] = q.key; it[language] = lang; it[DailyQuestionTexts.text] = text }
            }
        }
    }
}
