$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$candidates = @(
    $env:MAVEN_CMD
    Get-ChildItem 'target/local-test-tools/apache-maven-*/bin/mvn.cmd' -ErrorAction SilentlyContinue
    (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
    Get-ChildItem "$env:ProgramFiles/JetBrains/IntelliJ IDEA*/plugins/maven*/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue
)
$env:MAVEN_CMD = $candidates | Where-Object { $_ -and (Test-Path -LiteralPath $_ -PathType Leaf) } |
    Resolve-Path | Select-Object -First 1 -ExpandProperty Path
if (!$env:MAVEN_CMD) { throw 'Set MAVEN_CMD to mvn.cmd' }
Push-Location backend
try {
    & $env:MAVEN_CMD package -DskipTests
    if ($LASTEXITCODE) { throw 'Build failed. Stop local Pardur before rebuilding the JAR.' }
} finally { Pop-Location }
& node.exe scripts/test-mariadb.cjs --suite
$suite = $LASTEXITCODE
& node.exe scripts/test-mariadb.cjs
if ($LASTEXITCODE -or $suite) { throw 'MariaDB checks failed. See probe logs.' }
