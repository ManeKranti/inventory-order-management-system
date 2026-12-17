@echo off
setlocal
title Inventory and Order Management System - Run application
cd /d "%~dp0"

echo ================================================================
echo  Inventory and Order Management System
echo  Starting the application with the Maven Wrapper
echo ================================================================
echo.

rem ---- 1. Are we in the project folder? ----
if not exist "pom.xml" goto :no_pom
if not exist "mvnw.cmd" goto :no_wrapper

rem ---- 2. Is Java 21 or newer installed? ----
where java >nul 2>nul
if errorlevel 1 goto :no_java

set "JAVA_VERSION="
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~v"
if not defined JAVA_VERSION goto :no_java

set "JAVA_MAJOR="
for /f "delims=.-" %%m in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%m"
echo Java version found: %JAVA_VERSION%
if %JAVA_MAJOR% LSS 21 goto :old_java

echo Maven Wrapper found: mvnw.cmd
echo.

rem ---- 3. Database settings ----
if defined DB_URL (echo DB_URL is set.) else (echo DB_URL is not set. The default address from application.properties is used.)
if defined DB_USERNAME (echo DB_USERNAME is set.) else (echo DB_USERNAME is not set. The default user from application.properties is used.)
if defined DB_PASSWORD (echo DB_PASSWORD is set.) else (echo WARNING: DB_PASSWORD is not set. The application will try an empty password and will fail to connect.)
echo.

rem ---- 4. Is MySQL listening on the default port 3306? (only a warning) ----
powershell -NoProfile -Command "try { $c = New-Object System.Net.Sockets.TcpClient; $c.Connect('localhost', 3306); $c.Close(); exit 0 } catch { exit 1 }" >nul 2>nul
if errorlevel 1 (echo WARNING: MySQL does not answer on localhost port 3306. Start the MySQL80 service, or ignore this if you use another port.) else (echo MySQL answers on localhost port 3306.)
echo.

echo Starting... Wait for the line "Started InventoryOrderManagementApplication".
echo Then open http://localhost:8080 in your browser.
echo Press Ctrl+C in this window to stop the application.
echo.

call mvnw.cmd spring-boot:run
set "EXITCODE=%errorlevel%"

echo.
echo ================================================================
if "%EXITCODE%"=="0" goto :stopped
goto :failed

:stopped
echo The application has stopped.
goto :end

:failed
echo The application stopped with exit code %EXITCODE%.
echo If you stopped it yourself with Ctrl+C, you can ignore this message.
echo Otherwise read the error messages above. Common causes:
echo   - MySQL is not running: press Win+R, type services.msc, start MySQL80.
echo   - Access denied: DB_PASSWORD or DB_USERNAME is wrong or not set.
echo   - Unknown database: run database\00_create_database_and_user.sql first.
echo   - Port 8080 is already in use: close the other program.
echo   - Libraries could not be downloaded: check your internet connection.
goto :end

:no_pom
echo ERROR: pom.xml was not found in %CD%
echo Put run-app.bat in the project folder, next to pom.xml.
goto :end

:no_wrapper
echo ERROR: mvnw.cmd was not found in %CD%
echo The Maven Wrapper is part of the project. Check that the files mvnw.cmd and the .mvn folder exist.
goto :end

:no_java
echo ERROR: Java was not found.
echo Install JDK 21, then open a new Command Prompt and check with: java -version
goto :end

:old_java
echo ERROR: Java 21 or newer is required. Found version %JAVA_VERSION%.
echo Install JDK 21 and make sure it is the first Java in your PATH.
goto :end

:end
echo ================================================================
echo.
pause
endlocal