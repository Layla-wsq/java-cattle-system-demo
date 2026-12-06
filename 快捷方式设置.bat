@echo off
rem ==========================================================================
rem  CHMSTS - shortcut and auto start settings.
rem  Menu: 1 desktop shortcut / 2 enable autostart / 3 disable / 4 open folder
rem  Calls scripts\shortcut-menu.ps1
rem ==========================================================================
setlocal
title CHMSTS Shortcuts
cd /d "%~dp0"

if not exist "%~dp0scripts\shortcut-menu.ps1" (
    echo [ERROR] scripts\shortcut-menu.ps1 not found.
    echo         Please keep this .bat in the project root folder.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\shortcut-menu.ps1" %*
set "rc=%errorlevel%"
echo.
pause
exit /b %rc%