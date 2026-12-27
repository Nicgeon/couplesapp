package com.couplesapp.games

/** Wortlisten und Karten je Sprache für die Spiele. Neue Wörter anhängen, bestehende nicht ändern (laufende Spiele tragen ihre Wörter selbst im Zustand). */
internal object WordLists {
    /** Dinge, die sich auf einem Raster aus 16 × 16 Pixeln zeichnen und erkennen lassen. */
    val DRAW_DE = listOf(
        "Haus", "Baum", "Sonne", "Mond", "Stern", "Blume", "Herz", "Katze", "Hund", "Fisch", "Vogel", "Auto", "Fahrrad", "Schiff", "Flugzeug", "Kuchen",
        "Pizza", "Apfel", "Banane", "Eis", "Tasse", "Brille", "Schlüssel", "Regenschirm", "Kerze", "Geschenk", "Buch", "Uhr", "Telefon", "Krone", "Schnecke",
        "Pilz", "Wolke", "Berg", "Brücke", "Zelt", "Gitarre", "Schmetterling", "Spinne", "Elefant", "Pinguin", "Hase", "Schaf", "Kuh", "Schwein", "Rakete",
        "Leuchtturm", "Lampe", "Stuhl", "Bett"
    )
    val DRAW_EN = listOf(
        "house", "tree", "sun", "moon", "star", "flower", "heart", "cat", "dog", "fish", "bird", "car", "bicycle", "ship", "airplane", "cake",
        "pizza", "apple", "banana", "ice cream", "cup", "glasses", "key", "umbrella", "candle", "gift", "book", "clock", "phone", "crown", "snail",
        "mushroom", "cloud", "mountain", "bridge", "tent", "guitar", "butterfly", "spider", "elephant", "penguin", "rabbit", "sheep", "cow", "pig", "rocket",
        "lighthouse", "lamp", "chair", "bed"
    )

    /** Fünf Buchstaben in Großschrift; deutsche Wörter dürfen Ä, Ö und Ü tragen, nie ß. */
    val WORDLE_DE = (
        "LIEBE NACHT STERN WOLKE BLUME KATZE FISCH VOGEL TISCH STUHL BRIEF FEUER LICHT TRAUM REISE KÜCHE APFEL BIRNE ZEBRA PIRAT KRONE GLÜCK SCHAF PFERD " +
            "WIESE FLUSS REGEN BLITZ MUSIK STADT STEIN INSEL KERZE LAMPE DECKE SCHAL SOCKE HANDY PARTY TORTE HONIG MILCH SUPPE NUDEL PIZZA SALAT TOAST MÜTZE " +
            "SONNE WELLE KÜSSE FARBE TULPE LILIE SCHUH HOSEN JACKE KLEID SPIEL PLATZ STROM TIGER PANDA KOALA OTTER ROBBE ROSEN BÄUME STÜCK KÄFER"
        ).split(" ").distinct()
    val WORDLE_EN = (
        "HEART NIGHT STARS CLOUD HOUSE TABLE CHAIR BREAD APPLE GRAPE LEMON PEACH BERRY CANDY SUGAR HONEY SWEET DREAM BEACH OCEAN RIVER FIELD STONE SHELL LIGHT " +
            "MUSIC DANCE SMILE LAUGH HAPPY PARTY PIZZA PASTA SALAD TOAST WATER PLANT TIGER ZEBRA HORSE SHEEP MOUSE PANDA KOALA OTTER PIANO NOVEL STORY MOVIE " +
            "SHOES SOCKS SCARF JEANS WATCH PHONE CLOCK WORLD EARTH SUNNY WINDY STORM FROST GREEN BROWN WHITE BLACK ROSES LOVER ADORE BLISS CHEER"
        ).split(" ").distinct()

