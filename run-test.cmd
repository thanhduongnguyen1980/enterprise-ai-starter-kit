@echo off
setlocal

set "SCRIPT_DIR=%~dp0scripts"
set "SCRIPT_FILE=%SCRIPT_DIR%\run-active-test.ps1"

if not exist "%SCRIPT_FILE%" (
    echo [ERROR] PowerShell script not found:
    echo "%SCRIPT_FILE%"
    exit /b 1
)

powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT_FILE%" %*
set "EXIT_CODE=%ERRORLEVEL%"

endlocal & exit /b %EXIT_CODE%
