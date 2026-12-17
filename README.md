# Pardur App

Web application for managing a D&D campaign — items, timeline, wiki.

**Production URL:** https://vio-private.dyndns.org/

**Server neu aufbauen:** [Wiederanlaufplan](docs/operations/server-rebuild.md) · [Installation und Caddy](docs/operations/installation.md) · [Backup und Restore](docs/operations/backup-restore.md) · [V31-Vorfall](docs/operations/incidents/2026-12-16-v31.md)

---

## Requirements (prod server)

- Java 21 — https://adoptium.net/
- Maven 3.x — https://maven.apache.org/download.cgi

Verify Java and Maven on PATH or set MAVEN_CMD to the absolute path of mvn.cmd. See the [installation checklist](docs/operations/installation.md) for the [startup template](start-pardur.template.bat).

---

## Deployment

1. Review pending migrations and the mandatory release gate in `AGENTS.md`.
2. **Before any production migration, create a fresh manual database backup and confirm that it is restorable.** H2 tests alone are insufficient.
3. Follow the [rebuild and release checklist](docs/operations/server-rebuild.md). Keep the local launcher and server credentials outside Git.

The script builds the JAR (`mvn clean package -Dmaven.test.skip=true`) and starts Java on port 3000. Tests must be run separately. Flyway applies pending migrations automatically on startup. Caddy can keep running independently.

---

## First login

- Username: `admin`
- Password: `4711`

You will be prompted to change the password immediately after login.

---

## Database

- [Production settings and isolated MariaDB checks](docs/development/database-safety.md)
- MariaDB 10.5.8 database: `item_management` (same DB as the legacy app)
- Credentials: provision separately as described in the [installation guide](docs/operations/installation.md).
- Migrations: `backend/src/main/resources/db/migration/` — never edit successfully applied migrations; add new versions. Failed unapplied migrations require a reviewed recovery and confirmed backup.

### What migrations do to the existing data

All existing items and the admin user are preserved. The notable transformations:

| Migration | Effect |
|-----------|--------|
| V1 | No-op — tables already exist |
| V2 | Renames `items.attribute` → `rarity`; adds `url` column |
| V7 | Migrates rarity values to `item_tags` (e.g. `Rare` → tag `rare`); drops `rarity` column |
| V9 | Adds `role`, `color_hex`, `must_change_password` to `users`; resets admin password |

After the first startup, the legacy Node.js app can no longer be used — the `attribute` column it references no longer exists.

---

## Updating

Follow the Deployment procedure above. If any Flyway migration is pending,
explicitly remind the operator to create and confirm a fresh manual, restorable
database backup before startup. Test against production-matching MariaDB;
do not deploy unverified migrations or restart after an unreviewed failure.

---

## Architecture

```
pardur-app/
├── backend/                  # Spring Boot (Maven, Java 21)
│   └── src/main/
│       ├── java/com/pardur/ # Controllers, services, repositories, models
│       └── resources/
│           ├── db/migration/ # Flyway migration scripts (V1–V13+)
│           ├── static/       # Frontend (index.html, js/app.js, css/app.css)
│           ├── application.yml
│           ├── application-dev.yml   # H2 in-memory, no Flyway
│           └── application-prod.yml  # MariaDB, Flyway enabled, port 3000
├── item-management-list/     # Legacy Node.js prototype — reference only, do not modify
├── start-pardur.template.bat # Versioned template for the local start-pardur.bat
└── README.md
```

---

## Development

Run locally with the dev profile (uses H2 in-memory database, no MariaDB needed):

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

App available at http://localhost:8080

### Discord-Wiki-Benachrichtigungen

Im Admin-Menü unter **Welt bearbeiten → Discord-Integration** lassen sich
Benachrichtigungen für neue und bearbeitete Artikel unabhängig je Welt aktivieren.
Beide sind standardmäßig deaktiviert. Titel und Weltname werden an den
konfigurierten Discord-Kanal übertragen; die Wiki-Zugriffsrechte bleiben bestehen.