    val TRUTH_DE = listOf(
        "Was war dein erster Gedanke, als du mich zum ersten Mal gesehen hast?",
        "Welche kleine Angewohnheit von mir magst du am liebsten?",
        "Was war unser schönster gemeinsamer Moment bisher?",
        "Wovor hast du manchmal Angst, ohne es mir zu sagen?",
        "Was würdest du gern öfter mit mir machen?",
        "Welches Lied erinnert dich an uns?",
        "Was war das Mutigste, das du je getan hast?",
        "Worüber hast du dich in letzter Zeit heimlich gefreut?",
        "Welche Eigenschaft an dir soll ich ruhig öfter loben?",
        "Was ist dein Lieblingsplatz bei uns zu Hause und warum?",
        "Welches Geschenk von mir hat dich am meisten berührt?",
        "Was wünschst du dir für unser nächstes Jahr?",
        "Worüber könntest du mit mir stundenlang reden?",
        "Was war dein peinlichster Moment, über den du heute lachen kannst?",
        "Welche Reise würdest du morgen mit mir antreten?",
        "Was macht dich an einem schlechten Tag wieder froh?",
        "Wann hast du zuletzt an mich gedacht, ohne dass es einen Anlass gab?",
        "Was habe ich getan, das dir lange in Erinnerung geblieben ist?",
        "Welchen Film könntest du mit mir immer wieder schauen?",
        "Was ist ein Traum, den du noch niemandem erzählt hast?",
        "Was würdest du an unserem Alltag gern ändern?",
        "Welche drei Worte beschreiben uns am besten?",
        "Was war dein Eindruck von meiner Familie beim ersten Treffen?",
        "Was ist dir an uns wichtiger geworden, seit wir uns kennen?"
    )
    /** Dare-Karten, deren Text die andere Person nicht sehen darf, weil er die Lösung verrät (gleiche Nummer in DE und EN): „ich rate, was du mir auf den Rücken malst“. */
    val DARE_HIDDEN = setOf(9)
    val DARE_DE = listOf(
        "Gib mir eine Minute lang eine Schulter- oder Handmassage.",
        "Sag mir drei Dinge, die du an mir liebst, ohne zu überlegen.",
        "Tanze eine Minute zu einem Lied deiner Wahl, nur für mich.",
        "Mach ein Selfie von uns beiden mit dem albernsten Gesicht, das du kannst.",
        "Erzähl mir einen Witz und lach dabei nicht zuerst.",
        "Schreib mir einen kurzen Liebesbrief aus fünf Sätzen.",
        "Sing mir die erste Zeile unseres Lieds vor.",
        "Umarme mich für zehn Sekunden, ohne etwas zu sagen.",
        "Mach mir einen Tee oder Kaffee, wie ich ihn mag.",
        "Male mit dem Finger ein Herz auf meinen Rücken und ich rate, was es ist.",
        "Mach eine Imitation von mir, die ich erkennen soll.",
        "Erfinde einen neuen Spitznamen für mich und begründe ihn.",
        "Plane mit mir in zwei Minuten ein Date für nächste Woche.",
        "Sag den nächsten Satz im besten Filmtrailer-Ton.",
        "Gib mir einen Kuss auf die Stirn.",
        "Zeig mir das letzte Foto, das dich zum Lächeln gebracht hat.",
        "Mach zehn Sekunden lang den Pinguin-Gang durchs Zimmer.",
        "Lies mir etwas Schönes aus deiner Chatverlauf-Erinnerung vor.",
        "Halte meine Hand und sag mir, was du dir für heute Abend wünschst.",
        "Erzähl mir, was du an unserem ersten Date am schönsten fandest.",
        "Mach ein Foto von etwas, das dich heute an mich erinnert.",
        "Bring mir etwas Süßes oder etwas zum Knabbern.",
        "Sprich eine Minute lang nur flüsternd mit mir.",
        "Bau aus Kissen etwas, das wie ein Herz aussieht."
    )
    val TRUTH_EN = listOf(
        "What was your first thought when you saw me for the first time?",
        "Which little habit of mine do you like best?",
        "What has been our best moment together so far?",
        "What do you sometimes fear without telling me?",
        "What would you like to do with me more often?",
        "Which song reminds you of us?",
        "What is the bravest thing you have ever done?",
        "What have you been secretly happy about lately?",
        "Which quality of yours should I praise more often?",
        "What is your favourite spot at home and why?",
        "Which gift from me touched you the most?",
        "What do you wish for our next year?",
        "What could you talk to me about for hours?",
        "What was your most embarrassing moment that you can laugh about today?",
        "Which trip would you start with me tomorrow?",
        "What cheers you up on a bad day?",
        "When did you last think of me for no particular reason?",
        "What did I do that you have remembered for a long time?",
        "Which film could you watch with me again and again?",
        "What is a dream you have never told anyone?",
        "What would you like to change about our everyday life?",
        "Which three words describe us best?",
        "What was your impression of my family at the first meeting?",
        "What has become more important to you about us since we met?"
    )
    val DARE_EN = listOf(
        "Give me a shoulder or hand massage for one minute.",
        "Tell me three things you love about me without thinking.",
        "Dance for one minute to a song of your choice, just for me.",
        "Take a selfie of us with the silliest face you can make.",
        "Tell me a joke and do not be the first to laugh.",
        "Write me a short love letter of five sentences.",
        "Sing me the first line of our song.",
        "Hug me for ten seconds without saying anything.",
        "Make me a tea or coffee just the way I like it.",
        "Draw a heart on my back with your finger and I will guess what it is.",
        "Do an impression of me that I have to recognise.",
        "Invent a new nickname for me and explain it.",
        "Plan a date for next week with me in two minutes.",
        "Say the next sentence in your best movie-trailer voice.",
        "Give me a kiss on the forehead.",
        "Show me the last photo that made you smile.",
        "Walk like a penguin through the room for ten seconds.",
        "Read me something nice from a memory of our chats.",
        "Hold my hand and tell me what you wish for tonight.",
        "Tell me what you liked most about our first date.",
        "Take a photo of something that reminds you of me today.",
        "Bring me something sweet or something to nibble.",
        "Only whisper to me for one minute.",
        "Build something from pillows that looks like a heart."
    )
}
