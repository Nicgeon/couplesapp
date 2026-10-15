# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Überblick

Paar-App in einem Repo: `android/` (Kotlin, Jetpack Compose) und `backend/` (Ktor 2.3, Exposed, Postgres; der Nutzer betreibt es per Docker Compose unter `https://cp-be.g3on.de`). Gutscheine liefert der separate Dienst BonBon (Repo `Nicgeon/bonbon`, `https://gift.g3on.de`, hier nicht ändern): Die App spricht ihn direkt an, das Backend stellt nur die SSO-Assertion aus (`POST /integrations/bonbon/assertion`).

Projektsprache ist Deutsch (UI-Texte, Kommentare, Commits, Doku, Gespräch mit dem Nutzer), Bezeichner sind englisch. `ROADMAP.md` ist das lebende Planungsdokument mit Reihenfolge, Leitlinien und Stand je Punkt; `backend/README.md` beschreibt Endpunkte, Betrieb und Sicherheit (sein Abschnitt „Projektstruktur“ ist veraltet).

## Arbeitsweise (Vorgaben des Nutzers)

- Direkt auf `main` committen und pushen, keine Branches oder PRs. Am Ende einer Aufgabe ist alles committet und gepusht (die Cloud-Umgebung prüft das per Stop-Hook). Commit-Titel deutsch im Stil `Bereich: Änderung`.
- `ROADMAP.md` wird von oben nach unten abgearbeitet, große Punkte zuerst; den nächsten Punkt gibt der Nutzer vor („weiter mit Schritt N“). Nach einem Punkt Status in Roadmap und README nachtragen.
- Sichtbare Neuerungen: erst Entwurf mit Claude Design (hell und dunkel), nach Freigabe umsetzen. Artifact: `https://claude.ai/artifact/JHdeyLAmjX5JhBqRAJhCdq`. Vor dem Veröffentlichen `project/canvas.json` live lesen, damit Notizen und Kommentare des Nutzers (stehen als `notes` im Canvas) erhalten bleiben und eingearbeitet werden. Die Generatorskripte der Entwürfe liegen nicht im Repo.
- Für jedes Feature (Leitlinien in der Roadmap): Texte in de und en, Daten exportierbar und von Konto- und Paarlöschung erfasst, Eingaben begrenzen, Rate-Limits, keine Inhalte in Push oder Logs, Tests.
- Der Nutzer testet nur die Debug-APK. Nach App-Änderungen `assembleDebug` bauen und die APK (über 30 MB) als Zip per SendUserFile schicken. Bei Backend-Änderungen dazusagen, dass neu gebaut werden muss (`git pull && docker compose up -d --build`; ein Neustart reicht nicht).
- Barrierefreiheit: nichts Blinkendes, keine Überblendungen oder Aufheller (Epilepsie, Blendung im Dunkeln); „Bewegung reduzieren“ (`LocalCouplesUi.reduceMotion`) beachten; Tippflächen mindestens 48 dp; jedes Objekt mit Bildschirmleser-Text.
- Bewusst nicht gewünscht: App-Sperre/Biometrie, Zertifikats-Pinning. Geheimnisse (Firebase-Dienstkonto, `.env`, Passwörter) nie in Chat oder Git.
- **Claude hat ein eigenes Konto auf der Live-Version (`https://cp-be.g3on.de`):** den Testpartner, der mit dem Konto des Nutzers gepaart ist. Damit darf Claude gegen den echten Server testen (per API als Partner), ohne jedes Mal nachzufragen; Vorsicht: Meldungen, Stimmung und Streak landen auf dem echten Gerät des Nutzers. Die Zugangsdaten stehen als Umgebungsvariablen `PARTNER_EMAIL` und `PARTNER_PASSWORD` in der Cloud-Umgebung (Einstellungen der Umgebung; nie im Chat, in Dateien oder im Git, auch die Adresse des Kontos nicht eintragen). Fehlen sie in einer Sitzung, beim Nutzer nachfragen, dass er sie dort einträgt. Gehandelt wird nur als dieses Konto: das Konto des Nutzers selbst nicht verändern.
- Das Repo ist öffentlich oder soll es werden: nichts Persönliches oder Geheimes committen (Zugangsdaten, Seriennummern, lokale Pfade, Server-IPs, Testkonten) und IDE-Dateien mit Geräte- oder Pfadangaben nicht tracken.

