# Wenn etwas nicht klappt (App)

[Doku-Übersicht](../README.md) · für den Server: [Hilfe für Hostende](../hosting/hilfe.md)

| Problem | Was du tun kannst |
|---|---|
| „Keine Verbindung zum Server“ | Server-Adresse prüfen (Anmeldebildschirm > **Ändern** neben „Verbunden mit …“, oder **Konto > Verbindung > Verbindung testen**); nur `https://` geht. Sagt die App „kein CouplesApp-Server“, antwortet unter der Adresse etwas anderes (Tippfehler, falscher Pfad). Läuft der Server? Fragt den Betreiber. |
| Kann mich nicht anmelden | Passwort prüfen; nach acht Fehlversuchen gilt eine kurze Pause (15 Minuten). „Passwort vergessen“ nutzen. |
| Code ungültig oder abgelaufen | Codes gelten 15 Minuten und nur einmal. Neuen Code auf der Startseite erzeugen. Mehrere falsche Codes hintereinander sperren kurz. |
| Keine Meldungen bei geschlossener App | In **Konto > Mitteilungen** ist ein Weg gewählt? (Standard: aus.) Android-Einstellung **Apps > CouplesApp > Mitteilungen** erlaubt? Android 13 und neuer fragen einmal nach, bei „Nicht erlauben“ dort nachholen. Bei **Google (FCM)**: Play-Dienste vorhanden, kein strenger Energiesparmodus für die App (Akku-Einstellung auf „Nicht eingeschränkt“). Bei **UnifiedPush**: Verteil-App läuft und ist nicht eingeschränkt. Nach einer Neuinstallation den Weg erneut wählen. |
| Google (FCM) fehlt in der Auswahl | Die App-Version wurde ohne Google-Konfiguration gebaut oder der Server hat FCM nicht eingerichtet. Dann UnifiedPush nutzen oder beim Betreiber nachfragen. |
| Widget zeigt „Nicht angemeldet“ oder alte Zahlen | App einmal öffnen; Widgets holen sich ihren Stand beim Öffnen der App neu. Erst nach der Verknüpfung zeigen sie Paardaten. |
| „App nicht installiert“ beim Aktualisieren | Die installierte App ist mit einem anderen Schlüssel signiert (Versionen bis `1.0.0-beta.2`). Einmalig deinstallieren, neu installieren und anmelden. |
| App stürzt ab / Bug | Als [Issue](https://github.com/Nicgeon/couplesapp/issues) melden: was du getan hast und welche App-Version (**Konto > Über**) du nutzt. Issues sind öffentlich: nie Passwörter, Tokens oder private Inhalte hineinschreiben. Sicherheitslücken bitte [vertraulich](../../SECURITY.md) melden. |
