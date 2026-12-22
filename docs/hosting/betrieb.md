# Betrieb: aktualisieren, sichern, pflegen

[Doku-Übersicht](../README.md) · [Server aufsetzen](installation.md) · [Konfiguration](konfiguration.md) · [Hilfe](hilfe.md)

## Aktualisieren

```bash
cd /pfad/zu/couplesapp/backend
./backup.sh                                    # vorher sichern
git pull                                       # neue Vorlagen und Skripte
docker compose pull && docker compose up -d    # neues Image holen und starten
docker compose logs -f backend                 # Start prüfen
```

- **Welche Version kommt,** wählt `BACKEND_TAG` in der `.env`: `latest` (stabil), `beta` (Vorversionen) oder eine feste Nummer ([Versionen](../versionen.md)). Das Image ist öffentlich, eine Anmeldung an der Registry ist nicht nötig. Es enthält die passende APK: Die App bietet genau diese Version zur Aktualisierung an.
- **Selbst bauen** statt ziehen: `docker compose up -d --build`. Ein selbst gebautes Image enthält keine APK. Weder `down` noch `--no-cache` sind nötig.
- **Neu starten genügt nicht:** `docker compose restart` startet das alte Image.
- **Neue Einstellungen:** Jede neue Variable steht in `.env.example` und `docker-compose.example.yml`; `.env` und `docker-compose.yml` überschreibt ein `git pull` nie. Nach dem Pull übernimmt `./update-config.sh` sie:
  - **`.env`:** Fehlende Variablen werden mit dem Wert und Kommentar der Vorlage ans Ende angehängt, deine Werte bleiben unberührt (Sicherung `.env.bak-<zeit>`). Danach die neuen Zeilen am Ende kurz prüfen.
  - **`docker-compose.yml`:** Das Skript zeigt die Unterschiede; `./update-config.sh --compose` ersetzt die Datei durch die Vorlage (Sicherung `docker-compose.yml.bak-<zeit>`). Die Vorlage nimmt alle Einstellungen aus `.env`, eigene Änderungen (andere Ports, Netze, zusätzliche Volumes) gehören deshalb in eine `docker-compose.override.yml` daneben: Compose liest sie automatisch mit, und kein Update überschreibt sie.
  - Zum Schluss prüft es mit `docker compose config`, ob alles zusammenpasst.
- **Datenbank:** Das Schema wird beim Start automatisch ergänzt (nur Tabellen und Spalten kommen hinzu, nichts wird entfernt oder umgebaut). Ein Zurückspielen eines alten Standes ist deshalb ohne Backup nicht vorgesehen: `./backup.sh` vorher macht es möglich.

**Prüfen nach dem Update**

1. `curl https://dein-server/ping` antwortet.
2. Im Log steht „Application started“ und, falls eingerichtet, „FCM ist eingerichtet“ (sonst „FCM_SERVICE_ACCOUNT_FILE ist leer“ oder „konnte nicht gelesen werden“: Die Datei muss für den Container lesbar sein, `chmod 644`).
3. `GET /push/status` zeigt `"fcm": true`, wenn der Google-Weg gebraucht wird.
4. In der App anmelden und eine Stimmung setzen.

**Reihenfolge mit der App:** Erst den Server aktualisieren, dann die neue App-Version freigeben ([Veröffentlichen](../entwicklung/veroeffentlichen.md)). Ältere Apps laufen am neuen Server weiter. Löst eine neue Funktion einen neuen Endpunkt aus, kennt ein alter Server ihn nicht; die App zeigt dann einen Fehler an der betroffenen Stelle.

## Sichern

Gesichert werden die Datenbank und der Ordner `photos/`. Das Skript macht beides in eine mit AES-256 verschlüsselte Datei:

```bash
openssl rand -base64 32 > secrets/backup.key && chmod 600 secrets/backup.key   # einmalig; Schlüssel getrennt aufbewahren!
./backup.sh                                                                     # backups/couples-<Zeit>.tar.gz.enc
```

Täglich per cron (`crontab -e`): `30 3 * * * cd /pfad/zu/couplesapp/backend && ./backup.sh`. Backups älter als 14 Tage räumt das Skript auf; lege sie zusätzlich auf einem anderen Rechner ab und probiere die Wiederherstellung einmal aus (`./backup.sh restore DATEI`, Einspielen: [`backend/README.md`](../../backend/README.md#betrieb-und-sicherheit-checkliste)).

**Schlüssel nie verlieren:** Ohne `SECRETS_KEY` (oder `JWT_SECRET`, wenn kein eigener gesetzt ist) sind die Fotos nicht mehr lesbar, siehe [Schlüssel](konfiguration.md#schlüssel). Sichere `.env` und `secrets/` getrennt vom Backup.

## Sicherheits-Checkliste

- [ ] `JWT_SECRET`, `SECRETS_KEY` und `DB_PASSWORD` sind eigene Zufallswerte, `.env` hat die Rechte `600`
- [ ] Nur Port 443 ist aus dem Internet erreichbar; Port 8080 ist an `127.0.0.1` gebunden oder nur für den Proxy offen
- [ ] `TRUST_PROXY` passt (mit Proxy `true`, ohne `false`)
- [ ] `REGISTRATION_OPEN=false`, sobald alle Konten stehen
- [ ] `DEBUG_TOOLS`, `PUSH_ALLOW_*` und `ALLOW_INSECURE_DEV` sind nicht gesetzt
- [ ] Backup läuft täglich, liegt auch auf einem anderen Rechner, und eine Wiederherstellung ist einmal geprobt
- [ ] Der Server läuft mit der neuesten Version

Hintergründe und Einzelheiten: [`backend/README.md`](../../backend/README.md#betrieb-und-sicherheit-checkliste).

## Regelmäßig

- **Täglich:** `./backup.sh` per cron; Backups auch extern ablegen. Einmal im Quartal eine Probe-Wiederherstellung.
- **Bei jedem Release:** aktualisieren. Sicherheitskorrekturen gibt es nur für die neueste Version.
- **Monatlich:** Basis-Images neu ziehen (`docker compose pull && docker compose up -d`, bei eigenem Bau `--build --pull always`) und den Host aktualisieren.

## Zustände zum Testen (Debug-Werkzeug)

Mit `DEBUG_TOOLS=true` in `.env` (danach `docker compose up -d`) lassen sich Haustier und Streak eines Paares setzen und die stündlichen Arbeiten sofort auslösen: `docker compose exec backend debug help`. Beschreibung in [`backend/README.md`](../../backend/README.md#debug-werkzeug-zustände-zum-testen). Achtung: `debug streak` schreibt die Streak-Tage des Paares neu.
