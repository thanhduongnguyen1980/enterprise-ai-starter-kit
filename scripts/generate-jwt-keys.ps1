# Generate RSA-2048 keypair for local JWT signing using .NET Framework compatible methods
Add-Type -AssemblyName System.Security

$rsa = [System.Security.Cryptography.RSA]::Create(2048)

# Use ExportRSAPrivateKey/ExportRSAPublicKey for .NET Framework compatibility
$privateKeyBytes = $rsa.ExportRSAPrivateKey()
$privatePem = '-----BEGIN PRIVATE KEY-----' + [Environment]::NewLine + [Convert]::ToBase64String($privateKeyBytes, [Base64FormattingOptions]::InsertLineBreaks) + [Environment]::NewLine + '-----END PRIVATE KEY-----'

$publicKeyBytes = $rsa.ExportRSAPublicKey()
$publicPem = '-----BEGIN PUBLIC KEY-----' + [Environment]::NewLine + [Convert]::ToBase64String($publicKeyBytes, [Base64FormattingOptions]::InsertLineBreaks) + [Environment]::NewLine + '-----END PUBLIC KEY-----'

# Escape for .env (replace newlines with \n)
$privateEscaped = $privatePem -replace '\r?\n', '\n'
$publicEscaped = $publicPem -replace '\r?\n', '\n'

Write-Host "TFX_JWT_PRIVATE_KEY_PEM=$privateEscaped"
Write-Host "TFX_JWT_PUBLIC_KEY_PEM=$publicEscaped"
Write-Host ""
Write-Host "Add these to your .env file (or run this script and append output to .env)"