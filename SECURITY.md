# Sicherheit

CouplesApp ist ein privates Hobbyprojekt. Es gibt keine Garantie und keinen Support-Vertrag, aber Hinweise auf Sicherheitslücken sind willkommen und werden ernst genommen.

Der Code ist größtenteils mit KI entstanden (siehe [README](README.md)). Er wird automatisch getestet (auch die Trennung der Paare, Begrenzungen und Eingaben), aber eine unabhängige Sicherheitsprüfung gab es nicht. Umso willkommener ist ein zweiter Blick.

## Eine Sicherheitslücke melden

**Bitte nicht öffentlich** als Issue, Pull Request oder Diskussion melden. Nutze stattdessen das private Melden von GitHub:

1. Im Repository den Reiter **Security** öffnen.
2. **Report a vulnerability** wählen (oder direkt: <https://github.com/Nicgeon/couplesapp/security/advisories/new>).
3. Beschreiben: betroffene Komponente (App oder Server), Version oder Commit, Schritte zum Nachstellen und die Auswirkung. Bitte keine echten Zugangsdaten oder Daten Dritter anhängen.

Ich antworte nach Möglichkeit innerhalb einer Woche und stimme Behebung und Veröffentlichung mit dir ab (koordinierte Offenlegung; als Richtwert etwa 90 Tage). Auf Wunsch nenne ich dich in den Hinweisen zur Korrektur.

## Unterstützte Versionen

Korrekturen gibt es für die **neueste Release-Version** (Tag `vX.Y.Z`, siehe Releases) und für den Zweig `main`. Ältere Versionen werden nicht gepflegt: bitte vorher aktualisieren.

## Geltungsbereich

Im Geltungsbereich:

- der Server (`backend/`): Anmeldung und Sitzungen, Trennung der Paare, Eingabeprüfung, Begrenzungen, verschlüsselte Fotos, Prüfung der Push- und Foto-Adressen (SSRF)
- die App (`android/`): Sitzung und Tokens, lokale Speicherung, Meldungen, Widgets
- die Build- und Release-Abläufe (`.github/`, `scripts/`)

Nicht im Geltungsbereich:

- BonBon (eigenes Repository)
- Fehlkonfiguration beim eigenen Betrieb (zum Beispiel fehlendes HTTPS, schwaches `JWT_SECRET`); die Empfehlungen stehen in der [Checkliste des Servers](docs/hosting/betrieb.md#sicherheits-checkliste)
- Lücken in Abhängigkeiten ohne konkreten Bezug zu diesem Projekt (bitte beim jeweiligen Projekt melden)
- reine Überlastung durch große Mengen von Anfragen, Social Engineering und Angriffe, die den Zugriff auf ein entsperrtes Gerät voraussetzen

## Bitte nicht gegen fremde Server testen

Die Server, die im Code, in der Doku oder in Beispielen vorkommen, sind private Dienste. Teste nur gegen **eine eigene Instanz** (Anleitung: [Server aufsetzen](docs/hosting/installation.md)). Die e2e-Skripte in `backend/e2e/` legen Wegwerf-Konten an und sind ausschließlich für Testinstanzen gedacht.

## Gefundene Geheimnisse

Wenn du im Repository oder seiner Historie Zugangsdaten, Schlüssel oder persönliche Daten findest, melde das bitte auf demselben privaten Weg.
