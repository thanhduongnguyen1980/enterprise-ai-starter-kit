@echo off
chcp 65001 >nul
setlocal

set "SCRIPT_DIR=%~dp0scripts"
set "SCRIPT_FILE=%SCRIPT_DIR%\run-active-test.ps1"

if not exist "%SCRIPT_FILE%" (
    echo [ERROR] PowerShell script not found:
    echo "%SCRIPT_FILE%"
    echo.
    pause
    exit /b 1
)

powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT_FILE%" %*
set "EXIT_CODE=%ERRORLEVEL%"

echo.
echo ========================================================
echo Script finished with exit code: %EXIT_CODE%
echo Goi y xem log: dir /b /o-d logs   hoac   powershell -Command "Get-Content logs\latest.log -Tail 100"
echo ========================================================

endlocal & set "LAST_EXIT_CODE=%EXIT_CODE%"

rem Giữ terminal mở để xem log và gõ tiếp lệnh (dùng 'exit' để thoát hẳn)
cmd /k