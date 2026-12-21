# Features - E: MCP / ChatGPT-Integration

Stand 16.12.2026: Produktiver Lesezugriff via ChatGPT Plus (Desktop)
bestätigt. Schreiboperationen in Integrationstests geprüft, noch nicht auf
Produktivdaten ausgeführt. Einrichtung, Caddy-Dienst, Ports und Fehlersuche:
[README](../README.md#https-und-chatgpt-mcp-windows-produktion).

## E1 - Anbindung und Anmeldung

| Feature ID | Feature Name | Description | Access |
|------------|--------------|-------------|--------|
| AL-E1-001 | HTTPS-Remote-MCP | Streamable HTTP über https://vio-private.dyndns.org/mcp via Caddy. Kein unverschlüsselter Remote-MCP-Zugriff. | MCP-freigeschaltete Konten |
| AL-E1-002 | Dynamische Clientregistrierung | ChatGPT erkennt OAuth-Metadaten und registriert Client automatisch über DCR. Registrierung allein gewährt keine Datenrechte. | Registrierung begrenzt; Daten nur mit autorisiertem Konto |
| AL-E1-003 | OAuth-Anmeldung und Zustimmung | Bestehendes Pardur-Konto, separater OAuth-Login mit PKCE S256 und Zustimmung. Normale Website-Anmeldung bleibt unverändert. | MCP-Freigabe, kein erzwungener Passwortwechsel |
| AL-E1-004 | Kontobezogene Freigabe | Admin setzt oder entzieht MCP-Zugriff; standardmäßig aus, einschließlich Admins. | Admin only |
| AL-E1-005 | Widerruf und Token-Erneuerung | Kontofreigabe und Rechte werden pro Anfrage geprüft. Deaktivierung, Passwortwechsel, Reset, Kontolöschung entziehen Zugriff. Vertrauliche Clients erhalten rotierende Refresh-Tokens. | Entsprechend Benutzer-/Adminrechten |
| AL-E1-006 | Lokales MCP optional | Separates Bearer-Token mit gespeichertem SHA-256-Hash für echte Loopback-Zugriffe. Für ChatGPT Remote nicht nötig. | Freigeschaltete Konten auf dem Pardur-Host |

### ChatGPT verbinden

Admin aktiviert MCP beim gewünschten Pardur-Konto. ChatGPT Desktop →
Plugins → Hinzufügen → Benutzerdefinierten MCP-Server hinzufügen.
Server-URL https://vio-private.dyndns.org/mcp, Authentifizierung OAuth,
DCR, Standard-/Basis-Scope bei Bedarf `mcp`. CIMD ist nicht erforderlich.
Risikohinweis bestätigen, Plugin erstellen, bestehendes Pardur-Konto anmelden,
zustimmen. Anschließend Plugin per @ im Chat auswählen.

## E2 - Werkzeuge

| Feature ID | Tool | Funktion | Access |
|------------|------|----------|--------|
| AL-E2-001 | list_worlds | Lesbare Welten mit ID, Name, Wiki-Status auflisten. | MCP + Leserecht |
| AL-E2-002 | list_wiki_entries | Einträge einer Welt (worldId), optional Titelsuche (query). | MCP + Leserecht |
| AL-E2-003 | get_wiki_entry | Artikel per ID mit sichtbaren Inhalten lesen. | MCP + Lese-/Spoilerrechte |
| AL-E2-004 | create_wiki_entry | Titel, Typ, Welt-ID erforderlich; Markdown-Body und Parent-ID optional. Ersteller ist autorisiertes Konto. | MCP + Schreibrecht |
| AL-E2-005 | update_wiki_entry | ID, gewünschte vollständige Felder Titel, Typ, Body und ggf. Parent-ID übergeben. Welt bleibt unverändert. | MCP + Bearbeitungsrechte/Wiki-Regeln |
| AL-E2-006 | attach_wiki_image | ChatGPT-Datei (max. 10 MB) an existierende Wiki-ID anhängen, optional Beschriftung; Nicht-WebP wird in WebP konvertiert, bestehende Bilder und Text bleiben erhalten. | MCP + Welt-Schreibrecht + Eigentümer/Admin |
| AL-E2-007 | choose_wiki_image | Bildauswahl für eine Artikel-ID mit optionaler Beschriftung öffnen. Erst die Bestätigung im Widget ruft attach_wiki_image auf. | MCP + Welt-Schreibrecht + Eigentümer/Admin |

Die bestehenden Welt- und Wiki-Services setzen Berechtigungen durch.
Vor Bearbeiten Artikel lesen; ausgelassene optionale Felder können
zurückgesetzt werden. Kein Löschwerkzeug, keine Benutzerverwaltung,
Karten-, Chronik-, Marktplatz- oder Ideenkammer-Werkzeuge.
Produktive Schreibaktionen nur auf Benutzerauftrag.

## E3 - Betrieb und Sicherheit

- Caddy auf dem entfernten Windows-PC nimmt TCP 443 entgegen und leitet an
  Java 127.0.0.1:3000 weiter. Automatische Zertifikate, kein TCP 80.
  Windows-Dienst PardurCaddy startet automatisch; Java bleibt im Autostart.
- OAuth-Discovery: `/.well-known/oauth-protected-resource/mcp`,
  `/.well-known/oauth-authorization-server`; Registrierung `/oauth-register`,
  Autorisierung `/oauth2/authorize`, Token `/oauth2/token`, getrenntes
  `/oauth-login`. Exakter Callback
  `https://chatgpt.com/connector_platform_oauth_redirect`.
  Optionaler manueller öffentlicher Client: `pardur-chatgpt`, ohne Secret,
  Scope `mcp`.
- V29 Freigabe und lokaler Token-Hash, V30 Widerrufsversion, V31 separate
  OAuth-Tabellen. Client-Secrets BCrypt-gehasht. OAuth-Tokens in DB,
  Access-Token 8 Stunden und vertrauliche Refresh-Tokens 30 Tage mit Rotation;
  öffentliche Clients autorisieren nach Ablauf erneut.
- DB sowie Backups, Caddy-EXE und Konfiguration vor unberechtigtem Zugriff
  schützen. Keine Zugangsdaten/Tokens in Git, Logs oder Screenshots.
- Normale `test-pardur.bat` bleibt nutzbar, kein lokales IDE-Setup nötig.
  OAuth-Maven-Abhängigkeit wird im regulären Build heruntergeladen.
  Vollständiger Penetrationstest wurde nicht durchgeführt.

## E4 - Kritische Produktionsmigrationen

Vor jeder produktiven Migration und jedem Start mit ausstehender Flyway-
Migration ausdrücklich an ein **frisches manuelles, wiederherstellbares
Datenbank-Backup** erinnern und dessen Bestätigung abwarten. Produktive
DB-Version/SQL-Konfiguration ermitteln, Neu- und Upgrade-Migration auf
passender Testdatenbank prüfen; H2 allein reicht nicht.
V31 scheiterte ursprünglich durch ungültigen MariaDB-TIMESTAMP-Default; der
Fehler wurde korrigiert. Der einmalige Reparaturpfad wurde entfernt.
Siehe [Vorfall und Vorgehen bei alten Backups](operations/incidents/2026-12-16-v31.md).
Verbindliche Freigaberegeln: [AGENTS.md](../AGENTS.md).

### Bilder direkt aus dem Chat übernehmen

Bei „Hänge ein Bild an Nordtor an“ soll ChatGPT zuerst fragen, ob das Bild
aus diesem Chat oder einer neuen Datei stammen soll. Auf „im Chat“ das
gewählte vorhandene Bild verwenden. Bei eindeutiger Angabe entfällt die Rückfrage.
Der Aufruf benötigt `source` mit `chat` oder `attachment`. Pardur prüft das Feld,
kann aber weder die Antwort des Nutzers noch die Herkunft selbst nachprüfen.

Beispiel mit eindeutiger Quelle:
„Hänge das zuletzt generierte Bild an den Wiki-Eintrag »Nordtor« in der Welt
»Aventurien« an. Verwende als Bildunterschrift »Blick von Süden«.“
Bei mehreren Bildern oder gleichnamigen Einträgen die Auswahl präzisieren.
Eine eventuelle Schreibbestätigung in ChatGPT prüfen.

Pardur meldet den Dateinamen als `fileName` und liefert ihn beim Bildabruf
als Inline-Dateinamen. Beispiel für den Titel „Nordtor“ und eine UTC-Uploadzeit
mit Millisekunden ist `nordtor_20261218-103245-123Z.webp`. Der Name bleibt
im WebP als privater RIFF-Block `PDRN` erhalten, unabhängig von der Beschriftung.

ChatGPT muss das Bild als Datei freigeben. Eine sichtbare Vorschau allein
genügt nicht. Fehlt der Dateizugriff, kann Pardur das Bild nicht selbst aus
dem Chat abrufen. Keine privaten Downloadlinks in den Chat kopieren.

Im Werkzeugschema sind `id` und `source` Pflicht. Der Connector soll über
`openai/fileParams` das optionale Feld `file` mit dem ausgewählten Bild befüllen.
Zum Speichern benötigt Pardur weiterhin `file_id` und `download_url`.
Bei `IMAGE_FILE_MISSING` (Log `file_missing`) fehlt die Übergabe ganz,
bei `IMAGE_FILE_INVALID` (Log `file_invalid`) ist sie unvollständig.
`IMAGE_DOWNLOAD_FAILED` meldet einen fehlgeschlagenen Abruf. In diesen
Fällen wird nichts gespeichert. Scheitert die Übergabe schon vor dem
Werkzeugaufruf, erhält Pardur keine Meldung.
Bei unklarem Speicherausgang zuerst prüfen, ob das Bild schon vorhanden ist.

### Bildauswahl auf ausdrücklichen Wunsch

ChatGPT soll `choose_wiki_image` nur auf ausdrücklichen Wunsch öffnen,
etwa „Öffne die Pardur-Bildauswahl für Nordtor“. Bei Fehlern des
Direktuploads soll ChatGPT den Fehler melden und kein Widget öffnen.

Das Widget zeigt Welt, Artikeltitel und ID. Die ChatGPT-Bibliothek ist optional.
Die Version v6 meldet sich per `ui/initialize` und `ui/notifications/initialized`
beim Host an und empfängt die Artikeldaten über `ui/notifications/tool-result`.
Eine erfolgreiche Antwort genügt auch ohne wiederholte Versionsnummer.
Frühe Artikeldaten werden bis zur erfolgreichen Initialisierung gepuffert.
Die Verweise v3 bis v5 liefern bei erneutem Abruf ebenfalls das aktualisierte Widget.
Die Serverantwort bestätigt nur die Anforderung. Die Anzeige im Client muss separat geprüft werden.
Die Dateiauswahl nutzt weiterhin die optionalen ChatGPT-Dateifunktionen.
Ohne gültige Initialisierung oder Artikeldaten erscheint nach 15 Sekunden ein
Hinweis. Die Dateiauswahl wartet höchstens 90 Sekunden, Dateilink und Vorschau
jeweils 30 Sekunden. Ohne geladene Vorschau bleibt die Bestätigung gesperrt.
Bei einem Artikelwechsel wird die Auswahl verworfen. Während einer laufenden
Übertragung muss das bisherige Ziel geprüft werden.
Ohne Antwort auf einen Upload nach 90 Sekunden bleibt das Ergebnis unklar.
In diesem Fall zuerst den Artikel prüfen und den Upload nicht automatisch wiederholen.
Fehlt die Bibliothek, steht je nach Client eine lokale Dateiauswahl bereit. Lokale Dateien
werden zur Vorbereitung an ChatGPT übergeben. Erst „Ins Wiki hochladen“
speichert in Pardur. Abbrechen ändert den Artikel nicht. Der Server prüft
die Schreibrechte beim Öffnen und erneut beim Upload.

Bild-Uploads via ChatGPT verwenden `openai/fileParams`; nach Änderung die
Plugin-Werkzeuge aktualisieren. Der produktive ChatGPT-Dateitransfer ist noch
nicht live geprüft. Keine Migration erforderlich.

### Wiki-Bild in ChatGPT diagnostizieren

Nach erfolgreichem Serverstart erscheint in der normalen Konsole der Start-BAT
`MCP_IMAGE server_ready widget=v6 diagnostics=enabled`. Diese Zeile bestätigt
den Serverstand. Die Version im Chat steht im aufklappbaren Abschnitt
„Diagnose · v6“ unter dem Formular. Dort sind die letzten 20 Ereignisse und
die erkannten Funktionen auch bei blockierter Rückmeldung sichtbar.

Suche in der Serverkonsole nach `MCP_IMAGE` und der im Widget angezeigten
Client-ID. Bei jeder Änderung meldet das Widget sechs Werte mit JA oder NEIN.
`window.openai` bezeichnet die ChatGPT-Erweiterungen, `selectFiles` die
Bibliothek und `getFileDownloadUrl` den Zugriff auf einen Dateilink.
`uploadFile` betrifft nur die separate lokale Auswahl. `callTool` oder
`mcpBridge` ermöglichen den Werkzeugaufruf. Ein späterer Status ersetzt
einen früheren. `BIBLIOTHEK_VERFUEGBAR` bestätigt nur die erkannten Funktionen.
`library_open`, `file_url` und `decode` markieren den Beginn von Bibliotheksaufruf,
Linkabruf und Vorschau. Erst `saved` zeigt eine vom Widget geprüfte Speicherantwort.

Im Profil `prod` schreibt Pardur beim Start über die Windows-BAT nach
`backend/logs/mcp-image.log`. Die Konsole zeigt dieselben Meldungen mit
`MCP_IMAGE`. Die Datei rotiert täglich und bei 2 MB. Für die komprimierten
Archive gelten sieben Tage und insgesamt 14 MB als Obergrenzen.

Vom Serverordner aus lässt sich ein Versuch in PowerShell verfolgen.

```powershell
Get-Content .\backend\logs\mcp-image.log -Tail 60 -Wait
```

Servermeldungen einer Anfrage teilen sich eine `request`-ID. Beim Abruf
des HTML entspricht sie der `resource`-ID der nachfolgenden Widgetmeldungen.
`client` unterscheidet mehrere Fenster mit derselben Ressource. Die Zeit
`elapsedMs` zählt ab Anfragebeginn bzw. ab Skriptstart. Clientmeldungen
können verzögert oder in anderer Reihenfolge eintreffen. Auswahl und Upload
sind eigene Anfragen. Bei mehreren Nutzern ist eine Zuordnung allein über
die Uhrzeit unsicher.

| Beobachtung | Bedeutung |
|---|---|
| `stage=auth outcome=http_401` | Pardur hat die Anmeldung abgelehnt. |
| `stage=picker_response outcome=ok` | Pardur hat die Artikeldaten bereitgestellt. Die Anzeige ist noch unbestätigt. |
| `stage=resource_v6 outcome=ok` | Pardur hat das HTML bereitgestellt. ChatGPT kann auch eine ältere Kopie aus dem Cache nutzen. |
| `boot`, `init_sent`, dann `init_pending` | Nach 3,5 Sekunden wartet das Widget noch auf die Antwort. Das beobachtete ChatGPT-Limit liegt bei fünf Sekunden. |
| `init_reply`, `initialized` | Die Antwort kam an und das Widget hat die Bestätigung abgesendet. Der Empfang bei ChatGPT ist damit nicht bewiesen. |
| `article_timeout` oder `invalid_article` | Artikeldaten fehlen oder sind ungültig. |
| `no_files`, `local_only`, `ready` | Dateifunktionen fehlen noch, nur lokale Auswahl ist möglich oder die Bibliothek ist verfügbar. |
| `selection_error`, `file_error` | Auswahl oder Vorschau ist fehlgeschlagen bzw. der Dateizugriff scheiterte vor dem Absenden. |
| `operation=upload` | Der letzte Schritt grenzt den Fehler auf Zugriff, Validierung, Download oder Speicherung ein. `stage=stored` bedeutet, dass der Speichervorgang zurückgekehrt ist. |
| `uncertain` | Keine verlässliche Bestätigung. Vor einem weiteren Upload den Artikel prüfen. |

Der Server protokolliert nach erfolgreicher Rechteprüfung die Artikel-ID.
Die Diagnose sendet über HTTPS feste Ereigniscodes, Funktionsmerkmale, Zufallskennungen und Laufzeiten
ohne Cookies an `/mcp/widget-events`. Nur ein authentifizierter HTTPS-Ressourcenabruf
liefert einen Meldeschlüssel. Er gilt maximal eine Stunde und für 128 Meldungen.
Pardur hält höchstens 512 Schlüssel im Speicher. Ein Neustart verwirft sie.
Bildinhalte, Artikeltexte, Dateinamen, Downloadlinks, Meldeschlüssel und
Zugangsdaten gehören nicht ins Diagnoseprotokoll.

Fehlende Clientmeldungen beweisen keinen Skriptfehler. Auch eine blockierte
Verbindung, ein abgelaufener Schlüssel oder zwischengespeichertes HTML kommen
infrage. Die Browserkonsole enthält dieselben Ereigniscodes unter `MCP_IMAGE`
auf der Stufe Info. Die Rückmeldung ist unabhängig vom Upload.
