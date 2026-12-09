# Roadmap

Lebendes Dokument, kein fixer Plan - wird pro Feature aktualisiert statt
nur im Chat-Verlauf mitgeschleppt. **Die Liste wird von oben nach unten
abgearbeitet.** Aufwand: S = Stunden, M = ein bis zwei Sitzungen, L = mehrere
Sitzungen. „Design“ heißt: erst ein Entwurf mit Claude Design, dann die Umsetzung.

## Bereits umgesetzt

- Auth (Registrierung, Login, Passwort-Reset per E-Mail), Pairing (Einladungscode, Deep-Link)
- **Design „Dämmerlicht“**: Wohnzimmer-Startseite (Lampen = Stimmung, Sessel = Haustier, Regal = Quiz,
  Geschenk = Gutscheine, Fenster mit Tageszeit), Listenansicht als Alternative, Hell/Dunkel/System
- Stimmungen (43 Gefühle in sechs Bereichen, Live-Update per WebSocket, Widgets, siehe Punkte 12 und 12a)
- Quiz (Packs, Kategorien, Listenansicht mit Fortschritt des Partners, eigene Quizzes per Textdatei oder Builder)
- Haustier (Katze/Hund, füttern/spielen/streicheln mit Abklingzeit, Werte sinken stündlich, Live-Updates; wächst in vier Phasen und bewegt sich je Pose, siehe Punkt 2)
- Gutscheine über BonBon (gift.g3on.de): Liste, Erstellen, Einlösen/Bestätigen, Web-Zugang
- **Streak**: gemeinsamer Tages-Check-in (Stimmung, Quiz durchgespielt, Haustier gestreichelt, Frage des Tages, ein Spielzug oder eine Berührung), Pflanze auf dem
  Fensterbrett in 7 Stufen, Sterne im Nachthimmel, Sternschnuppe an Meilensteinen, Streak-Blatt
- **Benachrichtigungen**: lokale Erinnerungen (Streak, Haustier, Jahrestag) und Live-Push mit frei wählbarem
  Zustellweg (UnifiedPush mit beliebigem Server oder optional Google/FCM) für Stimmung, Quiz, Haustier, Streak,
  Verknüpfung und Gutscheine. Siehe `backend/README.md`
- **Konto**: Profil, Paar, Darstellung, Mitteilungen, Sicherheit, eigene Quizzes, Gutscheine im Web, Daten und
  Speicher, Verbindung, Über; Konto löschen; Server-Einrichtung per `docker-compose.example.yml` und `.env.example`

## Leitlinien für alles Neue (gilt für jeden Punkt unten)

Zwei Gruppen: wie die App gebaut wird (1 bis 8) und wofür sie da ist (9 bis 15). Jeder neue Punkt nennt in seiner Beschreibung, welche Beziehungs-Leitlinie er stärkt; die Forschung dahinter steht in [`docs/FORSCHUNG.md`](docs/FORSCHUNG.md).

### Wie die App gebaut wird

1. **Zweisprachig von Anfang an.** Jeder Text kommt in `values/strings.xml` (Englisch) und `values-de/strings.xml` (Deutsch), nie fest in den Code. Inhalte vom Server (Quizfragen, Fragen des Tages, Karten der Spiele) tragen ein Sprachfeld oder sind in beiden Sprachen an derselben Stelle hinterlegt.
2. **Design zuerst:** ein Entwurf mit Claude Design (hell und dunkel), nach Freigabe die Umsetzung.
3. **Zukunftssicher entwerfen:** Daten so anlegen, dass spätere Punkte darauf aufbauen (das Ereignisprotokoll speist Verlauf, Rückblick und Zeitleiste), statt Einmal-Lösungen.
4. **Sicherheit pro Feature:** Eingaben begrenzen, nur Daten des eigenen Paars erreichbar, Rate-Limits für neue Endpunkte, keine Inhalte in Logs. Push-Nutzlasten tragen Typ, Aktion und den Namen (Punkt 16), **nie freie Texte** (Antworten, Notizen, Listenpunkte, Titel, Fotos).
5. **Offline und Bedienhilfen:** offline benutzbar, wo es geht; Bildschirmleser-Texte für jedes Objekt, Tippflächen ab 48 dp, „Bewegung reduzieren“ beachten, nichts Blinkendes, keine Überblendungen oder Aufheller.
6. **Tests und Doku:** Unit-Tests für die Logik, Render-Prüfung für sichtbare Teile, e2e für neue Endpunkte; README, Roadmap und `backend/README.md` nachtragen.
7. **Exportierbar und löschbar von Anfang an:** Jedes Feature mit Paardaten hat einen Abschnitt im Daten-Export, und Konto- und Paarlöschung räumen es mit auf.
8. **Ereignisse mitschreiben:** Was zwischen den beiden passiert, kommt ins Ereignisprotokoll (wer, was, wann; keine Inhalte), damit Rückblick, Zeitleiste und Verläufe echte Daten haben.

### Wofür die App da ist (Beziehung)

9. **Antworten ist wichtiger als Senden.** Jedes Angebot des einen (Stimmung, Antwort, Berührung, gute Nachricht) bekommt beim anderen eine einfache, schnelle Antwortmöglichkeit; die App zeigt, dass etwas angekommen ist und beantwortet wurde.
10. **Gemeinsam statt gegeneinander zählen.** Keine Buchführung zwischen den beiden: Zuneigung (Berührung, Dank, Hilfe) bekommt nie einen Preis und bringt keine Punkte, nichts wird ohne Zustimmung des anderen abgezogen, Fortschritt gehört dem Paar. Wettbewerb gibt es nur im Spiel.
11. **Neues und Abwechslung über Jahre.** Inhalte wiederholen sich nicht schnell und wachsen mit der Beziehung; Anregungen führen zu gemeinsamen Erlebnissen im echten Leben, nicht nur auf dem Bildschirm.
12. **Die App ist eine Brücke, kein Ersatz.** Kurze Besuche, Anstöße für Zeit ohne Handy, sparsame und abschaltbare Meldungen; Erfolg heißt nicht „mehr Zeit in der App“.
13. **Verlust bewusst dosieren.** Welken der Pflanze und Weglaufen des Haustiers bleiben (Entscheidung vom 26.11.2026). Neue Features bestrafen nicht, sondern setzen auf Fortschritt, der nie zurückgeht (wie das Wachstum des Haustiers: ohne Pflege nur langsamer).
14. **Privates bleibt privat.** Antworten des anderen sind erst sichtbar, wenn man selbst geantwortet hat; was bei Streit oder Stress hilft, erscheint nicht in Rückblick, Zeitleiste oder Meldungen.
15. **Forschung als Maßstab.** Jeder neue Punkt nennt das Prinzip aus [`docs/FORSCHUNG.md`](docs/FORSCHUNG.md), das er stärkt, und prüft sich gegen 9 bis 14.

## Reihenfolge

Die großen Punkte kommen zuerst, damit die kleinen danach weniger Aufwand haben: Sprachen und Ereignisprotokoll sind
Grundlagen, auf denen alles Spätere aufbaut, und Fotos sowie Frage des Tages liefern die Daten für den Wochenrückblick.
Die Sicherheit wird in zwei Teile geteilt, damit die persönlichen Daten von Anfang an gut geschützt sind.

### 1. Andere Sprachen, zuerst Englisch (M bis L) – ✅ umgesetzt
- Alle festen Texte in der App nach `strings.xml` ziehen (Hunderte Stellen, mechanisch), dann `values-en`.
- Datums-, Zahlen- und Pluralformen über Ressourcen und `java.time` mit Locale statt von Hand (z. B. „1 Tag / 2 Tage“).
- Server: Quiz-Packs bekommen ein Sprachfeld, die App fragt in der Sprache der Person; Seeds auf Englisch ergänzen.
  Fehlertexte des Backends bleiben vorerst deutsch, werden aber als Codes ausgeliefert (App übersetzt) - Vorbereitung
  für weitere Sprachen.
- Sprache wählbar unter Darstellung (System, Deutsch, Englisch). Beide Partner dürfen verschiedene Sprachen nutzen.
- **Neue Sprache hinzufügen:** `res/values-<code>/strings.xml` anlegen (Vorlage: `values/strings.xml`), Code in `AppLocale.SUPPORTED`,
  `res/xml/locales_config.xml` und Sprachwahl (AppearancePage) ergänzen; Backend: Code in `Localization.SUPPORTED`, Texte in
  `i18n/Localization.kt` und Seed-Pakete in `db/QuizSeed.kt`. Standard bei unbekannter Systemsprache ist Englisch.
- **Später bedenken:** Fragen des Tages („Frage des Tages“) und Minispiele (Wortlisten) brauchen pro Sprache eigene Inhalte (Minispiele: siehe „Sprache der Spiele und des Paars“).
  Künftige Sprachen: Übersetzungen als einfache Ressourcendatei, keine Codeänderung.

### 2. Haustier realistischer (L, Design) – ✅ umgesetzt
Detailseite überarbeitet (nach Entwurf „Haustier-Seite überarbeitet“): die Zimmerecke (`PetCorner`, `PetRoom.kt`) ist wie das Wohnzimmer gebaut (Fliesenboden, gesteppter Teppich, Hängelampe; Napf und Ball zeigen die Sattheit, die Stimmung steht als Chip im Bild), die Werte heißen „Sattheit“ (statt „Hunger“: der Wert steigt beim Füttern) und „Verspieltheit“ mit Symbolkachel, die Handlungen sind gleich große Kacheln mit Ring in der Wartezeit (Füttern trägt bei Hunger einen Honig-Rahmen), der Verlauf folgt dem der Punkte. Inhalt rein in `PetDetailContent.kt`, Logik in `PetDetailLogic.kt`, Render-Test `PetDetailRenderTest`.

**Haustier wächst (November 2026, Entwurf „Haustier wächst“ im Canvas):** vier Phasen Baby, Jungtier, Erwachsen, Alt. Jeder Tag seit der Adoption bringt Wachstum nach dem Tempo des Tages (Grundtempo sinkt ohne Pflege bis 0,3, jede Pflege legt für den Tag etwas drauf; Regeln in `backend/README.md`). Die Grafiken bleiben, die App zerlegt sie in Teile (`PetRig`: Kopf, Schwanz, Ohr, Augen, Pfote, Ball, Herzen, Zzz): Baby klein mit großem Kopf, Jungtier dazwischen, Alt mit silberner Schnauze und silbernen Brauen; jede Pose bewegt sich ruhig (atmen, blinzeln, wedeln, in den Napf tauchen, tatzen, Zzz), „Bewegung reduzieren“ hält still, Widgets bleiben Standbilder. Outfits und Partyhut wachsen und wippen mit dem Kopf, die runde Brille gibt es als Outfit im Shop. Die Haustier-Seite zeigt nur Phase und Alter (kein Ausblick), eine neue Phase kommt als Meldung, im Verlauf und als Moment in der Zeitleiste.
Umgesetzt: Aktionen schließen sich aus (FEED/PLAY 30 s, PAT 5 s, danach 10 s Abklingen, `409 PET_BUSY` mit `retryAt`), Sichtbarkeit für
beide (live per WebSocket, „Ben füttert gerade …“, Verlauf `GET /pet/history`), Vernachlässigung (24 h hungrig, 48 h traurig, 72 h weggelaufen,
jede Stufe einmal per Push `pet_state`), Rückkehr nur durch „Mit Stöckchen locken“ (`POST /pet/lure`): die oberste Stufe der Pflanze wird abgebrochen, der Streak fällt auf den letzten Tag der Stufe darunter (Bestwert bleibt), Ereignisprotokoll `events`
(`pet_*`, `mood_set`, `quiz_finished`, `day_complete`). Entscheidung zu den offenen Fragen: Das Tier geht nie endgültig verloren und kommt
nur durch das Locken mit einem Pflanzenstück zurück (ist die Pflanze leer, wächst sie erst durch einen gemeinsamen Tag). Aktionen am Tier gehen nur online. Ursprüngliche Planung:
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
- **Datenmodell:** Zustand mit `activity`, `activity_ends_at`, `last_care_at`, `away_since` plus ein **gemeinsames Ereignisprotokoll**
  `events` (Paar, Person, Art, Daten, Zeit) für Haustier, Stimmung, Quiz und Aktivität (Leitlinie 8). Es liefert den Verlauf, später
  Einträge für Erinnerungen („Fotos und Erinnerungen“), Stimmungsverlauf und Wochenrückblick („Wochenrückblick“).
- **Später bedenken:** mehrere Tiere oder Tierarten, Verknüpfung mit der Streak-Pflanze, Belohnungen (Wohnzimmer personalisieren).
  Zeitlogik gehört auf den Server (eine Wahrheit), die App rechnet nur die Anzeige.

### 3. Streak: Reset nach zwei ignorierten Tagen (S bis M) – ✅ umgesetzt (Variante c)
Umgesetzt: Fehlt ein gemeinsamer Tag, welkt die Pflanze (erster ausgefallener Tag welk, zweiter stark welk), am dritten zerfällt sie und der Streak
beginnt bei 0 (Bestwert bleibt). Ein gemeinsamer Tag vor dem Zerfall erholt sie; die ausgefallenen Tage zählen nicht mit. Die Wochen-Pause
entfällt. Push je Stufe ab 9 Uhr (`streak_state`). Ursprüngliche Planung:
Heute: Ein einzelner ausgefallener Tag wird überbrückt, höchstens einmal pro Woche; zwei Tage in Folge ohne gemeinsame
Aktivität setzen die Streak auf null. Zu klären, was genau gewünscht ist: **(a)** wie jetzt, aber ohne die
Wochen-Obergrenze, **(b)** erst am dritten Tag, **(c)** mit einem Zwischenzustand „Pflanze welkt“.
Vorschlag: Die Pflanze welkt am ersten ausgefallenen Tag (sichtbar, mit Push-Warnung, noch zu retten), nach dem zweiten
geht sie ein und die Streak beginnt neu; der Bestwert bleibt. Das passt zu „Haustier realistischer“ (Wiederbelebung durch die Pflanze).
- Berechnung bleibt eine reine, getestete Funktion (`computeStreak`); neue Regel = neue Tests, alte Tage bleiben gültig.
- App: Pflanze bekommt einen Welk-Zustand (Design), Streak-Blatt erklärt die Regel, Erinnerung vorverlegen.

