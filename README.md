<p align="center"><img src="branding/store-icon-512.png" width="120" alt="CouplesApp"></p>

# CouplesApp

Eine kleine, ruhige App für zwei: Ihr teilt eure Stimmung, beantwortet die Frage des Tages, spielt Quizze, pflegt ein Haustier und eine Pflanze, sammelt Erinnerungen und zählt die Tage bis zum nächsten gemeinsamen Termin. Die Startseite ist ein Wohnzimmer („Dämmerlicht“) mit einer Küche nebenan; jedes Möbelstück ist eine Funktion. Deutsch und Englisch, helles und dunkles Thema, Widgets für den Startbildschirm.

- **`android/`**: die App (Kotlin, Jetpack Compose, ab Android 8)
- **`backend/`**: der Server (Ktor, Postgres), den ihr selbst betreibt (Docker Compose)
- Gutscheine kommen vom getrennten Dienst BonBon (`Nicgeon/bonbon`), die App spricht ihn direkt an

Keine Werbung, keine Analyse- oder Absturzberichts-Dienste. Live-Meldungen laufen wahlweise über UnifiedPush (z. B. ntfy) oder Google (FCM), die Meldungen enthalten den Namen deines Partners (beim Google-Weg sieht Google ihn), aber nie freie Texte. Daten lassen sich jederzeit exportieren und löschen.

## Installieren

1. Die neueste `CouplesApp-<Version>.apk` aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) laden und installieren (einmalig „Aus unbekannten Quellen installieren“ erlauben). Die Prüfsumme steht in der `.sha256`-Datei daneben.
2. In der App unter „Verbindung“ den Server wählen (Standard: der des Entwicklers) oder euren eigenen eintragen.
3. Konto anlegen: ein kurzer Rundgang richtet Sprache, Mitteilungen, Darstellung und Widgets ein, dann verknüpft ihr euch (Code oder Link) und wählt euer Haustier. Jeder Schritt lässt sich überspringen, der Rundgang startet später unter Konto > Über erneut.

Eigenen Server aufsetzen: [`backend/README.md`](backend/README.md), Updates: [`docs/SERVER.md`](docs/SERVER.md).

## Weiterlesen

- [`ROADMAP.md`](ROADMAP.md): Stand, Reihenfolge und Leitlinien
- [`docs/RELEASE.md`](docs/RELEASE.md): Veröffentlichen in zwei Schritten (Schlüssel einmal einrichten, dann ein Klick)
- [`docs/SERVER.md`](docs/SERVER.md): Server aktualisieren und betreiben
- Datenschutz: [`docs/privacy.de.md`](docs/privacy.de.md), [`docs/privacy.en.md`](docs/privacy.en.md)
- [`CLAUDE.md`](CLAUDE.md): Architektur und Arbeitsweise (auch für Mitwirkende nützlich)

## Bauen

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug     # JDK 25 für den Gradle-Daemon, siehe CLAUDE.md
cd backend && gradle test && gradle shadowJar -x test                  # Gradle 8.x, JDK 17+
```

Die Firebase-Konfiguration (`android/app/google-services.json`) liegt nicht im Repo; ohne sie baut die App ohne den Google-Weg.

Bei jedem Push prüft die CI (`.github/workflows/ci.yml`): App-Tests, Debug- und Release-Build mit R8, Lint, Backend-Tests und die e2e-Skripte gegen Postgres.
