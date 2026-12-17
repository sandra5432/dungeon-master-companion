# Windows, Pardur und Caddy einrichten

Teil des [Wiederanlaufplans](server-rebuild.md). Alle Pfade beziehen sich auf das Projektverzeichnis. Die Prüfkommandos ändern keine Dienste. Für einen tatsächlichen Produktionsstart gilt der Haltepunkt im Wiederanlaufplan.

## Inventar vor einem Ausfall

| Komponente | Separat sichern oder erfassen |
|---|---|
| Pardur | Freigegebenes JAR, Prüfsumme, Quellstand, Maven-POM, Flyway-Dateien, Startkonfiguration und Arbeitsverzeichnis |
| Windows | Konten und Berechtigungen, Autostart oder Aufgabenplanung für Java, Dienstkonfiguration, Firewallregeln und feste LAN-Adresse |
| MariaDB | [Erfasste Servereinstellungen](../development/database-safety.md), [Backup samt Versions- und Konfigurationsnachweis](backup-restore.md), Dienstname, Anwendungsrechte und geschützter Zugang |
| HTTPS | [Caddyfile](../../Caddyfile), Caddy-Version, Dienstkonto, Datenverzeichnis mit privaten Schlüsseln, DynDNS-Zugang und Routerregeln |
| Integrationen | Geschützte Serverkonfiguration einschließlich benötigter .env-Werte, Remember-me-Schlüssel und optionaler Discord-Konfiguration |

Geheimnisse verschlüsselt außerhalb von Git sichern. Zugriffe auf Backup und Entschlüsselungsschlüssel trennen. Keine Produktionswerte in Supportprotokolle übernehmen.

## Java und Anwendung

