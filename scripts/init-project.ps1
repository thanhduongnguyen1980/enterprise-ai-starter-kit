param(
    [Parameter(Mandatory=$true)][string]$ProjectName,
    [Parameter(Mandatory=$true)][string]$ProjectCode
)

$ErrorActionPreference = "Stop"
$ProjectCodeLower = ($ProjectCode.ToLower() -replace '[^a-z0-9]', '')

if (Test-Path "project-profile.yaml") {
    $content = Get-Content "project-profile.yaml" -Raw
    $content = $content.Replace("{{PROJECT_NAME}}", $ProjectName)
    $content = $content.Replace("{{PROJECT_CODE}}", $ProjectCode)
    $content = $content.Replace("{{PROJECT_CODE_LOWER}}", $ProjectCodeLower)
    Set-Content "project-profile.yaml" $content -Encoding UTF8
    Write-Host "[OK] Updated project-profile.yaml (base_package: com.enterprise.$ProjectCodeLower)"
}

if (-not (Test-Path ".agents/local-env.md") -and (Test-Path ".agents/local-env.example.md")) {
    Copy-Item ".agents/local-env.example.md" ".agents/local-env.md"
    Write-Host "[OK] Created gitignored .agents/local-env.md (edit to match your workstation)"
}

Write-Host "[DONE] Project '$ProjectName' ($ProjectCode) initialized."
