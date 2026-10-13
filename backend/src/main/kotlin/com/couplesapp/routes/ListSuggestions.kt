package com.couplesapp.routes

/** Vorschläge zum Start einer Liste, je Sprache (Englisch ist der Ersatz). Nur für Date-Ideen und Bucket List. */
object ListSuggestions {
    private val dates = mapOf(
        "de" to listOf(
            "Picknick im Park", "Sonnenuntergang am See", "Zusammen kochen, was keiner von uns kennt", "Minigolf spielen", "Spieleabend mit Snacks",
            "Kinoabend zu Hause mit Decken", "Flohmarkt-Bummel", "Frühstück im Bett", "Spaziergang ohne Handy", "Sterne schauen", "Kochkurs für zwei",
            "Neues Café ausprobieren", "Fotos von früher anschauen", "Eisessen im Winter", "Wanderung mit Gipfelbrotzeit"
        ),
        "en" to listOf(
            "Picnic in the park", "Sunset by the lake", "Cook something neither of us knows", "Play mini golf", "Game night with snacks",
            "Movie night at home with blankets", "Browse a flea market", "Breakfast in bed", "Walk without phones", "Stargazing", "Cooking class for two",
            "Try a new café", "Look at old photos together", "Ice cream in winter", "Hike with a summit snack"
        )
    )
    private val bucket = mapOf(
        "de" to listOf(
            "Zusammen verreisen, wohin wir noch nie waren", "Ein Wochenende im Nirgendwo", "Eine neue Sportart lernen", "Ein Konzert unserer Lieblingsband", "Den Sonnenaufgang auf einem Berg sehen",
            "Ein gemeinsames Fotobuch machen", "Einen Baum pflanzen", "Zusammen ein Instrument ausprobieren", "In einem Zelt schlafen", "Eine Fremdsprache zusammen lernen",
            "Ein Jahr lang jede Woche ein Date", "Ein Haustier aufnehmen"
        ),
        "en" to listOf(
            "Travel somewhere we have never been", "A weekend in the middle of nowhere", "Learn a new sport together", "See our favorite band live", "Watch a sunrise from a mountain",
            "Make a photo book together", "Plant a tree", "Try a musical instrument together", "Sleep in a tent", "Learn a language together",
            "A date every week for a year", "Adopt a pet"
        )
    )

    fun forKind(kind: String, language: String): List<String> {
        val src = when (kind) { "dates" -> dates; "bucket" -> bucket; else -> return emptyList() }
        return src[language] ?: src.getValue("en")
    }
}
