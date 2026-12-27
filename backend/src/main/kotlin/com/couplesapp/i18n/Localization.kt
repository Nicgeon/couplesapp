package com.couplesapp.i18n

import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import com.couplesapp.models.ErrorResponse

/**
 * Sprache einer Anfrage aus `Accept-Language`. Unterstützt werden "de" und "en";
 * ohne Header (ältere App-Versionen, Tests) bleibt es bei Deutsch, unbekannte Sprachen bekommen Englisch.
 * Weitere Sprachen: Code in [SUPPORTED] aufnehmen und in [Texts] ergänzen.
 */
object Localization {
    const val DEFAULT = "de"
    const val FALLBACK = "en"
    val SUPPORTED = listOf("de", "en")

    fun languageOf(call: ApplicationCall): String = parse(call.request.header("Accept-Language"))

    fun parse(header: String?): String {
        if (header.isNullOrBlank()) return DEFAULT
        val preferred = header.split(',')
            .map { it.trim() }
            .mapNotNull { part ->
                val tag = part.substringBefore(';').trim().lowercase().substringBefore('-')
                val q = part.substringAfter(";q=", "1").trim().toDoubleOrNull() ?: 1.0
                if (tag.isEmpty() || tag == "*") null else tag to q
            }
            .sortedByDescending { it.second }
            .map { it.first }
        return preferred.firstOrNull { it in SUPPORTED } ?: if (preferred.isEmpty()) DEFAULT else FALLBACK
    }
}

