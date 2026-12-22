# Datenschutzerklärung der CouplesApp

_Stand: 22.12.2026._

## 1. Wer ist verantwortlich?

CouplesApp besteht aus der Android-App und einem Server (Backend), den jeder selbst betreiben kann. In der App steht unter Konto > Verbindung, mit welchem Server sie spricht.

- **Der Server des Entwicklers** (`https://cp-be.g3on.de`) wird betrieben von:
  Nicgeon, erreichbar per E-Mail unter info@nicgeon.de. Diese Person ist Verantwortliche im Sinne der DSGVO.
- **Verbindest du die App mit einem anderen Server,** ist dessen Betreiber verantwortlich; diese Erklärung beschreibt dann, was die App und die Server-Software tun, nicht was der Betreiber zusätzlich einrichtet.
- **Betreibst du selbst einen Server** für dich und andere, bist du für ihn verantwortlich. Diese Erklärung kann dir als Vorlage dienen; Name, Kontakt, Aufbewahrung der Protokolle deines Proxys und Sicherungen musst du dann selbst eintragen.

Die App selbst enthält keine Werbung, keine Analyse- und keine Absturzberichts-Dienste und sendet nichts an den Entwickler.

## 2. Welche Daten werden verarbeitet und wozu?

Zweck ist allein der Betrieb der App für dich und deinen Partner bzw. deine Partnerin (Art. 6 Abs. 1 lit. b DSGVO, Nutzung des Dienstes).

| Daten | Wozu | Wer sieht sie |
|---|---|---|
| E-Mail-Adresse, Passwort (nur als Hash gespeichert), Anzeigename | Konto, Anmeldung, Passwort-Reset | du; dein Partner sieht den Anzeigenamen |
| Spitzname, den du für deinen Partner vergibst | Anzeige in deiner App, deinen Widgets und Meldungen | nur du (dein Partner sieht ihn nie) |
| Verknüpfung mit deinem Partner (Einladungscode, Jahrestag, Sprache für Spiele mit Wörtern) | Paar-Funktionen | ihr beide |
| Stimmung, Antworten (Frage des Tages, Quiz), Listen, Countdowns, Berührungen, Minispiele (Spielstände, auch Zeichnungen und Antworten; geheime Teile bis zum Ende nur für die eigene Person; dazu der Verlauf mit Art, Ausgang und Zeitpunkt jeder Partie), Haustier- und Streak-Stand, Wochenrückblick | Funktionen der App | ihr beide (Antworten des Partners erst nach der eigenen Antwort) |
| Was an deiner Lampe gerade hilft, Gesten an der Lampe der anderen Person und ihre Antworten, Reaktionen auf Antworten der Frage des Tages (alles feste Auswahl, keine freien Texte) | Auf Stimmungen und Antworten reagieren | ihr beide |
| Pinnwand: Träume (mit Termin und, wenn erlebt, Tag und Foto aus euren Erinnerungen) und Ziele mit Anfeuern; Abenteuer-Karten (Vorschläge, Termine, erlebte und eigene Karten) | Gemeinsam planen | ihr beide |
| Briefe des Wochengesprächs, Danke-Zettel, gute Nachrichten samt Antworten | Einander schreiben | ihr beide; den Brief der anderen Person erst, wenn beide versiegelt haben, einen Danke-Zettel an dich erst, wenn du ihn auffaltest |
| Video-Stories zu guten Nachrichten (höchstens 20 Sekunden) | Gute Nachrichten; auf dem Server verschlüsselt gespeichert, nach 24 Stunden gelöscht | ihr beide |
| „Wenn’s knirscht“: laufende Auszeiten (Beginn und Ende, nur im Arbeitsspeicher des Servers) und eure Sätze zum Versöhnen; der Satz für einen sanften Anfang bleibt auf deinem Gerät | Streithilfe; erscheint nie in Rückblick, Zeitleiste oder Statistik | ihr beide |
| „Zusammen offline“: Einladung, Beginn, Dauer und Ende | Gemeinsame Zeit ohne Handy; Meldungen werden in der Zeit zurückgehalten | ihr beide |
| Punkte: gemeinsamer Stand mit Verlauf, Wunschzettel, gekaufte Stücke für euer Zuhause und verschenkte Überraschungen | Sparschwein und Shop | ihr beide |
| Fotos („Erinnerungen“) samt Bildunterschrift | Erinnerungen; auf dem Server mit AES-256-GCM verschlüsselt | ihr beide |
| Zugangsdaten zu einem eigenen Immich-Server (nur wenn du ihn einrichtest) | Fotos von dort anzeigen; verschlüsselt gespeichert | nur der Server |
| Sitzungen (Gerätename, Zeitpunkte, Hash des Erneuerungstokens) | Anmeldung auf mehreren Geräten, Abmelden aus der Ferne | du |
| Zustelladresse für Meldungen (UnifiedPush-Adresse oder Google-Token), Gerätekennung | Live-Meldungen | der Server und der gewählte Zustelldienst (Abschnitt 3) |
| Ereignisprotokoll (Art und Zeit von Aktionen, ohne Texte) | Haustier-Verlauf, Wochenrückblick, Stimmungsverlauf, Zeitleiste | ihr beide, als Auswertung |
| Aktualisierung: Die App fragt den Server nach der neuesten Version und lädt sie von dort | App aktuell halten; der Server speichert dazu nichts | niemand |