## Befehle

Android (`cd android`; Gradle-Wrapper 9.6, AGP 9.3, Kotlin 2.2):

```bash
./gradlew :app:testDebugUnitTest                            # JVM-Unit-Tests, kein Emulator nötig
./gradlew :app:testDebugUnitTest --tests '*RecapPlanTest*'  # einzelne Klasse (oder 'pkg.Klasse.methode')
./gradlew :app:assembleDebug                                # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleReleaseTest                          # R8-Build mit Debug-Schlüssel: auf dem Gerät prüfen, ob R8 etwas Nötiges entfernt hat
./gradlew -PrenderTest :app:testDebugUnitTest --tests 'de.nicgeon.couplesapp.render.*'   # Render-Prüfstand: Szenen als PNG nach app/build/render
```

Der Gradle-Daemon braucht JDK 25 (`gradle/gradle-daemon-jvm.properties`). Es ist kein ktlint oder detekt konfiguriert. Die Firebase-Konfiguration `app/google-services.json` liegt bewusst nicht im Repo (`.gitignore`, sie enthält den API-Schlüssel); ohne sie baut die App ohne den optionalen Google-Weg (FCM). Für eine APK mit Google-Weg die Datei vom Nutzer oder aus der Firebase-Konsole nach `android/app/` legen.

Der Render-Prüfstand (`app/src/render/`, Robolectric mit nativer Grafik) ersetzt den fehlenden Emulator: Er rendert beide Räume (hell, dunkel, Abend), den Seitenrand mitten im Wischen, den Tür-Zoom und den ganzen Startbildschirm samt Navigationsleiste, außerdem alle Widgets (`WidgetRenderTest`: der Inhalt wird zu Remote-Views gesetzt und gezeichnet; abgerundete Ecken der Widget-Wurzel macht erst der Startbildschirm) und ihre Seiten in der App. Die Bilder sind standardmäßig deutsch (`lang = "en"` in `render(...)` für Englisch); Seiten brauchen im Test eine `Surface`, sonst ist die Schrift im dunklen Thema schwarz. Nach Änderungen an Szenen oder Layout laufen lassen und die PNGs ansehen; neue Räume und Möbel dort als Test ergänzen (eine Testklasse je Fenstergröße, sie steht in `@Config(qualifiers = …)`). Er wird nur mit `-PrenderTest` mitgebaut, ohne das Flag ändert sich am Build nichts. Die Test-JVM läuft auf JDK 21, weil Robolectric JDK 25 nicht lesen kann. Hinter einem Proxy lädt Robolectric seine Laufzeit über einen Maven-Spiegel: `ROBOLECTRIC_REPO_URL` setzen.

Backend (`cd backend`; Kotlin 1.9, kein Gradle-Wrapper: Gradle 8.x mit JDK 17+, das Dockerfile baut mit `gradle:8.8-jdk17`):

```bash
gradle test
gradle test --tests '*HugStoreTest*'
gradle shadowJar -x test                                    # build/libs/*-all.jar, wie im Dockerfile
BASE_URL=http://localhost:8080 python3 e2e/security_e2e.py  # ebenso lists_e2e.py, review_e2e.py, touch_e2e.py, countdown_e2e.py, mood_e2e.py
```

