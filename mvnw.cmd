@echo off
setlocal

if not defined JAVA_HOME (
    if exist "C:\Program Files\Java\jdk-17\bin\java.exe" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-17"
    )
)

if not defined MAVEN_OPTS (
    set "MAVEN_OPTS=-Xmx2g"
)

set "CACHED_MVN=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.9\apache-maven-3.9.9\bin\mvn.cmd"
if exist "%CACHED_MVN%" goto :run_cached

where mvn.cmd >nul 2>nul
if errorlevel 1 goto :missing_mvn
call mvn.cmd %*
exit /b %ERRORLEVEL%

:run_cached
call "%CACHED_MVN%" %*
exit /b %ERRORLEVEL%

:missing_mvn
echo [ERROR] Maven 3.9.9 not found in "%CACHED_MVN%" or on PATH.
echo Please install Apache Maven 3.9+ or ensure the cached distribution exists.
exit /b 1
