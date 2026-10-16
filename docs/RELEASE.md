# App veröffentlichen (GitHub-Releases)

Die App erscheint als signierte APK in den GitHub-Releases. Eine Veröffentlichung ist ein Tag: `git tag v1.0.0 && git push origin v1.0.0` baut die CI die APK, signiert sie und legt das Release samt Prüfsumme und `mapping.txt` an (`.github/workflows/release.yml`).

## Einmalig einrichten

### 1. Release-Schlüssel erzeugen

Der Schlüssel ist die Identität der App: **Geht er verloren, lässt sich die App nicht mehr aktualisieren** (Nutzer müssten neu installieren und verlören ihre Anmeldung). Deshalb zweimal sichern, getrennt vom Repo (Passwortmanager und eine Offline-Kopie). Niemals ins Git.

```bash
keytool -genkeypair -v -keystore couplesapp-release.jks -alias couplesapp \
  -keyalg RSA -keysize 4096 -validity 10950
```

Name und Organisation dürfen leer oder ein Pseudonym sein (sie stehen im Zertifikat jeder APK). Den SHA-256-Fingerabdruck notieren (`keytool -list -v -keystore couplesapp-release.jks`): Er hilft Nutzern beim Prüfen und gehört in die Einschränkung des Firebase-Schlüssels (siehe unten).

### 2. Secrets im GitHub-Repo eintragen

Repository > Settings > Secrets and variables > Actions:

| Secret | Inhalt |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 couplesapp-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Passwort des Schlüsselspeichers |
| `ANDROID_KEY_ALIAS` | `couplesapp` |
| `ANDROID_KEY_PASSWORD` | Passwort des Schlüssels |
| `GOOGLE_SERVICES_JSON_BASE64` | _optional:_ `base64 -w0 google-services.json` aus der Firebase-Konsole; ohne sie fehlt der Google-Weg (FCM), UnifiedPush geht weiter |

### 3. Firebase-Schlüssel einschränken (nur mit Google-Weg)

Google-Cloud-Konsole > APIs & Dienste > Anmeldedaten: Den Android-API-Schlüssel auf das Paket `de.nicgeon.couplesapp` und den SHA-1-Fingerabdruck des **Release**-Zertifikats beschränken (zusätzlich zum Debug-Zertifikat, solange du Debug-Builds mit FCM testest).

## Eine Version veröffentlichen

1. Auf `main` muss die CI grün sein (Actions > CI).
2. `ROADMAP.md` und die Änderungen prüfen, was neu ist. Das Release bekommt automatisch Notizen aus den Commits.
3. Tag setzen und pushen:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   Versionsname und -code kommen aus dem Tag (`1.2.3` wird Code `10203`, er steigt mit jeder Version). Ohne Tag (lokaler Build) gilt der Standard in `android/app/build.gradle.kts`.
4. Nach etwa zehn Minuten steht unter Releases: `CouplesApp-1.0.0.apk`, `CouplesApp-1.0.0.apk.sha256` und `mapping-1.0.0.txt` (übersetzt R8-Absturzberichte zurück; aufbewahren).
5. Die APK auf einem Gerät installieren und prüfen (Anmelden, Stimmung, Meldung, Widget). Fehlerhafte Version: Release löschen, Tag löschen (`git push --delete origin v1.0.0`), korrigieren, mit **neuer** Versionsnummer wiederholen.

### Lokal bauen und signieren

`android/app/keystore.properties` (steht in `.gitignore`):

```properties
storeFile=/pfad/zu/couplesapp-release.jks
storePassword=…
keyAlias=couplesapp
keyPassword=…
```

Dann `./gradlew :app:assembleRelease [-PversionName=1.0.0]` und `android/app/build/outputs/apk/release/app-release.apk`. Ohne Schlüssel entsteht `app-release-unsigned.apk` (lässt sich nicht installieren).
`./gradlew :app:assembleReleaseTest` baut dieselbe R8-Version mit dem Debug-Schlüssel: Sie lässt sich über eine Debug-Installation spielen und zeigt, ob R8 etwas Nötiges entfernt hat.

## Updates für Nutzer

- Die App hat keine eigene Update-Funktion. Nutzer laden die neue APK aus den Releases (oder nutzen eine App wie Obtainium, die das Repo beobachtet) und installieren sie über die alte; das geht nur mit dem **gleichen Schlüssel**.
- **Reihenfolge bei Änderungen am Server:** erst den Server aktualisieren (siehe `docs/SERVER.md`), dann die App veröffentlichen. Das Schema wächst nur additiv, ältere Apps laufen am neuen Server weiter; eine neue App an einem alten Server kann neue Funktionen nicht nutzen.
- Auf dem Gerät einmalig nötig: „Aus unbekannten Quellen installieren“ für den Browser oder die Dateien-App erlauben.

## Vor dem ersten Release

- [ ] `docs/privacy.de.md` und `privacy.en.md`: Platzhalter in eckigen Klammern ausfüllen und lesen (Verantwortliche Person, Kontakt, Log-Dauer des Reverse-Proxys).
- [ ] Einen Lizenztext für den Quellcode wählen (`LICENSE`); ohne Lizenz gilt „alle Rechte vorbehalten“, auch im öffentlichen Repo.
- [ ] Schlüssel erzeugt und gesichert, Secrets eingetragen.
- [ ] CI auf `main` grün (Android: Tests, Release-Build mit R8, Lint; Backend: Tests und e2e).
- [ ] Release-Test-APK (`assembleReleaseTest`) auf dem Gerät: Start, Anmelden, Wohnzimmer und Küche, Stimmung, Meldung mit geschlossener App, Widgets, Export.
- [ ] Der vorgegebene Server (`DEFAULT_SERVER_URL`) läuft mit dem neuesten Stand und mit SMTP.

## Später bedenken

- Zweite Variante ohne Firebase-Bibliotheken (Product Flavor `foss`) für F-Droid, sobald dieser Weg gewünscht ist.
- Google Play: Entwicklerkonto, Store-Eintrag (Texte und Bilder aus `branding/`, Screenshots aus dem Render-Prüfstand), Datenschutzerklärung als Webseite, Formular „Datensicherheit“.
- Lizenzliste der Bibliotheken in der Über-Seite (Apache-2.0-Hinweise).
