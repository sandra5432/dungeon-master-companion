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

Bild-Uploads via ChatGPT verwenden openai/fileParams; nach Änderung die
Plugin-Werkzeuge aktualisieren. Der produktive ChatGPT-Dateitransfer ist noch
nicht live geprüft. Keine Migration erforderlich.
