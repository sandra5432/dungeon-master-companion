# Local testing

The [feature test matrix](../feature-test-matrix.md) maps the documented
desktop, API and backend features to test evidence and outstanding cases.

## Full automated suite on MariaDB (Windows)

Stop the local Pardur JAR with `stop-local-mariadb.bat` before rebuilding.
Use Java 21, Maven, Node.js, installed Playwright dependencies and Chromium,
and the [verified MariaDB ZIP and extracted binaries](database-safety.md).
From the project root run

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File scripts/test-mariadb.ps1
```

The script packages the current backend, runs Maven tests, all JavaScript
test files and both Playwright directories, then runs the migration and
restore checks. A failure in either phase returns a nonzero exit code.
Logs and browser artifacts are in the printed `target/maria1058/probe-*`
directories. These directories include disposable database files. Keep them
local. Restart the persistent lab separately with `start-local-mariadb.bat`.

The suite creates its own loopback MariaDB instance, with separate schemas
for integration contexts, migration SQL tests and each browser suite.
Flyway creates the application schemas. Only these new schemas have their
bootstrap data replaced with the synthetic fixtures from `import.sql`.
The persistent manual database is never a suite target. Ordinary Maven
tests still default to H2 and do not establish MariaDB compatibility.

## Manual tests with persistent MariaDB on Windows

Use [start-local-mariadb.bat](../../start-local-mariadb.bat) and open
http://127.0.0.1:8080/. Use [stop-local-mariadb.bat](../../stop-local-mariadb.bat)
after saving changes. It ends the local Java process and shuts down MariaDB.
Run both scripts as the same Windows user. No Windows service is installed.

The starter uses the existing Java 21 JAR under backend/target, so rebuild
with Maven package after code changes. First setup requires the verified
[MariaDB ZIP](database-safety.md) under target/maria1058. Later starts use
the extracted binaries, database, logs and Windows-protected password in
`.local-mariadb/`. Keep this directory local and exclude it from server
copies. Never put production credentials or real data there.

The local-mariadb profile uses loopback port 33077, schema pardur_local_test,
Flyway and synthetic fixtures. Discord delivery is disabled. Start with
admin / 4711 (change the password on first login) or user / user. Database
changes survive restarts. H2 tests remain independent. Stop the other app
before switching profiles on port 8080.

Use Windows PowerShell, Java 21 and the existing project scripts. Verify that database and service targets are local and isolated before starting tests or the app. Never run these checks against production.

From the repository root, prefer the existing PowerShell starter for resumable browser runs. Check tool availability with the first command. Resume saved work with the second.

```powershell
.\scripts\start-local-tests.ps1 -Mode Check
.\scripts\start-local-tests.ps1 -Mode Resume
```

For direct Maven calls resolve the full path dynamically, following Find-Maven in scripts/start-local-tests.ps1. Check the portable install, PATH and IntelliJ installations. Always run Maven goals from backend/. In a fresh root shell use the following example.

```powershell
$candidates = @(
    if ($env:MAVEN_CMD -and (Test-Path -LiteralPath $env:MAVEN_CMD -PathType Leaf)) { $env:MAVEN_CMD }
    Get-ChildItem 'target/local-test-tools/apache-maven-*/bin/mvn.cmd' -ErrorAction SilentlyContinue
    (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
    Get-ChildItem "$env:ProgramFiles/JetBrains/IntelliJ IDEA*/plugins/maven/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue
)
$maven = $candidates | Where-Object { $_ } | Resolve-Path | Select-Object -First 1 -ExpandProperty Path
if (!$maven) { throw 'Maven not found. Check the local test starter.' }
Push-Location backend
try { & $maven test } finally { Pop-Location }
```

Run `npm.cmd run test:unit` from the root. Both runners use `scripts/test-js.cjs`
to discover `*.test.js`, `*.test.cjs` and `*.test.mjs` recursively under
`backend/src/test/js`. World tests execute the frontend scripts in an isolated
Node VM. Widget tests use simulated hosts and cannot establish compatibility
with a particular ChatGPT desktop client.
See [Playwright rules](../../e2e/AGENTS.md) for browser tests. Passing local tests never replaces the [manual push and production migration gates](../../AGENTS.md).

## Desktop-Matrix

`node scripts/feature-test-matrix.cjs` vergleicht die IDs mit den sechs Funktionsdokumenten, prüft die Summen und Zeilenverweise und erstellt `target/feature-test-matrix.html`. Eine ID allein belegt keine fachliche Abdeckung. Bei Änderungen auch die Assertions prüfen.

Für den lokalen MariaDB-Lauf ohne mobile Tests in einer eigenen PowerShell aus dem Projektstamm ausführen. Die Suite startet getrennte lokale Instanzen und aktiviert den Widget-Browsertest. Der Standardlauf ohne Filter enthält weiterhin Mobiltests.

```powershell
$env:PARDUR_DESKTOP_ONLY = '1'
try {
    powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File scripts/test-mariadb.ps1
} finally {
    Remove-Item Env:PARDUR_DESKTOP_ONLY
}
```

Der zusätzliche Java-Test `confirmedBrowserSelectionPersistsThroughMcp` benötigt Node, die Playwright-Abhängigkeiten und Chromium. Für den Maven-Lauf mit H2 die Umgebungsvariable `PARDUR_WIDGET_BROWSER=1` setzen. Das Widget aus der MCP-Ressource läuft in einem iframe. Die Testbrücke übermittelt den tatsächlich erzeugten Werkzeugaufruf an Spring und dessen Antwort zurück an den Browser. Dateiauswahl und Download sind simuliert. Der Test liest den gespeicherten Artikel erneut.

Für AL-G-004 und AL-E1-001 bei laufender isolierter Dev-App `node scripts/test-caddy-local.cjs <Pfad-zur-Caddy-EXE> <lokaler-Dev-Port>` ausführen. Der Test adaptiert das Caddyfile, prüft die Proxy- und ACME-Konfiguration und nutzt eine temporäre lokale CA für TLS und automatische Erneuerung. Der Test installiert keine Vertrauensanker und ändert den laufenden Server nicht.

## ChatGPT Desktop abnehmen

Für diese drei Nachweise eine getrennte, in ChatGPT erreichbare Testinstanz und ein eigenes Testkonto mit MCP-Freigabe verwenden. Keine Produktivartikel oder persönlichen Bilder benutzen.

1. **AL-G-005** – Die Testverbindung im Desktop-Client per OAuth erstellen. Zustimmung erteilen, die sichtbare Testwelt per `list_worlds` prüfen und den Zugriff auf eine gesperrte Welt ausschließen. Nach Widerruf muss ein neuer Zugriff scheitern, während die normale Anmeldung weiter funktioniert.
2. **AL-E2-006** – Testartikel mit bekanntem Text und einem vorhandenen Bild vorbereiten. Im Gespräch ein neues Testbild erzeugen. Upload ohne Quellenangabe beauftragen, die Rückfrage mit „im Chat“ beantworten. Ohne lokales Speichern muss genau ein weiteres Bild erscheinen. Artikel neu laden, Motiv, Beschriftung, WebP-Dateiname aus Artikeltitel und Zeitstempel sowie unveränderte Altinhalte vergleichen.
3. **AL-E2-007** – Bei fehlender Dateireferenz das Widget für dieselbe Artikel-ID öffnen. Titel und Welt prüfen, ein Bild aus der Desktop-Bibliothek auswählen und abbrechen. Die Bildanzahl muss unverändert bleiben. Erneut wählen und bestätigen. Genau ein weiteres Bild muss nach erneutem Laden vorhanden sein. Dateiname und Bild müssen der Vorschau und Bestätigung entsprechen.

Für die Matrix nur Datum, Clientversion, Testfall und Ergebnis dokumentieren. Keine OAuth-Tokens, Download-URLs oder privaten Dateien in Logs oder Repository übernehmen.
