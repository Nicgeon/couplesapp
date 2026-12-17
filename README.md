<p align="center"><img src="branding/store-icon-512.png" width="120" alt="CouplesApp"></p>

# CouplesApp

Eine kleine, ruhige App für zwei: Ihr teilt eure Stimmung, beantwortet die Frage des Tages, spielt Quizze und Minispiele, pflegt ein Haustier und eine Pflanze, sammelt Erinnerungen und zählt die Tage bis zum nächsten gemeinsamen Termin. Die Startseite ist ein Wohnzimmer („Dämmerlicht“) mit einer Küche nebenan; jedes Möbelstück ist eine Funktion. Deutsch und Englisch, helles und dunkles Thema, Widgets für den Startbildschirm.

- **`android/`**: die App (Kotlin, Jetpack Compose, ab Android 8)
- **`backend/`**: der Server (Ktor, Postgres), den ihr selbst betreibt (Docker Compose)
- Optional: Gutscheine über den getrennten Dienst BonBon. Er ist nicht Teil dieses Repositorys und nicht öffentlich; ohne ihn fehlt nur die Gutschein-Funktion.

Gebaut nach dem, was Beziehungen laut Forschung auf Dauer trägt: aufeinander eingehen, einander kennen, gemeinsame Rituale, Neues zu zweit (mehr unter [Wofür die App da ist](#wofür-die-app-da-ist)).

Keine Werbung, keine Analyse- oder Absturzberichts-Dienste. Live-Meldungen laufen wahlweise über UnifiedPush (z. B. ntfy) oder Google (FCM), die Meldungen enthalten den Namen deines Partners (beim Google-Weg sieht Google ihn), aber nie freie Texte. Daten lassen sich jederzeit exportieren und löschen.

<p align="center">
  <img src="docs/images/wohnzimmer.png" width="200" alt="Startseite als Wohnzimmer im hellen Thema: Lampen für die Stimmung, Bilderrahmen, Kalender, Regal, Sessel mit Katze und Sparschwein">
  <img src="docs/images/kueche-dunkel.png" width="200" alt="Die Küche im dunklen Thema: Kühlschrank mit der Frage des Tages, Pinnwand, Dankbarkeitsglas, Ideenglas und Küchentisch mit Spielbrett">
  <img src="docs/images/ihr-zwei.png" width="200" alt="Der Bereich „Ihr zwei“: Frage des Tages, Streak, Haustier, Dankbarkeitsglas, gute Nachrichten, Zusammen offline und mehr">
  <img src="docs/images/minispiele-dunkel.png" width="200" alt="Minispiele im dunklen Thema: laufende Partien, Einladungen und neue Spiele als farbige Karten">
</p>

> **In English:** CouplesApp is a calm Android app for two people: share your mood, answer a question of the day, play quizzes and small games, care for a pet and a plant together, collect memories and count down to shared dates. The home screen is a drawn living room and kitchen where every piece of furniture is a feature. The app is available in German and English; you host the server yourself (Kotlin/Ktor, Postgres, Docker Compose). Documentation in this repository is in German; the privacy policy is also available [in English](docs/privacy.en.md).

## Inhaltsverzeichnis

- [Wofür die App da ist](#wofür-die-app-da-ist)
- [Stabile Versionen und Vorversionen](#stabile-versionen-und-vorversionen)
- [Tutorial für Nutzende](#tutorial-für-nutzende)
  1. [Was du brauchst](#1-was-du-brauchst)
  2. [App installieren](#2-app-installieren)
  3. [Konto anlegen und Rundgang](#3-konto-anlegen-und-rundgang)
  4. [Euch verknüpfen](#4-euch-verknüpfen)
  5. [Live-Meldungen einrichten](#5-live-meldungen-einrichten)
  6. [Der Alltag in der App](#6-der-alltag-in-der-app)
  7. [Widgets](#7-widgets)
  8. [Eure Daten](#8-eure-daten)
  9. [Aktualisieren](#9-aktualisieren)
  10. [Wenn etwas nicht klappt](#10-wenn-etwas-nicht-klappt)
- [Tutorial für Hostende](#tutorial-für-hostende)
  1. [Was du brauchst](#1-was-du-brauchst-1)
  2. [Server vorbereiten](#2-server-vorbereiten)
  3. [Einstellungen eintragen](#3-einstellungen-eintragen)
  4. [Starten und prüfen](#4-starten-und-prüfen)
  5. [HTTPS mit einem Reverse-Proxy](#5-https-mit-einem-reverse-proxy)
  6. [Konten anlegen, Registrierung schließen](#6-konten-anlegen-registrierung-schließen)
  7. [E-Mail für das Zurücksetzen des Passworts](#7-e-mail-für-das-zurücksetzen-des-passworts)
  8. [Live-Meldungen für eure Geräte](#8-live-meldungen-für-eure-geräte)
  9. [Gutscheine (BonBon), optional](#9-gutscheine-bonbon-optional)
  10. [Sichern](#10-sichern)
  11. [Aktualisieren](#11-aktualisieren)
  12. [Eine eigene App-Version bauen](#12-eine-eigene-app-version-bauen)
  13. [Wenn etwas nicht klappt](#13-wenn-etwas-nicht-klappt)
- [Weiterlesen und Mitwirken](#weiterlesen-und-mitwirken)
  - [Aufbau des Repositorys](#aufbau-des-repositorys)

---

## Wofür die App da ist

CouplesApp soll euch im Alltag näher zusammenbringen, nicht mehr Zeit am Handy verbringen lassen. Woran sie sich orientiert, stammt aus der Beziehungsforschung (Zusammenfassung mit Quellen: [`docs/FORSCHUNG.md`](docs/FORSCHUNG.md)):

- **Aufeinander eingehen:** Kleine Zeichen wie eine Stimmung, eine Berührung oder eine Antwort sind Angebote an den anderen. Paare, die darauf eingehen, bleiben eher zusammen. Die App macht das Senden leicht und soll auch das Antworten leicht machen.
- **Einander kennen:** Die Frage des Tages, Quizze und „Wer kennt wen besser?“ halten euer Bild vom anderen aktuell, denn Menschen ändern sich.
- **Rituale:** ein gemeinsamer Tag (die Pflanze), der Wochenrückblick, Jahrestag und Erinnerungen machen aus zwei Menschen ein „Wir“.
- **Gemeinsam statt gegeneinander:** Was ihr pflegt, gehört euch beiden (Haustier, Zuhause). Zuneigung soll keinen Preis haben; gewetteifert wird nur im Spiel.
- **Neues zu zweit:** Langeweile schadet Beziehungen auf Dauer mehr als Streit. Die App soll zu gemeinsamen Erlebnissen außerhalb des Bildschirms anregen.

Was als Nächstes kommt, damit die App das noch besser kann, steht im Plan in [`ROADMAP.md`](ROADMAP.md#langlebigkeit-plan-nach-der-recherche-november-2026).

---

## Stabile Versionen und Vorversionen

Neue Versionen erscheinen unter [Releases](https://github.com/Nicgeon/couplesapp/releases), immer als signierte APK mit Prüfsumme und dazu als Server-Image.

| Art | Wofür | App | Server-Image |
|---|---|---|---|
| **Stabile Version** (volles Release, „Latest“), z. B. `1.1.0` | für alle, die die App einfach nutzen wollen | die neueste Version ohne Kennzeichen | `ghcr.io/nicgeon/couplesapp-backend:latest` |
| **Vorversion** (Pre-Release), z. B. `1.2.0-beta.1` | zum Testen und für die Entwicklung; kann Fehler haben | Releases mit dem Kennzeichen „Pre-release“ | `…:beta` |

Die Nummern folgen [Semantic Versioning](https://semver.org/lang/de/): die letzte Stelle für Fehlerbehebungen, die mittlere für Neues, die erste für große Brüche; Vorversionen tragen `-beta.N` und kommen vor der stabilen Version derselben Nummer. Jede Version hat zusätzlich ein Image mit ihrer Nummer (z. B. `…:1.1.0`). App und Server gehören zusammen: Ein Server auf `latest` bietet der App über die Aktualisierung in der App nur stabile Versionen an, ein Server auf `beta` auch die Vorversionen. Was sich geändert hat, steht beim jeweiligen Release.

---

## Tutorial für Nutzende

Für alle, die die App einfach benutzen wollen. Den Server betreibt entweder jemand, den ihr kennt, oder ihr selbst (dann weiter bei [Tutorial für Hostende](#tutorial-für-hostende)). Die App hat keinen eingebauten Server: Beim ersten Start fragt sie nach der Adresse.

### 1. Was du brauchst

- Ein Android-Gerät ab Android 8. Die App läuft nur zu zweit: Auch dein Partner oder deine Partnerin braucht die App und ein Konto auf demselben Server.
- Eine E-Mail-Adresse für das Konto (sie dient nur zum Anmelden und für das Zurücksetzen des Passworts).
- Für Live-Meldungen bei geschlossener App entweder ein Google-Gerät mit Play-Diensten oder eine UnifiedPush-App wie [ntfy](https://ntfy.sh) (siehe [Schritt 5](#5-live-meldungen-einrichten)).

### 2. App installieren

1. Die neueste **stabile** `CouplesApp-<Version>.apk` aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) laden (die oberste ohne Kennzeichen „Pre-release“, siehe [Stabile Versionen und Vorversionen](#stabile-versionen-und-vorversionen)). Daneben liegt die `.sha256`-Datei mit der Prüfsumme, falls du die Datei prüfen willst.
2. Die Datei öffnen und installieren. Beim ersten Mal fragt Android, ob der Browser oder die Dateien-App Apps installieren darf („Aus unbekannten Quellen installieren“): einmalig erlauben.
3. Die App starten.

### 3. Konto anlegen und Rundgang

1. Beim ersten Start fragt die App: **Mit welchem Server verbindet ihr euch?** Trag die Adresse ein, die ihr vom Betreiber habt (`https://` ergänzt die App selbst) und tippe **Weiter**. Die App prüft, ob dort wirklich ein CouplesApp-Server antwortet; wenn nicht, sagt sie, was nicht stimmt. Beide im Paar müssen denselben Server nutzen. Danach steht oben „Verbunden mit …“; **Ändern** führt zurück zur Adresse.
2. **Konto anlegen**: Reiter **Registrieren**, E-Mail und zweimal ein Passwort. Deinen Anzeigenamen (so heißt du für deinen Partner, es sei denn, er oder sie vergibt einen Spitznamen) trägst du danach unter **Konto > Profil** ein. Wer schon ein Konto hat, nutzt den Reiter **Login**.
3. Ein kurzer **Rundgang** richtet Sprache, Mitteilungen, Darstellung und Widgets ein und lässt dich euer Haustier wählen. Jeder Schritt lässt sich überspringen; der Rundgang startet später unter **Konto > Über** erneut.

Passwort vergessen? Auf dem Anmeldebildschirm „Passwort vergessen?“: du bekommst einen Code per E-Mail (nur, wenn der Server dafür eingerichtet ist, sonst fragt den Betreiber).

### 4. Euch verknüpfen

Erst wenn ihr verknüpft seid, teilt ihr Stimmung, Fragen, Haustier und alles andere. Einer von euch erzeugt einen Einladungscode, der andere löst ihn ein:

1. **Person A** tippt auf der Startseite („Verbinde dich mit deinem Partner“) auf **Einladungscode erzeugen** und schickt Person B den Code (6 Zeichen, gilt 15 Minuten) oder über **Einladung teilen** den Link (`couplesapp://join/<Code>`).
2. **Person B** gibt den Code unter „Code deines Partners“ ein oder tippt den Link an.
3. Ab jetzt seid ihr ein Paar. Unter **Konto > Paar** legt ihr das Jubiläum fest, vergebt einen Spitznamen für den anderen (ihn sieht nur, wer ihn vergeben hat) und gebt die Sprache für Spiele mit Wörtern vor.

Dort lässt sich das Paar auch wieder **auflösen**; die gemeinsamen Daten werden dann nach 30 Tagen endgültig gelöscht.

### 5. Live-Meldungen einrichten

Damit die App dich meldet, wenn dein Partner etwas getan hat (Stimmung, Antwort, Spielzug, Berührung …), auch bei geschlossener App, wählst du einen Zustellweg. Das passiert **pro Gerät** und ist **am Anfang aus**.

Öffne **Konto > Mitteilungen** (oder den Rundgangs-Schritt „Mitteilungen“) und wähle:

| Weg | Wann | Was du tun musst |
|---|---|---|
| **Google (FCM)** | Gerät mit Google-Play-Diensten; am einfachsten | Wählen und die Android-Abfrage nach Mitteilungen erlauben. Google sieht dabei den Namen deines Partners und das Gefühl, nie freie Texte. Die fertige APK aus den Releases kann den Google-Weg nur mit dem Server des Entwicklers: Der Server braucht einen Schlüssel aus demselben Firebase-Projekt wie die App. Auf einem eigenen Server erscheint die Auswahl deshalb nicht; dort UnifiedPush nehmen oder die App mit eigenem Firebase-Projekt bauen ([Schritt 12 für Hostende](#12-eine-eigene-app-version-bauen)). |
| **UnifiedPush** | Ohne Google; die Meldung läuft Ende-zu-Ende verschlüsselt | Eine Verteil-App wie [ntfy](https://ntfy.sh) installieren (und dort einen Server wählen), dann hier **UnifiedPush** wählen und die App im Dialog auswählen. |
| **Aus** | Wenn du nur in der offenen App Neuigkeiten sehen willst | Nichts. |

Tippst du auf eine Meldung, öffnet die App gleich die passende Seite (zum Beispiel das Haustier, die Frage des Tages, die Spiele oder die Berührungs-Auswahl) und nicht nur die Startseite. Danach lässt sich pro Art von Meldung einstellen, was dich erreichen soll (Stimmung, Frage des Tages, Spiele, Berührungen …) und ob Namen auf dem Sperrbildschirm erscheinen dürfen.

Jede Art von Meldung hat ihr eigenes Symbol, ihre Farbe und ein kleines Bild (die Lampe in der Farbe der Stimmung, der Kuss, das Logo des Spiels, euer Haustier …). Manches geht direkt aus der Meldung, ohne die App zu öffnen: **Kuss zurück**, **Zurückstupsen**, **Ich denk an dich** und **Füttern**. Ton und Vibration lassen sich je Bereich in den Android-Einstellungen wählen (**Konto > Mitteilungen > Ton und Vibration je Bereich**). **Tipp zum Prüfen:** Bitte deinen Partner, eine Stimmung zu setzen, während deine App geschlossen ist. Kommt nichts an, hilft Schritt [10](#10-wenn-etwas-nicht-klappt).

### 6. Der Alltag in der App

Die Startseite ist ein **Wohnzimmer mit einer Küche** (durch die Tür wechseln, oder nach links und rechts wischen). Jedes antippbare Möbelstück ist eine Funktion; kleine Schilder nennen sie, bis du sie einmal benutzt hast, und die Karte oben zeigt, was heute offen ist. Wer lieber eine Liste hat: **Konto > Darstellung > Startseite > Liste** zeigt dieselben Funktionen als Zeilen.

Unten führt die Leiste zu **Start**, **Ihr zwei** (alles, was ihr gemeinsam tut, geordnet nach Täglich, Füreinander, Spielen, Planen und Belohnen), dem Knopf **Berühren** in der Mitte, **Erinnerungen** (Zeitleiste, Rückblick, Wochengespräch, Stimmungsverlauf, Spielverlauf) und **Konto**.

| Funktion | Was sie tut |
|---|---|
| **Stimmung** | Du wählst eines von 43 Gefühlen, dein Partner sieht es sofort (Lampe im Zimmer, Meldung). Der Stimmungsverlauf zeigt Wochen und Monate als Farbstreifen. |
| **Frage des Tages** | Jeden Morgen eine neue Frage. Ihr seht die Antwort des anderen erst, wenn ihr selbst geantwortet habt. Ihr könnt auch eigene Fragen stellen. Etwa einmal im Monat kommt eine Frage von vor sechs bis zwölf Monaten zurück: Nach dem Antworten stehen damals und heute nebeneinander. |
| **Quiz** | Quizze, bei denen ihr einander erratet oder vergleicht; auch eigene. |
| **Minispiele** | Tic-Tac-Toe, Vier gewinnt, Memory, Schiffe versenken, Wörter-Duell, Zeichnen, Wahrheit oder Pflicht und „Wer kennt wen besser?“; auf dem Küchentisch. Eine Einladung kommt als Meldung. |
| **Haustier** | Füttern, spielen, streicheln. Es kommt als Baby zu euch und wächst über Jungtier und Erwachsen bis Alt; je mehr ihr euch kümmert, desto schneller (kleiner wird es nie). Es bewegt sich in jeder Pose (aus mit „Bewegung reduzieren“). Kümmert ihr euch nicht, wird es traurig und läuft im Extremfall weg. |
| **Streak (Pflanze)** | Sie wächst, solange ihr jeden Tag mindestens eine gemeinsame Sache tut (Stimmung, Frage, Spielzug, Berührung …). Bleibt der Tag leer, welkt sie. |
| **Berührungen** | Der Knopf in der Navigationsleiste: Kuss, Umarmung und mehr, die beim anderen ankommen. |
| **Listen** | Gemeinsame Listen (Einkauf, Wünsche, Filme …). |
| **Countdowns** | Tage bis zum Jahrestag oder zu anderen Terminen; kurz vor dem Jahrestag wird das Zuhause geschmückt (abschaltbar). |
| **Abenteuer-Karten** | Vor dem Regal steht ein gepackter Rucksack: alle zwei Wochen drei Ideen für etwas Neues zu zweit (Neues lernen, Draußen, Kochen, Kultur, kleiner Nervenkitzel, zu Hause). Einer schlägt vor, der andere sagt „Bin dabei“; mit Termin als Countdown und, erlebt, als Foto in der Zeitleiste, Stempel im Abenteuer-Pass und Punkte fürs Sparschwein. Eigene Karten gehen auch. |
| **Dankbarkeitsglas** | In der Küche steht unter der Pinnwand ein Glas mit gefalteten Zetteln: ein kurzes Danke ohne Anlass, auf buntem Papier. Die andere Person faltet es auf und schickt ein Herz zurück; ältere Zettel lassen sich zum Wiederlesen ziehen. Nichts wird gezählt, die Meldung trägt nie den Text. |
| **Gute Nachrichten** | „Freu dich mit mir!“: Nach einer freudigen Stimmung (oder über das Berühren-Blatt) erzählt ihr kurz, was euch freut, auf Wunsch mit einem Video bis 20 Sekunden als Story, die nach 24 Stunden verschwindet. Die andere Person fragt mit Anstößen wie „Wie hat sich das angefühlt?“ nach; in der Zeitleiste bleibt der Text. |
| **Gesten an der Lampe** | Ein Tipp auf die Lampe der anderen Person: „Ich denk an dich“, „Erzähl mir davon“ oder „Brauchst du was?“. Die Antwort ist ein Tipp auf eine feste Antwort (zuhören, ablenken, anpacken, Ruhe …). Nach einem stillen oder angespannten Gefühl könnt ihr angeben, was gerade hilft; das steht an eurer Lampe. Auf die Antwort zur Frage des Tages reagiert ihr mit „Das wusste ich nicht“, einem Herz oder „Erzähl mehr“. |
| **Zusammen offline** | Oben auf dem Regal steht ein Teelicht: Einer fragt nach 30, 60 oder 90 Minuten ohne Handy, der andere sagt „Bin dabei“. Dann brennt die Kerze, und die Meldungen der App ruhen auf beiden Handys. Früher aufhören geht jederzeit ohne Folgen; ab 15 Minuten zählt die Zeit für den Streak und steht in der Zeitleiste. |
| **Wenn’s knirscht** | Hilfe, wenn es zwischen euch knirscht: eine Auszeit von 20 bis 30 Minuten, bei der die andere Person nur einen festen Satz bekommt und euch am Ende beide eine sanfte Erinnerung abholt; ein Satz, der die Hand reicht, mit drei festen Antworten; und „Sanft anfangen“, das aus Gefühl, Grund und Wunsch einen Satz in Ich-Form macht (bleibt auf dem Handy). Nichts davon steht im Rückblick, in der Zeitleiste oder einer Statistik. |
| **Pinnwand: Träume und Ziele** | In der Küche hängt eure Pinnwand: gemeinsame Träume (dieses Jahr, in fünf Jahren, irgendwann), die ihr plant (als Countdown) und als erlebt in die Zeitleiste holt; persönliche Ziele ohne Frist, bei denen der andere anfeuert; am Jahrestag ein kleines Jahresgespräch. |
| **Sparschwein, Shop und Wunschzettel** | Was ihr zusammen macht (euer gemeinsamer Tag, Fragen, Quiz, Spiele), füllt ein gemeinsames Sparschwein; davon richtet ihr euer Zuhause ein. Auf dem Wunschzettel stehen kleine Wünsche ohne Preis, die der andere erfüllt, auch als Gutschein. |
| **Erinnerungen** | Eure Fotos (aus der App oder aus Immich) als Zeitleiste mit Meilensteinen, beantworteten Fragen, erlebten Träumen und Abenteuern. Legt einer neue Fotos hinein, bekommt der andere eine Meldung (mit der Anzahl, nie dem Foto). |
| **Rückblick und Wochengespräch** | Jeden Sonntagabend ein Rückblick auf die Woche als Story und Brief. Dazu das Wochengespräch: jede Person schreibt für sich drei Dinge, die sie am anderen geschätzt hat, was gut lief, einen Wunsch und ein Date; die Briefe öffnen sich erst, wenn beide fertig sind, und dann legt ihr die Handys weg. |
| **Gutscheine** (optional) | Gutscheine verschenken und einlösen, über den getrennten Dienst BonBon. Nur wenn euer Server ihn anbindet; sonst ist die Funktion einfach nicht da. |

Unter **Konto** findest du außerdem **Darstellung** (hell/dunkel, Bewegung reduzieren, Schmuck, Vibration), **Sicherheit**, **Angemeldete Geräte** und **Über** (Version, Lizenzen der Schriften und Bibliotheken).

### 7. Widgets

Acht Widgets für den Startbildschirm: Stimmung, Streak, Haustier, Countdown, Frage des Tages, Berührung, Wohnzimmer und Punkte. Lange auf eine freie Stelle des Startbildschirms tippen > **Widgets** > **CouplesApp**. Einstellungen je Widget (Aussehen, Tippziel) öffnen sich beim Platzieren; **Konto > Widgets** erklärt sie. Widgets aktualisieren sich alle 30 Minuten, nach Live-Meldungen und beim Schließen der App.

### 8. Eure Daten

- **Exportieren:** **Konto > Daten und Speicher** lädt alles, was die App von dir zeigt, als ZIP-Datei (Passwort nötig; einmal alle 24 Stunden).
- **Löschen:** Am selben Ort löschst du dein Konto samt deinen Daten. Löst du das Paar auf oder löschst das Konto, räumt der Server auch die gemeinsamen Daten auf.
- **Ohne Netz:** Stimmungen und Antworten, die offline entstehen, werden später automatisch nachgesendet.
- Was gespeichert wird und was nicht, steht in der [Datenschutzerklärung](docs/privacy.de.md) ([English](docs/privacy.en.md)).

### 9. Aktualisieren

**In der App:** Ab Version 0.5.1 meldet die App neue Versionen selbst, sobald euer Server sie hat (Karte auf der Startseite, auch unter **Konto > Über**). Ein Tipp lädt sie von eurem Server, die App prüft die Prüfsumme, und Android fragt vor dem Installieren noch einmal nach (einmalig „Unbekannte Apps installieren“ für CouplesApp erlauben). Welche Versionen kommen, hängt vom Server ab: stabile oder auch Vorversionen (siehe [oben](#stabile-versionen-und-vorversionen)).

**Von Hand:** Die neue APK aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) **über die alte** installieren; du bleibst angemeldet. Das geht nur, solange sie mit demselben Schlüssel signiert ist (alle Releases sind es). Eine App wie [Obtainium](https://obtainium.imranr.dev) kann das Repository beobachten und Updates anbieten (für nur stabile Versionen dort Vorabversionen ausschließen).

### 10. Wenn etwas nicht klappt

| Problem | Was du tun kannst |
|---|---|
| „Keine Verbindung zum Server“ | Server-Adresse prüfen (Anmeldebildschirm > **Ändern** neben „Verbunden mit …“, oder **Konto > Verbindung > Verbindung testen**); nur `https://` geht. Sagt die App „kein CouplesApp-Server“, antwortet unter der Adresse etwas anderes (Tippfehler, falscher Pfad). Läuft der Server? Fragt den Betreiber. |
| Kann mich nicht anmelden | Passwort prüfen; nach acht Fehlversuchen gilt eine kurze Pause (15 Minuten). „Passwort vergessen“ nutzen. |
| Code ungültig oder abgelaufen | Codes gelten 15 Minuten und nur einmal. Neuen Code auf der Startseite erzeugen. Mehrere falsche Codes hintereinander sperren kurz. |
| Keine Meldungen bei geschlossener App | In **Konto > Mitteilungen** ist ein Weg gewählt? (Standard: aus.) Android-Einstellung **Apps > CouplesApp > Mitteilungen** erlaubt? Android 13 und neuer fragen einmal nach, bei „Nicht erlauben“ dort nachholen. Bei **Google (FCM)**: Play-Dienste vorhanden, kein strenger Energiesparmodus für die App (Akku-Einstellung auf „Nicht eingeschränkt“). Bei **UnifiedPush**: Verteil-App läuft und ist nicht eingeschränkt. Nach einer Neuinstallation den Weg erneut wählen. |
| Google (FCM) fehlt in der Auswahl | Die App-Version wurde ohne Google-Konfiguration gebaut oder der Server hat FCM nicht eingerichtet. Dann UnifiedPush nutzen oder beim Betreiber nachfragen. |
| Widget zeigt „Nicht angemeldet“ oder alte Zahlen | App einmal öffnen; Widgets holen sich ihren Stand beim Öffnen der App neu. Erst nach der Verknüpfung zeigen sie Paardaten. |
| App stürzt ab / Bug | Beschreibe dem Entwickler, was du getan hast und welche App-Version (**Konto > Über**) du nutzt. Schicke nie Passwörter oder Tokens. |

---

## Tutorial für Hostende

Für alle, die den Server selbst betreiben, damit eure Daten bei euch bleiben. Du brauchst Grundkenntnisse der Kommandozeile; der Betrieb ist ein einzelner Docker-Compose-Stack (Backend + Postgres). Ausführliche Referenz (Endpunkte, Sicherheit, alle Einstellungen): [`backend/README.md`](backend/README.md).

### 1. Was du brauchst

- Einen Linux-Rechner oder eine VM, die dauernd läuft (ein kleiner Server mit 1 GB Arbeitsspeicher genügt), mit **Docker** und dem Compose-Plugin und **Git**.
- Eine **Domain** (oder Subdomain) mit einem **gültigen HTTPS-Zertifikat**. Die Release-App verbindet sich **nur über `https://`** (Klartext-Adressen lehnt sie ab).
- Einen **Reverse-Proxy** für HTTPS (Caddy, Nginx, Traefik …). Das Backend selbst spricht nur HTTP.
- Optional: einen SMTP-Zugang (Passwort-Reset per E-Mail), ein Firebase-Projekt (Google-Weg für Meldungen), BonBon (Gutscheine).

### 2. Server vorbereiten

```bash
git clone https://github.com/Nicgeon/couplesapp.git
cd couplesapp/backend
cp docker-compose.example.yml docker-compose.yml
cp .env.example .env
```

`docker-compose.yml` und `.env` stehen in `.gitignore`: Ein späteres `git pull` überschreibt deine Dateien nie, und deine Geheimnisse landen nicht im Git.

### 3. Einstellungen eintragen

Öffne `.env` (Rechte am besten `chmod 600 .env`) und setze mindestens:

| Variable | Wert |
|---|---|
| `JWT_SECRET` | Pflicht. Langer Zufallsstring: `openssl rand -hex 32`. **Später nie ändern**, solange Fotos liegen (siehe [Sichern](#10-sichern)). |
| `DB_PASSWORD` | Ein eigenes Datenbankpasswort (gilt für Backend und Postgres). Der Standard `change_me` erzeugt eine Warnung. |
| `TRUST_PROXY` | `true`, wenn ein Reverse-Proxy davor steht (Normalfall), `false` bei direktem Zugriff. |
| `STREAK_ZONE` | Eure Zeitzone für die Tagesgrenze, z. B. `Europe/Berlin`. |

Alles Weitere (`SMTP_*`, `FCM_SERVICE_ACCOUNT_FILE`, `BONBON_*`, `REGISTRATION_OPEN`, `PHOTO_QUOTA_MB` …) ist optional und in der `.env.example` Zeile für Zeile erklärt. Die Compose-Datei musst du normalerweise nicht anfassen.

### 4. Starten und prüfen

```bash
docker compose up -d --build     # bauen und starten (beim ersten Mal einige Minuten)
docker compose logs -f backend   # Start prüfen
curl http://localhost:8080/ping  # {"status":"ok", …}
```

Im Log steht „Application started“. Fehlt `JWT_SECRET`, startet das Backend absichtlich nicht.

### 5. HTTPS mit einem Reverse-Proxy

Stelle nur den Proxy (Port 443) ins Internet. Postgres hat keinen Port nach außen, und den Backend-Port bindest du am besten nur lokal (`"127.0.0.1:8080:8080"` in der `docker-compose.yml`), wenn der Proxy auf demselben Rechner läuft.

**Caddy** (holt das Zertifikat selbst), `Caddyfile`:

```
cp.deine-domain.de {
    reverse_proxy 127.0.0.1:8080
}
```

**Nginx** (Zertifikat z. B. mit Certbot), im `server { … }`-Block auf 443:

```nginx
client_max_body_size 20m;                       # Fotos in den Erinnerungen
location / {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_http_version 1.1;                     # WebSockets für die Live-Anzeige
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_read_timeout 3600s;
}
```

Prüfe von außen: `curl https://cp.deine-domain.de/ping`. Die Live-Anzeige (Stimmung, Spiele, Listen) läuft über WebSockets (`/ws/...`); der Proxy muss `Upgrade` weiterreichen, sonst aktualisiert sich die App nur beim Öffnen.

### 6. Konten anlegen, Registrierung schließen

1. In der App (Release-Version von GitHub) beim ersten Start deine Adresse eintragen (die App prüft sie über `/ping`), beide Konten anlegen und [verknüpfen](#4-euch-verknüpfen).
2. Danach in `.env` `REGISTRATION_OPEN=false` setzen und `docker compose up -d` ausführen. Nun kann sich niemand Fremdes mehr registrieren, und keine Antwort verrät mehr, ob eine Adresse ein Konto hat. Für neue Konten öffnest du die Registrierung kurz wieder.

### 7. E-Mail für das Zurücksetzen des Passworts

Ohne `SMTP_*` landet der Reset-Code samt Adresse im Server-Log (für einen Zwei-Personen-Betrieb in Ordnung: `docker compose logs backend`). Für echte E-Mails trägst du `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` und `SMTP_FROM` in die `.env` ein. Der Mailserver muss verschlüsseln (STARTTLS auf 587, TLS auf 465); bei Gmail braucht es ein App-Passwort. Details: [`backend/README.md`](backend/README.md#passwort-reset-per-e-mail-testen).

### 8. Live-Meldungen für eure Geräte

**UnifiedPush** geht ohne weitere Einrichtung: Jede Person wählt in der App ihre Verteil-App (z. B. ntfy) und deren Server. Der Server braucht nur ausgehenden HTTPS-Zugang.

**Google (FCM)** ist optional und nur nötig, wenn ihr den Google-Weg wollt. Die fertige APK aus den Releases gehört zum Firebase-Projekt des Entwicklers; mit eurem Server funktioniert der Google-Weg nur, wenn ihr die App mit eurem eigenen Firebase-Projekt baut ([Schritt 12](#12-eine-eigene-app-version-bauen)). Sonst reicht UnifiedPush.

1. In der [Firebase-Konsole](https://console.firebase.google.com) ein Projekt anlegen und eine **Android-App** mit dem Paketnamen `de.nicgeon.couplesapp` hinzufügen. Die dabei erzeugte `google-services.json` kommt in die App (siehe [Schritt 12](#12-eine-eigene-app-version-bauen)).
2. Im **selben Projekt**: Projekteinstellungen > Dienstkonten > **Neuen privaten Schlüssel generieren**. Die Datei ist ein Geheimnis (nie ins Git, nie in den Chat).
3. Auf dem Server:
   ```bash
   mkdir -p secrets && mv ~/fcm-schluessel.json secrets/fcm.json
   chmod 644 secrets/fcm.json        # der Container liest als anderer Benutzer; 600 bleibt unlesbar
   ```
   In der `.env`: `FCM_SERVICE_ACCOUNT_FILE=/run/secrets/fcm.json`, dann `docker compose up -d`.
4. Prüfen: Im Log steht beim Start **„FCM ist eingerichtet (Projekt …)“**, und `GET /push/status` (mit Anmeldung) liefert `"fcm": true`. Der Projektname im Log muss zu dem passen, aus dem die `google-services.json` der App stammt.

Fehlgeschlagene Zustellungen stehen im Log („Push nicht zugestellt“, „FCM: Zustellung abgelehnt“; nur Weg und Ergebnis, nie Inhalt). Geräte wählen den Google-Weg unter **Konto > Mitteilungen**.

### 9. Gutscheine (BonBon), optional

Gutscheine liefert der getrennte Dienst BonBon. Er ist nicht Teil dieses Repositorys und bisher nicht öffentlich, die Funktion ist also nur dort da, wo jemand BonBon betreibt. Mit `BONBON_BASE_URL` (z. B. `https://gift.deine-domain.de`) und einem gemeinsamen Geheimnis `BONBON_SSO_SECRET` (`openssl rand -base64 48`, nicht dasselbe wie `JWT_SECRET`; derselbe Wert steht in BonBon als `SSO_SHARED_SECRET`) stellt das Backend die Anmeldung für BonBon aus. Leer lassen = Funktion aus.

### 10. Sichern

Gesichert werden die Datenbank und der Ordner `photos/`. Das Skript macht beides in eine mit AES-256 verschlüsselte Datei:

```bash
openssl rand -base64 32 > secrets/backup.key && chmod 600 secrets/backup.key   # einmalig; Schlüssel getrennt aufbewahren!
./backup.sh                                                                     # backups/couples-<Zeit>.tar.gz.enc
```

Täglich per cron (`crontab -e`): `30 3 * * * cd /pfad/zu/couplesapp/backend && ./backup.sh`. Backups älter als 14 Tage räumt das Skript auf; lege sie zusätzlich auf einem anderen Rechner ab und probiere die Wiederherstellung einmal aus (`./backup.sh restore DATEI`, Einspielen: [`backend/README.md`](backend/README.md#betrieb-und-sicherheit-checkliste)).

**Schlüssel nie verlieren oder ändern:** `JWT_SECRET` (oder besser ein fest gewähltes `SECRETS_KEY`) verschlüsselt die Fotos. Ändert er sich, startet das Backend nicht mehr, solange Fotos liegen. Sichere `.env` und `secrets/` getrennt vom Backup.

### 11. Aktualisieren

```bash
cd /pfad/zu/couplesapp/backend
./backup.sh                      # vorher sichern
git pull
docker compose up -d --build     # NEU BAUEN, ein Neustart reicht nicht
docker compose logs -f backend
```

**Oder mit dem fertigen Image** statt selbst zu bauen: In der `.env` wählt `BACKEND_TAG` den Kanal, `latest` für stabile Versionen, `beta` für Vorversionen oder eine feste Nummer wie `1.0.0`. Dann genügt `docker compose pull && docker compose up -d`. Nur das fertige Image enthält die APK für die Aktualisierung in der App. Mehr in [`docs/SERVER.md`](docs/SERVER.md).

- **Bauen, nicht nur neu starten:** `docker compose restart` startet das alte Image.
- Neue Einstellungen stehen jeweils in `.env.example`; vergleiche mit `diff .env.example .env` und übernimm Neues. Deine `.env` überschreibt ein `git pull` nie.
- Das Schema wird beim Start automatisch ergänzt (nur Tabellen und Spalten kommen hinzu).
- **Reihenfolge mit der App:** erst den Server aktualisieren, dann eine neue App-Version freigeben. Ältere Apps laufen am neuen Server weiter.
- Prüfen nach dem Update: `curl https://dein-server/ping`, im Log „Application started“, in der App eine Stimmung setzen.

Mehr zum Betrieb (monatlich Basis-Images erneuern, wöchentlich Dependabot-Vorschläge prüfen): [`docs/SERVER.md`](docs/SERVER.md).

### 12. Eine eigene App-Version bauen

Die Release-App aus diesem Repository kennt jeden Server (Eingabe in der App). Du **brauchst nur dann einen eigenen Build**, wenn
- dein Server die **Standardadresse** sein soll (`DEFAULT_SERVER_URL` in `android/app/src/main/java/de/nicgeon/couplesapp/core/session/SessionStore.kt`), oder
- ihr den **Google-Weg (FCM) mit eurem eigenen Firebase-Projekt** wollt: Die `google-services.json` gehört in die App, und der Dienstkonto-Schlüssel des Servers muss zum **selben Projekt** gehören.

Wie das geht, steht in [`docs/RELEASE.md`](docs/RELEASE.md): einmalig einen Release-Schlüssel erzeugen (`scripts/setup-release.sh`), die `google-services.json` als Secret `GOOGLE_SERVICES_JSON_BASE64` ablegen (`base64 -w0 google-services.json`, unter Windows PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("google-services.json")) | Set-Clipboard`), dann auf GitHub **Actions > Release > Run workflow**. **Den Schlüssel gut sichern**: Geht er verloren, lässt sich die App nicht mehr aktualisieren. Für lokale Builds siehe [Weiterlesen und Mitwirken](#weiterlesen-und-mitwirken).

### 13. Wenn etwas nicht klappt

| Problem | Ursache und Abhilfe |
|---|---|
| Backend startet nicht, Log: „JWT_SECRET …“ | `JWT_SECRET` in `.env` fehlt oder ist zu kurz. `openssl rand -hex 32`. |
| Backend startet nicht, Log spricht von Schlüssel und Fotos | `JWT_SECRET` oder `SECRETS_KEY` wurde geändert, obwohl Fotos liegen. Alten Wert in `SECRETS_KEY` eintragen. |
| App meldet „Keine Verbindung“ | `curl https://dein-server/ping` von außen. Zertifikat gültig? Proxy zeigt auf den richtigen Port? Nur `https://` geht. |
| Anmelden geht, aber nichts aktualisiert sich live | Der Proxy reicht WebSockets nicht durch (`Upgrade`/`Connection` setzen, großzügiger `proxy_read_timeout`). |
| Fotos hochladen schlägt fehl | Der Proxy begrenzt Uploads: Nginx `client_max_body_size 20m;`. Der Ordner `photos/` muss beschreibbar sein. |
| Zu viele Sperren (429) für alle | `TRUST_PROXY` stimmt nicht: Mit Proxy `true`, ohne `false`. Sonst zählt der Server nur die Adresse des Proxys. |
| `GET /push/status` zeigt `"fcm": false` | `FCM_SERVICE_ACCOUNT_FILE` leer, Pfad falsch (`/run/secrets/fcm.json` im Container) oder Datei nicht lesbar (`chmod 644`). Das Startlog nennt den Grund. |
| FCM an, aber Meldungen kommen nicht an | Projekt der `google-services.json` ≠ Projekt des Dienstkontos (Log: „FCM: Zustellung abgelehnt“); Weg am Gerät nicht gewählt (Konto > Mitteilungen); Mitteilungs-Erlaubnis oder Energiesparmodus am Gerät. |
| Passwort-Reset kommt nicht an | `SMTP_*` leer: der Code steht im Log. Sonst Port/Verschlüsselung prüfen (587 STARTTLS oder 465 TLS). |
| Nach `git pull` nichts Neues | Es muss **neu gebaut** werden: `docker compose up -d --build`. |

---

## Weiterlesen und Mitwirken

- [`backend/README.md`](backend/README.md): Referenz des Servers (Endpunkte, Sicherheit, Push, alle Funktionen)
- [`docs/SERVER.md`](docs/SERVER.md): Server aktualisieren und regelmäßig pflegen
- [`docs/RELEASE.md`](docs/RELEASE.md): App veröffentlichen in zwei Schritten (Schlüssel einmal einrichten, dann ein Klick), stabile Versionen und Vorversionen
- [`docs/NAVIGATION.md`](docs/NAVIGATION.md): wie die App aufgebaut ist (Leiste, Verteiler, Seiten) und warum
- Datenschutz: [`docs/privacy.de.md`](docs/privacy.de.md), [`docs/privacy.en.md`](docs/privacy.en.md)
- [`ROADMAP.md`](ROADMAP.md): Stand, Reihenfolge, Leitlinien und der Plan für die nächsten Funktionen
- [`docs/FORSCHUNG.md`](docs/FORSCHUNG.md): was Beziehungen auf Dauer trägt, mit Quellen, und wie die App dabei abschneidet
- [`CLAUDE.md`](CLAUDE.md): Architektur und Arbeitsweise (auch für Mitwirkende nützlich)

### Aufbau des Repositorys

| Ordner | Inhalt |
|---|---|
| [`android/`](android) | die App: Kotlin, Jetpack Compose, Room, WorkManager, Glance (Widgets); Tests unter `app/src/test`, Render-Prüfstand unter `app/src/render` |
| [`backend/`](backend) | der Server: Ktor, Exposed, Postgres; Docker-Vorlagen, Sicherungsskript, Tests und e2e-Skripte (`backend/e2e/`) |
| [`docs/`](docs) | Betrieb, Veröffentlichung, Navigation, Forschung, Datenschutz und die Bilder dieses README |
| [`branding/`](branding) | App-Symbol als SVG und für Stores |
| [`licenses/`](licenses) | Lizenztexte der mitgelieferten Schriften |
| [`scripts/`](scripts) | Einrichtung des Release-Schlüssels |
| [`.github/`](.github) | Prüfung (`ci.yml`), Veröffentlichung (`release.yml`), Dependabot |

### Lizenz und Sicherheit

- Der Quellcode steht unter der [MIT-Lizenz](LICENSE). Mitgelieferte Schriften und genutzte Bibliotheken haben eigene Lizenzen: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
- Sicherheitslücken bitte nicht öffentlich melden, sondern über das private Melden von GitHub: [`SECURITY.md`](SECURITY.md).

### Bauen

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug     # JDK 25 für den Gradle-Daemon, siehe CLAUDE.md
cd backend && gradle test && gradle shadowJar -x test                  # Gradle 9.x, JDK 17+
```

Die Firebase-Konfiguration (`android/app/google-services.json`) liegt nicht im Repo; ohne sie baut die App ohne den Google-Weg. Für einen Build mit Google-Weg die Datei aus der Firebase-Konsole nach `android/app/` legen.

Die Prüfung (`.github/workflows/ci.yml`: App-Tests, Debug- und Release-Build mit R8, Lint, Backend-Tests und die e2e-Skripte gegen Postgres) läuft nicht bei jedem Push, sondern nur als erster Schritt eines Releases (`release.yml`) und von Hand (GitHub > Actions > CI > „Run workflow“). Vor einem Push also lokal prüfen (Befehle in `CLAUDE.md`).
