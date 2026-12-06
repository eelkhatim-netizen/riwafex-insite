@echo off
rem Riwafex InSite - puts a "Riwafex InSite" icon on your Desktop and in the Start menu.
rem Run this again if you move the folder.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0make-shortcut.ps1"
if errorlevel 1 ( echo Could not create the shortcut. & pause & exit /b 1 )
echo.
echo   Done. "Riwafex InSite" is now on your Desktop and in the Start menu.
echo   Tip: right-click it and choose "Pin to taskbar".
echo.
pause