- JDK 21 von [Adoptium](https://adoptium.net/) verwenden. Bei Quellbuild zusätzlich [Maven 3.x](https://maven.apache.org/download.cgi) und Zugriff auf die benötigten Abhängigkeiten vorsehen. Für ein bereits geprüftes ausführbares JAR entfällt der Maven-Build.
- Im Projektstamm mit PowerShell prüfen. Den Hash mit dem Freigabeprotokoll vergleichen.

```powershell
java -version
Get-Command mvn.cmd -ErrorAction SilentlyContinue
Get-FileHash .\backend\target\pardur-app-0.0.1-SNAPSHOT.jar -Algorithm SHA256
Get-Service -Name '*mysql*','*maria*','PardurCaddy' -ErrorAction SilentlyContinue
Get-NetTCPConnection -State Listen | Where-Object LocalPort -In 443,3000,3306
```

- Der alte Starter `start-pardur.bat` hat einen festen Maven-Pfad auf Laufwerk F, überschreibt Umgebungswerte, überspringt Tests und enthält Zugangsdaten. Nicht unverändert übernehmen. Im Quelltext gespeicherte Geheimnisse als offengelegt behandeln und kontrolliert ersetzen. Ein neuer Remember-me-Schlüssel macht bestehende dauerhafte Anmeldungen ungültig.
- Für eine neue Installation die [versionierte Vorlage](../../start-pardur.template.bat) lokal unter dem Namen `start-pardur.bat` ablegen. Vorhandene lokale Dateien vor dem Git-Update geschützt sichern, da Git die früher versionierte Datei beim Update entfernen kann. Keine bestehende Konfiguration überschreiben. Nur die Vorlage gehört ins Repository.
- Die Vorlage erwartet `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` und `REMEMBER_ME_KEY` als Umgebungsvariablen des startenden Windows-Kontos. Eine .env-Datei allein erfüllt die Prüfung der BAT-Datei nicht. Spring löst den Schlüssel zur Laufzeit auf. Optional `MAVEN_CMD` auf den vollständigen Pfad zu mvn.cmd setzen. Der Standardport ist 3000. Der Starter baut aus Quellen ohne Tests und startet mit aktivem Flyway. Der [Haltepunkt vor Produktion](server-rebuild.md) gilt vor dem Aufruf.
- Für den freigegebenen Java-Autostart in der Windows-Aufgabenplanung den tatsächlichen Java-Pfad, das Arbeitsverzeichnis und das Dienstkonto festhalten. Als Startparameter sind das Profil `prod` und `-jar` mit dem absoluten Pfad zum geprüften Artefakt erforderlich. Start bei Systemstart nach MariaDB-Verfügbarkeit, keine parallelen Instanzen, keine automatische Wiederholung bei Flyway-Fehlern. Erst nach Freigabe aktivieren.
- Konfiguration im Prozess des Dienstkontos bereitstellen. `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` mit dem tatsächlichen Ziel abgleichen. Bisherige lokale Vorgabe ist localhost, 3306, item_management. Eigenes Konto mit den für die geprüfte Version erforderlichen Rechten vorsehen. Die JDBC-Konfiguration deaktiviert SSL, daher keine ungeprüfte entfernte Verbindung verwenden.
- `PORT=3000`, `SERVER_ADDRESS=127.0.0.1` für den lokalen Proxy und `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` für HTTPS prüfen. Das Prod-Profil setzt derzeit secure auf false. Den Schlüssel für `app.remember-me-key` über eine geschützte externe Spring-Konfiguration setzen. Der Name REMEMBER_ME_KEY wird vom alten BAT-Skript explizit übersetzt. Ohne Skript die tatsächliche Spring-Eigenschaft konfigurieren. Die App sucht relativ zum Arbeitsverzeichnis auch nach .env und backend/.env.
- Optional `DISCORD_WEBHOOK_URL` und `DISCORD_PUBLIC_BASE_URL` prüfen. Öffentliche Links müssen auf die HTTPS-Adresse zeigen. Die Probeumgebung darf keine echten Benachrichtigungen senden.

## Caddy wieder einrichten

1. Passende Windows-Binärdatei von [Caddy](https://caddyserver.com/download) beschaffen. Für die vorhandenen Skripte müssen `caddy.exe`, `Caddyfile`, `start-pardur-https.bat` und `install-caddy-service.bat` im selben dauerhaften Verzeichnis liegen. Nur Administratoren dürfen ausführbare Dateien und Konfiguration ändern. Das Installationsskript nutzt standardmäßig LocalSystem.
2. Das [Caddyfile](../../Caddyfile) erwartet `vio-private.dyndns.org` und leitet an `127.0.0.1:3000` weiter. Bei einem Domainwechsel auch den fest hinterlegten Host und Issuer in [McpTransport.java](../../backend/src/main/java/com/pardur/security/McpTransport.java), OAuth-Registrierung, Tests und Discord-Links prüfen.
3. Vorhandene Dienstpfade und DNS prüfen. Bei abweichendem Dienstpfad keine zweite Instanz installieren.

```powershell
.\caddy.exe version
.\caddy.exe validate --config .\Caddyfile --adapter caddyfile
Get-CimInstance Win32_Service -Filter "Name='PardurCaddy'" |
    Select-Object Name,State,StartMode,StartName,PathName
Resolve-DnsName vio-private.dyndns.org
```

4. Im genehmigten Umschaltfenster DynDNS auf die richtige öffentliche Adresse prüfen, einschließlich vorhandener AAAA-Einträge. FRITZ!Box unter Internet → Freigaben → Portfreigaben auf den Ersatzrechner ausrichten. TCP 443 extern und intern sowie Windows-Firewall prüfen. Keine öffentliche Freigabe für Java 3000 oder MariaDB 3306. Das Projekt deaktiviert HTTP-Umleitungen und die HTTP-Challenge. Für TLS-ALPN muss 443 direkt bei Caddy ankommen.
5. Für einen manuellen HTTPS-Test gibt es `start-pardur-https.bat`. Nur ohne laufenden Caddy-Dienst verwenden. Das Fenster vor der Dienstinstallation schließen. Bei fehlendem Dienst ist `install-caddy-service.bat` einmalig mit Administratorrechten vorgesehen. Es prüft die Konfiguration, registriert **PardurCaddy** und startet den Dienst sofort. Es wartet weder auf Java noch richtet es dessen Autostart ein.
6. In services.msc den automatischen Start und den Status prüfen. Der Dienst benötigt dauerhaft EXE, Konfiguration und beschreibbaren Zertifikatsspeicher seines eigenen Kontos. Ein interaktives Konto kann einen anderen Speicher verwenden. Vorhandene Schlüsseldaten nur geschützt wiederherstellen. Andernfalls muss die automatische Zertifikatsausstellung funktionieren.

## Diagnose

| Befund | Prüfen |
|---|---|
| 502 | Java-Prozess, Startprotokoll, Loopback-Port 3000, Datenbankverbindung. Bei Flyway-Fehler anhalten. |
| Zertifikatsfehler | Uhrzeit, DynDNS, IPv4/IPv6, TCP 443, konkurrierende Listener und Rechte des Dienstkontos |
| MCP 403 | Gleiches Windows-System für Caddy und Java, erwarteter Host und HTTPS-Weiterleitungsheader |
| MCP ohne Token | HTTP 401 mit OAuth-Challenge ist erwartet. Beide Discovery-URLs stehen in der [README](../../README.md#fehlersuche). |

Herstellerdokumentation zu [Windows-Diensten](https://caddyserver.com/docs/running) und [automatischem HTTPS](https://caddyserver.com/docs/automatic-https).