/** Übersetzungen der Fehlermeldungen. Schlüssel ist der deutsche Text (die Quelle in den Routen). */
object Texts {
    private val exact: Map<String, Map<String, String>> = mapOf(
        "en" to mapOf(
            "Interner Serverfehler" to "Internal server error",
            "Ungültige Anfrage" to "Invalid request",
            "Ungültige Antwort" to "Invalid answer",
            "Ungültige Woche" to "Invalid week",
            "Du brauchst einen verknüpften Partner für gemeinsame Listen" to "You need a linked partner for shared lists",
            "Du brauchst einen verknüpften Partner für Berührungen" to "You need a linked partner for touches",
            "Unbekannte Berührung" to "Unknown touch",
            "Liste nicht gefunden" to "List not found",
            "Eintrag nicht gefunden" to "Item not found",
            "Ungültige Liste" to "Invalid list",
            "Ungültiger Eintrag" to "Invalid item",
            "Ihr habt schon 20 Listen. Löscht zuerst eine." to "You already have 20 lists. Delete one first.",
            "Diese Liste ist voll (300 Punkte)." to "This list is full (300 items).",
            "Das ist ein Wunsch deines Partners" to "That is your partner's wish",
            "Das kannst du nicht reservieren" to "You can't reserve that",
            "Schon reserviert" to "Already reserved",
            "Du brauchst einen verknüpften Partner für den Wochenrückblick" to "You need a linked partner for the weekly review",
            "Ihr habt schon 50 eigene Quizze. Löscht zuerst eins." to "You already have 50 custom quizzes. Delete one first.",
            "Jede Antwortmöglichkeit darf höchstens 200 Zeichen lang sein" to "Each answer option can be at most 200 characters long",
            "Anfrage ist zu groß" to "Request is too large",
            "Antwort zu groß" to "Response too large",
            "Album konnte nicht angelegt werden" to "The album could not be created",
            "Kein Foto übermittelt" to "No photo was sent",
            "Das Foto ist zu groß (höchstens 15 MB)" to "The photo is too large (15 MB at most)",
            "Dieses Bild kann nicht verwendet werden (nur JPEG oder PNG, nicht zu groß)" to "This image can't be used (JPEG or PNG only, not too large)",
            "Euer Speicher für Fotos ist voll" to "Your photo storage is full",
            "Noch keine Stimmung gesetzt" to "No mood set yet",
            "Kein Partner verknüpft" to "No partner linked",
            "Du brauchst einen verknüpften Partner für Punkte" to "You need a linked partner for points",
            "Du brauchst einen verknüpften Partner für das Zuhause" to "You need a linked partner for your home",
            "Ungültige Art der Buchung" to "Invalid kind of booking",
            "Die Punkte müssen zwischen 1 und 100 liegen" to "The points must be between 1 and 100",
            "Der Grund darf höchstens 60 Zeichen lang sein" to "The reason can be at most 60 characters long",
            "Ungültige Wiedergutmachung" to "Invalid amends",
            "Die Frage muss zwischen 1 und 200 Zeichen lang sein" to "The question must be between 1 and 200 characters long",
            "Du hast schon 5 Fragen vorbereitet. Warte, bis eine gestellt wurde." to "You already have 5 questions prepared. Wait until one has been asked.",
            "Frage nicht gefunden" to "Question not found",
            "Du brauchst einen verknüpften Partner für die Erinnerungen" to "You need a linked partner for memories",
            "Du brauchst einen verknüpften Partner für den Stimmungsverlauf" to "You need a linked partner for the mood history",
            "Du brauchst einen verknüpften Partner für Minispiele" to "You need a linked partner for mini games",
            "Spiel nicht gefunden" to "Game not found",
            "Unbekanntes Spiel" to "Unknown game",
            "Es laufen schon zu viele Spiele. Beendet zuerst eins." to "Too many games are running. Finish one first.",
            "Von diesem Spiel läuft schon eins oder wartet auf Antwort" to "A game of this kind is already running or waiting for an answer",
            "Die Einladung gilt nur für die eingeladene Person" to "The invitation is only for the invited person",
            "Das Spiel läuft schon oder ist vorbei" to "The game is already running or over",
            "Das Spiel läuft nicht (mehr)" to "The game is not running (any more)",
            "Du bist gerade nicht dran" to "It is not your turn",
            "Ungültiger Zug" to "Invalid move",
            "Ungültiger Spielstand" to "Invalid game state",
            "Das Feld ist schon belegt" to "That square is already taken",
            "Die Spalte ist voll" to "That column is full",
            "Die Flotten stehen schon" to "The fleets are already set",
            "Erst müssen beide ihre Flotte festlegen" to "Both of you have to set your fleets first",
            "Deine Flotte steht schon" to "Your fleet is already set",
            "Ungültige Flotte" to "Invalid fleet",
            "Dorthin hast du schon geschossen" to "You have already fired there",
            "Diese Karte ist schon gefunden" to "That card has already been found",
            "Diese Karte ist schon aufgedeckt" to "That card is already face up",
            "Das Bild ist zu leer oder ungültig" to "The picture is too empty or invalid",
            "Das Wort braucht genau fünf Buchstaben" to "The word needs exactly five letters",
            "Du hast schon alle Versuche gebraucht" to "You have used all your guesses",
            "Du hast schon gewählt" to "You have already chosen",
            "Erst eine Karte ziehen" to "Draw a card first",
            "Du hast schon dreimal übersprungen" to "You have already skipped three times",
            "Du hast schon geantwortet" to "You have already answered",
            "Ungültige Antworten" to "Invalid answers",
            "Diese Partie läuft nach den alten Regeln nicht weiter. Entfernt sie und startet eine neue." to "This game can't continue under the old rules. Remove it and start a new one.",
            "Du brauchst einen verknüpften Partner für gemeinsame Erinnerungen" to "You need a linked partner for shared memories",
            "API-Schlüssel fehlt" to "API key missing",
            "Album nicht gefunden" to "Album not found",
            "type muss own oder immich sein" to "type must be own or immich",
            "Es gibt keinen offenen Vorschlag" to "There is no open proposal",
            "Deinen eigenen Vorschlag muss die andere Person annehmen" to "The other person has to accept your own proposal",
            "Heute sind keine weiteren Buchungen mehr möglich" to "No more bookings are possible today",
            "Es sind schon zu viele Wiedergutmachungen offen" to "There are already too many open amends",
            "Es gibt nichts zurückzunehmen" to "There is nothing to take back",
            "Wiedergutmachung nicht gefunden" to "Amends not found",
            "Das ist gerade nicht möglich" to "That isn't possible right now",
            "Der Titel darf nicht leer sein und höchstens 40 Zeichen haben" to "The title can't be empty and can be at most 40 characters long",
            "Der Preis muss zwischen 5 und 500 Punkten liegen" to "The price must be between 5 and 500 points",
            "Du hast schon 12 Angebote" to "You already have 12 offers",
            "Angebot nicht gefunden" to "Offer not found",
            "Dein eigenes Angebot kannst du nicht kaufen" to "You can't buy your own offer",
            "Zu wenig Punkte" to "Not enough points",
            "Kauf nicht gefunden" to "Purchase not found",
            "Dieses Zubehör gibt es nicht" to "This accessory doesn't exist",
            "Dieses Zubehör habt ihr schon" to "You already have this accessory",
            "Diese Rubrik gibt es nicht" to "This category doesn't exist",
            "Das gehört euch noch nicht" to "You don't own that yet",
            "Dafür liegt schon eine Überraschung im Zimmer" to "There is already a surprise for that in the room",
            "Es liegen schon zu viele Überraschungen im Zimmer" to "There are already too many surprises in the room",
            "Überraschung nicht gefunden" to "Surprise not found",
            "Diese Funktion gibt es nicht mehr. Bitte aktualisiere die App." to "This feature no longer exists. Please update the app.",
            "Keine App-Version auf dem Server" to "No app version on the server",
            "Du brauchst einen verknüpften Partner für die Pinnwand" to "You need a linked partner for the pinboard",
            "Ungültiger Traum" to "Invalid dream",
            "Traum nicht gefunden" to "Dream not found",
            "Gerade ist kein Jahresgespräch dran" to "There is no yearly talk due right now",
            "Du brauchst einen verknüpften Partner für das Wochengespräch" to "You need a linked partner for the weekly talk",
            "Du brauchst einen verknüpften Partner für die Abenteuer" to "You need a linked partner for adventures",
            "Du brauchst einen verknüpften Partner für das Dankbarkeitsglas" to "You need a linked partner for the gratitude jar",
            "Unbekannte Farbe" to "Unknown colour",
            "Zettel nicht gefunden" to "Note not found",
            "Du brauchst einen verknüpften Partner für gute Nachrichten" to "You need a linked partner for good news",
            "Nachricht nicht gefunden" to "Message not found",
            "Video nicht gefunden" to "Video not found",
            "Diese Nachricht hast du selbst geschrieben" to "You wrote this message yourself",
            "Du hast schon geantwortet" to "You have already replied",
            "Das Video ist nicht mehr da" to "The video is no longer available",
            "Du brauchst einen verknüpften Partner für die Streithilfe" to "You need a linked partner for quarrel help",
            "Eine Auszeit dauert 20, 25 oder 30 Minuten" to "A time-out lasts 20, 25 or 30 minutes",
            "Satz nicht gefunden" to "Message not found",
            "Diesen Satz hast du selbst geschickt" to "You sent this message yourself",
            "Unbekannte Antwort" to "Unknown reply",
            "Auf diesen Satz kannst du nicht mehr antworten" to "You can no longer reply to this message",
            "Das Video ist zu groß (höchstens 12 MB)" to "The video is too large (at most 12 MB)",
            "Das ist kein lesbares MP4-Video" to "This is not a readable MP4 video",
            "Euer Speicher ist voll" to "Your storage is full",
            "Unbekannte Stimmung" to "Unknown mood",
            "Du brauchst einen verknüpften Partner für Gesten" to "You need a linked partner for gestures",
            "Unbekannte Geste" to "Unknown gesture",
            "Geste nicht gefunden" to "Gesture not found",
            "Du brauchst einen verknüpften Partner für Zusammen offline" to "You need a linked partner for Offline together",
            "Zusammen offline dauert 30, 60 oder 90 Minuten" to "Offline together lasts 30, 60 or 90 minutes",
            "Ihr seid schon offline" to "You are already offline",
            "Es wartet schon eine Frage auf eine Antwort" to "A request is already waiting for an answer",
            "Diese Offline-Zeit gibt es nicht" to "This offline time doesn't exist",
            "Deine eigene Frage nimmt die andere Person an" to "Your own request is for the other person to accept",
            "Diese Frage ist nicht mehr offen" to "This request is no longer open",
            "Auf deine eigene Frage kannst du nicht antworten" to "You can't answer your own question",
            "Ungültige Angabe, was hilft" to "Invalid choice of what helps",
            "Unbekannte Reaktion" to "Unknown reaction",
            "Reagieren geht erst, wenn ihr beide geantwortet habt" to "You can react once you have both answered",
            "Diesen Tag gibt es nicht" to "This day does not exist",
            "Diesen Zettel hast du selbst geschrieben" to "You wrote this note yourself",
            "Dieser Zettel ist schon aufgefaltet" to "This note has already been unfolded",
            "Abenteuer nicht gefunden" to "Adventure not found",
            "Diese Karte gibt es nicht" to "This card doesn't exist",
            "Ungültige Karte" to "Invalid card",
            "Diese Karte habt ihr schon" to "You already have this card",
            "Das geht in diesem Stand nicht" to "That isn't possible right now",
            "Einen eigenen Vorschlag nimmt die andere Person an" to "Your own suggestion is for the other person to accept",
            "Dieses Wochengespräch ist gerade nicht offen" to "This weekly talk isn't open right now",
            "Höchstens drei Dinge" to "Three things at most",
            "Eure Briefe sind schon offen" to "Your letters are already open",
            "Schreib mindestens ein Ding, das du geschätzt hast" to "Write at least one thing you appreciated",
            "Diesen Traum habt ihr schon erlebt" to "You have already lived this dream",
            "Ungültiges Foto" to "Invalid photo",
            "Ziel nicht gefunden" to "Goal not found",
            "Unbekannte Reaktion" to "Unknown reaction",
            "Dein eigenes Ziel feuert die andere Person an" to "Your partner cheers on your own goals",
            "Wunsch nicht gefunden" to "Wish not found",
            "Deinen eigenen Wunsch erfüllt die andere Person" to "Your own wish is for the other person to fulfil",
            "Dieser Wunsch ist schon erfüllt" to "This wish has already been fulfilled",
            "Der Gruß darf höchstens 60 Zeichen haben" to "The greeting can be at most 60 characters long",
            "Nicht gefunden" to "Not found",
            "Der Spitzname darf höchstens 24 Zeichen lang sein" to "A nickname can be at most 24 characters long",
            "Ungültige Sprache" to "Invalid language",
            "Partner hat noch keine Stimmung gesetzt" to "Your partner hasn't set a mood yet",
            "Die Gutschein-Anbindung ist auf diesem Server nicht eingerichtet" to "Voucher integration is not set up on this server",
            "Du brauchst einen verknüpften Partner für gemeinsame Gutscheine" to "You need a linked partner for shared vouchers",
            "Anzeigename muss zwischen 1 und 100 Zeichen lang sein" to "Display name must be between 1 and 100 characters",
            "Neues Passwort muss mindestens 8 Zeichen lang sein" to "New password must be at least 8 characters",
            "Aktuelles Passwort ist falsch" to "Current password is wrong",
            "Konto nicht gefunden" to "Account not found",
            "Passwort ist falsch" to "Password is wrong",
            "Der Export ist gerade ausgelastet. Bitte in ein paar Minuten erneut versuchen." to "The export is busy right now. Please try again in a few minutes.",
            "Du hast bereits einen verknüpften Partner" to "You already have a linked partner",
            "Code ungültig oder abgelaufen" to "Code invalid or expired",
            "Du kannst nicht deinen eigenen Code einlösen" to "You can't redeem your own code",
            "Der Ersteller dieses Codes hat bereits einen Partner" to "The creator of this code already has a partner",
            "Du oder dein Partner seid in der Zwischenzeit bereits verknüpft worden" to "You or your partner have been linked in the meantime",
            "Datum muss im Format JJJJ-MM-TT sein" to "Date must be in the format YYYY-MM-DD",
            "Ungültige E-Mail oder Passwort zu kurz (mindestens 8 Zeichen)" to "Invalid email or password too short (at least 8 characters)",
            "Diese E-Mail ist bereits registriert" to "This email is already registered",
            "Die Registrierung ist auf diesem Server geschlossen" to "Registration is closed on this server",
            "E-Mail oder Passwort falsch" to "Email or password wrong",
            "Nicht gefunden." to "Not found.",
            "deviceId ist ungültig." to "deviceId is invalid.",
            "Zu viele Registrierungen. Bitte später erneut versuchen." to "Too many registrations. Please try again later.",
            "keys ist ungültig (erwartet p256dh: 65 Byte, auth: 16 Byte, base64url)." to "keys is invalid (expected p256dh: 65 bytes, auth: 16 bytes, base64url).",
            "FCM ist auf diesem Server nicht eingerichtet." to "FCM is not set up on this server.",
            "Das FCM-Token ist ungültig." to "The FCM token is invalid.",
            "type muss unifiedpush oder fcm sein." to "type must be unifiedpush or fcm.",
            "Ungültige Pack-Id" to "Invalid pack id",
            "Paket nicht gefunden" to "Pack not found",
            "Ungültige Frage-Id" to "Invalid question id",
            "Frage nicht gefunden" to "Question not found",
            "Du brauchst einen verknüpften Partner, um ein eigenes Quiz zu erstellen" to "You need a linked partner to create a custom quiz",
            "Titel muss zwischen 1 und 200 Zeichen lang sein" to "Title must be between 1 and 200 characters",
            "Beschreibung darf höchstens 500 Zeichen lang sein" to "Description may be at most 500 characters",
            "Ein Quiz braucht 1 bis 50 Fragen" to "A quiz needs 1 to 50 questions",
            "Jede Frage braucht einen Text (max. 500 Zeichen)" to "Every question needs a text (max. 500 characters)",
            "Jede Frage braucht 2 bis 6 Antwortmöglichkeiten" to "Every question needs 2 to 6 answer options",
            "Du brauchst einen verknüpften Partner für ein gemeinsames Haustier" to "You need a linked partner for a shared pet",
            "Noch nicht wieder hungrig - später nochmal versuchen" to "Not hungry again yet - try again later",
            "Noch nicht wieder spiellustig - später nochmal versuchen" to "Not in the mood to play again yet - try again later",
            "Noch nicht wieder kuschelbedürftig - später nochmal versuchen" to "Not in need of cuddles again yet - try again later",
            "Name muss zwischen 1 und 50 Zeichen lang sein" to "Name must be between 1 and 50 characters",
            "Ungültige Tierart" to "Invalid species",
            "Dieses Haustier gibt es nicht" to "This pet doesn't exist",
            "Mehr Haustiere passen nicht in eure Wohnung" to "No more pets fit into your home",
            "Diese Frage gibt es nicht" to "This question doesn't exist",
            "Für heute nutze die normale Antwort" to "For today, please use the regular answer",
            "Überspringen kann nur, wer die Karte gezogen hat" to "Only the person who drew the card can skip it",
            "Ob du es geschafft hast, bestätigt die andere Person" to "The other person confirms whether you made it",
            "Du brauchst einen verknüpften Partner für die Frage des Tages" to "You need a linked partner for the daily question",
            "Die Antwort muss zwischen 1 und 1000 Zeichen lang sein" to "The answer must be between 1 and 1000 characters",
            "Immich lehnt den Schlüssel ab" to "Immich rejects the key",
            "Dem Schlüssel fehlen Berechtigungen in Immich" to "The key is missing permissions in Immich",
            "Immich ist nicht erreichbar" to "Immich is not reachable",
            "Unerwartete Antwort von Immich" to "Unexpected response from Immich",
            "Ungültige E-Mail-Adresse" to "Invalid email address",
            "Passwort muss mindestens 8 Zeichen lang sein" to "Password must be at least 8 characters",
            "Passwort darf höchstens 72 Bytes lang sein" to "Password may be at most 72 bytes",
            "Passwort ist zu einfach" to "Password is too simple",
            "Passwort darf nicht der E-Mail-Adresse entsprechen" to "Password must not match the email address",
            "Zu viele Versuche. Bitte später erneut versuchen." to "Too many attempts. Please try again later.",
            "Sitzung abgelaufen. Bitte neu anmelden." to "Session expired. Please sign in again.",
            "Dein Haustier ist weggelaufen. Lockt es mit einem Stück eurer Pflanze zurück." to "Your pet has run away. Lure it back with a piece of your plant.",
            "Das Haustier ist gar nicht weg" to "The pet hasn't run away",
            "Eure Pflanze ist noch leer. Es gibt nichts zum Locken." to "Your plant is still empty. There is nothing to lure with.",
            "Das Haustier ist gerade beschäftigt" to "The pet is busy right now",
            "Du brauchst einen verknüpften Partner für Countdowns" to "You need a linked partner for countdowns",
            "Countdown nicht gefunden" to "Countdown not found",
            "Ungültiger Countdown" to "Invalid countdown",
            "Ungültiges Datum" to "Invalid date",
            "Ungültige Erinnerung" to "Invalid reminder",
            "Ihr habt schon 30 Countdowns. Löscht zuerst einen." to "You already have 30 countdowns. Delete one first.",
            "Der Jahrestag lässt sich hier nicht ändern. Lege das Datum unter Konto > Paar fest." to "The anniversary can't be changed here. Set the date under Account > Couple.",
            "Der Jahrestag lässt sich nicht löschen." to "The anniversary can't be deleted.",
            "Die Adresse ist zu lang." to "The address is too long.",
            "Die Adresse ist ungültig." to "The address is invalid.",
            "Nur https-Adressen sind erlaubt." to "Only https addresses are allowed.",
            "Zugangsdaten in der Adresse sind nicht erlaubt." to "Credentials in the address are not allowed.",
            "Die Adresse lässt sich nicht auflösen." to "The address can't be resolved.",
            "Diese Adresse ist nicht erlaubt." to "This address is not allowed.",
        )
    )

