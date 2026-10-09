# Roadmap

Lebendes Dokument, kein fixer Plan - wird pro Feature aktualisiert statt
nur im Chat-Verlauf mitgeschleppt.

## Bereits umgesetzt

- Auth (Registrierung, Login, Passwort-Reset per E-Mail)
- Pairing (Einladungscode, Deep-Link)
- Mood-System (21 Moods, Live-Update per WebSocket, Homescreen-Widget)
- Quiz (Multiple-Choice-Packs, Kategorien, eigene Quizzes per
  Text-Upload oder In-App-Builder, geteilter Fortschritt pro Paar)
- Haustier (Katze/Hund, füttern/spielen/streicheln, eigener
  Vollbildschirm, Laune als Text, Live-Updates und Reaktionspose des
  Partners per WebSocket)
- Gutscheine (Tab mit Liste, Erstellen, Einlösen/Bestätigen). Die Daten
  liegen in BonBon (gift.g3on.de); das Backend stellt nur eine kurzlebige
  Assertion aus, die App tauscht sie bei BonBon gegen ein Token und fragt
  per ETag-Polling ab. Optional: Web-Zugang (E-Mail + Passwort) für
  dasselbe Konto. Einrichtung und Vertrag: `backend/README.md`, Abschnitt
  "Gutscheine (BonBon-Anbindung)"
- Account-Verwaltung, About/Lizenzen-Seite

## Als nächstes geplant

### 1. Streak - umgesetzt

Gemeinsamer Tages-Check-in: ein Tag zählt, wenn beide etwas getan haben
(Stimmung gesetzt, Quiz durchgespielt oder Haustier gestreichelt). Pro
Woche wird ein ausgefallener Tag überbrückt. Backend: `GET /streak`,
Tabelle `daily_activities`. App: Pflanze auf dem Fensterbrett (7 Stufen),
Sterne im Nachthimmel pro Streak-Tag, Sternschnuppe an Meilensteinen
(7/30/100), Streak-Blatt, Zeile in der Listenansicht.

### 2. Benachrichtigungen

Offen, welcher Umfang:

- **Nur lokale Tages-Erinnerung**: rein geräteseitig geplant
  (WorkManager/AlarmManager), z. B. abends falls der Streak heute noch
  nicht verlängert wurde. Kein Firebase-Konto, kein Backend-Ausbau -
  deckt den Streak-Anwendungsfall direkt ab.
- **Zusätzlich Live-Push bei Partner-Aktionen**: z. B. "Partner hat
  Stimmung geändert" auch bei geschlossener App. Braucht Firebase Cloud
  Messaging - eigenes Firebase-Projekt (selbst anzulegen, das kann
  Claude nicht übernehmen) plus Backend-Integration zum Senden.

  Sobald diese Infrastruktur steht, werden weitere Trigger günstig:
  Haustier braucht Aufmerksamkeit, Jahrestag-Erinnerung (Anniversary-
  Datum ist schon vorhanden), Partner hat Quizfrage beantwortet.

**Reihenfolge**: Streak zuerst (liefert die Zustandsgrundlage, z. B.
"heute schon eingecheckt?"), Benachrichtigungen - zumindest die lokale
Variante - danach, da deren Trigger auf dem Streak-Zustand aufbaut.

## Ideen für später (unpriorisiert, nicht committed)

- Gemeinsamer Kalender / Datum-Planung
- Weitere Quiz-Inhalte / Kategorien
- Foto- oder Erinnerungs-Sharing
