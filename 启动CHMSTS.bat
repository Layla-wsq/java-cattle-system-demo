@echo off
rem ==========================================================================
rem  CHMSTS - one click start. Just double click this file.
rem  Calls scripts\start-demo.ps1 :
rem    detect JDK -> build if needed -> start app -> open browser
rem  Optional args are passed through, for example:
rem    start-demo.bat -Port 8081
rem    (see README for all options)
rem ==========================================================================
setlocal
title CHMSTS Demo
cd /d "%~dp0"

if not exist "%~dp0scripts\start-demo.ps1" (
    echo [ERROR] scripts\start-demo.ps1 not found.
    echo         Please keep this .bat in the project root folder.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-demo.ps1" %*
if errorlevel 1 (
    echo.
    echo [FAILED] Startup failed. See the messages above or logs\app.out.log
    pause
    exit /b 1
)
exit /b 0