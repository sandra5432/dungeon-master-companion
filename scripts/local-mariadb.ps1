param([Parameter(Mandatory)][ValidateSet('Start','Stop','Prepare')][string]$Action)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$homeDir = Join-Path $root '.local-mariadb'
$dist = 'mariadb-10.5.8-winx64'
$bin = Join-Path $homeDir "$dist/bin"
$data = Join-Path $homeDir 'data'
$keyFile = Join-Path $homeDir 'root.dpapi'
$jar = Join-Path $root 'backend/target/pardur-app-0.0.1-SNAPSHOT.jar'
$port = 33077
$schema = 'pardur_local_test'
$mode = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_AUTO_CREATE_USER'
$clientArgs = @('--no-defaults','--protocol=tcp','-h127.0.0.1',"-P$port",'-uroot')
$tag = '-Dpardur.instance=local-mariadb-33077'

function Initialize-PardurLocal {
    if (!(Test-Path -LiteralPath $jar)) { throw 'Backend JAR fehlt. Zuerst lokal mit Maven package bauen.' }
    if (!(Test-Path -LiteralPath $homeDir)) { New-Item -ItemType Directory -Path $homeDir | Out-Null }
    if (!(Test-Path -LiteralPath "$bin/mysqld.exe")) {
        $archive = Join-Path $root "target/maria1058/$dist.zip"
        if (!(Test-Path -LiteralPath $archive)) { throw "MariaDB-Archiv fehlt: $archive. Siehe docs/development/testing.md" }
        if ((Get-FileHash -LiteralPath $archive).Hash -ne '0cb42847637a321740b4776b630a0ab9fea226834db17923b3c8bef341c6b89d') {
            throw 'Falsche MariaDB-Pruefsumme'
        }
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        [IO.Compression.ZipFile]::ExtractToDirectory($archive,$homeDir)
    }
    if (!(Test-Path -LiteralPath $keyFile)) {
        if (Test-Path -LiteralPath $data) { throw 'Vorhandene Daten ohne lokalen Schluessel. Abbruch.' }
        $bytes = New-Object byte[] 32
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        $secret = [BitConverter]::ToString($bytes).Replace('-','')
        ConvertTo-SecureString $secret -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $keyFile
    }
    if (!(Test-Path -LiteralPath $data)) {
        $password = Get-PardurSecret
        & "$bin/mariadb-install-db.exe" "--datadir=$data" "--password=$password" "--port=$port" | Out-Null
        if ($LASTEXITCODE) { throw 'Lokale Initialisierung fehlgeschlagen' }
    }
}

function Get-PardurSecret {
    $secure = Get-Content -LiteralPath $keyFile | ConvertTo-SecureString
    return [Net.NetworkCredential]::new('', $secure).Password
}

function Invoke-PardurSql([string]$sql) {
    $env:MYSQL_PWD = Get-PardurSecret
    try {
        $result = & "$bin/mysql.exe" @clientArgs -BN --connect-timeout=3 "--execute=$sql"
        if ($LASTEXITCODE) { throw 'Lokale SQL-Pruefung fehlgeschlagen' }
        return $result
    } finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
}

function Get-PardurListener([int]$number) {
    $listeners = @(Get-NetTCPConnection -State Listen -LocalPort $number -ErrorAction SilentlyContinue)
    if (!$listeners.Count) { return }
    if ($listeners.Count -ne 1 -or $listeners[0].LocalAddress -ne '127.0.0.1') { throw "Port $number anderweitig belegt" }
    $owner = $listeners[0].OwningProcess
    $info = Get-CimInstance Win32_Process -Filter "ProcessId=$owner"
    if ($number -eq $port) {
        if ($info.ExecutablePath -ne (Join-Path $bin 'mysqld.exe') -or !$info.CommandLine.Contains("--datadir=$data")) { throw 'Fremder Datenbankprozess' }
        $settings = Invoke-PardurSql 'SELECT VERSION(),@@port,@@GLOBAL.sql_mode,@@SESSION.sql_mode,@@explicit_defaults_for_timestamp,@@character_set_server,@@collation_server'
        if ($settings -ne "10.5.8-MariaDB`t$port`t$mode`t$mode`t0`tutf8`tutf8_general_ci") { throw 'Unerwartete Datenbankkonfiguration' }
    } elseif ($info.Name -ne 'java.exe' -or !$info.CommandLine.Contains($tag) -or !$info.CommandLine.Contains($jar)) {
        throw 'Port 8080 belegt. Fremde App bleibt unveraendert.'
    }
    return Get-Process -Id $owner
}

function Start-PardurProcess($exe, $params, $name) {
    return Start-Process -FilePath $exe -ArgumentList $params -WorkingDirectory $homeDir -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput "$homeDir/$name.log" -RedirectStandardError "$homeDir/$name.err.log"
}

function Wait-PardurProcess($proc, $number) {
    for ($i=0; $i -lt 90; $i++) {
        if ($proc.HasExited) { throw "Prozess beendet. Siehe Logs in $homeDir" }
        $listener = Get-PardurListener $number
        if ($listener -and $listener.Id -eq $proc.Id) { return }
        Start-Sleep -Seconds 1
    }
    throw "Timeout auf Port $number. Siehe Logs in $homeDir"
}

