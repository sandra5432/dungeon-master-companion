# Pardur als Worldbuilding-Plattform

**Konzeptstand 21. Dezember 2026 · Entscheidungsgrundlage für Desktop und Mobil**

Pardur soll das Erfinden, Schreiben und gemeinsame Erkunden von Homebrew-Welten erleichtern. Ein Satz kann der Anfang eines Ortes sein. Wer „Schloss Flint“ im Text markiert, kann den Artikel anlegen und sofort weiterschreiben. Später führen Karte, Chronik und Wiki zur selben Geschichte.

**Rahmen für den ersten Ausbau**
Die vorhandene Datenbankstruktur bleibt unverändert. Keine neuen Tabellen, Spalten, Migrationen oder Umschreibungen des Datenbestands. Bestehende Inhalte und Berechtigungen bleiben gültig. Pardur selbst nutzt keine KI. Inhalte aus ChatGPT kommen über MCP. Die Entwürfe verwenden Beispieldaten und zeigen auch langfristige Wünsche.

## 1. Was als Entwurf gilt

Bei Unterschieden zwischen Bild, Demo und späterer Entscheidung gilt die spätere Entscheidung. Die HTML-Dateien sind getrennte Versuche. Angaben wie Rollen, Verknüpfungen und Speichererfolg in den Demos sind keine Nachweise für das Backend.

| Bereich | Referenz | Maßgebliche Entscheidung |
|---|---|---|
| Startseite | [Marktplatz](Pardur-Marktplatz.html) | Globaler Katalog und kompakte Preisliste |
| Welt | [Dashboard](Pardur-Dashboard-Entwurf.png) | Gesamte Karte und zuletzt angelegte Inhalte |
| Wiki | [Schieferblau](Pardur-Atherna-Schieferblau.html) · [Editor](Pardur-Atherna-Editor.html) | Artikel im Mittelpunkt, links Variante C, rechts mitlaufendes Inhaltsverzeichnis |
| Chronik | [Variante B](Pardur-Chronik-B.html) | Erzählende Ansicht mit überlappenden Epochen |
| Karte | [Interaktive Karte](Pardur-Karte.html) | Erkunden und Bearbeiten getrennt |
| Ideen | [Ideenboard](Pardur-Ideenboard.html) | Pinnwand und Statusansicht, kompakte Detailaktionen |

Die Links beziehen sich auf das lokale Entwurfspaket. Dort liegen auch [die drei Varianten der Wiki-Navigation](Pardur-Wiki-Varianten.png), die [mobile Wiki-Studie](Pardur-Wiki-Leseansicht-Mobile.png), die [Pinnwand](Pardur-Ideenboard.png) und die Marktplatzansichten für [Desktop](Pardur-Marktplatz-1440-catalog.png) und [Handy](Pardur-Marktplatz-390-catalog.png). Frühere Grafiken illustrieren die Gestaltung. Sie zeigen teilweise ältere Entscheidungen.

## 2. Gemeinsame Bedienung

- Pardur öffnet wie bisher den Marktplatz. Im globalen Header stehen Welten, Ideenboard und Marktplatz. Nur „Welten“ wechselt die Welt. Der Weltname ist eine Überschrift ohne Dropdown.
- Innerhalb einer Welt führt eine zweite Leiste zu Übersicht, Wiki, Chronik und Karte. Beide Leisten bleiben beim Scrollen sichtbar. Mobil liegt die Welt-Navigation unten. Globale Ziele bleiben auch auf der Karte erreichbar. Im expliziten Karten-Vollbild dürfen die Werkzeuge ausblenden.
- Beide Ebenen sind am Inhalt ausgerichtet. Schieferblau B trennt sie durch unterschiedliche Flächen und eine ruhige Markierung des aktiven Bereichs. Alle Welten teilen denselben Stil.
- Dunkler Modus mit schieferblauer Navigation, tiefblauer Lesefläche und mintfarbenen Aktionen. Heller Modus mit warmen, dezenten Pergamenttönen und dunkler Schrift. Der helle Modus hat noch keinen verabschiedeten Bildentwurf.
- Serifenschrift ausschließlich für Überschriften. Fließtext, Menüs und Formulare verwenden eine serifenlose Schrift. Absatztext mit 1 rem, 160 % Zeilenhöhe, 1 rem Abstand danach. Höchstens 75 ch als CSS-Grenze. Die tatsächliche Lesespalte mit der gewählten Schrift auf ungefähr 75 Zeichen oder weniger prüfen. 75 ch garantiert keine feste Zeichenzahl.
- Wenige Rahmen und Trennlinien. Inhalte durch Schriftgröße, Gruppierung und Abstand strukturieren. Bei kleinen Displays bleiben Hauptaktionen erreichbar, ohne Text oder fokussierte Felder zu überdecken.
- Jede Suche bleibt auf ihren Bereich begrenzt. Anmeldung im Dialog, Profil, Benutzerfarbe, Passwortwechsel und bestehende Sitzungsoptionen bleiben erhalten. Nutzer- und Weltverwaltung liegen zentral im Adminbereich. Nutzerverwaltung ausschließlich optisch modernisieren. Weltrechte, Rollen, MCP-Zugänge, Weltkonfiguration und Wiki-ZIP-Export erhalten.

