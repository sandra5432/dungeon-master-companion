@echo off
setlocal
cd /d "%~dp0backend"
set "MVN=F:\_Servers\Webserver\apache-maven-3.9.14\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn.cmd"
echo Testing Pardur OAuth and MCP using an isolated H2 test database.
echo This does not start Pardur or modify the production database.
call "%MVN%" -B "-Dtest=McpOAuthIntegrationTest,McpIntegrationTest,V29McpMigrationTest,V30McpMigrationTest,V31McpStorageMigrationTest" test
if errorlevel 1 (
    echo Tests failed. Do not deploy the OAuth changes yet.
    pause
    exit /b 1
)
echo OAuth and MCP tests passed.
pause
endlocal