function Stop-PardurDatabase {
    $db = Get-PardurListener $port
    if (!$db) { return }
    $env:MYSQL_PWD = Get-PardurSecret
    try {
        & "$bin/mysqladmin.exe" @clientArgs shutdown
        if ($LASTEXITCODE -or !$db.WaitForExit(20000)) { throw 'MariaDB nicht beendet' }
    } finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
}

if ($Action -eq 'Stop') {
    $app = Get-PardurListener 8080
    if ($app) {
        $app.Kill()
        if (!$app.WaitForExit(10000)) { throw 'Java nicht beendet' }
    }
    Stop-PardurDatabase
    Write-Host 'Lokales Pardur und MariaDB gestoppt. Daten bleiben erhalten.'
    exit 0
}

Initialize-PardurLocal
if ($Action -eq 'Prepare') { exit 0 }
foreach ($path in @("$homeDir/.env","$homeDir/backend/.env")) {
    if (Test-Path -LiteralPath $path) { throw 'Keine .env im isolierten Testverzeichnis erlaubt.' }
}
Get-ChildItem Env: | Where-Object Name -Match '^(SPRING_|DB_|MYSQL_|DISCORD_|APP_|JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|_JAVA_OPTIONS)' |
    ForEach-Object { [Environment]::SetEnvironmentVariable($_.Name,$null,'Process') }
$java = (Get-Command java.exe).Source
$app = Get-PardurListener 8080
$db = Get-PardurListener $port
if ($app) {
    if (!$db) { throw 'App ohne MariaDB. Bitte zuerst lokal stoppen.' }
}
if (!$db) {
    $db = Start-PardurProcess "$bin/mysqld.exe" @('--no-defaults',"`"--datadir=$data`"",'--bind-address=127.0.0.1',
        "--port=$port","--sql-mode=$mode",'--character-set-server=utf8','--collation-server=utf8_general_ci',
        '--explicit-defaults-for-timestamp=0','--console') 'database'
    Wait-PardurProcess $db $port
}
Invoke-PardurSql "CREATE DATABASE IF NOT EXISTS $schema CHARACTER SET utf8 COLLATE utf8_general_ci"
if (!$app) {
    $env:SPRING_DATASOURCE_PASSWORD = Get-PardurSecret
    $env:APP_REMEMBERMEKEY = [guid]::NewGuid().ToString('N')
    $app = Start-PardurProcess $java @($tag,'-jar',"`"$jar`"",'--spring.profiles.active=local-mariadb',
        '--spring.config.location=classpath:/application.yml','--server.address=127.0.0.1','--server.port=8080',
        "--spring.datasource.url=jdbc:mysql://127.0.0.1:$port/${schema}?useSSL=false&serverTimezone=UTC",
        '--spring.datasource.username=root','--spring.flyway.enabled=true','--spring.jpa.hibernate.ddl-auto=validate',
        '--app.discord.webhook-url=','--app.discord.public-base-url=http://127.0.0.1:8080') 'app'
    Wait-PardurProcess $app 8080
}
$marker = Join-Path $homeDir 'data/seeded-v1'
if (!(Test-Path -LiteralPath $marker)) {
    $seed = (Select-String -LiteralPath "$root/backend/src/main/resources/import.sql" -Pattern "^INSERT INTO users .*VALUES \('user',").Line
    if ($seed -notmatch '\$2[aby]\$\d{2}\$[./A-Za-z0-9]{53}') { throw 'Testbenutzer fehlt' }
    $hash = $Matches[0]
    Invoke-PardurSql "INSERT INTO $schema.users (username,password,role,must_change_password,color_hex) SELECT 'user','$hash','USER',0,'#2a9a68' WHERE NOT EXISTS (SELECT 1 FROM $schema.users WHERE username='user')"
    Set-Content -LiteralPath $marker -Value 'synthetic'
}
$itemsMarker = Join-Path $homeDir 'data/items-v1'
if (!(Test-Path -LiteralPath $itemsMarker)) {
    if ((Invoke-PardurSql "SELECT COUNT(*) FROM $schema.items") -eq '0') {
        Invoke-PardurSql @"
USE pardur_local_test;
START TRANSACTION;
INSERT INTO items (name,price,description) VALUES
('Heiltrank',50,'Stellt 2W4+2 Trefferpunkte wieder her.'),
('Trank des Fliegens',500,'Testobjekt mit Fluggeschwindigkeit.'),
('Seil',1,'15 Meter Hanfseil.');
INSERT INTO item_tags (item_id,tag_name)
SELECT id, IF(name='Seil','ausruestung','trank') FROM items WHERE name IN ('Seil','Heiltrank','Trank des Fliegens');
COMMIT;
"@
    }
    Set-Content -LiteralPath $itemsMarker -Value 'synthetic'
}
$response = Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:8080/' -TimeoutSec 10
Write-Host "Pardur lokal: http://127.0.0.1:8080/ (HTTP $($response.StatusCode))"
Write-Host "MariaDB 10.5.8: 127.0.0.1:$port / $schema"
