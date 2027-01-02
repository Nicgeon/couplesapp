# Couples-App Backend

Ktor-Backend mit Postgres-Anbindung, JWT-Auth, Partner-Pairing,
Echtzeit-Mood-Sharing (WebSocket) und Passwort-Reset per E-Mail.

Eine Schritt-für-Schritt-Anleitung steht in der Doku: [Server aufsetzen](../docs/hosting/installation.md),
[Konfiguration](../docs/hosting/konfiguration.md), [Betrieb](../docs/hosting/betrieb.md). Dieses Dokument ist die Referenz dazu.

## Setup

Siehe [Server aufsetzen](../docs/hosting/installation.md). `docker-compose.yml` und `.env` stehen in `.gitignore`, ein `git pull`
überschreibt sie nie; im Repo liegen nur die Vorlagen. Nach Änderungen am Code neu **bauen**
(`docker compose -f docker-compose.yml -f docker-compose.build.yml up -d --build`), ein Neustart startet das alte Image.

## Endpunkte testen

### Health-Check
```bash
curl http://localhost:8080/ping   # {"status":"ok","message":"…","service":"couplesapp"}
```
Ohne Anmeldung. An `service` erkennt die App beim ersten Start, dass unter der eingegebenen Adresse ein CouplesApp-Server antwortet (ältere Server ohne das Feld erkennt sie an `message`).

### Registrieren
```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"supergeheim123"}'
```

### Einloggen
```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"supergeheim123"}'
```

### Geschützten Endpunkt aufrufen
```bash
curl http://localhost:8080/me -H "Authorization: Bearer <DEIN_TOKEN>"
```

### Partner-Pairing testen (zwei Accounts nötig)

Zuerst zwei Nutzer registrieren, beide Tokens notieren (`TOKEN_A`, `TOKEN_B`).

**Nutzer A erzeugt einen Einladungscode:**
```bash
curl -X POST http://localhost:8080/pairing/invite -H "Authorization: Bearer <TOKEN_A>"
```

**Nutzer B löst den Code ein:**
```bash
curl -X POST http://localhost:8080/pairing/join \
  -H "Authorization: Bearer <TOKEN_B>" \
  -H "Content-Type: application/json" \
  -d '{"code":"<CODE_VON_A>"}'
```

**Partner abfragen (funktioniert für beide Seiten):**
```bash
curl http://localhost:8080/pairing/me -H "Authorization: Bearer <TOKEN_A>"
```
Antwort enthält jetzt auch `pairedAt` (seit wann verknüpft).

### Mood-Sharing testen

```bash
curl -X POST http://localhost:8080/mood \
  -H "Authorization: Bearer <TOKEN_A>" \
  -H "Content-Type: application/json" \
  -d '{"mood":"HAPPY"}'

curl http://localhost:8080/mood/partner -H "Authorization: Bearer <TOKEN_B>"
```
Erlaubt sind 48 Gefühle in sechs Bereichen (`ALLOWED_MOODS` in `MoodRoutes.kt`, Namen je Sprache nur in der App):
Zuneigung `LONGING`, `GRATEFUL`, `CUTE`, `CUDDLY`, `IN_LOVE`, `LOVED`, `FLIRTY`; Freude `HOPEFUL`, `SILLY`, `HAPPY`, `PLAYFUL`, `AMAZING`, `PROUD`, `EXCITED`, `MOTIVATED`;
Neugier `CONFUSED`, `FOCUSED`, `SURPRISED`, `CURIOUS`, `INSPIRED`, `ADVENTUROUS`; Ruhe `COZY`, `OKAY`, `NEUTRAL`, `CONTENT`, `RELAXED`, `PEACEFUL`, `SAFE`;
Stille `PENSIVE`, `EMPTY`, `SAD`, `LONELY`, `BORED`, `TIRED`, `DISAPPOINTED`; Anspannung `ANGRY`, `JEALOUS`, `ANNOYED`, `FRUSTRATED`, `STRESSED`, `OVERWHELMED`, `ANXIOUS`, `SICK`, `EXHAUSTED`, `DRAINED`, `RUN_DOWN`, `UNWELL`, `IN_PAIN`.

**Echtzeit-Push**: verbinde dich mit `ws://localhost:8080/ws/mood` (Header
`Authorization: Bearer <TOKEN_B>`, z. B. mit `websocat`), setze dann für A
eine neue Stimmung - B bekommt die Änderung sofort über die offene
Verbindung.

### Account-Verwaltung testen

```bash
curl http://localhost:8080/account -H "Authorization: Bearer <TOKEN_A>"

curl -X PATCH http://localhost:8080/account/profile \
  -H "Authorization: Bearer <TOKEN_A>" \
  -H "Content-Type: application/json" \
  -d '{"displayName":"Nic","notificationsEnabled":false}'

curl -X PATCH http://localhost:8080/account/password \
  -H "Authorization: Bearer <TOKEN_A>" \
  -H "Content-Type: application/json" \
  -d '{"currentPassword":"supergeheim123","newPassword":"neuesPasswort456"}'
```

### Passwort-Reset per E-Mail testen

Ohne SMTP-Konfiguration landet der Code im Server-Log
(`docker compose attach backend`) statt in einer echten E-Mail.

```bash
curl -X POST http://localhost:8080/auth/forgot-password \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com"}'

curl -X POST http://localhost:8080/auth/reset-password \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","code":"<CODE_AUS_LOG>","newPassword":"nochNeueresPw789"}'
```

**Für echten E-Mail-Versand**, in `.env`:
```
SMTP_HOST=smtp.deinanbieter.de
SMTP_PORT=587
SMTP_USERNAME=dein-benutzername
SMTP_PASSWORD=dein-passwort-oder-app-passwort
SMTP_FROM=couples-app@deine-domain.de
```
Bei Gmail z. B. braucht es ein "App-Passwort" statt des normalen
Kontopassworts. Das Backend verlangt eine verschlüsselte Verbindung (STARTTLS auf Port 587, TLS auf Port 465) und prüft das Zertifikat des
Mailservers; nur für ein lokales Relay ohne TLS gibt es `SMTP_INSECURE=true`. Der Versand läuft im Hintergrund mit Zeitgrenzen, ein Fehler steht
nur als Klasse im Log (nie Adresse oder Code). Als E-Mail-Adresse gilt nur `name@domain.tld` ohne Komma, Strichpunkt, Klammern und Anführungszeichen.

## Anmeldung und Sitzungen

- Beim Anmelden bekommt die App ein **Zugriffs-Token** (JWT, 30 Minuten) und ein **Refresh-Token** (90 Tage, bei jeder Nutzung
  ausgetauscht). `POST /auth/refresh {"refreshToken": "..."}` liefert ein neues Paar. Wird ein schon ausgetauschtes Refresh-Token
  später noch einmal benutzt (außer in den ersten 60 Sekunden, falls eine Antwort verloren ging), endet die ganze Sitzung.
- Jede Anmeldung ist eine **Sitzung** (`auth_sessions`). `GET /account/sessions` listet sie, `DELETE /account/sessions/{id}` beendet
  eine, `POST /auth/logout` die aktuelle, `POST /auth/logout-all` alle. Eine Passwortänderung beendet alle anderen Sitzungen,
  ein Passwort-Reset alle. Beendete Sitzungen sind sofort ungültig, auch ihr Zugriffs-Token, und ihre offenen Live-Verbindungen (Websockets)
  werden geschlossen (`ws/SocketRegistry`; auch beim Löschen des Kontos). Eine Live-Verbindung merkt sich dafür ihre Sitzung.
- Alte Tokens ohne Sitzung (vor dieser Version) gelten bis zu ihrem Ablauf; `POST /auth/upgrade` stellt sie auf eine Sitzung um (macht die App von selbst).
- **Begrenzungen** (im Speicher, je Instanz): Anmeldung 8 Fehlversuche je E-Mail in 15 Minuten, danach Pause (`429` mit `Retry-After`),
  dazu Grenzen je IP für Anmeldung, Registrierung, Passwort-Reset und Erneuerung; Reset-Codes werden nach 5 falschen Versuchen ungültig.
- **Passwörter:** 8 bis 72 Byte, nicht zu einfach, nicht die E-Mail-Adresse.
- **Einladungscodes** (verbinden zwei Konten zu einem Paar) sind sechs Zeichen aus einem eindeutigen Alphabet, 15 Minuten gültig, und werden mit `SecureRandom` erzeugt (nicht vorhersehbar, wie Reset-Codes und Sitzungs-Geheimnisse). Falsche Codes sind je Konto begrenzt (acht in 30 Minuten), damit sich keiner durchprobieren lässt.
- **Registrierung:** Die Antwort `409` („Diese E-Mail ist bereits registriert“) verrät, dass es ein Konto gibt. Sie ist deshalb nur dreimal je Stunde und Adresse (und 60-mal insgesamt) zu haben, danach kommt `429` wie bei zu vielen Versuchen. Wer das ganz vermeiden will, schließt die Registrierung mit `REGISTRATION_OPEN=false` (nur Anmelden geht dann noch, `403` für jede Adresse, Hinweis im Start-Log): sinnvoll für ein privates Backend, sobald beide Konten da sind. Eine E-Mail-Bestätigung gibt es nicht; ohne sie ließe sich die Antwort nicht für alle Adressen gleich machen.
- Hinter einem Reverse-Proxy steht die Client-Adresse im letzten Eintrag von `X-Forwarded-For`. Ohne Proxy `TRUST_PROXY=false` setzen,
  sonst ließe sich die Begrenzung je IP umgehen. Stehen zwei Proxys hintereinander (zum Beispiel Cloudflare vor dem eigenen Proxy), ist der letzte
  Eintrag die Adresse des ersten Proxys: Dann teilen sich alle Personen eine Begrenzung, und der eigene Proxy muss die echte Adresse als letzten Eintrag setzen. Meldet der Proxy `X-Forwarded-Proto: https`, sendet das Backend `Strict-Transport-Security`.
- Die App spricht nur https (Debug-Builds dürfen http), speichert die Tokens mit einem Schlüssel im Android Keystore verschlüsselt und
  nimmt nichts in Backups auf. Zertifikats-Pinning gibt es bewusst nicht: Bei eigenen Servern mit wechselnden Zertifikaten würde es aussperren.

## Pinnwand: Träume, Ziele, Jahresgespräch

Die Pinnwand (Roadmap Punkt 21) hängt in der Küche der App. Bewusst ohne Punkte und ohne Fristen, die ablaufen; Meldungen tragen nie den Text eines Traums oder Ziels. Tabellen `dreams`, `goals`, `goal_cheers`, `year_talks`; Regeln in `routes/DreamsMath.kt`.

| Aufruf | Zweck |
|---|---|
| `GET /dreams` | Gemeinsame Träume (offene zuerst, dann die erlebten, 40) mit `status` `dream`/`plan`/`lived`, Termin des Countdowns (`planDate`), Tag und Foto des Erlebten; dazu `yearTalk` (Fenster offen, schon geführt, Zahlen des Jahres) |
| `POST /dreams` `{"title":"≤80","category":"travel\|exp\|home\|learn\|family\|other","horizon":"year\|five\|someday"}` | Traum anpinnen; gehört sofort beiden, ohne Annehmen; höchstens 60 offene je Paar; Meldung `dreams`/`added` |
| `PUT /dreams/{id}`, `DELETE /dreams/{id}` | ändern (Text, Art, Horizont) und löschen, beide dürfen |
| `POST /dreams/{id}/plan` `{"date"}` | Termin (heute bis 2100): legt einen Countdown an (Titel des Traums, Symbol nach Art) oder verschiebt den bestehenden; wird der Countdown gelöscht, gilt der Traum wieder als geträumt |
| `POST /dreams/{id}/lived` `{"date","photoId"?}` | erlebt (Tag nicht in der Zukunft, Foto der Erinnerungen als UUID); wird ein Moment `dream` in `GET /moments`; Meldung `dreams`/`lived` |
| `POST /dreams/{id}/reopen` | doch noch nicht erlebt: wieder geträumt |
| `POST /dreams/year/done` | Jahresgespräch geführt (nur im Fenster von 7 Tagen vor bis 14 Tagen nach dem Jahrestag, ab dem ersten Jahr, einmal je Jahrestag); wird ein Moment `talk` |
| `GET /goals` | Ziele: meine offenen, die offenen des Partners, geschaffte beider (40), je mit den letzten fünf Anfeuerungen und `cheeredToday` |
| `POST /goals` `{"title":"≤80","step":"≤120"?}`, `PUT/DELETE /goals/{id}` | eigene Ziele (höchstens 10 offene je Person); nur die eigene Person ändert und löscht |
| `POST /goals/{id}/done\|reopen` | eigenes Ziel geschafft (Meldung `dreams`/`goal_done`) oder wieder offen |
| `POST /goals/{id}/cheer` `{"kind":"can\|proud\|help"}` | Ziel der anderen Person anfeuern; dieselbe Reaktion zählt je Tag einmal; Meldung `dreams`/`cheer` mit `cheer` = Art |

