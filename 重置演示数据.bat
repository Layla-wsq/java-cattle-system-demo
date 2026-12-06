@echo off
rem ==========================================================================
rem  CHMSTS - reset demo data.
rem  Calls scripts\reset-demo.ps1 (you must type RESET to confirm).
rem  The application must be running first.
rem  Optional args are passed through:
rem    reset-demo.bat -Seed 2026 -Count 120
rem ==========================================================================
setlocal
title CHMSTS Demo Data Reset
cd /d "%~dp0"

if not exist "%~dp0scripts\reset-demo.ps1" (
    echo [ERROR] scripts\reset-demo.ps1 not found.
    echo         Please keep this .bat in the project root folder.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\reset-demo.ps1" %*
set "rc=%errorlevel%"
if not "%rc%"=="0" echo.
if not "%rc%"=="0" echo [FAILED] exit code %rc%, see messages above.
echo.
pause
exit /b %rc%