    private val patterns: Map<String, List<Pair<Regex, String>>> = mapOf(
        "en" to listOf(
            Regex("^Ungültige Stimmung\\. Erlaubt: (.*)$") to "Invalid mood. Allowed: $1",
            Regex("^Du hast schon (\\d+) Zustellwege\\. Entferne zuerst einen\\.$") to "You already have $1 delivery paths. Remove one first.",
            Regex("^Immich antwortet mit (\\d+)$") to "Immich answered with $1",
            Regex("^Der Wunsch braucht einen Text von höchstens (\\d+) Zeichen$") to "A wish needs a text of at most $1 characters",
            Regex("^Du hast schon (\\d+) offene Wünsche$") to "You already have $1 open wishes",
            Regex("^Der Traum braucht einen Text von höchstens (\\d+) Zeichen$") to "A dream needs a text of at most $1 characters",
            Regex("^Ihr habt schon (\\d+) offene Träume$") to "You already have $1 open dreams",
            Regex("^Das Ziel braucht einen Text von höchstens (\\d+) Zeichen$") to "A goal needs a text of at most $1 characters",
            Regex("^Der nächste Schritt darf höchstens (\\d+) Zeichen haben$") to "The next step may have at most $1 characters",
            Regex("^Du hast schon (\\d+) offene Ziele$") to "You already have $1 open goals",
            Regex("^Jede Zeile hat höchstens (\\d+) Zeichen$") to "Each line can have at most $1 characters",
            Regex("^Die Karte braucht einen Text von höchstens (\\d+) Zeichen$") to "A card needs a text of at most $1 characters",
            Regex("^Ihr habt schon (\\d+) offene Abenteuer$") to "You already have $1 open adventures",
            Regex("^Der Zettel braucht einen Text von höchstens (\\d+) Zeichen$") to "A note needs a text of at most $1 characters",
            Regex("^Heute hast du schon (\\d+) Zettel geschrieben$") to "You have already written $1 notes today",
            Regex("^Die Nachricht braucht einen Text von höchstens (\\d+) Zeichen$") to "A message needs a text of at most $1 characters",
            Regex("^Die Antwort braucht einen Text von höchstens (\\d+) Zeichen$") to "A reply needs a text of at most $1 characters",
            Regex("^Heute hast du schon (\\d+) gute Nachrichten geteilt$") to "You have already shared $1 good news today",
            Regex("^Der Satz braucht einen Text von höchstens (\\d+) Zeichen$") to "The message needs a text of at most $1 characters",
            Regex("^Heute hast du schon (\\d+) Sätze geschickt$") to "You have already sent $1 messages today",
            Regex("^Das Video ist zu lang \\(höchstens (\\d+) Sekunden\\)$") to "The video is too long (at most $1 seconds)",
            Regex("^Das Album enthält (\\d+) Einträge, aber Immich liefert keine Bilder\\. Prüft die Berechtigungen asset\\.read und album\\.read\\.$") to
                "The album contains $1 entries, but Immich returns no images. Check the permissions asset.read and album.read.",
        )
    )