Alle Änderungen schicken der anderen Person sonst die stille Meldung `dreams`/`changed` (die App lädt nach). Rate-Limits: 120 Änderungen und 60 Anfeuerungen je Stunde und Person. Export: `dreams.json`. Löschen: `deleteDreamsData` bei Konto- und Paarlöschung (Countdowns geplanter Träume löscht `deleteCountdownData`). Prüfen: `DreamsMathTest`, `e2e/dreams_e2e.py`.

## Abenteuer-Karten

Die Abenteuer-Karten (Roadmap Punkt 23) stehen als Rucksack im Wohnzimmer der App. Katalog in `routes/AdventureCatalog.kt` (72 Karten, je Karte Art, Dauer, Kosten und Text in de und en an derselben Stelle; Kennungen bleiben für immer, neue Karten nur anhängen), Regeln in `AdventureMath` (getestet in `AdventureMathTest`), Tabellen `adventures` und `adventure_hands`. Meldungen tragen nie den Text einer Karte.

| Aufruf | Zweck |
|---|---|
| `GET /adventures` | Die drei Karten des Zeitraums (`hand`, je mit Stand, falls ihr sie schon gemerkt oder vorgeschlagen habt; Text in der Sprache von `Accept-Language`), `cycleStart`/`nextCycle` (Zeiträume von zwei Wochen ab Montag, für alle Paare gleich), laufende Abenteuer (`active`: Vorschläge an mich zuerst), erlebte (`lived`, 40) mit `livedTotal`, die Stempel je Art (`stamps`), Grenzen und `points` |
| `POST /adventures` `{"card"}` oder `{"title":"≤80","category","duration","cost"}`, je mit `"propose"` | Karte merken oder gleich vorschlagen; höchstens 30 laufende je Paar; eine Karte läuft nur einmal (sonst 409); Meldung `adventure`/`proposed` |
| `PUT /adventures/{id}` | eigene Karte ändern (beide, nicht erlebt) |
| `POST /adventures/{id}/propose` · `/accept` | eine gemerkte Karte vorschlagen; annehmen kann nur die andere Person (Meldung `accepted`) |
| `POST /adventures/{id}/drop` | „Doch nicht“, „Lieber ein anderes“, „Nicht mehr merken“: eine Karte aus dem Katalog geht zurück in den Stapel (die Zeile fällt weg), eine eigene wird wieder gemerkt (gemerkt: gelöscht); einen Termin, den das Abenteuer angelegt hat, nimmt es mit |
| `POST /adventures/{id}/plan` `{"date"}` | nur angenommen: legt einen Countdown an (Titel der Karte, Symbol nach Art) oder verschiebt ihn |
| `POST /adventures/{id}/lived` `{"date","photoId"?}` | angenommen (oder schon erlebt, dann nur Tag und Foto): wird ein Moment `adventure` in `GET /moments`, beim ersten Mal +10 für beide ins Sparschwein (`PointsEngine.awardAdventure`: einmal je Abenteuer und Person, höchstens zwei am Tag, außerhalb der Tagesgrenze der Aktivitäten) und Meldung `lived` |
| `POST /adventures/{id}/reopen` | doch noch nicht erlebt: wieder angenommen (die Punkte bleiben) |

Die Karten eines Zeitraums werden beim ersten Abruf gezogen und gespeichert (`adventure_hands`): gemischt je Paar und Zeitraum, nie Erlebtes oder Laufendes, zuerst Karten, die noch nie zu sehen waren. Alles andere schickt der anderen Person die stille Meldung `adventure`/`changed`. Rate-Limits: 120 Änderungen je Stunde und 120 Abrufe je zehn Minuten und Person. Export: `adventures.json`. Löschen: `deleteAdventureData` bei Konto- und Paarlöschung. Prüfen: `AdventureMathTest`, `e2e/adventure_e2e.py`.

## Dankbarkeitsglas

Das Dankbarkeitsglas (Roadmap Punkt 24) steht in der Küche der App auf der Arbeitsplatte. Tabelle `thanks_notes`, Regeln in `ThanksMath` (`routes/ThanksRoutes.kt`, getestet in `ThanksMathTest`). Bewusst nie gezählt und ohne Punkte; Meldungen tragen nie den Text eines Zettels.

| Aufruf | Zweck |
|---|---|
| `GET /thanks` | Das Glas: alle Zettel beider (`notes`, neueste zuerst, höchstens 300; je Zettel `mine`, `read`, `heart`, `color`, `createdAt`), `unread` (Zettel an mich, noch gefaltet), `textMax`, `perDay`, `writtenToday`, `colors`. Den Text eines Zettels an mich liefert der Server erst nach dem Auffalten (vorher leer) |
| `POST /thanks` `{"text":"≤140","color"?}` | Zettel ins Glas legen (Farbe `honey`, `rose`, `sage`, `sky` oder `lilac`); höchstens zehn je Person und Tag (sonst 429); zählt für den Streak; Meldung `thanks`/`note` |
| `POST /thanks/{id}/read` | Zettel an mich auffalten (eigener: 409); die schreibende Person bekommt die stille Meldung `thanks`/`changed` |
| `POST /thanks/{id}/heart` | ein Herz zurück (faltet mit auf, einmal je Zettel); Meldung `thanks`/`heart` |
| `DELETE /thanks/{id}` | eigenen Zettel zurücknehmen, solange er noch gefaltet ist (aufgefaltet: 409, fremder: 404); stille Meldung `changed` |

`GET /review/week` und `GET /review/talk` tragen die Zettel der Woche als `thanks` (eigene immer, an mich nur aufgefaltete; `text`, `color`, `mine`, `day`, `heart`). Rate-Limits: 60 Schreibvorgänge je Stunde und 120 Abrufe je zehn Minuten und Person. Export: `thanks.json` (Zettel an mich erst nach dem Auffalten mit Text). Löschen: `deleteThanksData` bei Konto- und Paarlöschung. Prüfen: `ThanksMathTest`, `e2e/thanks_e2e.py`.

## Gute Nachrichten

„Freu dich mit mir!“ (Roadmap Punkt 25): eine kurze gute Nachricht an die andere Person, auf Wunsch mit einem Video als Story, das nach 24 Stunden verschwindet. Tabelle `good_news`, Regeln in `GoodNewsMath` (`routes/GoodNewsRoutes.kt`, getestet in `GoodNewsMathTest`), MP4-Prüfung in `photos/Mp4Info.kt`. Ohne Punkte; Meldungen tragen nie den Text.

| Aufruf | Zweck |
|---|---|
| `GET /goodnews` | Alle Nachrichten beider (`items`, neueste zuerst; je Nachricht `mine`, `mood`, `read`, `reply`, `replyAt`, `video` mit `bytes` und `expiresAt`, solange die Story läuft), `unread`, `unanswered` (an mich, ohne Antwort), `textMax` 200, `replyMax` 300, `perDay` 10, `sentToday`, `videoMaxSeconds` 20, `videoMaxBytes` |
| `POST /goodnews/video` (Rumpf: MP4) | Video vorab hochladen (höchstens 12 MB und 20 Sekunden, geprüft am `mvhd`, sonst 400/413; Speicher des Paars wie bei Fotos, sonst 507); verschlüsselt abgelegt, Antwort `{"videoId"}`. Wird es nicht binnen 30 Minuten geteilt, löscht es der stündliche Lauf |
| `POST /goodnews` `{"text":"≤200","mood"?,"videoId"?}` | Nachricht teilen, `mood` ist ein Gefühl der Freude oder leer; mit `videoId` läuft die Story 24 Stunden. Höchstens zehn je Person und Tag (sonst 429); zählt für den Streak; Meldung `good_news`/`new` |
| `POST /goodnews/{id}/read` | Nachricht an mich gelesen; die schreibende Person bekommt die stille Meldung `good_news`/`changed` |
| `POST /goodnews/{id}/reply` `{"text":"≤300"}` | Antworten, einmal je Nachricht und nur auf Nachrichten an mich (sonst 409); zählt für den Streak; Meldung `good_news`/`reply` |
| `GET /goodnews/{id}/video` | Das Video (MP4), solange die Story läuft (danach 410) |

Der stündliche Lauf (`CleanupScheduler`, Kurzname `stories`) löscht abgelaufene Stories (Datei weg, Text und Antwort bleiben), nicht geteilte Uploads und verwaiste Dateien. Die Zeitleiste zeigt Nachrichten als Moment `good_news` (nur Text, Gefühl und Antwort). Rate-Limits: 60 Schreibvorgänge je Stunde, 240 Abrufe je zehn Minuten, 12 Video-Uploads und 60 Video-Abrufe je Stunde und Person. Export: `good-news.json` (ohne Videos). Löschen: `deleteGoodNewsData` bei Konto- und Paarlöschung (samt Dateien). Prüfen: `GoodNewsMathTest`, `e2e/goodnews_e2e.py`.

## Gesten an der Lampe

Antworten auf kleine Gesten (Roadmap Punkt 27). Tabelle `lamp_gestures` (Art `tell` = „Erzähl mir davon“ oder `need` = „Brauchst du was?“, Absender, Antwort), Regeln in `GestureMath` (`routes/GestureRoutes.kt`, getestet in `GestureMathTest`). „Ich denk an dich“ ist eine Berührung (`/touch`). Bewusst ohne Punkte, ohne Streak und ohne Momente; Meldungen tragen nur feste Schlüssel.

| Aufruf | Zweck |
|---|---|
| `GET /gestures` | `toMe` (die erste offene Geste der anderen Person, offen 24 Stunden) und `fromMe` (meine letzte, mit `answer`, sobald geantwortet); je `id`, `kind`, `createdAt`, `answer`, `answeredAt` |
| `POST /gestures` `{"kind":"tell\|need"}` | Geste schicken (sonst 400; höchstens eine je fünf Sekunden und zwölf je Stunde); Meldung `gesture` mit Aktion `tell` oder `need` |
| `POST /gestures/{id}/answer` `{"answer":…}` | Feste Antwort, einmal je Geste und nur auf Gesten an mich (eigene 409, schon beantwortet 409, fremdes Paar 404); `need`: `listen`, `distract`, `tackle`, `rest`, `fine`; `tell`: `tonight`, `call`, `thanks`. Eine Hilfe setzt sie zugleich an die eigene Stimmung. Meldung `gesture`/`answer` mit dem Schlüssel an den Absender |
| `PUT /mood/help` `{"help":"listen\|distract\|tackle\|rest"\|null}` | Was gerade hilft, an der aktuellen Stimmung (`MoodResponse.help`, über `/ws/mood` live bei der anderen Person, ohne Meldung); eine neue Stimmung setzt es zurück; ohne Stimmung 404 |

Je Paar bleiben die letzten 100 Gesten. Rate-Limits: 60 Antworten je Stunde, 240 Abrufe je zehn Minuten und Person. Export: `gestures.json` (Geste, Zeit, Antwort als Satz in der Sprache der Person), die Hilfe beim aktuellen Gefühl in `moods`. Löschen: `deleteGestureData` bei Konto- und Paarlöschung. Prüfen: `GestureMathTest`, `e2e/gestures_e2e.py`.

