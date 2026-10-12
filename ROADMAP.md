# Roadmap

Lebendes Dokument, kein fixer Plan - wird pro Feature aktualisiert statt
nur im Chat-Verlauf mitgeschleppt. **Die Liste wird von oben nach unten
abgearbeitet.** Aufwand: S = Stunden, M = ein bis zwei Sitzungen, L = mehrere
Sitzungen. „Design“ heißt: erst ein Entwurf mit Claude Design, dann die Umsetzung.

## Bereits umgesetzt

- Auth (Registrierung, Login, Passwort-Reset per E-Mail), Pairing (Einladungscode, Deep-Link)
- **Design „Dämmerlicht“**: Wohnzimmer-Startseite (Lampen = Stimmung, Sessel = Haustier, Regal = Quiz,
  Geschenk = Gutscheine, Fenster mit Tageszeit), Listenansicht als Alternative, Hell/Dunkel/System
- Mood-System (21 Moods, Live-Update per WebSocket, Homescreen-Widget)
- Quiz (Packs, Kategorien, Listenansicht mit Fortschritt des Partners, eigene Quizzes per Textdatei oder Builder)
- Haustier (Katze/Hund als Vektorgrafik, füttern/spielen/streicheln mit Abklingzeit, Werte sinken stündlich, Live-Updates)
- Gutscheine über BonBon (gift.g3on.de): Liste, Erstellen, Einlösen/Bestätigen, Web-Zugang
- **Streak**: gemeinsamer Tages-Check-in (Stimmung, Quiz durchgespielt oder Haustier gestreichelt), Pflanze auf dem
  Fensterbrett in 7 Stufen, Sterne im Nachthimmel, Sternschnuppe an Meilensteinen, Streak-Blatt
- **Benachrichtigungen**: lokale Erinnerungen (Streak, Haustier, Jahrestag) und Live-Push mit frei wählbarem
  Zustellweg (UnifiedPush mit beliebigem Server oder optional Google/FCM) für Stimmung, Quiz, Haustier, Streak,
  Verknüpfung und Gutscheine. Siehe `backend/README.md`
- **Konto**: Profil, Paar, Darstellung, Mitteilungen, Sicherheit, eigene Quizzes, Gutscheine im Web, Daten und
  Speicher, Verbindung, Über; Konto löschen; Server-Einrichtung per `docker-compose.example.yml` und `.env.example`

## Leitlinien für alles Neue (gilt ab jetzt für jeden Punkt unten)

1. **Mehrsprachig von Anfang an.** Neue Texte kommen in `strings.xml` (de, später en), nicht fest in den Code. Texte, die
   der Server liefert (Quizfragen, Fragen des Tages), tragen ein Sprachfeld. Push-Nutzlasten bleiben textfrei, die App
   formuliert. Punkt 2 holt die alten Texte nach; je weniger fest verdrahtet ist, desto billiger wird er.
2. **Design zuerst** (Claude Design, hell und dunkel), danach die Umsetzung.
3. **Zukunftssicher entwerfen:** Daten so modellieren, dass der nächste Punkt darauf aufbaut (z. B. ein Ereignisprotokoll,
   das später Haustier-Verlauf, Erinnerungen und Streak speist), statt Einmal-Lösungen.
4. **Sicherheit pro Feature:** Eingaben begrenzen, nur eigene Daten des Paars erreichbar, keine Inhalte in Logs oder Push,
   Rate-Limits bei neuen Endpunkten. Der eigene Sicherheitsdurchgang (Punkt 7) ergänzt das, ersetzt es nicht.
5. **Offline und Bedienhilfen:** Wie bisher offline-fähig, Bildschirmleser-Texte, 48-dp-Tippflächen, „Bewegung reduzieren“.
6. **Tests und Doku:** Unit-Tests für Logik, README/Roadmap aktualisieren, direkt auf `main` arbeiten.

## Reihenfolge

### 1. App-Logo (S bis M, Design)
Launcher-Symbol (adaptive Icon mit Vordergrund/Hintergrund, monochrom für „Themed icons“), Splash-Screen, optional
Benachrichtigungs-Symbol (aktuell eine Glühbirne). Passend zu Dämmerlicht (Violett, Lampe, Pflanze?). Auch als Export für
Store-Eintrag und Favicon der Doku. **Später bedenken:** Store-Grafiken (512 px) und ein Wortbild für die Über-Seite; der
Name der App steht noch als „CouplesApp“ in `strings.xml`, ein Produktname wäre hier zu klären.

