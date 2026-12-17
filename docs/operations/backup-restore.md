# MariaDB sichern und eine Wiederherstellung proben

Siehe [Serverneuaufbau](server-rebuild.md) und [verbindliche Freigaberegeln](../../AGENTS.md). Die konkrete Sicherungsmethode muss zum tatsächlichen Datenbankprodukt, zur Version und zu den verwendeten Tabellen-Engines passen. Für die am 17.12.2026 beobachtete MariaDB 10.5.8 die [Servereinstellungen](../development/database-safety.md) erneut ermitteln.

## Vor dem Ausfall erfassen

Auf der autorisierten Verbindung zuerst den Zielserver und das Schema bestätigen. Diese Abfragen lesen nur Metadaten. Bei fehlender Historientabelle die letzte Abfrage auslassen und den Zustand klären.

```sql
SELECT DATABASE(), VERSION(), @@version_comment, @@hostname, @@port;
SHOW VARIABLES WHERE Variable_name IN
  ('sql_mode','explicit_defaults_for_timestamp','character_set_server',
   'collation_server','time_zone','lower_case_table_names');
SELECT table_name, engine, table_collation, data_length, index_length
FROM information_schema.tables WHERE table_schema = DATABASE();
SELECT installed_rank, version, script, checksum, success
FROM flyway_schema_history ORDER BY installed_rank;
```

Serverweite und effektive Sitzungseinstellungen abgleichen. Fehlende Variablen als unbekannt dokumentieren. Datenbankdefinition, relevante Tabellen-DDL, installierte Flyway-Version, letzten erfolgreichen Stand und passenden Anwendungsbuild zusätzlich erfassen.

## Manuelle Sicherung

1. Schreibzugriffe und Schemaänderungen für das Sicherungsfenster koordinieren. Konsistenz aller Tabellen nachweisen. Bei unbekannter Engine keine pauschale Transaktionsgarantie annehmen.
2. Mit dem freigegebenen Backupwerkzeug eine **neue vollständige Sicherung** des bestätigten Schemas erzeugen. Bei logischem Export Struktur und Daten einschließlich Flyway-Historie, Binärspalten für Bilder, OAuth-Tabellen sowie vorhandene Views, Trigger, Routinen und Events einschließen. Ein zur Serverversion passendes MariaDB-Dumpwerkzeug verwenden. Binärdaten hexadezimal exportieren und den Export auf Vollständigkeit prüfen.
3. Benutzerrechte, Dienstkonfiguration, notwendige Schlüssel und serverseitige Dateien getrennt sichern. Sicherung verschlüsseln, außerhalb des Servers ablegen und Zugriff auf autorisierte Personen beschränken. Keine Dumps in Git oder Chat.
4. Zeit, Größe, Herkunft, Toolversion, SHA-256 und zugehörigen Release festhalten. In PowerShell mit `Get-FileHash -Algorithm SHA256 -LiteralPath $backupPath` prüfen. Ein Hash belegt die Dateiintegrität, die folgende Probe belegt die Wiederherstellbarkeit.

## Restore ausschließlich auf isolierter Instanz erproben

1. Leere, entbehrliche Instanz mit nachgewiesen passender Version und Konfiguration bereitstellen. Keine Verbindung zu Produktion, keine produktiven Webhooks, keine öffentlichen Ports. Host, Port und Schema im Werkzeug erneut prüfen. Automatischen Java-Start unterbinden.
2. Sicherung auf einer Arbeitskopie entschlüsseln und Integrität prüfen. Bei SQL-Dumps vorab Datenbankauswahl, DEFINER, Ereignisse und potenziell überschreibende Befehle kontrollieren. Logische Exporte mit einem kompatiblen MariaDB-Client ausschließlich in die isolierte Instanz importieren. Fehlerprotokoll vollständig prüfen.
3. **Vor dem ersten App-Start** Historie, Tabellen, Zeichensätze, Beziehungen, Datensatzzahlen und Stichproben von Bildern mit der Quelle vergleichen. Bei unklarer Historie anhalten. Im Prod-Profil ist Flyway mit automatischer Baseline-Version 0 aktiv. Ein unvollständiger Import ohne Historie kann dadurch alte Migrationen auslösen.
4. Vollständige Migrationen auf zwei getrennten Wegwerfinstanzen prüfen. Ein Lauf beginnt leer, der andere mit dem ausgelieferten Schema und repräsentativen, möglichst bereinigten Daten. Reihenfolge, Checksummen, Zweitprüfung, Locks und implizite Commits gemäß [Prüfnachweisen](../development/database-safety.md) dokumentieren.
5. Für beide Läufe Schema-Validierung, Anwendungsstart, Login, Rechte, relevante Funktionen, Datenerhalt und Rückfall auf einen konsistenten Stand prüfen. Alte Sicherungen können widerrufene OAuth-Grants oder frühere Passwörter enthalten. Vor einer Freigabe den Widerrufsbedarf klären.

**Vor jeder Produktionsmigration einschließlich automatischem Flyway-Start sowie vor Recovery ausdrücklich an ein frisches manuelles Datenbank-Backup erinnern. Auf die Bestätigung warten, dass es erstellt und wiederherstellbar ist.** Diese Anleitung ersetzt die konkrete Erinnerung und Bestätigung nicht. Ohne alle Belege gilt **NOT SAFE TO DEPLOY**. Bei Fehlern keine eigenständige Reparatur, keine Tabellenlöschung und kein Überschreiben des Originals.
