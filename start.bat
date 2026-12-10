@echo off
title RapidResQ - Local Server
cd /d "%~dp0"

echo ============================================
echo   RapidResQ - Rapid Disaster Response System
echo   Starting local server on port 8080...
echo ============================================
echo.

REM --- 1) Java check ---
where java >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Java was not found on this computer.
    echo         Install JDK 21 from https://adoptium.net, then run this file again.
    echo.
    pause
    exit /b 1
)

REM --- 2) Locate Maven: bundled here, sibling folder, then PATH ---
set "MVN_CMD="
if exist "%~dp0apache-maven-3.9.9\bin\mvn.cmd" set "MVN_CMD=%~dp0apache-maven-3.9.9\bin\mvn.cmd"
if not defined MVN_CMD if exist "%~dp0..\apache-maven-3.9.9\bin\mvn.cmd" set "MVN_CMD=%~dp0..\apache-maven-3.9.9\bin\mvn.cmd"
if not defined MVN_CMD (
    where mvn >nul 2>nul && set "MVN_CMD=mvn"
)
if not defined MVN_CMD (
    echo [ERROR] Maven was not found.
    echo         Keep the included apache-maven-3.9.9 folder next to this file,
    echo         or install Apache Maven 3.9+ and add it to PATH.
    echo.
    pause
    exit /b 1
)

echo Using Maven: %MVN_CMD%
echo The app opens at http://localhost:8080/index.html
echo Keep this window OPEN while using the app. Press Ctrl+C to stop the server.
echo.

start "" http://localhost:8080/index.html

call "%MVN_CMD%" spring-boot:run

echo.
echo Server stopped.
pause