## 3. Weltübersicht

Die ganze Weltkarte bekommt den größten Platz. Keine Verschiebung und kein Zoom im Dashboard. Nur Marker vom bestehenden Typ **Großer POI** sind sichtbar. Sie öffnen eine Vorschau mit Bild, Artikelanfang und Wiki-Link. „Karte öffnen“ führt zur vollständigen Karte.

Daneben stehen getrennt die zuletzt **angelegten** Wiki-Artikel und Ereignisse mit Autor und Erstellungszeit. Das Datum im Spiel ist eine eigene Angabe. Ein heute angelegtes Ereignis aus grauer Vorzeit gehört nach oben. Mobil folgen die Listen unter der Karte. Fehlende, deaktivierte oder unzugängliche Inhalte dürfen keine leeren Bedienelemente oder vertraulichen Vorschauen erzeugen.

## 4. Wiki als Schreib- und Leseraum

### Lesen und finden

Links bleibt die Artikelliste mit eigener Scrollfläche wie im Schieferblau-Entwurf. Unter der Suche stehen A–Z, Gruppierung nach Artikeltyp, Hierarchie nach Mutterartikel und Beziehungsgraph als kompakte Symbolleiste. Die zuletzt verwendete Ansicht merken. Typfilter erhalten. Mobil öffnet „Artikel“ die Liste. Ihre Auswahl schließt sie wieder.

Die Suche berücksichtigt Titel, Text sowie Attributnamen und Werte. Titeltreffer stehen zuerst. Am Desktop erscheint ein kurzer Ausschnitt mit markiertem Treffer, am Handy nur der Titel. Der Graph bietet eine weltweite und eine lokale Ansicht direkter Verbindungen. Keine zusätzliche Farbcodierung nach Beziehungstyp.

**Rechte Spalte von oben nach unten**

1. Kartenausschnitt nur bei passendem Marker. Ein Klick öffnet die vollständige Karte, zentriert den Marker und hebt ihn hervor.
2. Automatisches Inhaltsverzeichnis aus sichtbaren Markdown-Überschriften mit Hierarchie und aktivem Abschnitt. Es bleibt beim Lesen erreichbar. Beim Sprung muss die Überschrift unter beiden festen Leisten sichtbar sein. Mobil bleibt das Inhaltsverzeichnis aufklappbar erreichbar.
3. Optionale Eigenschaften mit frei benannten Attributen und Textwerten. Werte dürfen automatisch verlinken.
4. Bildergalerie inklusive im Text verwendeter Bilder. Die Reihenfolge ist per Drag & Drop änderbar.
5. **Verknüpfungen direkt sichtbar**, ohne aufklappbare Gruppen. Vorhandene Artikelverweise, Rückverweise, zugehörige Chronik-Ereignisse und lesbare verknüpfte Ideen unterscheiden. Keine zweite Mini-Chronik. Mobil folgen Zusatzinformationen unter dem Text.

### Schreiben

