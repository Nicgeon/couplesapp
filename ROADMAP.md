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

### 2. Benachrichtigungen - umgesetzt

- **Lokal** (`ReminderWorker`, WorkManager): Streak-Erinnerung am Abend, Haustier, Jahrestag; als Rückfall auch Stimmung,
  Quiz und Gutscheine des Partners, solange kein Live-Zustellweg angemeldet ist. Ruhezeit 22 bis 8 Uhr.
- **Live-Push** mit frei wählbarem Zustellweg (Konto > Mitteilungen): UnifiedPush (jede Person wählt Verteil-App und Server)
  oder optional Google (FCM). Die App trägt ihn bei BonBon (Gutscheine) und beim Couples-Backend (Stimmung, Quiz, Haustier,
  Streak, Verknüpfung) ein. Das Backend ist nur Verteilstelle, kein Anbieter ist fest eingebaut. Siehe `backend/README.md`,
  Abschnitt „Live-Meldungen“.
- Offen: FCM braucht auf jedem Server ein Dienstkonto (`FCM_SERVICE_ACCOUNT_FILE`), sonst bietet die App den Google-Weg nicht an.

## Ideen für später (unpriorisiert, nicht committed)

- Gemeinsamer Kalender / Datum-Planung
- Weitere Quiz-Inhalte / Kategorien
- Foto- oder Erinnerungs-Sharing
