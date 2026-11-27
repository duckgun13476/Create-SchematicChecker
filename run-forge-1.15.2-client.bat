@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0gradle\run-legacy-forge-client.ps1" 1.15.2 %*
exit /b %ERRORLEVEL%