## Zusammen offline

Handy-weg-Zeit zu zweit (Roadmap Punkt 29). Tabelle `offline_times` (fragende und gefragte Person, Minuten, Stand `invited`/`declined`/`withdrawn`/`running`/`done`, Beginn, Ende, wer früher beendet hat), Regeln in `OfflineMath` (`routes/OfflineRoutes.kt`, getestet in `OfflineMathTest`). Während die Zeit läuft, hält `PushQuiet` (`push/PushQuiet.kt`, nur im Speicher, beim Start aus der Tabelle wiederhergestellt) alle Meldungen an beide zurück, außer denen der Art `offline`; das Ende stellt ein Zeitgeber im Prozess fest, zur Sicherheit auch der stündliche Lauf (Kurzname `offline`) und jede Abfrage. Ab 15 Minuten zählt die Zeit für den Streak beider (`recordActivity(userId, on)` mit dem Tag des Endes) und steht als Moment `offline` (mit `n` = Minuten) in der Zeitleiste. Bewusst ohne Punkte.

| Aufruf | Zweck |
|---|---|
| `GET /offline` | `invite` (offene Frage, `mine`, `minutes`, `createdAt`, `expiresAt`; gilt eine Stunde), `running` (`mine`, `minutes`, `startedAt`, `endsAt`), `last` (die letzte beendete Zeit der vergangenen zwölf Stunden: `minutes` wirklich zusammen, `planned`, `endedAt`, `early`, `endedByMe`, `counts`), `declined` (meine letzte Frage bekam in der letzten Stunde „Nicht jetzt“), `minutes` [30, 60, 90], `countsFrom` 15 |
| `POST /offline` `{"minutes":30\|60\|90}` | Fragen (sonst 400; höchstens sechs je Stunde); eine eigene offene Frage wird ersetzt, läuft schon eine Zeit oder wartet eine Frage der anderen Person: 409. Meldung `offline`/`invite` mit `minutes` |
| `POST /offline/{id}/accept` | „Bin dabei“: die Zeit beginnt (eigene Frage 409, nicht mehr offen 409, fremdes Paar 404); Meldung `offline`/`start` mit `ends` (Unix-Sekunden) und `minutes` an die fragende Person, danach ruhen die Meldungen |
| `POST /offline/{id}/decline` | „Nicht jetzt“; die fragende Person bekommt nur die stille Meldung `offline`/`changed` |
| `DELETE /offline/{id}` | Eine eigene offene Frage zurücknehmen (stille Meldung `changed`) oder die laufende Zeit früher beenden (beide): Meldung `offline`/`ended` mit den Minuten, die es wurden |

Je Paar bleiben die letzten 200 Einträge. Rate-Limits: 60 Schreibvorgänge je Stunde, 240 Abrufe je zehn Minuten und Person. Export: `offline.json` (wer gefragt hat, Dauer, Stand, Beginn, Ende, Minuten zusammen, wer früher beendet hat). Löschen: `deleteOfflineData` bei Konto- und Paarlöschung. Prüfen: `OfflineMathTest`, `e2e/offline_e2e.py` (verlegt die laufende Zeit mit `debug offline --back` zurück).

## Lebendige Möbel (Zuhause)

Ein Abruf für das Zuhause der App: was Pinnwand, Rucksack, Dankbarkeitsglas und Ideenglas zeigen (wie voll sie sind und was wartet). Nur Arten, Stände und gedeckelte Mengen, nie Titel oder Texte; Rechnung in `HomeSceneMath` (`routes/HomeSceneMath.kt`, getestet in `HomeSceneMathTest`), Zusammentragen in `routes/HomeSceneRoutes.kt`. Speichert nichts, deshalb kein Eintrag in Export und Löschung. Spiele, Gutscheine (BonBon) und das Teelicht kennt die App schon aus ihren eigenen Abrufen.

| Aufruf | Zweck |
|---|---|
| `GET /home/scene` | `board` (`dreams`: Arten der neuesten sechs offenen Träume, ältester zuerst; `planned`: Stelle des ersten mit Termin, sonst -1; `lived`: erlebte, höchstens 2; `goal`: ein offenes Ziel; `cheered`: heute angefeuert; `yearTalk`: Jahresgespräch dran und nicht geführt), `pack` (`waiting`: ein Vorschlag der anderen Person wartet auf mich; `accepted`; `days`: Tage bis zum nächsten Termin eines angenommenen, sonst null; `patches`: Arten der erlebten, je Art einmal, höchstens 6), `thanks` (`notes`: Zettel im Glas, höchstens 40; `unread`: gefaltete an mich), `ideas` (offene Einträge aller Listen, höchstens 10). Ohne Partner 400 |

Rate-Limit: 120 Abrufe je zehn Minuten und Person. Prüfen: `HomeSceneMathTest`, `e2e/scene_e2e.py`.

## Wenn’s knirscht

Streithilfe (Roadmap Punkt 26): Auszeit nehmen, versöhnen, sanft anfangen (das Letzte nur auf dem Gerät). Tabelle `reconcile_notes`, Regeln in `QuarrelMath` (`routes/QuarrelRoutes.kt`, getestet in `QuarrelMathTest`). Bewusst ohne Punkte, ohne Streak und ohne Ereignisprotokoll: nichts davon erscheint im Rückblick, in der Zeitleiste oder einer Statistik. Laufende Auszeiten liegen nur im Speicher, bis sie vorbei sind (nach einem Neustart weg; die Erinnerung am Ende stellt jedes Handy selbst). Meldungen tragen nie einen Text, nur feste Bausteine.

| Aufruf | Zweck |
|---|---|
| `GET /quarrel` | `myPause` und `partnerPause` (je `mine`, `minutes`, `startedAt`, `endsAt`, nur solange sie läuft), `notes` (die letzten 30 Sätze beider, neueste zuerst; je Satz `mine`, `read`, `reply`, `replyAt`), `waiting` (an mich, ohne Antwort), `textMax` 300, `perDay` 10, `sentToday`, `minutes` [20, 25, 30], `replies` [`yes`, `later`, `thanks`] |
| `POST /quarrel/pause` `{"minutes":20\|25\|30}` | Auszeit nehmen (sonst 400; höchstens sechs je Stunde); Meldung `quarrel`/`pause` mit `minutes` |
| `DELETE /quarrel/pause` | „Ich bin schon so weit“: die Auszeit endet früher; lief sie noch, Meldung `quarrel`/`back` (das Handy der anderen Person nimmt seine Erinnerung zurück) |
| `POST /quarrel/reconcile` `{"text":"≤300"}` | Einen Satz schicken, der die Hand reicht; höchstens zehn je Person und Tag (sonst 429); Meldung `quarrel`/`hand` |
| `POST /quarrel/reconcile/{id}/read` | Satz an mich gesehen (eigener: 409); die schreibende Person bekommt die stille Meldung `quarrel`/`changed` |
| `POST /quarrel/reconcile/{id}/reply` `{"reply":"yes\|later\|thanks"}` | Feste Antwort, einmal je Satz und nur auf Sätze an mich (sonst 409, unbekannte Antwort 400); Meldung `quarrel`/`reply` mit dem Schlüssel |

Der stündliche Lauf (`CleanupScheduler`, Kurzname `pauses`) vergisst abgelaufene Auszeiten (die Seite räumt beim Lesen ohnehin auf). Rate-Limits: 60 Schreibvorgänge je Stunde, sechs Auszeiten je Stunde, 240 Abrufe je zehn Minuten und Person. Export: `reconcile.json` (die Sätze beider mit der Antwort als Satz in der Sprache der Person). Löschen: `deleteQuarrelData` bei Konto- und Paarlöschung (samt laufender Auszeiten). Prüfen: `QuarrelMathTest`, `e2e/quarrel_e2e.py`.

## Wochengespräch

Das Wochengespräch (Roadmap Punkt 22) gehört zum Wochenrückblick. Je Paar, Woche (Montag) und Person ein Brief in `week_talks`; Regeln in `WeekTalkMath` (`routes/WeekTalkRoutes.kt`). Das Gespräch einer Woche ist offen ab Sonntag 18 Uhr dieser Woche (`STREAK_ZONE`) bis zum Sonntag darauf um 18 Uhr; es ist also immer genau eines offen. Bewusst ohne Punkte; Meldungen tragen nie einen Text aus dem Brief.

| Aufruf | Zweck |
|---|---|
| `GET /review/talk[?week=YYYY-MM-DD]` | Das Gespräch der Woche (ohne `week` das gerade offene; liegt es vor der Verbindung des Paars, das nächste): `open` (man kann noch schreiben), `opensAt`/`closesAt`, der eigene Brief `mine` (auch als Entwurf), `mineSealed`, `partnerSealed`, der Brief der anderen Person `partner` erst, wenn beide versiegelt haben, `ideas` (bis zu vier offene Date-Ideen, nur solange man schreibt), `textMax` |
| `PUT /review/talk` `{"week","thanks":[≤3],"wentWell","wish","date","seal"}` | Entwurf speichern oder versiegeln (nur das gerade offene, sonst 409); jede Zeile höchstens 200 Zeichen, Leerraum wird zusammengefasst; versiegeln erst mit einem Ding; ein versiegelter Brief bleibt versiegelt und lässt sich bis zum Öffnen ändern; sind beide versiegelt, 409 |

Beim ersten Versiegeln bekommt die andere Person `week_talk`/`sealed`; versiegelt die zweite, öffnen sich die Briefe (`week_talk`/`open` an die erste). Der Streak zählt beim Versiegeln für mich und beim Öffnen für beide. `GET /review/week` trägt das Gespräch der Woche als `talk` (ohne Date-Ideen). Rate-Limits: 240 Schreibvorgänge je Stunde und 120 Abrufe je zehn Minuten und Person. Export: `week-talks.json` (der eigene Brief immer, der der anderen Person nur nach beiden Versiegelungen). Löschen: `deleteWeekTalkData` bei Konto- und Paarlöschung. Prüfen: `WeekTalkMathTest`, `e2e/talk_e2e.py` (verlegt die Verbindung der Wegwerf-Paare mit `debug since` zurück, damit es auch unter der Woche schreiben kann).

## Aktualisierung in der App

Das Release legt die signierte APK in das Server-Image (`/app/app-dist/CouplesApp-<x.y.z>.apk` samt `.sha256`; `release.yml`, Job `docker`). Angemeldete Nutzer fragen `GET /app/update` (`{version, size, sha256}`, ohne APK `{"version": null}`) und laden `GET /app/update/apk` (höchstens sechs Downloads je Stunde und Person, `X-Content-SHA256` im Kopf). Es gilt die höchste Version im Verzeichnis; eine von Hand abgelegte Datei erscheint nach spätestens fünf Minuten. Wer das Image selbst baut, legt die APK nach `backend/app-dist/` (vor dem Build) oder hängt einen Ordner ein und setzt `APP_DIST_DIR`. Prüfen: `AppDistTest`, `e2e/update_e2e.py` (mit `APP_DIST_DIR` des laufenden Backends).

## Daten-Export

Alle Endpunkte mit Bearer-Token. Der Export liefert die eigenen und gemeinsamen Daten als ZIP, **nur was die Person auch in der App sieht** (Antworten des Partners erst nach der eigenen, Reservierung eigener Wünsche verborgen; nichts von anderen Paaren; Gutscheine liegen bei BonBon, Immich-Fotos bei Immich).

| Aufruf | Antwort |
|---|---|
| `GET /account/export/summary` | `{photos, photoBytes, jsonBytes, estimateBytes, estimateBytesWithoutPhotos, retryAfterSec}`; `retryAfterSec` > 0: der nächste Export ist erst dann wieder möglich |
| `POST /account/export` `{"password":"…","photos":true}` | die ZIP als Strom (`application/zip`, `Content-Disposition: attachment`); `403` falsches Passwort, `429` mit `Retry-After` (ein Export je Person und 24 Stunden; ein abgebrochener Versuch zählt nicht), `503` ausgelastet (höchstens zwei gleichzeitig) |

