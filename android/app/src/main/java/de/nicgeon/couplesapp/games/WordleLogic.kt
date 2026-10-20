package de.nicgeon.couplesapp.games

/** Ein Tipp des Wörter-Duells: das Wort (beim Gegner bis zum Ende „?????“) und je Buchstabe `c`, `p` oder `a`. */
data class WordleGuess(val word: String, val feedback: String)

/** Die Tasten und das Tippen des Wörter-Duells (rein, damit es sich ohne Oberfläche prüfen lässt). */
object WordleKeys {
    /** Die Buchstabenreihen der Bildschirmtastatur: deutsch QWERTZ mit Ü, Ö, Ä (die Wörter dürfen sie tragen), sonst QWERTY. */
    fun rows(lang: String): List<List<Char>> =
        if (lang == "de") listOf("QWERTZUIOPÜ".toList(), "ASDFGHJKLÖÄ".toList(), "YXCVBNM".toList())
        else listOf("QWERTYUIOP".toList(), "ASDFGHJKL".toList(), "ZXCVBNM".toList())

    /** Die beste bisher bekannte Rückmeldung je Buchstabe aus meinen Tipps: `c` (richtiger Platz) vor `p` (woanders) vor `a` (nicht im Wort). */
    fun states(guesses: List<WordleGuess>): Map<Char, Char> {
        val rank = mapOf('a' to 0, 'p' to 1, 'c' to 2)
        val best = HashMap<Char, Char>()
        for (g in guesses) for (i in g.word.indices) {
            val f = g.feedback.getOrNull(i) ?: continue
            val letter = g.word[i]
            if (rank.getValue(f) > (rank[best[letter]] ?: -1)) best[letter] = f
        }
        return best
    }

    /** Einen Buchstaben anhängen, solange noch Platz im Wort ist. */
    fun type(text: String, letter: Char, length: Int): String = if (text.length < length) text + letter else text

    /** Den letzten Buchstaben löschen. */
    fun erase(text: String): String = text.dropLast(1)
}
