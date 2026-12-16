# Drittanbieter-Hinweise

Der Quellcode dieses Repositories steht unter der [MIT-Lizenz](LICENSE). Mitgeliefert und genutzt werden außerdem die folgenden Komponenten, für die ihre eigenen Lizenzen gelten. Die Angaben sind nach bestem Wissen zusammengestellt; maßgeblich sind die Lizenztexte der jeweiligen Projekte.

## Schriften (im Repository enthalten)

Alle drei stehen unter der **SIL Open Font License 1.1**. Die Lizenztexte liegen unter [`licenses/fonts/`](licenses/fonts). Die Schriften liegen in `android/app/src/main/res/font/` und dürfen mit der Software weitergegeben werden, solange dieser Hinweis und der Lizenztext dabei sind; die Schriften dürfen nicht allein verkauft werden.

| Schrift | Datei(en) | Urheberzeile | Lizenztext |
|---|---|---|---|
| Bricolage Grotesque | `bricolage_grotesque.ttf` | Copyright 2022 The Bricolage Grotesque Project Authors (https://github.com/ateliertriay/bricolage) | [OFL-Bricolage-Grotesque.txt](licenses/fonts/OFL-Bricolage-Grotesque.txt) |
| Figtree | `figtree.ttf` | Copyright 2022 The Figtree Project Authors (https://github.com/erikdkennedy/figtree) | [OFL-Figtree.txt](licenses/fonts/OFL-Figtree.txt) |
| Caveat | `caveat_medium.ttf`, `caveat_bold.ttf` | Copyright 2014 The Caveat Project Authors (https://github.com/googlefonts/caveat) | [OFL-Caveat.txt](licenses/fonts/OFL-Caveat.txt) |

## Bibliotheken der App (`android/`)

Dieselbe Liste zeigt die App auf der Seite **Über** (`about/OpenSource.kt`), dort mit den Lizenztexten (Apache 2.0, SIL OFL 1.1, MIT) zum Lesen ohne Netz; `OpenSourceTest` prüft, dass jede Abhängigkeit aus `app/build.gradle.kts` darin steht.

| Komponente | Lizenz |
|---|---|
| AndroidX (Compose, Material 3, Material-Icons, Activity, Core, Lifecycle, Navigation, DataStore, Room, WorkManager, Glance, Media3 mit ExoPlayer und Transformer) | Apache-2.0 |
| Kotlin, kotlinx.serialization, kotlinx.coroutines | Apache-2.0 |
| Ktor Client (mit OkHttp und Okio) | Apache-2.0 |
| UnifiedPush-Connector (`org.unifiedpush.android:connector`) | Apache-2.0 |
| Firebase Cloud Messaging (nur im Build mit Google-Weg) | Apache-2.0; die Nutzung der Dienste unterliegt den Bedingungen von Google/Firebase |
| Tests: JUnit 4 | EPL-1.0 |
| Tests: Robolectric | MIT |

## Bibliotheken des Servers (`backend/`)

| Komponente | Lizenz |
|---|---|
| Ktor Server, Netty | Apache-2.0 |
| Exposed (JetBrains), HikariCP | Apache-2.0 |
| PostgreSQL-JDBC-Treiber | BSD-2-Clause |
| Logback | EPL-1.0 oder LGPL-2.1 (Wahl) |
| SLF4J | MIT |
| jBCrypt | ISC |
| Jakarta Mail (`com.sun.mail:jakarta.mail`) | EPL-2.0 oder GPL-2.0 mit Classpath-Ausnahme (Wahl) |

## Weitere Hinweise

- **BonBon** (Gutscheine) ist ein getrennter Dienst mit eigenem Repository; er ist nicht Teil dieses Repositories.
- Die Zeichnungen der App (Möbel, Haustiere, Pflanze, Symbole der Spiele) sind im Code als Vektoren gezeichnet. Das App-Symbol und die Vorschaubilder der Widgets sind eigene Arbeiten bzw. mit der App erzeugt.
- Marken wie Android, Firebase, GitHub oder UnifiedPush gehören ihren Inhabern und werden nur zur Beschreibung der Kompatibilität genannt.
