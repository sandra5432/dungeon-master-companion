# Local testing

## Full automated suite on MariaDB (Windows)

Stop the local Pardur JAR with `stop-local-mariadb.bat` before rebuilding.
Use Java 21, Maven, Node.js, installed Playwright dependencies and Chromium,
and the [verified MariaDB ZIP and extracted binaries](database-safety.md).
From the project root run

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File scripts/test-mariadb.ps1
```

The script packages the current backend, runs Maven tests, both JavaScript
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

Run npm.cmd run test:unit from the root for JavaScript tests. See [Playwright rules](../../e2e/AGENTS.md) for browser tests. Passing local tests never replaces the [manual push and production migration gates](../../AGENTS.md).
