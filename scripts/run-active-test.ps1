param(
    [Alias('SkipAutomatedTests')]
    [switch]$SkipTests,
    [switch]$TestsOnly
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$mvnw = Join-Path $root 'mvnw.cmd'
$java = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    Join-Path $env:JAVA_HOME 'bin\java.exe'
} elseif (Get-Command java -ErrorAction SilentlyContinue) {
    (Get-Command java).Source
} else {
    'C:\Program Files\Java\jdk-17\bin\java.exe'
}
$jar  = Join-Path $root 'backend\target\tfx-backend-0.1.0-SNAPSHOT.jar'

if (-not (Test-Path (Join-Path $root '.env'))) {
    throw "Thieu file .env o thu muc goc ($root)."
}

Push-Location $root
$be = $null
$fe = $null

try {
    if (-not $SkipTests) {
        Write-Host "[1/3] Chay test tuan tu BE + FE qua Maven..." -ForegroundColor Cyan
        & $mvnw -B -o test
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    }

    if ($TestsOnly) {
        Write-Host "Da chay xong test BE + FE." -ForegroundColor Green
        return
    }

    Write-Host "[2/3] Dong goi Backend JAR moi nhat..." -ForegroundColor Cyan
    & $mvnw -B -o -pl backend package -DskipTests
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "[3/3] Khoi chay Backend (8080) & Frontend (5173)..." -ForegroundColor Cyan
    $be = Start-Process $java -ArgumentList '-Xmx1g', '-jar', $jar, '--spring.profiles.active=local' -WorkingDirectory $root -PassThru -NoNewWindow

    $ready = $false
    for ($i = 0; $i -lt 45; $i++) {
        if ($be.HasExited) {
            $be.WaitForExit()
            throw "Backend dung som (exit=$($be.ExitCode))."
        }
        try {
            if ((Invoke-WebRequest 'http://localhost:8080/actuator/health/readiness' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200) {
                $ready = $true
                break
            }
        } catch { Start-Sleep 1 }
    }
    if (-not $ready) {
        throw "Backend readiness probe did not return 200 within 45 seconds."
    }

    $fe = Start-Process 'cmd.exe' -ArgumentList '/c', 'npm run dev' -WorkingDirectory (Join-Path $root 'frontend') -PassThru -NoNewWindow

    Write-Host ""
    Write-Host "SAN SANG TEST: http://localhost:5173  (Backend: http://localhost:8080)" -ForegroundColor Green
    Write-Host "Kich ban test: docs/operations/local-manual-test-guide.md | Mat khau DEV: TFX_DEV_SEED_PASSWORD trong .env"
    Read-Host "Nhan ENTER de dung ca 2 server"
}
finally {
    if ($be -and -not $be.HasExited) { Stop-Process -Id $be.Id -Force -ErrorAction SilentlyContinue }
    if ($fe -and -not $fe.HasExited) { taskkill /PID $fe.Id /T /F 2>$null | Out-Null }
    Get-NetTCPConnection -LocalPort 8080,5173 -State Listen -ErrorAction SilentlyContinue |
        ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
    Pop-Location
}
