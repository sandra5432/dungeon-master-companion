# Build the private Windows source package without starting Java or touching the database.
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$root = (Get-Location).Path
$target = Join-Path $root 'target'
$out = Join-Path $target 'pardur-server'
$stage = Join-Path $target ("pardur-stage-" + [guid]::NewGuid())
$inputs = [ordered]@{
    'start-pardur.bat' = 'scripts/start-server.bat'
    'server.env.local' = 'server.env.local'
    'backend/.env' = 'backend/.env'
    'backend/pom.xml' = 'backend/pom.xml'
    'Caddyfile' = 'Caddyfile'
    'start-pardur-https.bat' = 'start-pardur-https.bat'
}
foreach ($key in 'DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','REMEMBER_ME_KEY','MAVEN_CMD','PORT') {
    if (!(Select-String -Quiet -LiteralPath 'server.env.local' -Pattern "^$key=.+")) {
        throw "Missing server setting: $key"
    }
}
foreach ($private in 'backend/.env','server.env.local') {
    $old = Join-Path $out $private
    if ((Test-Path -LiteralPath $old) -and
        (Get-FileHash -LiteralPath $old).Hash -ne (Get-FileHash -LiteralPath $private).Hash) {
        throw "Private settings differ: $private. Reconcile the two copies first."
    }
}
$encoding = [Console]::OutputEncoding
try {
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    $paths = git -c core.quotepath=false ls-files --cached --others --exclude-standard -- backend/src/main/
} finally {
    [Console]::OutputEncoding = $encoding
}
if ($LASTEXITCODE -ne 0 -or !$paths) { throw 'Cannot enumerate application sources' }
foreach ($path in $paths) {
    if (Test-Path -LiteralPath $path -PathType Leaf) { $inputs[$path] = $path }
}
function Test-PackageContents($folder) {
    if (!(Test-Path -LiteralPath $folder)) { return $false }
    $files = @(Get-ChildItem -LiteralPath $folder -Recurse -File -Force)
    if ($files.Count -ne $inputs.Count) { return $false }
    foreach ($item in $inputs.GetEnumerator()) {
        $file = Join-Path $folder $item.Key
        if (!(Test-Path -LiteralPath $file -PathType Leaf) -or
            (Get-FileHash -LiteralPath $file).Hash -ne (Get-FileHash -LiteralPath $item.Value).Hash) {
            return $false
        }
    }
    return $true
}
if (!(Test-PackageContents $out)) {
    foreach ($item in $inputs.GetEnumerator()) {
        $file = Join-Path $stage $item.Key
        [void][IO.Directory]::CreateDirectory((Split-Path $file -Parent))
        Copy-Item -LiteralPath $item.Value -Destination $file
    }
    if (!(Test-PackageContents $stage)) { throw 'Staged package verification failed' }
    if (Test-Path -LiteralPath $out) {
        $previous = Join-Path $target ("pardur-previous-" + [guid]::NewGuid())
        Move-Item -LiteralPath $out -Destination $previous
        Write-Output "Previous private package preserved at $previous"
    }
    try { Move-Item -LiteralPath $stage -Destination $out }
    catch {
        if ($previous -and !(Test-Path -LiteralPath $out)) {
            Move-Item -LiteralPath $previous -Destination $out
        }
        throw
    }
}
$stats = Get-ChildItem -LiteralPath $out -File -Recurse -Force | Measure-Object Length -Sum
Write-Output "Verified private package $out ($($stats.Count) files, $($stats.Sum) bytes). No deployment performed."