Die Server-Software schreibt keine Inhalte (Texte, Fotos, Stimmungen, Zustelladressen) in ihr Protokoll. Ein vorgeschalteter Reverse-Proxy (z. B. Webserver) kann technisch bedingt IP-Adressen und Zeitpunkte von Anfragen protokollieren; das liegt beim Betreiber (beim Server des Entwicklers: 7 Tage). Ohne eingerichteten E-Mail-Versand (SMTP) landet der Code für das Zurücksetzen des Passworts samt Adresse im Server-Protokoll.

## 3. Weitergabe an Dritte

- **Zustelldienst für Live-Meldungen (freiwillig, standardmäßig aus):** Wählst du **UnifiedPush**, geht die Meldung über die Verteil-App und den Server, den du dafür gewählt hast (z. B. ntfy). Wählst du **Google (FCM)**, bekommt Google das Gerätetoken und den Inhalt der Meldung: den Typ, den Namen deines Partners (den Spitznamen, den du ihm gegeben hast, sonst seinen Anzeigenamen) bei Stimmungsmeldungen das Gefühl und bei neuen Fotos ihre Anzahl. Freie Texte (Antworten, Listenpunkte, Terminnamen, Bildunterschriften, Gutschein-Titel, Tipps und Zeichnungen in Spielen, Briefe, Danke-Zettel, gute Nachrichten, Träume, Sätze zum Versöhnen), Fotos und Videos stehen nie in einer Meldung; bei Spielen nennt sie nur die Art des Spiels und die Aktion. Bei UnifiedPush stehen Name und Gefühl nur in der Nutzlast, wenn sie Ende zu Ende verschlüsselt ankommt; sonst setzt die App den Namen selbst ein. Ohne Auswahl prüft die App im Hintergrund selbst.
- **E-Mail-Versand:** Für Passwort-Reset-Codes nutzt der Server den SMTP-Dienst, den der Betreiber eingetragen hat; dieser erhält deine E-Mail-Adresse und den Code.
- **BonBon (Gutscheine, `https://gift.g3on.de`):** Öffnest du die Gutscheine, stellt der Server ein kurzlebiges Zugangsmerkmal aus, das deine Konto-ID, deinen Anzeigenamen und die Kennungen von dir und deinem Partner enthält. Gutscheine, die ihr dort anlegt (Titel, Beschreibung, Status), speichert BonBon. Nutzt du keine Gutscheine, findet keine Übertragung statt.
- **Open-Source-Schriften** werden mit der App ausgeliefert und nicht nachgeladen.

Es gibt keinen Verkauf von Daten, kein Tracking und keine Weitergabe zu Werbezwecken.

## 4. Speicherdauer

- Deine Daten bleiben bis zur Löschung deines Kontos. **Konto löschen** (Konto > Daten und Speicher) entfernt deine Daten, auch Sitzungen und Zustelladressen. Löst sich ein Paar, werden die gemeinsamen Daten nach 30 Tagen endgültig gelöscht; ein Paar ohne Mitglieder wird ganz entfernt.
- Einladungs- und Reset-Codes werden nach Ablauf gelöscht, Sitzungen laufen nach 90 Tagen ohne Nutzung ab.
- Das Ereignisprotokoll wird nach 400 Tagen gekürzt (Weglaufen und Zurückkommen des Haustiers bleiben für die Zeitleiste). Video-Stories werden nach 24 Stunden gelöscht, Auszeiten sind mit ihrem Ende vergessen, Spiele ohne Bewegung werden nach 30 Tagen entfernt (das Ergebnis beendeter Partien bleibt im Verlauf).
- Backups des Servers (falls der Betreiber welche anlegt) sind verschlüsselt und werden nach 14 Tagen gelöscht.

## 5. Deine Rechte

Du kannst Auskunft, Berichtigung, Löschung, Einschränkung, Übertragbarkeit und Widerspruch verlangen (Art. 15 bis 21 DSGVO) und dich bei einer Datenschutz-Aufsichtsbehörde beschweren. Direkt in der App:

- **Auskunft und Mitnehmen:** Konto > Daten und Speicher > „Deine Daten mitnehmen“ (ZIP mit JSON und Fotos).
- **Berichtigung:** Anzeigename, E-Mail und Passwort unter Konto.
- **Löschung:** Konto > Daten und Speicher > Konto löschen.

Für alles andere: info@nicgeon.de.

## 6. Auf deinem Gerät

Die App speichert Zugangs-Tokens verschlüsselt (Android Keystore) und einen Zwischenspeicher (Stimmung, Partner, Quiz, Haustier, Gutscheine) auf dem Gerät, dazu den Stand für die Widgets (nur Zustände wie „beantwortet ja/nein“, nie Antworten), geladene Video-Stories (höchstens 25 Stunden) und Erinnerungen, die das Gerät selbst stellt. Sie nimmt nichts in die Android-Sicherung auf. Abmelden löscht die Tokens, den Zwischenspeicher und den Stand der Widgets. Berechtigungen: Internet, Mitteilungen (nur auf Wunsch), Vibration und „Apps installieren“ (nur für eine Aktualisierung, die du selbst bestätigst). Eine Kamera-Berechtigung hat die App nicht; Videos nimmt die Kamera-App auf.

## 7. Sicherheit

Verbindungen laufen verschlüsselt (https). Passwörter werden nur als Hash gespeichert, Fotos und Videos verschlüsselt. Der Quelltext von App und Server ist öffentlich einsehbar (https://github.com/Nicgeon/couplesapp).

## 8. Änderungen

Wird die App erweitert (neue Funktionen mit anderen Daten), wird diese Erklärung vorher angepasst; das Datum oben zeigt den Stand.
