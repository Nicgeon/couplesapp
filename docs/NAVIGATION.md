# Übersicht und Navigation: Recherche und Plan

Stand: 2026-11-01. Anlass: Die App fühlt sich überfüllt an, und auf der Startseite findet man schwer, wohin man muss, wenn man es nicht schon weiß. Dieses Dokument fasst die Recherche zusammen, zählt nach, was die App heute anbietet, und leitet einen Plan ab. Der Plan steht auch kurz als Punkt 19 in der `ROADMAP.md`; umgesetzt ist noch nichts (jede sichtbare Änderung beginnt laut Arbeitsweise mit einem Entwurf in Claude Design).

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

Reihenfolge nach Nutzen je Aufwand. Jeder Schritt ist für sich auslieferbar. Aufwand: S (Stunden), M (ein bis zwei Tage), L (mehr).

**Schritt 0: Ausgangsmessung (S, ohne Code).** Zehn Aufgaben mit der heutigen APK, von dir und deinem Partner jeweils einzeln, laut denkend, mit Stoppuhr (Beispiele: „Beantworte die Frage des Tages“, „Schenke Punkte“, „Finde den Verlauf der Spiele“, „Öffne den Wochenrückblick“, „Stelle ein, wann die Streak-Erinnerung kommt“, „Füge ein Foto hinzu“, „Lege einen Countdown an“, „Löse einen Gutschein ein“, „Finde, wie ihr zuletzt gestimmt wart“, „Wechsle die Sprache“). Notiert wird: Zeit, Fehlversuche, Zögern. Das Ergebnis ist der Maßstab für alle weiteren Schritte und sagt, ob die Diagnose stimmt.

**Schritt 1: Szene lesbar machen (M, mit Entwurf).**
- Namensschilder an den Möbeln („Quiz“, „Haustier“, „Streak“, „Punkte“, „Erinnerungen“, „Rückblick“, „Countdown“, „Frage des Tages“, „Listen“, „Gutscheine“, „Spiele“): kleine Schilder in der Schriftart der App, ohne Animation, Standard an, abschaltbar unter Konto > Darstellung („Beschriftungen in den Räumen“). Entscheidung 2 unten.
- Verteiler „Alles“ im Raumwechsler: eine Schaltfläche neben „Wohnzimmer / Küche“, die ein Blatt mit allen Zielen öffnet, in Gruppen (siehe Schritt 3) und mit Kennzeichen für Offenes. Das ist der Ersatz für „Liste“ und macht die Alternative zur Szene überflüssig (die Einstellung „Startseite: Liste“ bleibt).
- Der Raumwechsler zeigt ein kleines Zeichen, wenn im anderen Raum etwas offen ist (zum Beispiel die Frage des Tages in der Küche).

**Schritt 2: „Heute“-Streifen (M, mit Entwurf).** Eine schmale Zeile über der Szene mit höchstens drei Karten, in fester Rangfolge, nur was jetzt offen ist: (1) Spiel: Einladung oder „du bist dran“, (2) Frage des Tages offen, (3) Haustier hungrig oder traurig oder weg, (4) Streak welkt, (5) neuer Wochenrückblick, (6) Gutschein wartet auf dich, (7) Countdown heute oder morgen. Tippen führt direkt dorthin (dieselben Ziele wie bei den Meldungen, `WidgetTarget`). Ist nichts offen, zeigt der Streifen eine ruhige Zeile statt Leere („Heute ist alles erledigt“) oder nichts, mit eigener Prüfung im Entwurf. Die Daten kennt die App bereits (`RoomState.dailyOpen`, `reviewNew`, Streak, Haustier-Status, Spiele über `/games`, Gutscheine über BonBon); ein Backend ist dafür nicht nötig, ein gebündelter Abruf wäre nur eine spätere Optimierung.

**Schritt 3: Leiste mit fünf Plätzen und zwei Verteiler-Seiten (M bis L, mit Entwurf).**

Leiste: **Zuhause** (die Szene mit „Heute“) | **Zusammen** | **Berührung** (Knopf in der Mitte, wie heute) | **Erinnerungen** | **Konto**.

