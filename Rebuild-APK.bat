@echo off
setlocal
title Youtubly - rebuild APK
cd /d "%~dp0"
rem Fully automatic: no questions, no key press. The window closes by itself.
rem If something goes wrong, build-error.txt opens.
set "SETUP_AUTO=1"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup\Setup-Youtubly.ps1" -Mode rebuild
set "RESULT=%ERRORLEVEL%"
ping -n 16 127.0.0.1 >nul
exit /b %RESULT%
