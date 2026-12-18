---
name: pardur-release
description: Bereite einen Pardur-Release für Windows vor, prüfe einen Build oder eine Serveraktualisierung und erstelle Release Notes, Dateiliste und Freigabebericht. Für reine lokale Featurearbeit ohne Releasebezug entbehrlich.
---

# Pardur-Release vorbereiten

Produktionsstand vom 17.12.2026 laut [DB-Protokoll](../../../docs/development/database-safety.md) mit MariaDB 10.5.8, utf8/utf8_general_ci und explicit_defaults_for_timestamp=OFF erneut verifizieren. Globalen und tatsächlichen JDBC-Sitzungsmodus vergleichen. Keine Freigabe auf Basis eines MySQL- oder H2-Ersatzsystems.

Lies [Projektregeln](../../../AGENTS.md), [Testanleitung](../../../docs/development/testing.md) und die relevanten Abschnitte der [README](../../../README.md). Prüfe beschriebene Abläufe gegen den aktuellen Code. Vorbereitung umfasst keine Erlaubnis zum Push, Deployment oder Serverstart.

## Kandidat bestimmen

Für den bestehenden Windows-Server bei jeder Deployment-Vorbereitung den privaten
Ordner gemäß AGENTS.md mit `scripts/prepare-server.ps1` aktualisieren. Nur dieses
lokale Paket enthält die benötigten privaten Einstellungen. Den Inhalt weder
veröffentlichen noch in ein allgemeines Release-Archiv aufnehmen. Caddy läuft
bereits. Kein Installationsskript, kein Dienstneustart. Die Freigabe separat prüfen.

- Ermittle die tatsächlich ausgelieferte Version anhand belegter Informationen. Kennzeichne fehlende Basis und frage gezielt nach. Nutze den letzten Tag nur bei belegter Übereinstimmung.
- Prüfe Git-Status, Änderungen seit der Basis, Index, Arbeitsbaum und unversionierte Dateien. Unterscheide Änderungen am Kandidaten von lokalem Material. Vergleiche bei vorhandenem Artefakt dessen Inhalt mit dem vorgesehenen Stand. Dokumentiere Dateiname und SHA-256, falls verfügbar.
- Prüfe Maven- und npm-Abhängigkeiten, Java-Version, Profile, Startskripte, Caddy/HTTPS, OAuth/MCP und erforderliche Konfigurationsschlüssel auf Änderungen. Keine geheimen Werte ausgeben. Keine lokalen Umgebungsdateien, Backups, Testberichte oder Reparaturwerkzeuge in ein Standardpaket übernehmen.

## Freigabe prüfen

1. Vergleiche die angewandte DB-Historie mit dem Kandidaten. Bei möglichen ausstehenden Migrationen, unklarem Stand, Backfill oder Recovery den [Datenbank-Skill](../pardur-migration/SKILL.md) anwenden. Bei fehlendem Nachweis **NOT SAFE TO DEPLOY** übernehmen. Keine Anweisung zum Kopieren, Starten oder Ausrollen geben. Nur bei belegtem Ausschluss einer DB-Änderung den Punkt als nicht zutreffend ausweisen.
2. Prüfe Build und betroffene Backend-, JS-, E2E- und gegebenenfalls OAuth-Tests in isolierter lokaler Umgebung. Ordne Ergebnisse dem Kandidaten zu. Dokumentiere ausgelassene Tests und Fehler. Keine Freigabe bei ungeklärten releasekritischen Risiken.
3. Beschreibe bekannte Einschränkungen, erforderliche Konfigurationsänderungen und Wiederherstellbarkeit. Prüfe, ob die Vorversion mit dem neuen Schema kompatibel wäre. Ein älteres JAR allein stellt keine Datenbank wieder her.
4. Liefere kurze Release Notes, Basis und Ziel, Dateiinventar mit Zweck, Testergebnisse, separaten DB-Status, offene Punkte und begründete Gesamtentscheidung. Eine Bestandsliste bei gesperrtem Release enthält keine Installationsschritte. Für reine Release Notes genügt der belegte Änderungsumfang ohne Freigabeaussage.

Vor jedem angeforderten Push gilt zusätzlich der manuelle Smoke-Test aus den Projektregeln mit ausdrücklicher Bestätigung. Diese ersetzt weder die Backup-Bestätigung noch eine Produktionsautorisierung.
