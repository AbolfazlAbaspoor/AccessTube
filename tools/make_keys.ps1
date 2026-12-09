# Creates the release signing key and the 4 GitHub Secret files.
# Run it ONCE. Back up the output folder in several safe places.
$ErrorActionPreference = 'Stop'

$tools   = 'D:\Android Tools'
$keytool = Join-Path $tools 'jdk\bin\keytool.exe'
$outDir  = Join-Path $tools 'output\signing-keys'
$alias   = 'accesstube'

if (-not (Test-Path $keytool)) { Write-Host "keytool.exe not found: $keytool"; exit 1 }
New-Item -ItemType Directory -Force $outDir | Out-Null

$keystore = Join-Path $outDir 'accesstube-release.keystore'
if (Test-Path $keystore) {
    Write-Host "A keystore already exists: $keystore"
    Write-Host 'Refusing to overwrite it. Delete it yourself only if you are sure.'
    exit 1
}

# Random 24-character letters+digits password (no special characters, safe everywhere).
$chars = [char[]]'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$bytes = New-Object byte[] 24
$rng = New-Object System.Security.Cryptography.RNGCryptoServiceProvider
$rng.GetBytes($bytes)
$password = -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })

& $keytool -genkeypair -keystore $keystore -storetype PKCS12 -alias $alias `
    -keyalg RSA -keysize 2048 -validity 10000 `
    -storepass $password -keypass $password -dname 'CN=AccessTube'
if ($LASTEXITCODE -ne 0) { Write-Host 'keytool failed.'; exit 1 }

function Save($name, $value) {
    [IO.File]::WriteAllText((Join-Path $outDir $name), $value)
}
Save 'KEYSTORE_BASE64.txt'   ([Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore)))
Save 'KEYSTORE_PASSWORD.txt' $password
Save 'KEY_ALIAS.txt'         $alias
Save 'KEY_PASSWORD.txt'      $password   # PKCS12 uses the same password for store and key

Write-Host ''
Write-Host "Done. Files are in: $outDir"
Write-Host 'Create 4 GitHub Secrets, each one = the full content of the file with the same name.'
Write-Host 'BACK UP this whole folder. If it is lost you can never update installed apps.'
