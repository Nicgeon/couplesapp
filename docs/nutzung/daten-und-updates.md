# Eure Daten und Aktualisierungen

[Doku-Übersicht](../README.md)

## Eure Daten

- **Exportieren:** **Konto > Daten und Speicher** lädt alles, was die App von dir zeigt, als ZIP-Datei (Passwort nötig; einmal alle 24 Stunden).
  Darin liegen deine Konto- und Paardaten als JSON (Stimmungen, Fragen, Quiz, Listen, Countdowns, Haustier, Streak, Spiele, Träume, Abenteuer, Danke-Zettel, gute Nachrichten, Wochengespräche, Punkte …), deine Fotos im Ordner `photos/` und eine `README.txt`, die den Inhalt erklärt. Es ist genau das, was die App dir zeigt, nichts darüber hinaus.
- **Löschen:** Am selben Ort löschst du dein Konto samt deinen Daten. Löst du das Paar auf oder löschst das Konto, räumt der Server auch die gemeinsamen Daten auf.
- **Ohne Netz:** Stimmungen und Antworten, die offline entstehen, werden später automatisch nachgesendet.
- **Keine doppelten Fotos:** Lädst du dasselbe Bild noch einmal hoch, erkennt der Server es und speichert es nicht erneut.
- Was gespeichert wird und was nicht, steht in der [Datenschutzerklärung](../privacy.de.md) ([English](../privacy.en.md)).

## Aktualisieren

**In der App:** Ab Version 0.5.1 meldet die App neue Versionen selbst, sobald euer Server sie hat (Karte auf der Startseite, auch unter **Konto > Über**). Ein Tipp lädt sie von eurem Server, die App prüft die Prüfsumme, und Android fragt vor dem Installieren noch einmal nach (einmalig „Unbekannte Apps installieren“ für CouplesApp erlauben). Welche Versionen kommen, hängt vom Server ab: stabile oder auch Vorversionen (siehe [Versionen](../versionen.md)).

**Von Hand:** Die neue APK aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) **über die alte** installieren; du bleibst angemeldet. Das geht nur, solange beide mit demselben Schlüssel signiert sind. **Einmalige Ausnahme:** Mit `1.0.0-beta.3` hat der Schlüssel gewechselt. Wer noch eine ältere Version hat (bis `1.0.0-beta.2`), deinstalliert sie zuerst und meldet sich danach neu an; die Daten liegen auf dem Server. Eine App wie [Obtainium](https://obtainium.imranr.dev) kann das Repository beobachten und Updates anbieten (für nur stabile Versionen dort Vorabversionen ausschließen).
