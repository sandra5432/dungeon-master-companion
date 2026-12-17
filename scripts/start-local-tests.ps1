param(
    [ValidateSet('Menu','Resume','Next','Status','New','Check')]
    [string]$Mode = 'Menu'
)
$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $Root
$Runner = Join-Path $Root 'scripts/playwright-resume.cjs'
$ToolsDir = Join-Path $Root 'target/local-test-tools'
$MavenVersion = '3.9.14'

function Add-ToolPath([string]$Directory) {
    if ($Directory -and (Test-Path -LiteralPath $Directory -PathType Container)) {
        $env:Path = "$Directory;$env:Path"
    }
}

function Refresh-Path {
    $machine = [Environment]::GetEnvironmentVariable('Path','Machine')
    $user = [Environment]::GetEnvironmentVariable('Path','User')
    $env:Path = "$env:Path;$machine;$user"
    Add-ToolPath "$env:ProgramFiles/nodejs"
    if ($env:LOCALAPPDATA) { Add-ToolPath "$env:LOCALAPPDATA/Programs/nodejs" }
}

function Native-Output([string]$File, [string[]]$Arguments) {
    $previous = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $output = & $File @Arguments 2>&1
        return ($output | Out-String).Trim()
    } finally { $ErrorActionPreference = $previous }
}

function Find-Node {
    $command = Get-Command node.exe -ErrorAction SilentlyContinue
    if ($command) {
        $v = Native-Output $command.Source @('--version')
        if ($v -match '^v(\d+)\.' -and [int]$Matches[1] -ge 20) { return $command.Source }
    }
    return $null
}

function Find-Jdk {
    $homes = @()
    if ($env:JAVA_HOME) { $homes += $env:JAVA_HOME }
    $javac = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($javac) { $homes += (Split-Path -Parent (Split-Path -Parent $javac.Source)) }
    foreach ($parent in @("$env:ProgramFiles/Eclipse Adoptium","$env:ProgramFiles/Java","$env:ProgramFiles/Microsoft")) {
        if (Test-Path -LiteralPath $parent) {
            $homes += @(Get-ChildItem -LiteralPath $parent -Directory -ErrorAction SilentlyContinue |
                Where-Object Name -Match '^(jdk|temurin|msopenjdk).*21' |
                Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)
        }
    }
    foreach ($jdkHome in ($homes | Select-Object -Unique)) {
        $compiler = Join-Path $jdkHome 'bin/javac.exe'
        if ((Test-Path -LiteralPath $compiler) -and (Test-Path -LiteralPath (Join-Path $jdkHome 'bin/java.exe'))) {
            $v = Native-Output $compiler @('-version')
            if ($v -match '^javac (\d+)' -and [int]$Matches[1] -ge 21) { return $jdkHome }
        }
    }
    return $null
}

function Find-Maven {
    $candidates = @()
    if ($env:MAVEN_CMD) { $candidates += $env:MAVEN_CMD }
    $portable = Join-Path $ToolsDir "apache-maven-$MavenVersion/bin/mvn.cmd"
    $candidates += $portable
    $mvn = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($mvn) { $candidates += $mvn.Source }
    $jetbrains = Join-Path $env:ProgramFiles 'JetBrains'
    if (Test-Path -LiteralPath $jetbrains) {
        $candidates += @(Get-ChildItem -LiteralPath $jetbrains -Directory -Filter 'IntelliJ IDEA*' |
            Sort-Object Name -Descending | ForEach-Object { Join-Path $_.FullName 'plugins/maven/lib/maven3/bin/mvn.cmd' })
    }
    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (Test-Path -LiteralPath $candidate -PathType Leaf) { return $candidate }
    }
    return $null
}

