<p align="center"><img src="branding/store-icon-512.png" width="120" alt="CouplesApp"></p>

# CouplesApp

Eine kleine, ruhige Android-App für zwei: Ihr teilt eure Stimmung, beantwortet die Frage des Tages, spielt Quizze und Minispiele, pflegt ein Haustier und eine Pflanze, sammelt Erinnerungen und zählt die Tage bis zum nächsten gemeinsamen Termin. Die Startseite ist ein gezeichnetes Wohnzimmer mit einer Küche nebenan; jedes Möbelstück ist eine Funktion. Den Server betreibt ihr selbst.

**Website:** <https://nicgeon.github.io/couplesapp/> · **Dokumentation:** <https://nicgeon.github.io/couplesapp/docs/>

<p align="center">
  <img src="docs/images/wohnzimmer.png" width="200" alt="Startseite als Wohnzimmer im hellen Thema: Lampen für die Stimmung, Bilderrahmen, Kalender, Regal, Sessel mit Katze und Sparschwein">
  <img src="docs/images/kueche-dunkel.png" width="200" alt="Die Küche im dunklen Thema: Kühlschrank mit der Frage des Tages, Pinnwand, Dankbarkeitsglas, Ideenglas und Küchentisch mit Spielbrett">
  <img src="docs/images/ihr-zwei.png" width="200" alt="Der Bereich „Ihr zwei“: Frage des Tages, Streak, Haustier, Dankbarkeitsglas, gute Nachrichten, Zusammen offline und mehr">
  <img src="docs/images/minispiele-dunkel.png" width="200" alt="Minispiele im dunklen Thema: laufende Partien, Einladungen und neue Spiele als farbige Karten">
</p>

> **Gevibecodet:** Diese App ist mit KI entstanden. Ideen, Entscheidungen und das Ausprobieren kommen von einem Menschen, der Code stammt größtenteils von [Claude Code](https://claude.com/claude-code). Automatische Tests prüfen App und Server vor jedem Release, eine unabhängige Prüfung durch Fachleute gab es nicht. Es ist ein Hobbyprojekt ohne Garantie: Schau dir den Code an, bevor du ihm Wichtiges anvertraust, und melde gern, was dir auffällt.

## Überblick

- **Gemeinsam im Alltag:** 48 Gefühle, Frage des Tages, Berührungen, ein oder mehrere Haustiere, Pflanze, acht Minispiele, Quizze
- **Für lange:** Erinnerungen und Zeitleiste, Wochenrückblick und Wochengespräch, Träume, Abenteuer-Karten, Dankbarkeitsglas, Hilfe nach einem Streit
- **Angenehm:** Deutsch und Englisch, hell und dunkel, acht Widgets, „Bewegung reduzieren“, Bedienung mit Bildschirmleser
- **Eure Daten:** eigener Server, keine Werbung, keine Analyse-Dienste, Export und Löschen jederzeit. Meldungen laufen über UnifiedPush oder Google (FCM) und enthalten nie freie Texte; beim Google-Weg sieht Google den Namen des anderen und das Gefühl.

Alle Funktionen im Einzelnen: [Funktionen](docs/nutzung/funktionen.md). Was dahinter steckt: [Was Beziehungen auf Dauer trägt](docs/FORSCHUNG.md).

## Tutorial für Nutzende

Ihr braucht zwei Android-Geräte (ab Android 8) und die Adresse eines Servers.

1. Die neueste stabile APK aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) laden und installieren.
2. Beim ersten Start die Adresse eures Servers eintragen und ein Konto anlegen.
3. Einander mit einem Einladungscode verknüpfen.

Schritt für Schritt: [App installieren und einrichten](docs/nutzung/installation.md) · [Daten und Updates](docs/nutzung/daten-und-updates.md) · [Hilfe](docs/nutzung/hilfe.md)

## Tutorial für Hostende

Ihr braucht einen kleinen Linux-Server mit Docker, eine Domain und einen Reverse-Proxy für HTTPS.

```bash
mkdir couplesapp && cd couplesapp
curl -fsSL https://raw.githubusercontent.com/Nicgeon/couplesapp/main/backend/docker-compose.example.yml -o docker-compose.yml
[ -e .env ] || (umask 077; for k in JWT_SECRET SECRETS_KEY DB_PASSWORD; do echo "$k=$(openssl rand -hex 32)"; done > .env)
docker compose up -d
```

Mehr braucht es nicht: kein Klonen, kein Bauen. Die dritte Zeile legt eine `.env` mit drei zufälligen Geheimnissen an, alles andere hat Standardwerte.

Schritt für Schritt: [Server aufsetzen](docs/hosting/installation.md) · [Konfiguration](docs/hosting/konfiguration.md) · [Aktualisieren und sichern](docs/hosting/betrieb.md) · [Hilfe](docs/hosting/hilfe.md)

## Mehr

| | |
|---|---|
| **Doku** | [Übersicht aller Anleitungen](docs/README.md), [Versionen und Vorversionen](docs/versionen.md) |
| **Entwickeln** | [Aufbau, Bauen, eigene App-Version](docs/entwicklung/README.md), [Referenz des Servers](backend/README.md), [Roadmap](ROADMAP.md) |
| **Technik** | `android/`: Kotlin, Jetpack Compose · `backend/`: Kotlin, Ktor, Postgres, Docker |
| **Datenschutz** | [Deutsch](docs/privacy.de.md), [English](docs/privacy.en.md) |
| **Sicherheit** | Lücken bitte vertraulich melden: [`SECURITY.md`](SECURITY.md) |
| **Lizenz** | [MIT](LICENSE); Schriften und Bibliotheken: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) |

Gutscheine laufen über den getrennten Dienst BonBon. Er ist nicht öffentlich; ohne ihn fehlt nur diese eine Funktion.

## In English

CouplesApp is a calm Android app for two people: share your mood, answer a question of the day, play quizzes and small games, care for a pet and a plant together, collect memories and count down to shared dates. The home screen is a drawn living room and kitchen where every piece of furniture is a feature. The app is available in German and English; you host the server yourself (Kotlin/Ktor, Postgres, Docker Compose).

**Vibe-coded:** most of the code was written by an AI ([Claude Code](https://claude.com/claude-code)), directed and tried out by a human. Automated tests run before every release, but nobody has audited it independently. It is a hobby project without warranty.

The documentation is in German; the privacy policy is also available [in English](docs/privacy.en.md).