Inhalt der ZIP: `account.json`, `couple.json`, `moods.json`, `daily-questions.json`, `quiz.json`, `lists.json`, `countdowns.json`, `pet.json`, `streak.json`, `activity.json`, `photos/index.json`, `photos/<Jahr-Monat>/<Datum>_<id>.jpg` und `README.txt` (de/en). Zeiten in UTC, „me“ ist die anfragende Person, „partner“ der Partner. Die Datei wird beim Laden gebaut und nirgends auf dem Server gespeichert; Fotos werden einzeln entschlüsselt und durchgereicht. Neues Feature = neuer Abschnitt in `export/ExportBuilder.kt` samt Test (`ExportTest`, `e2e/export_e2e.py`).

## Wochenrückblick
- `GET /review/week?week=JJJJ-MM-TT` (Montag der Woche, ohne Angabe die laufende; höchstens 52 Wochen zurück): Tage mit gemeinsamer Aktivität, zuletzt gesetzte Stimmung je Tag und Person,
  Fragen des Tages (beide beantwortet, „Antwort der Woche“), Foto der Woche aus der gewählten Quelle, Haustier-Zähler, fertige Quizze, Streak und eine Frage fürs Wochenende (in der Sprache der Anfrage).
  Dazu `touches` (gesendete Zeichen je Art und Person, gemeinsam gehaltene Umarmungen), `lists` (in der Woche erledigte Punkte je Listenart und höchstens drei hervorgehobene: zuerst mit Foto aus den Erinnerungen, dann die, die am längsten auf der Liste standen) und `countdowns` (in der Woche erreichte Termine samt Jahren beim Jahrestag; der nächste Termin nur in der laufenden Woche). Dazu `points` (das gemeinsame Sparschwein: `earned` ist, was beide in der Woche zusammen gesammelt haben, `purchases` die Käufe im Shop; `gave` und `received` bleiben für ältere Apps 0).
- **Aufbewahrung:** Das Ereignisprotokoll (`events`) wird stündlich gekürzt: Einträge älter als `EVENT_RETENTION_DAYS` (Standard 400 Tage, mehr als die 52 Wochen des Rückblicks und die 92 Tage des Stimmungsverlaufs) fallen weg, `0` heißt nie kürzen. `pet_away`, `pet_returned` und `pet_grew` bleiben immer (Zeitleiste der Erinnerungen). Der Export (`activity.json`, `moods.json`) enthält, was dann noch da ist; wer längere Verläufe will, sichert ihn regelmäßig oder setzt die Frist hoch.
- Alles wird bei Abruf aus vorhandenen Daten berechnet (Ereignisprotokoll, `daily_activities`, Fragen, Fotos); es gibt keine eigene Tabelle. Wochengrenze und Tageszeit richten sich nach `STREAK_ZONE`.
- Push `weekly_review` (ohne Inhalt) einmal je Woche ab Sonntag 18 Uhr; der Versand wird im Ereignisprotokoll (`review_notified`) vermerkt.
- Prüfung: `BASE_URL=... python3 e2e/review_e2e.py`.

## Gemeinsame Listen
- Wunschliste, Date-Ideen, Bucket List und freie Listen (je Paar höchstens 20 Listen mit je 300 Punkten; Text 200, Notiz 500 Zeichen). Tabellen `shared_lists` und `list_items`, bei Konto- oder Paarlöschung entfernt.
- Endpunkte: `GET/POST /lists`, `GET/PATCH/DELETE /lists/{id}`, `GET /lists/{id}/random` (Zufallsidee, nicht bei Wunschlisten), `POST /lists/{id}/items`, `PATCH/DELETE /lists/{id}/items/{itemId}`,
  `PUT /lists/{id}/items/{itemId}/reserve`, `GET /lists/suggestions?kind=dates|bucket` (Vorschläge in der Sprache der Anfrage). `WS /ws/lists` meldet Änderungen des Partners ohne Inhalt.
- **Wunschliste mit Geheimnis:** Ein Wunsch gehört der Person, die ihn einträgt (`mine`). Nur sie ändert, löscht oder hakt ihn ab; die andere Person kann ihn reservieren. Die Reservierung wird der wünschenden Person nie ausgeliefert
  und löst keine Live-Meldung aus.
- Erledigte Punkte können ein Foto aus den Erinnerungen bekommen (`photoId`, nur als UUID gespeichert; der Zugriff aufs Bild bleibt über die Foto-Routen geprüft).
- Prüfung: `BASE_URL=... python3 e2e/lists_e2e.py`.

## Countdowns
- Zählt die Tage bis zu gemeinsamen Terminen (Urlaub, Konzert, Geburtstag …). Tabelle `countdowns`, je Paar höchstens 30 eigene (Name 60 Zeichen, Datum zwischen 1900 und 2100, acht Symbole: `heart`, `ring`, `plane`, `gift`, `cake`, `home`, `ticket`, `star`),
  bei Konto- oder Paarlöschung entfernt. Beide dürfen anlegen, ändern und löschen.
- **Der Jahrestag ist der Standard-Countdown:** Steht unter Konto > Paar ein Datum (`PATCH /pairing/anniversary`), legt das Backend eine Zeile mit `kind = "anniversary"` an (beim Abruf und bei jeder Datumsänderung), hält sie auf dem Paar-Datum und entfernt sie, wenn das Datum entfällt.
  Er wiederholt sich jährlich, hat keinen eigenen Namen (die App zeigt „Jahrestag“), lässt sich nur in den Erinnerungen ändern (`PATCH` mit `remind`) und nicht löschen. `years` ist die Zahl des kommenden Jahrestags.
- Endpunkte: `GET /countdowns` (`{countdowns, today}`; bald zuerst, bei gleichem Tag der Jahrestag, Vergangenes zuletzt), `POST /countdowns` `{title, date, icon, yearly, remind}`, `PATCH /countdowns/{id}`, `DELETE /countdowns/{id}`.
  `daysLeft` und `nextDate` rechnet der Server in `STREAK_ZONE` (die App rechnet für die Anzeige aus `date` und `yearly` selbst nach der Gerätezeit); `createdAt` gibt der App den Start des Fortschrittsbalkens bei einmaligen Terminen. Jährliche Termine springen aufs nächste Mal (der 29. Februar fällt in Jahren ohne Schalttag auf den 28.), einmalige bleiben bei ihrem Datum und gelten danach als `past`.
  `WS /ws/countdowns` meldet Änderungen des Partners ohne Inhalt.
- **Erinnerungen:** `remind` ist eine Teilmenge von `[1, 7, 30]` (Tage vorher; Standard bei eigenen `[7]`, beim Jahrestag `[7, 30]`). Am Tag selbst kommt immer eine Meldung. Der stündliche Tick (`CleanupScheduler`, ab 9 Uhr in `STREAK_ZONE`) schickt Push `countdown`
  an beide, `action` ist `d30`, `d7`, `d1` oder `d0`; beim Jahrestag kommen `kind=anniversary` und `years` dazu. Der Name steht nie in der Meldung. Je Termin, Datum und Stufe geht sie genau einmal raus (`notified_key`, atomar per Update); wer Datum oder Erinnerungen ändert, setzt sie zurück.
  Am Tag selbst steht außerdem `countdown_reached` im Ereignisprotokoll.
- Prüfung: `BASE_URL=... python3 e2e/countdown_e2e.py`. Der Tick gegen eine echte Datenbank: `COUNTDOWN_DB_TEST=1 DB_URL=… DB_USER=… DB_PASSWORD=… gradle test --tests '*CountdownTickTest*'` (ohne die Variable wird er übersprungen).

## Berührungen

Kleine Gesten zwischen den beiden: `POST /touch/send` mit `{"kind": "kiss" | "nudge" | "think" | "hug"}`. Kuss, Anstupsen und
„Ich denk an dich“ gehen sofort live an den Partner (WebSocket `/ws/touch`, Nutzlast nur `{"type":"touch","kind":...}`) und als
Push (`type=touch`, `action=<kind>`), nie mit Text. Pro Person und Art gilt ein Stundenlimit (Kuss 20, Anstupsen 30,
Gedanke 20, Umarmung 10) und zwischen zwei Berührungen mindestens drei Sekunden.

**Umarmung:** Die Einladung ist eine kurzlebige Sitzung im Speicher (ein Paar, eine Sitzung, 30 Minuten, nach einem Neustart
weg). Beide Apps melden über denselben WebSocket jede Sekunde `hold` und beim Loslassen `release`. Halten beide gleichzeitig
drei Sekunden am Stück, endet die Sitzung mit `{"type":"hug","state":"done"}` an beide und einem Eintrag `hug_done` im
Ereignisprotokoll. Zustände aus Sicht einer Person: `none`, `sent`, `invited`, `holding`, `both`, `done`.
`partnerHere` sagt, ob der Partner gerade auf dem Umarmungs-Bildschirm ist: Die App meldet dafür alle paar Sekunden `here` (Halten zählt mit,
nach 12 Sekunden ohne Meldung oder beim Trennen der Verbindung gilt er als weg). Die Einladung bleibt trotzdem 30 Minuten offen; die App zeigt dann
„Umarmung noch offen, … ist gerade nicht dabei“ statt „wartet“. Die Einladung geht **immer** auch als Push raus (eine offene Live-Verbindung heißt nicht, dass die App sichtbar ist); die App zeigt sie bei sichtbarem Fenster nicht an. Auch „here“ sendet die App nur bei sichtbarem Fenster. **Erinnerung:** Hält jemand und der Partner ist nicht auf dem Bildschirm, geht
`type=touch`, `action=hug_wait` als Push an ihn (frühestens 45 Sekunden nach der Einladung bzw. der letzten Erinnerung, höchstens dreimal je Einladung).
`GET /touch/hug` liefert den aktuellen Zustand. Test: `python3 e2e/touch_e2e.py`.

## Betrieb und Sicherheit (Checkliste)

**Beim Start geprüft:** Fehlt `JWT_SECRET` (oder ist es der Entwicklungswert), startet das Backend nicht (nur zum Entwickeln: `ALLOW_INSECURE_DEV=true`).
Ein Geheimnis unter 32 Zeichen und das Standard-Datenbankpasswort `change_me` erzeugen eine Warnung im Log.

**Was das Backend von selbst tut:** Sicherheits-Header an jeder Antwort (`nosniff`, CSP `default-src 'none'`, kein Referrer, `no-store`), JSON-Anfragen
über 256 KB werden mit `413` abgewiesen (Foto-Upload bis 16 MB), höchstens 900 Anfragen je Minute und Adresse, falsche Einladungscodes
werden begrenzt (8 je 30 Minuten), kaputtes JSON ergibt `400` ohne Interna. CORS ist nicht eingerichtet: Die App ist kein Browser, andere Ursprünge bekommen also keinen Zugriff.
WebSockets verlangen dasselbe Token wie alle anderen Routen. Logs enthalten keine Inhalte (Antworten, Fotos, Stimmung, Push-Ziele).
Ausnahme: **Ohne SMTP landet der Passwort-Reset-Code samt E-Mail im Log**; das ist für den Eigenbetrieb gedacht, bei mehreren Nutzern bitte SMTP einrichten.

**Netz:** Nur den Reverse-Proxy (443) ins Internet stellen. Postgres hat keinen Port nach außen; das soll so bleiben. Den Backend-Port (`BACKEND_PORT`)
nur an `127.0.0.1` oder das Proxy-Netz binden (`"127.0.0.1:8080:8080"`), wenn der Proxy auf demselben Rechner läuft. Der Container läuft ohne zusätzliche Rechte
(`no-new-privileges`, `cap_drop: ALL`).

**Geheimnisse** gehören nur in `.env` und `secrets/` (beides in `.gitignore`, Rechte `chmod 600`). Nie in Compose-Datei, Issues oder Logs einfügen.