### 2. Andere Sprachen, zuerst Englisch (M bis L)
- Alle festen Texte in der App nach `strings.xml` ziehen (Hunderte Stellen, mechanisch), dann `values-en`.
- Datums-, Zahlen- und Pluralformen über Ressourcen und `java.time` mit Locale statt von Hand (z. B. „1 Tag / 2 Tage“).
- Server: Quiz-Packs bekommen ein Sprachfeld, die App fragt in der Sprache der Person; Seeds auf Englisch ergänzen.
  Fehlertexte des Backends bleiben vorerst deutsch, werden aber als Codes ausgeliefert (App übersetzt) - Vorbereitung
  für weitere Sprachen.
- Sprache wählbar unter Darstellung (System, Deutsch, Englisch). Beide Partner dürfen verschiedene Sprachen nutzen.
- **Später bedenken:** Fragen des Tages (Punkt 6) und Minispiele (Wortlisten) brauchen pro Sprache eigene Inhalte.
  Künftige Sprachen: Übersetzungen als einfache Ressourcendatei, keine Codeänderung.

### 3. Haustier realistischer (L, Design)
Heute: drei Aktionen mit eigener Abklingzeit (füttern/spielen 30 min, streicheln 10 min), Werte sinken stündlich.
Ziele:
1. **Aktionen schließen sich aus:** Das Tier ist während einer Aktion beschäftigt (Fressen/Spielen/Streicheln); neue
   Aktionen warten, bis sie vorbei ist. Pro Aktion eine Dauer (Fressen und Spielen z. B. 30 s, Streicheln 5 s), danach ein
   Abklingen, das auch andere Aktionen kurz sperrt. Der Server entscheidet (`409` mit Restzeit), die App zeigt den Zustand.
2. **Sichtbar für beide:** Aktivität und Zeitstempel kommen live an (WebSocket, wie bisher; Push wie bisher), die App
   zeigt „Ben füttert gerade …“ mit der Pose des Tiers und einen kleinen Verlauf („Anna hat gestreichelt, vor 3 Min.“).
3. **Das Tier kann gehen:** Wird sich über längere Zeit nicht gekümmert (z. B. mehrere Tage ohne jede Aktion beider),
   verlässt es das Zuhause. Vorstufen: hungrig und traurig, Warnung per Push, dann „weggelaufen“ (leerer Sessel).
4. **Zurückholen (Wiederbelebung):** Idee: Die Pflanze lockt es zurück (z. B. ein paar gemeinsame Streak-Tage in Folge,
   oder ein gemeinsames Ritual). Offene Entscheidungen: Soll das Tier endgültig verloren gehen können? Geht es nach
   einer Zeit von selbst zurück? Bekommen beide am Ende ein neues Tier mit Erinnerung an das alte?
- **Datenmodell:** Zustand mit `activity`, `activity_ends_at`, `last_care_at`, `away_since` plus ein Ereignisprotokoll
  `pet_events` (wer, was, wann). Das Protokoll liefert den Verlauf und später Einträge für Erinnerungen (Punkt 5).
- **Später bedenken:** mehrere Tiere oder Tierarten, Verknüpfung mit der Streak-Pflanze, Belohnungen (Punkt „Ideen von mir“).
  Zeitlogik gehört auf den Server (eine Wahrheit), die App rechnet nur die Anzeige.

### 4. Streak: Reset nach zwei ignorierten Tagen (S bis M)
Heute: Ein einzelner ausgefallener Tag wird überbrückt, höchstens einmal pro Woche; zwei Tage in Folge ohne gemeinsame
Aktivität setzen die Streak auf null. Zu klären, was genau gewünscht ist: **(a)** wie jetzt, aber ohne die
Wochen-Obergrenze, **(b)** erst am dritten Tag, **(c)** mit einem Zwischenzustand „Pflanze welkt“.
Vorschlag: Die Pflanze welkt am ersten ausgefallenen Tag (sichtbar, mit Push-Warnung, noch zu retten), nach dem zweiten
geht sie ein und die Streak beginnt neu; der Bestwert bleibt. Das passt zu Punkt 3 (Wiederbelebung durch die Pflanze).
- Berechnung bleibt eine reine, getestete Funktion (`computeStreak`); neue Regel = neue Tests, alte Tage bleiben gültig.
- App: Pflanze bekommt einen Welk-Zustand (Design), Streak-Blatt erklärt die Regel, Erinnerung vorverlegen.