function Ask-Install([string]$Name,[string]$Id,[string]$Website) {
    Write-Host "$Name fehlt oder ist zu alt." -ForegroundColor Yellow
    $winget = Get-Command winget.exe -ErrorAction SilentlyContinue
    if (!$winget) { throw "Windows-Paketmanager winget fehlt. $Name bitte von $Website installieren und den Starter erneut oeffnen." }
    if ((Read-Host "$Name jetzt mit dem Windows-Paketmanager installieren? (j/N)") -notmatch '^(j|ja)$') {
        throw "Installation abgebrochen. $Name ist fuer die Tests erforderlich."
    }
    & $winget.Source install --id $Id --exact --source winget --accept-package-agreements --accept-source-agreements
    if ($LASTEXITCODE -ne 0) { throw "Installation von $Name fehlgeschlagen. Bitte Meldung oben pruefen." }
    Refresh-Path
}

function Install-PortableMaven {
    if ((Read-Host "Maven fehlt. Maven $MavenVersion lokal im Projekt herunterladen? (j/N)") -notmatch '^(j|ja)$') {
        throw 'Maven ist fuer den Java-Build erforderlich.'
    }
    New-Item -ItemType Directory -Path $ToolsDir -Force | Out-Null
    $archive = "apache-maven-$MavenVersion-bin.zip"
    $base = "https://archive.apache.org/dist/maven/maven-3/$MavenVersion/binaries"
    $zip = Join-Path $ToolsDir $archive
    $checksum = "$zip.sha512"
    Write-Host "Lade Apache Maven herunter und pruefe SHA-512..."
    Invoke-WebRequest -UseBasicParsing "$base/$archive" -OutFile $zip
    Invoke-WebRequest -UseBasicParsing "$base/$archive.sha512" -OutFile $checksum
    $expected = [regex]::Match((Get-Content -Raw -LiteralPath $checksum),'(?i)\b[0-9a-f]{128}\b').Value
    $actual = (Get-FileHash -LiteralPath $zip -Algorithm SHA512).Hash
    if (!$expected -or $actual -ne $expected) { throw 'Maven-Pruefsumme stimmt nicht. Das Archiv wird nicht entpackt.' }
    Expand-Archive -LiteralPath $zip -DestinationPath $ToolsDir -Force
    $exe = Join-Path $ToolsDir "apache-maven-$MavenVersion/bin/mvn.cmd"
    if (!(Test-Path -LiteralPath $exe -PathType Leaf)) { throw 'Maven konnte nicht entpackt werden.' }
    return $exe
}

function Find-Chrome {
    $paths = @(
        $env:PLAYWRIGHT_CHROME,
        "$env:ProgramFiles/Google/Chrome/Application/chrome.exe",
        "${env:ProgramFiles(x86)}/Google/Chrome/Application/chrome.exe",
        "$env:LOCALAPPDATA/Google/Chrome/Application/chrome.exe"
    )
    foreach ($p in $paths) { if ($p -and (Test-Path -LiteralPath $p -PathType Leaf)) { return $p } }
    return $null
}

function Has-Playwright {
    & node.exe -e "try{const p=require('./package-lock.json');const v=p.packages['node_modules/@playwright/test'].version;process.exit(require('@playwright/test/package.json').version===v?0:1)}catch{process.exit(1)}" 2>$null
    return ($LASTEXITCODE -eq 0)
}

function Has-PlaywrightBrowser {
    & node.exe -e "const fs=require('fs');const {chromium}=require('playwright');process.exit(fs.existsSync(chromium.executablePath())?0:1)" 2>$null
    return ($LASTEXITCODE -eq 0)
}

