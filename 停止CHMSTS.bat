@echo off
rem ==========================================================================
rem  CHMSTS - stop the running instance.
rem  Frees target\ and data\db\ file locks.
rem  Calls scripts\stop-demo.ps1
rem  Optional args: stop-demo.bat -Port 8081 -Force
rem ==========================================================================
setlocal
title CHMSTS Stop
cd /d "%~dp0"

if not exist "%~dp0scripts\stop-demo.ps1" (
    echo [ERROR] scripts\stop-demo.ps1 not found.
    echo         Please keep this .bat in the project root folder.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\stop-demo.ps1" %*
set "rc=%errorlevel%"
echo.
pause
exit /b %rc%
