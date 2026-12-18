# Generate RSA-2048 PKCS#8 private + X.509 public PEM keypair for local/staging JWT signing
$ErrorActionPreference = 'Stop'

$rsa = [System.Security.Cryptography.RSA]::Create(2048)
$hasPkcs8 = ($rsa.PSObject.Methods.Match('ExportPkcs8PrivateKey').Count -gt 0) -and ($rsa.PSObject.Methods.Match('ExportSubjectPublicKeyInfo').Count -gt 0)

if ($hasPkcs8) {
    $privateBytes = $rsa.ExportPkcs8PrivateKey()
    $publicBytes  = $rsa.ExportSubjectPublicKeyInfo()
    $privatePem = "-----BEGIN PRIVATE KEY-----`n" + [Convert]::ToBase64String($privateBytes, [Base64FormattingOptions]::InsertLineBreaks) + "`n-----END PRIVATE KEY-----"
    $publicPem  = "-----BEGIN PUBLIC KEY-----`n" + [Convert]::ToBase64String($publicBytes, [Base64FormattingOptions]::InsertLineBreaks) + "`n-----END PUBLIC KEY-----"
} elseif (Get-Command openssl -ErrorAction SilentlyContinue) {
    $tmpPriv = [System.IO.Path]::GetTempFileName()
    try {
        & openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out $tmpPriv 2>$null
        if ($LASTEXITCODE -ne 0) { throw "openssl genpkey failed." }
        $privatePem = (Get-Content -Raw $tmpPriv).Trim()
        $publicPem  = ((& openssl pkey -in $tmpPriv -pubout 2>$null) -join "`n").Trim()
        if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($publicPem)) { throw "openssl pkey -pubout failed." }
    } finally {
        Remove-Item -Path $tmpPriv -Force -ErrorAction SilentlyContinue
    }
} else {
    throw "PKCS#8 export requires PowerShell 7+ (.NET 6+) or 'openssl' in PATH. Windows PowerShell 5.1 (.NET Framework) does not support ExportPkcs8PrivateKey."
}

$privateEscaped = $privatePem -replace '\r?\n', '\n'
$publicEscaped  = $publicPem -replace '\r?\n', '\n'

Write-Output "TFX_JWT_PRIVATE_KEY_PEM=$privateEscaped"
Write-Output "TFX_JWT_PUBLIC_KEY_PEM=$publicEscaped"
Write-Output "TFX_JWT_KEY_ID=tfx-key-$(Get-Date -Format 'yyyyMMdd')"