- Direkt im Artikel bearbeiten. Für den ersten Wurf genügen Markdown mit Werkzeugleiste und Vorschau. Visuelle Bearbeitung mit Umschalten bleibt Ziel. Markdown ist das dauerhafte Textformat.
- Titel im Kopfbereich, Artikeltyp direkt darunter. Welt als fester Kontext, übergeordneter Eintrag über eine Suche. Ein schneller neuer Artikel braucht nur die Eingabe eines Titels. Welt und ein gültiger Standardtyp müssen intern gesetzt werden.
- Vorlagen sind freiwillig und weltübergreifend. „Als Vorlage speichern“ übernimmt ausschließlich die Überschriften samt Ebenen. Keine Texte, Bilder oder Eigenschaften. Frei ergänzbare Attribute mit Textwerten können hinzugefügt, bearbeitet, entfernt und umsortiert werden.
- Bekannte Wiki-Titel verlinkt Pardur weiterhin automatisch. Zusätzlich öffnet @ eine Suche, die den gewählten Artikeltitel einsetzt. Unbekannte Wörter bleiben normaler Text. Nur eine bewusste Textmarkierung zeigt das Kontextmenü.
- „Erstellen“ legt den Artikel an, erhält Entwurf, Cursor und Scrollposition und lässt weiterschreiben. „Erstellen & öffnen“ bietet optional einen Seiteneditor. Vorhandene gleichnamige Artikel wiederverwenden. Eine Übersicht „Noch auszuarbeiten“ bleibt offen.
- Vorschau beim Überfahren oder mobilen Antippen mit Titel, Typ, optionalem Bild und formatiertem Anfang des ersten lesbaren Absatzes. „Mehr …“ öffnet den Artikel. Keine separate Kurzbeschreibung.
- Optionales Titelbild mit verschiebbarem Ausschnitt per Maus oder Finger. „Bild einfügen“ setzt ein Bild im Markdown an der Cursorposition ein. „+ Bild“ und „+ Eigenschaft“ ergänzen Inhalte in der Seitenleiste. Ein × direkt am Bild benennt beim Bestätigen das betroffene Bild und die Folgen für Titel und Text.
- Direkte gemeinsame Bearbeitung gemäß bisherigen Rechten. Keine Sperre, Live-Synchronisation oder Versionshistorie. Der letzte erfolgreiche Speichervorgang gewinnt. Vorhandene Spoilerregeln bleiben auf allen Ansichten wirksam.

## 5. Chronik

**Variante B** mit vertikalem Zeitstrahl, ruhiger Buchgestaltung und ausblendbaren Werkzeugen. Leere Zeiträume stauchen und als Zeitsprung kennzeichnen. Epochen haben einen Titel, automatisch zugeteilte und änderbare Farbe sowie zeitliche Grenzen. Ein gleichnamiger Wiki-Artikel verlinkt den Titel. Die Epochen selbst erhalten kein zusätzliches Bild und keinen Beschreibungstext.

- Epochen dürfen sich überschneiden. Parallele Farbbänder zeigen die Zeiträume. Ein Ereignis gehört automatisch zu allen passenden Epochen und erscheint nur einmal.
- Beim Einklappen bleiben Ereignisse sichtbar, die auch zu einer offenen Epoche gehören. Ein Hinweis nennt verborgene Epochen und bietet „Einblenden“ an. × schließt nur den Hinweis. Über „Epochen“ lassen sich Einträge jederzeit wieder einblenden.
- Zeitpunkte und Zeiträume mit Jahreszahlen oder freien Angaben wie „Vor sehr langer Zeit“. Auch freie Anfänge und Enden sind gewünscht. Die Reihenfolge ist bei freien Angaben per Drag & Drop bestimmbar. Die undatierte Ablage bleibt erhalten.
- Filter nach Typ, Tag und Charakter. Normalansicht mit höchstens 200 sichtbaren Zeichen einschließlich Auslassungszeichen. Kompaktansicht ohne Beschreibung. Klick öffnet einen großen Detaildialog, mobil bildschirmfüllend. Bearbeiten in einem separaten Dialog.
- Ereignisse mit Markdown, automatischen Wiki-Links, Bildern und optional mehreren bestehenden POIs. Ereignis im Detaildialog löschen. Epoche im Epocheneditor löschen. Beides mit Bestätigung. Beim Löschen einer Epoche bleiben sämtliche Ereignisse erhalten. Bestehende Deep Links erhalten.

