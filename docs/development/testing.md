# Local testing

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