### 4. Sicherheit, Teil A: Zugang und Transport (M) – ✅ umgesetzt
Umgesetzt: kurze Zugriffs-Tokens (30 min) mit Refresh-Token und Sitzungen (Geräteliste, einzeln oder überall abmelden, Widerruf wirkt sofort),
Begrenzung und Sperre bei Fehlversuchen, Passwortregeln, Reset-Codes gegen Durchprobieren gesichert, nur https (Debug darf http), Tokens im
Android Keystore verschlüsselt, kein Backup, Standard-Server `https://cp-be.g3on.de`. Zertifikats-Pinning bewusst nicht (eigene Server).
Biometrische App-Sperre: nicht gewünscht. Ursprüngliche Planung:
Vor allen Funktionen mit sehr persönlichen Daten (Fotos, Fragen des Tages) erledigen:
- **Zugang:** Login ohne Ratenbegrenzung und ohne Sperre bei Fehlversuchen; Passwortregeln; JWT gilt 30 Tage ohne Widerruf
  (gelöschte Konten werden schon abgelehnt) - Refresh-Token oder Abmelden auf allen Geräten; Passwort-Reset-Codes.
- **Transport:** Die App erlaubt unverschlüsseltes http (`usesCleartextTraffic`) und hat eine feste Standard-IP als Server:
  auf https zwingen (nur Debug darf http), Zertifikats-Pinning prüfen.
- **App-Token:** `allowBackup` und das Sitzungstoken im DataStore (Keystore-Verschlüsselung).

### 5. Fotos / Erinnerungen („Memories“) (L, Design) – ✅ umgesetzt (Fotos; Zeitleiste mit Fragen und Meilensteinen)
Umgesetzt: Schnittstelle `PhotoSource` mit zwei Anbietern (eigener Speicher und Immich-Album, Wahl unter Erinnerungen > Zahnrad), Upload mit Neu-Kodierung
ohne Metadaten, Vorschaubilder, Platzgrenze je Paar, Zeitleiste nach Monaten, Vollbildansicht mit Beschriftung und Löschen, Datenschutzhinweis vor dem ersten Upload,
Bilderrahmen im Wohnzimmer mit zufälligem Foto (öffnet die Erinnerungen), Kontolöschung räumt Dateien auf. Offen: Push bei neuem Foto, Videos, Verschlüsselung der Dateien
auf dem Server. **Zeitleiste mit Momenten:** `GET /moments` (beantwortete Fragen des Tages, Streak-Meilensteine 7/14/30/50/100 …, die Verbindung, Jahrestage, Haustier weggelaufen/zurückgekommen) mischt sich mit den Fotos nach Tag, dazu Filter Alles/Fotos/Fragen/Meilensteine. **Fotoquelle als Vorschlag:** Eine Person richtet die Quelle ein (Immich-Album oder eigener Speicher), die andere nimmt sie an; ändert die andere, wird die erste erneut gefragt (Backend `photo_source_proposals`, siehe `backend/README.md`). Ursprüngliche Planung:
Zuerst klären, **wo die Fotos liegen**:
- **Eigenes System:** Upload ins Backend (Volume), Vorschaubilder, Größen- und Platzgrenzen je Paar, EXIF/Standort
  entfernen, Zugriff nur für beide, Löschen löscht wirklich. Einfach für alle, aber Speicher und Backups wachsen, und der
  Betreiber sieht die Bilder.
- **Immich:** Jede Person oder das Paar verbindet die eigene Immich-Instanz (URL + API-Schlüssel), die App zeigt ein
  gemeinsames Album. Kein Speicher bei uns und volle Kontrolle, dafür Einrichtung und ein Immich nötig, das beide erreichen.
- **Empfehlung:** Eine Schnittstelle `PhotoSource` mit zwei Anbietern bauen, mit dem eigenen System beginnen (Nutzbarkeit)
  und Immich als zweiten Anbieter (wie bei Push: der Nutzer wählt). Keine Entscheidung ohne Rückfrage.
- **Memories** sind mehr als Fotos: eine Zeitleiste aus Fotos, beantworteten Fragen des Tages („Frage des Tages“), Meilensteinen
  (Streak 100, Jahrestag) und Haustier-Ereignissen. Darum Ereignisprotokolle einheitlich anlegen.
- **Später bedenken:** Verschlüsselung der Bilder auf dem Server, Backup-Hinweis, Kontolöschung muss Bilder entfernen,
  Datenschutzhinweis vor dem ersten Upload.

### 6. Frage des Tages (M bis L, Design) – ✅ umgesetzt (120 Fragen, eigene Fragen der Paare)
Ein Chat, in dem beide jeden Tag dieselbe Frage bekommen. Nach dem eigenen Antworten sieht man die Antwort des Partners
(wenn schon da, sonst sobald sie kommt), danach bleibt alles im Verlauf zur Erinnerung. Die nächste Frage kommt am nächsten Tag.
- **Beispiele:** „Warum liebst du deinen Partner?“, „Was magst du an deinem Partner besonders?“, „Was könnte dir dein
  Partner schenken?“
- **Backend:** Fragenpool mit Sprache und Kategorie; je Paar und Tag eine Frage (Tagesgrenze wie beim Streak, ohne
  Wiederholung); Antworten je Person; Antwort des Partners erst nach der eigenen. Push „Neue Frage“ am Morgen (lokal
  geplant oder vom Backend) und „Dein Schatz hat geantwortet“.
- **Zählt als Aktivität für die Streak.**
- **Inhalt:** Mindestens ein Jahr Fragen in Deutsch und Englisch kuratieren; dazu eigene Fragen der Paare erlauben?
- **Eigene Fragen der Paare (umgesetzt):** Beide können Fragen schreiben (Stift neben dem Titel der Seite): die am längsten wartende wird zur Frage des Tages, nie an zwei Tagen hintereinander, höchstens fünf wartende je Person; der Partner sieht sie erst, wenn sie dran sind (nur die Anzahl vorher). Über der Frage steht „Deine Frage“ oder „Frage von Ben“, auch im Verlauf; Export `own-questions.json`.
- **Später bedenken:** Fragen als Gesprächsstoff in den Memories („Fotos und Erinnerungen“), Export des Verlaufs, Antworten sind sehr
  persönlich: strenge Zugriffsprüfung, keine Inhalte in Push oder Logs, ggf. Ende-zu-Ende-Verschlüsselung prüfen.

### 7. Sicherheit, Teil B: Gesamtdurchgang (M bis L) – ✅ umgesetzt (offen: manuelle Schritte, siehe unten)
Eigener Durchgang über Backend, App und Betrieb mit Bericht und Behebung. Ergebnis:
- **App:** Release-Build mit R8 (verkleinert den Code von 35 auf 4,5 MB; `assembleReleaseTest` baut dieselbe Version mit Debug-Schlüssel zum Prüfen auf dem Gerät),
  optionaler Bildschirmschutz (Konto > Sicherheit, `FLAG_SECURE`), Einladungslinks werden streng geprüft und nie automatisch eingelöst; keine Logs im Release.
- **Backend:** Sicherheits-Header, `no-store`, Größenbegrenzung (256 KB, Upload 16 MB), Begrenzung je Adresse, Einladungscodes gegen Durchprobieren geschützt,
  kaputte Eingaben ergeben 400 statt 500, Startprüfung für `JWT_SECRET`, Grenzen für eigene Quizze (Anzahl, Länge). **Gefunden und behoben:** Antworten und Zurücksetzen auf
  Quizfragen eines fremden Paars, 500 bei leerer Profiländerung.
- **Betrieb:** verschlüsseltes Backup (`backup.sh`), Dependabot, Container ohne Zusatzrechte, Checkliste in `backend/README.md`; **Fotos liegen jetzt verschlüsselt auf der Platte**.
- **Prüfung:** `backend/e2e/security_e2e.py` (Anmeldung überall Pflicht, Paare getrennt, Fuzzing aller Eingaben, WebSocket, Begrenzungen) und Einheitstests; unabhängiger Review durch einen zweiten Durchgang.
- **Unabhängiger Review** (zweiter Durchgang, nur lesend): keine Zugriffsfehler zwischen Paaren, keine Injektion. Behoben: Anfragen ohne Längenangabe (chunked), WebSocket-Frames und -Verbindungen begrenzt, Bild-Dekodierung begrenzt (24 Mio. Pixel, zwei gleichzeitig, keine Metadaten), alle Begrenzungen werden aufgeräumt, Konto-Löschen und Reset-Mail ohne Hinweis auf bestehende Konten.
  **Bewusst offen:** DNS-Rebinding bei Immich/UnifiedPush-Adressen (erst auflösen, dann verbinden), zusätzliche IPv6-Bereiche in der Adressprüfung, WebSockets bleiben nach Abmelden bis zum Verbindungsende offen, `TRUST_PROXY` nur mit Proxy und gebundenem Port verwenden.
- **Noch manuell:** Firebase-API-Schlüssel auf Paket und SHA-1 beschränken (Google-Cloud-Konsole), `SECRETS_KEY` auf dem Server setzen, Backup-Schlüssel anlegen und cron einrichten,
  Dependabot im GitHub-Repository aktivieren. Datenexport und Auskunft (DSGVO) folgen mit Punkt 13.

### 8. Wochenrückblick (M bis L, Design) – ✅ umgesetzt (mit Berührungen, Listen und Countdowns)
Am Sonntag eine Zusammenfassung der Woche als Seite und Push: Streak, Stimmungsfarben, beantwortete Fragen des Tages (die
schönsten Antworten), ein Foto der Woche, Haustier-Ereignisse, Countdown. Mit Texten, Fragen und Bildern, wie gewünscht.
- **Braucht** Fotos und Erinnerungen, Frage des Tages und das Ereignisprotokoll aus „Haustier realistischer“ (Leitlinie 8).
- **Umgesetzt:** `GET /review/week` rechnet den Rückblick aus Ereignisprotokoll, gemeinsamen Tagen, Fragen des Tages und der Fotoquelle (nichts wird extra gespeichert). Seite mit Wochenwechsel, Pflanze, Stimmungsfarben,
  Antwort der Woche, Foto der Woche, Haustier, Quiz und einer Frage fürs Wochenende; Vogel auf dem Bilderrahmen auf der Startseite (Brief im Schnabel ab Sonntag 18 Uhr; nach 20 Sekunden Ruhe springt er auf dem Rahmen hin und her und bringt ihn zum Schaukeln), Push `weekly_review` einmal je Woche.
- **Brief und Teilen:** Die ausführliche Seite ist ein Brief des Vogels (Umschlag, Siegel, Briefmarke, Handschrift in Caveat, Polaroid; „Hallo A und B“, bewusst ohne Geschlechterform). „Teilen“ erzeugt auf dem Gerät eine Karte (PNG) oder den Brief als PDF und gibt sie über das Android-Teilen-Menü weiter; Antworten und Foto sind nur dabei, wenn der Schalter an ist (Standard: aus). Es gibt bewusst keinen öffentlichen Link.
- **Story:** Der Vogel öffnet zuerst eine Story im Stil von „Wrapped“ (bis zu neun Vollbild-Folien: Intro, Pflanze, Stimmungen, Antwort der Woche, Foto, Haustier, Quiz, Frage fürs Wochenende, Abschluss; Folien ohne Inhalt entfallen). Tippen rechts/links, gedrückt halten pausiert, nach unten wischen schließt; „Alle Details ansehen“ führt zur ausführlichen Seite.
- **Ergänzt (nach Punkt 10, 11 und 9):** **Kleine Zeichen** (Küsse, Umarmungen, Stupser, Gedanken, wer wie viel geschickt hat, gemeinsam gehaltene Umarmungen), **Gemeinsam erledigt** (Anzahl je Listenart, dazu höchstens drei Punkte: zuerst die mit Foto aus den Erinnerungen, dann die, die am längsten auf der Liste standen) und **Worauf ihr euch freut** (in der Woche erreichte Termine, beim Jahrestag mit den Jahren; der nächste Termin in der laufenden Woche). Im Brief je ein Abschnitt, in der Story drei neue Folien (nur mit Inhalt; die Story hat bis zu zwölf), auf der Karte und im PDF Zahlen (die Texte der Punkte und die Namen der Termine nur mit dem Schalter „Antworten und Foto“). Backend: `touches`, `lists`, `countdowns` in `GET /review/week`.
- **Punkte der Woche (nach Punkt 17):** `points` in `GET /review/week` (`ReviewMath.pointsOf`: eigene Aktivitäts-Punkte, geschenkt, bekommen, Käufe im Shop; Abzüge, Wiedergutmachungen, Gründe und Angebotsnamen kommen nie vor). Im Brief ein Abschnitt „Punkte“, in der Story eine Folie zwischen Listen und Countdown (nur mit Inhalt), eine Zeile auf Abschlussfolie und Karte, ein Absatz im PDF.
- **Später bedenken:** Rückblick als geteilte Karte zum Aufbewahren, Monats- und Jahresrückblick mit denselben Bausteinen, Stimmungsverlauf.

### 9. Gemeinsame Listen (M, Design) – ✅ umgesetzt
Wunschliste, Date-Ideen, Bucket List und freie Listen. Beide bearbeiten live, Punkte lassen sich abhaken.
- **Wunschliste mit Geheimnis:** Wünsche einer Person sind für die andere eine Inspiration (ggf. „reserviert“, ohne dass die
  Person es sieht).
- **Date-Ideen:** Zufallsauswahl („Heute machen wir …“); erledigte Punkte können ein Foto oder eine Erinnerung bekommen
  (Verbindung zu „Fotos und Erinnerungen“).
- **Umgesetzt:** Übersicht, vier Arten, Live-Abgleich per WebSocket, Wunschliste mit Reservierung (die wünschende Person sieht sie nie), Zufallsidee „Heute machen wir …“, Foto aus den Erinnerungen an erledigten Punkten, Vorschläge in Deutsch und Englisch; Ideenglas neben dem Teppich in der Szene.
- **Dazugekommen:** Ein Wunsch des Partners lässt sich als Gutschein verschenken („Als Gutschein schenken“ an jedem fremden Wunsch: die App legt ihn über die BonBon-Sitzung an und reserviert den Wunsch), und neue Listenpunkte melden sich dem Partner (`partner_list`, höchstens eine Meldung je Liste und Person in 30 Minuten, nie mit Text; Schalter „Listen“ in Konto > Mitteilungen). Export gibt es seit Punkt 13.