function Show-SavedStatus {
    $pointer = Join-Path $Root 'target/playwright-resume/current.json'
    if (!(Test-Path -LiteralPath $pointer)) {
        Write-Host 'Es gibt noch keinen Testlauf. Waehle 1, um zu beginnen.'
        return
    }
    $active = Get-Content -Raw -LiteralPath $pointer | ConvertFrom-Json
    $file = Join-Path $active.run 'status.json'
    if (!(Test-Path -LiteralPath $file)) {
        throw 'Die gespeicherten Berichte liegen nicht mehr am urspruenglichen Ort. Mit Auswahl 4 einen neuen Lauf beginnen.'
    }
    $st = Get-Content -Raw -LiteralPath $file | ConvertFrom-Json
    Write-Host ''
    Write-Host 'Gespeicherter Teststand' -ForegroundColor Cyan
    Write-Host ("  Bestanden:       {0}" -f $st.passed) -ForegroundColor Green
    Write-Host ("  Fehlgeschlagen:  {0}" -f $st.failed)
    Write-Host ("  Uebersprungen:   {0}" -f $st.skipped)
    Write-Host ("  Instabil:        {0}" -f $st.flaky)
    Write-Host ("  Offen:           {0} von {1}" -f $st.remaining,$st.total)
    Write-Host ("  Pakete:          {0}/{1}" -f $st.completedBatches,$st.batches)
    $savedAt = [DateTimeOffset]::Parse($st.updatedAt).ToLocalTime().ToString('dd.MM.yyyy HH:mm:ss')
    Write-Host ("  Zuletzt gespeichert: {0}" -f $savedAt)
    Write-Host ("  Berichte: {0}" -f $active.run)
    $lock = Join-Path $active.run 'running.json'
    if (Test-Path -LiteralPath $lock) {
        $running = Get-Content -Raw -LiteralPath $lock | ConvertFrom-Json
        $proc = Get-Process -Id $running.pid -ErrorAction SilentlyContinue
        if ($proc -and $proc.ProcessName -eq 'node') { Write-Host '  Ein Testlauf ist noch aktiv.' }
        else { Write-Host '  Der letzte Lauf wurde moeglicherweise unterbrochen. Auswahl 1 setzt ihn fort.' -ForegroundColor Yellow }
    }
}

function Set-TestEnvironment {
    # Only this process and its children. Never invoke the production startup script.
    $env:SPRING_PROFILES_ACTIVE = 'dev'
    $env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:pardurdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE'
    $env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.h2.Driver'
    $env:SPRING_DATASOURCE_USERNAME = 'sa'
    $env:SPRING_DATASOURCE_PASSWORD = ''
    $env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'create-drop'
    $env:SPRING_FLYWAY_ENABLED = 'false'
    $env:APP_DISCORD_WEBHOOK_URL = ''
    $env:SPRING_APPLICATION_JSON = ''
    $env:SPRING_CONFIG_LOCATION = ''
    $env:SPRING_CONFIG_ADDITIONAL_LOCATION = ''
    $env:SPRING_CONFIG_NAME = ''
    $env:SPRING_PROFILES_INCLUDE = ''
    $env:JAVA_TOOL_OPTIONS = ''
    $env:JDK_JAVA_OPTIONS = ''
    $env:_JAVA_OPTIONS = ''
}

function Assert-TestPorts {
    foreach ($port in 8201..8204) {
        $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
        try { $listener.Start() }
        catch { throw "Testport $port ist belegt. Bitte den anderen Testlauf beenden; es wird kein fremder Prozess beendet." }
        finally { $listener.Stop() }
    }
}