## 6. Karte

Eine Karte pro Welt. Beim normalen Erkunden kann man zoomen, verschieben und das Vollbild nutzen. Bearbeitungswerkzeuge erscheinen erst im Bearbeitungsmodus. Neue Marker per Klick oder Tippen platzieren. Bestehende Marker dürfen Berechtigte bearbeiten, verschieben und entfernen.

- Durchsuchbare Markerliste mit Fokus auf den gewählten Ort. Nach Markertyp filtern, Namen unabhängig ein- und ausblenden. Bei geringer Vergrößerung kleine POIs und Beschriftungen automatisch zurücknehmen. Kein dauerhaft gespeicherter Zoom oder Kartenausschnitt.
- Desktop zeigt bei Hover die Artikelvorschau. Klick öffnet den verknüpften Wiki-Artikel. Mobil zeigt der erste Tipp die Vorschau mit „Artikel öffnen“. Kein zusätzliches Ereignisfenster am Marker.
- Bei der Anlage bestehende Wiki-Artikel suchen und deren Titel als Beschriftung übernehmen. Alternativ einen neuen Artikel erstellen. Symbole auswählbar machen. Darstellung, Gesinnung und Textoptionen erhalten.
- Raster, Maßstab, Hintergrundverwaltung und Distanzmessung bleiben. Temporäre Routen mit Zwischenpunkten summieren die Teilstrecken. Reisezeit aus Entfernung und Geschwindigkeit berechnen, etwa zu Fuß, zu Pferd oder mit eigenem Wert. Einheiten sichtbar machen. Keine Routenspeicherung.

## 7. Globales Ideenboard

Pinnwand mit optionalen Bildern und Textauszügen oder Statusansicht mit **Entwurf**, **In Arbeit** und **Vollendet**. Wechsel per Drag & Drop oder Statusauswahl. Tags, Weltfilter, „Nur meine“, Beliebtheit, neueste Ideen, Kompaktansicht, Votes, Kommentare, Aktivität, optionale Fristen mit Überfälligkeitsanzeige und Direktlinks erhalten.

Der Text steht im Vordergrund. Autor, Status und Votes in einer Zeile. Bearbeiten, Verknüpfen und Erstellen unter ⋯. Leere Verknüpfungsbereiche entfallen. Das Kommentarfeld wächst erst bei Bedarf. Sobald die Welt eindeutig feststeht, verlinken Beschreibung und Kommentare lesbare Wiki-Titel.

„Artikel erstellen“ und „Ereignis erstellen“ übernehmen auf ausdrückliche Auswahl Titel, Beschreibung und nach Möglichkeit Bilder. Die Idee bleibt mit ihrem Status bestehen. Bestehende Artikel können verknüpft werden. Rückverweise aus dem Wiki zeigen nur zugängliche Ideen. Die bisherige automatische Stub-Erstellung bei „Vollendet“ muss für den manuellen Ablauf abgelöst werden. Ein Statuswechsel allein soll keinen zweiten Artikel erzeugen.

## 8. Globaler Marktplatz

Startseite mit umschaltbarer Preisliste und bebildertem Katalog. Beide verwenden dieselben Such-, Filter- und Sortierwerte. Suche nach Namen und Tags. Für viele Tags ein Suchfeld mit Mehrfachauswahl und einzeln entfernbaren Chips. Wie bisher reicht mindestens ein ausgewählter Tag. Mindest- und Höchstpreis sowie Sortierung nach Name und Preis erhalten.

Ein Gegenstand hat einen festen Preis, Tags, optional ein Bild, Beschreibung, externen Link und Wiki-Bezüge. Keine örtliche Verfügbarkeit oder Bindung an eine Welt. Große Detailansicht, Bearbeiten ausschließlich dort. Anlegen, Ändern, Löschen und Markdown-Export wie bisher nur für Admins. Export umfasst alle Gegenstände unabhängig vom Filter.

