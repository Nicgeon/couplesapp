# Wenn etwas nicht klappt (Server)

[Doku-Übersicht](../README.md) · für die App: [Hilfe](../nutzung/hilfe.md)

| Problem | Ursache und Abhilfe |
|---|---|
| Backend startet nicht, Log: „JWT_SECRET …“ | `JWT_SECRET` in `.env` fehlt oder ist noch ein Beispielwert. `openssl rand -hex 32`. |
| Backend startet nicht, Log spricht von Schlüssel und Fotos | `JWT_SECRET` oder `SECRETS_KEY` wurde geändert, obwohl Fotos liegen. Alten Wert in `SECRETS_KEY` eintragen. |
| App meldet „Keine Verbindung“ | `curl https://dein-server/ping` von außen. Zertifikat gültig? Proxy zeigt auf den richtigen Port? Nur `https://` geht. |
| Anmelden geht, aber nichts aktualisiert sich live | Der Proxy reicht WebSockets nicht durch (`Upgrade`/`Connection` setzen, großzügiger `proxy_read_timeout`). |
| Fotos hochladen schlägt fehl | Der Proxy begrenzt Uploads: Nginx `client_max_body_size 20m;`. Der Ordner `photos/` muss beschreibbar sein. |
| Zu viele Sperren (429) für alle | `TRUST_PROXY` stimmt nicht: Mit Proxy `true`, ohne `false`. Sonst zählt der Server nur die Adresse des Proxys. |
| `GET /push/status` zeigt `"fcm": false` | `FCM_SERVICE_ACCOUNT_FILE` leer, Pfad falsch (`/run/secrets/fcm.json` im Container) oder Datei nicht lesbar (`chmod 644`). Das Startlog nennt den Grund. |
| FCM an, aber Meldungen kommen nicht an | Projekt der `google-services.json` ≠ Projekt des Dienstkontos (Log: „FCM: Zustellung abgelehnt“); Weg am Gerät nicht gewählt (Konto > Mitteilungen); Mitteilungs-Erlaubnis oder Energiesparmodus am Gerät. |
| Passwort-Reset kommt nicht an | `SMTP_*` leer: der Code steht im Log. Sonst Port/Verschlüsselung prüfen (587 STARTTLS oder 465 TLS). |
| Nach dem Update nichts Neues | Mit fertigem Image: `docker compose pull && docker compose up -d`. Selbst gebaut: siehe [Selbst bauen](installation.md#selbst-bauen-statt-das-fertige-image-nehmen). Ein `restart` startet nur das alte Image. |
