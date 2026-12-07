package com.couplesapp.routes

/**
 * Der Katalog der Abenteuer-Karten (Roadmap Punkt 23): neue gemeinsame Erlebnisse im echten Leben, je Karte Art, Dauer, Kosten und Text in Deutsch
 * und Englisch an derselben Stelle. Kennungen bleiben für immer gleich (sie stehen in der Datenbank); neue Karten nur anhängen, nie umnummerieren.
 * Arten: `learn` Neues lernen, `outdoor` Draußen, `cook` Kochen, `culture` Kultur, `thrill` Kleiner Nervenkitzel, `home` Zu Hause.
 * Dauer: `short` (ein, zwei Stunden), `half` (halber Tag), `day` (ganzer Tag). Kosten: `free` (nichts), `low` (wenig), `some` (etwas).
 */
object AdventureCatalog {
    data class Text(val title: String, val line: String)
    data class Card(val key: String, val category: String, val duration: String, val cost: String, val de: Text, val en: Text) {
        fun text(language: String): Text = if (language == "de") de else en
    }

    private fun c(key: String, duration: String, cost: String, deTitle: String, deLine: String, enTitle: String, enLine: String) =
        Card(key, key.substringBefore('-'), duration, cost, Text(deTitle, deLine), Text(enTitle, enLine))