**Idee zur späteren Prüfung**
Beim Einfügen einer URL könnten vorhandene Seitenmetadaten bearbeitbare Vorschläge liefern. Kein automatischer Abruf in der ersten Stufe. Vor einer Umsetzung Netzgrenzen, Weiterleitungen, Größenlimits, Herkunft und Nutzungsrechte klären. Die manuelle Eingabe bleibt möglich.

## 9. Machbarkeit mit unverändertem Schema

Statische Prüfung des Arbeitsstands. Keine Datenbankabfrage, Migration oder Laufzeitprüfung der Anwendung. Die folgenden Stufen unterscheiden sichtbare Gestaltung von dauerhafter Speicherung.

| Stufe | Bedeutung |
|---|---|
| A | Vorhandene Informationen reichen grundsätzlich. Anpassungen an Oberfläche, API oder Geschäftslogik möglich. |
| B | Ohne Schemaänderung denkbar, setzt einen geprüften Umgang mit Altinhalten oder eine noch offene Produktentscheidung voraus. |
| C | Keine passende dauerhafte Abbildung im geprüften Modell gefunden. In der ersten Stufe zurückstellen. |

| Wunsch | Stufe | Befund und Konsequenz |
|---|---|---|
| Navigation, Themes, Lesespalten, Dialoge, Filter, Listen | A | Vorhandene Inhalte anders darstellen. Anzeigepräferenzen lokal halten. Rechte nie allein aus sichtbaren Buttons ableiten. |
| Weltübersicht | A | WikiEntry und TimelineEvent haben createdAt. MapPoi hat Position und Typ. Neueste Einträge dürfen eine angepasste Abfrage benötigen. Den großen POI über den tatsächlichen Typ bestimmen, nicht über die dargestellte Symbolgröße. |
| Wiki, Inhaltsverzeichnis, @, Vorschau, lokale Graphansicht | A | WikiEntry hat Welt, Titel, Typ, parent und body. Vorhandene Titelverlinkung und Sichtbarkeitsregeln weiterverwenden. Vorlagen direkt aus einer zugänglichen Quelle ableiten ist möglich. |
| Gemeinsame Vorlagenbibliothek | C | Kein Vorlagenmodell. Eine nur im Browser gespeicherte Liste wäre gerätegebunden. Sie erfüllt keine gemeinsame weltübergreifende Bibliothek. |
| Attribute und Bildmetadaten | B | Geordnetes YAML-Frontmatter im vorhandenen Markdown-Text ist ein Vorschlag. Vorab Format, Längenlimit, Fehlerfälle, Wiki-Suche, Export und vollständige MCP-Updates prüfen. Keine automatische Umwandlung alter Texte. |
| Bilder im Wiki | A/B | WikiImage speichert Bild, Beschriftung und sortOrder. Umsortieren ist abbildbar. Inline-Referenzen über vorhandene Bild-IDs, Titelbildwahl und Ausschnitt brauchen eine Konvention. Erst den Artikel speichern, dann Bild-IDs zuordnen. Fehler dürfen den Textentwurf nicht vernichten. |
| Chronik mit freien Angaben und überlappenden Epochen | A | sequenceOrder bestimmt die Position. dateLabel und timeLabel sind Text. Epochen besitzen startPosition, endPosition, label und color. TimelineService.validateNoOverlap blockiert Überschneidungen. timeline.js ermittelt bisher in epochForEvent nur den ersten Treffer. Beide Stellen und die Berechtigungsprüfungen berücksichtigen. |
| Unabhängige Zeitgrenzen | B/C | Freie Positionen von Epochen sind abbildbar. Separate Beschriftungen beider Grenzen fehlen. Ereignisse haben nur eine eigene Position. Eine Anzeige „462–465“ als Text ersetzt kein auswertbares Intervall. timeLabel bleibt für bestehende Zeitangaben erhalten. |
| Ereignisbilder und mehrere POIs je Ereignis | C | Kein eigenes Ereignisbildmodell und keine Zuordnung mehrerer Marker. Markdown und Wiki-Verweise sind möglich. Eine belastbare Verknüpfung über IDs und die Übernahme von Bildern bleiben offen. |
| Kartenwerkzeuge und Wiki-Fokus | A/B | POI-Typen besitzen icon. Zoom, Filter, Messung und Reisezeit sind lokal berechenbar. Zuordnung über eindeutigen Titel in derselben Welt ist möglich. MapPoi besitzt keine Artikel-ID. Umbenennungen, mehrere gleichnamige Marker und abweichende Labels gesondert klären. |
| Ideen und Status | A | Idea ist seit V25 global. Status, Tags, Frist, Kommentare, Stimmen, Aktivität und IdeaImage bestehen. Welt aus eindeutigen Tags ableiten. Bei Mehrdeutigkeit für die Übernahme ein Ziel wählen. Keine willkürliche Zuordnung über den ersten Treffer. |
| Übernahme aus Ideen | A/B | Text und Titel über bestehende Erstellungswege übernehmen. Wiki-Bilder unter Beachtung der Rechte separat kopieren. Manuelle Übernahme und bisherigen Abschlussautomatismus in IdeaService und Tests abstimmen. |
| Dauerhafte Beziehungen zwischen Ideen, Wiki, Ereignissen und Waren | C | Keine allgemeinen Zuordnungstabellen im geprüften Modell. Ein bloßer Texttreffer belegt keine bewusst gesetzte Beziehung. Keine versteckten IDs in Tags oder Beschriftungen. |
| Markt und Beschreibung | A/B | Preis, Name, Tags und URL vorhanden. Item.description existiert. ItemService verwendet es bei leerer URL als Linkersatz. CreateItemRequest stellt kein separates Beschreibungsfeld bereit. Erst reine URL, Beschreibung, beide Werte und leere Werte mit Altbeispielen prüfen. |
| Produktbild | C | Item hat keinen eigenen Bildspeicher. Die Produktbilder im Entwurf sind Beispiele. Keine Umwidmung von URL oder Beschreibung als Binärspeicher. |
| ChatGPT und MCP | A/B | Bestehende Werkzeuge für Weltenliste, Wiki-Suche, Lesen, Erstellen, Ändern und Bildübernahme erhalten. Neue Metadaten müssen einen vollständigen Schreib- und Lesezyklus überstehen. Keine automatischen KI-Aufrufe aus Pardur. |

