# Pardur – Feature-Test-Matrix

Stand 18.12.2026 · Desktop, API und Backend · 130 dokumentierte Feature-IDs aus sechs Funktionsdokumenten. Mobile Tests sind ausgenommen.

**127 Kernabläufe geprüft · 3 teilweise geprüft · 0 offen.** Eine ID zählt einmal. Mehrere IDs können denselben Ablauf betreffen, etwa die MCP-Suche im Wiki und die einzelnen MCP-Werkzeuge.

**Letzter Testlauf** am 18.12.2026 mit isolierter MariaDB 10.5.8 bestanden. Alle 196 Backend-Tests, die JavaScript-Suite und beide Playwright-Suiten (331 und 277 Desktop-Fälle) waren erfolgreich. Auch die Sortierung der drei Ideenspalten und die Distanzmessung auf der Karte bestanden die Wiederholungsprüfung. Mobile und die drei Live-Prüfungen im ChatGPT-Desktop-Client waren ausgenommen.

## Auswertung

| Bereich | IDs | Kern geprüft | Teilweise | Offen |
|---|---:|---:|---:|---:|
| [Allgemein](#bereich-g) | 6 | 5 | 1 | 0 |
| [Marktplatz](#bereich-a) | 9 | 9 | 0 | 0 |
| [Welten](#bereich-b) | 10 | 10 | 0 | 0 |
| [Chronik](#bereich-b1) | 19 | 19 | 0 | 0 |
| [Wiki](#bereich-b2) | 19 | 19 | 0 | 0 |
| [Karte](#bereich-b3) | 12 | 12 | 0 | 0 |
| [Nutzerverwaltung](#bereich-c1) | 7 | 7 | 0 | 0 |
| [Weltverwaltung](#bereich-c2) | 6 | 6 | 0 | 0 |
| [Ideenboard](#bereich-d) | 9 | 9 | 0 | 0 |
| [Ideen](#bereich-d1) | 8 | 8 | 0 | 0 |
| [Kommentare](#bereich-d2) | 3 | 3 | 0 | 0 |
| [Aktivität](#bereich-d3) | 2 | 2 | 0 | 0 |
| [Wiki-Integration](#bereich-d4) | 3 | 3 | 0 | 0 |
| [Ideenbilder](#bereich-d5) | 4 | 4 | 0 | 0 |
| [MCP-Zugang](#bereich-e1) | 6 | 6 | 0 | 0 |
| [MCP-Werkzeuge](#bereich-e2) | 7 | 5 | 2 | 0 |
| **Gesamt** | **130** | **127** | **3** | **0** |

## Verbleibende Live-Prüfung

Die neun zuvor offenen Kernabläufe und 60 der 63 Teilprüfungen sind lokal abgedeckt. Bei drei Einträgen fehlt der Nachweis im echten ChatGPT-Desktop-Client. Der [Abnahmeablauf](development/testing.md#chatgpt-desktop-abnehmen) beschreibt die Gegenprüfung mit isolierten Daten. Caddy lief auf Loopback mit Test-CA und kurzer Zertifikatslaufzeit. Öffentliche ACME-Ausstellung und Serverbetrieb waren nicht Teil dieses Tests.

## Zuordnung der IDs

- AL-G-004 bezeichnet HTTPS. Die dauerhafte Anmeldung trägt AL-G-006.
- AL-B-010 bezeichnet den Wiki-ZIP-Export. AL-B2-018 prüft die MCP-Lesewerkzeuge.
- AL-B3-010 bezeichnet Meilen je Rasterzelle. Die Skalierung des Hintergrundbildes trägt AL-B3-012.
- AL-D-008 und AL-D-009 sind jetzt im Funktionskatalog erfasst.
- Der Katalog beschreibt die vorhandenen Marktplatzfelder, Startpasswörter und POI-Formen. Bei Chronik und Wiki gilt das Weltrecht auch für fremde Einträge. Damit ist der aktuelle Zugriff dokumentiert. Eine Beschränkung auf eigene Einträge wäre eine separate fachliche Änderung.

## Leseschlüssel

- **Kern geprüft** bedeutet, dass mindestens ein Test das zentrale Ergebnis überprüft. Randfälle und alle denkbaren Zustände sind damit nicht garantiert.
- **Teilweise** bedeutet, dass nur ein Teil des Ablaufs belegt ist oder ein wesentlicher Schritt simuliert wird. Die letzte Spalte nennt die wichtigste Ergänzung.
- **Offen** bedeutet, dass kein direkter Test für die beschriebene Wirkung gefunden wurde. Verwandte Tests können trotzdem verlinkt sein.
- Die ID verweist auf die Anforderung. Testlinks öffnen Beispiele an der angegebenen Zeile, teils am Anfang einer Testgruppe. Browser steht für Playwright mit Oberfläche, API für Playwright-Anfragen, Java für Backend-Tests und JS für JavaScript-Tests. Die Auswahl der Belege ist exemplarisch.
- Grundlage sind Testquellcode und lokale Prüfungen mit H2, MariaDB 10.5.8 und Caddy 2.11.9. Die beiden Playwright-Verzeichnisse überschneiden sich. Mobile Tests und die Widget-Fälle bei 390 Pixeln fließen nicht in die Bewertung ein. Die Matrix bildet den aktuellen Arbeitsstand ab und misst keine Zeilenabdeckung.

<a id="bereich-g"></a>

## G – Allgemein

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-G-001](features-allgemein.md#L5) | Einloggen | Kern geprüft | Login als Admin und Nutzer, Rollenanzeige und falsches Passwort | [Browser 12](../e2e/allgemein.spec.js#L12) | — |
| [AL-G-002](features-allgemein.md#L6) | Ausloggen | Kern geprüft | Eine Kopie des alten Sitzungscookies wird nach dem Abmelden abgewiesen | [Browser 3](../e2e/matrix-access.spec.js#L3) · [Browser 61](../e2e/allgemein.spec.js#L61) | — |
| [AL-G-003](features-allgemein.md#L7) | Dark / Light Mode umschalten | Kern geprüft | Beide Richtungen und gespeichertes Theme nach Neuladen | [Browser 90](../e2e/allgemein.spec.js#L90) | — |
| [AL-G-004](features-allgemein.md#L8) | HTTPS-Zugriff | Kern geprüft | Caddyfile geprüft, TLS mit lokaler CA und automatischer Zertifikatserneuerung | [TLS 1](../scripts/test-caddy-local.cjs#L1) | — |
| [AL-G-005](features-allgemein.md#L9) | MCP per OAuth verbinden | Teilweise | PKCE, Zustimmung, getrennte Anmeldung und lokaler MCP-Zugriff | [Java 72](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L72) · [Java 173](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L173) | OAuth-Verbindung im echten ChatGPT-Desktop-Client mit Testkonto herstellen |
| [AL-G-006](features-allgemein.md#L10) | Eingeloggt bleiben | Kern geprüft | Cookie, Ablauf und Anmeldung nach Sitzungsverlust | [Browser 122](../e2e/allgemein.spec.js#L122) | — |

<a id="bereich-a"></a>

## A – Marktplatz

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-A-001](features-A-marktplatz.md#L5) | Artikelliste anzeigen | Kern geprüft | Zeile mit Name, formatiertem Preis, Tags und Linkziel nach Neuladen | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 35](../e2e/a-marktplatz.spec.js#L35) | — |
| [AL-A-002](features-A-marktplatz.md#L6) | Artikel suchen | Kern geprüft | Namenssuche, kein Treffer und Zurücksetzen | [Browser 66](../e2e/a-marktplatz.spec.js#L66) | — |
| [AL-A-003](features-A-marktplatz.md#L7) | Artikel nach Preis filtern | Kern geprüft | Untergrenze, Obergrenze und kombinierter Bereich | [Browser 100](../e2e/a-marktplatz.spec.js#L100) | — |
| [AL-A-004](features-A-marktplatz.md#L8) | Artikel nach Tag filtern | Kern geprüft | Zwei überlappende Tags zeigen die Vereinigungsmenge ohne Duplikate | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 143](../e2e/a-marktplatz.spec.js#L143) | — |
| [AL-A-005](features-A-marktplatz.md#L9) | Artikelliste sortieren | Kern geprüft | Preis 2, 30 und 100 numerisch auf- und absteigend, Name in beiden Richtungen | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 179](../e2e/a-marktplatz.spec.js#L179) | — |
| [AL-A-006](features-A-marktplatz.md#L10) | Artikel erstellen | Kern geprüft | Name, Preis, Tags und URL im Dialog gespeichert, Pflichtfeld und negativer Preis | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 228](../e2e/a-marktplatz.spec.js#L228) · [Java 159](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L159) | — |
| [AL-A-007](features-A-marktplatz.md#L11) | Artikel bearbeiten | Kern geprüft | Änderungen an Name, Preis, URL und Tags mit erneutem Laden | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 269](../e2e/a-marktplatz.spec.js#L269) · [Java 159](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L159) | — |
| [AL-A-008](features-A-marktplatz.md#L12) | Artikel löschen | Kern geprüft | Bestätigung, Verschwinden aus Liste und Ablehnung für Nutzer | [Browser 325](../e2e/a-marktplatz.spec.js#L325) · [Java 159](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L159) | — |
| [AL-A-009](features-A-marktplatz.md#L13) | Artikelliste als Markdown exportieren | Kern geprüft | Vollständiger Markdown-Export trotz aktivem Filter und Zugriffsschutz | [Browser 13](../e2e/matrix-access.spec.js#L13) · [Browser 360](../e2e/a-marktplatz.spec.js#L360) · [Java 16](../backend/src/test/java/com/pardur/service/ItemExportServiceTest.java#L16) | — |

<a id="bereich-b"></a>

## B – Welten

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-B-001](features-B-welt.md#L19) | Welten-Navigation anzeigen | Kern geprüft | Sichtbare Welten je Anmeldung und Leserecht | [Browser 22](../e2e/b-welt.spec.js#L22) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) | — |
| [AL-B-002](features-B-welt.md#L20) | Welt auswählen | Kern geprüft | Zwei Welten mit unterschiedlichen Modulen, Tabwechsel und Neuladen | [Browser 3](../e2e/matrix-world.spec.js#L3) · [Browser 22](../e2e/b-welt.spec.js#L22) | — |
| [AL-B-003](features-B-welt.md#L21) | Welt-Bereichs-Tabs wechseln | Kern geprüft | Wechsel zwischen Chronik, Wiki, Karte und aktivem Tab | [Browser 50](../e2e/b-welt.spec.js#L50) | — |
| [AL-B-004](features-B-welt.md#L22) | Gastzugriff Lesen | Kern geprüft | Gastzugriff auf offene und gesperrte Welten | [Browser 83](../e2e/b-welt.spec.js#L83) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) | — |
| [AL-B-005](features-B-welt.md#L23) | Gastzugriff Einträge erstellen | Kern geprüft | Gastanlage in Chronik, Wiki und Karte, auch gesperrte Schreibrechte | [Browser 113](../e2e/b-welt.spec.js#L113) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) · [Browser 331](../e2e/b-welt.spec.js#L331) · [Browser 1250](../e2e/b-welt.spec.js#L1250) | — |
| [AL-B-006](features-B-welt.md#L24) | Gastzugriff Einträge löschen | Kern geprüft | Gast mit Löschrecht darf fremden Wiki-Artikel und Gastmarker löschen, Marker eines Kontos bleibt geschützt | [Browser 83](../e2e/matrix-access.spec.js#L83) · [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 77](../backend/src/test/e2e/guest-poi-delete-permission.spec.js#L77) · [Browser 144](../e2e/b-welt.spec.js#L144) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) · [Browser 1375](../e2e/b-welt.spec.js#L1375) | — |
| [AL-B-007](features-B-welt.md#L25) | Nutzerzugriff Einträge erstellen | Kern geprüft | Nutzer kann anlegen, verweigerte Anlage bei fehlendem Recht | [Browser 213](../e2e/b-welt.spec.js#L213) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B-008](features-B-welt.md#L26) | Nutzerzugriff Einträge bearbeiten | Kern geprüft | Fremde Ereignisse und Wiki-Texte mit und ohne Bearbeitungsrecht, fremder Marker gesperrt | [Browser 83](../e2e/matrix-access.spec.js#L83) · [Browser 213](../e2e/b-welt.spec.js#L213) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) · [Java 33](../backend/src/test/java/com/pardur/service/TimelineServiceOwnershipTest.java#L33) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B-009](features-B-welt.md#L27) | Nutzerzugriff Einträge löschen | Kern geprüft | Wiki-Löschung mit und ohne Löschrecht, Ereignisse und Marker | [Browser 83](../e2e/matrix-access.spec.js#L83) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) · [Java 33](../backend/src/test/java/com/pardur/service/TimelineServiceOwnershipTest.java#L33) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B-010](features-B-welt.md#L28) | Wiki als ZIP exportieren | Kern geprüft | ZIP per Klick für zwei Welten, Dateinamen, Inhalt und Zugriffsschutz | [Browser 3](../e2e/matrix-world.spec.js#L3) · [API 408](../backend/src/test/e2e/wiki.spec.js#L408) · [API 247](../e2e/b-welt.spec.js#L247) · [Java 20](../backend/src/test/java/com/pardur/service/WikiExportServiceTest.java#L20) | — |

<a id="bereich-b1"></a>

## B1 – Chronik

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-B1-001](features-B-welt.md#L36) | Zeitleiste anzeigen | Kern geprüft | Sichtbare Kartenreihenfolge nach dem Umordnen und Neuladen | [Browser 56](../e2e/matrix-world.spec.js#L56) · [Browser 271](../e2e/b-welt.spec.js#L271) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-002](features-B-welt.md#L37) | Ereignis-Detailpanel öffnen | Kern geprüft | Typ, Tags und verlinkter Charakter im Detailpanel | [Browser 73](../e2e/matrix-world.spec.js#L73) · [Browser 287](../e2e/b-welt.spec.js#L287) | — |
| [AL-B1-003](features-B-welt.md#L38) | Undatierte Ereignisse anzeigen | Kern geprüft | Undatiertes Ereignis in Seitenleiste und API | [Browser 314](../e2e/b-welt.spec.js#L314) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-004](features-B-welt.md#L39) | Ereignis erstellen | Kern geprüft | Gast legt Ereignis an, leerer Titel abgewiesen | [Browser 331](../e2e/b-welt.spec.js#L331) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-005](features-B-welt.md#L40) | Ereignis bearbeiten | Kern geprüft | Fremdbearbeitung mit Weltrecht und Ablehnung ohne Recht, Änderung im Dialog | [Browser 83](../e2e/matrix-access.spec.js#L83) · [Browser 385](../e2e/b-welt.spec.js#L385) · [Java 33](../backend/src/test/java/com/pardur/service/TimelineServiceOwnershipTest.java#L33) | — |
| [AL-B1-006](features-B-welt.md#L41) | Ereignis löschen | Kern geprüft | Abbrechen, Löschen und gesperrtes Weltrecht | [Browser 385](../e2e/b-welt.spec.js#L385) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) · [Java 33](../backend/src/test/java/com/pardur/service/TimelineServiceOwnershipTest.java#L33) | — |
| [AL-B1-007](features-B-welt.md#L42) | Ereignisse nach Typ filtern | Kern geprüft | Exakte Kartenmenge beim Wechsel des Ereignistyps | [Browser 73](../e2e/matrix-world.spec.js#L73) · [Browser 460](../e2e/b-welt.spec.js#L460) | — |
| [AL-B1-008](features-B-welt.md#L43) | Ereignisse nach Tag filtern | Kern geprüft | Tag auswählen und nur die beiden passenden Karten anzeigen | [Browser 73](../e2e/matrix-world.spec.js#L73) · [Browser 460](../e2e/b-welt.spec.js#L460) | — |
| [AL-B1-009](features-B-welt.md#L44) | Ereignisse nach Charakter filtern | Kern geprüft | Charakter auswählen und Filter entfernen | [Browser 482](../e2e/b-welt.spec.js#L482) | — |
| [AL-B1-010](features-B-welt.md#L45) | Kompaktansicht umschalten | Kern geprüft | Kompaktmodus ein und aus, ausgeblendete Vorschau | [Browser 526](../e2e/b-welt.spec.js#L526) | — |
| [AL-B1-011](features-B-welt.md#L46) | Ereignis per Drag & Drop datieren | Kern geprüft | Mausbewegung aus dem Seitenpanel in die gewählte Lücke mit erneutem Laden | [Browser 56](../e2e/matrix-world.spec.js#L56) · [API 552](../e2e/b-welt.spec.js#L552) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-012](features-B-welt.md#L47) | Ereignis per Drag & Drop undatieren | Kern geprüft | Karte ins Seitenpanel ziehen, Position und Liste erneut laden | [Browser 56](../e2e/matrix-world.spec.js#L56) · [API 552](../e2e/b-welt.spec.js#L552) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-013](features-B-welt.md#L48) | Wiki-Einträge in Ereignistext verlinken | Kern geprüft | Klick auf Inline-Link öffnet den verknüpften Artikel | [Browser 73](../e2e/matrix-world.spec.js#L73) · [Browser 602](../e2e/b-welt.spec.js#L602) | — |
| [AL-B1-014](features-B-welt.md#L49) | Deep-Link zu Ereignis | Kern geprüft | Direkte URL öffnet Ereignisdetail | [Browser 630](../e2e/b-welt.spec.js#L630) | — |
| [AL-B1-015](features-B-welt.md#L50) | Epochen auf Zeitleiste anzeigen | Kern geprüft | Farbe, Name und beide Grenzen am dargestellten Band | [Browser 93](../e2e/matrix-world.spec.js#L93) | — |
| [AL-B1-016](features-B-welt.md#L51) | Epoche anlegen | Kern geprüft | Anlage im Dialog mit Grenzauswahl und Farbfeld, Konfliktfälle per API | [Browser 93](../e2e/matrix-world.spec.js#L93) · [Java 20](../backend/src/test/java/com/pardur/service/TimelineEpochServiceTest.java#L20) · [Java 25](../backend/src/test/java/com/pardur/controller/TimelineEpochControllerTest.java#L25) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-017](features-B-welt.md#L52) | Epoche bearbeiten | Kern geprüft | Beide Grenzen und Farbe ändern und nach Neuladen vergleichen | [Browser 93](../e2e/matrix-world.spec.js#L93) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) | — |
| [AL-B1-018](features-B-welt.md#L53) | Epoche löschen | Kern geprüft | Dialog bestätigen, Band verschwindet und alle Karten bleiben erhalten | [Browser 93](../e2e/matrix-world.spec.js#L93) · [Java 196](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L196) · [Java 20](../backend/src/test/java/com/pardur/service/TimelineEpochServiceTest.java#L20) | — |
| [AL-B1-019](features-B-welt.md#L54) | Epoche ein-/ausklappen | Kern geprüft | Aus- und Einklappen, Wechsel der Welt und gespeicherter Zustand | [Browser 93](../e2e/matrix-world.spec.js#L93) | — |

<a id="bereich-b2"></a>

## B2 – Wiki

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-B2-001](features-B-welt.md#L62) | Wiki-Einträge anzeigen | Kern geprüft | Liste mit Startdaten und Gastzugriff | [Browser 651](../e2e/b-welt.spec.js#L651) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) | — |
| [AL-B2-002](features-B-welt.md#L63) | Wiki-Eintrag lesen | Kern geprüft | Typ, Markdown, Querverweis und zwei Bilder in einem gespeicherten Artikel | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 667](../e2e/b-welt.spec.js#L667) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-003](features-B-welt.md#L64) | Wiki-Einträge suchen | Kern geprüft | Treffer, kein Treffer, Zurücksetzen und verborgener Text | [Browser 694](../e2e/b-welt.spec.js#L694) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-004](features-B-welt.md#L65) | Wiki-Einträge nach Typ filtern | Kern geprüft | Zwei Typen auswählen und dritten Typ ausschließen | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 719](../e2e/b-welt.spec.js#L719) | — |
| [AL-B2-005](features-B-welt.md#L66) | Ansichtsmodus wechseln | Kern geprüft | Hierarchie, Alphabet und Typansicht umschalten | [Browser 754](../e2e/b-welt.spec.js#L754) | — |
| [AL-B2-006](features-B-welt.md#L67) | Beziehungsgraph anzeigen | Kern geprüft | Graphknoten, Klick und Kanten je Spoilerrecht | [Browser 780](../e2e/b-welt.spec.js#L780) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-007](features-B-welt.md#L68) | Vorschau-Tooltip bei Hover | Kern geprüft | Ein- und Ausblenden der Vorschau, Spoiler entfernt | [Browser 798](../e2e/b-welt.spec.js#L798) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-008](features-B-welt.md#L69) | Wiki-Eintrag erstellen | Kern geprüft | Anlage, fehlender Titel, Elternregeln und Gastrechte | [Browser 826](../e2e/b-welt.spec.js#L826) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) · [Java 23](../backend/src/test/java/com/pardur/service/WikiServiceTest.java#L23) | — |
| [AL-B2-009](features-B-welt.md#L70) | Wiki-Eintrag bearbeiten | Kern geprüft | Fremdbearbeitung mit Weltrecht, Spoilerschutz und Reihenfolge der Bildunterschriften | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 83](../e2e/matrix-access.spec.js#L83) · [Browser 826](../e2e/b-welt.spec.js#L826) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-010](features-B-welt.md#L71) | Wiki-Eintrag löschen | Kern geprüft | Admin-Löschung, Gast mit und ohne Löschrecht | [Browser 913](../e2e/b-welt.spec.js#L913) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) | — |
| [AL-B2-011](features-B-welt.md#L72) | Bild hochladen (Datei / Drag & Drop) | Kern geprüft | Zwei Dateien per Drop im Editor speichern und erneut laden | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 952](../e2e/b-welt.spec.js#L952) · [Java 286](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L286) · [Java 138](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L138) | — |
| [AL-B2-012](features-B-welt.md#L73) | Bild-Lightbox | Kern geprüft | Bild mit Beschriftung öffnen, per Klick und Escape schließen | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 1011](../e2e/b-welt.spec.js#L1011) | — |
| [AL-B2-013](features-B-welt.md#L74) | Markdown-Editor mit Toolbar | Kern geprüft | Auswahl fett markieren, Markdown prüfen und gespeicherte Formatierung anzeigen | [Browser 5](../e2e/matrix-media.spec.js#L5) · [Browser 1081](../e2e/b-welt.spec.js#L1081) · [Browser 1097](../e2e/b-welt.spec.js#L1097) | — |
| [AL-B2-014](features-B-welt.md#L75) | Spoiler-Blöcke erstellen | Kern geprüft | Spoiler einfügen, speichern und nach Leserecht ausgeben | [Browser 1097](../e2e/b-welt.spec.js#L1097) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-015](features-B-welt.md#L76) | Spoiler-Zugriff verwalten | Kern geprüft | Freigabe und Entzug mit Inhaltsprüfung, Fremdzugriff verweigert | [API 1127](../e2e/b-welt.spec.js#L1127) · [Java 92](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L92) | — |
| [AL-B2-016](features-B-welt.md#L77) | Wiki-Einträge in Body und Events verlinken | Kern geprüft | Wiki-Link im Artikel und in der Ereignisbeschreibung | [Browser 1179](../e2e/b-welt.spec.js#L1179) · [Browser 602](../e2e/b-welt.spec.js#L602) | — |
| [AL-B2-017](features-B-welt.md#L78) | Deep-Link zu Wiki-Eintrag | Kern geprüft | Artikel über direkte URL geöffnet | [Browser 1192](../e2e/b-welt.spec.js#L1192) | — |
| [AL-B2-018](features-B-welt.md#L79) | Wiki über MCP suchen und lesen | Kern geprüft | MCP-Aufrufe für sichtbare Welten, Titelsuche, Detail und verweigertes Lesen | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) | — |
| [AL-B2-019](features-B-welt.md#L80) | Wiki über MCP erstellen und bearbeiten | Kern geprüft | Anlegen und Aktualisieren über MCP, erneutes Lesen und Schutz der Weltzuordnung | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) · [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) | — |

<a id="bereich-b3"></a>

## B3 – Karte

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-B3-001](features-B-welt.md#L90) | Karte anzeigen | Kern geprüft | Bilddekodierung und Darstellung gespeicherter Marker | [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 1213](../e2e/b-welt.spec.js#L1213) · [Java 202](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L202) | — |
| [AL-B3-002](features-B-welt.md#L91) | Karte zoomen und schwenken | Kern geprüft | Rechts ziehen und Translation messen, Zoomregler und Anzeige | [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 1229](../e2e/b-welt.spec.js#L1229) | — |
| [AL-B3-003](features-B-welt.md#L92) | POI auf Karte platzieren | Kern geprüft | Platzierung per Klick, Speicherung und Verbot für Gäste | [Browser 1250](../e2e/b-welt.spec.js#L1250) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B3-004](features-B-welt.md#L93) | POI-Label und Gesinnung bearbeiten | Kern geprüft | Gesinnung, Schriftgröße, Fett- und Kursivdarstellung aus gespeicherten Daten | [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 1301](../e2e/b-welt.spec.js#L1301) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B3-005](features-B-welt.md#L94) | POI per Drag & Drop verschieben | Kern geprüft | Bei doppeltem Zoom 60 Pixel ziehen und nach Neuladen 30 Pixel Verschiebung messen | [Browser 50](../e2e/matrix-media.spec.js#L50) · [API 1333](../e2e/b-welt.spec.js#L1333) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B3-006](features-B-welt.md#L95) | POI löschen | Kern geprüft | Admin- und Nutzerlöschung, Gastanzeige, falsche Welt | [Browser 77](../backend/src/test/e2e/guest-poi-delete-permission.spec.js#L77) · [Browser 1375](../e2e/b-welt.spec.js#L1375) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B3-007](features-B-welt.md#L96) | POI mit Wiki-Eintrag verknüpfen | Kern geprüft | Gleichnamige Artikel in zwei Welten, Klick öffnet den richtigen Inhalt | [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 1439](../e2e/b-welt.spec.js#L1439) | — |
| [AL-B3-008](features-B-welt.md#L97) | Distanz-Lineal verwenden | Kern geprüft | Messlinie auf quadratischem Bild, zwei Zellen ergeben je nach Maßstab 10 oder 16 Meilen | [Browser 101](../e2e/matrix-media.spec.js#L101) · [Browser 1463](../e2e/b-welt.spec.js#L1463) | — |
| [AL-B3-009](features-B-welt.md#L98) | Kartenhintergrund hochladen | Kern geprüft | Hintergrund speichern, WebP lesen und Zugriffe prüfen | [Browser 1480](../e2e/b-welt.spec.js#L1480) · [Java 202](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L202) | — |
| [AL-B3-010](features-B-welt.md#L99) | Kartenmaßstab festlegen | Kern geprüft | Meilen pro Zelle speichern und Lineal nach erneutem Laden prüfen | [Browser 101](../e2e/matrix-media.spec.js#L101) | — |
| [AL-B3-011](features-B-welt.md#L100) | POI-Typen verwalten | Kern geprüft | Typverwaltung und Adminschutz, Symbol und Kreisform im Browser | [Browser 50](../e2e/matrix-media.spec.js#L50) · [Browser 1535](../e2e/b-welt.spec.js#L1535) · [Java 174](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L174) | — |
| [AL-B3-012](features-B-welt.md#L101) | Kartenhintergrund skalieren | Kern geprüft | Skalierungsregler und gespeicherter Bildmaßstab | [Browser 1516](../e2e/b-welt.spec.js#L1516) · [Java 202](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L202) | — |

<a id="bereich-c1"></a>

## C1 – Nutzerverwaltung

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-C1-001](features-C-admin.md#L7) | Nutzerliste anzeigen | Kern geprüft | Rolle und Farbwert zweier Konten, verweigerter Direktzugriff als Nutzer | [Browser 51](../e2e/matrix-access.spec.js#L51) · [Browser 30](../e2e/c-admin.spec.js#L30) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C1-002](features-C-admin.md#L8) | Nutzer erstellen | Kern geprüft | Startpasswort entspricht Benutzername, Wechselpflicht und Rollen | [Browser 51](../e2e/matrix-access.spec.js#L51) · [Browser 52](../e2e/c-admin.spec.js#L52) · [Java 25](../backend/src/test/java/com/pardur/service/UserServiceTest.java#L25) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C1-003](features-C-admin.md#L9) | Nutzerrolle und Farbe bearbeiten | Kern geprüft | Profilfarbe ändern und nach neuer Authentifizierung überprüfen | [Browser 51](../e2e/matrix-access.spec.js#L51) · [Browser 97](../e2e/c-admin.spec.js#L97) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C1-004](features-C-admin.md#L10) | Nutzer löschen | Kern geprüft | Löschen, Datenbankzustand und Schutz vor Selbstlöschung | [Browser 136](../e2e/c-admin.spec.js#L136) · [Java 25](../backend/src/test/java/com/pardur/service/UserServiceTest.java#L25) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C1-005](features-C-admin.md#L11) | Passwort zurücksetzen | Kern geprüft | Zurücksetzen und Anmeldung mit zurückgesetztem Passwort | [Browser 167](../e2e/c-admin.spec.js#L167) | — |
| [AL-C1-006](features-C-admin.md#L12) | Eigenes Passwort ändern | Kern geprüft | Overlay, falsche Eingaben und geänderter Passwort-Hash | [Browser 212](../e2e/c-admin.spec.js#L212) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) · [Java 25](../backend/src/test/java/com/pardur/service/UserServiceTest.java#L25) | — |
| [AL-C1-007](features-C-admin.md#L13) | MCP-Zugriff verwalten | Kern geprüft | Checkbox im Admin-Dialog, Kontoanmeldung, Passwortwechsel und MCP-Werkzeugliste | [Browser 51](../e2e/matrix-access.spec.js#L51) · [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) · [Java 104](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L104) · [Java 218](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L218) | — |

<a id="bereich-c2"></a>

## C2 – Weltverwaltung

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-C2-001](features-C-admin.md#L23) | Weltenliste anzeigen | Kern geprüft | Beschreibungen zweier Welten und Reihenfolge nach Sortierwert | [Browser 3](../e2e/matrix-world.spec.js#L3) · [Browser 253](../e2e/c-admin.spec.js#L253) | — |
| [AL-C2-002](features-C-admin.md#L24) | Welt erstellen | Kern geprüft | Getrennte Modulkonfiguration und Reihenfolge nach dem Laden | [Browser 3](../e2e/matrix-world.spec.js#L3) · [Browser 276](../e2e/c-admin.spec.js#L276) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C2-003](features-C-admin.md#L25) | Welt bearbeiten | Kern geprüft | Modulwechsel und Maßstab nach Speichern und erneutem Laden | [Browser 3](../e2e/matrix-world.spec.js#L3) · [Browser 330](../e2e/c-admin.spec.js#L330) · [JS 19](../backend/src/test/js/worldSort.test.js#L19) | — |
| [AL-C2-004](features-C-admin.md#L26) | Welt-Berechtigungen konfigurieren | Kern geprüft | Sechs Rechte einzeln aktivieren, Rollen getrennt gegen die API prüfen | [Browser 83](../e2e/matrix-access.spec.js#L83) · [Browser 379](../e2e/c-admin.spec.js#L379) · [Java 31](../backend/src/test/java/com/pardur/controller/WorldPermissionIntegrationTest.java#L31) · [JS 29](../backend/src/test/js/worldPermissions.test.js#L29) | — |
| [AL-C2-005](features-C-admin.md#L27) | Welt löschen | Kern geprüft | Datenbankzeilen vor und nach Löschung für Ereignis, Tag, Epoche, Wiki, Marker und Kontrollwelt | [Browser 3](../e2e/matrix-world.spec.js#L3) · [Java 241](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L241) · [Browser 437](../e2e/c-admin.spec.js#L437) · [Java 69](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L69) | — |
| [AL-C2-006](features-C-admin.md#L28) | Wiki einer Welt exportieren | Kern geprüft | ZIP-Antwort, anonymer Zugriff und Markdown-Ordnerstruktur | [API 469](../e2e/c-admin.spec.js#L469) · [Java 20](../backend/src/test/java/com/pardur/service/WikiExportServiceTest.java#L20) | — |

<a id="bereich-d"></a>

## D – Ideenboard

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D-001](features-D-idea-board.md#L9) | Ideenkammer-Navigation | Kern geprüft | Gast ausgesperrt und Zugriff auch für normale Nutzer | [Browser 19](../e2e/d-ideenkammer.spec.js#L19) · [Browser 1138](../e2e/d-ideenkammer.spec.js#L1138) | — |
| [AL-D-002](features-D-idea-board.md#L10) | Ideen-Board anzeigen | Kern geprüft | Drei Spalten, Startkarte und Schaltfläche für neue Idee | [Browser 47](../e2e/d-ideenkammer.spec.js#L47) | — |
| [AL-D-003](features-D-idea-board.md#L11) | Tag-Filterleiste | Kern geprüft | Mehrfachauswahl, ODER-Filter, Zähler und Zurücksetzen | [Browser 88](../e2e/d-ideenkammer.spec.js#L88) · [Browser 951](../e2e/d-ideenkammer.spec.js#L951) | — |
| [AL-D-004](features-D-idea-board.md#L12) | Nach Beliebtheit sortieren | Kern geprüft | Beliebtheit und ursprüngliche Reihenfolge in allen drei Spalten | [Browser 3](../e2e/matrix-ideas.spec.js#L3) · [Browser 133](../e2e/d-ideenkammer.spec.js#L133) | — |
| [AL-D-005](features-D-idea-board.md#L13) | Kompaktansicht umschalten | Kern geprüft | Kompaktmodus ein- und ausschalten und Karteninhalt prüfen | [Browser 173](../e2e/d-ideenkammer.spec.js#L173) | — |
| [AL-D-006](features-D-idea-board.md#L14) | Standard-Tags | Kern geprüft | Welt-Tags im Dialog anzeigen und übernehmen | [Browser 216](../e2e/d-ideenkammer.spec.js#L216) | — |
| [AL-D-008](features-D-idea-board.md#L15) | Nur meine | Kern geprüft | Eigene Ideen mit Tagfilter kombinieren | [Browser 1052](../e2e/d-ideenkammer.spec.js#L1052) | — |
| [AL-D-009](features-D-idea-board.md#L16) | Ideen als Nutzer | Kern geprüft | Als Nutzer Ideen anlegen und filtern | [Browser 1138](../e2e/d-ideenkammer.spec.js#L1138) | — |
| [AL-D-010](features-D-idea-board.md#L17) | Deep Links | Kern geprüft | Direkte URLs, Verlauf, Schließen und Gastumleitung | [Browser 1615](../e2e/d-ideenkammer.spec.js#L1615) | — |

<a id="bereich-d1"></a>

## D1 – Ideen

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D1-001](features-D-idea-board.md#L25) | Idee erstellen | Kern geprüft | Idee im Entwurf, Titelvalidierung und gespeicherte Tags | [Browser 250](../e2e/d-ideenkammer.spec.js#L250) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |
| [AL-D1-002](features-D-idea-board.md#L26) | Idee bearbeiten | Kern geprüft | Frist ändern und Tag entfernen, Detail und Daten nach Neuladen | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Browser 304](../e2e/d-ideenkammer.spec.js#L304) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |
| [AL-D1-003](features-D-idea-board.md#L27) | Idee löschen | Kern geprüft | Löschen durch Ersteller und Bereinigung abhängiger Daten | [Browser 357](../e2e/d-ideenkammer.spec.js#L357) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) · [Java 25](../backend/src/test/java/com/pardur/controller/IdeaDataCleanupIntegrationTest.java#L25) | — |
| [AL-D1-004](features-D-idea-board.md#L28) | Idee Detail-Panel öffnen | Kern geprüft | Detailpanel mit Markdown, Status, Kommentaren und Aktivität | [Browser 375](../e2e/d-ideenkammer.spec.js#L375) | — |
| [AL-D1-005](features-D-idea-board.md#L29) | Status per Button ändern | Kern geprüft | Statuswechsel und Verbot für fremde Nutzer | [Browser 439](../e2e/d-ideenkammer.spec.js#L439) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |
| [AL-D1-006](features-D-idea-board.md#L30) | Status per Drag & Drop ändern | Kern geprüft | Karte mit Maus in andere Spalte ziehen und Zielkarte prüfen | [Browser 491](../e2e/d-ideenkammer.spec.js#L491) | — |
| [AL-D1-007](features-D-idea-board.md#L31) | Frist-Überschreitungsanzeige | Kern geprüft | Frist überschritten und Hinweis nach Abschluss entfernt | [Browser 532](../e2e/d-ideenkammer.spec.js#L532) | — |
| [AL-D1-008](features-D-idea-board.md#L32) | Idee abstimmen (Vote) | Kern geprüft | Stimme hinzufügen und zurücknehmen, Anzahl auf Karte und im Panel | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Browser 566](../e2e/d-ideenkammer.spec.js#L566) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |

<a id="bereich-d2"></a>

## D2 – Kommentare

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D2-001](features-D-idea-board.md#L40) | Kommentare anzeigen | Kern geprüft | Zwei neueste Kommentare, eindeutige Reihenfolge bei gleichem Zeitstempel, Autor und Avatar | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Java 273](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L273) · [Browser 615](../e2e/d-ideenkammer.spec.js#L615) | — |
| [AL-D2-002](features-D-idea-board.md#L41) | Ältere Kommentare laden | Kern geprüft | Drei Kommentare ausklappen und wieder auf zwei reduzieren | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Browser 649](../e2e/d-ideenkammer.spec.js#L649) | — |
| [AL-D2-003](features-D-idea-board.md#L42) | Kommentar erstellen | Kern geprüft | Markdown im Kommentar und unveränderte Anzahl bei leerer Eingabe | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Browser 683](../e2e/d-ideenkammer.spec.js#L683) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |

<a id="bereich-d3"></a>

## D3 – Aktivität

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D3-001](features-D-idea-board.md#L50) | Aktivitätslog anzeigen | Kern geprüft | Verlauf und Symbol für Erstellung | [Browser 722](../e2e/d-ideenkammer.spec.js#L722) | — |
| [AL-D3-002](features-D-idea-board.md#L51) | Aktivitätseinträge automatisch erstellen | Kern geprüft | Einträge für Anlage, Status und Kommentar | [Browser 756](../e2e/d-ideenkammer.spec.js#L756) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) | — |

<a id="bereich-d4"></a>

## D4 – Wiki-Integration

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D4-001](features-D-idea-board.md#L59) | Wiki-Stub bei „Vollendet" erstellen | Kern geprüft | Artikel entsteht einmalig, keine Anlage ohne Schreibrecht | [API 806](../e2e/d-ideenkammer.spec.js#L806) · [Java 134](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L134) · [Java 230](../backend/src/test/java/com/pardur/controller/FeatureFlowsIntegrationTest.java#L230) | — |
| [AL-D4-002](features-D-idea-board.md#L60) | Wiki-Stub-Toast anzeigen | Kern geprüft | Hinweis nach 4.999 ms sichtbar und bei 5.000 ms geschlossen | [Browser 60](../e2e/matrix-ideas.spec.js#L60) · [Browser 858](../e2e/d-ideenkammer.spec.js#L858) | — |
| [AL-D4-003](features-D-idea-board.md#L61) | Auto-Links zu Wiki-Einträgen | Kern geprüft | Unformatierte Titel in Beschreibung und Kommentar, längster Treffer und Großschreibung | [Browser 23](../e2e/matrix-ideas.spec.js#L23) · [Browser 916](../e2e/d-ideenkammer.spec.js#L916) | — |

<a id="bereich-d5"></a>

## D5 – Ideenbilder

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-D5-001](features-D-idea-board.md#L69) | Bild hochladen | Kern geprüft | Galerie, ungültige Daten, WebP und fehlende Fremdrechte | [Browser 1254](../e2e/d-ideenkammer.spec.js#L1254) · [Java 202](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L202) | — |
| [AL-D5-002](features-D-idea-board.md#L70) | Bild löschen | Kern geprüft | Aus Galerie entfernen und Fremdlöschung ablehnen | [Browser 1312](../e2e/d-ideenkammer.spec.js#L1312) · [Java 202](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L202) | — |
| [AL-D5-003](features-D-idea-board.md#L71) | Bilder beim Erstellen hochladen | Kern geprüft | Drei Bilder einschließlich defekter Datei, Warnung und zwei gespeicherte Bilder | [Browser 124](../e2e/matrix-media.spec.js#L124) · [Browser 1414](../e2e/d-ideenkammer.spec.js#L1414) | — |
| [AL-D5-004](features-D-idea-board.md#L72) | Mini-Bildvorschau auf der Ideenkarte | Kern geprüft | Erstes Bild als Vorschau und Wechsel zum nächsten nach Löschung | [Browser 124](../e2e/matrix-media.spec.js#L124) · [Browser 1515](../e2e/d-ideenkammer.spec.js#L1515) | — |

<a id="bereich-e1"></a>

## E1 – MCP-Zugang

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-E1-001](features-E-mcp.md#L12) | HTTPS-Remote-MCP | Kern geprüft | Echte TLS-Verbindung über lokales Caddy zum MCP, Ablehnung ohne Token und Proxy-Tests | [TLS 1](../scripts/test-caddy-local.cjs#L1) · [Java 57](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L57) · [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) | — |
| [AL-E1-002](features-E-mcp.md#L13) | Dynamische Clientregistrierung | Kern geprüft | Dynamische Registrierung und abgelehnte Callback-Adresse | [Java 72](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L72) · [Java 173](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L173) | — |
| [AL-E1-003](features-E-mcp.md#L14) | OAuth-Anmeldung und Zustimmung | Kern geprüft | Autorisierungscode mit PKCE, Zustimmung und getrennte Sitzung | [Java 72](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L72) · [Java 173](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L173) | — |
| [AL-E1-004](features-E-mcp.md#L15) | Kontobezogene Freigabe | Kern geprüft | Neue Nutzer- und Administratorkonten starten ohne MCP-Freigabe | [Browser 51](../e2e/matrix-access.spec.js#L51) · [Java 104](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L104) · [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) · [Java 218](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L218) | — |
| [AL-E1-005](features-E-mcp.md#L16) | Widerruf und Token-Erneuerung | Kern geprüft | Alte OAuth-Tokens nach Passwortwechsel, Reset und Kontolöschung abgewiesen | [Java 248](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L248) · [Java 72](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L72) · [Java 218](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L218) · [Java 199](../backend/src/test/java/com/pardur/controller/McpOAuthIntegrationTest.java#L199) | — |
| [AL-E1-006](features-E-mcp.md#L17) | Lokales MCP optional | Kern geprüft | Lokale Ausgabe, gespeicherter Wert ungleich Token, Loopback-Schutz und Widerruf | [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) · [Java 54](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L54) | — |

<a id="bereich-e2"></a>

## E2 – MCP-Werkzeuge

| Feature-ID | Funktion | Status | Geprüft bzw. beobachtet | Tests | Nächster Test oder Klärung |
|---|---|---|---|---|---|
| [AL-E2-001](features-E-mcp.md#L32) | list_worlds | Kern geprüft | ID, Name und Wiki-Schalter, gesperrte Welt ausgeschlossen | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) | — |
| [AL-E2-002](features-E-mcp.md#L33) | list_wiki_entries | Kern geprüft | Titelsuche, leere Trefferliste und fehlendes Leserecht | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) | — |
| [AL-E2-003](features-E-mcp.md#L34) | get_wiki_entry | Kern geprüft | Spoiler vor Freigabe, nach Freigabe und nach Entzug über MCP | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) | — |
| [AL-E2-004](features-E-mcp.md#L35) | create_wiki_entry | Kern geprüft | Pflichtfelder, Autor und übergeordneter Artikel nach erneutem Abruf | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) · [Java 66](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L66) | — |
| [AL-E2-005](features-E-mcp.md#L36) | update_wiki_entry | Kern geprüft | Gespeicherte Änderung, unveränderte Welt und abgewiesener Schreibversuch | [Java 122](../backend/src/test/java/com/pardur/controller/McpIntegrationTest.java#L122) | — |
| [AL-E2-006](features-E-mcp.md#L37) | attach_wiki_image | Teilweise | Fehlende oder ungültige Dateireferenz, simulierter Dateidownload, WebP und Zeitstempel, bestehendes Bild bytegleich und Artikeltext erhalten | [Java 138](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L138) · [Java 16](../backend/src/test/java/com/pardur/service/McpFileDownloaderTest.java#L16) · [Java 119](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L119) | Bild aus einem echten Chat direkt an den Testartikel übergeben |
| [AL-E2-007](features-E-mcp.md#L38) | choose_wiki_image | Teilweise | Chromium mit lokalem MCP und simulierter Dateiauswahl. v6 prüft den Start auch bei früher Artikelantwort und fehlender Versionsangabe. | [Java 243](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L243) · [JS 6](../backend/src/test/js/widgetRoundTrip.cjs#L6) · [Java 87](../backend/src/test/java/com/pardur/controller/ImageUploadIntegrationTest.java#L87) · [JS 7](../backend/src/test/js/mcpWidgetBridge.test.cjs#L7) · [Browser 36](../e2e/mcp-image-widget.spec.js#L36) · [Browser 66](../e2e/mcp-image-widget.spec.js#L66) · [Diagnose 197](../e2e/mcp-image-widget.spec.js#L197) | Widget in ChatGPT sichtbar, Dateiauswahl gesperrt. Diagnose, Bibliotheksauswahl und Speicherung mit v6 live prüfen |

## Zusätzliche Testfälle

Diese Beispiele werden nicht als weitere Feature-IDs gezählt.

| Thema | Befund | Beleg |
|---|---|---|
| Chronikexport | Reihenfolge und Markdown-Inhalt im Export. | [Java 15](../backend/src/test/java/com/pardur/service/ChronicleExportServiceTest.java#L15) |
| Discord | Lokaler HTTP-Empfänger nach Commit, kein echter Discord-Kanal. | [Java 13](../backend/src/test/java/com/pardur/service/DiscordWikiNotificationServiceTest.java#L13) |
| Lokale Ressourcen | Schriften und Markdown ohne externe Anfragen. | [Browser 3](../e2e/local-assets.spec.js#L3) |

## Pflege

Bei neuen oder geänderten Funktionen die ID, die tatsächlichen Assertions und die erwartete Wirkung zusammen prüfen. Bei verschobenen Tests die Zeilenlinks aktualisieren. Ein grüner Test mit derselben ID allein reicht nicht.
