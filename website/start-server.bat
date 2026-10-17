@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion

rem ============================================================
rem  Bookkeeper static site - local preview launcher (Windows)
rem  (Plain ASCII on purpose: works on every Windows codepage.)
rem
rem  PORT is NOT hardcoded in this file:
rem    * default source : config\server-config.bat  (set PORT=8000)
rem    * quick override : start-server.bat 9000
rem  If a port conflict happens on another machine, only edit
rem  config\server-config.bat - nothing else.
rem ============================================================

cd /d "%~dp0"

set "SITE_DIR=%CD%"
set "CONFIG_FILE=%SITE_DIR%\config\server-config.bat"

rem ---------- 1. read the port configuration ----------
set "PORT="
set "PORT_SOURCE=config\server-config.bat"

if not "%~1"=="" (
  set "PORT=%~1"
  set "PORT_SOURCE=command line argument"
) else (
  if exist "!CONFIG_FILE!" (
    call "!CONFIG_FILE!"
  ) else (
    echo [ERROR] Config file not found:
    echo         !CONFIG_FILE!
    echo         Create it with this single line and run again:
    echo.
    echo             set PORT=8000
    echo.
    pause
    exit /b 1
  )
)

if "!PORT!"=="" (
  echo [ERROR] PORT is not set in the config file:
  echo         !CONFIG_FILE!
  echo         Expected content: set PORT=8000
  echo.
  pause
  exit /b 1
)

echo Bookkeeper website starting...
echo Port: !PORT!
echo Source: !PORT_SOURCE!
echo.

rem ---------- 2. check python ----------
where python >nul 2>nul
if errorlevel 1 (
  echo [ERROR] "python" was not found in PATH.
  echo         Install Python 3 first ^(tick "Add python.exe to PATH"^),
  echo         then run this script again.
  echo.
  pause
  exit /b 1
)

rem ---------- 3. check whether the port is already in use ----------
netstat -ano | findstr /r /c:"LISTENING" | findstr /c:":!PORT! " >nul
if not errorlevel 1 (
  echo [WARN] Port !PORT! is already in use - the site was NOT started.
  echo        Open config\server-config.bat, change PORT to another value
  echo        ^(for example 9000^), save the file and run this script again.
  echo.
  pause
  exit /b 1
)

echo Site directory: !SITE_DIR!
echo URL           : http://localhost:!PORT!
echo Stop          : press Ctrl + C
echo.

start "" "http://localhost:!PORT!"
python -m http.server !PORT!
set "EXIT_CODE=%ERRORLEVEL%"

if not "%EXIT_CODE%"=="0" (
  echo.
  echo [WARN] The web server exited with code %EXIT_CODE%.
  echo        The port may be busy, or it may fall inside the Windows
  echo        reserved port range. Check with:
  echo            netsh interface ipv4 show excludedportrange protocol=tcp
  echo        Fix: edit config\server-config.bat and change PORT.
  echo.
  pause
  exit /b %EXIT_CODE%
)

echo.
echo Server stopped.
pause