### 10. Berührung senden („Kuss“, „Umarmung“) (M, Design) – ✅ umgesetzt
Kleine Gesten per Tipp, die beim Partner live ankommen (Push wie bisher, mit kleiner Animation).
- **Kuss:** einseitig, kommt als Meldung und als Animation, sobald die App offen ist.
- **Umarmung mit gegenseitiger Interaktion:** Eine Person lädt zur Umarmung ein, die andere bekommt es live. **Halten beide
  gleichzeitig** (innerhalb eines kurzen Zeitfensters) gedrückt, läuft bei beiden dieselbe Animation und ein Vibrationsmuster
  gleichzeitig. Nicht rechtzeitig: die Einladung bleibt als „Umarmung wartet“ stehen und lässt sich später nachholen.
- Denkbar danach: **Händchen halten** (beide halten, ein gemeinsamer Herzschlag-Rhythmus), **„Ich denk an dich“**.
- **Technik:** kurzlebige „Berührungs-Sitzung“ im Backend (TTL, Zeitstempel beider Seiten) über die vorhandene WebSocket-
  Verbindung und Push; Vibration über die Haptik-API; „Bewegung reduzieren“ beachten; Ratenbegrenzung gegen Spam.
- **Umgesetzt:** runder Knopf zwischen Teppich und Navigation, Auswahl mit Kuss, Umarmung, Anstupsen und „Ich denk an dich“, Live per WebSocket plus Push (eigener Schalter unter Mitteilungen), Umarmung mit gemeinsamem Halten (3 Sekunden, Herzschlag-Vibration bei beiden), Ratenbegrenzung.
- **Nachgeschärft (Rückmeldung nach dem Test mit dem Testpartner):** Die App zeigt nur „… wartet auf dich“, solange der Partner wirklich auf dem Umarmungs-Bildschirm ist (`partnerHere`); sonst „Umarmung noch offen“ mit „vor N Min. eingeladen“. Umarmungs-Meldungen haben einen eigenen, auffälligen Kanal „Umarmungen“ (Heads-up, zwei deutliche Herzschläge als Vibration, kein Licht) mit der Schaltfläche „Mitmachen“, verschwinden nach 30 Minuten von selbst und werden entfernt, sobald die App offen ist. Wer hält und wartet, schickt dem Partner bis zu drei Erinnerungen (`hug_wait`, mit Abstand). Fängt der Partner bei offener App an zu halten, öffnet sich die Umarmung von selbst und vibriert.
- **Später bedenken:** Schnellzugriff als Widget („Mehr Widgets“), Ereignisse landen im Protokoll und im Wochenrückblick; dieselbe Behandlung (eigener Kanal, Erinnerung) für andere „Ich warte auf dich“-Interaktionen, falls welche dazukommen (Minispiele: „du bist dran“).

### 11. Countdown (S bis M, Design) – ✅ umgesetzt (App, Backend und Widget; Export und Rückblick folgen)
Countdown zum Jahrestag, Urlaub, Treffen oder eigenen Terminen, von beiden bearbeitbar.
- **Der Jahrestag ist der Standard-Countdown:** Sobald unter Konto > Paar ein Datum steht, ist er automatisch dabei (wiederkehrend, nicht löschbar, nur die
  Erinnerungen lassen sich ändern; das Datum bleibt bei Konto > Paar). Ohne Datum zeigt die Seite eine gestrichelte Zeile „Jahrestag – Festlegen“, die dorthin führt.
- **Umgesetzt:** Abreißkalender an der Wohnzimmerwand unter dem Bilderrahmen (noch n Tage, morgen, heute mit Konfetti, leeres „Neu“-Blatt, Symbol des Termins als Abzeichen), Zeile „Countdown“ in der Listenansicht,
  Countdown-Seite (Held-Karte mit Fortschrittsbalken, bevorstehende und vergangene Termine, Anlegen/Bearbeiten/Löschen im Blatt mit acht Symbolen, jährlich ja/nein, Erinnerungen 1 Tag, 1 Woche, 1 Monat vorher; am Tag selbst immer),
  Live-Abgleich per WebSocket (Seite und Wandkalender), Hinweis „Heute ist es so weit!“ (schließbar), Push `countdown` (Mitteilungen > Schalter „Countdowns“, der Jahrestag nutzt seinen bisherigen Schalter; die Meldung nennt nur die Tage, nie den Namen; Tippen öffnet die Seite).
  Die lokale Jahrestag-Erinnerung läuft nur noch ohne eingerichteten Zustellweg. Die Tage rechnet die App nach der Gerätezeit, der Server nach `STREAK_ZONE`.
- **Dekoration zum Jahrestag:** Das Zuhause schmückt sich um den Jahrestag, in Wohnzimmer und Küche: ab 7 Tagen vorher die Wimpelkette (hinter den Lampen), ab 3 Tagen Herzballons an den Türecken, am Tag selbst zusätzlich das Schild „n Jahre“ über der Tür,
  Konfetti mit kleinen Herzen, Partyhüte auf Haustier (passend zu jeder Pose von Katze und Hund, auch in der Zimmerecke der Detail-Seite und der Quiz-Warteseite) und Vogel und in der Küche ein Kuchen auf dem Tisch neben dem Geschenk. Feststehend (nichts blinkt), am Tag danach ist alles weg. Schaltbar unter Konto > Darstellung („Zuhause schmücken“, Standard an);
  das Jahrestag-Blatt weist darauf hin. Nur der Jahrestag schmückt, eigene Termine nicht.
- **Datenmodell** `countdowns` (Titel, Datum, Symbol, wiederkehrend, Erinnerungen, Urheber), Endpunkte und Push-Stufen siehe `backend/README.md`.
- **Später bedenken:** Export (Punkt 13), gemeinsamer Kalender (baut auf `countdowns` auf), Dekoration auch für andere Termine (z. B. Geburtstage).

### 12. Mehr Widgets (M, Design) – ✅ umgesetzt
Acht Widgets auf Glance-Basis (`widget/`), Entwurf „Widgets“ im Design-Artifact:
- **Stimmung** (die beiden Lampen; „Du“ öffnet die Stimmungswahl), **Streak** (Pflanze und Tage in Folge, welkend honigfarben), **Haustier** (Zimmerecke mit Name und Laune, breit mit Sattheits- und Verspieltheits-Balken, ruhiger Punkt bei Hunger),
  **Countdown** (Abreißkalender mit dem nächsten oder einem gewählten Termin, breit mit den folgenden), **Frage des Tages** (Zettel, vier Zustände; die Antworten zeigt es nie, der Fragetext lässt sich ausblenden),
  **Berührung senden** (zwei bis drei Schnelltasten: Kuss, Anstupsen und „Ich denk an dich“ senden direkt, die Umarmung öffnet die Berührungs-Auswahl; die Bestätigung steht vier Sekunden ruhig auf der Taste) und das **Wohnzimmer** (die Szene als Bild mit Tageszeit, Lampen, Pflanze, Haustier, Kalender und Jahrestag-Dekoration, jedes Möbel eine Tippfläche).
- **Größen:** je Widget Querformat und Quadrat (4×1, 2×1, 2×2, 4×2, 4×4 bis 4×5), der Inhalt richtet sich nach der tatsächlichen Größe (`SizeMode.Exact`). **Hell/Dunkel:** pro Widget „Automatisch“ (folgt dem System), „Hell“ oder „Dunkel“.
  **Einrichten** (`WidgetConfigActivity`, beim Anlegen und über „Neu einrichten“): Vorschau, Darstellung, Tasten, Countdown, Frage zeigen. Konto > Widgets zeigt alle mit Vorschau und „Hinzufügen“ (Android fragt nach dem Platz).
- **Daten:** Die Widgets lesen nur einen kleinen Stand auf dem Gerät (`WidgetSnapshot`, DataStore `widget_data`, nicht gesichert, beim Abmelden und Auflösen des Paars gelöscht). Geholt wird er vom `WidgetRefreshWorker`: alle 30 Minuten (solange es ein Widget gibt),
  bei Live-Meldungen, beim Verlassen der App und beim Anlegen; nach Mitternacht zeichnet ein Job ohne Netz neu (die Tage rechnet das Widget nach der Uhr des Geräts). Ohne Netz bleibt der alte Stand mit „Stand 14:02“.
- **Technik:** Glance kann nur fertige Bilder und Layouts: Pflanze, Haustier-Ecke, Kalender, Wohnzimmer, Lampen, Zahlen und die Handschrift des Zettels werden mit denselben Zeichenfunktionen wie in der App zu Bildern (`WidgetArt`, begrenzt auf rund 4 MB je Bild). Runde Flächen sind
  getönte Bilder (`RoundBox`), weil `cornerRadius` erst ab Android 12 greift. Tippziele: `MainActivity.ACTION_OPEN_TARGET` mit `WidgetTarget` (Stimmungswahl, Streak-Karte, Haustier, Frage, Countdown, Quiz, Küche, Erinnerungen, Berührungs-Auswahl).
- **Dazugekommen:** Widget **Punkte** (Sparschwein mit dem eigenen Stand, im Minus honigfarben, ohne Kommentar; nur der eigene Stand liegt im `WidgetSnapshot`) und **Vorschaubilder** im Widget-Auswahlmenü (je Widget ein Bild, deutsch und englisch, erzeugt vom Render-Prüfstand, siehe CLAUDE.md).
- **Noch offen:** Widgets auf dem Sperrbildschirm.

### 12a. Gefühle überarbeiten (S bis M, Design) – ✅ umgesetzt
Auf Wunsch zwischen Punkt 12 und 13 eingeschoben: Die Stimmungswahl hatte 21 Gefühle in einem Raster, ohne Ordnung nach Farbe.
- **43 Gefühle in sechs Bereichen** nach Farbe: Zuneigung (Rosé, 7), Freude (Honig, 8), Neugier (Türkis, 6), Ruhe (Salbei, 7), Stille (Dämmerblau, 7), Anspannung (Terrakotta, 8). Die 21 bisherigen Bezeichner bleiben,
  22 sind neu (Backend `ALLOWED_MOODS`, App `MOOD_OPTIONS`; nichts wird umgeschrieben, ältere Stimmungen und ältere Apps bleiben gültig, ein unbekanntes Gefühl zeigt die ältere App als Namen mit ausgeschalteter Lampe).
- **Jedes Gefühl hat seinen eigenen Ton** im Farbbereich seines Bereichs (`core/theme/MoodPalette.kt`: Farbton läuft durch den Bereich, die Helligkeit wechselt, damit auch Nachbarn gut zu unterscheiden sind; in hellem und dunklem Thema derselbe Ton). Die Lampen im Zuhause, im Widget und die Punkte im Rückblick leuchten in genau diesem Ton,
  im hellen Thema mit feiner dunklerer Kante. Die Farbe trägt nie allein die Bedeutung: der Name steht immer dabei.
- **Neue Auswahl:** Blatt mit Karte „Gerade“, Reitern der Bereiche (bleiben oben, springen zum Bereich), Zeile „Zuletzt“ (die letzten vier, nur auf dem Gerät, beim Abmelden gelöscht) und je Bereich alle Gefühle als Chips (mindestens 48 dp, gewähltes füllt sich im Ton und trägt ein Häkchen).
- **Sprache:** Alle Namen sind in der jeweiligen Sprache (kein „Happy“, „Relaxed“ oder „Flirty“ mehr in der deutschen Fassung; ein Test prüft, dass kein Name in beiden Sprachen gleich ist, außer „Okay“ und „Neutral“).
- **Später bedenken:** Farbnamen je Gefühl („Bens Lampe leuchtet in Himbeere“), eigene Gefühle, Gefühle im Wochenrückblick nach Bereich statt nur der häufigsten Familie.

### 13. Daten-Export (S bis M) – ✅ umgesetzt
Das Paar kann seine Daten herunterladen: eine ZIP-Datei mit JSON und Fotos (Konto > Daten und Speicher > „Deine Daten mitnehmen“). Wichtig für Datenschutz (Auskunft/Übertragbarkeit) und zum Mitnehmen.
- **Ablauf:** Schalter „Fotos mitnehmen“ (mit Größe), Blatt „Passwort bestätigen“ (wie beim Löschen des Kontos), Fortschritt in MB mit „Abbrechen“, danach „Speichern“ (Android-Dateiauswahl) und „Teilen“; die Datei liegt nur im Zwischenspeicher der App und lässt sich entfernen, beim Abmelden wird sie gelöscht.
  Zustände: Fehler, „Gerade erst erstellt“ (wieder möglich in …), zu wenig Platz (Vorschlag „Ohne Fotos erstellen“), offline. Blatt „Was ist drin?“ erklärt den Inhalt.
- **Backend:** `GET /account/export/summary` (Größe, Fotos, Sperre) und `POST /account/export` (Passwort, `photos`; falsches Passwort 403) liefern die ZIP als Strom, ohne sie auf dem Server abzulegen. **Ein Export je Person und 24 Stunden** (`429` mit `Retry-After`; ein abgebrochener Versuch zählt nicht), höchstens zwei gleichzeitig.
- **Inhalt:** `account.json`, `couple.json`, `moods.json`, `daily-questions.json`, `quiz.json`, `lists.json`, `countdowns.json`, `pet.json`, `streak.json`, `activity.json`, `photos/index.json`, `photos/<Jahr-Monat>/…jpg` (entschlüsselt) und eine `README.txt` (de/en). Zeiten in UTC.
- **Nur, was die Person auch in der App sieht:** Antworten des Partners (Frage des Tages, Quiz) erst nach der eigenen Antwort, die Reservierung eigener Wünsche bleibt verborgen (dieselben Regeln wie in den Routen, `listItemDto`/`countdownDto` werden wiederverwendet). Nichts von anderen Paaren.
  Nicht dabei: Gutscheine (BonBon) und Fotos aus Immich (nur ein Hinweis im Index).
