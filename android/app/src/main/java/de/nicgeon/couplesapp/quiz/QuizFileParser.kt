package de.nicgeon.couplesapp.quiz

data class ParsedQuizQuestion(val prompt: String, val options: List<String>)
data class ParsedQuizPack(val title: String, val questions: List<ParsedQuizQuestion>)

sealed class QuizParseResult {
    data class Success(val pack: ParsedQuizPack) : QuizParseResult()
    data class Error(val message: String) : QuizParseResult()
}

/**
 * Erwartetes Format, durch Leerzeilen getrennt:
 *
 * Paket-Titel
 *
 * Erste Frage?
 * Option A
 * Option B
 *
 * Zweite Frage?
 * ...
 *
 * Erste Zeile = Titel, jeder folgende Block = eine Frage (erste Zeile =
 * Fragetext, restliche Zeilen = 2-6 Antwortmöglichkeiten).
 */
fun parseQuizTextFile(content: String): QuizParseResult {
    val blocks = content
        .replace("\r\n", "\n")
        .split(Regex("\n\\s*\n"))
        .map { block -> block.lines().map { it.trim() }.filter { it.isNotEmpty() } }
        .filter { it.isNotEmpty() }

    if (blocks.isEmpty()) {
        return QuizParseResult.Error("Datei ist leer.")
    }

    val title = blocks.first().joinToString(" ")
    val questionBlocks = blocks.drop(1)

    if (questionBlocks.isEmpty()) {
        return QuizParseResult.Error("Keine Fragen gefunden - nach dem Titel muss eine Leerzeile folgen.")
    }

    val questions = mutableListOf<ParsedQuizQuestion>()
    questionBlocks.forEachIndexed { index, lines ->
        val prompt = lines.first()
        val options = lines.drop(1)
        when {
            options.size < 2 -> return QuizParseResult.Error("Frage ${index + 1} (\"$prompt\") hat weniger als 2 Antwortmöglichkeiten.")
            options.size > 6 -> return QuizParseResult.Error("Frage ${index + 1} (\"$prompt\") hat mehr als 6 Antwortmöglichkeiten.")
        }
        questions.add(ParsedQuizQuestion(prompt, options))
    }

    return QuizParseResult.Success(ParsedQuizPack(title, questions))
}
