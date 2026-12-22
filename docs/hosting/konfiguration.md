# Konfiguration

[Doku-Übersicht](../README.md) · [Server aufsetzen](installation.md) · [Betrieb](betrieb.md) · [Hilfe](hilfe.md)

Alle Einstellungen stehen in der `.env` neben der `docker-compose.yml`, eine je Zeile (`NAME=Wert`). Was dort nicht steht, hat seinen Standardwert; Erklärungen zu jeder Einstellung: [`.env.example`](../../backend/.env.example). Nach einer Änderung: `docker compose up -d`. Die `docker-compose.yml` lässt du unverändert; eigene Anpassungen gehören in eine `docker-compose.override.yml`.

## Pflicht

| Variable | Wert |
|---|---|
| `JWT_SECRET` | Signiert die Anmeldungen. Langer Zufallsstring: `openssl rand -hex 32`. Beispielwerte lehnt der Server ab. |
| `SECRETS_KEY` | Verschlüsselt Fotos und gespeicherte Geheimnisse, ebenso erzeugen. **Nie ändern**, solange Fotos liegen ([Schlüssel](#schlüssel)). Technisch geht es auch ohne, dann gilt `JWT_SECRET`. |
| `DB_PASSWORD` | Ein eigenes Datenbankpasswort (gilt für Backend und Postgres). Nach dem ersten Start nicht mehr ändern: Die Datenbank behält das Passwort, mit dem sie angelegt wurde. |

## Optional

| Variable | Wofür | Leer oder Standard |
|---|---|---|
| `TRUST_PROXY` | `true`, wenn ein Reverse-Proxy davor steht, `false` bei direktem Zugriff | `true` |
| `STREAK_ZONE` | Eure Zeitzone für die Tagesgrenze | `Europe/Berlin` |
| `BACKEND_TAG` | Welches fertige Image: `latest`, `beta` oder eine Nummer | `latest` |
| `BACKEND_PORT` | Port auf dem Host, auch mit Adresse (`127.0.0.1:8080`) | `8080` auf allen Adressen |
| `DB_NAME`, `DB_USER` | Name und Benutzer der Datenbank | `couples_app`, `couples` |
| `REGISTRATION_OPEN` | `false` schließt die Registrierung | offen |
| `SMTP_*` | [E-Mail](#e-mail-für-das-zurücksetzen-des-passworts) für „Passwort vergessen“ | der Code steht im Server-Log |
| `FCM_SERVICE_ACCOUNT_FILE` | [Google-Weg](#live-meldungen) für Meldungen | aus |
| `BONBON_BASE_URL`, `BONBON_SSO_SECRET` | [Gutscheine](#gutscheine-bonbon) | aus |
| `PHOTO_QUOTA_MB` | Platz für Fotos je Paar | `2048` |
| `IMMICH_ALLOW_HTTP`, `IMMICH_ALLOW_PRIVATE` | Immich im eigenen Netz erlauben (`1`) | nur öffentliche https-Adressen |
| `EVENT_RETENTION_DAYS` | Aufbewahrung des Ereignisprotokolls in Tagen | `400` |
| `APP_DIST_DIR` | Ort der APK für die Aktualisierung in der App | im Image enthalten |
| `DEBUG_TOOLS` | Debug-Werkzeug zum Testen; verändert Daten | aus (so lassen) |
| `PUSH_ALLOW_HTTP`, `PUSH_ALLOW_PRIVATE` | nur für lokale Tests | aus (so lassen) |

## Schlüssel

`JWT_SECRET` signiert die Anmeldungen, `SECRETS_KEY` verschlüsselt die Fotos. Mit eigenem `SECRETS_KEY` lässt sich `JWT_SECRET` jederzeit wechseln (alle melden sich danach neu an). `SECRETS_KEY` selbst darf sich nicht ändern, solange Fotos liegen: Sie wären unlesbar, deshalb startet das Backend dann nicht.

**Ältere Installation ohne `SECRETS_KEY`?** Dann sind die Fotos mit dem `JWT_SECRET` verschlüsselt. Trage als `SECRETS_KEY` genau den bisherigen Wert von `JWT_SECRET` ein, keinen neuen.

## E-Mail für das Zurücksetzen des Passworts

Ohne `SMTP_*` landet der Reset-Code samt Adresse im Server-Log (für einen Zwei-Personen-Betrieb in Ordnung: `docker compose logs backend`). Für echte E-Mails trägst du `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` und `SMTP_FROM` in die `.env` ein. Der Mailserver muss verschlüsseln (STARTTLS auf 587, TLS auf 465); bei Gmail braucht es ein App-Passwort. Details: [`backend/README.md`](../../backend/README.md#passwort-reset-per-e-mail-testen).

## Live-Meldungen

**UnifiedPush** geht ohne weitere Einrichtung: Jede Person wählt in der App ihre Verteil-App (z. B. ntfy) und deren Server. Der Server braucht nur ausgehenden HTTPS-Zugang.

**Google (FCM)** ist optional und nur nötig, wenn ihr den Google-Weg wollt. Die fertige APK aus den Releases gehört zum Firebase-Projekt des Entwicklers; mit eurem Server funktioniert der Google-Weg nur, wenn ihr die App mit eurem eigenen Firebase-Projekt baut ([Eine eigene App-Version bauen](../entwicklung/README.md#eine-eigene-app-version-bauen)). Sonst reicht UnifiedPush.

1. In der [Firebase-Konsole](https://console.firebase.google.com) ein Projekt anlegen und eine **Android-App** mit dem Paketnamen `de.nicgeon.couplesapp` hinzufügen. Die dabei erzeugte `google-services.json` kommt in die App (siehe [Eine eigene App-Version bauen](../entwicklung/README.md#eine-eigene-app-version-bauen)).
2. Im **selben Projekt**: Projekteinstellungen > Dienstkonten > **Neuen privaten Schlüssel generieren**. Die Datei ist ein Geheimnis (nie ins Git, nie in den Chat).
3. Auf dem Server:
   ```bash
   mkdir -p secrets && mv ~/fcm-schluessel.json secrets/fcm.json
   chmod 644 secrets/fcm.json        # der Container liest als anderer Benutzer; 600 bleibt unlesbar
   ```
   In der `.env`: `FCM_SERVICE_ACCOUNT_FILE=/run/secrets/fcm.json`, dann `docker compose up -d`.
4. Prüfen: Im Log steht beim Start **„FCM ist eingerichtet (Projekt …)“**, und `GET /push/status` (mit Anmeldung) liefert `"fcm": true`. Der Projektname im Log muss zu dem passen, aus dem die `google-services.json` der App stammt.

Fehlgeschlagene Zustellungen stehen im Log („Push nicht zugestellt“, „FCM: Zustellung abgelehnt“; nur Weg und Ergebnis, nie Inhalt). Geräte wählen den Google-Weg unter **Konto > Mitteilungen**.

## Gutscheine (BonBon)

Gutscheine liefert der getrennte Dienst BonBon. Er ist nicht Teil dieses Repositorys und bisher nicht öffentlich, die Funktion ist also nur dort da, wo jemand BonBon betreibt. Mit `BONBON_BASE_URL` (z. B. `https://gift.deine-domain.de`) und einem gemeinsamen Geheimnis `BONBON_SSO_SECRET` (`openssl rand -base64 48`, nicht dasselbe wie `JWT_SECRET`; derselbe Wert steht in BonBon als `SSO_SHARED_SECRET`) stellt das Backend die Anmeldung für BonBon aus. Leer lassen = Funktion aus.