- **Leitlinie 7 bleibt:** Ein neues Feature legt seine Daten so ab, dass sie in `ExportBuilder` aufgenommen werden können (neuer Abschnitt dort, Test und e2e ergänzen), und räumt bei Konto- und Paarlöschung auf.
- **Später bedenken:** CSV zusätzlich, verschlüsselte ZIP mit eigenem Passwort, Export für das ganze Paar mit Zustimmung beider, Wiederherstellen aus einem Export.

### 14. App-Logo (S bis M, Design) – ✅ umgesetzt
Zwei Pendelleuchten (Honig und Rosé) im Abendviolett, die sich einander zuneigen; ihr Licht trifft sich in der Mitte, und genau dort leuchtet ein Herz („Gemeinsames Licht“). Die Lampen sind wie im Wohnzimmer gezeichnet. Der Name bleibt **CouplesApp** (englische Namensvorschläge wie „Gloaming“ wurden verworfen).
- **Launcher-Symbol:** adaptiv, als Vektoren: `ic_launcher_background.xml` (Verlauf), `ic_launcher_foreground.xml` (alles Wichtige im Kreis der Schutzzone, Radius 33 von 108), `ic_launcher_monochrome.xml` für „Themed icons“; `mipmap-anydpi/ic_launcher(_round).xml` verweist darauf. Die alten Roboter-Bitmaps sind weg (minSdk 26 kennt adaptive Symbole überall). Das Symbol dient auch als Vorschau der Widgets.
- **Mitteilungen:** `ic_stat_notify.xml` (zwei Lampen und Herz als Silhouette) statt der Glühbirne. `ic_lightbulb` bleibt für die App (Listenansicht) und die Widgets.
- **Startbild:** vor Android 12 der Fensterhintergrund in der Farbe der App, ab Android 12 das Symbol auf demselben Grund (`values-v31`, `windowSplashScreenBackground`), je hell und dunkel (`splash_background`); keine Animation, nichts blitzt auf.
- **Prüfen:** `IconRenderTest` im Render-Prüfstand zeigt das Symbol rund, abgerundet und eckig, in mehreren Größen, einfarbig und als Mitteilung.
- **Export:** `branding/logo.svg` und `branding/store-icon-512.png` (Store-Symbol, später auch Favicon). Die Vektoren und das SVG stammen aus einem Generatorskript des Entwurfs; wer das Logo ändert, ändert beide.
- **Später bedenken:** Store-Grafiken (Feature-Grafik 1024 × 500, Screenshots) und ein Wortbild für die Über-Seite; eigene Vorschaubilder für das Widget-Auswahlmenü.