**Backups verschlüsseln:** `./backup.sh` sichert Datenbank und Fotos in eine mit AES-256 verschlüsselte Datei (`backups/`) und räumt nach 14 Tagen auf.
Einmalig `openssl rand -base64 32 > secrets/backup.key` anlegen und den Schlüssel getrennt aufbewahren (Passwortmanager). Täglich per cron:
`30 3 * * * cd /pfad/zu/backend && ./backup.sh`. Zum Einspielen: `./backup.sh restore backups/DATEI.enc` entschlüsselt nach `restore-tmp/`
(`db.sql`, `photos/`); dann `docker compose exec -T postgres psql -U couples -d couples_app < restore-tmp/db.sql` (bei leerer Datenbank) und die Fotos
nach `./photos` kopieren. Backups auch extern ablegen (anderer Rechner, Cloud-Speicher); die Datei ist verschlüsselt. Probe-Wiederherstellung einmal im Quartal.

**Updates:** `docker compose pull && docker compose up -d`, vorher ein Backup ([Betrieb](../docs/hosting/betrieb.md)). Das Schema wird beim Start automatisch ergänzt (nur Tabellen und Spalten kommen hinzu).
Dependabot (`.github/dependabot.yml`) schlägt wöchentlich Aktualisierungen vor; Pull-Requests mit `gradle test` und `python3 e2e/security_e2e.py` prüfen.

**Firebase (optional):** Den Android-API-Schlüssel in der Google-Cloud-Konsole (APIs & Dienste > Anmeldedaten) auf das Paket `de.nicgeon.couplesapp` und den SHA-1-Fingerabdruck
des Release-Zertifikats beschränken; die Dienstkonto-Datei bekommt nur die Rolle „Firebase Cloud Messaging API Admin“.

**Datenschutz (DSGVO):** Konto löschen entfernt alle Daten des Kontos (Stimmungen, Antworten, Fotos, Sitzungen, Push-Ziele; ein Paar ohne Mitglieder wird gelöscht).
Auskunft und Export folgen als Daten-Export in der App; bis dahin liefert der Betreiber sie auf Anfrage aus der Datenbank. Fotos liegen verschlüsselt auf dem Server
(AES-256-GCM, pro Paar ein Schlüssel; ältere Fotos werden beim Start verschlüsselt), Immich-Zugangsdaten ebenfalls.
**Den Schlüssel nie verlieren:** Er stammt aus `PHOTO_KEY`, sonst `SECRETS_KEY`, sonst `JWT_SECRET`. Setze am besten einmalig `SECRETS_KEY` (`openssl rand -hex 32`),
**bevor** du `JWT_SECRET` je wechselst, und trage dafür den bisherigen Wert von `JWT_SECRET` ein (sonst sind die Fotos mit dem neuen Schlüssel unlesbar).
Ändert sich der Schlüssel, startet das Backend mit einer klaren Meldung nicht, statt Fotos unlesbar zu machen; den alten Wert wieder eintragen. Die App nutzt keine Analyse- und keine Werbe-SDKs.

**Prüfen:** `gradle test` (Einheitstests) und, gegen eine Testinstanz, `BASE_URL=http://localhost:8080 python3 e2e/security_e2e.py`: Anmeldung überall Pflicht, Paare sehen
nichts voneinander, kaputte Eingaben ergeben nie 5xx, Header, Größe, Begrenzungen und WebSocket. Das Skript legt Wegwerf-Konten an, also nicht gegen die Produktion richten.

## Live-Meldungen (Push)

Das Backend meldet Ereignisse des Partners sofort an dessen Gerät, auch bei geschlossener App. Es ist **kein Anbieter fest
eingebaut**: Jede Person wählt in der App (Konto > Mitteilungen) ihren Zustellweg und trägt ihn hier ein.

- **UnifiedPush** (immer verfügbar): Endpoint-URL einer frei wählbaren Verteil-App (zum Beispiel ntfy, den Server wählt die
  Person dort). Das Backend sendet per HTTP POST an diese Adresse. Liefert die App einen Schlüsselsatz, wird die Nutzlast nach
  RFC 8291 verschlüsselt (`aes128gcm`), sonst als Klartext-JSON gesendet.
- **FCM** (optional): Nur aktiv, wenn `FCM_SERVICE_ACCOUNT_FILE` auf eine Dienstkonto-Datei zeigt (Firebase-Konsole >
  Projekteinstellungen > Dienstkonten > „Neuen privaten Schlüssel generieren“). Datei nach `backend/secrets/fcm.json` legen,
  in der `.env` `FCM_SERVICE_ACCOUNT_FILE=/run/secrets/fcm.json` setzen. Der Schlüssel ist ein Geheimnis: nie ins Git, nie in
  Logs. Ohne ihn antwortet `GET /push/status` mit `"fcm": false`, und die App blendet den Google-Weg aus.
  **Die Datei muss für den Container lesbar sein:** Der Container läuft mit `cap_drop: ALL` und liest sie als anderer Benutzer als
  dem Besitzer auf dem Host. Eine Datei mit Modus 600 bleibt deshalb unlesbar (FCM ist dann stumm aus, `GET /push/status`
  liefert `"fcm": false`); `chmod 644 secrets/fcm.json` behebt das. Ob FCM an ist, steht beim Start im Log
  („FCM ist eingerichtet“, „FCM_SERVICE_ACCOUNT_FILE ist leer“ oder „konnte nicht gelesen werden“); fehlgeschlagene
  Zustellungen stehen dort ebenfalls (nur Weg und Ergebnis, nie Token, Ziel oder Inhalt).

Endpunkte (Bearer-Token; gleicher Vertrag wie bei BonBon):

| Aufruf | Antwort |
|---|---|
| `GET /push/status` | `{"fcm": bool, "unifiedpush": true}` |
| `POST /push/subscriptions` `{"type":"unifiedpush"\|"fcm","target":"…","deviceId":"…","keys":{"p256dh","auth"}}` | `201 {"id"}` neu, `200 {"id"}` ersetzt |
| `GET /push/subscriptions` | eigene Zustellwege, `target` maskiert |
| `DELETE /push/subscriptions/:id` | `{"ok":true}` oder `404` |
| `DELETE /push/subscriptions?deviceId=…` | `{"ok":true,"deleted":0\|1}` (idempotent) |

Pro Person höchstens 5 Zustellwege, 20 Registrierungen pro 15 Minuten. UnifiedPush-Adressen müssen `https` sein und auf
öffentliche Rechner zeigen (Schutz vor SSRF: keine privaten, lokalen oder Metadaten-Adressen, keine Weiterleitungen).
Nur für lokale Tests lassen `PUSH_ALLOW_HTTP=1` und `PUSH_ALLOW_PRIVATE=1` das zu.

Ereignisse (Nutzlast ist bewusst minimal und enthält **nie freie Texte der Nutzer**; die App formuliert den Text selbst. Meldungen der anderen Person tragen zusätzlich deren **Namen** `name` und bei `partner_mood` das **Gefühl** `mood`, siehe unten):
`partner_mood`, `partner_quiz` (Partner hat ein Quiz fertig beantwortet), `partner_pet` (+ `action`: `feed`, `play`, `pat`), `streak_state` (+ `action`: `wilt1`, `wilt2`, `crumbled`), `pet_state` (+ `action`: `hungry`, `sad`, `left`, `returned`, `grew`),
`streak_complete` (der Tag ist für euch beide erfüllt), `partner_joined`, `daily_new` (neue Frage des Tages am Morgen), `partner_daily` (Partner hat die Frage beantwortet, ohne Inhalt), `partner_list` (Partner hat etwas auf eine gemeinsame Liste gesetzt: höchstens eine Meldung je Liste und Person in 30 Minuten, nie mit Text oder Listenname), `weekly_review` (Sonntag ab 18 Uhr, einmal je Woche), `countdown` (+ `action`: `d30`, `d7`, `d1`, `d0`; beim Jahrestag zusätzlich `kind=anniversary` und `years`). Meldungen gehen meist an die **andere** Seite, `countdown` an beide.
Zeitgesteuerte Erinnerungen (Streak am Abend, Haustier) laufen weiter lokal auf dem Gerät; die Jahrestag-Erinnerung kommt jetzt als `countdown`-Push und läuft lokal nur noch, wenn kein Zustellweg eingerichtet ist.

**Name und Gefühl in der Nutzlast:** Kommt eine Meldung von der anderen Person (`partner_mood`, `partner_quiz`, `partner_pet`, `partner_daily`, `partner_joined`, `partner_list`, `touch`), steht `name` darin: der Spitzname, den die empfangende Person ihr gegeben hat, sonst deren Anzeigename (höchstens 40 Zeichen, nie die E-Mail-Adresse), bei `partner_mood` dazu `mood` (fester Bezeichner aus `ALLOWED_MOODS`). Beides geht **nur** an Wege, bei denen kein Fremder mitliest: **FCM** (die ausdrückliche Wahl, Google sieht es dann) und **UnifiedPush mit Schlüsselsatz** (Ende-zu-Ende verschlüsselt, RFC 8291). Bei **unverschlüsseltem UnifiedPush** (Klartext) bleiben `name` und `mood` weg; die App setzt den Namen dann aus ihrem lokalen Zwischenspeicher ein (`PushDispatcher.withPersonal`, `isPrivateTarget`). Gruppenmeldungen (Streak, Haustier-Zustand, Countdown, Frage des Tages, Rückblick) haben keinen Absender und tragen keinen Namen. Namen stehen nie im Log.

## Punkte: das gemeinsame Sparschwein

Ein **Sparschwein für beide** (Roadmap Punkt 20, Leitlinie 10): der Stand ist die Summe aller Buchungen des Paars, gleich für beide. Es füllt sich nur durch gemeinsames Tun und wird für das gemeinsame Zuhause ausgegeben; zwischen den beiden wird nichts verschoben, verglichen oder abgezogen, und Zuneigung (Berührung, Umarmung, Haustier) bringt keine Punkte. Tabellen: `point_entries` (nur anhängen, je Person gebucht, Stand = Summe des Paars), `couple_items` (Zubehör und gekaufte Stücke der Rubriken), `couple_look` (welches Stück je Rubrik gerade gilt), `shop_gifts` (Überraschungen) und `wishes` (Wunschzettel). Alle Werte stehen in `routes/PointsMath.kt` (`PointRules`) und kommen mit `GET /points` zur App.

| Aufruf | Zweck |
|---|---|
| `GET /points` | Stand des Sparschweins (`balance`; `partnerBalance` wiederholt ihn für ältere Apps), Verlauf (60, Aktivitäten derselben Ursache als eine Zeile mit der Summe beider), `week` (was diese Woche dazukam: Punkte, gemeinsame Tage, Antworten, Quizze, Partien), Regeln, Zubehör, Look, Pakete |
| `GET /points/summary` | Stand, Zubehör, `look` (Rubrik zu Kennung) und offene Überraschungen `gifts` (Startseite, Widget) |
| `GET /points/shop` | Stand, Zubehör und Stücke der Rubriken mit Preis und Besitz, Look, Pakete |
| `POST /points/shop/items/{key}/buy` `{"gift":bool?,"message":"≤60"?}` | Zubehör (`monstera`, `lights`, `candles`, `frames`, `cushion`, `ball`, `cactus`) oder ein Stück einer Rubrik kaufen (`<rubrik>:<kennung>`, z. B. `wall:sage`; Rubriken und Preise in `routes/ShopCatalog.kt`: `wall`, `floor`, `rug`, `window`, `lamp`, `frame`, `chair`, `coat`, `outfit`), bezahlt aus dem Sparschwein (beide dürfen). Mit `gift: true` wird es zur **Überraschung**: sofort bezahlt, gehört dem Paar aber erst, wenn die andere Person das Paket öffnet |
| `PUT /points/look` `{"slot","item"}` | Stück einer Rubrik für das Paar wählen (beide dürfen, ohne Zustimmung, die letzte Wahl gilt); nur der Standard der Rubrik oder ein gekauftes Stück, `item` leer = Standard; Meldung `look` ohne Hinweis |
| `POST /points/shop/gifts/{id}/open\|cancel` | Überraschung auspacken (nur die beschenkte Person; das Stück gehört dann dem Paar) oder zurücknehmen (nur die schenkende Person, die Punkte kommen zurück ins Sparschwein); höchstens drei offene Pakete |
| `GET /points/wishes` | Wunschzettel: eigene offene Wünsche (`mine`), die des Partners (`partner`) und die zuletzt erfüllten beider (`fulfilled`, 30) |
| `POST /points/wishes` `{"title":"≤40"}`, `PUT/DELETE /points/wishes/{id}` | eigenen Wunsch anlegen, ändern, löschen (nur offene; höchstens 20 offene je Person); ohne Preis, nie gezählt oder verglichen |
| `POST /points/wishes/{id}/fulfill` `{"voucher":bool?}` | Wunsch der **anderen** Person erfüllen (der eigene: 400, schon erfüllt: 409); `voucher: true`, wenn die App ihn vorher als Gutschein bei BonBon ausgestellt hat (der Server speichert nur das Kennzeichen) |