Die e2e-Skripte (nur Standardbibliothek) legen Wegwerf-Konten an und brauchen ein laufendes Backend mit Postgres, laufen also nur gegen Testinstanzen. Lokal starten: Postgres bereitstellen, die Variablen aus `.env.example` setzen (`DB_URL` zeigt standardmäßig auf den Host `postgres`; `ALLOW_INSECURE_DEV=true` erlaubt den Start ohne `JWT_SECRET`) und das Fat-JAR mit `java -jar` starten. Für den Serverbetrieb `docker-compose.example.yml` und `.env.example` nach `docker-compose.yml` und `.env` kopieren (beide in `.gitignore`); jede neue Einstellung gehört in beide Vorlagen. Stand die Datenbank schon mit Fotos da, bricht der Start ab, wenn sich der Schlüssel ändert: `JWT_SECRET` fest wählen und `PHOTO_DIR` auf ein leeres Verzeichnis zeigen lassen. Der stündliche Tick der Countdowns lässt sich gegen diese Datenbank prüfen: `COUNTDOWN_DB_TEST=1 DB_URL=… DB_USER=… DB_PASSWORD=… gradle test --tests '*CountdownTickTest*'` (ohne die Variable wird der Test übersprungen).

### Cloud-Umgebung (Claude Code im Web)

- Gradle-Läufe brauchen länger als das Tool-Timeout von 120 s: `timeout: 600000` setzen oder im Hintergrund starten.
- Android: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew …`, bei Netzproblemen mit warmem Cache zusätzlich `--offline`. Lädt Gradle JDK 25 nicht per foojay, Temurin 25 nach `/opt/jdk25` entpacken und `-Dorg.gradle.java.installations.paths=/opt/jdk25` anhängen.
- Backend: Maven Central antwortet dort teils mit 429. Ein Init-Skript (`gradle -I backend-init.gradle [--offline] test`, mit `JAVA_HOME` wie oben) schaltet den Spiegel für Plugins vor:

  ```groovy
  def mirror = "https://maven-central.storage-download.googleapis.com/maven2"
  beforeSettings { s ->
      s.pluginManagement.repositories.maven { url = mirror }
      s.pluginManagement.repositories.gradlePluginPortal()
  }
  ```

  Postgres 16 liegt unter `/usr/lib/postgresql/16/bin` (als Benutzer `postgres` starten) für die e2e-Skripte.
- Es gibt keinen Emulator (kein KVM): UI mit dem Render-Prüfstand prüfen (siehe Android-Befehle). Dort ist `ROBOLECTRIC_REPO_URL=https://maven-central.storage-download.googleapis.com/maven2` zu setzen, weil Maven Central für Robolectric gesperrt sein kann.
- WebSockets gegen den echten Server gehen nur über den Agent-Proxy (HTTP CONNECT, dann TLS mit `/root/.ccr/ca-bundle.crt`).

## Architektur

### App (`android/app/src/main/java/de/nicgeon/couplesapp/`)

