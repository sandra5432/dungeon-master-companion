@echo off
setlocal
cd /d "%~dp0"

echo Pardur HTTPS - install automatic Windows service
echo ========================================================
echo Stop start-pardur-https.bat if it is still running.
echo This does not change the existing Pardur autostart.

powershell.exe -NoProfile -Command "if (-not ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { exit 1 }"
if errorlevel 1 (
    echo Please right-click this file and choose Run as administrator.
    pause
    exit /b 1
)

set "PARDUR_CADDY_EXE=%~dp0caddy.exe"
if not exist "%PARDUR_CADDY_EXE%" (
    echo caddy.exe is missing. Put it next to this batch file first.
    pause
    exit /b 1
)
set "PARDUR_CADDY_CONFIG=%~dp0Caddyfile"

"%PARDUR_CADDY_EXE%" validate --config "%PARDUR_CADDY_CONFIG%" --adapter caddyfile
if errorlevel 1 (
    echo Invalid Caddy configuration.
    pause
    exit /b 1
)

powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; try { $name='PardurCaddy'; if (Get-Service -Name $name -ErrorAction SilentlyContinue) { Write-Host 'PardurCaddy already exists. No changes made.'; exit 1 }; if (Get-NetTCPConnection -LocalPort 443 -State Listen -ErrorAction SilentlyContinue) { Write-Host 'Port 443 is already in use. Close the manual Caddy window first.'; exit 1 }; $q=[char]34; $bin=$q+$env:PARDUR_CADDY_EXE+$q+' run --config '+$q+$env:PARDUR_CADDY_CONFIG+$q+' --adapter caddyfile'; New-Service -Name $name -DisplayName 'Pardur HTTPS (Caddy)' -BinaryPathName $bin -StartupType Automatic | Out-Null; Start-Service -Name $name; Write-Host 'Pardur HTTPS service installed and running.'; exit 0 } catch { Write-Error $_; exit 1 }"
if errorlevel 1 (
    echo Service setup failed. See messages above.
    pause
    exit /b 1
)

echo.
echo Caddy will now start automatically with Windows.
echo HTTPS: https://vio-private.dyndns.org/
echo Keep caddy.exe and Caddyfile in this directory.
echo Do not start start-pardur-https.bat in parallel.
pause
endlocal