function Prepare-Tools([bool]$CheckOnly) {
    Refresh-Path
    $node = Find-Node
    if (!$node -and !$CheckOnly) {
        Ask-Install 'Node.js LTS' 'OpenJS.NodeJS.LTS' 'https://nodejs.org/'
        $node = Find-Node
    }
    $jdk = Find-Jdk
    if (!$jdk -and !$CheckOnly) {
        Ask-Install 'Java JDK 21' 'EclipseAdoptium.Temurin.21.JDK' 'https://adoptium.net/'
        $jdk = Find-Jdk
    }
    $mvn = Find-Maven
    if (!$mvn -and !$CheckOnly) { $mvn = Install-PortableMaven }
    if ($node) { Add-ToolPath (Split-Path -Parent $node) }
    if ($jdk) { $env:JAVA_HOME=$jdk; Add-ToolPath (Join-Path $jdk 'bin') }
    if ($mvn) { $env:MAVEN_CMD=$mvn }
    Write-Host ("Node.js: " + $(if($node){$node}else{'FEHLT'}))
    Write-Host ("Java JDK: " + $(if($jdk){$jdk}else{'FEHLT'}))
    Write-Host ("Maven: " + $(if($mvn){$mvn}else{'FEHLT'}))
    if (!$node -or !$jdk -or !$mvn) { throw 'Erforderliche Werkzeuge fehlen. Den Starter erneut oeffnen und die Installation bestaetigen.' }

    $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if (!$npm) { throw 'npm fehlt. Node.js LTS bitte vollstaendig installieren.' }
    $hasPlaywright = Has-Playwright
    if (!$hasPlaywright -and !$CheckOnly) {
        Write-Host 'Installiere die im Projekt festgelegten Testpakete (npm ci)...'
        & $npm.Source ci
        if ($LASTEXITCODE -ne 0) { throw 'npm ci fehlgeschlagen.' }
        $hasPlaywright=Has-Playwright
    }
    $chrome = Find-Chrome
    if ($chrome) { $env:PLAYWRIGHT_CHROME = $chrome }
    elseif ($hasPlaywright -and !(Has-PlaywrightBrowser) -and !$CheckOnly) {
        Write-Host 'Installiere Playwright Chromium...'
        & node.exe (Join-Path $Root 'node_modules/@playwright/test/cli.js') install chromium
        if ($LASTEXITCODE -ne 0) { throw 'Browser-Installation fehlgeschlagen.' }
    }
    $browserOk = $chrome -or ($hasPlaywright -and (Has-PlaywrightBrowser))
    Write-Host ("Playwright: " + $(if($hasPlaywright){'OK'}else{'FEHLT'}))
    Write-Host ("Browser: " + $(if($chrome){$chrome}elseif($browserOk){'Playwright Chromium'}else{'FEHLT'}))
    if (!$hasPlaywright -or !$browserOk) { throw 'Playwright oder Browser fehlen. Im normalen Startmodus werden sie eingerichtet.' }
}

try {
    if (!(Test-Path -LiteralPath $Runner)) { throw 'Testskript fehlt. Bitte den kompletten Pardur-Projektordner verwenden.' }
    Write-Host 'Pardur - Lokaler Playwright-Teststarter' -ForegroundColor Cyan
    Write-Host 'Kein IntelliJ erforderlich. Nur H2-Testdatenbank, kein Discord-Versand.'
    if ($Mode -eq 'Menu') {
        Write-Host ''
        Write-Host '[1] Alle noch offenen Tests ausfuehren (Fortsetzen)'
        Write-Host '[2] Nur die naechsten 32 Tests ausfuehren'
        Write-Host '[3] Gespeicherten Teststand anzeigen'
        Write-Host '[4] Neuen vollstaendigen Testlauf beginnen'
        Write-Host '[5] Werkzeuge pruefen (keine Downloads)'
        Write-Host '[0] Beenden'
        $choice = Read-Host 'Auswahl [1]'
        switch ($choice) {
            '' {$Mode='Resume'}
            '1' {$Mode='Resume'}
            '2' {$Mode='Next'}
            '3' {$Mode='Status'}
            '4' {$Mode='New'}
            '5' {$Mode='Check'}
            '0' {exit 0}
            default {throw 'Ungueltige Auswahl.'}
        }
    }
    if ($Mode -eq 'Status') {
        Show-SavedStatus
        exit 0
    }
    Prepare-Tools ($Mode -eq 'Check')
    if ($Mode -eq 'Check') { Write-Host 'Alle Werkzeuge vorhanden.' -ForegroundColor Green; exit 0 }
    Set-TestEnvironment
    Assert-TestPorts
    $runnerArgs = @()
    if ($Mode -eq 'Next') {$runnerArgs += '--limit=4'}
    if ($Mode -eq 'New') {
        if ((Read-Host 'Neuen Lauf beginnen? Alte Berichte bleiben erhalten (j/N)') -notmatch '^(j|ja)$') {exit 0}
        $runnerArgs += '--new'
    }
    Write-Host 'Starte Testlauf. Abgeschlossene Pakete bleiben auch bei Strg+C erhalten.'
    Write-Host 'Die Berichte liegen in target/playwright-resume/.'
    & node.exe $Runner @runnerArgs
    $result=$LASTEXITCODE
    Write-Host "Testlauf beendet (Status $result)."
    Show-SavedStatus
    exit $result
} catch {
    Write-Host "FEHLER: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