- **Zentrale:** eine Activity und ein `AppViewModel` (`core/session`). Es hält Session und Einstellungen (DataStore `SessionStore`; Tokens verschlüsselt über Android Keystore in `SecretBox`, Erneuerung durch `TokenRefresher`), die Repositories (`mood`, `pairing`, `pet`, `quiz`, `voucher`) und kleine Anfrage-Flags (`pendingMoodPickerOpen`, `homeRoom` …). `MainActivity.AppNavHost` schaltet nur zwischen `auth` und `home` und reagiert auf `viewModel.isLoggedIn` (eine endgültig ungültige Sitzung meldet automatisch ab). In `HomeScreen` gibt es keine NavHost-Routen, sondern Tab-Konstanten (`TAB_*`) mit eigenem `BackHandler`: Zurück führt von jeder Unterseite zuerst zur Startseite.
- **Netz:** `core/network/ApiClient` (Ktor/OkHttp) für das eigene Backend samt WebSockets (`connectMoodSocket`, `connectPetSocket`, Listen, Berührungen). Er sendet `Accept-Language` und wiederholt nach einem 401 einmal mit erneuertem Token. `voucher/BonBonApiClient` spricht BonBon direkt an.
- **Offline:** Room (`core/data/AppDatabase`) ist nur ein Cache für Stimmung, Partner, Quiz, Haustier und Gutscheine, mit `networkBoundResource` (Cache zuerst, dann Server). Die Migration ist destruktiv, bei jeder Entity-Änderung `version` erhöhen. Dazu eine generische Outbox (`PendingActionEntity`, abgearbeitet vom `SyncWorker`; neuer Aktionstyp = neuer `when`-Zweig). Neuere Features (Frage des Tages, Listen, Rückblick, Erinnerungen, Berührungen, Countdowns) gehen ohne Cache direkt über `ApiClient`.
- **Countdowns (`countdown/`):** Der Jahrestag aus Konto > Paar ist der Standard-Countdown (das Backend legt ihn an, die App ändert nur seine Erinnerungen). Die App rechnet Tage, nächsten Termin und Jahre selbst nach der Gerätezeit (`CountdownCalc`, gleiche Regeln wie `CountdownMath` im Backend); der Wandkalender liest sie aus `AppViewModel.countdownCache` (nur im Speicher, gilt für den aktuellen Partner). Symbole sind Strichzeichnungen im 24er Raster (`CountdownSymbols`), der Kalender (`home/CountdownCalendar.kt`) zeichnet seinen Text über einen `TextMeasurer`. Zeilen in `RoomList` und Szene müssen zusammenpassen. Die Jahrestag-Dekoration (`AnniversaryDeco`: Stufe 1 ab 7 Tagen, 2 ab 3 Tagen, 3 am Tag selbst; Schalter `UiPrefs.anniversaryDeco`) zeichnet `home/AnniversaryDeco.kt`: Wimpelkette und Ballons im Hintergrund von `drawRoom`/`drawKitchen` (hinter den Möbeln), Schild, Konfetti und der Hut des Haustiers (`hatSpot` je Art und Pose, relativ zum 200er Raster der Grafik) in einer Ebene über allen Möbeln, der Hut des Vogels in `drawBird`, der Kuchen steht in der Küche auf dem Tisch (`drawKitchenTable`). Beide Szenen bekommen sie über `RoomState.deco`, die Seiten darunter (Zimmerecke `PetCorner` auf der Haustier-Detail- und der Quiz-Warteseite) über `LocalAnniversaryDeco`, den `HomeScreen` bereitstellt.
- **Widgets (`widget/`, Glance):** Sieben Widgets (Stimmung, Streak, Haustier, Countdown, Frage des Tages, Berührung, Wohnzimmer), alle `SizeMode.Exact`, alle lesen nur den `WidgetSnapshot` (DataStore, ohne Netz); geholt wird er vom `WidgetRefreshWorker` (`WidgetRefresh`: alle 30 Minuten, nach Live-Meldungen in `PushHandler`, in `MainActivity.onStop`, beim Anlegen; `updateAllWidgets` zeichnet neu). Abmelden, Paar auflösen und Cache leeren räumen den Stand auf.
  Ein neues Widget braucht: `GlanceAppWidget` samt `XWidgetReceiver` (in `WidgetReceivers.kt`), `res/xml/x_widget_info.xml`, Eintrag im Manifest, `WidgetKind` (Vorschau, Liste, `Content`), Eintrag in `WidgetRefresh.allWidgets()` und Texte. Der Inhalt steht in einer `XContent(input, settings)`-Funktion, die das Widget, die Vorschau beim Einrichten (`WidgetPreview` über `GlanceRemoteViews`) und der Render-Prüfstand gemeinsam nutzen.
  Fallen: Glance kennt nur die Systemschrift und keine freie Zeichenfläche, deshalb Zahlen, Zettelschrift, Pflanze, Haustier-Ecke, Kalender, Lampen und das Wohnzimmer als Bild (`WidgetArt`, Thema ist das des Widgets, nicht des Systems; Bilder nie größer als `MAX_PIXELS`, die Remote-Views teilen sich einen kleinen Bildspeicher, Hoch- und Querformat zählen doppelt). `cornerRadius` gilt erst ab Android 12: runde Flächen mit `RoundBox` (getöntes Bild unter dem Inhalt), und ein `RoundBox` ohne feste Größe füllt seine Umgebung (Schaltflächen mit Text deshalb als Bild, `WidgetArt.pill`).
  Einstellungen je Exemplar liegen im Glance-Zustand (`WidgetKeys`), nie in einer eigenen Datei. Ein Tippziel ist eine feste Liste (`WidgetTarget`); der Intent trägt eine eigene Adresse, sonst teilen sich zwei Widgets dieselbe PendingIntent. Die Frage des Tages kommt nur als „beantwortet ja/nein“ in den Stand, nie als Antwort. Der Empfänger der Schnelltasten darf nur etwa zehn Sekunden arbeiten (`SendTouchAction`).
