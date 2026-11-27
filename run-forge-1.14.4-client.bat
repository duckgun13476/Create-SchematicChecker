@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0gradle\run-legacy-forge-client.ps1" 1.14.4 %*
exit /b %ERRORLEVEL%