    /** „Die Bilder sind aufgelistet, aber die Vorschau lässt sich nicht abrufen (Grund)…“: Der Grund ist selbst ein übersetzbarer Text. */
    private val previewFailed = Regex("^Die Bilder sind aufgelistet, aber die Vorschau lässt sich nicht abrufen \\((.*)\\)\\. Prüft die Berechtigung asset\\.view\\.$")

    fun translate(message: String, language: String): String {
        if (language == Localization.DEFAULT) return message
        if (language == "en") previewFailed.matchEntire(message)?.let {
            return "The images are listed, but the preview can't be fetched (${translate(it.groupValues[1], language)}). Check the permission asset.view."
        }
        exact[language]?.get(message)?.let { return it }
        patterns[language]?.forEach { (regex, replacement) ->
            if (regex.matches(message)) return regex.replace(message, replacement)
        }
        return message
    }

    fun passwordResetMail(language: String, code: String): Pair<String, String> =
        if (language == "en") {
            "Your code to reset your password" to
                "Your code to reset your password in the Couples App: $code\n\n" +
                "The code is valid for 15 minutes. If you didn't request this, you can simply ignore this email."
        } else {
            "Dein Code zum Zurücksetzen des Passworts" to
                "Dein Code zum Zurücksetzen deines Passworts in der Couples App: $code\n\n" +
                "Der Code ist 15 Minuten gültig. Falls du das nicht angefordert hast, " +
                "kannst du diese E-Mail einfach ignorieren."
        }
}

/** Übersetzt jede `ErrorResponse` gemäß `Accept-Language`, ohne dass die Routen davon wissen müssen. */
val ErrorLocalization = createApplicationPlugin("ErrorLocalization") {
    onCallRespond { call ->
        transformBody { data ->
            if (data is ErrorResponse) {
                val language = Localization.languageOf(call)
                val translated = Texts.translate(data.error, language)
                if (translated == data.error) data else data.copy(error = translated)
            } else data
        }
    }
}