### 5. Fotos / Erinnerungen („Memories“) (L, Design)
Zuerst klären, **wo die Fotos liegen**:
- **Eigenes System:** Upload ins Backend (Volume), Vorschaubilder, Größen- und Platzgrenzen je Paar, EXIF/Standort
  entfernen, Zugriff nur für beide, Löschen löscht wirklich. Einfach für alle, aber Speicher und Backups wachsen, und der
  Betreiber sieht die Bilder.
- **Immich:** Jede Person oder das Paar verbindet die eigene Immich-Instanz (URL + API-Schlüssel), die App zeigt ein
  gemeinsames Album. Kein Speicher bei uns und volle Kontrolle, dafür Einrichtung und ein Immich nötig, das beide erreichen.
- **Empfehlung:** Eine Schnittstelle `PhotoSource` mit zwei Anbietern bauen, mit dem eigenen System beginnen (Nutzbarkeit)
  und Immich als zweiten Anbieter (wie bei Push: der Nutzer wählt). Keine Entscheidung ohne Rückfrage.
- **Memories** sind mehr als Fotos: eine Zeitleiste aus Fotos, beantworteten Fragen des Tages (Punkt 6), Meilensteinen
  (Streak 100, Jahrestag) und Haustier-Ereignissen. Darum Ereignisprotokolle einheitlich anlegen.
- **Später bedenken:** Verschlüsselung der Bilder auf dem Server, Backup-Hinweis, Kontolöschung muss Bilder entfernen,
  Datenschutzhinweis vor dem ersten Upload.

### 6. Frage des Tages (M bis L, Design)
Ein Chat, in dem beide jeden Tag dieselbe Frage bekommen. Nach dem eigenen Antworten sieht man die Antwort des Partners
(wenn schon da, sonst sobald sie kommt), danach bleibt alles im Verlauf zur Erinnerung. Die nächste Frage kommt am nächsten Tag.
- **Beispiele:** „Warum liebst du deinen Partner?“, „Was magst du an deinem Partner besonders?“, „Was könnte dir dein
  Partner schenken?“
- **Backend:** Fragenpool mit Sprache und Kategorie; je Paar und Tag eine Frage (Tagesgrenze wie beim Streak, ohne
  Wiederholung); Antworten je Person; Antwort des Partners erst nach der eigenen. Push „Neue Frage“ am Morgen (lokal
  geplant oder vom Backend) und „Dein Schatz hat geantwortet“.
- **Zählt als Aktivität für die Streak.**
- **Inhalt:** Mindestens ein Jahr Fragen in Deutsch und Englisch kuratieren; dazu eigene Fragen der Paare erlauben?
- **Später bedenken:** Fragen als Gesprächsstoff in den Memories (Punkt 5), Export des Verlaufs, Antworten sind sehr
  persönlich: strenge Zugriffsprüfung, keine Inhalte in Push oder Logs, ggf. Ende-zu-Ende-Verschlüsselung prüfen.

### 7. Sicherheit der App sicherstellen (M bis L)
Eigener Durchgang über Backend, App und Betrieb, mit Bericht und Behebung. Bekannte Kandidaten:
- **Zugang:** Login ohne Ratenbegrenzung und ohne Sperre bei Fehlversuchen; Passwortregeln; JWT gilt 30 Tage ohne Widerruf
  (gelöschte Konten werden schon abgelehnt) - Refresh-Token oder Abmelden auf allen Geräten; Passwort-Reset-Codes.
- **Transport:** Die App erlaubt unverschlüsseltes http (`usesCleartextTraffic`) und hat eine feste Standard-IP als Server:
  auf https zwingen (nur Debug darf http), Zertifikats-Pinning prüfen.
- **App:** `allowBackup` und das Sitzungstoken im DataStore (Keystore-Verschlüsselung), Release-Build mit R8/Obfuscation,
  Screenshot-Schutz optional, Intents/Deep-Links härten.