Serverkonfiguration: `DISCORD_WEBHOOK_URL` als Umgebungsvariable oder in der
ignorierten Datei `backend/.env` (Properties-Format) setzen.
`DISCORD_PUBLIC_BASE_URL` überschreibt bei Bedarf die öffentliche App-Adresse.
Den Webhook niemals in Git einchecken.

### Lokaler Playwright-Teststarter für Windows (ohne IDE)

Doppelklick auf **`test-pardur.bat`** im Projektordner. Das Menü bietet alle verbleibenden Tests, die nächsten 32 Tests, die Statusanzeige, einen neuen Lauf und eine unverändernde Werkzeugprüfung.

Node.js LTS (mindestens 20), Java JDK 21, Maven und Playwright mit Chrome/Chromium werden erkannt. Fehlende Node-/Java-Installationen können nach Rückfrage über winget eingerichtet werden; Maven kann nach Rückfrage projektlokal mit SHA-512-Prüfung heruntergeladen werden. Fehlende npm-/Browser-Abhängigkeiten werden im normalen Startmodus installiert. Kein IntelliJ und kein MariaDB-Server erforderlich. Beim erstmaligen Einrichten ist Internetzugriff notwendig.

Der Starter erzwingt eine isolierte H2-Entwicklungsdatenbank und deaktiviert Discord im Testlauf. Das Fenster kann während der Tests minimiert werden; bitte nicht schließen. Ein unterbrochener Lauf kann mit Auswahl 1 fortgesetzt werden.

### Fortsetzbare Playwright-Tests (alle Testsätze)

Im Repository-Stammverzeichnis:

```powershell
npm run test:e2e:resume
```

Der Runner führt beide E2E-Verzeichnisse in Paketen von jeweils bis zu acht Tests aus (maximal vier Pakete parallel). Jede Ausführung startet eine eigene H2-Entwicklungsdatenbank; der Discord-Versand ist abgeschaltet. Nach jedem vollständig abgearbeiteten Paket werden das Playwright-JSON und ein Abschlussmarker in `target/playwright-resume/` gespeichert. Beim erneuten Start werden bereits abgeschlossene Pakete (auch solche mit fehlgeschlagenen Tests) übersprungen. Nur ein nicht abgeschlossenes Paket muss erneut ausgeführt werden.

```powershell
npm run test:e2e:resume -- --limit=4
npm run test:e2e:resume -- --status
npm run test:e2e:resume -- --new
```

- `--limit=4`: höchstens vier noch offene Pakete in diesem Aufruf bearbeiten.
- `--status`: gespeicherten Fortschritt auslesen, ohne einen Server zu starten.
- `--new`: einen neuen vollständigen Lauf beginnen; ältere Berichte bleiben erhalten.

Der Runner prüft, ob sich Quellcode oder Tests seit dem Beginn geändert haben. In diesem Fall muss ein neuer Lauf gestartet werden, damit alte Resultate nicht mit neuen vermischt werden. Maven kann bei Bedarf über `MAVEN_CMD`, der Browser über `PLAYWRIGHT_CHROME` vorgegeben werden.

## HTTPS und ChatGPT-MCP (Windows-Produktion)

**Produktiv bestätigt am 16.12.2026:** ChatGPT Plus (Desktop) hat das Plugin
Pardur WebApp MCP erfolgreich verbunden und die Welten Pardur, Draigval,
Eldorheim, Faerun und Regeln gelesen. Schreibzugriffe sind implementiert und
in Integrationstests geprüft; keine produktiven Schreibtests durchgeführt.
Vollständige Feature- und Sicherheitshinweise: [features-E-mcp.md](docs/features-E-mcp.md).

### Caddy / HTTPS

1. Windows AMD64 von https://caddyserver.com/download herunterladen,
   `caddy_windows_amd64.exe` zu `caddy.exe` umbenennen und neben
   `start-pardur.bat` ablegen.
2. FRITZ!Box: Internet → Freigaben → Portfreigaben → Pardur-PC → neue
   Freigabe: andere Anwendung, TCP, Port an Gerät 443, bis Port 443,
   Port extern 443. Windows-Firewall muss TCP 443 zulassen. Port 80 ist
   bei der TLS-ALPN-Konfiguration nicht nötig.
