# App installieren und einrichten

[Doku-Übersicht](../README.md) · weiter mit [Funktionen](funktionen.md)

Für alle, die die App einfach benutzen wollen. Den Server betreibt entweder jemand, den ihr kennt, oder ihr selbst (dann zuerst [Server aufsetzen](../hosting/installation.md)). Die App hat keinen eingebauten Server: Beim ersten Start fragt sie nach der Adresse.

## Was du brauchst

- Ein Android-Gerät ab Android 8. Die App läuft nur zu zweit: Auch dein Partner oder deine Partnerin braucht die App und ein Konto auf demselben Server.
- Eine E-Mail-Adresse für das Konto (sie dient nur zum Anmelden und für das Zurücksetzen des Passworts).
- Für Live-Meldungen bei geschlossener App entweder ein Google-Gerät mit Play-Diensten oder eine UnifiedPush-App wie [ntfy](https://ntfy.sh) (siehe [Live-Meldungen einrichten](#live-meldungen-einrichten)).

## App installieren

1. Die neueste **stabile** `CouplesApp-<Version>.apk` aus den [Releases](https://github.com/Nicgeon/couplesapp/releases) laden (die oberste ohne Kennzeichen „Pre-release“, siehe [Versionen](../versionen.md)). Daneben liegt die `.sha256`-Datei mit der Prüfsumme, falls du die Datei prüfen willst.
2. Die Datei öffnen und installieren. Beim ersten Mal fragt Android, ob der Browser oder die Dateien-App Apps installieren darf („Aus unbekannten Quellen installieren“): einmalig erlauben.
3. Meldet sich **Google Play Protect** mit „App-Scan empfohlen“, tippe auf **App scannen** und danach auf **Installieren**. Google kennt Apps von außerhalb des Play Stores nicht und prüft sie deshalb; das kann bei jeder neuen Version wieder kommen.
4. Die App starten.

## Konto anlegen und Rundgang

1. Beim ersten Start fragt die App: **Mit welchem Server verbindet ihr euch?** Trag die Adresse ein, die ihr vom Betreiber habt (`https://` ergänzt die App selbst) und tippe **Weiter**. Die App prüft, ob dort wirklich ein CouplesApp-Server antwortet; wenn nicht, sagt sie, was nicht stimmt. Beide im Paar müssen denselben Server nutzen. Danach steht oben „Verbunden mit …“; **Ändern** führt zurück zur Adresse.
2. **Konto anlegen**: Reiter **Registrieren**, E-Mail und zweimal ein Passwort. Deinen Anzeigenamen (so heißt du für deinen Partner, es sei denn, er oder sie vergibt einen Spitznamen) trägst du danach unter **Konto > Profil** ein. Wer schon ein Konto hat, nutzt den Reiter **Login**.
3. Ein kurzer **Rundgang** richtet Sprache, Mitteilungen, Darstellung und Widgets ein und lässt dich euer Haustier wählen. Jeder Schritt lässt sich überspringen; der Rundgang startet später unter **Konto > Über** erneut.

Passwort vergessen? Auf dem Anmeldebildschirm „Passwort vergessen?“: du bekommst einen Code per E-Mail (nur, wenn der Server dafür eingerichtet ist, sonst fragt den Betreiber).

## Euch verknüpfen

Erst wenn ihr verknüpft seid, teilt ihr Stimmung, Fragen, Haustier und alles andere. Einer von euch erzeugt einen Einladungscode, der andere löst ihn ein:

1. **Person A** tippt auf der Startseite („Verbinde dich mit deinem Partner“) auf **Einladungscode erzeugen** und schickt Person B den Code (6 Zeichen, gilt 15 Minuten) oder über **Einladung teilen** den Link (`couplesapp://join/<Code>`).
2. **Person B** gibt den Code unter „Code deines Partners“ ein oder tippt den Link an.
3. Ab jetzt seid ihr ein Paar. Unter **Konto > Paar** legt ihr das Jubiläum fest, vergebt einen Spitznamen für den anderen (ihn sieht nur, wer ihn vergeben hat) und gebt die Sprache für Spiele mit Wörtern vor.

Dort lässt sich das Paar auch wieder **auflösen**; die gemeinsamen Daten werden dann nach 30 Tagen endgültig gelöscht. Eine neue Verknüpfung (auch mit derselben Person) beginnt von vorn: mit eigenem Haustier, Streak ab dem ersten gemeinsamen Tag und offenen Quizzen.

## Live-Meldungen einrichten

Damit die App dich meldet, wenn dein Partner etwas getan hat (Stimmung, Antwort, Spielzug, Berührung …), auch bei geschlossener App, wählst du einen Zustellweg. Das passiert **pro Gerät** und ist **am Anfang aus**.

Öffne **Konto > Mitteilungen** (oder den Rundgangs-Schritt „Mitteilungen“) und wähle:

| Weg | Wann | Was du tun musst |
|---|---|---|
| **Google (FCM)** | Gerät mit Google-Play-Diensten; am einfachsten | Wählen und die Android-Abfrage nach Mitteilungen erlauben. Google sieht dabei den Namen deines Partners und das Gefühl, nie freie Texte. Die fertige APK aus den Releases kann den Google-Weg nur mit dem Server des Entwicklers: Der Server braucht einen Schlüssel aus demselben Firebase-Projekt wie die App. Auf einem eigenen Server erscheint die Auswahl deshalb nicht; dort UnifiedPush nehmen oder die App mit eigenem Firebase-Projekt bauen ([Eine eigene App-Version bauen](../entwicklung/README.md#eine-eigene-app-version-bauen)). |
| **UnifiedPush** | Ohne Google; die Meldung läuft Ende-zu-Ende verschlüsselt | Eine Verteil-App wie [ntfy](https://ntfy.sh) installieren (und dort einen Server wählen), dann hier **UnifiedPush** wählen und die App im Dialog auswählen. |
| **Aus** | Wenn du nur in der offenen App Neuigkeiten sehen willst | Nichts. |

Tippst du auf eine Meldung, öffnet die App gleich die passende Seite (zum Beispiel das Haustier, die Frage des Tages, die Spiele oder die Berührungs-Auswahl) und nicht nur die Startseite. Danach lässt sich pro Art von Meldung einstellen, was dich erreichen soll (Stimmung, Frage des Tages, Spiele, Berührungen …) und ob Namen auf dem Sperrbildschirm erscheinen dürfen.

Jede Art von Meldung hat ihr eigenes Symbol, ihre Farbe und ein kleines Bild (die Lampe in der Farbe der Stimmung, der Kuss, das Logo des Spiels, euer Haustier …). Manches geht direkt aus der Meldung, ohne die App zu öffnen: **Kuss zurück**, **Zurückstupsen**, **Ich denk an dich** und **Füttern**. Ton und Vibration lassen sich je Bereich in den Android-Einstellungen wählen (**Konto > Mitteilungen > Ton und Vibration je Bereich**). **Tipp zum Prüfen:** Bitte deinen Partner, eine Stimmung zu setzen, während deine App geschlossen ist. Kommt nichts an, hilft [Wenn etwas nicht klappt](hilfe.md).
