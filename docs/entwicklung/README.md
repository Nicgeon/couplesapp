# Entwicklung

[Doku-Übersicht](../README.md)

## Aufbau des Repositorys

| Ordner | Inhalt |
|---|---|
| [`android/`](../../android) | die App: Kotlin, Jetpack Compose, Room, WorkManager, Glance (Widgets); Tests unter `app/src/test`, Render-Prüfstand unter `app/src/render` |
| [`backend/`](../../backend) | der Server: Ktor, Exposed, Postgres; Docker-Vorlagen, Sicherungsskript, Tests und e2e-Skripte (`backend/e2e/`) |
| [`docs/`](../../docs) | Anleitungen (Nutzung, Hosting, Entwicklung), Navigation, Forschung, Datenschutz und die Bilder |
| [`branding/`](../../branding) | App-Symbol als SVG und für Stores |
| [`licenses/`](../../licenses) | Lizenztexte der mitgelieferten Schriften |
| [`scripts/`](../../scripts) | Einrichtung des Release-Schlüssels |
| [`.github/`](../../.github) | Prüfung (`ci.yml`), Veröffentlichung (`release.yml`), Dependabot |

- [`backend/README.md`](../../backend/README.md): Referenz des Servers (Endpunkte, Sicherheit, Push, alle Funktionen)
- [Veröffentlichen](veroeffentlichen.md): Schlüssel einrichten, Release mit einem Klick
- [Navigation](../NAVIGATION.md): wie die App aufgebaut ist und warum
- [`ROADMAP.md`](../../ROADMAP.md): Stand, Leitlinien und Plan
- [`CLAUDE.md`](../../CLAUDE.md): Architektur und Arbeitsweise. Die Datei steuert die KI, die den Code schreibt, und ist zugleich die beste Einführung für Menschen.

## Bauen

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug     # JDK 25 für den Gradle-Daemon, siehe CLAUDE.md
cd backend && gradle test && gradle shadowJar -x test                  # Gradle 9.x, JDK 17+
```

Die Firebase-Konfiguration (`android/app/google-services.json`) liegt nicht im Repo; ohne sie baut die App ohne den Google-Weg. Für einen Build mit Google-Weg die Datei aus der Firebase-Konsole nach `android/app/` legen.

## Prüfung (CI)

`.github/workflows/ci.yml` prüft App-Tests, Debug- und Release-Build mit R8, Lint, Backend-Tests und die e2e-Skripte gegen Postgres. Sie läuft bei jedem Push auf `main` und jedem Pull-Request (reine Doku-Änderungen ausgenommen) und als erster Schritt eines Releases. Die Befehle für die lokale Prüfung stehen in `CLAUDE.md`.

## Website

Die öffentliche Website (Landingpage und diese Doku) entsteht aus den Markdown-Dateien: `website/build.py` rendert sie im Dämmerlicht-Stil nach `_site/`, der Workflow `.github/workflows/pages.yml` veröffentlicht sie bei jedem Push auf GitHub Pages. Eine Änderung an einer `.md`-Datei erscheint so von selbst auf der Website. Lokal ansehen: `pip install markdown && python3 website/build.py`, dann `_site/` mit einem Webserver öffnen (z. B. `python3 -m http.server -d _site`).

## Eine eigene App-Version bauen

Die fertige App verbindet sich mit jedem Server (sie fragt beim ersten Start nach der Adresse). Einen eigenen Build brauchst du nur, wenn ihr den **Google-Weg (FCM) mit eurem eigenen Firebase-Projekt** wollt: Die `google-services.json` gehört in die App, und der Dienstkonto-Schlüssel des Servers muss zum **selben Projekt** gehören ([Konfiguration](../hosting/konfiguration.md#live-meldungen)).

Wie das geht, steht unter [Veröffentlichen](veroeffentlichen.md): einmalig einen Release-Schlüssel erzeugen (`scripts/setup-release.sh`), die `google-services.json` als Secret `GOOGLE_SERVICES_JSON_BASE64` ablegen (`base64 -w0 google-services.json`, unter Windows PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("google-services.json")) | Set-Clipboard`), dann in deinem Fork auf GitHub **Actions > Release > Run workflow**. **Den Schlüssel gut sichern**: Geht er verloren, lässt sich die App nicht mehr aktualisieren.