3. Java/Pardur wie gewohnt starten (bei Migrationen zuerst Freigabe und
   manuelles Backup bestätigen), dann `start-pardur-https.bat` manuell starten
   und https://vio-private.dyndns.org/ testen. HTTP 502 während Java noch
   baut/startet: warten und neu laden; Caddy muss nicht neu gestartet werden.
4. Nach erfolgreichem HTTPS-Test das manuelle Caddy-Fenster schließen und
   einmal `install-caddy-service.bat` als Administrator ausführen. Dienst
   **Pardur HTTPS (Caddy)** (`PardurCaddy`), Starttyp Automatisch, Status in
   `services.msc` prüfen. Java bleibt im vorhandenen Autostart. Keine zusätzliche
   Caddy-Autostart-Verknüpfung und keinen parallelen manuellen Caddy starten.
5. Erst nach erfolgreichem HTTPS kann die alte externe TCP-3000-Freigabe
   entfernt werden. Solange sie besteht, bleibt auch unverschlüsseltes HTTP
   erreichbar. Intern bleibt Java-Port 3000 unverändert.

Caddy übernimmt Zertifikatsbeantragung und -erneuerung automatisch.
Kein Cloudflare, kein eigener Zertifikatsdienst, kein OpenAI-Tunnel.
Der Dienst benötigt EXE, Caddyfile und Zertifikatsspeicher dauerhaft.
Das Installationsskript verwendet standardmäßig LocalSystem; EXE und
Konfiguration deshalb vor Schreibzugriff unberechtigter Konten schützen.

### ChatGPT verbinden

1. Pardur-Admin: Nutzerverwaltung → Nutzer bearbeiten → **MCP-Zugriff erlauben**.
   Standardmäßig aus, auch für Admins. Erzwungenen Passwortwechsel zuerst
   abschließen.
2. ChatGPT Desktop → Plugins → Hinzufügen → Benutzerdefinierten MCP-Server
   hinzufügen. Name z. B. Pardur WebApp MCP.
3. Server-URL `https://vio-private.dyndns.org/mcp`, Authentifizierung **OAuth**.
4. Erweiterte OAuth-Einstellungen: **Dynamische Clientregistrierung (DCR)**,
   Basis-/Standard-Scope falls nötig `mcp`. CIMD ist nicht verfügbar und nicht
   erforderlich. Keine manuelle Client-ID oder Secret nötig.
5. Risikohinweis bestätigen, Als Plugin erstellen, Pardur-Konto anmelden
   und Zugriff bestätigen. Plugin im Chat per @ auswählen.

Die normale Anmeldung bleibt getrennt. Kontofreigabe, Weltberechtigungen und
Wiki-/Spoilerrechte gelten bei jedem MCP-Aufruf. Entzug, Passwortwechsel und
Reset widerrufen bestehende Grants. Kein zusätzlicher API-Schlüssel,
externer OAuth-Anbieter oder weiterer Port nötig.

Verfügbare Werkzeuge: `list_worlds`, `list_wiki_entries`, `get_wiki_entry`,
`create_wiki_entry`, `update_wiki_entry`. `attach_wiki_image` hängt eine ChatGPT-Bilddatei an einen bestehenden Wiki-Eintrag an. Keine Lösch-,
Benutzerverwaltungs-, Chronik-, Karten-, Marktplatz- oder Ideenkammerwerkzeuge.
Vor Änderung Eintrag lesen; beim Update vollständigen gewünschten Titel,
Typ, Body und ggf. Parent angeben (fehlende optionale Felder können zurückgesetzt werden).

### Fehlersuche

OAuth-Erkennung fehlgeschlagen: aktuelle App vollständig starten lassen und
Erkennung erneut versuchen. Discovery:
`https://vio-private.dyndns.org/.well-known/oauth-protected-resource/mcp`
und `https://vio-private.dyndns.org/.well-known/oauth-authorization-server`.
`/mcp` ohne Token liefert erwartungsgemäß HTTP 401 mit OAuth-Challenge.
Bei 502 Java-Start prüfen; bei abgewiesener Anmeldung MCP-Freigabe und
Passwortstatus prüfen. Keine Produktionstabellen auf Verdacht verändern.

