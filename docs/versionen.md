# Stabile Versionen und Vorversionen

[Doku-Übersicht](README.md)

Neue Versionen erscheinen unter [Releases](https://github.com/Nicgeon/couplesapp/releases), immer als signierte APK mit Prüfsumme und dazu als Server-Image.

| Art | Wofür | App | Server-Image |
|---|---|---|---|
| **Stabile Version** (volles Release, „Latest“), z. B. `1.1.0` | für alle, die die App einfach nutzen wollen | die neueste Version ohne Kennzeichen | `ghcr.io/nicgeon/couplesapp-backend:latest` |
| **Vorversion** (Pre-Release), z. B. `1.2.0-beta.1` | zum Testen und für die Entwicklung; kann Fehler haben | Releases mit dem Kennzeichen „Pre-release“ | `…:beta` |

Die Nummern folgen [Semantic Versioning](https://semver.org/lang/de/): die letzte Stelle für Fehlerbehebungen, die mittlere für Neues, die erste für große Brüche; Vorversionen tragen `-beta.N` und kommen vor der stabilen Version derselben Nummer. Jede Version hat zusätzlich ein Image mit ihrer Nummer (z. B. `…:1.1.0`). App und Server gehören zusammen: Ein Server auf `latest` bietet der App über die Aktualisierung in der App nur stabile Versionen an, ein Server auf `beta` auch die Vorversionen. `beta` ist dabei immer mindestens so neu wie `latest`. Fehlerbehebungen kommen auf beide Kanäle: als neue Vorversion und als **Hotfix** der stabilen Version (`1.0.1` nach `1.0.0`), der nichts Neues mitbringt, nur Korrekturen. Neue Funktionen und größere Änderungen erscheinen zuerst als Vorversion. Was sich geändert hat, steht beim jeweiligen Release.