- **Zusammen** gruppiert, was man gemeinsam tut: *Täglich* (Frage des Tages, Haustier), *Spielen* (Quiz, Minispiele), *Planen* (Listen, Countdown), *Belohnen* (Punkte und Shop, Gutscheine). Jede Zeile mit Untertitel und Kennzeichen für Offenes (dieselbe Zeile wie heute in `RoomList`, also wiederverwendbar).
- **Erinnerungen** gruppiert, was zurückschaut: Fotos und Zeitleiste, Wochenrückblick, Stimmungsverlauf, Spielverlauf.
- Die Möbel bleiben als Abkürzungen mit denselben Namen. Meldungen, Widgets und Abkürzungen führen weiter auf die Seite des Ziels; die Seite wird von dort mit „Zurück“ wieder verlassen, wie bisher.
- Namen und Zuordnung sind Entwürfe: Sie werden vor dem Bauen mit einer Kartensortierung geprüft (Schritt 0 enthält dafür fünf Karten-Aufgaben: „Wo würdest du X suchen?“).

**Schritt 4: Konto aufräumen (S bis M, mit Entwurf).** Zwölf Kacheln werden zu Gruppen mit Überschriften: *Wir* (Profil, Paar), *App* (Darstellung, Mitteilungen, Widgets), *Konto* (Sicherheit, Daten und Speicher, Verbindung, Über). Fachliche Einstellungen ziehen zu ihrem Feature: Eigene Quizze in die Quiz-Seite, Fotoquelle in die Erinnerungen (Zahnrad existiert schon), „Gutscheine im Web“ in die Gutschein-Seite.

**Schritt 5: Tiefe und Doppelwege prüfen (S).** Alle Seiten höchstens zwei Ebenen unter der Leiste (Punkte: Shop, Angebot, Regeln und Wiedergutmachung als Reiter auf einer Seite statt vier Unterseiten, falls Schritt 0 Verirren zeigt). Mehrfachwege gleich benennen. Die Seiten-Titel ändern sich passend zu den Namen der Leiste.

**Schritt 6: Hinweise im Moment des Bedarfs (S).** Statt neuer Einführungsschritte einmalige, wegklickbare Hinweiskarten an der Stelle: beim ersten Öffnen von „Zuhause“ („Tippe auf ein Möbel oder auf Alles“), beim ersten Offensein von „Heute“. Keine Animation, nicht wiederholt.

**Schritt 7: Nachmessen (S).** Dieselben zehn Aufgaben mit der neuen APK. Erfolg heißt: weniger Zeit und weniger Fehlversuche je Aufgabe, und alle Aufgaben in höchstens drei Tippern von der Leiste aus (Ziel; die Ausgangsmessung zeigt, wo wir heute stehen).

### Zusammenfassung der Wirkung (Ziele, noch nicht gemessen)

| | heute | Ziel |
|---|---|---|
| Sichtbare Hauptziele | 2 (+ Berührung) | 4 (+ Berührung) |
| Beschriftete Ziele in der Szene | nur die Türen | alle 15 Möbel |
| „Was ist offen?“ | verteilt, nur durch Probieren | eine Zeile oben, höchstens drei Karten |
| Konto | 12 gleiche Kacheln | 3 Gruppen, fachliche Einstellungen beim Feature |
| Seiten-Tiefe unter der Leiste | je Bereich verschieden (Schritt 5 zählt) | höchstens 2 |

## 6. Risiken und offene Entscheidungen

- **Charme gegen Klarheit:** Schilder können die Szene überladen. Gegenmittel: kleine Schilder, abschaltbar, Prüfung im Entwurf in hell, dunkel, Abend und mit großer Schrift.
- **Gewohnheit:** Wer die Möbel schon kennt, soll nichts neu lernen müssen; deshalb bleiben alle Möbel an ihrem Platz und bekommen nur Schilder.
- **Benennung:** „Zusammen“ und „Erinnerungen“ sind Arbeitstitel. Alternativen: „Gemeinsam“, „Ihr zwei“, „Rückblick“. Wird mit Schritt 0 geprüft.
- **Zu viele Karten im Streifen:** höchstens drei, feste Rangfolge, nie blinkend.
- **Test mit zwei Personen:** liefert Hinweise, keine Statistik; auf Auffälligkeiten achten, nicht auf Mittelwerte.

Entscheidungen, die ich von dir brauche (Vorschlag in Klammern):
1. Richtung: Szene bleibt, Leiste wächst auf fünf Plätze, „Heute“ und „Alles“ kommen dazu (**ja**).
2. Namensschilder in der Szene standardmäßig an (**ja, abschaltbar**).
3. Ausgangsmessung (Schritt 0) vor dem Entwurf, mit dir und deinem Partner (**ja, 15 Minuten**).
4. Reihenfolge: 0, 1, 2, dann 3 und 4 zusammen, zum Schluss 5 bis 7 (**so**).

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