**Aktivitäten** buchen automatisch (`PointsEngine.award`, gleiche Ursache je Person nur einmal über `ref`, je Person höchstens 20 Punkte am Tag, für das Paar also 40): gemeinsamer Tag +5 für jede Person, Frage des Tages +3 je Antwort, Quiz fertig +5 je Person, Partie zu Ende +3 für beide, egal wer gewonnen hat (`awardGame`). **Meldungen** (`points`, Aktion `surprise`, `surprise_opened`, `wish_fulfilled`; still und nur zum Nachladen: `look`, `wishes`) tragen nie den Gruß, das Stück oder den Wunsch, Namen nur wie bei den anderen Meldungen. Export: `points.json` (Stand, Verlauf beider mit `person`, Wünsche, Zubehör, Look, Überraschungen). Löschen: `deletePointsData(coupleId)` bei Konto- und Paarlöschung. Prüfen: `PointsMathTest`, `PointsMigrationTest` (Postgres), `e2e/points_e2e.py`.

**Wege früherer Fassungen** (`POST /points/give`, `/points/reset`, `GET /points/reset-preview`, `/points/amends/…`, `/points/shop/offers…`, `/points/shop/buy`, `/points/shop/purchases/…`) antworten `410 Gone` mit dem Hinweis, die App zu aktualisieren. **Übergang** (`migrateSharedPoints`, bei jedem Start, wiederholbar): die beiden Stände sind von selbst eins (Summe des Paars), offene und gemeldete Wiedergutmachungen werden geschlossen, gekaufte und noch nicht eingelöste Angebote werden Wünsche der Person, die sie gekauft hat, und ihr Preis kommt als `refund` zurück ins Sparschwein (einmal), Angebote fallen weg. Der Verlauf bleibt.

## Sprache der Spiele

Wörter, Karten und Fragen der Minispiele laufen in der Sprache jeder Person, nicht in einer für beide. **Zeichnen, Wahrheit oder Pflicht** und **Wer kennt wen besser?** halten im Zustand nur Nummern (`"v": 2`; `WordLists.DRAW_DE/EN`, `TRUTH_*`, `DARE_*` und `KnowMeBank.de/en` haben dieselben Einträge an derselben Stelle, Tests prüfen das), und `GameEngine.view(state, seat, language)` setzt die Texte in der `Accept-Language` der abfragenden Person ein. Beim Zeichnen gilt ein Tipp in beiden Sprachen. Partien von vor dieser Fassung (ohne `v`) tragen ihre Texte selbst und laufen unverändert weiter. Neue Wörter, Karten und Fragen immer in beiden Sprachen und an derselben Stelle anhängen, bestehende nicht verschieben (laufende Partien kennen ihre Nummern).

Das **Wörter-Duell** braucht dasselbe Wort für beide: Die einladende Person wählt die Sprache (`POST /games` mit `options.lang` = `de` oder `en`). Sie steht als `lang` im `GameDto` (Einladung, Liste und Detail; bei den anderen Spielen `null`), damit die App sie auf der Karte zeigt. Ohne gültige Wahl gilt die Sprache des Paars (`couples.game_language`), sonst die App-Sprache der einladenden Person.

`PUT /pairing/language` `{"language":"de"}` setzt die Spielsprache des Paars (`de` oder `en`; leer oder `null` nimmt sie zurück, alles andere ist 400; 30 Änderungen je Stunde). Beide dürfen sie jederzeit ändern, die andere Person muss nicht zustimmen und bekommt keine Meldung. Sie belegt nur die Wahl beim Einladen vor; Stimmung, Quiz, Fragen und Meldungen bleiben in der App-Sprache jeder Person. Sie steht als `gameLanguage` in `PartnerResponse` und in `couple.json` des Exports und liegt in der Paar-Zeile, wird also mit dem Paar gelöscht. Prüfen: `GameEnginesTest`, `e2e/language_e2e.py`, `e2e/games_e2e.py`.

## Spitznamen

`PUT /pairing/nickname` `{"nickname":"Bärchen"}` setzt den Spitznamen, den die anfragende Person für ihren Partner vergibt (leer, `null` oder nur Leerraum entfernt ihn; höchstens 24 Zeichen, Zeilenumbrüche werden zu Leerzeichen, Steuerzeichen fallen weg; 30 Änderungen je Stunde). Antwort ist `PartnerResponse` mit `nickname`. **Nur die vergebende Person sieht ihn:** `GET /pairing/me` liefert ihn ausschließlich der Person, die ihn vergeben hat, der Partner bekommt ihn nie (auch nicht in Meldungen oder im Export). Tabelle `partner_nicknames` (`giver_id`, `target_id`, ohne Fremdschlüssel); Trennen löscht beide Richtungen, Kontolöschung alles, was die Person vergeben hat oder was für sie vergeben wurde. Im Export steht er in `couple.json` (`partner.nickname`) nur bei der vergebenden Person. Prüfen: `e2e/nickname_e2e.py`.

Zustellung geschieht im Hintergrund und blockiert nie die eigentliche Aktion. Bei vorübergehenden Fehlern wird zweimal
wiederholt, ein dauerhaft verschwundenes Ziel (404/410, FCM „UNREGISTERED“) wird gelöscht.

## Erinnerungen (Fotos)

- **Eigener Speicher** (Standard): Die App lädt Fotos hoch (JPEG/PNG, höchstens 15 MB). Das Backend kodiert sie neu (dabei verschwinden EXIF und
  Standort), skaliert auf höchstens 2560 px, erzeugt ein Vorschaubild und legt beides unter `PHOTO_DIR/<paar>/` ab. Zugriff haben nur die beiden
  Personen des Paars. Pro Paar gilt eine Grenze (`PHOTO_QUOTA_MB`, Standard 2048). Konto oder Paar löschen entfernt Zeilen und Dateien.
  **Wichtig:** Den Ordner `./photos` ins Backup aufnehmen. Steht ein Reverse-Proxy davor, muss er große Uploads erlauben
  (Nginx: `client_max_body_size 20m;`).
- **Immich:** Das Paar gibt Adresse und API-Schlüssel an und wählt ein Album. Das Backend ruft Immich auf (der Schlüssel erreicht nie ein Gerät und
  liegt mit AES-GCM verschlüsselt in der Datenbank; `SECRETS_KEY` bestimmt den Schlüssel). Läuft Immich im selben Netz wie das Backend, brauchen
  `IMMICH_ALLOW_HTTP=1` und `IMMICH_ALLOW_PRIVATE=1`. Auch dann bleiben Link-Local-Adressen (dort liegen die Cloud-Metadaten), „alle Adressen“, Multicast und
  Reserviertes gesperrt, ebenso IPv6-Übergangsadressen (NAT64, 6to4), die darauf zeigen (`push/UrlGuard`). Wer private Netze erlaubt, erlaubt allen
  Personen mit einem Paar, von diesem Server aus Adressen im eigenen Netz abzufragen (die Albumliste ist auf 20 je Stunde begrenzt): nur auf einem
  Server einschalten, dem ihr vertraut.
  **Nötige Berechtigungen des API-Schlüssels** (Immich: Kontoeinstellungen > API-Schlüssel > Neuer Schlüssel): `album.read`, `album.create`,
  `albumAsset.create`, `albumAsset.delete`, `asset.read`, `asset.view`, `asset.upload`. Mehr nicht. Heißen sie in einer älteren Immich-Version anders, hilft „Alle“ als Notlösung. „Löschen“ nimmt das Foto nur aus dem Album, es bleibt in Immich.
- **Meldung bei neuen Fotos:** Nach jedem Upload über `POST /photos` (eigener Speicher und Immich) sammelt `PhotoNotices` (`routes/PhotoNotices.kt`) die Fotos je hochladender Person und meldet der anderen Person `photo` mit `action` `added` und `count` (Anzahl, nie Foto oder Bildunterschrift): nach zwei Minuten, höchstens eine Meldung je halbe Stunde, was in der Pause dazukommt, geht mit der nächsten (`PhotoNoticeMath`, Test `PhotoNoticesTest`). Liegt nur im Speicher; nach einem Neustart fehlt höchstens die Meldung einer laufenden Runde.
- **Fotoquelle als Vorschlag:** `PUT /photos/source` ändert die Quelle nicht sofort, sondern legt einen **Vorschlag** an (Tabelle `photo_source_proposals`, ein offener je Paar, der Schlüssel liegt verschlüsselt wie bei `photo_sources`). Die **andere** Person nimmt ihn an (`POST /photos/source/accept`) oder lehnt ihn ab; wer vorgeschlagen hat, zieht ihn über `POST /photos/source/decline` zurück. Schlägt die andere Person etwas anderes vor, ersetzt das den offenen Vorschlag und die erste wird erneut gefragt. Bis zur Annahme gilt die bisherige Quelle; `GET /photos/source` nennt den offenen Vorschlag als `proposal` (`mine`, `type`, `immichHost`, `immichAlbum`, nie den Schlüssel). `PUT` antwortet `proposed` oder `unchanged` (der eigene Speicher ist schon aktiv). Meldung `photo_source` mit `action` `proposed`, `accepted`, `declined` (nie mit Adresse oder Schlüssel), Grenze 20 Vorschläge je Stunde und Person, Export `photos/index.json` (Feld `proposal`), Löschung mit Konto und Paar. `e2e/photos_e2e.py` startet dafür ein kleines Fake-Immich und braucht `IMMICH_ALLOW_HTTP=1` und `IMMICH_ALLOW_PRIVATE=1`.
- Endpunkte: `GET/PUT /photos/source`, `POST /photos/source/accept|decline`, `POST /photos/immich/albums`, `GET /photos?before=&limit=` (mit `hasMore` und `total` = alle Fotos der Quelle; Fotos mit genau derselben Aufnahmezeit bleiben auf einer Seite, sie kann deshalb etwas länger als `limit` sein), `GET /photos/random`, `GET /photos/{id}/thumb|file`,
  `POST /photos` (multipart: `file`, optional `caption`, `takenAt`), `PATCH /photos/{id}`, `DELETE /photos/{id}`.

## Quiz in zwei Sprachen
Globale Quiz-Pakete gibt es je Sprache (`quiz_packs.language`), jede Person sieht die Pakete ihrer App-Sprache (`Accept-Language`). Die Sprachfassungen eines Pakets tragen denselben `variant_key` (`relationship`, `love`, `everyday`, `fun`, `deep`, `future`, `spicy`) und stehen deckungsgleich da: gleiche Fragen in gleicher Reihenfolge, gleiche Reihenfolge der Antworten (`QuizSeedTest` prüft das). Haben beide eines Paars verschiedene Sprachen, spielen sie trotzdem **dasselbe Quiz**: Fortschritt, Antworten der anderen Person, Zurücksetzen und Export gelten für alle Sprachfassungen (`routes/QuizLinks.kt`), die Antwort „Frage 3, Antwort 2“ zählt in beiden. Ein neues Paket braucht beide Fassungen mit gleichem Schlüssel; eigene Pakete eines Paars sind sprachunabhängig. `e2e/quiz_e2e.py`.