### Technische Entscheidungen vor dem Ausbau

- **Bestandsdaten zuerst.** Ohne Frontmatter bleibt ein Artikel unverändert lesbar. Ein möglicher neuer Kopf darf bestehende Markdown-Trennlinien nicht versehentlich als Metadaten interpretieren. Unbekannte Felder beim Bearbeiten erhalten. Beim Speichern über MCP keine Attribute oder Bildreferenzen verlieren.
- **Sichtbarkeit.** Zuerst Weltzugriff und Spoiler anwenden. Erst danach Ausschnitte, Titelvorschläge, Inhaltsverzeichnis, Treffer, Graphen, Rückverweise und Marker erzeugen. Das gilt auch für den Wechsel aus globalen Bereichen in eine Welt.
- **Zuordnung.** Beim Löschen einer Epoche keine Ereignisse ändern. Für überlappende Grenzen noch festlegen, wie exakt auf einer Grenze liegende Einträge behandelt werden. Für Zeitspannen, die mehrere Epochen berühren, ist die Schnittmenge ein Vorschlag.
- **MCP-Bilder.** Direkt aus dem Chat zum gewünschten Artikel übertragen und den Erfolg am Zielartikel überprüfen. Das Öffnen eines Widgets allein genügt nicht. Kein lokaler Umweg für bereits im Chat vorhandene Inhalte.
- **Ausdrücklich später oder offen.** Aliase, Übersicht unausgearbeiteter Artikel, verschachtelte Karten, politische Flächen, private Ideen, Nutzererwähnungen, Ideenerstellung aus markiertem Wiki-Text und automatisches Auslesen externer Seiten. Für Artikel ohne Titelbild ist die genaue Gestaltung offen.

## 10. Empfohlene Reihenfolge

