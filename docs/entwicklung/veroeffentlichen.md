# App veröffentlichen

Die App erscheint als signierte APK in den GitHub-Releases. Du brauchst dafür **einmal** einen Release-Schlüssel (Schritt 1) und danach nur noch einen Klick auf GitHub (Schritt 2).

## Einmalig: Schlüssel einrichten

Der Schlüssel ist die Identität der App. **Geht er verloren, lässt sich die App nicht mehr aktualisieren** (alle müssten neu installieren und verlören ihre Anmeldung). Er gehört deshalb in den Passwortmanager plus eine Offline-Kopie, und niemals ins Git.

### Weg A: Skript (empfohlen, 2 Minuten)

Auf einem Rechner mit Android Studio und installierter [GitHub-CLI](https://cli.github.com) (`gh`):

```bash
gh auth login                      # einmalig anmelden, Repository-Rechte erlauben
git clone https://github.com/Nicgeon/couplesapp && cd couplesapp
./scripts/setup-release.sh
```

Das Skript erzeugt den Schlüssel in `~/couplesapp-release/`, trägt die vier GitHub-Secrets selbst ein und zeigt, was zu sichern ist. **Sichere danach den Ordner `~/couplesapp-release`.**

`keytool` nicht gefunden? Es liegt in Android Studio: Auf Windows in Git Bash `export PATH="/c/Program Files/Android/Android Studio/jbr/bin:$PATH"`, auf macOS `export PATH="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin:$PATH"`, auf Linux `<Android-Studio-Ordner>/jbr/bin`.
Ohne `gh` druckt das Skript die Werte und legt `keystore.base64` an; die vier Secrets trägst du dann auf GitHub von Hand ein (Weg B, Schritt 3).

### Weg B: nur mit Android Studio und dem Browser

1. Android Studio > **Build > Generate Signed App Bundle / APK…** > APK > **Create new…**: Datei `couplesapp-release.jks`, ein Passwort (für Speicher und Schlüssel dasselbe), Alias `couplesapp`, Gültigkeit 30 Jahre, Name beliebig. Dann den Dialog schließen (gebaut wird später auf GitHub).
2. Die Datei in Text umwandeln: Windows PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("couplesapp-release.jks")) | Set-Clipboard`, macOS/Linux `base64 -w0 couplesapp-release.jks`.
3. GitHub > Repository > **Settings > Secrets and variables > Actions > New repository secret**, viermal:

| Name | Inhalt |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | der Text aus Schritt 2 |
| `ANDROID_KEYSTORE_PASSWORD` | dein Passwort |
| `ANDROID_KEY_ALIAS` | `couplesapp` |
| `ANDROID_KEY_PASSWORD` | dein Passwort (dasselbe) |

### Optional: Google-Weg (FCM) in der Release-App

Ohne weiteres Zutun baut die Release-App **ohne** den Google-Weg (nur UnifiedPush). Mit FCM: die Datei `google-services.json` aus der Firebase-Konsole als Text in ein fünftes Secret `GOOGLE_SERVICES_JSON_BASE64` legen (`base64 -w0 google-services.json`) und in der Google-Cloud-Konsole (APIs & Dienste > Anmeldedaten) den Android-API-Schlüssel auf das Paket `de.nicgeon.couplesapp` und den SHA-1-Fingerabdruck des Release-Zertifikats beschränken (steht in `zugangsdaten.txt`).

## Stabile Versionen und Vorversionen

Ab v1.0.0 gilt [Semantic Versioning](https://semver.org/lang/de/):

| Art | Version | Bedeutung | Image-Tag |
|---|---|---|---|
| **Volles Release** | `1.2.0`, `1.2.1` … | stabile Version für die Öffentlichkeit; gilt auf GitHub als „Latest“. Patch (letzte Stelle) für Fehlerbehebungen, Minor (Mitte) für Neues, Major (vorn) für große Brüche | `latest` und die Nummer |
| **Pre-Release** | `1.3.0-beta.1`, `1.3.0-beta.2` … | Vorversion zum Testen und für die Entwicklung, vor der stabilen Version derselben Nummer | `beta` und die Nummer |

Die Art ergibt sich allein aus dem Anhang `-beta.N`. Der Normalfall während der Entwicklung ist die Vorversion; ein volles Release entsteht, wenn ein Stand als stabil gelten soll. Minor und Patch bleiben unter 100, die Beta-Nummer unter 99, weil der Versionscode der App daraus entsteht (`1.3.0-beta.2` → 1030002, `1.3.0` → 1030099; er muss mit jeder Version steigen). Bis v0.5.11 zählte nur die letzte Stelle. Die Release-Notizen schreibt der Workflow aus den Commit-Titeln: ein volles Release fasst alles seit der letzten stabilen Version zusammen, ein Pre-Release alles seit dem letzten Release. Liegt `docs/releases/v<Version>.md`, steht ihr Text als Einleitung darüber.

## Eine Version veröffentlichen

1. Auf GitHub: **Actions > Release > Run workflow**, Version eintragen (z. B. `1.1.0-beta.1` für eine Vorversion oder `1.1.0` für eine stabile), starten. Ein gepushter Tag `v1.1.0-beta.1` oder `v1.1.0` geht genauso.
2. Danach baut der Job `docker` das Backend-Image für amd64 und arm64 und legt es unter **Packages** ab: `ghcr.io/nicgeon/couplesapp-backend:<version>`, dazu `:latest` bei einem Release und `:beta` bei einem Pre-Release (Server-Seite: `docs/SERVER.md`). Das Image ist privat wie das Repo.
3. Nach etwa zehn Minuten steht unter **Releases**: `CouplesApp-1.0.0.apk` und die Prüfsumme `….apk.sha256`. Die `mapping.txt` von R8 (übersetzt Absturzberichte zurück) wird bewusst **nicht** veröffentlicht; wer Absturzberichte lesen will, baut dieselbe Version lokal (`./gradlew :app:assembleRelease -PversionName=1.0.0`) und nimmt `app/build/outputs/mapping/release/mapping.txt`.
4. Die APK auf dem Gerät installieren und kurz prüfen (Anmelden, Stimmung, Meldung, Widget).

Die Versionsnummer muss bei jeder Veröffentlichung **steigen** (1.0.0, 1.0.1, 1.1.0 …), sonst lässt sich die App nicht über die alte installieren. War eine Version fehlerhaft: das Release und den Tag `v1.0.0` auf GitHub löschen, den Fehler beheben und mit einer **neuen** Nummer wiederholen. (Alternativ löst auch ein gepushter Tag `v1.0.0` den Ablauf aus.)

## Vorher einmal erledigen

- [x] Schlüssel eingerichtet (die Releases sind signiert); die Sicherung des Schlüssels liegt beim Nutzer.
- [x] `docs/privacy.de.md` und `privacy.en.md` (Stand 16.12.2026): Verantwortliche Person, Kontakt und Log-Dauer (7 Tage) stehen drin, die Anschrift ist bewusst nicht angegeben; alle Funktionen bis Punkt 29 sind beschrieben. Das Repo ist privat; die Über-Seite verlinkt die Texte nicht mehr.
- [x] Lizenz: MIT (`LICENSE`), Drittanbieter-Hinweise in `THIRD_PARTY_NOTICES.md`, Meldeweg für Sicherheitslücken in `SECURITY.md`.
- [ ] Der Server läuft mit dem neuesten Stand (`docs/SERVER.md`); für volle Releases `BACKEND_TAG=latest` in der `.env` (mit `beta` bleibt er auf dem letzten Pre-Release).
- [ ] Probelauf: die Release-Test-APK (`./gradlew :app:assembleReleaseTest`, mit Debug-Schlüssel signiert, installiert sich über die Debug-App) auf dem Gerät: Start, Anmelden, Wohnzimmer und Küche, Stimmung, Meldung bei geschlossener App, Widgets, Export.
- [x] Die CI (`ci.yml`) ist grün: App-Tests, Release-Build mit R8, Lint, Backend-Tests und e2e. Sie läuft nicht mehr bei jedem Push, sondern automatisch als erster Schritt des Release-Workflows (schlägt sie fehl, entsteht kein Release) und von Hand unter Actions > CI > „Run workflow“; wer vorab wissen will, ob sie grün wird, startet sie dort selbst oder prüft lokal (`CLAUDE.md`, Abschnitt Befehle).

## Vor v1.0.0 und dem Öffentlichmachen

Plan des Nutzers vom 16.12.2026: Die erste stabile Version für die Öffentlichkeit heißt **v1.0.0**, und mit ihr wird der Code öffentlich. Stand der Vorbereitung:

**Zu entscheiden**

- [x] **Versionen nach 1.0.0:** Semantic Versioning mit `-beta.N` für Vorversionen (Entscheidung vom 16.12.2026), umgesetzt in Workflow, Versionscode und der Aktualisierung in der App.
- [x] **Standard-Server der App:** Die App fragt beim ersten Start nach dem Server (Entscheidung vom 16.12.2026; Entwurf „Server beim ersten Start“ wartet auf Freigabe). Auf dem eigenen Server trotzdem `REGISTRATION_OPEN=false`, sobald alle Konten stehen.
- [x] **Google-Weg (FCM) in der öffentlichen APK:** bleibt drin und ist im README erklärt (funktioniert nur mit dem Server des Entwicklers; sonst UnifiedPush oder eigener Build).
- [x] **BonBon (Gutscheine):** im README als optional beschrieben, nicht veröffentlicht.
- [x] **Ktor 3:** vor v1.0.0 (Entscheidung vom 16.12.2026), umgesetzt: App und Backend auf Ktor 3.6, Backend auf Kotlin 2.2 und Gradle 9.9.

**Im Code (Claude)**

- [x] Eine selbst gebaute App heißt jetzt `0.0.0-dev` und bekommt nie ein Update angeboten.
- [x] Versionsregel in `CLAUDE.md`, README und hier nachgezogen.
- [x] Einleitung der Release-Notizen für v1.0.0 (`docs/releases/v1.0.0.md`; im neuen Repository findet der Workflow keine frühere Version).
- [x] Datenschutzerklärung: gilt für den Server des Entwicklers; ein Absatz für alle, die selbst hosten.
- [x] CI bei Push und Pull-Request, aber nur in einem öffentlichen Repository (im privaten überspringt sie die Jobs).
- [x] App fragt beim ersten Start nach dem Server (Entwurf freigegeben am 17.12.2026); bestehende Installationen behalten ihren bisherigen Server.
- [x] Dependabot-Vorschläge durchgesehen (16.12.2026), kleine Updates gebündelt.

**Auf GitHub (Nutzer, diese Sitzung darf dort keine Einstellungen ändern)**

- [ ] **Neues Repository statt Umschalten:** Die alte Historie hängt an Dependabot-Zweigen und Pull-Request-Refs dieses Repositorys. Deshalb: dieses Repository umbenennen (z. B. `couplesapp-privat`) oder archivieren, ein neues öffentliches `couplesapp` anlegen und nur `main` hineinschieben (`git push <neu> main`). So bleiben alle Links im README gültig. Die Historie von `main` ist geprüft: 65 Commits seit dem 28.10.2026, alle mit `Claude <noreply@anthropic.com>`, keine Schlüssel oder privaten Adressen.
- [ ] Secrets im neuen Repository: die vier `ANDROID_*` (derselbe Schlüssel, sonst lassen sich bestehende Installationen nicht aktualisieren) und `GOOGLE_SERVICES_JSON_BASE64`.
- [ ] Paket `couplesapp-backend` (GitHub Container Registry): dem neuen Repository Schreibzugriff geben (Package settings > Manage Actions access) und es öffentlich stellen, damit andere das Image ziehen können.
- [ ] Einstellungen: privates Melden von Sicherheitslücken (für `SECURITY.md`), Dependabot-Hinweise und -Sicherheitsupdates, Secret Scanning mit Push-Schutz; Beschreibung und Themen; Wiki und Projects aus.

**Auf dem Server und dem Gerät (Nutzer)**

- [ ] `BACKEND_TAG=latest`, `SECRETS_KEY` fest gesetzt, verschlüsseltes Backup per cron, Firebase-API-Schlüssel auf Paket und SHA-1 beschränkt.
- [ ] Probelauf der Release-APK auf dem Gerät (siehe oben).

## Für Nutzer

- Die neueste APK aus den Releases laden und installieren (einmalig „Aus unbekannten Quellen installieren“ für den Browser oder die Dateien-App erlauben). Die Prüfsumme steht daneben.
- Updates: ab Version 0.5.1 bietet die App sie selbst an. Das Release legt die APK ins Server-Image; nach `docker compose pull && docker compose up -d` erscheint in der App die Karte „Version … ist da“ (auch unter Konto > Über), ein Tipp lädt sie vom eigenen Server, prüft die Prüfsumme und öffnet den Installer von Android (einmalig „Unbekannte Apps installieren“ für CouplesApp erlauben). Von Hand geht es weiter wie bisher: neue APK über die alte installieren (nur mit dem gleichen Schlüssel möglich).
- **Reihenfolge bei Änderungen am Server:** erst den Server aktualisieren (`docs/SERVER.md`), dann die App veröffentlichen. Das Schema wächst nur additiv, ältere Apps laufen am neuen Server weiter.

## Lokal bauen (nur wenn nötig)

`android/app/keystore.properties` (steht in `.gitignore`):

```properties
storeFile=/pfad/zu/couplesapp-release.jks
storePassword=…
keyAlias=couplesapp
keyPassword=…
```

Dann `cd android && ./gradlew :app:assembleRelease [-PversionName=1.0.0]` und `app/build/outputs/apk/release/app-release.apk`. Ohne Schlüssel entsteht `app-release-unsigned.apk` (lässt sich nicht installieren).

## Später bedenken

- Zweite Variante ohne Firebase-Bibliotheken (Product Flavor `foss`) für F-Droid.
- Google Play: Entwicklerkonto, Store-Eintrag (Texte und Bilder aus `branding/`), Datenschutzerklärung als Webseite, Formular „Datensicherheit“.
- Lizenzliste der Bibliotheken in der Über-Seite (bisher nur die Schriften; Bibliotheken stehen in `THIRD_PARTY_NOTICES.md`).
