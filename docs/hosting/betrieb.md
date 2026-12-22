# Server aktualisieren und betreiben

Kurzfassung für den Betrieb mit Docker Compose; Einrichtung, Sicherheit und alle Einstellungen stehen in [`backend/README.md`](../backend/README.md) (Abschnitt „Betrieb und Sicherheit“).

## Update

```bash
cd /pfad/zu/couplesapp/backend
./backup.sh                     # vorher sichern (verschlüsselt, siehe README)
git pull
docker compose up -d --build    # bauen und neu starten
docker compose logs -f backend  # Start prüfen
```

**Oder ohne Bauen, mit dem fertigen Image** aus der GitHub Container Registry (entsteht bei jedem Release, für amd64 und arm64): `BACKEND_TAG` in `.env` wählt `latest` (stabile Versionen, volle Releases), `beta` (Vorversionen zum Testen, Pre-Releases) oder eine feste Version wie `0.5.9`. Die App bekommt über die Aktualisierung in der App genau die Version, die im Image liegt. In einer älteren `docker-compose.yml` fehlt die Zeile `image:` des Dienstes `backend`, sie steht in der Vorlage.

```bash
docker login ghcr.io -u Nicgeon   # einmalig; Passwort = Token mit dem Recht read:packages (das Repo ist privat, das Image deshalb auch)
docker compose pull backend
docker compose up -d
```

- **Neu bauen, nicht nur neu starten:** Ein Neustart (`restart`) startet das alte Image. Weder `down` noch `--no-cache` sind nötig; der Gradle-Cache bleibt erhalten, ein Build dauert 1 bis 2 Minuten.
- **Neue Einstellungen:** Jede neue Variable steht in `.env.example` und `docker-compose.example.yml`; `.env` und `docker-compose.yml` überschreibt ein `git pull` nie. Nach dem Pull übernimmt `./update-config.sh` sie:
  - **`.env`:** Fehlende Variablen werden mit dem Wert und Kommentar der Vorlage ans Ende angehängt, deine Werte bleiben unberührt (Sicherung `.env.bak-<zeit>`). Danach die neuen Zeilen am Ende kurz prüfen.
  - **`docker-compose.yml`:** Das Skript zeigt die Unterschiede; `./update-config.sh --compose` ersetzt die Datei durch die Vorlage (Sicherung `docker-compose.yml.bak-<zeit>`). Die Vorlage nimmt alle Einstellungen aus `.env`, eigene Änderungen (andere Ports, Netze, zusätzliche Volumes) gehören deshalb in eine `docker-compose.override.yml` daneben: Compose liest sie automatisch mit, und kein Update überschreibt sie.
  - Zum Schluss prüft es mit `docker compose config`, ob alles zusammenpasst.
- **Datenbank:** Das Schema wird beim Start automatisch ergänzt (nur Tabellen und Spalten kommen hinzu, nichts wird entfernt oder umgebaut). Ein Zurückspielen eines alten Standes ist deshalb ohne Backup nicht vorgesehen: `./backup.sh` vorher macht es möglich.
- **Schlüssel nie ändern:** `JWT_SECRET` und `SECRETS_KEY` sichern Fotos und Zugangsdaten. Ändert sich der Schlüssel, startet das Backend nicht mehr, solange Fotos liegen (siehe README, „Datenschutz“).

## Zustände zum Testen (Debug-Werkzeug)

Mit `DEBUG_TOOLS=true` in `.env` (danach `docker compose up -d`) lassen sich Haustier und Streak eines Paares setzen und die stündlichen Arbeiten sofort auslösen: `docker compose exec backend debug help`. Beschreibung in `backend/README.md` („Debug-Werkzeug“). Achtung: `debug streak` schreibt die Streak-Tage des Paares neu.

## Prüfen nach dem Update

1. `curl https://dein-server/ping` antwortet.
2. Im Log steht „Application started“ und, falls eingerichtet, „FCM ist eingerichtet“ (sonst „FCM_SERVICE_ACCOUNT_FILE ist leer“ oder „konnte nicht gelesen werden“: Die Datei muss für den Container lesbar sein, `chmod 644`).
3. `GET /push/status` zeigt `"fcm": true`, wenn der Google-Weg gebraucht wird.
4. In der App anmelden und eine Stimmung setzen.

## Reihenfolge mit der App

Erst den Server aktualisieren, dann die neue App-Version freigeben (`docs/RELEASE.md`). Ältere Apps laufen am neuen Server weiter. Löst eine neue Funktion einen neuen Endpunkt aus, kennt ein alter Server ihn nicht; die App zeigt dann einen Fehler an der betroffenen Stelle.

## Regelmäßig

- **Täglich:** `./backup.sh` per cron; Backups auch extern ablegen. Einmal im Quartal eine Probe-Wiederherstellung.
- **Wöchentlich:** Dependabot-Vorschläge (Pull-Requests) prüfen: Die CI läuft nicht von selbst, sie für den Zweig des Vorschlags unter Actions > CI > „Run workflow“ starten (grün, dann mergen).
- **Monatlich:** Basis-Images neu ziehen (`docker compose pull && docker compose up -d --build`) und den Host aktualisieren.