- **Backend:** Eingabelängen und Typen überall, Fehlermeldungen ohne Interna, Logging ohne Daten, Abhängigkeiten
  aktualisieren (Dependabot), Datenbank-Standardpasswörter und offene Ports, CORS, WebSocket-Authentifizierung.
- **Push:** SSRF-Schutz, Ziele maskiert und nie geloggt (erledigt); Firebase-API-Schlüssel auf Paket/SHA-1 beschränken.
- **Betrieb:** Backups verschlüsseln, Geheimnisse nur in `.env`/`secrets/`, Update-Anleitung, Datenschutz (DSGVO: Auskunft,
  Export und Löschung; Konto löschen gibt es schon).
- **Prüfung:** Automatisierte Tests für Berechtigungen (nur eigenes Paar), Fuzzing der Eingaben, ein unabhängiger Review.
- **Empfehlung:** Wegen Fotos und Fragen des Tages (sehr persönliche Daten) die Punkte „Zugang“ und „Transport“ schon vor
  Punkt 5 und 6 erledigen, den Rest hier.

### 8. Ideen von mir (nach Bedarf einsortieren)
Alle klein genug, um zwischen die großen Punkte zu passen. Vorschlag zur Reihenfolge in Klammern.
- **Berührung senden** („Kuss“, „Umarmung“, „Ich denk an dich“) per Tipp aufs Foto oder Widget, kommt als Push mit kleiner
  Animation. Nutzt die vorhandene Live-Infrastruktur und passt zum Thema (S, gut nach Punkt 1).
- **Countdown** zum Jahrestag, Urlaub oder Treffen im Wohnzimmer (Kalender an der Wand) und im Widget (S bis M).
- **Wohnzimmer personalisieren:** Münzen oder Sterne aus Streak und Aktivitäten schalten Dekoration, Pflanzenarten und
  Tierzubehör frei. Gibt dem Haustier und der Streak einen Sinn über die Zahl hinaus (M bis L, nach Punkt 3 und 4).
- **Stimmungsverlauf:** Woche und Monat als Farbstreifen, „So war unsere Stimmung“ (M, braucht ein Ereignisprotokoll der Stimmungen).
- **Widgets erweitern:** Streak mit Pflanze, Frage des Tages, Haustier (M).
- **Gemeinsame Listen:** Wunschliste, Date-Ideen, Bucket List, „Wir wollten schauen“ (M, evtl. mit Zufallsauswahl).
- **Gemeinsamer Kalender:** Termine, Jahrestag, Date-Planung (L).
- **Wochenrückblick:** Zusammenfassung am Sonntag (Streak, Stimmungen, beantwortete Fragen) als Push und Seite (M).
- **Daten-Export und Backup** der eigenen Inhalte (S bis M, passt zu Punkt 7).
- **Release-Vorbereitung:** signierter Release-Build, Verkleinerung (R8), Firebase als eigene Variante (F-Droid ohne Google),
  Store-Eintrag, Datenschutzerklärung, CI (Build und Tests bei jedem Push) (M, vor dem ersten Verteilen an andere).

## Zukünftig

### Minispiele
Gemeinsame Spiele zu zweit. Vorab eine **gemeinsame Spielgrundlage** bauen (Lobby/Einladung, Zug- und Echtzeit-Nachrichten
über WebSocket, Push bei „du bist dran“, Spielstand je Paar), damit jedes Spiel nur noch Regeln und Oberfläche ist.
- **Pixel-Zeichnen und Raten** (wie skribbl.io): eine zeichnet ein Wort auf einem Pixelraster, die andere rät; Wortlisten je Sprache.
- **Schiffe versenken:** rundenbasiert, auch asynchron spielbar (Push bei jedem Zug).
- **Weitere:** Vier gewinnt, Tic-Tac-Toe, Memory mit gemeinsamen Fotos, Wahrheit oder Pflicht, „Wer kennt wen besser?“
  (baut auf dem Quiz auf), Wörter-Duell.
- **Später bedenken:** Ergebnisse als Ereignisse in den Memories, Belohnungen für das Wohnzimmer, Sprache der Wortlisten.

## Ideen für später (unpriorisiert)

- Weitere Quiz-Inhalte und Kategorien
- Mehrere Haustiere oder Tierarten
- Wear-OS-Anzeige für Streak und Stimmung