### Datenbank, Migrationen und Sicherheit

| Migration | Änderung |
|---|---|
| V29 | MCP-Freigabe (standardmäßig false) und lokaler Token-Hash auf users |
| V30 | Berechtigungsversion für Grant-Widerruf |
| V31 | Tabellen oauth2_registered_client, oauth2_authorization, oauth2_authorization_consent |

OAuth-Clients und Grants werden dauerhaft von Spring Authorization Server
gespeichert. Client-Secrets BCrypt-gehasht; Access-/Refresh-Tokens in der
Datenbank verwaltet, daher DB und Backups schützen. Access-Token acht Stunden;
Refresh-Tokens vertraulicher Clients 30 Tage, Rotation bei Nutzung.
Öffentliche Clients autorisieren nach Ablauf erneut. PKCE S256 und exakter
Callback `https://chatgpt.com/connector_platform_oauth_redirect` erforderlich.

**[V31-Vorfall](docs/operations/incidents/2026-12-16-v31.md):** Die einmalige
Reparatur wurde entfernt. Bei fehlgeschlagenen Migrationen anhalten und den
[Wiederherstellungsplan](docs/operations/backup-restore.md) beachten.

### Lokale Tests ohne IDE

`test-pardur.bat` bleibt der vorhandene lokale Playwright-Teststarter.
Spring Authorization Server ist eine reguläre Maven-Abhängigkeit; Maven
lädt sie automatisch. Die temporäre Download-ZIP war nur wegen der
eingeschränkten KI-Umgebung notwendig. Kein zusätzlicher Installationsschritt.
`test-pardur-oauth.bat` ist ein optionaler gezielter Backend-Teststarter mit
Maven und isolierter H2-Datenbank. Er ersetzt weder die vollständigen
[lokalen Tests](docs/development/testing.md) noch die MariaDB-Freigabe.

### Optional: lokales MCP (nicht für ChatGPT Remote)

Nur auf dem Pardur-Host: freigeschalteten Nutzer mit lokalem Token verbinden.
Token erzeugen/erneuern:

    curl.exe -u BENUTZER -X POST -H "X-Pardur-MCP: 1" http://localhost:3000/api/mcp/token

Nur einmal im Klartext ausgegeben, als SHA-256-Hash gespeichert.
`Authorization: Bearer TOKEN` für lokale Anfragen an `/mcp`. Widerruf mit
`-X DELETE` auf derselben Token-URL und derselben Kopfzeile.
Remote-MCP via Caddy akzeptiert ausschließlich OAuth-Access-Tokens.

### Bild-Uploads und WebP

Neue Bilder in Wiki, Ideenkammer und Kartenhintergründen werden serverseitig
als WebP gespeichert. Bereits gültige WebP-Dateien bleiben unverändert;
unterstützte Rasterformate (u.a. PNG, JPEG, BMP, GIF, TIFF) werden mit
verlustbehafteter WebP-Kompression konvertiert. Bei mehrteiligen GIF/TIFF
wird das erste Bild gespeichert. Nicht unterstützte/beschädigte Dateien und
Bilder über 40 Megapixel werden abgelehnt. Bestehende Upload-Größenlimits
bleiben erhalten; alte Dateien werden nicht nachträglich verändert. Keine
neue Datenbankmigration nötig.

MCP: attach_wiki_image mit Eintrags-ID, Datei, optionaler Beschriftung.
ChatGPT übergibt die echte Datei über openai/fileParams (Datei-ID, temporäre
HTTPS-Download-URL). Server akzeptiert nur vertrauenswürdige OpenAI-Dateihosts,
begrenzt Download-Größe/Zeit und prüft Welt-Schreibrecht und Eigentümer/Admin
vor Download und erneut vor Speicherung. Nach Serveraktualisierung
Plugin-Werkzeuge aktualisieren bzw. Verbindung neu einlesen. Die Funktion
ist lokal getestet; der produktive ChatGPT-Dateitransfer muss nach Aktualisierung
mit einem ausdrücklich ausgewählten Bild geprüft werden.