    val CARDS: List<Card> = listOf(
        // Neues lernen
        c("learn-1", "short", "some", "Ein Tanzkurs zum Ausprobieren", "Eine Schnupperstunde Salsa, Swing oder Tango. Niemand muss es können.",
            "Try a dance class", "A taster class in salsa, swing or tango. Nobody needs to be good at it."),
        c("learn-2", "short", "free", "Zehn Wörter einer neuen Sprache", "Sucht euch eine Sprache aus, die keiner von euch spricht, und lernt zehn Wörter, die ihr euch heimlich sagen könnt.",
            "Ten words in a new language", "Pick a language neither of you speaks and learn ten words you can secretly say to each other."),
        c("learn-3", "short", "free", "Sternbilder finden", "Mit einer Sternkarte oder App drei Sternbilder finden und euch merken.",
            "Find the constellations", "Use a star map or an app to find three constellations and remember them."),
        c("learn-4", "short", "low", "Ein Instrument ausprobieren", "Ukulele, Trommel oder Klavier: eine Stunde im Musikladen oder bei Freunden.",
            "Try an instrument", "Ukulele, drums or piano: an hour in a music shop or at a friend's place."),
        c("learn-5", "day", "some", "Ein Erste-Hilfe-Kurs", "Ein Tag, der sich gut anfühlt: Danach wisst ihr beide, was zu tun ist.",
            "A first aid course", "A day that feels good: afterwards you both know what to do."),
        c("learn-6", "short", "free", "Zeichnen nach Anleitung", "Eine Anleitung, zwei Blätter, kein Vergleich. Hängt die Bilder danach nebeneinander auf.",
            "Draw along a tutorial", "One tutorial, two sheets of paper, no comparing. Hang the pictures side by side afterwards."),
        c("learn-7", "short", "free", "Ein Abend mit Knoten", "Lernt mit einem Stück Seil fünf Knoten, die man wirklich braucht.",
            "An evening of knots", "Use a piece of rope to learn five knots you will actually need."),
        c("learn-8", "half", "some", "Töpfern", "Ein Abend an der Drehscheibe. Krumme Tassen zählen doppelt.",
            "Pottery class", "An evening at the potter's wheel. Wonky mugs count double."),
        c("learn-9", "short", "free", "Ein Foto-Spiel", "Sucht euch ein Thema (Spiegelungen, Schatten, Hände) und macht je zehn Bilder dazu.",
            "A photo game", "Pick a theme (reflections, shadows, hands) and take ten pictures each."),
        c("learn-10", "short", "free", "Einander etwas beibringen", "Jede Person zeigt der anderen eine halbe Stunde lang etwas, das sie gut kann.",
            "Teach each other something", "Each of you spends half an hour showing the other something you are good at."),
        c("learn-11", "short", "low", "Ein Vortrag über etwas Neues", "Eine Abendvorlesung, ein Science-Slam oder ein Vortrag in der Bücherei über etwas, wovon ihr keine Ahnung habt.",
            "A talk about something new", "An evening lecture, a science slam or a library talk about something you know nothing about."),
        c("learn-12", "short", "free", "Ein paar Gebärden", "Lernt zusammen, euch in Gebärdensprache zu begrüßen und „Ich hab dich gern“ zu sagen.",
            "A few signs", "Learn together how to say hello and \"I like you\" in sign language."),

        // Draußen
        c("outdoor-1", "half", "free", "Sonnenaufgang von oben", "Weckt euch früh, nehmt Thermoskanne und Decke mit und sucht euch einen Hügel.",
            "Sunrise from up high", "Get up early, bring a flask and a blanket, and find yourselves a hill."),
        c("outdoor-2", "short", "free", "Nachtwanderung mit Stirnlampe", "Ein bekannter Weg fühlt sich im Dunkeln ganz neu an.",
            "Night hike with headlamps", "A familiar path feels completely new in the dark."),
        c("outdoor-3", "half", "low", "Picknick an einem neuen Ort", "Fahrt bis zu einer Haltestelle, an der ihr noch nie ausgestiegen seid.",
            "Picnic somewhere new", "Ride to a stop where you have never got off before."),
        c("outdoor-4", "half", "some", "Paddeln", "Ein Kanu oder Stand-up-Paddle leihen und eine Stunde auf dem Wasser sein.",
            "Go paddling", "Rent a canoe or a paddleboard and spend an hour on the water."),
        c("outdoor-5", "half", "low", "Kräuter sammeln mit Führung", "Mit jemandem, der sich auskennt; gegessen wird nur, was sicher ist.",
            "A guided foraging walk", "With someone who knows their stuff; you only eat what is safe."),
        c("outdoor-6", "half", "free", "Radtour ohne Ziel", "An jeder Kreuzung entscheidet abwechselnd jemand. Zurück geht es mit der Bahn.",
            "A bike ride without a plan", "Take turns deciding at every junction. Come back by train."),
        c("outdoor-7", "half", "free", "Sterne ohne Stadtlicht", "Fahrt raus, legt euch auf eine Decke und zählt Sternschnuppen.",
            "Stars away from the city lights", "Drive out, lie down on a blanket and count shooting stars."),
        c("outdoor-8", "short", "free", "Im Regen spazieren", "Mit Gummistiefeln absichtlich durch die Pfützen. Danach heißer Kakao.",
            "A walk in the rain", "Wellies on and straight through the puddles. Hot cocoa afterwards."),
        c("outdoor-9", "day", "low", "Eine Nacht im Zelt", "Ein Campingplatz in der Nähe genügt, oder sogar der Garten von Freunden.",
            "A night in a tent", "A campsite nearby is enough, or even a friend's garden."),
        c("outdoor-10", "short", "free", "Euer Ort von oben", "Ein Kirchturm, ein Aussichtsturm oder ein Parkhausdach: Findet euer Zuhause von oben.",
            "Your town from above", "A church tower, a lookout or a car park roof: spot your home from above."),
        c("outdoor-11", "half", "free", "Geocaching", "Sucht zusammen drei versteckte Dosen in eurer Gegend.",
            "Geocaching", "Find three hidden caches in your area together."),
        c("outdoor-12", "short", "free", "Ein Baum für euch", "Sucht euch im Park einen Baum aus und besucht ihn in jeder Jahreszeit.",
            "A tree of your own", "Pick a tree in the park and visit it in every season."),

        // Kochen
        c("cook-1", "short", "low", "Sushi selbst rollen", "Reis, Nori und was der Kühlschrank hergibt. Wer rollt die schönste Rolle?",
            "Roll your own sushi", "Rice, nori and whatever the fridge has to offer. Who rolls the prettiest roll?"),
        c("cook-2", "short", "low", "Ein Gericht aus der Kindheit", "Jede Person kocht der anderen ein Essen, das sie an früher erinnert, und erzählt dazu.",
            "A dish from childhood", "Each of you cooks a meal that reminds you of growing up, and tells the story behind it."),
        c("cook-3", "half", "low", "Brot backen", "Ein einfacher Teig, viel Warten, ein warmes Brot. Die Kruste gehört der Person, die geknetet hat.",
            "Bake bread", "A simple dough, lots of waiting, a warm loaf. The crust goes to whoever did the kneading."),
        c("cook-4", "short", "low", "Ein Land, das ihr nicht kennt", "Schlagt den Atlas blind auf und kocht ein Gericht aus dem Land, auf dem euer Finger landet.",
            "A country you don't know", "Open an atlas blindly and cook a dish from wherever your finger lands."),
        c("cook-5", "short", "low", "Blind verkosten", "Fünf Sorten Schokolade, Käse oder Äpfel; mit verbundenen Augen raten.",
            "A blind tasting", "Five kinds of chocolate, cheese or apples; guess with your eyes covered."),
        c("cook-6", "short", "low", "Pasta von Hand", "Mehl, Eier, ein Nudelholz. Die Form ist egal.",
            "Pasta by hand", "Flour, eggs, a rolling pin. The shape doesn't matter."),
        c("cook-7", "half", "some", "Ein Kochkurs zu zweit", "Ein Abend, an dem jemand anderes sagt, was zu tun ist.",
            "A cooking class for two", "An evening where someone else tells you what to do."),
        c("cook-8", "short", "low", "Frühstück vom Markt", "Geht früh auf den Wochenmarkt und kauft nur, was ihr noch nie probiert habt.",
            "Breakfast from the market", "Go to the market early and only buy things you have never tried."),
        c("cook-9", "short", "low", "Eis selbst machen", "Mit Gefrierbeutel und Salz, oder mit einer geliehenen Maschine.",
            "Homemade ice cream", "With a freezer bag and salt, or with a borrowed machine."),
        c("cook-10", "half", "some", "Ein Menü in drei Gängen", "Jede Person übernimmt einen Gang, den dritten erfindet ihr zusammen.",
            "A three-course menu", "Each of you takes one course, and you invent the third together."),
        c("cook-11", "short", "low", "Etwas fermentieren", "Sauerkraut, Kimchi oder Limo: ein Glas, das ihr zusammen ansetzt und in zwei Wochen öffnet.",
            "Ferment something", "Sauerkraut, kimchi or soda: a jar you start together and open in two weeks."),
        c("cook-12", "short", "low", "Frühstück im Bett, aber richtig", "Mit Tablett, Blume und allem, was dazugehört; abwechselnd füreinander.",
            "Breakfast in bed, done properly", "With a tray, a flower and everything that goes with it; take turns."),

        // Kultur
        c("culture-1", "short", "some", "Ein Konzert, das keiner kennt", "Eine Band, von der ihr noch nie gehört habt, in einem kleinen Club.",
            "A concert nobody knows", "A band you have never heard of, in a small club."),
        c("culture-2", "short", "low", "Ein Museum mit Führung", "Eine Führung erzählt die Geschichten, an denen man sonst vorbeiläuft.",
            "A guided museum tour", "A guide tells the stories you would otherwise walk past."),
        c("culture-3", "short", "some", "Theater oder Kleinkunst", "Ein Abend auf den billigen Plätzen ist genauso schön.",
            "Theatre or cabaret", "An evening in the cheap seats is just as lovely."),
        c("culture-4", "short", "low", "Ein Film in Originalsprache", "In einer Sprache, die keiner von euch spricht, mit Untertiteln.",
            "A film in its original language", "In a language neither of you speaks, with subtitles."),
        c("culture-5", "short", "low", "Eine Lesung", "In einer Buchhandlung oder Bücherei. Danach sucht jede Person der anderen ein Buch aus.",
            "A reading", "At a bookshop or library. Afterwards each of you picks a book for the other."),
        c("culture-6", "half", "free", "Ein Viertel, das ihr nicht kennt", "Lauft eine Stunde ohne Karte und setzt euch in das erste Café, das euch gefällt.",
            "A neighbourhood you don't know", "Walk for an hour without a map and sit down in the first café you like."),
        c("culture-7", "short", "low", "Kino unter freiem Himmel", "Decke, Snacks und ein Film unter den Sternen.",
            "Open-air cinema", "A blanket, snacks and a film under the stars."),
        c("culture-8", "short", "free", "Ein offener Chor", "Viele Städte haben Chöre, bei denen man einfach mitsingt.",
            "A drop-in choir", "Many towns have choirs where you can simply join in and sing."),
        c("culture-9", "short", "free", "Eine Ausstellungseröffnung", "Kunst ansehen und euch zu jedem Bild eine Geschichte ausdenken.",
            "A gallery opening", "Look at the art and make up a story for every picture."),
        c("culture-10", "half", "low", "Touristen in der eigenen Stadt", "Macht die Stadtführung, die ihr nie gemacht habt, weil ihr hier wohnt.",
            "Tourists in your own town", "Take the city tour you never took because you live here."),
        c("culture-11", "short", "low", "Ein Poetry-Slam", "Ihr seid die Jury: Verteilt am Ende eure eigenen Punkte.",
            "A poetry slam", "You are the jury: hand out your own scores at the end."),
        c("culture-12", "short", "free", "Bücher nach dem Umschlag", "In der Bücherei sucht jede Person ein Buch für die andere aus, nur nach dem Umschlag.",
            "Judge a book by its cover", "At the library each of you picks a book for the other, judging only by the cover."),

        // Kleiner Nervenkitzel
        c("thrill-1", "short", "some", "Zusammen bouldern", "Eine Schnupperstunde in der Kletterhalle. Schuhe gibt es dort, Mut bringt ihr mit.",
            "Go bouldering together", "A taster hour at the climbing gym. They have the shoes, you bring the courage."),
        c("thrill-2", "short", "some", "Ein Escape Room", "Eine Stunde, ein Rätsel, ihr zwei gegen die Uhr.",
            "An escape room", "One hour, one puzzle, the two of you against the clock."),
        c("thrill-3", "half", "some", "Hochseilgarten", "Gesichert und trotzdem wackelig. Wer sich zuerst traut, sucht danach das Eis aus.",
            "A high ropes course", "Clipped in and still wobbly. Whoever dares first picks the ice cream afterwards."),
        c("thrill-4", "short", "low", "Karaoke im Duett", "Ein Lied, das keiner von euch kann.",
            "Karaoke duet", "A song neither of you knows."),
        c("thrill-5", "short", "free", "Ein Sprung ins kalte Wasser", "Ein See im Herbst oder eine kalte Dusche. Kurz, laut, gut.",
            "A cold plunge", "A lake in autumn or a cold shower. Short, loud, good."),
        c("thrill-6", "day", "some", "Achterbahn fahren", "Ein Freizeitpark oder die Kirmes in der Nähe; ihr sitzt ganz vorn.",
            "Ride a roller coaster", "A theme park or a funfair nearby; you sit right at the front."),
        c("thrill-7", "short", "low", "Improtheater zum Mitmachen", "Ein Schnupperkurs, bei dem nichts falsch sein kann.",
            "An improv class", "A taster class where nothing can go wrong."),
        c("thrill-8", "day", "low", "Eine Fahrt ins Blaue", "Nehmt den nächsten Zug, der abfährt, und steigt nach einer Stunde aus.",
            "A trip into the blue", "Take the next train that leaves and get off after an hour."),
        c("thrill-9", "half", "some", "Ein Spaßlauf mit Schlamm", "Ein kurzer Hindernislauf; ihr lauft zusammen ins Ziel.",
            "A muddy fun run", "A short obstacle run; you cross the finish line together."),
        c("thrill-10", "short", "low", "Eine Stufe schärfer", "Eine Chili-Stufe höher als sonst; die Milch steht bereit.",
            "One notch spicier", "One chilli level hotter than usual; the milk is ready."),
        c("thrill-11", "short", "low", "Trampolinhalle", "Eine Stunde springen wie mit zehn.",
            "Trampoline park", "An hour of jumping like you are ten."),
        c("thrill-12", "half", "free", "Ein Tag zum Jasagen", "Einen halben Tag sagt ihr zu jedem Vorschlag des anderen Ja, mit Grenzen, die ihr vorher festlegt.",
            "A yes day", "For half a day you say yes to every suggestion of the other, within limits you agree on first."),

        // Zu Hause
        c("home-1", "short", "free", "Ein Abend ohne Strom", "Kerzen, ein Brettspiel und Geschichten von früher.",
            "An evening without power", "Candles, a board game and stories from the old days."),
        c("home-2", "short", "free", "Eine Höhle aus Decken", "Mit Stühlen, Decken und Lichterkette; drinnen läuft ein Film.",
            "A blanket fort", "With chairs, blankets and fairy lights; a film plays inside."),
        c("home-3", "short", "low", "Ein Puzzle mit 1000 Teilen", "Über ein paar Abende verteilt, mit Musik.",
            "A 1000-piece puzzle", "Spread over a few evenings, with music."),
        c("home-4", "short", "low", "Kino im Wohnzimmer", "Eintrittskarten basteln, Popcorn machen, Licht aus.",
            "Cinema in the living room", "Make tickets, pop some popcorn, lights off."),
        c("home-5", "short", "free", "Briefe an euch in zehn Jahren", "Jede Person schreibt einen; ihr versiegelt beide und legt sie weg.",
            "Letters to yourselves in ten years", "Each of you writes one; seal both and put them away."),
        c("home-6", "short", "free", "Ein Zimmer umstellen", "Eine Stunde, ein Zimmer, alles darf anders werden.",
            "Rearrange a room", "One hour, one room, everything may change."),
        c("home-7", "short", "low", "Ein Abend wie im Spa", "Gesichtsmasken, Fußbad, ruhige Musik.",
            "A spa evening", "Face masks, a foot bath, quiet music."),
        c("home-8", "short", "low", "Ein Fotoalbum", "Sucht zwanzig Bilder aus diesem Jahr aus und klebt sie ein.",
            "A photo album", "Pick twenty pictures from this year and stick them in."),
        c("home-9", "short", "low", "Ein neues Brettspiel", "Leiht euch ein Spiel, das ihr noch nie gespielt habt.",
            "A new board game", "Borrow a game you have never played."),
        c("home-10", "short", "low", "Pflanzen umtopfen", "Mit Erde, Musik und einem Namen für jede Pflanze.",
            "Repot your plants", "With soil, music and a name for every plant."),
        c("home-11", "short", "low", "Ein Hörbuch zu zweit", "Eine Geschichte, die ihr nur zusammen weiterhört.",
            "An audiobook for two", "A story you only ever listen to together."),
        c("home-12", "short", "free", "Euer Lied für jedes Jahr", "Macht zusammen eine Liste mit einem Lied für jedes Jahr, das ihr euch kennt.",
            "A song for every year", "Make a playlist together with one song for every year you have known each other.")
    )

    private val byKey: Map<String, Card> = CARDS.associateBy { it.key }

    fun card(key: String?): Card? = key?.let { byKey[it] }
}
