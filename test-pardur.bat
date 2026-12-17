@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\start-local-tests.ps1" %*
set "RESULT=%ERRORLEVEL%"
echo.
if not "%RESULT%"=="0" echo Teststarter beendet mit Status %RESULT%. Details stehen oben und in den Testberichten.
pause
exit /b %RESULT%
