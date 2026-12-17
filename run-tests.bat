@echo off
setlocal
title Inventory and Order Management System - Run tests
cd /d "%~dp0"

echo ================================================================
echo  Inventory and Order Management System
echo  Running all automated tests (mvnw.cmd clean test)
echo ================================================================
echo.
echo IMPORTANT: the tests use the real MySQL database and expect the original sample data.
echo Before you continue, reset it: run database\01_schema.sql and then database\02_sample_data.sql.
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

rem ---- 3. Database settings ----
if defined DB_PASSWORD (echo DB_PASSWORD is set.) else (echo WARNING: DB_PASSWORD is not set. The tests will fail to connect to MySQL.)
echo.

pause

call mvnw.cmd clean test
set "EXITCODE=%errorlevel%"

echo.
echo ================================================================
if "%EXITCODE%"=="0" goto :success
goto :failure

:success
echo  BUILD SUCCESS
echo  All tests passed.
goto :end

:failure
echo  BUILD FAILURE
echo  Exit code: %EXITCODE%
echo  Scroll up and look for lines with ERROR or FAIL.
echo  Detailed reports are in the folder target\surefire-reports
echo  Common causes:
echo   - The database does not have the original sample data. Reset it with 01_schema.sql and 02_sample_data.sql.
echo   - MySQL is not running, or DB_PASSWORD is wrong or not set.
echo   - A compile error in a Java file.
goto :end

:no_pom
echo ERROR: pom.xml was not found in %CD%
echo Put run-tests.bat in the project folder, next to pom.xml.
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