## Minispiele
Acht Spiele für zwei: `tictactoe`, `connect4`, `battleship`, `memory` (mit euren Fotos, sonst mit Symbolen), `draw` (Zeichnen und Raten auf 16 × 16 Pixeln), `wordle` (Wörter-Duell), `truthdare` (Wahrheit oder Pflicht, ohne Sieger; den Text der gezogenen Karte sieht nur, wer sie gezogen hat: die andere Person bekommt `card.hidden` ohne Text, nach „Erledigt“ steht er in `last` für beide, eine übersprungene Karte bleibt für sie geheim), `knowme` (Wer kennt wen besser? in Raterunden: Eine Person beantwortet drei Fragen geheim, die andere rät Frage für Frage und sieht nach jedem Tipp die Auflösung, danach tauschen die Rollen; Fragetypen Auswahl, Regler 1 bis 5 und Rangfolge; Punkte je Tipp 2 für richtig, 1 für knapp daneben, sonst 0; die eingeladene Person beginnt; die Fragen stehen in `KnowMeQuestions.kt` je Sprache in zwei Formen, „du“ und „{name}“). Die **Regeln laufen nur auf dem Server** (`games/`, je Spiel eine reine Klasse `GameEngine`: Zustand rein, Zustand raus, Plätze 0 und 1); die App schickt Züge und zeigt, was `GameEngine.view` für ihren Platz herausgibt. Geheimes (Schiffe, verdeckte Karten, das gesuchte Wort, Antworten vor dem Ende) steht nie in der Antwort an den anderen Platz.
- Ablauf: Einladung (`POST /games {kind}`), die andere Person nimmt an (`POST /games/{id}/accept`, erst dann entsteht der Zustand) oder lehnt ab beziehungsweise die Einladende zieht zurück (`POST /games/{id}/decline`). Züge: `POST /games/{id}/move {move}` (Zug-Reihenfolge und Regeln prüft der Server, 409 „nicht dran“, 400 bei ungültigen Zügen), Stand: `GET /games/{id}`, Liste: `GET /games` (laufende, Einladungen und die letzten 10 beendeten), beenden oder entfernen: `DELETE /games/{id}`. `turnMine` ist wahr, wenn man dran ist oder beide gleichzeitig spielen.
- Grenzen: höchstens 8 offene Spiele je Paar und nur eins je Art, 30 Einladungen je Stunde und 240 Züge je 10 Minuten je Person, Spiele ohne Bewegung verschwinden nach 30 Tagen. Wörter und Karten richten sich nach der Sprache der einladenden Person (`WordLists`); Memory nimmt bis zu acht Fotos der Quelle des Paars (ab acht, sonst Symbole).
- Live: WebSocket `/ws/games` meldet „bei Spiel X hat sich etwas geändert“ (Kennung und Zustand, nie Inhalte). Meldung `game` mit `action` `invite`, `turn`, `finished`, `declined` und `kind` (nur Art und Aktion, nie Inhalte; Schalter „Minispiele“ in der App).
- Export `games.json` (Stand wie in der App gesehen), Löschung mit Konto und Paar (`deleteGameData`), Ereignis `game_finished` im Protokoll. Tests `GamesTest`, `GameEnginesTest`, `e2e/games_e2e.py`.
- **Verlauf:** Beim Ende einer Partie wird ihr Ergebnis in `game_results` festgehalten (Art, Ausgang, Zeitpunkt, Gewinner; nie Inhalte wie Wörter, Karten oder Antworten) und bleibt, auch wenn das Spiel später entfernt wird oder nach 30 Tagen verschwindet; beim Start werden fehlende Ergebnisse alter Spiele nachgetragen (`backfillGameResults`). `GET /games/history?before=<Zeitpunkt>&limit=<1..60>` liefert die Partien neueste zuerst (`result` aus Sicht der Person: `win`, `lose`, `draw`, `done`) samt Summen `totals` (gespielt, gewonnen, verloren, ohne Sieger, je Art) über alle. Dieselben Ergebnisse erscheinen als Momente `game` in `GET /moments` (Art in `code`, Ausgang in `result`), als Abschnitt `games` im Wochenrückblick und im Export `game-history.json`; Löschung mit Konto und Paar über `deleteGameData`. Tests `GameHistoryTest`, `e2e/games_e2e.py`.

## Stimmungsverlauf
`GET /mood/history?days=<7..92, Standard 30>` liefert die letzten Tage bis heute (älteste zuerst, ohne Lücken): je Tag das **letzte** Gefühl jeder Person (`mine`, `partner`, null = nichts gesetzt; Tagesgrenze in `STREAK_ZONE`) und eine Zusammenfassung (`mineTop`, `partnerTop` mit dem häufigsten Gefühl und seinen Tagen, `mineDays`, `partnerDays`, `bothDays`, `sameDays`). Er rechnet aus den `mood_set`-Einträgen des Ereignisprotokolls (`MoodHistoryMath`, `MoodHistoryMathTest`), es gibt keine eigene Tabelle; der Export enthält die Einträge schon (`activity.json`). Grenze 60 Abfragen je 10 Minuten; Prüfung in `e2e/mood_e2e.py`.

## Momente (Zeitleiste der Erinnerungen)
`GET /moments?before=<Datum>&limit=<1..60>` liefert die Momente des Paars neueste zuerst, in Seiten, die an Tagesgrenzen enden (`hasMore`, weiter mit `before` = Tag des letzten Moments): `daily` (beantwortete Fragen des Tages, nur wenn die anfragende Person selbst geantwortet hat, mit beiden Antworten und `askedBy` bei eigenen Fragen), `milestone` mit `code` `streak` (7, 14, 30, 50, 100, 150, 200, 365, 500, 730, 1000 Tage, aus den gemeinsamen Tagen mit derselben Lücken-Regel wie der Streak), `joined` (Verbindung) und `anniversary` (`n` Jahre, aus dem Jahrestag) sowie `pet` (`away`, `returned` mit dem Namen des Haustiers, `grew` mit `n` = neue Phase 1 Jungtier, 2 Erwachsen, 3 Alt). Rechenlogik rein in `MomentsMath` (`MomentsMathTest`), Grenze 60 Abfragen je 10 Minuten, Prüfung in `e2e/daily_e2e.py`. Die Antworten gehören zu den Daten, die der Export schon enthält.

## Frage des Tages
- Fragenpool (120 Fragen, Deutsch und Englisch, Kategorien) wird beim Start idempotent in die Datenbank geschrieben (`DailyQuestionSeed.kt`);
  weitere Fragen mit neuen Schlüsseln (`q121` …) anhängen, bestehende Schlüssel nie ändern.
- Je Paar und Tag eine Frage (Tagesgrenze wie beim Streak), ohne Wiederholung, bis der Pool durch ist.
- Endpunkte: `GET /daily` (Text in der Sprache aus `Accept-Language`), `PUT /daily/answer` (`{text}`, 1–1000 Zeichen, erste Antwort zählt für die Streak),
  `GET /daily/history?before=&limit=`. Die Antwort des Partners wird erst nach der eigenen ausgeliefert, auch im Verlauf.
- Push `daily_new` (ab 9 Uhr, einmal je Tag) und `partner_daily`, nie mit Inhalt; Kontolöschung entfernt alle Antworten.
- **Eigene Fragen der Paare:** Tabelle `couple_questions` (Text ≤200 Zeichen, Autor, `used_day`), die gestellte Frage steht in `couple_daily_questions` mit Schlüssel `own` und `own_question_id`. Welche eigene Frage heute dran ist, regelt `DailyOwn.pick`: die am längsten wartende, **nie an zwei Tagen hintereinander** (dazwischen eine aus dem Pool), und höchstens fünf wartende je Person. Wartende Fragen sieht nur, wer sie geschrieben hat (vom Partner nur die Anzahl), kein Push beim Schreiben. `GET/POST /daily/questions`, `DELETE /daily/questions/{id}` (nur eigene, noch wartende; 20 neue je Stunde). `GET /daily` und der Verlauf tragen `own` und `askedBy` (`me`/`partner`). Export: `own-questions.json` (nur die eigenen), Löschung mit `deleteDailyData`. Prüfen: `e2e/daily_e2e.py`.
- **Fragen von damals (Roadmap Punkt 28):** Höchstens alle 30 Tage (`DailyRepeat.GAP_DAYS`) wird statt einer neuen Frage eine wiederholt, die beide vor 182 bis 365 Tagen beantwortet haben (älteste zuerst, jede höchstens einmal, nie eigene Fragen, nicht wenn derselbe Schlüssel danach schon wieder dran war; eigene Fragen gehen vor). Die neue Zeile in `couple_daily_questions` trägt `repeat_of` (Kennung des ersten Tages). `GET /daily` liefert dann `repeat` mit `day` (erster Tag) und, sobald die anfragende Person heute geantwortet hat, `myAnswer` und `partnerAnswer` von damals; Verlauf und Momente tragen `repeatOf` (Tag), der Export ebenso. Die Morgenmeldung ist `daily_new` mit `action=repeat`. Prüfen: `DailyRepeatTest`.
- **Reaktionen (Roadmap Punkt 27):** `PUT /daily/reaction` `{"reaction":"new|heart|more"|null, "day"?}` reagiert auf die Antwort der anderen Person (erst wenn beide geantwortet haben, sonst 409; unbekannte Reaktion 400; `null` nimmt sie zurück, 60 je Stunde). Gespeichert an der Antwortzeile der anderen Person (`daily_answers.reaction`). `GET /daily` und der Verlauf tragen `myReaction` (meine Reaktion auf die andere Antwort) und `partnerReaction` (ihre auf meine). Push `partner_daily` mit Aktion `reaction` und dem Schlüssel, nur beim Setzen oder Ändern; Export bei den Fragen als Satz.

## Gutscheine (BonBon-Anbindung)

Die App nutzt [BonBon](https://github.com/Nicgeon/bonbon) (eigener Dienst, z. B.
`https://gift.g3on.de`) als Speicher für die Gutscheine eines Paars. Dieses Backend
bleibt die Autorität für Identität und Paar und stellt nur eine kurzlebige,
signierte Assertion aus (JWT HS256, 120 s, einmalig); die App tauscht sie bei BonBon
gegen ein Bearer-Token und spricht BonBon danach direkt an.

Einrichtung (in `backend/.env`, nicht ins Git):

```
BONBON_SSO_SECRET=<openssl rand -base64 48>   # mind. 32 Byte, nicht gleich JWT_SECRET
BONBON_BASE_URL=https://gift.g3on.de          # ohne Slash am Ende
```

Derselbe Wert muss in BonBon als `SSO_SHARED_SECRET` stehen. Ohne beide Variablen
(oder bei zu kurzem Geheimnis) ist die Funktion aus: der Endpunkt antwortet `404`,
im Start-Log steht "BonBon-Anbindung aus". Die Uhren beider Server müssen auf etwa
60 Sekunden übereinstimmen, sonst lehnt BonBon die Assertion ab (der Grund steht dort
als Kürzel im Log, z. B. `iat-zukunft` oder `abgelaufen`).

```bash
curl -X POST http://localhost:8080/integrations/bonbon/assertion \
  -H "Authorization: Bearer <TOKEN_A>"
```

Antwort: `{"assertion":"<JWT>","baseUrl":"https://gift.g3on.de","partnerId":"<UUID>","pairedAt":"<Zeitstempel>"}`.
Ohne verknüpften Partner `400`.

## Mehrere Haustiere

Ein Paar kann beliebig viele Tiere haben (Sicherheitsgrenze `PointRules.PETS_MAX` = 30). Das erste zieht von selbst ein, jedes weitere kostet 150 Punkte (`PointRules.PET`) aus dem gemeinsamen Sparschwein und kommt als Baby.

