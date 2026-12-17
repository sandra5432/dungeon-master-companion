@echo off
setlocal
cd /d "%~dp0"

echo.
echo Pardur HTTPS - automatic certificate management
echo ========================================================
echo Pardur must already be running via start-pardur.bat.
echo Router and Windows Firewall must allow TCP 443 to this PC.
echo.

set "CADDY=%~dp0caddy.exe"
if exist "%CADDY%" goto validate
where caddy.exe >nul 2>&1
if errorlevel 1 (
    echo Caddy is not installed.
    echo Download the Windows version from https://caddyserver.com/download
    echo Put caddy.exe in this directory, then start this batch file again.
    pause
    exit /b 1
)
set "CADDY=caddy.exe"

:validate
"%CADDY%" validate --config "%~dp0Caddyfile" --adapter caddyfile
if errorlevel 1 (
    echo Caddy configuration is not valid.
    pause
    exit /b 1
)

echo.
echo HTTPS address: https://vio-private.dyndns.org/
echo Keep this window running. Certificates renew automatically.
echo Press Ctrl+C to stop the HTTPS proxy.
echo.
"%CADDY%" run --config "%~dp0Caddyfile" --adapter caddyfile
if errorlevel 1 (
    echo Caddy exited with an error. Check the messages above.
    pause
    exit /b 1
)
endlocal