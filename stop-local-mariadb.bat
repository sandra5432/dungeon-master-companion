@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\local-mariadb.ps1" -Action Stop
if errorlevel 1 (
    pause
    exit /b 1
)
