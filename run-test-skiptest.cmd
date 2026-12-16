@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\run-active-test.ps1" -SkipTests %*
exit /b %ERRORLEVEL%