### 15. Release-Vorbereitung (M) – ✅ vorbereitet, Veröffentlichung wartet auf Schlüssel und Datenschutz-Angaben
Vertrieb: **GitHub-Releases** (signierte APK), **eine** App (FCM bleibt drin und wird nur genutzt, wenn `google-services.json` beim Bauen da war). Eine Veröffentlichung ist ein Klick unter Actions > Release (Version eintragen) oder ein Tag `vX.Y.Z`.
- **Build:** `android/app/build.gradle.kts` liest den Release-Schlüssel aus `android/app/keystore.properties` (in `.gitignore`) oder den Umgebungsvariablen `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; ohne Schlüssel bleibt der Release-Build unsigniert. Versionsname aus `-PversionName` (Standard 1.0.0), der Versionscode folgt daraus (1.2.3 → 10203). R8 ist an, `assembleReleaseTest` prüft sie mit dem Debug-Schlüssel auf dem Gerät.
- **CI** (`.github/workflows/ci.yml`, **nur vor einem Release und von Hand**, nicht mehr bei jedem Push, damit die Actions-Minuten reichen): App-Tests, Debug-Build, Release-Build mit R8 und Lint; Backend-Tests, Fat-JAR und alle e2e-Skripte gegen Postgres. **Release** (`release.yml`, bei Tag `v*.*.*` oder von Hand): ruft zuerst die CI auf, danach signierte APK `CouplesApp-X.Y.Z.apk` und SHA-256-Summe als GitHub-Release (die `mapping.txt` wird nicht veröffentlicht). Die Workflows sind gehärtet: Aktionen auf Commit-SHAs festgenagelt (Dependabot hebt sie an), Leserechte als Vorgabe und Schreibrechte nur im Job „app“, `persist-credentials: false`. Secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, optional `GOOGLE_SERVICES_JSON_BASE64`.
- **Doku:** `README.md` (Einstieg), `docs/RELEASE.md` (Schlüssel einrichten per `scripts/setup-release.sh` oder Android Studio, Veröffentlichen mit einem Klick unter Actions > Release, Checkliste), `docs/SERVER.md` (Server aktualisieren und prüfen, Reihenfolge mit der App), `docs/privacy.de.md` und `docs/privacy.en.md` (Datenschutzerklärung als Entwurf mit Platzhaltern für Verantwortliche Person, Kontakt und Log-Dauer). In der App verlinkt die Über-Seite Datenschutzerklärung und Quellcode.
- **Noch zu tun vor dem ersten Release (siehe Checkliste in `docs/RELEASE.md`):** Schlüssel erzeugen und Secrets eintragen, `assembleReleaseTest` auf dem Gerät prüfen. Erledigt: Lizenz (MIT, `LICENSE`), Drittanbieter-Hinweise (`THIRD_PARTY_NOTICES.md`), `SECURITY.md`, Aufräumen fürs öffentliche Repository (`.gitignore`, keine IDE-Dateien, gehärtete Workflows). Die CI ist auf GitHub grün (Android und Backend inkl. e2e).
- **Später bedenken:** Variante ohne Firebase für F-Droid (Product Flavor), Google Play (Konto, Store-Texte und Bilder aus `branding/`, Datenschutz als Webseite, Datensicherheit-Formular), Lizenzliste der Bibliotheken in der Über-Seite, eigene Update-Hinweise in der App.

### 16. Namen in Benachrichtigungen und Spitznamen (S bis M, Design) – ✅ umgesetzt
**Stand:** Backend (`PUT /pairing/nickname`, Tabelle `partner_nicknames`, `PartnerResponse.nickname` nur für die vergebende Person, `name` und `mood` in der Nutzlast nur über FCM und verschlüsseltes UnifiedPush, Export, Löschung, `e2e/nickname_e2e.py`) und App (Zeile und Blatt in Konto > Paar, `shownName()` überall statt `displayName ?: email`, Meldungstexte mit Namen und Gefühl, Schalter „Namen auf dem Sperrbildschirm“, Hinweis beim Google-Weg, Spitzname in Startseite, Widgets, Rückblick, Listen, Quiz, Haustier, Erinnerungen). Das Gefühl steht nur mit dem Namen in der Meldung; ohne Namen (Klartext-UnifiedPush ohne Namen) setzt die App ihn aus dem lokalen Cache ein, das Gefühl fehlt dann.
Statt „Dein Schatz hat seine Stimmung geändert“ nennt die Meldung den Namen („Ben hat …“), und jede Person kann ihrem Partner einen Spitznamen geben.
- **Entscheidung zu den Meldungen:** Die App soll Open Source und von Google unabhängig sein, der Google-Weg (FCM) bleibt aber eine **ausdrückliche Wahl** für alle, die ihn wollen. Wer ihn wählt, nimmt in Kauf, dass Google die Meldung sieht. Deshalb müssen die Meldungen dort **nicht mehr bewusst vage** sein:
  die Nutzlast trägt künftig den **Namen** (`name`: Spitzname, sonst Anzeigename) und die App formuliert daraus „Ben hat seine Stimmung geändert“. Bei **UnifiedPush** steht der Name nur in der Nutzlast, wenn sie Ende zu Ende verschlüsselt ankommt (Schlüsselsatz, RFC 8291); sonst setzt die App den Namen aus ihrem lokalen Zwischenspeicher ein. Fehlt auch der, bleibt es bei „Dein Schatz“.
  **Grenze bleibt:** freie Texte der Nutzer (Antworten, Listenpunkte, Gutschein-Titel, Terminnamen, Bildunterschriften, Fotos) kommen nie in eine Meldung. **Entscheidung:** Das **Gefühl** darf in der Meldung stehen („Ben fühlt sich verliebt“; es ist ein fester Bezeichner, kein freier Text). Der Hinweis dazu steht in der Beschreibung des Schalters für Stimmungsmeldungen (Konto > Mitteilungen), und der neutrale Sperrbildschirm blendet es mit dem Namen aus.
  **Sperrbildschirm:** bleibt neutral (kein Name), dazu ein Schalter „Namen auch auf dem Sperrbildschirm“ (Standard: aus). **Technik:** `PushDispatcher.notify` bekommt ein Namensfeld, `PushPayload`/`PushEvent` lesen es, Leitlinien in `CLAUDE.md`, `backend/README.md` und `docs/privacy.*` werden angepasst (die Datenschutzerklärung nennt dann ausdrücklich, dass Google beim FCM-Weg den Namen sieht).
- **Spitznamen (Entscheidung):** Eine Person gibt ihrem Partner einen Namen („Bärchen“, „Schatz“). Den **sieht nur die Person, die ihn vergeben hat**: er erscheint in **ihrer** App und in **ihren** Meldungen statt des Anzeigenamens des Partners; der Partner sieht ihn nie. Ohne Spitznamen gilt der Anzeigename. Gespeichert auf dem Server (je Person und Paar, Länge begrenzt, damit er auf allen Geräten gilt), im Export und bei Konto- und Paarlöschung mit aufgeräumt. In der Nutzlast an die vergebende Person steht der Spitzname als `name`.
- **Berührt:** Mitteilungen (`PushEventType.body`), Widgets (Stimmung, Berührung, Haustier), Startseite (Namen unter den Lampen), Wochenrückblick („Hallo A und B“), Brief; ein Texthelfer `partnerLabel()` statt überall `displayName ?: email`.
- **Später bedenken:** Anrede im Brief, das Haustier „kennt“ den Spitznamen.

### 17. Punktesystem mit Shop (L, Design) – ✅ umgesetzt (Gutscheine über BonBon folgen)
**Stand:** Backend (Tabellen `point_entries`, `shop_offers`, `shop_purchases`, `couple_items`, `amends`; Routen unter `/points`; Aktivitäts-Punkte für gemeinsamen Tag, Frage des Tages, Quiz, Haustier und Umarmung mit Tagesdeckel; Meldungen `points`; Export `points.json`; Löschung; `e2e/points_e2e.py`) und App (Sparschwein links am Teppichrand mit Stand, Punkte-Seite mit Verlauf, Schenken und Abziehen mit Wiedergutmachung, Zurücksetzen nur durch den Partner auf den Stand von vor 24 Stunden, Shop mit Angeboten des Partners, eigenes Angebot, Zubehör im Wohnzimmer (Lichterkette, Monstera, Kerzen, Teppich in Rosé, Rahmen, Kissen, Ball, Kaktus), Regeln, Meldungen und Schalter). **Gutscheine:** Ein Angebot lässt sich als Gutschein kennzeichnen (Schalter beim Angebot, `voucher` in `shop_offers` und `shop_purchases`); Reiter „Gutscheine“ im Shop. Kauft der Partner es, stellt die App des Anbietenden den Gutschein über ihre BonBon-Sitzung aus (`VoucherRepository.create`) und bestätigt danach den Kauf; BonBon blieb unverändert, der Stand liegt allein im Couples-Backend. Die „Punkte der Woche“ stehen im Wochenrückblick (Punkt 8). Das Widget „Punkte“ gibt es (siehe Punkt 12). Die Zeile „Zurücksetzen“ nimmt nur eigene Geschenke, Abzüge und Wiedergutmachungen der letzten 24 Stunden zurück, Aktivitäten und Käufe bleiben.
**Eine Währung: Punkte.** Man bekommt sie von seinem Partner, durch gemeinsame Aktivitäten (Streak, Frage des Tages, Quiz, Haustier …) und verliert sie als „Strafe“. Mit Punkten kauft man Dinge.
- **Quellen:** (1) **Geschenk des Partners** mit kurzem Grund („Danke fürs Kochen“, Text begrenzt), (2) **Aktivitäten** (der Wert steht im Ereignisprotokoll, Leitlinie 8: ein Ereignis bekommt einen Punktewert), (3) **Abzug** als Strafe.
  Der Punktestand gehört **einer Person**; er darf **negativ** werden.
- **Strafen als Wiedergutmachung (Idee):** Ein negativer Stand ist eine „Schuld“. Statt Punkte zu bekommen, kann man sie **wiedergutmachen** durch etwas Gutes für den Partner, das aus einem Katalog stammt („Date planen“, „Frühstück machen“, „Abwasch übernehmen“): Der Partner legt die Wiedergutmachung fest oder wählt sie aus, die Person erledigt sie, der Partner bestätigt, die Punkte kommen zurück (derselbe Ablauf wie Gutscheine: anfragen, bestätigen).
- **Shop (eigener Shop zuerst, Entscheidung):** Zwei Arten von Angeboten: **Belohnungen des Partners** (jede Person stellt eine Liste ein, was sie dem anderen bietet: „Massage 50 Punkte“, „Du suchst den Film aus 20 Punkte“; der Partner „kauft“, der Anbietende bestätigt) und **Wohnzimmer-Zubehör** (Dekoration, Pflanzenarten, Tierzubehör, aus „Wohnzimmer personalisieren“; die Szene wird dafür austauschbar gebaut).
- **BonBon (später, Entscheidung):** Der **Kontostand liegt allein im Couples-Backend**. BonBon bekommt **kein** Punktesystem; die Couples-App ist die Ebene dazwischen: Kauft jemand im Shop einen Eintrag „Gutschein“, bucht das Couples-Backend die Punkte ab und **legt den Gutschein über die vorhandene BonBon-Schnittstelle an** (SSO-Assertion wie heute). Nur falls dafür etwas in BonBon fehlt (z. B. Gutschein im Namen einer anderen Person anlegen), wird BonBon (Repo `Nicgeon/bonbon`, dort ändern, nicht hier) ergänzt.
- **Schutz vor Missbrauch (Entscheidung, geändert nach dem Entwurf):** Abziehen braucht **keine Zustimmung** (wäre es nötig, stimmte etwas in der Beziehung nicht). Dafür gibt es einen Weg, Unfug **rückgängig zu machen**: Nur die **andere Person** (nie man selbst) kann den Punktestand **auf den Stand von vor 24 Stunden zurücksetzen** (Menü auf der Punkte-Seite: „Bens Stand zurücksetzen“). Das nimmt die Geschenke, Abzüge und bestätigten Wiedergutmachungen der letzten 24 Stunden zurück, die die zurücksetzende Person selbst gebucht hat (Aktivitäten und Käufe bleiben, sonst gäbe es Gratis-Zubehör oder verlorene Verdienste). Es wird als eigene Gegenbuchung im Verlauf sichtbar (append-only, für beide), die betroffene Person bekommt eine Meldung. Dazu Rate-Limits (Buchungen je Tag, Höchstbetrag je Buchung) und die Kennzeichnung einer Strafe als Spaß.
- **Technik und Leitlinien:** Tabellen `point_entries` (Buchungen, nie überschreiben: Stand = Summe) und `shop_items`; jede Buchung im Ereignisprotokoll; Meldung `points` (mit Namen laut Punkt 16, ohne den Grund); Export und Löschung von Anfang an; Texte de und en; Entwurf mit Claude Design (Punktestand auf der Startseite, Verlauf, Shop, Wiedergutmachung; hell und dunkel).
- **Zubehör (Entscheidung):** Es zählt der **persönliche Stand**. Das Zubehör zahlt, wer es kaufen will, und gehört dem Paar (das Wohnzimmer sehen beide). Eine gemeinsame Kasse gibt es nicht.
- **Später bedenken:** wiederkehrende Aufgaben („Müll rausbringen: 10 Punkte“), Wochenziel mit gemeinsamer Belohnung, „Punkte der Woche“ im Wochenrückblick, Widget „Punktestand“.

### 18. Einrichtung beim ersten Start („Onboarding“) (M, Design) – ✅ umgesetzt
**Stand:** Der Assistent (`onboarding/`) läuft nach der Registrierung als Rundgang mit neun Schritten (Willkommen und Sprache, Mitteilungen, Datenschutz der Anzeige, Darstellung, Widgets, Du und dein Partner, Euer Haustier, Eure Fotos, Fertig; Haustier und Fotos nur mit Partner), beim Anmelden mit einem Konto, das dieses Gerät noch nicht kennt, als Kurzfassung (Meldungen, Bildschirmschutz, Design) und nach einer späteren Verknüpfung als zwei einzelne Schritte (Haustier, Fotos). Er schreibt in dieselben Einstellungen wie Konto (`SessionStore`, `NotifStore`, gemeinsame Bausteine `AppearanceBody`, `PushProviderCard`, `applyNotifPrefs`), jeder Schritt ist überspringbar, Konto > Über startet ihn erneut. Der Haustier-Schritt ersetzt den Dialog in `PetScreen` (`PET_ONBOARDING_SHOWN` ist sein Merker). Der Zustand liegt im `AppViewModel` (übersteht den Sprachwechsel) und im `SessionStore` (beim Abmelden gelöscht; nur ein Hash der E-Mail-Adresse bleibt als „hier schon eingerichtet“). Abweichungen vom Entwurf: Der einzelne Haustier-Schritt trägt keine Zählung „Schritt 7 von 8“; der Übertragungsweg zeigt dieselbe Karte wie Konto > Mitteilungen (mit „Aus“); die Gruppe „Punkte, Gutscheine und Termine“ fasst fünf Meldungen zusammen. Die Umsetzung kam vor der Freigabe des Entwurfs, auf ausdrücklichen Wunsch (alle Punkte der Roadmap in einem Zug).
Nach der ersten Anmeldung (und nach der Registrierung) führt ein kurzer Assistent durch die wichtigsten Einstellungen, damit niemand sie später in Konto suchen muss. Jeder Schritt ist **überspringbar**, hat eine **sinnvolle Vorgabe** und sagt in einem Satz, was er bewirkt. Alles bleibt später unter Konto änderbar; der Assistent schreibt nur in dieselben Einstellungen (`SessionStore`, `NotifStore`), es gibt keine zweite Wahrheit. Er läuft einmal je Gerät und Konto und lässt sich unter Konto > Über erneut starten.
- **Schritte (Entscheidung: das Verknüpfen kommt relativ am Ende, damit der Assistent nie auf den Partner warten muss):**
  1. **Willkommen und Sprache** (Systemsprache vorgewählt, Deutsch/Englisch).
  2. **Mitteilungen und Datenschutz:** Meldungen an/aus, **Übertragungsweg** (UnifiedPush; Google-Weg nur als ausdrückliche Wahl mit einem Satz, dass Google dabei die Meldung sieht, siehe Punkt 16), Schalter je Art (Stimmung, Quiz, Frage des Tages, Berührung, Haustier, Streak, Countdown, Wochenrückblick, Gutscheine, später Punkte), **Namen auf dem Sperrbildschirm** (Standard aus), Zeit der Streak-Erinnerung. Die Android-Berechtigung (ab Android 13) wird erst hier mit Erklärung angefragt, nicht beim Start.
  3. **Datenschutz der Anzeige:** **Screenshots sperren** (`SCREENSHOT_PROTECTION`), Hinweis auf Daten-Export und Konto löschen (nur Verweis, keine App-Sperre: bewusst nicht gewünscht).
  4. **Darstellung:** hell, dunkel oder System (mit Vorschau), **Startseite** als Szene oder Liste, „Bewegung reduzieren“ (Vorgabe aus der Systemeinstellung), Lampen pulsieren, Tageszeit im Fenster, Jahrestag-Dekoration. Eine kleine Vorschau zeigt jede Wahl sofort.
  5. **Widgets:** kurzer Hinweis mit Knopf „Widget hinzufügen“ (nur wo das System es anbietet), sonst Verweis auf Konto > Widgets.
  6. **Du und dein Partner:** Anzeigename, dann **Paar verknüpfen**: eine Person erzeugt den Code und gibt ihn weiter, die andere gibt ihn ein (vorhandene Kopplung, dazu der Jahrestag). Der Schritt **blockiert nichts**: „Später verknüpfen“ ist immer möglich, und solange der Code nicht eingelöst ist, lässt sich der Assistent trotzdem beenden (die App zeigt dann den Hinweis auf die Kopplung wie heute). Wird das Paar später verknüpft, **setzt der Assistent an genau dieser Stelle wieder ein** (Schritt 7 unten).
  7. **Euer Haustier** (gehört jetzt in den Assistenten): Name und Tierart wählen, **erst nachdem das Paar verknüpft ist** (Daten stecken im gemeinsamen Haustier). Ist man schon verknüpft, folgt der Schritt direkt auf Schritt 6; sonst erscheint er beim ersten Start nach der Verknüpfung als einzelner Schritt („Ihr seid verbunden, wählt euer Haustier“). Er ersetzt den bisherigen einmaligen Dialog `PetSettingsDialog` in `PetScreen` (`PET_ONBOARDING_SHOWN` wird zum Merker dieses Schritts). Wer von beiden zuerst wählt, bestimmt den Vorschlag; der andere sieht ihn und kann ihn ändern (wie bisher, gemeinsames Haustier).
  8. **Fertig:** Zusammenfassung der Wahl, „Los geht’s“ führt auf die Startseite.
- **Zusammenspiel:** Wer sich nur **anmeldet** (neues Gerät, bestehendes Konto), bekommt eine **Kurzfassung** (Mitteilungen, Darstellung), weil Name, Paar und Haustier schon da sind. Die Serveradresse für selbst gehostete Server bleibt auf dem Anmeldebildschirm (dort gibt es das Feld schon) und kommt nicht in den Assistenten.
- **Reihenfolge-Hinweis:** Der Assistent soll **nach Punkt 16 und 17** gebaut werden oder die Schritte als **Liste von Einstellungsgruppen** führen, in die neue Features (Namen auf dem Sperrbildschirm, Punkte-Meldungen) ihre Schalter eintragen; sonst müsste er danach noch einmal angefasst werden.
- **Technik und Leitlinien:** Kein neuer Servercode nötig (Name, Paar und Haustier gibt es schon; der Stand des Assistenten je Konto, also welche Schritte erledigt sind, liegt nur lokal im `SessionStore` und wird beim Abmelden gelöscht). Texte de und en mit Präfix `onboarding_`, 48-dp-Tippflächen, Bildschirmleser-Texte, nichts Blinkendes, keine Überblendungen (Wechsel zwischen Schritten ohne Animation bei „Bewegung reduzieren“), Zurück geht einen Schritt zurück, „Überspringen“ immer sichtbar. Tests für die Schrittfolge (Vollversion, Kurzfassung, Wiedereinstieg nach der Verknüpfung) und Render-Prüfstand für jeden Schritt in hell und dunkel; Entwurf mit Claude Design (alle Schritte, hell und dunkel).

### 19. Übersicht und Navigation (M bis L, Design) – ✅ umgesetzt (Schilder, Raumwechsler, Heute-Karte, Leiste mit fünf Plätzen, Verteiler, Konto in drei Gruppen, Hinweiskarte); es fehlt die Rückmeldung nach der Benutzung
Anlass: Die App wirkt überfüllt, und auf der Startseite findet man schwer, wohin man muss. Recherche, Bestandsaufnahme und Plan: [`docs/NAVIGATION.md`](docs/NAVIGATION.md); Entwurf (hell und dunkel, auf den echten Szenenbildern) im Canvas unter „Navigation: …“. **Entschieden:** Die Szene bleibt, die Möbel bekommen Namensschilder als reinen Text, die einzeln verschwinden, sobald man das Möbel einmal benutzt hat (abschaltbar, „Schilder wieder zeigen“ unter Darstellung); der Raumwechsler zeigt beide Räume mit Namen und einen Punkt bei Offenem; eine „Heute“-Karte zeigt das Wichtigste, was offen ist („+n“ öffnet das Blatt „Heute offen“); die Leiste wächst auf fünf beschriftete Plätze (Zuhause, **Ihr zwei**, Berühren, Erinnerungen, Konto) mit zwei gruppierten Verteiler-Seiten; die Stimmung bleibt nur über die Lampen erreichbar; das Konto wird in drei Gruppen sortiert und fachliche Einstellungen ziehen zu ihrem Feature. Schritte: 1 Szene lesbar, 2 „Heute“-Karte, 3 Leiste und Verteiler, 4 Konto, 5 Tiefe und Doppelwege, 6 Hinweis beim ersten Mal, 7 selbst prüfen. Die Ausgangsmessung entfällt auf Wunsch.

**Stand:** Schritt 1 und 2 sind in der App (APK 21): `home/RoomTags.kt` (Schilder, `UiPrefs.roomLabels`, gemerkt in `SessionStore` als `seenTags`), `RoomSwitcher` mit Namen und Punkt, `home/TodayLogic.kt` und `home/TodayCard.kt` (Karte und Blatt „Heute offen“, `UiPrefs.todayCard`), Schalter und „Schilder wieder zeigen“ in Konto > Darstellung; Tests `RoomTagsTest`, `TodayLogicTest`, Render `NavRenderTest`. Schritt 3 (APK 23): `home/HomeTabs.kt`, `HomeNavBar.kt`, `HubLogic.kt`, `Hubs.kt` (Leiste „Zuhause | Ihr zwei | Berühren | Erinnerungen | Konto“, zwei Verteiler-Seiten, „Zurück“ führt zum Verteiler). Schritt 4 bis 7 (APK 24): Konto in drei Gruppen (`account/AccountScreen.kt`, `AccountGroupsTest`), „Eigene Quizze“ auf der Quiz-Seite (`quiz/OwnQuizzes.kt`), „Gutscheine im Web“ als Blatt auf der Gutschein-Seite, Fotoquelle nur noch bei den Erinnerungen, Hinweiskarte beim ersten Öffnen (`home/NavHint.kt`), Tiefen- und Aufgaben-Prüfung in `docs/NAVIGATION.md`. Tests `HomeTabsTest`, `HubLogicTest`, Render `NavHubRenderTest`, `NavRenderTest`, `AccountRenderTest`.

### Räume statt voller Startseite – ✅ umgesetzt (Wohnzimmer und Küche)
Die Startseite hat zwei Räume, zwischen denen man wischt, über die Tür in der Rückwand geht oder oben in der Raum-Leiste wählt:
- **Wohnzimmer:** Stimmung (Lampen), Streak (Pflanze am Fenster), Erinnerungen (Bilderrahmen) samt Wochenrückblick (Vogel), Haustier
  (Sessel) und Quiz (Regal).
- **Küche:** Frage des Tages (Zettel am Kühlschrank), Listen (Ideenglas auf der Arbeitsplatte), Gutscheine (Küchentisch mit dem Geschenk; mehr Gegenstände braucht es dafür nicht).
- Die Navigationsleiste hat nur noch Start, den Berührungs-Knopf in der Mitte und Konto. Der zuletzt offene Raum bleibt erhalten,
  wenn man von einem Möbel zurückkommt.
- **Später bedenken:** weitere Räume (Schlafzimmer für den Countdown, Balkon für die Pflanze, Spielzimmer für Minispiele); die
  Szenen sind nach Räumen getrennt (`LivingRoomScene`, `KitchenScene`), die Tür (`Doorway.kt`) ist für jeden Raum wiederverwendbar.

## Langlebigkeit: Plan nach der Recherche (November 2026)

Was eine Beziehung auf Dauer lebendig hält und wie CouplesApp dabei abschneidet, steht in [`docs/FORSCHUNG.md`](docs/FORSCHUNG.md). Die Stärken (einander kennen, Rituale, gemeinsame Pflege) bleiben; die Punkte unten schließen die Lücken (auf Gesten antworten, mitfreuen, danken, Neues erleben, Stress und Streit) und nehmen die Buchführung aus den Punkten. Sortiert von aufwendig nach einfach; jeder Punkt beginnt mit einem Entwurf mit Claude Design und hält die Leitlinien 1 bis 15 ein (Texte de und en, Export und Löschung, Rate-Limits, keine Inhalte in Push oder Logs, Tests).

**Bleibt bewusst so (Entscheidung vom 26.11.2026):** Die Pflanze welkt und zerfällt, das Haustier läuft weg und wird mit einem Stück der Pflanze zurückgelockt.

### 20. Punkte als gemeinsames Sparschwein (L, Design) – ✅ umgesetzt
**Stärkt:** keine Buchführung zwischen den beiden (Leitlinie 10). **Vorher:** ein eigener Stand je Person, Abziehen ohne Zustimmung, negativer Stand als „Schuld“ mit Wiedergutmachung, Angebote mit Preis, Punkte auch für Umarmung und Streicheln.

**Stand (26.11.2026):** Ein Sparschwein für beide (Stand = Summe aller Buchungen des Paars), gefüllt durch den gemeinsamen Tag (+10), die Frage des Tages (+3 je Antwort), Quiz (+5 je Person) und jede zu Ende gespielte Partie (+6, egal wer gewinnt), höchstens 40 am Tag; Berührung, Umarmung und Haustier bringen nichts mehr. Ausgegeben wird nur im Shop fürs Zuhause. Schenken, Abziehen, Zurücksetzen, Wiedergutmachungen und Angebote sind weg (alte Apps bekommen 410 mit Hinweis), dafür gibt es den **Wunschzettel** ohne Preis: Jede Person schreibt ihre Wünsche, die andere erfüllt sie als erledigt oder als Gutschein über BonBon; nichts wird gezählt. Übergang beim Start: Stände zusammengelegt (von selbst), offene Wiedergutmachungen geschlossen, offene Käufe als Wünsche der Käuferin oder des Käufers samt Rückbuchung, Angebote entfernt, Verlauf bleibt. Die Punkte-Seite zeigt, was diese Woche dazukam, der Rückblick „ihr habt zusammen X gesammelt“. Einen Spaß-Modus mit dem alten Spiel gibt es bewusst nicht (Entscheidung vom 26.11.2026). Die Zeile „Abenteuer +15“ kommt mit Punkt 23.
- Ein Topf für das Paar: Beide zahlen ein, beide kaufen daraus (Zubehör, Look, Überraschungen). Die bisherigen Stände werden zusammengelegt.
- Kein Abziehen, keine Schuld; offene Wiedergutmachungen werden geschlossen. Versöhnung übernimmt Punkt 26, ohne Punkte.
- Punkte nur für gemeinsames Tun (gemeinsamer Tag, Frage des Tages, Quiz, Spiele, Abenteuer aus Punkt 23), nicht mehr für Berührung, Umarmung und Streicheln.
- Angebote verlieren ihren Preis und werden ein Wunschzettel („Was ich mir von dir wünsche“); Gutscheine über BonBon bleiben, ohne Punkte.
- Anzupassen: Sparschwein, Punkte-Seite, Widget, Rückblick, Export, Meldungen, Regeln, `PointsEngine`. Vor dem Entwurf entscheiden: Bleibt das heutige Spiel als ausdrücklicher Spaß-Modus wählbar?

### 21. Träume und Ziele (L, Design) – ✅ umgesetzt
**Stärkt:** gemeinsame Bedeutung und den Michelangelo-Effekt (Prinzip 8), Leitlinien 9 und 13.

**Stand (27.11.2026):** Die Pinnwand hängt in der Küche zwischen Fenster und Theke (Schild, Zeile in der Liste und im Verteiler „Ihr zwei“). Träume gehören beiden ohne Annehmen, mit Horizont und Stand; „Termin festlegen“ legt einen Countdown an, „Erlebt!“ nimmt Tag und freiwillig ein Foto der Erinnerungen und wird ein Moment in der Zeitleiste. Ziele je Person ohne Frist, mit nächstem kleinen Schritt; die andere Person feuert mit drei festen Reaktionen an (Grundstein für Punkt 27). Das Jahresgespräch öffnet sich sieben Tage vor bis zwei Wochen nach dem Jahrestag (Heute-Karte und Karte auf der Pinnwand): das Jahr in Zahlen, drei Fragen zum Reden ohne Handy, Träume fürs nächste Jahr, danach ein Moment. Ohne Punkte, Meldungen ohne Text, Export `dreams.json`. Die Kühlschrank-Uhr bleibt.
- Gemeinsame Träume mit Horizont (dieses Jahr, in fünf Jahren, irgendwann) und Stand (geträumt, geplant, erlebt); ein erlebter Traum wird ein Moment in der Zeitleiste.
- Persönliche Ziele je Person; der andere kann anfeuern (feste Reaktionen, siehe Punkt 27). Ziele haben keine Fristen, die ablaufen.
- Jahresgespräch am Jahrestag (vom Countdown angestoßen): Was haben wir erlebt, was nehmen wir uns vor.
- Ein neues Möbel als Einstieg (z. B. eine Pinnwand im Wohnzimmer) mit Zeile in der Liste und Schild.

### 22. Wochengespräch (M bis L, Design) – ✅ umgesetzt
**Stärkt:** Rituale, Dankbarkeit, Mitfreuen (Prinzipien 8, 3, 2), Leitlinien 9 und 14. Baut auf dem Wochenrückblick (Punkt 8) auf.

**Stand (27.11.2026):** Ab Sonntag 18 Uhr (mit dem Brief des Vogels) bis zum nächsten Sonntag schreibt jede Person für sich einen Brief auf Briefpapier: bis zu drei Dinge, die ich an dir geschätzt habe (mindestens eins), was gut lief, einen Wunsch, einen Plan für ein Date (mit Vorschlägen aus den Date-Ideen). Der Entwurf speichert sich von selbst; „Versiegeln“ schließt ihn, ändern geht bis zum Öffnen. Erst wenn beide versiegelt haben, öffnen sich die Briefe: oben als Zettel, was die andere Person an mir geschätzt hat, darunter beide Seiten; ein Date lässt sich auf die Date-Ideen setzen oder als Countdown planen; dann „Handys weg“. Einstieg über die letzte Folie der Story, die Karte unter dem Brief der Woche, die Heute-Karte (nur wenn die andere Person schon fertig ist) und die Meldungen „versiegelt“ und „Briefe offen“ (ohne Text, Schalter des Wochenrückblicks). Im Brief der Woche steht danach „Euer Gespräch“ (im PDF nur mit „Antworten und Foto“). Ohne Punkte; beim Versiegeln zählt der Tag für mich, beim Öffnen für beide. Export `week-talks.json`.
- Der Rückblick am Sonntag bekommt einen Gesprächsteil von etwa zehn Minuten: drei Dinge, die ich an dir geschätzt habe, was gut lief, ein Wunsch für die nächste Woche, ein Plan für ein Date.
- Antworten des anderen erst sichtbar, wenn man selbst fertig ist (wie bei der Frage des Tages); der Rest des Abends gehört dem Gespräch, nicht der App.
- Die Danke-Zettel der Woche (Punkt 24) erscheinen hier, sobald es sie gibt. Zählt als gemeinsame Sache für den Streak.

### 23. Abenteuer-Karten (M, Design) – ✅ umgesetzt
**Stärkt:** gemeinsam Neues erleben (Prinzip 4), Leitlinien 11 und 12.

**Stand (07.12.2026):** Ein gepackter Rucksack steht im Wohnzimmer vor dem Regal neben der offenen Tür (Schild, Zeile in der Liste und im Verteiler „Ihr zwei“, Gruppe Planen). Alle zwei Wochen (montags) kommen drei Karten aus einem Katalog mit 72 Karten in sechs Arten (Neues lernen, Draußen, Kochen, Kultur, Kleiner Nervenkitzel, Zu Hause; je Karte Dauer und Kosten, de und en an derselben Stelle); zuerst kommt Neues, nie Erlebtes oder Laufendes, Nichtgewähltes später wieder. Merken, vorschlagen, „Bin dabei“ oder „Lieber ein anderes“ (still, die Karte geht zurück in den Stapel), Termin als Countdown, „Erlebt!“ mit Tag und Foto der Erinnerungen wird ein Moment und ein Stempel im Abenteuer-Pass. Eigene Karten. Entscheidung des Nutzers: ein erlebtes Abenteuer bringt beiden je +10 ins Sparschwein (außerhalb der Tagesgrenze, höchstens zwei am Tag). Meldungen ohne den Text der Karte (Schalter „Abenteuer“), Heute-Karte, wenn ein Vorschlag wartet, Export `adventures.json`.
- Ein Katalog neuer gemeinsamer Erlebnisse in de und en (an derselben Stelle in beiden Sprachen, wie die Wortlisten der Spiele), in Kategorien wie Neues lernen, Draußen, Kochen, Kultur, kleiner Nervenkitzel, zu Hause.
- Alle ein bis zwei Wochen drei Karten; einer schlägt vor, der andere nimmt an (das Muster der Fotoquelle). Geplant wird über einen Countdown, danach kommt ein Foto in die Erinnerungen und ein Moment in die Zeitleiste. Eigene Karten möglich.
- Nie Pflicht, nichts läuft ab, kein Verlust.

### 24. Dankbarkeitsglas (M, Design) – ✅ umgesetzt
**Stärkt:** Dank ohne Gegenwert (Prinzip 3), Leitlinien 9 und 10.

**Stand (08.12.2026):** Ein Einmachglas mit Korken, rosé Schleife und gefalteten Zetteln steht in der Küche auf dem Kühlschrank neben der Uhr (Schild „Danke-Glas“, Zeile in der Liste und im Verteiler „Ihr zwei“, Gruppe Täglich). „Danke sagen“: ein Zettel bis 140 Zeichen auf Papier in fünf Farben, mit drei Anfängen zum Antippen, höchstens zehn am Tag. Die andere Person sieht „Ein neuer Zettel von …“ (Heute-Karte und ein rosé Zettel am Glas, bis er aufgefaltet ist; den Text liefert der Server erst beim Auffalten) und kann mit einem Herz antworten („… hat sich gefreut“). Entscheidungen des Nutzers: der eigene Zettel lässt sich zurücknehmen, solange er noch gefaltet ist; „Einen Zettel ziehen“ holt einen älteren Zettel zum Wiederlesen (am liebsten älter als 30 Tage). „Aus dem Glas“ zeigt alle Zettel beider, neueste zuerst, ohne Zahl je Person; das Glas füllt sich sichtbar. Im Wochengespräch (Briefe offen) „Eure Zettel dieser Woche“, im Brief der Woche „Aus dem Dankbarkeitsglas“ (im PDF nur mit „Antworten und Foto“). Ohne Punkte; ein Zettel zählt für den Streak wie eine Berührung. Meldungen ohne Text (Schalter „Dankbarkeitsglas“ in der Gruppe Stimmung und Berührungen), Export `thanks.json`.
- Ein neues Möbel in der Küche (ein Glas mit Zetteln) samt Zeile in der Liste und Schild.
- Ein kurzer Dank (begrenzte Länge) landet als Zettel beim anderen; der kann mit einem Herz antworten. Nie gezählt, nie verglichen, keine Punkte.
- Meldung ohne Text („Ben hat dir einen Danke-Zettel geschrieben“); die Zettel der Woche im Wochengespräch und im Rückblick.

### 25. Gute Nachricht teilen (M, Design) – ✅ umgesetzt
**Stärkt:** sich mitfreuen (Prinzip 2), Leitlinie 9.

**Stand (09.12.2026):** „Freu dich mit mir!“ ist ein Blatt über allen Seiten: Nach einem Gefühl aus dem Bereich Freude bietet es das Stimmungsblatt an (oben „Gerade gesetzt · Stolz · Leuchtet“, unten „Nur die Stimmung“), außerdem steht es als fünfte Zeile im Berühren-Blatt und auf der Seite „Gute Nachrichten“ (Verteiler „Ihr zwei“, Gruppe Täglich). Text bis 200 Zeichen mit drei Anfängen zum Antippen, höchstens zehn am Tag. Auf Wunsch des Nutzers kann ein kurzes Video als **Story** dazu: höchstens 20 Sekunden, aus der Kamera-App (ohne Kamera-Recht der App) oder der Galerie, auf dem Gerät auf 720p verkleinert (Media3 Transformer, etwa 2,5 Mbit/s), verschlüsselt gespeichert wie Fotos und nach 24 Stunden gelöscht (stündlich, `debug tick --only stories`); abgespielt wird erst nach einem Tippen. Die andere Person sieht die Nachricht groß, darunter „Frag nach“ mit vier Anstößen („Wie hat sich das angefühlt?“, „Wie feiern wir das?“, „Erzähl mir alles!“, „Was war das Schwerste daran?“), die vorn in die Antwort kommen, und eine Antwort bis 300 Zeichen (eine je Nachricht). Die Heute-Karte nennt eine Nachricht, die auf meine Antwort wartet, ganz vorn (antworten ist wichtiger als senden). In der Zeitleiste bleibt nur der Text samt Antwort (Moment `good_news`, Filter Meilensteine). Ohne Punkte; Teilen und Antworten zählen für den Streak. Meldungen `good_news` (`new`, `reply`, still `changed`) ohne Text, Schalter „Gute Nachrichten“ (Gruppe Stimmung und Berührungen), Export `good-news.json` (ohne Video).
- „Freu dich mit mir!“: eine kurze gute Nachricht, auch direkt aus dem Stimmungsblatt bei freudigen Gefühlen.
- Beim anderen Antwort-Anstöße, die nachfragen statt nur nicken („Wie hat sich das angefühlt?“, „Wie feiern wir das?“), dazu eigener Text.
- Moment in der Zeitleiste; Meldung ohne Text.

### 26. Streithilfe „Wenn’s knirscht“ (M, Design) – ✅ umgesetzt
**Stärkt:** gut streiten und versöhnen (Prinzip 7), Leitlinien 10 und 14. Ersetzt die Wiedergutmachung aus den Punkten (Punkt 20).

**Stand (09.12.2026):** Seite „Wenn’s knirscht“ (Verteiler „Ihr zwei“, Gruppe Täglich; ein ruhiger Verweis unten im Berühren-Blatt) mit drei Wegen. **Auszeit nehmen:** 20, 25 oder 30 Minuten; die andere Person bekommt nur den festen Satz „Anna braucht kurz Ruhe und kommt in 20 Minuten zurück.“ und sieht auf der Seite „Gib Anna die Zeit …“; wer die Auszeit nimmt, sieht „Durchatmen.“ mit einem Ring der verbleibenden Minuten (ohne Bewegung), drei Tipps und „Ich bin schon so weit“ (dann bekommt die andere Person „… ist wieder bereit.“). Die sanfte Erinnerung am Ende („Die Auszeit ist vorbei. Bereit, wieder aufeinander zuzugehen?“) stellt jedes Handy selbst (WorkManager); der Server hält die Auszeit nur im Speicher, bis sie vorbei ist (stündlich aufgeräumt, `debug tick --only pauses`). **Versöhnen:** auf Wunsch des Nutzers ein eigener Satz (bis 300 Zeichen, höchstens zehn am Tag), die sieben festen Sätze sind Anfänge zum Antippen; die Meldung trägt nie den Text. Die andere Person antwortet mit einem von drei festen Sätzen („Ja, gern“, „Ich brauche noch ein bisschen“, „Danke, dass du das sagst“); die Heute-Karte nennt eine gereichte Hand noch vor allem anderen. Die Sätze bleiben für beide auf der Seite lesbar und stehen im Export (`reconcile.json`), aber nie im Rückblick, in der Zeitleiste oder einer Statistik (kein Ereignisprotokoll, kein Streak, keine Punkte). **Sanft anfangen:** Gefühl, „… weil“, „Ich wünsche mir …“ werden ein Satz in Ich-Form zum Kopieren; das bleibt auf dem Gerät. Meldungen `quarrel` (`pause` mit Minuten, `back`, `hand`, `reply` mit festem Schlüssel, still `changed`), Schalter „Wenn’s knirscht“ (Gruppe Stimmung und Berührungen).
- Auszeit: Wer zu aufgewühlt ist, sagt „Ich brauche kurz Ruhe und komme zurück“ (20 bis 30 Minuten); der andere bekommt das als feste Meldung, beide eine sanfte Erinnerung am Ende.
- Versöhnungssätze zum Antippen („Ich habe überreagiert“, „Lass uns noch mal von vorn anfangen“, „Ich verstehe deinen Punkt“); gesendet wird nur die Nummer des Satzes.
- Hilfe für einen sanften Einstieg („Ich fühle …, weil …, ich wünsche mir …“), bleibt auf dem Gerät.
- Erscheint nirgends in Rückblick, Zeitleiste oder Statistik; auf dem Server nur, was zum Zustellen nötig ist.

### 27. Auf Gesten antworten (S bis M, Design) – offen
**Stärkt:** auf kleine Gesten eingehen und Stress gemeinsam tragen (Prinzipien 1 und 6), Leitlinie 9.
- Tippen auf die Lampe des Partners bietet Antworten an: „Ich denk an dich“ (als Berührung), „Erzähl mir davon“, „Brauchst du was?“.
- Bei belastenden Gefühlen kann man angeben, was gerade hilft (zuhören, ablenken, anpacken, Ruhe); der andere sieht es an der Lampe.
- Reaktionen auf die Antwort zur Frage des Tages („Das wusste ich nicht“, Herz, „Erzähl mehr“); der Absender sieht, dass geantwortet wurde.

### 28. Fragen nach einem Jahr wiederholen (S bis M, Design) – ✅ umgesetzt
**Stärkt:** einander auf dem Laufenden halten (Prinzip 5), Leitlinie 11.

**Stand (09.12.2026):** Höchstens alle 30 Tage ist die Frage des Tages eine „Frage von damals“: eine Frage aus dem Pool, die beide vor sechs bis zwölf Monaten beantwortet haben, die älteste zuerst und jede nur einmal (eigene Fragen nie, und nicht, wenn derselbe Schlüssel inzwischen schon wieder gefragt wurde; `DailyRepeat` im Backend, rein und getestet). Die Karte trägt „Von damals“ und „Schon einmal gefragt am …, vor n Monaten“. Vor der eigenen Antwort ein Hinweis, dass die alten Antworten danach kommen (der Server liefert sie erst dann); danach „Damals und heute“ je Person nebeneinander, damals auf Papier in Handschrift, die heutige Antwort der anderen Person verdeckt, bis sie geantwortet hat; haben beide geantwortet, die Karte „Was hat sich verändert?“. Verlauf und Zeitleiste zeigen das Zeichen „Wiederholt“ und den ersten Tag, die Heute-Karte „Eine Frage von damals“ in Türkis, die Morgenmeldung `daily_new` mit Aktion `repeat` einen eigenen Satz. Im Export steht bei der Frage `repeatOf` (Tag des ersten Fragens). Ohne Punkte, ohne Vergleich.
- Etwa einmal im Monat kommt als Frage des Tages eine, die ihr vor sechs bis zwölf Monaten beantwortet habt.
- Nach dem Antworten stehen die Antworten von damals und heute nebeneinander („Was hat sich verändert?“). Die Daten liegen schon vor.

### 29. Zusammen offline (S, Design) – offen
**Stärkt:** gemeinsame Zeit ohne Bildschirm (Prinzip 4, „Handy nicht statt Partner“), Leitlinie 12.
- Einer startet eine Handy-weg-Zeit (30, 60 oder 90 Minuten), der andere nimmt an; Meldungen ruhen auf beiden Geräten, im Wohnzimmer brennt eine Kerze.
- Danach zählt es als gemeinsame Sache für den Streak und als Moment; ein früheres Ende hat keine Folgen.

### 30. Benachrichtigungen überarbeiten (M, Design) – offen
**Wunsch des Nutzers (07.12.2026):** Bisher sehen alle Meldungen bis auf den Text gleich aus. Sie sollen auf einen Blick unterscheidbar sein, durch Bilder, Schrift und andere Kennzeichen.
- Je Art ein eigenes kleines Symbol in der Statusleiste und eine eigene Akzentfarbe, in denselben Tönen wie Möbel und Heute-Karte: Stimmung (Lampe), Berührung (Herz), Spiel (Spielbrett), Haustier (Pfote), Frage des Tages (Sprechblase), Countdown (Kalender), Pinnwand (Nadel), Wochengespräch (Siegel), Sparschwein (Münze), Abenteuer (Rucksack), Gutscheine (Ticket).
- Ein großes Bild je Art, das die App aus Typ und Aktion selbst zeichnet: die Lampe in der Farbe der Stimmung, das Haustier in seiner Pose, das Logo des Spiels, Kuss oder Umarmung als Zeichnung, der Wandkalender mit den Tagen. Geht es um die andere Person, steht ihr Name samt Initiale vorn (Gesprächsstil mit Person).
- Schrift: Name und Kernwort fett, aufgeklappt eine zweite Zeile mit Stand oder Zahlen (nie Inhalte, Leitlinie 14). Die Schriftart selbst gibt Android vor; eigene Schrift geht nur im großen Bild.
- Aktionen direkt aus der Meldung, wo es passt (Berührung zurückschicken, „Bin dabei“, Spiel öffnen), passend zu Punkt 27.
- Eigene Kanäle je Bereich, damit sich Ton und Vibration in den Android-Einstellungen je Art wählen lassen; Meldungen derselben Art werden gebündelt.
- Bleibt: neutrale Kurzfassung auf dem Sperrbildschirm (`NotifPrefs.lockNames`), keine Inhalte in der Nutzlast, nichts Blinkendes; Farbe nie allein, immer mit Symbol und Text.

## Bekannte Probleme

_Zurzeit keine offenen Probleme._

**Behoben:** Rückmeldungen nach dem Test auf dem Gerät (2026-11-15). (1) Das Berühren-Blatt (Kuss, Umarmung, Anstupsen, Gedanke) fuhr nur halbhoch aus und schnitt die untere Zeile ab: Es öffnet jetzt voll (`skipPartiallyExpanded`) und scrollt bei wenig Platz; dasselbe gilt für das Streak-Blatt und das Locken-Blatt der Haustier-Seite, damit alle Blätter der App gleich öffnen. (2) Der Verlauf der Haustier-Seite nannte das Tier nicht („Du hast gefüttert“): Jetzt steht sein Name im Satz („Du hast Mimi gefüttert“, „Ben hat mit Mimi gespielt“, en: „You fed Mimi“).

**Behoben:** Zweite Sicherheitsdurchsicht (2026-10-28): Backend-Routen (Auth, Sitzungen, Zugriff, Punkte/Shop-Wettläufe, Fotos, Push-Ziele, BonBon, Löschung) erneut durchgegangen. Ein konkreter Befund: Einladungscodes wurden mit dem vorhersehbaren `kotlin.random.Random` erzeugt; jetzt `SecureRandom` (wie Reset-Codes und Sitzungs-Geheimnisse). Der Code verbindet zwei Konten zu einem Paar (voller Datenaustausch), also muss er unvorhersehbar sein. Format und Variation prüft `security_e2e.py`. Alles Übrige war sauber oder steht schon als Restrisiko unten.

**Behoben:** App-Check (2026-10-27): Backend und App auf Sicherheitslücken, Fehler und Unstimmigkeiten durchgesehen.
- **Streak:** Spielzüge, Annehmen einer Einladung und Berührungen (gesendet; geschaffte Umarmung für beide) füllten den Streak nicht, die Frage des Tages stand nicht in den Texten. Jetzt zählt alles zwischen den beiden (`recordActivity`), Texte de/en und e2e angepasst.
- **Aufräumen getrennter Paare (Fehler):** Haustier und eigene Quizze hängen per Fremdschlüssel am Paar; das Löschen der Paar-Zeile nach 30 Tagen scheiterte daran, und weil der stündliche Lauf es mit dem Löschen abgelaufener Codes in einer Transaktion machte, blieb auch das liegen. Jetzt eine Stelle für Kontolöschung und Aufräumen (`deleteCoupleData`), `CleanupTest`. Dazu bekamen getrennte Paare bis zu 30 Tage „Haustier hungrig“-Meldungen; Haustier-Arbeiten laufen nur noch für verbundene Paare.
- **Live-Verbindungen:** Abmelden, ein widerrufenes Gerät, „Überall abmelden“, Passwort-Reset und Kontolöschung schlossen offene Websockets nicht (das Gerät bekam weiter Stimmung, Haustier, Berührungen). Jetzt schließen sie sie (`SocketRegistry.closeSessions`).
- **Adressen:** `IMMICH_ALLOW_PRIVATE=1` schaltete alle Adressprüfungen ab; jetzt bleiben Link-Local (Cloud-Metadaten), „alle Adressen“, Multicast und Reserviertes samt IPv6-Übergangsadressen (NAT64, 6to4) gesperrt, die Albumliste ist begrenzt. E-Mail-Adressen mit Komma oder Strichpunkt (mehrere Empfänger der Reset-Mail) werden abgelehnt; die Mail geht im Hintergrund, mit Zeitgrenzen, Pflicht-STARTTLS und Zertifikatsprüfung (`SMTP_INSECURE=true` nur für ein lokales Relay ohne TLS).
- **App (Netz und Warteschlange):** Der HTTP-Client wiederholte jede Anfrage bei Zeitüberschreitung oder Serverfehler, auch POST: Eine verlorene Antwort hätte eine Buchung, einen Kauf, einen Listenpunkt oder ein Foto doppelt angelegt. Jetzt wiederholt er nur Lesen, Ersetzen und Löschen und POST nur, wenn die Verbindung gar nicht zustande kam (`RetryPolicy`). Die Offline-Warteschlange (`SyncWorker`) hielt bei einer dauerhaft abgelehnten oder nicht lesbaren Aktion alle dahinter für immer auf; jetzt wird sie verworfen (`isPermanentFailure`).
- **Betrieb:** Fehler der stündlichen Arbeiten (Aufräumen, Haustier, Fragen, Rückblick, Countdowns) stehen jetzt im Log (früher schluckte `runCatching` sie, so blieb der Fehler beim Aufräumen unbemerkt); die CI führt die Tests mit Postgres (Countdown-Tick, Aufräumen) mit aus.
- **Kleineres:** Grenzen für Stimmung, Annahme von Einladungen und den Berührungs-Websocket; englische Texte für Foto-Fehler und die Immich-Fehlersuche; Listen: Häkchen mit Name, Rolle und Zustand für Bildschirmleser, Menü-Knopf mit Beschreibung, Reiter als Reiter mit Zustand und 48 dp hoch.
- **Nachgezogen:** Das Ereignisprotokoll wird gekürzt (`EVENT_RETENTION_DAYS`, Standard 400 Tage, `pet_away`/`pet_returned` bleiben; der Export enthält, was dann noch da ist). Die Antwort „Adresse schon vergeben“ (409) ist nur dreimal je Stunde und Adresse zu haben (danach 429), und `REGISTRATION_OPEN=false` schließt die Registrierung ganz (403 für jede Adresse, Anmelden geht weiter): für ein privates Backend sinnvoll, sobald beide Konten da sind.
- **Bewusst offen (Restrisiko):** DNS-Rebinding bei Push- und Immich-Adressen (Prüfung und Verbindung lösen getrennt auf; blindes POST ohne Antwortinhalt, Weiterleitungen sind aus); ein Mitlesender könnte bei zwei Proxys hintereinander die Begrenzung je Adresse gemeinsam auslösen (README: letzter `X-Forwarded-For`-Eintrag); die Sperre nach acht Fehlversuchen je E-Mail lässt sich von außen auslösen (Kompromiss gegen Durchprobieren).

**Behoben:** Keine Meldung bei geschlossener App (2026-10-15). Mit dem Google-Weg (FCM) kamen Stimmung, Berührung und Co. nicht an, die Testmeldung aber schon.
- **Ursache:** Das Couples-Backend hatte FCM nicht aktiv (`GET /push/status` lieferte `"fcm": false`): Die Dienstkonto-Datei hatte Modus 600, der Container läuft mit `cap_drop: ALL` und konnte sie nicht lesen (`chmod 644`). Die App bot den Google-Weg trotzdem an (ein Dienst genügte), trug das Token bei BonBon ein, das Couples-Backend lehnte ab, und die App wertete das als „angemeldet“; damit war die lokale Rückfall-Prüfung aus.
- **Absicherung (App):** Der Google-Weg wird nur angeboten, wenn das Couples-Backend FCM kann (`PushBackend.primary`). „Angemeldet“ gilt je Dienst: `PushPrefs.registered` nur, wenn das Couples-Backend den Weg angenommen hat (Stimmung, Quiz, Jahrestag), `registeredVouchers` für BonBon; fällt ein Dienst aus oder lehnt ab, prüft die App für ihn weiter selbst (`ReminderWorker`) und die Seite zeigt einen Hinweis („Angemeldet ✓ (Server). Gutscheine prüft die App weiter im Hintergrund.“ bzw. „Noch nicht angemeldet“). Kann das Couples-Backend kein FCM, wird die Auswahl zurückgesetzt und der Eintrag bei BonBon wieder abgemeldet.
- **Absicherung (Backend):** Beim Start steht im Log, ob FCM an ist („eingerichtet“, „Variable leer“ oder „Datei nicht lesbar“ samt Hinweis auf die Rechte); fehlgeschlagene Zustellungen (Zugriffstoken, abgelehnt, überlastet) und „Gerät für FCM angemeldet, aber FCM aus“ (höchstens einmal je Stunde) werden geloggt, nur Weg und Ergebnis, nie Token, Ziel oder Inhalt. `backend/README.md` nennt die Dateirechte.

## Zukünftig

### Wohnzimmer personalisieren – ✅ Teil von Punkt 17 (acht Zubehörteile, weitere folgen über `PointRules.ITEMS`)
**Erweiterung (Shop-Rubriken, umgesetzt):** Neben dem Zubehör gibt es neun Rubriken mit je einem aktiven Stück (`ShopCatalog`, Schlüssel `<rubrik>:<kennung>`): Wandfarben und Tapeten (`wall`), Böden (`floor`), Teppiche (`rug`), Fensterblick (`window`), Lampenschirme (`lamp`), Bilderrahmen (`frame`), Sessel (`chair`), Fellfarben (`coat`) und Haustier-Outfits (`outfit`). Der Standard jeder Rubrik kostet nichts, gekaufte Stücke gehören dem Paar und lassen sich jederzeit wechseln (`PUT /points/look`, beide ohne Zustimmung, die letzte Wahl gilt). Dazu die **Überraschung**: jedes Stück lässt sich als Paket für die andere Person kaufen (sofort bezahlt, erscheint erst nach dem Auspacken im Besitz; höchstens drei offene Pakete, zurücknehmbar). Entwurf im Canvas „Shop-Erweiterung“ (freigegeben, der Fensterblick bei Nacht muss dunkel sein). **Stand:** Backend und App umgesetzt. Backend: Tabellen `couple_look`, `shop_gifts`, Migration des alten Teppichs `rug` zu `rug:rosy`, Export, Löschung, Tests, `points_e2e.py`. App: Wandfarben und Tapeten, Böden, Teppiche, Fensterblick (Tag, Abend und Nacht, nachts dunkel), Lampenschirme, Rahmen und Sessel in Wohnzimmer und Küche, Fellfarben und Outfits bei Haustier-Seite, Sessel, Zimmerecke und Widgets, Shop-Reiter „Zimmer“ mit Rubriken, Vorschau und Kauf-Blatt samt Überraschung (Paket auf dem Teppich, auspacken oder zurücknehmen), Meldungen `surprise` und `surprise_opened`, die Umstellung selbst ist still (`look`). Ausstehend: Als Nächstes denkbar (siehe Entwurf): Berühren-Stile, Saison-Sets, mehr Tierarten.
Dekoration, Pflanzenarten und Tierzubehör kauft man im Shop des Punktesystems (Punkt 17), mit denselben Punkten, die man auch vom Partner bekommt. Setzt Haustier und Streak-Reset voraus.
**Jetzt bedenken:** Aktivitäten im Ereignisprotokoll mit einem Punktewert versehen können, und die Szene so bauen, dass Gegenstände austauschbar sind.

### Minispiele – ✅ umgesetzt
**Stand:** Gemeinsame Spielgrundlage im Backend (`games/`: Tabelle `games`, Routen `/games`, Live-Kanal `/ws/games`, Meldung `game` mit „Einladung“, „du bist dran“ und „zu Ende“, Export `games.json`, Aufräumen mit Konto und Paar und nach 30 Tagen ohne Bewegung): Einladung und Annahme, Zug-Reihenfolge und alle Regeln prüft der Server (reine Klassen `GameEngine`, geheime Teile nur über `view`), die App schickt Züge und zeigt den Stand. Acht Spiele: **Tic-Tac-Toe**, **Vier gewinnt**, **Schiffe versenken** (Flotte würfeln, zielen, „Feuer!“), **Memory** (mit euren gemeinsamen Fotos ab acht Stück, sonst mit Symbolen), **Zeichnen und Raten** (16 × 16 Pixel, Wortlisten je Sprache, vier Runden), **Wörter-Duell** (fünf Buchstaben, sechs Versuche, der Gegner sieht nur Farben), **Wahrheit oder Pflicht** (Karten je Sprache, ohne Sieger) und **Wer kennt wen besser?** (Raterunden nach Art von Love Birdz: je drei Fragen, eine Person antwortet geheim, die andere rät und sieht nach jedem Tipp die Auflösung, dann tauschen die Rollen; Auswahl, Regler und Rangfolge; 2 Punkte richtig, 1 knapp daneben). Einstieg: Spielbrett auf dem Küchentisch (Szene), Zeile „Minispiele“ (Liste) und der Schalter unter Mitteilungen. Die Umsetzung kam vor der Freigabe eines Entwurfs, auf ausdrücklichen Wunsch (alle Punkte der Roadmap in einem Zug). Wörter, Karten und Fragen erscheinen in der App-Sprache jeder Person (siehe „Sprache der Spiele und des Paars“); bei „Schiffe versenken“ lässt sich mit eingeschalteter Bedienhilfe (Bildschirmleser, Schalterzugriff, Sprachsteuerung) auch ohne Fingerzeig zielen: Unter dem Feld erscheinen Knöpfe für Spalte und Reihe (`AimPad`), eine Ansage nennt den Stand des Zielfelds („Ziel B3: Wasser“), und das Feld nennt alle Treffer und Fehlschüsse mit Koordinate. Wer keinen solchen Dienst nutzt, sieht davon nichts.
- **Spielkarten (Neugestaltung aller acht Spiele, Entwurf „Minispiele – Spielkarten“ im Canvas):** Jedes Spiel sitzt auf einer Karte in der Farbe seines Logos (Rand, Tönung, Eckzeichen), Punkte sind Münzen mit aufsteigender Marke (+/−), das Ende besiegelt ein Siegel (Stern, Gleichheitszeichen, Fahne) mit Konfetti beim Sieg; die Zuganzeige trägt bei „Du bist dran“ die volle Farbe des Spiels. Bewegung ist kräftig, solange „Weniger Bewegung“ aus ist; mit dem Schalter bleiben nur die Endzustände. **Phase 1 (✅):** gemeinsame Bausteine (`GameCards.kt`), **Wahrheit oder Pflicht** (zwei Stapel, die gezogene Karte dreht sich um, „Erledigt“ stempelt und lässt sie wegfliegen, „Überspringen“ kippt sie zur Seite, Zähler und Kreise) und der **Fokus-Modus beim Zeichnen** (kein Rahmen, keine Zuganzeige, keine Navigationsleiste; Wort oben, Blatt über die ganze Breite, zwölf Farben, Pinsel, Radierer, Füllen, Alles löschen; Zurück fragt nur, wenn schon etwas gemalt ist). **Phase 2 (✅):** Übersicht (Zeilen, Einladungen und „Neues Spiel“ als Spielkarten), Tic-Tac-Toe (Zeichen werden eingezeichnet, Gewinnreihe wird durchgezogen), Vier gewinnt (Steine fallen hinter die Blende), Schiffe versenken (Treffer, Ring bei Fehlschüssen, „Treffer!“/„Versenkt!“, Flotten-Chips), Memory (Karten drehen sich um, Paare springen auf), Wörter-Duell (Kacheln drehen sich nacheinander um; ohne Navigationsleiste, solange man tippt) und Wer kennt wen besser? im neuen Look; Siegel mit Konfetti am Ende, Münzen mit den Siegen der Reihe (aus dem Verlauf) bei Tic-Tac-Toe und Vier gewinnt.
- **Verlauf:** Das Ergebnis jeder zu Ende gespielten Partie bleibt in `game_results` (nie Inhalte) und erscheint in der Zeitleiste der Erinnerungen (Filter „Spiele“), als Seite „Verlauf“ bei den Minispielen (Summen, Spielstand je Spiel, letzte Partien, auch nach dem Entfernen) und im Wochenrückblick (Brief, Story-Folie, Karte, PDF).
- **Schiffe versenken nach der ersten echten Partie (November 2026):** Wer trifft, schießt noch einmal; gezielt wird per Doppeltipp (erster Tipp macht das Feld grün, zweiter feuert), der Feuer-Knopf unter dem Feld entfällt (er lag außerhalb des Bildschirms), nur mit Bedienhilfe bleibt er unter den Pfeilen; Versenken vibriert kräftig; beim Aufstellen heißt „Neu würfeln“ jetzt „Zufällig“. Nachgebessert nach der zweiten Partie: Der Doppeltipp feuerte nie (die Geste hielt eine alte Kopie der Tipp-Funktion), die Pfeile erschienen bei jedem Gerät mit irgendeiner Bedienhilfe (etwa einem Passwortmanager) und setzten das Ziel auf A1 zurück; jetzt nur noch bei Bildschirmleser, Schalter- und Sprachzugriff. Jeder Treffer vibriert spürbar, der letzte Schuss trägt einen Ring. Danach nach Entwurf („Schiffe versenken – Zielen per Doppeltipp und Ideen“ im Canvas): Koordinaten am Rand, Serie ab zwei Treffern, beim Warten die eigene Flotte groß mit den nummerierten Schüssen des anderen, „Ben zuletzt: …“ in der Flottenkarte, Flotten-Chips haken das richtige Schiff ab.
- **Später bedenken:** Belohnungen fürs Wohnzimmer (Punkte), Echtzeit-Zeichnen, eigene Karten für Wahrheit oder Pflicht.

### Sprache der Spiele und des Paars – ✅ umgesetzt
**Stand:** Haben zwei Personen verschiedene App-Sprachen, spielt jede in ihrer: **Zeichnen**, **Wahrheit oder Pflicht** und **Wer kennt wen besser?** halten im Zustand nur Nummern von Wörtern, Karten und Fragen (`"v": 2`; die deutschen und englischen Listen haben dieselben Einträge an derselben Stelle, Tests prüfen das), `GameEngine.view(state, seat, language)` setzt den Text in der `Accept-Language` der abfragenden Person ein, beim Zeichnen gilt ein Tipp in beiden Sprachen. Laufende Partien von vor der Umstellung behalten ihre Texte. Das **Wörter-Duell** braucht dasselbe Wort für beide: Die einladende Person wählt die Sprache der Wörter in einem Blatt (Deutsch/English, mit Art der Tastatur), die Karten zeigen sie als „DE“/„EN“ unter dem Logo, die Einladung schreibt sie aus („Wörter auf Deutsch“), der Kopf der Partie trägt einen Sprach-Chip, die Revanche übernimmt sie. Dazu die **Sprache für euch** (Konto > Paar, Blatt „Sprache für euch“; Spalte `couples.game_language`, `PUT /pairing/language`, in `PartnerResponse.gameLanguage` und `couple.json`): Deutsch, English oder keine Vorgabe; beide dürfen sie ändern, ohne Freigabe und ohne Meldung; sie belegt nur die Wahl im Wörter-Duell vor (sonst die App-Sprache der einladenden Person), Stimmung, Quiz, Fragen und Meldungen bleiben bei jeder Person in ihrer Sprache. Die Einrichtung fragt danach als neuer Schritt 7 von 10 („Sprache für euch“, nur mit Partner; steht schon eine Sprache da, steht sie oben, sonst ist die App-Sprache vorgewählt), und der Wiedereinstieg nach späterer Verknüpfung hat jetzt drei Schritte (Sprache, Haustier, Fotos). Entscheidungen (Nutzer): Paarsprache nur als Vorgabe; keine eigene Inhaltssprache neben der App-Sprache; laufende Partien werden nicht umgestellt. Abweichungen vom Entwurf: Der Rundgang zählt zehn Schritte (der Entwurf noch neun); ein schon gesetzter Wert wird neutral gemeldet („Ihr spielt auf Deutsch“), weil der Server nicht festhält, wer ihn gesetzt hat.
- **Neue Wörter, Karten und Fragen** immer in beiden Sprachen und an derselben Stelle anhängen, nie verschieben (laufende Partien kennen ihre Nummern).
- **Später bedenken:** Eine weitere Sprache braucht eine Liste je Spiel an derselben Stelle (`WordLists`, `KnowMeBank`) und einen Eintrag in `GameLang`; Wörter-Duell und die Tastatur (`WordleKeys`) brauchen dann ihre eigene Liste und Tastenreihen.

### Stimmungsverlauf (Reserve) – ✅ umgesetzt
**Stand:** Das Stimmungsblatt hat den Link „Verlauf ansehen“; die Seite zeigt Woche (große Felder mit Wochentag), Monat und 3 Monate als zwei Farbstreifen (du und der Partner, im Ton der Lampen), „Am häufigsten“ je Person, wie oft ihr beide ein Gefühl gesetzt habt und an wie vielen Tagen dasselbe, und darunter „Tag für Tag“ mit den Namen der Gefühle (die Farben tragen allein nichts). Backend `GET /mood/history?days=` rechnet aus dem Ereignisprotokoll (`mood_set`, letztes Gefühl je Tag in `STREAK_ZONE`), keine neue Tabelle. Die Umsetzung kam vor der Freigabe eines Entwurfs, auf ausdrücklichen Wunsch (alle Punkte der Roadmap in einem Zug).

## Ideen für später (unpriorisiert)

- Weitere Quiz-Inhalte und Kategorien
- Mehrere Haustiere oder Tierarten
- Gemeinsamer Kalender (Termine, Date-Planung), baut auf den Countdowns auf
- Wear-OS-Anzeige für Streak und Stimmung
