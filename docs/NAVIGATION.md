# Übersicht und Navigation: Recherche und Plan

Stand: 2026-11-01. Anlass: Die App fühlt sich überfüllt an, und auf der Startseite findet man schwer, wohin man muss, wenn man es nicht schon weiß. Dieses Dokument fasst die Recherche zusammen, zählt nach, was die App heute anbietet, und leitet einen Plan ab. Der Plan steht auch kurz als Punkt 19 in der `ROADMAP.md`; der Entwurf liegt im Canvas, umgesetzt ist noch nichts (erst nach Freigabe).

## 1. Was die Forschung sagt

Quellenlage: Die Befunde zu versteckter Navigation, schrittweisem Einblenden und Symbolen stammen von der Nielsen Norman Group (NN/g) und sind gemessen oder aus Studien abgeleitet. Die Angaben zu Material Design und Tab-Leisten stammen aus der Android-Entwicklerdokumentation und einem Fachartikel; die Seiten von Material 3 und Apple ließen sich nicht abrufen, die Zahl „drei bis fünf“ stützt sich auf die Compose-Dokumentation. Was nur aus Nebenquellen kommt, ist so gekennzeichnet.

| # | Befund | Quelle | Folgerung für uns |
|---|---|---|---|
| 1 | **Versteckte Navigation wird seltener genutzt und ist schwerer.** Studie mit 179 Personen: Inhalte sind mit versteckter Navigation um mehr als 20 % schlechter zu entdecken; auf dem Handy nutzten Personen verstecktes Menü in 57 % der Aufgaben, die Mischform (einiges sichtbar) in 86 %; Aufgaben dauerten auf dem Handy mit versteckter Navigation 15 % länger als mit der Mischform und wurden als schwerer empfunden (2,6 gegen 2,1 bei sichtbarer Navigation, Skala 1 bis 7). Ursachen: geringe Auffälligkeit, schwacher „Informationsduft“, zusätzlicher Aufwand. | [NN/g: Hamburger-Menüs](https://www.nngroup.com/articles/hamburger-menus/) | Unsere Szene versteckt 12 Ziele hinter unbeschrifteten Möbeln (siehe 2). Das ist die stärkste Ursache für „ich weiß nicht, wohin“. |
| 2 | **Bis vier Hauptziele: sichtbar zeigen.** Bei mehr als vier darf man einiges verstecken, muss das aber durch Verweise im Inhalt ausgleichen. „Mobile first“ heißt nicht „nur mobil“. | ebenda | Die Leiste unten zeigt nur zwei Ziele (Start, Konto). Es ist Platz für zwei weitere. |
| 3 | **Eine Leiste unten hat drei bis fünf gleichwertige Ziele**, die auf allen Seiten gleich bleiben. | [Android: Navigation bar](https://developer.android.com/develop/ui/compose/components/navigation-bar) | Fünf Plätze (vier Ziele plus der Berührungs-Knopf in der Mitte) sind im Rahmen. |
| 4 | **Hauptnavigation nicht verstecken; Gesten ergänzen, ersetzen nicht.** Eine Leiste unten zeigt, wo man ist; Hamburger-Menüs sind nur für Nebensächliches. Ein Beispiel aus dem Artikel: Redbooth wechselte vom Hamburger-Menü zur Leiste unten und hatte mehr Sitzungen. Wesentliche Funktionen müssen ohne Geste gehen. | [Smashing Magazine: Basic Patterns for Mobile Navigation](https://smashingmagazine.com/2017/05/basic-patterns-mobile-navigation) | Wischen zwischen den Räumen ist ein hübsches Extra, aber nie der einzige Weg. (Der Raumwechsler „Wohnzimmer / Küche“ ist schon da.) |
| 5 | **Schrittweise einblenden:** Nur zeigen, was man häufig braucht; Seltenes eine Ebene tiefer; **höchstens zwei Ebenen**; den Weg dorthin klar beschriften; mehrere Wege zum selben Ziel vermeiden oder jeden klar beschriften; Entscheidungen testen, nicht nur Zugriffszahlen glauben. | [NN/g: Progressive Disclosure](https://www.nngroup.com/articles/progressive-disclosure/) | Die Startseite soll „heute Wichtiges“ zeigen, der Rest liegt in zwei Bereichen. Das Konto mit zwölf gleich großen Kacheln braucht Gruppen. |
| 6 | **Symbole brauchen immer eine sichtbare Beschriftung.** Nur wenige Symbole versteht jeder (Haus, Lupe, Drucken); wer ein Symbol nicht in fünf Sekunden erkennt, versteht es vermutlich nicht. | [NN/g: Icon Usability](https://www.nngroup.com/articles/icon-usability/) | Gezeichnete Möbel sind Symbole ohne Text. Sie brauchen Namensschilder. |
| 7 | **„Mystery-Meat-Navigation“:** Ziele, deren Ziel man erst durch Berühren erfährt, gelten als Gegenbeispiel. | [Wikipedia: Mystery meat navigation](https://en.wikipedia.org/wiki/Mystery_meat_navigation) (Nebenquelle) | Dasselbe wie 1 und 6, hier als Name für das Problem. |
| 8 | **Versteckte Gesten sind schlecht zu entdecken, schlecht zu merken und lösen sich versehentlich aus** (Nielsen und Norman zum iPad, 2010). Norman: Ein „Signifier“ muss zeigen, dass es eine Handlung gibt. | [Zusammenfassung bei ignorethecode.net](https://ignorethecode.net/blog/2010/05/30/nielsen_and_norman_on_gestures/) (Nebenquelle) | Jedes antippbare Möbel braucht ein sichtbares Zeichen, dass man tippen kann. |
| 9 | **Hub-and-Spoke** (eine Startseite als Verteiler, jeder Bereich ist ein „Speiche“) passt zu vielen unabhängigen Bereichen; die Schwäche: Bereiche verlinken sich schlecht untereinander, deshalb braucht man Abkürzungen für häufige Wege. | [Pattern Playground: Hub and spoke](https://pattern-playground.onrender.com/patterns/hub-and-spoke) (Nebenquelle) | Genau unsere Lage: viele Bereiche. Die Startseite wird zum Verteiler mit Abkürzungen („Heute“-Streifen). |
| 10 | **Einführung im Moment des Bedarfs statt vorab.** Lange Einführungen am Anfang muss man sich merken; Hinweise an der Stelle, wo man sie braucht, wirken besser. Beides zu mischen ist üblich. | [UX Planet: Best practices for onboarding](https://uxplanet.org/best-practices-for-onboarding-92f3a9f0b21a) (Nebenquelle) | Der Rundgang bleibt, aber die Navigation muss ohne ihn verständlich sein; dazu einmalige Hinweise an Ort und Stelle. |
| 11 | **Die Zahl der Menüpunkte hängt von mehreren Faktoren ab; „sieben“ ist ein Mythos.** Flache Strukturen sind leichter zu entdecken, überfordern aber bei vielen ungleichartigen Wahlmöglichkeiten; tiefe Strukturen verirren. | [NN/g: Navigation](https://www.nngroup.com/topic/navigation/all/) (nur Themenseite, Details nicht geprüft) | Keine feste Zahl anstreben, sondern gleichartige Dinge gruppieren und beschriften; Gruppen mit Menschen testen (Karten sortieren). |

Wichtige Einschränkung (NN/g): Man ist nicht die Nutzerin oder der Nutzer. Welche Anordnung gut ist, soll mit echten Personen geprüft werden. Bei uns sind das zwei Personen, die die App täglich nutzen: Das macht Aufgabentests klein und schnell, aber auch einseitig; die Ergebnisse sind Hinweise, keine Statistik.

## 2. Bestandsaufnahme (Stand `ed1a723`)

**Navigationsleiste:** Start, Berührungs-Knopf (Mitte), Konto. Das sind zwei Ziele.

**Startseite als Szene („Dämmerlicht“), zwei Räume, nur durch Möbel bedienbar:**

| Raum | Antippbare Möbel | Ziele |
|---|---|---|
| Wohnzimmer | zwei Lampen, Regal, Sessel, Pflanze, Sparschwein, Bilderrahmen, Vogel, Abreißkalender, Tür | Stimmung (zwei Lampen, ein Ziel), Quiz, Haustier, Streak, Punkte, Erinnerungen, Wochenrückblick, Countdown, Küche |
| Küche | Kühlschrank, Ideenglas, Tisch mit Geschenk, Spielbrett, Tür | Frage des Tages, Listen, Gutscheine, Minispiele, Wohnzimmer |

Das sind **12 fachliche Ziele** hinter **15 Möbeln** (zwei davon Türen), **ohne Beschriftung**; nur die Türen tragen ein Schild („Küche“). Wo etwas liegt, muss man sich merken (Erkennen statt Erinnern fällt weg). Dazu Berührung über den Knopf und die Stimmung über zwei Lampen mit einem Link zum Stimmungsverlauf.

**Alternative „Liste“** (Konto > Darstellung > Startseite): zwölf gleich gewichtete Zeilen ohne Gruppen und ohne Überschriften; die Einstellung selbst ist versteckt.

**Konto:** zwölf gleich große Kacheln (Profil, Paar, Darstellung, Widgets, Mitteilungen, Sicherheit, Eigene Quizze, Gutscheine im Web, Erinnerungen, Daten und Speicher, Verbindung, Über). Davon gehören Eigene Quizze, Gutscheine im Web und Erinnerungen (Fotoquelle) fachlich zu Bereichen der Szene.

**Mehrere Wege zum selben Ziel:** Gutscheine (Tisch, Konto > Gutscheine im Web, Meldung), Erinnerungen (Bilderrahmen, Konto > Erinnerungen, Meldung zur Fotoquelle), Stimmungsverlauf (nur über ein Blatt der Lampe), Spielverlauf (nur in den Spielen).

**Tiefe:** Punkte hat vier Unterseiten, die Spiele haben Übersicht, Brett und Verlauf, die Erinnerungen haben Zeitleiste, Foto und Einstellungen, und Unterseiten des Kontos öffnen weitere Blätter. Wie tief jeder Weg wirklich ist, zählt Schritt 5; die Szene selbst ist Ebene eins mit 12 Zielen.

**Hinweise, was gerade ansteht:** verteilt (pulsierender Punkt am Kühlschrankzettel, Vogel mit Brief, Lampen, Spiel-Hinweiskarte, welkende Pflanze). Es gibt keine Stelle, die sagt: „Das ist heute offen.“

## 3. Diagnose

1. **Entdeckbarkeit:** 12 Ziele sind Mystery-Meat (1, 6, 7, 8). Wer das Bild nicht kennt, probiert alle Möbel durch.
2. **Keine Priorisierung:** Alles hat dasselbe Gewicht; was jetzt ansteht (offene Frage, Spiel, hungriges Tier), geht im Bild unter (5, 9).
3. **Dünne Leiste, dicker Verteiler:** Zwei von zwölf Zielen sind sichtbar; die Leiste hätte Platz für zwei weitere (2, 3).
4. **Das Konto ist eine Abstellkammer:** Gleich große Kacheln für Dinge ganz verschiedener Wichtigkeit; Feature-Einstellungen liegen fern vom Feature (5).
5. **Listen ohne Gruppen** machen die Alternative zur Szene nicht übersichtlicher (11).

Was gut ist und bleiben soll: die Szene als Marken- und Wohlfühlmerkmal („jedes Möbelstück ist eine Funktion“), der sichtbare Raumwechsler, die Berührung immer in Reichweite, Meldungen, die auf die passende Seite führen (seit `4614893`).

## 4. Leitplanken für die Umsetzung

- Die Szene bleibt; sie wird lesbar gemacht, nicht ersetzt.
- Jedes Hauptziel ist ohne Raten sichtbar und beschriftet; Gesten sind Zugabe.
- Höchstens zwei Ebenen unter der Leiste; Gruppen mit klaren Namen, die sich nicht gleichen (Wörter nicht doppelt verwenden).
- Eine Abkürzung (Möbel, Meldung, Widget) darf es geben, trägt aber denselben Namen wie das Ziel.
- Projektregeln gelten weiter: nichts Blinkendes, keine Überblendungen oder Aufheller, „Weniger Bewegung“ beachten, Tippflächen mindestens 48 dp, jedes Objekt mit Bildschirmleser-Text, alle Texte in de und en, Entwurf in Claude Design (hell und dunkel) vor jeder sichtbaren Änderung.
- Es gibt keine Analyse-Dienste; gemessen wird mit Aufgabentests (siehe 6), nie mit Nutzungszählern.

## 5. Plan

Stand: Der Entwurf für die Schritte 1 bis 4 liegt im Canvas (Abschnitte „Navigation: Zuhause lesbar machen“ und „Navigation: Verteiler-Seiten, Erinnerungen und Konto“, hell und dunkel, auf den echten Szenenbildern der App). Die Ausgangsmessung (früherer Schritt 0) entfällt auf Wunsch; stattdessen gibt der Entwurf selbst die Fragen an dich vor (Notiz „Fragen an dich“ im Canvas). Umgesetzt wird erst nach Freigabe des Entwurfs. Aufwand: S (Stunden), M (ein bis zwei Tage), L (mehr).

**Umsetzungsstand:** Schritt 1 und 2 sind gebaut (APK 21), Schritt 3 auch (APK 23), 4 bis 7 stehen aus. Zu Schritt 3: „Zurück“ führt von einer Seite, die man über einen Verteiler geöffnet hat, zum Verteiler (nicht mehr immer zur Startseite); jede Seite leuchtet den Platz der Leiste an, zu dem ihr Inhalt gehört. Die Zeile „Streak“ im Verteiler öffnet die Streak-Karte auf der Startseite (es gibt keine eigene Streak-Seite), „Spielverlauf“ öffnet den Verlauf der Minispiele, das Zahnrad die Fotoquelle in den Erinnerungen (dort lag sie schon; der Umzug aus Konto folgt in Schritt 4). Auf Englisch heißt der Platz „You two“. Die Beschriftungen der Leiste schrumpfen bei großer Systemschrift, damit „Erinnerungen“ nicht abgeschnitten wird. Abweichungen vom Plan: Die Szene schrumpft nicht pauschal um 12 %, sondern gibt nur so viel Höhe her, wie die Heute-Karte braucht (`topInset`: 76 dp mit Karte, 16 dp ohne; auf hohen Telefonen schrumpft nichts). In der Szene entfällt die Datumszeile der Begrüßung. Die Heute-Karte erscheint nur auf der Szene, nicht in der Listenansicht der Startseite.

**Schritt 1: Szene lesbar machen (M).**
- Namensschilder an allen Möbeln (Stimmung Du und Ben, Streak, Quiz, Haustier, Punkte, Erinnerungen, Rückblick, Countdown; in der Küche Frage des Tages, Listen, Spiele, Gutscheine) **als roher Text ohne Rahmen** mit hellem (im Dunkeln dunklem) Saum für die Lesbarkeit, ohne Animation. Sie gehören zur Tippfläche des Möbels (mindestens 48 dp), eigener Bildschirmleser-Text entfällt (die Möbel haben ihn schon). **Ein Schild verschwindet einzeln und sofort (ohne Überblendung), sobald man das Möbel einmal benutzt hat**; welche schon weg sind, merkt sich das Gerät (`SessionStore`, wird beim Abmelden gelöscht). Unter Konto > Darstellung: Schalter „Schilder in den Räumen“ (Standard an) und „Schilder wieder zeigen“ (zählt, wie viele ausgeblendet sind). Der Entwurf zeigt auch den ruhigeren Stand nach ein paar Tagen.
- Der Raumwechsler zeigt **beide Räume mit Namen** (heute ist die Küche nur ein Symbol) und einen kleinen Punkt am anderen Raum, wenn dort etwas offen ist.
- Die Szene schrumpft oben um etwa 12 %, damit Platz für die Heute-Karte und den Raumwechsler bleibt (so schrumpft sie auf kleinen Geräten ohnehin).
- Ein „Alles“-Knopf, wie ihn der erste Planentwurf vorsah, **entfällt**: „Ihr zwei“ und „Erinnerungen“ (Schritt 3) übernehmen das dauerhaft sichtbar, und es gibt nur einen Weg zum Verteiler.

**Schritt 2: „Heute“-Karte (M).** Eine Karte unter der Begrüßung zeigt das Wichtigste, was gerade offen ist (Symbol, Titel, eine Zeile); rechts ein Feld „+2“ für die übrigen, das das Blatt „Heute offen“ öffnet (alle Einträge mit je einer Handlungstaste, mindestens 48 dp). Rangfolge: (1) Spiel: Einladung oder „du bist dran“, (2) Frage des Tages offen, (3) Haustier hungrig, traurig oder weg, (4) Streak welkt, (5) neuer Wochenrückblick, (6) Gutschein wartet auf dich, (7) Countdown heute oder morgen. Tippen führt auf dieselben Ziele wie die Meldungen (`PushHandler.openFor`, `WidgetTarget`). Ist nichts offen, steht eine ruhige Zeile („Heute ist alles erledigt“). Abschaltbar unter Darstellung („Heute-Karte“). Die Daten kennt die App bereits (`RoomState.dailyOpen`, `reviewNew`, Streak, Haustier-Status, Spiele über `/games`, Gutscheine über BonBon); ein Backend ist nicht nötig.

**Schritt 3: Leiste mit fünf Plätzen und zwei Verteiler-Seiten (M bis L).** Leiste: **Zuhause** | **Ihr zwei** | **Berühren** (Herz-Knopf in der Mitte, jetzt mit Beschriftung) | **Erinnerungen** | **Konto**.
- **Ihr zwei** gruppiert, was man gemeinsam tut: *Täglich* (Frage des Tages, Streak, Haustier; die Stimmung bleibt nur über die Lampen erreichbar), *Spielen* (Quiz, Minispiele), *Planen* (Listen, Countdown), *Belohnen* (Punkte und Shop, Gutscheine). Jede Zeile mit Untertitel und Kennzeichen für Offenes (Zeilen wie in `RoomList`, wiederverwendbar).
- **Erinnerungen**: Fotos und Zeitleiste groß oben (mit dem Zahnrad für die Fotoquelle, das aus dem Konto hierher zieht), darunter *Rückblicke* (Wochenrückblick, Stimmungsverlauf, Spielverlauf).
- Die Möbel bleiben Abkürzungen mit denselben Namen. Meldungen, Widgets und Möbel führen weiter auf die Seite des Ziels; „Zurück“ führt wie bisher zuerst nach „Zuhause“.
- „Ihr zwei“ (statt „Zusammen“) und „Erinnerungen“ sind entschieden.

**Schritt 4: Konto aufräumen (S bis M).** Statt zwölf gleicher Kacheln drei Gruppen: *Wir* (Profil, Paar), *App* (Darstellung, Mitteilungen, Widgets), *Konto und Daten* (Sicherheit, Daten und Speicher, Verbindung, Über). „Eigene Quizze“ zieht auf die Quiz-Seite, „Gutscheine im Web“ auf die Gutschein-Seite, die Fotoquelle zu den Erinnerungen.

**Schritt 5: Tiefe und Doppelwege prüfen (S).** Alle Seiten höchstens zwei Ebenen unter der Leiste (Punkte: Shop, Angebot, Regeln und Wiedergutmachung als Reiter auf einer Seite statt vier Unterseiten, falls sie sich als zu tief erweisen). Mehrfachwege gleich benennen; Seiten-Titel passend zu den Namen der Leiste.

**Schritt 6: Hinweis im Moment des Bedarfs (S).** Statt neuer Einführungsschritte eine einmalige, schließbare Hinweiskarte beim ersten Öffnen von „Zuhause“ („Tippe auf ein Möbel. Sein Name verschwindet, sobald du es benutzt hast. Alles Weitere findest du unter Ihr zwei und Erinnerungen.“), ohne Animation, nie wiederholt.

**Schritt 7: Selbst prüfen (S).** Nach dem Bau mit der Debug-APK die Aufgaben „Finde den Spielverlauf“, „Beantworte die Frage des Tages“, „Schenke Punkte“, „Öffne den Wochenrückblick“, „Stelle die Streak-Erinnerung ein“ durchgehen; Ziel: jede Aufgabe in höchstens drei Tippern von der Leiste aus. Es gibt keine Analyse-Dienste, gemessen wird von Hand.

### Zusammenfassung der Wirkung (Ziele, noch nicht gemessen)

| | heute | Ziel |
|---|---|---|
| Sichtbare Hauptziele | 2 (+ Berührung) | 4 (+ Berührung), alle beschriftet |
| Beschriftete Ziele in der Szene | nur die Türen | alle 15 Möbel |
| „Was ist offen?“ | verteilt, nur durch Probieren | eine Karte oben, „+n“ für den Rest |
| Konto | 12 gleiche Kacheln | 3 Gruppen, fachliche Einstellungen beim Feature |
| Seiten-Tiefe unter der Leiste | je Bereich verschieden (Schritt 5 zählt) | höchstens 2 |

## 6. Risiken und offene Entscheidungen

- **Charme gegen Klarheit:** Schilder können die Szene überladen. Gegenmittel: kleine Schilder, abschaltbar; Prüfung im Entwurf in hell und dunkel; bei Bedarf kleiner oder nur beim ersten Mal.
- **Gewohnheit:** Alle Möbel bleiben an ihrem Platz und bekommen nur Schilder; neu ist nur, was dazukommt (Karte, Leiste, Verteiler).
- **Breite der Leiste:** „Erinnerungen“ ist das längste Wort in einem Fünftel der Breite (etwa 78 dp); bei großer Systemschrift muss es kürzen oder umbrechen dürfen, ohne dass das Symbol seine Beschriftung verliert (zu prüfen im Render-Prüfstand mit Schriftgrad 1,3 und 2,0).
- **Raum oben:** Karte und Raumwechsler stehlen Höhe; auf sehr kleinen Geräten wird die Szene entsprechend kleiner. Prüfen mit dem Render-Prüfstand in 360 × 640 dp.
- **Kein Test mit echten Personen vorab:** Die Ausgangsmessung entfällt; das Risiko tragen Entwurf und Rückmeldung nach der ersten APK.

Entschieden (deine Antworten): Schilder als reiner Text, die einzeln verschwinden; „Ihr zwei“ statt „Zusammen“; die Heute-Karte mit „+n“ bleibt; die Stimmung nur über die Lampen.

## 7. Quellen

- [NN/g: Hamburger Menus and Hidden Navigation Hurt UX Metrics](https://www.nngroup.com/articles/hamburger-menus/)
- [NN/g: Progressive Disclosure](https://www.nngroup.com/articles/progressive-disclosure/)
- [NN/g: Icon Usability](https://www.nngroup.com/articles/icon-usability/)
- [NN/g: Themenseite Navigation](https://www.nngroup.com/topic/navigation/all/)
- [Android Developers: Navigation bar (Compose)](https://developer.android.com/develop/ui/compose/components/navigation-bar)
- [Smashing Magazine: Basic Patterns for Mobile Navigation](https://smashingmagazine.com/2017/05/basic-patterns-mobile-navigation)
- [Pattern Playground: Hub and spoke](https://pattern-playground.onrender.com/patterns/hub-and-spoke) (Nebenquelle)
- [ignorethecode.net: Nielsen and Norman on Gestures](https://ignorethecode.net/blog/2010/05/30/nielsen_and_norman_on_gestures/) (Nebenquelle)
- [Wikipedia: Mystery meat navigation](https://en.wikipedia.org/wiki/Mystery_meat_navigation) (Nebenquelle)
- [UX Planet: Best practices for onboarding](https://uxplanet.org/best-practices-for-onboarding-92f3a9f0b21a) (Nebenquelle)