- **Gefühle (`mood/`, `core/theme/MoodPalette.kt`):** 43 Gefühle in sechs Bereichen (`MoodFamily`), jedes mit eigenem Ton (`moodColorOf`, in hellem und dunklem Thema derselbe; darauf trägt `MoodOnColor` mit mindestens 4,5 : 1). Die Lampen im Zuhause (`lampLook`), das Stimmungs-Widget und der Rückblick nehmen diesen Ton. `MOOD_OPTIONS` (Reihenfolge der Auswahl = Farbfächer) und die `ALLOWED_MOODS` im Backend müssen dieselben Bezeichner haben; ein neues Gefühl braucht Eintrag in `MoodPalette` (Bereich, Ton), `MOOD_LABELS` und Namen in `values` und `values-de` (kein Wort der anderen Sprache; `MoodTest` prüft das). „Zuletzt“ in der Auswahl (`MoodRecents`) liegt nur im `SessionStore` und wird beim Abmelden gelöscht.
- **Live-Meldungen:** Push über UnifiedPush oder optional FCM (`push/`), die Nutzlast enthält nie Text. `PushEventType` samt Aktion bestimmt den Text aus `strings.xml`, `PushHandler` filtert nach den Schaltern in `NotifStore` (Konto > Mitteilungen). Lokale Erinnerungen laufen über `notify/ReminderWorker`.
- **Mehrsprachigkeit:** keine festen Texte im Code. `t(R.string.x, args)` und `tPlural(…)` (`core/i18n/AppLocale`) statt `stringResource`, damit der Sprachwechsel ohne Neustart greift; statische Listen und Enums halten `@StringRes Int`. Jeder Text kommt in `res/values/strings.xml` (Englisch, Standard) und `res/values-de/strings.xml`, mit Präfix je Feature (`daily_`, `lists_` …); beide Dateien werden von Hand gepflegt. Unit-Tests rufen vorher `TestStrings.install()` auf (liest `values-de`).
- **Startseite als Szene („Dämmerlicht“):** `home/LivingRoomScene` und `home/KitchenScene` zeichnen die Räume prozedural auf einem Canvas im Entwurfsraum 390×768 (`DESIGN_W/H`, unten ausgerichtet, Skalierung `s`), Farben aus `CouplesTheme.extras` (hell/dunkel), im Fenster die Tageszeit. Jedes antippbare Möbel ist ein `RoomObject(x, y, w, h, …, description, onClick) { draw }`. Beide Räume liegen in einem `HorizontalPager` (`LivingRoomScreen`); die Tür (`Doorway.kt`, Zoom beim Durchgehen in `DoorWalk.kt`) wechselt den Raum, `viewModel.homeRoom` merkt ihn. Zu jedem Möbel gehört eine Zeile in `RoomList` (Listenansicht ohne Szene, Einstellung „Startseite“): neue Möbel in beiden Ansichten anlegen.
- **Compose-Fallen:** `drawBehind` beschneidet nichts, und die Szenen zeichnen absichtlich über ihre Ränder (Wand, Boden). Beide Szenen müssen deshalb `clipToBounds()` tragen, sonst ragt die Nachbarseite beim Wischen ins Bild. Die Navigationsleiste hat nur Start, den Berührungs-Knopf (`touch/TouchFab`) und Konto; Kinder darin brauchen eine feste Höhe (64 dp), `fillMaxHeight()` füllt in der `NavigationBar` den ganzen Bildschirm. `drawCircle(farbe, radius)` ohne Mittelpunkt zeichnet in die Mitte des ganzen Canvas, nicht in das verschobene Koordinatensystem: Mittelpunkt immer angeben (so fehlte lange das Zifferblatt der Küchenuhr).

