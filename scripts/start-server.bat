@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
if not exist "server.env.local" exit /b 1
for /f "usebackq delims=" %%L in ("server.env.local") do set "%%L"
set "SERVER_ADDRESS=127.0.0.1"
set "SERVER_SERVLET_SESSION_COOKIE_SECURE=true"
for %%V in (DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD REMEMBER_ME_KEY) do (
    if not defined %%V (
        echo Missing environment variable: %%V
        exit /b 1
    )
)
if not defined PORT set "PORT=3000"
if not defined MAVEN_CMD set "MAVEN_CMD=mvn.cmd"
cd /d "%~dp0backend" || exit /b 1
java -version || exit /b 1
call "%MAVEN_CMD%" -version || exit /b 1

echo Production startup runs all pending Flyway migrations.
echo Before any migration, create a fresh manual database backup and
echo confirm its restorability and the full release gate with the operator.
echo If any check is missing, STOP.
call "%MAVEN_CMD%" clean package -Dmaven.test.skip=true
if errorlevel 1 exit /b 1
set "JAR=target\pardur-app-0.0.1-SNAPSHOT.jar"
if not exist "%JAR%" exit /b 1

rem Spring resolves this literal placeholder. Never expand secrets in cmd.
java -Dspring.profiles.active=prod "-Dapp.remember-me-key=${REMEMBER_ME_KEY}" -jar "%JAR%"
exit /b %errorlevel%
