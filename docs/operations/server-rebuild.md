# Pardur nach einem Serverausfall wiederherstellen

Ziel ist die letzte nachweislich funktionierende Version mit den vorhandenen Kampagnendaten. Ein leeres Schema enthält keine bisherigen Welten, Konten oder Bilder. Diese Anleitung dokumentiert den Ablauf und erteilt keine Produktionsfreigabe.

## 1. Schaden begrenzen und Ausgangslage festhalten

- Alten Rechner gegen weitere Schreibzugriffe absichern. Automatische Starts von Java und externe Weiterleitungen auf den Ersatzrechner bis zur Abnahme verhindern. Keine zwei Instanzen auf dieselbe Datenbank schreiben lassen.
- Zeitpunkt des Ausfalls, letzten Sicherungsstand, mögliche Datenlücke, Verantwortliche und Rückfallziel festhalten. Überlebende Daten und Logs sichern. Originalbackup schreibgeschützt aufbewahren.
- Letztes geprüftes JAR mit SHA-256 oder vollständigen Quellstand einschließlich lokaler Änderungen beschaffen. Ein Git-Checkout allein kann unversionierte Skripte und Migrationen vermissen. Inventar aus der [Installation](installation.md) abgleichen.

| Ausgangslage | Entscheidung |
|---|---|
| Nur der Windows-Server ist ausgefallen, DB intakt | Datenbestand sichern und an einer isolierten Kopie prüfen. Kein Backup über die intakte DB schreiben. |
| Datenbank verloren, Backup vorhanden | [Wiederherstellung](backup-restore.md) zuerst auf isoliertem Ersatzsystem proben. Den dabei belegten Datenstand mit dem Betreiber abgleichen. |
| Keine brauchbare Sicherung | Datenrettung klären. Nur bei ausdrücklich gewolltem Neustart ohne Altdaten einen leeren Bestand planen. |
| Unklare Historie, fehlgeschlagene Migration oder unvollständiges Schema | Anhalten. Auch bei [V31](incidents/2026-12-16-v31.md) keine automatische Reparatur. |

## 2. Ersatzsystem isoliert vorbereiten

1. [Windows, Java, MariaDB und Caddy](installation.md) vorbereiten. Feste LAN-Adresse oder DHCP-Reservierung, Zeitabgleich und DynDNS-Zugang prüfen. Öffentliche Umschaltung zurückstellen.
2. [Restore und Datenbankprüfung](backup-restore.md) mit isoliertem Ziel und deaktivierten externen Integrationen durchführen. Möglichst zuerst den bisherigen Release rekonstruieren. Versionswechsel getrennt prüfen.
3. Kandidat, Prüfsummen, lokale Testergebnisse, beide MariaDB-Testläufe, Login, Rechte und Rückfallprobe protokollieren. Den [Freigabeprozess](../../AGENTS.md) und die [Release-Prüfung](../../.agents/skills/pardur-release/SKILL.md) anwenden.

## 3. Verbindlicher Haltepunkt vor Produktion

**Bitte vor jeder Produktionsmigration und Recovery ein frisches manuelles Datenbank-Backup erstellen und ausdrücklich bestätigen, dass es erstellt und wiederherstellbar ist.** Auch ein normaler Start mit ausstehenden Flyway-Skripten zählt. Die Erinnerung muss im konkreten Vorgang erneut erfolgen. Auf die Bestätigung warten. Ist der alte Server verloren und die Voraussetzung unerfüllbar, nur isoliert retten und einen gesonderten Wiederherstellungsplan prüfen lassen.

Fehlt ein Nachweis, gilt **NOT SAFE TO DEPLOY**. Keine Produktionsübertragung, kein Start und keine Umschaltung. Die folgenden Punkte sind Abnahmekriterien für einen separat autorisierten, vollständig geprüften Ablauf.

## 4. Abnahme und Rückfall

- Genau ein freigegebener Java-Prozess im Profil prod, erwartete DB, keine Flyway- oder Hibernate-Fehler. MariaDB vor Java verfügbar. Erst lokale Antwort auf Port 3000, dann HTTPS über Caddy prüfen. Windows-Autostart von Java und Caddy getrennt kontrollieren.
- Vor öffentlicher Freigabe mit Testkonten Anmeldung, Abmeldung, Adminrechte, fremde/private Inhalte, Welten, Chronik, Karte, Wiki und Bilder prüfen. Bei leerem Bestand das initiale Admin-Passwort vor externer Erreichbarkeit ändern. Bei Restore gelten die gesicherten Konten.
- Nach genehmigter Umschaltung aus fremdem Netz Zertifikat, DNS, HTTP-Status und OAuth prüfen. [MCP-Anbindung](../../README.md#chatgpt-verbinden) mit einem berechtigten Konto lesend testen. Discord erst nach Prüfung der Zieladresse wieder aktivieren.
- Bei Fehlern externe Zugriffe sperren, Schreibzugriffe stoppen, Diagnose sichern. Nur auf den vorab geprüften, zueinander passenden Stand von Anwendung und DB zurückgehen. Neue Schreibvorgänge nach Umschaltung zuerst abgleichen. Kein blindes JAR-Downgrade und kein Überschreiben des einzigen Datenbestands.
- Abnahmezeitpunkt, Versionsstand, Restore-Dauer, Datenlücke, Verantwortliche, Speicherort der Nachweise und nächsten Sicherungstermin ohne Geheimnisse festhalten.