1. **Bestehenden Stand sichern.** Vor der ersten Codeänderung vorhandene Änderungen und unversionierte Dateien prüfen. Private Entwürfe und Daten nicht pauschal aufnehmen. Commit und Push nur gemäß Freigabe und Projektregeln. Vor jedem Push den manuellen Smoke-Test auf isolierten lokalen Entwicklungsdaten bestätigen lassen.
2. **Gestaltung und Navigation.** Gemeinsame Schrift, Farben, feste Leisten und Dialoge auf Desktop und Mobil. Marktplatz als Einstieg, anschließend Weltübersicht. Bestehende Anmeldung, Admin- und Weltrechte unverändert prüfen.
3. **Wiki zuerst vertiefen.** Suche, Textmarkierung, schnelles Erstellen, Inhaltsverzeichnis und direkte Verknüpfungen. Parallel die offenen Speicherformate mit Kopien repräsentativer Texte erproben. Kein neues Format als Voraussetzung für alte Artikel.
4. **Chronik und Karte verbinden.** Überschneidungen, freie Reihenfolge und Sichtbarkeit gemeinsam testen. Danach Markerfokus, Vollbild und Messwerkzeuge.
5. **Globale Bereiche ausbauen.** Ideenboard und Marktplatz mit bestehendem Datenumfang. Bedingte Funktionen erst nach bestandenen Kompatibilitätsprüfungen freigeben. Nicht abbildbare Wünsche als getrennte spätere Entscheidung behandeln.

### Abnahmebeispiele

| Test | Erwartung |
|---|---|
| Neuer Artikel aus markiertem Begriff | Rückkehr zur selben Textstelle ohne Verlust des ungespeicherten Entwurfs. Unbekannte Wörter erzeugen keine Hinweise. |
| Suche nach Avenna | Ein passender Titel kommt vor Text- und Eigenschaftstreffern. Mobil erscheinen nur Titel. Keine versteckten Spoiler. |
| Langer Artikel auf schmalem Bildschirm | Beide Navigationsleisten und aufklappbares Inhaltsverzeichnis bleiben erreichbar. Sprungziele werden nicht verdeckt. |
| Epochen überlappen | Gemeinsames Ereignis bleibt beim Einklappen einer Epoche sichtbar. × schließt den Hinweis. Löschen der Epoche erhält alle Ereignisse. |
| Sehr lange Ereignisbeschreibung | Maximal 200 Zeichen in der Übersicht, kein Auszug im Kompaktmodus, vollständiger Text im Dialog. |
| Karte und Dashboard | Dashboard zeigt nur große POIs. Mobil führt ein Tipp zur Vorschau. Die Route addiert alle Teilstrecken und verschwindet nach Beenden. |
| Idee im Entwurf übernehmen | Die Idee bleibt im Entwurf. Die Zielwelt ist eindeutig. Kein zweiter Artikel durch späteren Statuswechsel. |
| Markt mit vielen Tags | Ausgewählte Chips bleiben beim Ansichtswechsel erhalten. Admin-Export umfasst auch ausgefilterte Waren. Gäste können nicht bearbeiten. |
| ChatGPT-Inhalt ergänzen | Nach dem Speichern Text und Bild direkt im richtigen Artikel prüfen. Bestehende Metadaten und geschützte Inhalte bleiben intakt. |

**Prüfgrundlage im Repository**
AGENTS.md, backend/AGENTS.md, docs/development/architecture.md, docs/development/database-safety.md, docs/features-allgemein.md und die Feature-Dokumente A bis E. Im Backend insbesondere model, dto/request, ItemService, IdeaService, WikiService, TimelineService und McpController unter backend/src/main/java/com/pardur. Dazu die vorhandenen Flyway-Skripte V1, V2, V3, V5, V11, V15, V24, V25 und V27 sowie die Skripte für Wiki, Chronik, Karte, Ideen und Marktplatz unter backend/src/main/resources/static/js.

**Stand der Prüfung**
Die Abnahmebeispiele sind geplante Tests. Die Machbarkeit beruht auf dem gelesenen Quellstand. Sie ersetzt weder Anwendungstests noch eine Prüfung einer konkreten Produktionsdatenbank. Dieses Konzept enthält keine Migration und keine Deploymentfreigabe.