- `GET /pets` liefert alle (`pets`, in der Reihenfolge des Einzugs), den Preis (`price`) und `canAdopt`. `POST /pets {species, name}` holt ein weiteres (Code `POINTS_LOW` oder `PETS_FULL` bei 409); die andere Person bekommt `pet_state`/`adopted` ohne Name und Art.
- `/pets/{id}/feed`, `/play`, `/pat`, `/lure`, `/history`, `/name` und `/species` arbeiten wie die Wege unter `/pet`, nur für das genannte Tier. `/pet/…` meint immer das **erste** Tier (`pets.ord` = 0), damit ältere Apps unverändert laufen.
- `PUT /pets/{id}/look {slot, item}` wählt Fell (`coat`) und Outfit (`outfit`) je Tier; ein gekauftes Stück dürfen alle Tiere tragen. Beim ersten Tier ist das weiterhin der Look des Paars (`couple_look`), bei den anderen steht es in ihrer Zeile.
- Zustand, Wartezeiten und Wachstum hat jedes Tier für sich. Bis zur nächsten gleichen Handlung vergehen beim Füttern und Spielen 24 Minuten, beim Streicheln 8 (`PetAction.cooldown`). Mehr Tiere sollen aber nicht mehr Strafe heißen: Je Lauf kommt höchstens **eine** Meldung über hungrige, traurige oder weggelaufene Tiere (mit `count`, wenn es mehrere sind), und **ein** Stück Pflanze lockt alle weggelaufenen zurück. Der Streak-Abzug steht immer beim ersten Tier.
- Ereignisse weiterer Tiere tragen ihre Kennung (`"pet": "<id>"`), Einträge ohne gehören zum ersten.
- Live (`/ws/pet`): Meldungen zum ersten Tier haben wie bisher das Feld `pet`, die der anderen stattdessen `other`; `{"action":"PETS"}` heißt „Liste neu laden“. Ältere Apps können die neuen Formen nicht lesen und bleiben so bei ihrem einen Tier.
- **Zurück auf ein älteres Image** geht nur, solange kein Paar ein zweites Tier hat: Ältere Fassungen erwarten genau eine Zeile je Paar.

## Haustier wächst

Jedes Tier wächst in vier Phasen: Baby, Jungtier (ab 14 Wachstum), Erwachsen (ab 60), Alt (ab 365). Jeder Tag seit der Adoption bringt so viel Wachstum, wie das Tempo des Tages ist: Das Grundtempo startet bei 1,0, sinkt an einem Tag ohne Pflege um 0,2 (nie unter 0,3) und steigt an einem gepflegten Tag wieder um 0,2 (bis 1,0); jede Pflege (Füttern, Spielen, Streicheln) legt für den Tag 0,2 drauf, höchstens 0,8. Gut gepflegt wird das Tier nach etwa 10 Tagen ein Jungtier, nach etwa 6 Wochen erwachsen und nach etwa 9 Monaten alt. Weggelaufen wächst es nicht, kleiner wird es nie.

- Rechenregeln rein in `PetGrowthMath` (`routes/PetGrowth.kt`, Test `PetGrowthTest`, Werte in Hundertsteln). Spalten an `pets`: `growth`, `growth_base`, `growth_day` (bis wann eingerechnet), `care_day`/`care_count` (Pflegen des laufenden Tags), `adopted_at`.
- Eingerechnet wird im Haustier-Tick (stündlich, beim Abrufen und vor jeder Pflege, damit die Pflegen von gestern zählen, bevor heute neu gezählt wird), Tag für Tag in `STREAK_ZONE`. Eine neue Phase meldet `pet_state`/`grew` an beide (ohne Inhalte), schreibt `pet_grew` ins Protokoll (bleibt beim Kürzen) und erscheint als Moment `pet`/`grew` in der Zeitleiste.
- `GET /pet` liefert nur `phase` (0 bis 3) und `ageDays`, nicht das Wachstum: wann die nächste Phase kommt, bleibt eine Überraschung. Der Export (`pet.json`) enthält Phase, Wachstum, Grundtempo und Adoption.
- Tiere aus der Zeit davor rechnet `backfillPetGrowth` beim Start nach (Adoption = frühestes Ereignis des Tiers, sonst die Verknüpfung; Pflegen aus dem Protokoll, bis 400 Tage zurück).

## Neue Verbindung nach einer Trennung

**Eine neue Verbindung beginnt leer.** Aktivitätstage (`daily_activities`) und Antworten auf die allgemeinen Quizze (`quiz_answers`) gehören der Person, nicht dem Paar. Für ein Paar zählen sie erst ab dem Beginn der Verbindung (`Couples.createdAt`): über `jointDaysOf`/`daysOf(userId, since)` in `StreakRoutes.kt` und `answerOn`/`answeredCount(…, since)` in `QuizLinks.kt`. Streak, Meilensteine, Rückblick, Jahresgespräch, Locken, Quiz und Export nehmen nur diese Wege; geprüft von `e2e/switch_e2e.py`.

## Debug-Werkzeug (Zustände zum Testen)

Setzt Haustier, Streak und Sparschwein eines Paares in bestimmte Zustände und führt die stündlichen Arbeiten sofort aus, damit sich Anzeigen und Meldungen in der App ohne Warten prüfen lassen. Es ist eine Kommandozeile im Container, kein HTTP-Weg: Wer es benutzen will, braucht Zugang zum Server. Es läuft nur mit `DEBUG_TOOLS=true` in `.env` (danach `docker compose up -d`), sonst bricht es ab, ehe es die Datenbank anfasst. Code: `debug/DebugCli.kt`, Prüfung: `DebugCliTest` und `e2e/debug_e2e.py`.

```bash
docker compose exec backend debug help
docker compose exec backend debug status --couple du@example.org
docker compose exec backend debug pet    --couple du@example.org --status hungry --hunger 15   # ok | hungry | sad | away, --ready hebt Abklingzeiten auf
docker compose exec backend debug pet    --couple du@example.org --pet 2 --status sad          # ein weiteres Tier (Nummer in der Reihenfolge des Einzugs)
docker compose exec backend debug pet    --couple du@example.org --phase baby --age 3          # baby | young | adult | old, Alter in Tagen
docker compose exec backend debug pet    --couple du@example.org --grow-into young             # knapp unter die Phase; der nächste Tick lässt es hineinwachsen
docker compose exec backend debug streak --couple du@example.org --days 29 --state open        # ok | open | wilt1 | wilt2 | crumbled, --today <mail>
docker compose exec backend debug points --couple du@example.org --add 500                    # Sparschwein füllen (negativ: ab), ohne --add nur der Stand
docker compose exec backend debug since  --couple du@example.org --weeks 2                     # Verbindung n Wochen zurückverlegen (Rückblick, Wochengespräch)
docker compose exec backend debug offline --couple du@example.org --back 20                   # laufende Offline-Zeit n Minuten zurückverlegen (Streak ab 15 Minuten, Ende)
docker compose exec backend debug tick   --only pets                                          # Meldungen zu Haustier und Streak jetzt
docker compose exec backend debug tick   --skip decay                                         # alle stündlichen Arbeiten außer dem Absinken der Werte
```

- Das Paar wird über die E-Mail einer der beiden Personen gewählt.
- `pet --status` setzt die letzte Zuwendung so weit zurück, dass das Tier den Zustand hat; die Meldung dazu kommt mit `tick --only pets` (einmal je Stufe).
- `pet --phase` setzt das Wachstum auf den Anfang der Phase, `--grow-into` knapp darunter (der nächste `tick --only pets` rechnet einen Tag ein: das Tier wächst hinein, beide bekommen die Meldung, Verlauf und Zeitleiste einen Eintrag), `--age` setzt die Adoption zurück. `status` zeigt Wachstum, Grundtempo, Pflegen heute und Alter.
- `points --add` bucht direkt ins Sparschwein (im Verlauf als „Debug“), etwa um den Shop zu prüfen; `e2e/points_e2e.py` nutzt das.
- `streak` **schreibt die Aktivitätstage beider neu**, die bisherigen gehen verloren (auch der Bestwert der alten Serie). `--days 0` löscht sie. Gemeinsame Tage zählen erst ab dem Tag der Verbindung; ist die Serie länger, verlegt das Werkzeug ihn mit zurück.
- Die App zeigt den neuen Stand beim nächsten Laden (Startseite neu öffnen); die Live-Verbindung bekommt Änderungen des Werkzeugs nicht mit, weil es ein eigener Prozess ist.
- Lokal ohne Docker: `DEBUG_TOOLS=true DB_URL=… DB_USER=… DB_PASSWORD=… java -jar build/libs/*-all.jar debug …`.

## Projektstruktur

```
backend/
├── build.gradle.kts, settings.gradle.kts   Gradle (Kotlin 2.2, Ktor 3, Exposed)
├── Dockerfile                  Build-Stage mit Gradle, Laufzeit mit JRE; legt app-dist/ ins Image
├── docker-compose.example.yml  Vorlage: Backend + Postgres (als docker-compose.yml kopieren)
├── .env.example                Vorlage für alle Einstellungen (als .env kopieren)
├── update-config.sh            übernimmt neue Einstellungen in eine bestehende .env (mit --compose auch die Compose-Datei)
├── backup.sh, debug.sh         verschlüsselte Sicherung; Debug-Werkzeug im Container (nur mit DEBUG_TOOLS=true)
├── app-dist/                   die APK für die Aktualisierung in der App (füllt der Release-Job)
├── e2e/                        Ende-zu-Ende-Prüfungen in Python (nur Standardbibliothek), je Feature ein Skript
└── src/
    ├── main/kotlin/com/couplesapp/
    │   ├── Application.kt      Verdrahtung: Hardening, Fehlertexte, JWT-Auth, alle Routen
    │   ├── routes/             je Feature eine Datei Route.xRoutes() und reine Rechenteile (…Math.kt, Kataloge)
    │   ├── models/             Tabellen (Exposed) und DTOs
    │   ├── db/                 Verbindung, Schema-Ergänzung, stündliche Arbeiten (CleanupScheduler), Fragen und Quizze
    │   ├── games/              Regeln der Minispiele (GameEngine je Spiel, Wortlisten in zwei Sprachen)
    │   ├── photos/             Fotoquellen (eigener Speicher, Immich), Bildverarbeitung, Verschlüsselung
    │   ├── push/               Zustellung (UnifiedPush, FCM, Web-Push-Verschlüsselung), Ruhe bei „Zusammen offline“
    │   ├── export/             Daten-Export als ZIP
    │   ├── security/           Passwörter, JWT, Sitzungen, Begrenzungen, Header, BonBon-SSO
    │   ├── ws/                 WebSocket-Register je Feature (gemeinsame SocketRegistry)
    │   ├── i18n/               englische Fassung der Fehlertexte
    │   ├── email/              SMTP für Passwort-Reset-Codes
    │   └── debug/              Debug-Werkzeug (java -jar … debug …)
    └── test/kotlin/com/couplesapp/   Unit-Tests (einige nur gegen Postgres, z. B. mit COUNTDOWN_DB_TEST=1)
```

## Wichtige Lektionen aus der Entwicklung

- **Umstieg auf Ktor 3 (Dezember 2026):** `CallLogging` liegt jetzt in
  `io.ktor.server.plugins.calllogging`, Routen-Handler haben den Empfänger
  `RoutingContext`, WebSocket-Zeiten sind `kotlin.time.Duration`, Uploads
  liest man suspendierend über `PartData.FileItem.provider()`. Mit Ktor 3
  baut das Backend auch unter Gradle 9 (das Plugin von Ktor 2.3 brachte ein
  altes Shadow mit, das dort nicht mehr lief).
- **Kotlin-Serialization-Compiler-Plugin nicht vergessen**
  (`kotlin("plugin.serialization")`) - ohne das wird `@Serializable`
  ignoriert und es kracht erst zur Laufzeit.
- **Bei neuen NOT-NULL-Spalten `.default()` statt `.clientDefault()`**
  verwenden - `clientDefault` erzeugt keinen echten SQL-Default, `ALTER
  TABLE ... NOT NULL` schlägt sonst bei bereits existierenden Zeilen fehl.
- **E-Mails immer normalisieren** (trim + lowercase) vor Vergleich/Speicherung,
  sonst zählen `Test@x.de` und `test@x.de` als unterschiedliche Accounts.
- **Bei jeder Code-Änderung: Rebuild, nicht nur Neustart** in Dockge/Docker
  Compose - sonst läuft weiterhin das alte Image.

## Nächste mögliche Schritte

Siehe [ROADMAP.md](../ROADMAP.md) im Projekt-Root.
