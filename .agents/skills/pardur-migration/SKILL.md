---
name: pardur-migration
description: Prüfe oder plane Pardur-Flyway-Migrationen, Schemaänderungen, Backfills, MariaDB-Wiederherstellung und mögliche ausstehende Migrationen vor einem Produktionsstart. Für normale Leseabfragen ohne Schemaänderung entbehrlich.
---

# Pardur-Datenbank prüfen

Produktionsstand vom 17.12.2026 laut [DB-Protokoll](../../../docs/development/database-safety.md) mit MariaDB 10.5.8, utf8/utf8_general_ci und explicit_defaults_for_timestamp=OFF erneut verifizieren. Globalen und tatsächlichen JDBC-Sitzungsmodus vergleichen. Keine Freigabe auf Basis eines MySQL- oder H2-Ersatzsystems.

Lies zuerst [Projektregeln](../../../AGENTS.md), [Backend-Regeln](../../../backend/AGENTS.md) und [Prüfnachweise](../../../docs/development/database-safety.md). Das vollständige Produktionsverfahren gilt auch für Hotfixes und automatische Flyway-Läufe.

## Umfang und Ist-Zustand

1. Trenne Entwurf, Prüfung und Ausführung. Eine Prüfung erlaubt keine Produktionsaktion. Erfasse Kandidat, tatsächlich ausgelieferte Version und angewandte Flyway-Historie einschließlich fehlgeschlagener Einträge. Vergleiche auch unversionierte SQL-Dateien unter `backend/src/main/resources/db/migration/`, Java-Migrationen, Startlogik und Konfiguration. Ein leerer Git-Diff beweist keinen aktuellen Datenbankstand.
2. Nutze autorisierte, lesende Nachweise. Frage bei Lücken gezielt nach Serverprodukt und Version, SQL-Modus, expliziten TIMESTAMP-Defaults, Charset, Kollation, betroffenen Tabellendefinitionen und Größen. Keine Zugangsdaten oder unbereinigten Dumps anfordern. Bei unbekanntem Stand Freigabe stoppen, sichere lokale Prüfung fortsetzen.
3. Bestehende Migrationen unverändert lassen. Prüfe neue Versionen gegen Reihenfolge und Checksummen. Führe einen getrennten zweiten Durchgang gegen die tatsächliche Engine durch. Prüfe insbesondere NULL und DEFAULT bei vorhandenen Zeilen, Fremdschlüssel, Indizes, Locks, implizite Commits, Teilausführung und Datenverlust. Dokumentiere konkrete Befunde mit Datei und Stelle.

## Nachweis und Entscheidung

- Verifiziere vor jedem Test, dass Ziel, Profil und Zugang ausschließlich eine entbehrliche, isolierte Instanz der passenden Engine und Konfiguration betreffen. Bei Zweifel nicht starten. Teste die gesamte Folge getrennt ab leerer Datenbank und ab ausgeliefertem Schema mit repräsentativen, bereinigten Daten.
- Pro Lauf Flyway- und Schemavalidierung, Anwendungsstart, Login, relevante Funktionen sowie Rücksetz- und Wiederherstellungstests belegen. Vergleiche vorher und nachher Datensätze, Beziehungen und fachliche Invarianten. H2 zählt nur als Zusatztest.
- Bei Fehlschlag Zustand sichern und Teiländerungen erfassen. Kein automatisches Repair, kein Ändern erfolgreicher Historie, kein Tabellenlöschen oder Entfernen produktiver Daten. Auch vorhandene Reparaturskripte brauchen einen separat geprüften, eng begrenzten Plan, ausdrückliche Autorisierung, Backup und erfolgreiche Validierung auf passender Testinstanz.
- Vor jeder konkreten Produktionsmigration ausdrücklich erinnern und abwarten: „Bitte erstelle jetzt ein frisches manuelles Datenbank-Backup und bestätige, dass es erstellt und wiederherstellbar ist.“ Das gilt auch vor automatischer Migration beim Start. Frühere oder automatische Backups genügen nicht.
- Berichte je Voraussetzung Beleg, Ergebnis und offene Punkte. Bei jeder fehlenden, blockierten oder fehlgeschlagenen Voraussetzung **NOT SAFE TO DEPLOY** melden. Keine Kopier-, Deployment- oder Neustartempfehlung. Nur bei vollständigen Nachweisen für genau diesen Kandidaten die erfüllten Kriterien nennen. Keine Sicherheitsgarantie geben.
