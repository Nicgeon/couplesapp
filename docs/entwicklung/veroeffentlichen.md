# App veröffentlichen

[Doku-Übersicht](../README.md) · [Entwicklung](README.md)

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
2. Danach baut der Job `docker` das Backend-Image für amd64 und arm64 und legt es unter **Packages** ab: `ghcr.io/nicgeon/couplesapp-backend:<version>`, dazu die Kanäle: `:latest` zeigt immer auf die höchste stabile Version, `:beta` auf die höchste Version überhaupt (`scripts/release_plan.py`; so bleibt der Beta-Kanal nie hinter dem stabilen zurück, und ein Hotfix der stabilen Version wirft ihn nicht zurück; Server-Seite: [Betrieb](../hosting/betrieb.md)). Das Image ist öffentlich.
3. Nach etwa zehn Minuten steht unter **Releases**: `CouplesApp-1.0.0.apk` und die Prüfsumme `….apk.sha256`. Die `mapping.txt` von R8 (übersetzt Absturzberichte zurück) wird bewusst **nicht** veröffentlicht; wer Absturzberichte lesen will, baut dieselbe Version lokal (`./gradlew :app:assembleRelease -PversionName=1.0.0`) und nimmt `app/build/outputs/mapping/release/mapping.txt`.
4. Die APK auf dem Gerät installieren und kurz prüfen (Anmelden, Stimmung, Meldung, Widget).

## Hotfix der stabilen Version

Fehler, die auch die stabile Version betreffen, kommen sofort auf beide Kanäle; Neues und größere Änderungen gehen nur in die Vorversion. Ein Hotfix heißt wie jede Fehlerbehebung nach Semantic Versioning: nach `1.0.0` kommt `1.0.1`, ohne eigenen Anhang (installierte Apps erkennen nur `X.Y.Z` und `X.Y.Z-beta.N` und böten eine Version mit anderem Anhang nicht an). Auf GitHub trägt das Release den Zusatz „(Hotfix)“.

Die stabile Version hat dafür einen eigenen Zweig `stable/X.Y` (zum Beispiel `stable/1.0`), der beim Tag `vX.Y.0` beginnt und nur Fehlerbehebungen bekommt.

1. Den Fehler auf `main` beheben, prüfen, pushen und als nächste Vorversion veröffentlichen (Run workflow auf `main`, z. B. `1.1.0-beta.9`).
2. Den Commit auf den Zweig übernehmen: `git switch stable/1.0`, `git cherry-pick -x <Commit>`. Nur Korrekturen, die ohne das Neue auf `main` auskommen.
3. Dort alles prüfen, pushen und warten, bis die CI des Zweigs grün ist.
4. **Actions > Release > Run workflow**, bei „Use workflow from“ den Zweig `stable/1.0` wählen, Version `1.0.1`. Das Release wird „Latest“, `:latest` rückt nach, `:beta` bleibt auf der neueren Vorversion.

Der Workflow läuft in der Fassung des gewählten Zweigs: Änderungen an `release.yml` oder `scripts/release_plan.py` gehören deshalb auch auf den stabilen Zweig. Erscheint die nächste stabile Version (`1.1.0`), beginnt mit dem ersten Hotfix ein neuer Zweig `stable/1.1`.

Die Versionsnummer muss bei jeder Veröffentlichung innerhalb ihres Kanals **steigen** (1.0.0, 1.0.1, 1.1.0 …), sonst lässt sich die App nicht über die alte installieren. War eine Version fehlerhaft: das Release und den Tag `v1.0.0` auf GitHub löschen, den Fehler beheben und mit einer **neuen** Nummer wiederholen. (Alternativ löst auch ein gepushter Tag `v1.0.0` den Ablauf aus.)

## Vor einer stabilen Version

- [ ] Die Vorversion derselben Nummer lief auf einem echten Gerät: erster Start mit Server-Frage, Anmelden, Wohnzimmer und Küche, Stimmung, Meldung bei geschlossener App, Widgets, Export. (Ohne Release geht das mit `./gradlew :app:assembleReleaseTest`: R8 wie im Release, aber mit Debug-Schlüssel.)
- [ ] Der eigene Server läuft mit dem neuen Stand ([Betrieb](../hosting/betrieb.md)); für stabile Versionen `BACKEND_TAG=latest`.
- [ ] Datenschutzerklärung (`docs/privacy.de.md`, `docs/privacy.en.md`) und `THIRD_PARTY_NOTICES.md` passen zu den Funktionen und Bibliotheken.
- [ ] Der Firebase-API-Schlüssel ist auf das Paket und den SHA-1 des Release-Schlüssels beschränkt (nur mit Google-Weg).
- [ ] Offene Sicherheitshinweise (GitHub > Security) und Dependabot-Vorschläge sind durchgesehen.

Schlägt die Prüfung (`ci.yml`) fehl, entsteht kein Release.

**Einmal je Repository** (auch in einem Fork): Secrets wie oben; dem Paket `couplesapp-backend` unter Package settings > Manage Actions access das Repository mit **Write** eintragen und es öffentlich stellen; unter Settings > Security das private Melden von Sicherheitslücken und die Dependabot-Hinweise einschalten.

**Schlüsselwechsel:** Mit `1.0.0-beta.3` kam ein neuer Release-Schlüssel, der alte ist verloren. Installationen bis `1.0.0-beta.2` lassen sich nicht aktualisieren, sie müssen einmal deinstalliert werden.

## Für Nutzer

- Die neueste APK aus den Releases laden und installieren (einmalig „Aus unbekannten Quellen installieren“ für den Browser oder die Dateien-App erlauben). Die Prüfsumme steht daneben.
- Updates: ab Version 0.5.1 bietet die App sie selbst an. Das Release legt die APK ins Server-Image; nach `docker compose pull && docker compose up -d` erscheint in der App die Karte „Version … ist da“ (auch unter Konto > Über), ein Tipp lädt sie vom eigenen Server, prüft die Prüfsumme und öffnet den Installer von Android (einmalig „Unbekannte Apps installieren“ für CouplesApp erlauben). Von Hand geht es weiter wie bisher: neue APK über die alte installieren (nur mit dem gleichen Schlüssel möglich).
- **Reihenfolge bei Änderungen am Server:** erst den Server aktualisieren (`docs/hosting/betrieb.md`), dann die App veröffentlichen. Das Schema wächst nur additiv, ältere Apps laufen am neuen Server weiter.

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
