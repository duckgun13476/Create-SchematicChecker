@echo off
call "%~dp0build.cmd" allworkPackageAllVersions %*
exit /b %ERRORLEVEL%
