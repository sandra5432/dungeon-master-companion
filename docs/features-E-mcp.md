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

### Bildauswahl als Ausweichweg

Wenn ChatGPT keine Dateireferenz bereitstellen kann oder der Download vor
dem Speichern scheitert, soll ChatGPT `choose_wiki_image` für denselben Artikel
öffnen. Scheitert die Übergabe bereits im Client, bekommt Pardur keine Meldung.
Bei Bedarf ausdrücklich „Öffne die Pardur-Bildauswahl für Nordtor“ schreiben.
Bei unklarem Speicherausgang zuerst prüfen, ob das Bild schon vorhanden ist.

Das Widget zeigt Welt, Artikeltitel und ID. Die ChatGPT-Bibliothek ist optional.
Die Version v3 meldet sich per `ui/initialize` und `ui/notifications/initialized`
beim Host an und empfängt die Artikeldaten über `ui/notifications/tool-result`.
Die Dateiauswahl nutzt weiterhin die optionalen ChatGPT-Dateifunktionen.
Ohne gültige Initialisierung oder Artikeldaten erscheint nach 15 Sekunden ein
Hinweis. Die Dateiauswahl wartet höchstens 90 Sekunden, Dateilink und Vorschau
jeweils 30 Sekunden. Ohne geladene Vorschau bleibt die Bestätigung gesperrt.
Bei einem Artikelwechsel wird die Auswahl verworfen. Während einer laufenden
Übertragung muss das bisherige Ziel geprüft werden.
Ohne Antwort auf einen Upload nach 90 Sekunden bleibt das Ergebnis unklar.
In diesem Fall zuerst den Artikel prüfen und den Upload nicht automatisch wiederholen.
Fehlt sie, steht je nach Client eine lokale Dateiauswahl bereit. Lokale Dateien
werden zur Vorbereitung an ChatGPT übergeben. Erst „Ins Wiki hochladen“
speichert in Pardur. Abbrechen ändert den Artikel nicht. Der Server prüft
die Schreibrechte beim Öffnen und erneut beim Upload.

Bild-Uploads via ChatGPT verwenden `openai/fileParams`; nach Änderung die
Plugin-Werkzeuge aktualisieren. Der produktive ChatGPT-Dateitransfer ist noch
nicht live geprüft. Keine Migration erforderlich.