### Backend (`backend/src/main/kotlin/com/couplesapp/`)

- **Verdrahtung:** `Application.kt` installiert Hardening (`security/Hardening.kt`: Header, Größen- und IP-Limits), `ErrorLocalization` (muss vor `ContentNegotiation` stehen) und die JWT-Auth `auth-jwt` (prüft Konto und Sitzung `sid`). Danach hängt je Feature eine `fun Route.xRoutes()` innerhalb von `authenticate("auth-jwt")`; neue Route = Datei in `routes/` und Eintrag dort.
- **Datenbank:** Exposed und Postgres, Tabellen in `models/`. Jede neue Tabelle in `DatabaseFactory.init()` bei `createMissingTablesAndColumns` eintragen. Es gibt keine Migrationen, Schemaänderungen sind nur additiv, neue NOT-NULL-Spalten brauchen `.default()` (nicht `clientDefault`). Paardaten (Events, Listen, Fragen …) haben bewusst keine Fremdschlüssel. Löscht jemand das Konto oder löst sich ein Paar auf, räumen explizite `deleteXData(coupleId)`-Funktionen auf; neue Features hängen sich dafür in `AccountRoutes` und `CleanupScheduler` ein.
- **Zugriff:** jede Route holt `currentUserId()` und den Partner über `findPartner()`; IDs fremder Paare liefern 404. Eingaben und Raten begrenzen (`RateLimiter(max, window)` in `security/RateLimit.kt`, `AuthLimits.sweep()` räumt alle Instanzen auf). Fotos liegen mit AES-GCM verschlüsselt (Schlüssel `SECRETS_KEY`, leer = aus `JWT_SECRET` abgeleitet; ein anderer Schlüssel lässt das Backend nicht mehr starten, solange Fotos liegen).
- **Zeit und Ticks:** Streak, Frage des Tages und Wochenrückblick rechnen auf dem Server in `STREAK_ZONE`. `CleanupScheduler` läuft stündlich (Codes und Sitzungen aufräumen, Haustier-Verfall, Streak, Frage des Tages, Rückblick-Push); neue periodische Arbeit kommt dorthin. Reine Rechenfunktionen (`computeStreak`, `ReviewMath`, `PetRules`) sind getestet.
- **Ereignisprotokoll:** `recordEvent(coupleId, userId, kind, …)` füllt `Events`, aus dem Haustier-Verlauf und Wochenrückblick berechnet werden; neue Aktionen dort mitschreiben.
- **Live:** je Feature eine `ws/*SocketRegistry` (Stimmung, Haustier, Listen, Berührungen), Push über `PushDispatcher.notify(userId, type, "action" to …)` (UnifiedPush/FCM, nur Typ und Aktion). Umarmungs-Sitzungen (`HugStore`) liegen bewusst nur im Speicher und sind nach einem Neustart weg.
- **Mehrsprachigkeit:** Fehlertexte stehen deutsch in den Routen (`ErrorResponse("…")`) und werden per `Accept-Language` über `Texts` (`i18n/Localization.kt`) übersetzt. Ein neuer Text braucht dort einen englischen Eintrag, sonst sieht auch eine englische App Deutsch. Inhalte mit Sprache (`QuizSeed`, `DailyQuestionSeed`) tragen ein Sprachfeld.
- **Fallen:** In `deleteWhere { }` und `update` löst ein äußerer Wert, der wie eine Spalte heißt, zur Spalte auf (vorher in eine lokale `val` kopieren). Ktor 2.x hat `CallLogging` im Paket `io.ktor.server.plugins.callloging` (ein „g“). E-Mail-Adressen immer mit trim und lowercase normalisieren.
