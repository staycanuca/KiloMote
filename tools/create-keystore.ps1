# Creates the release signing key for LG Cast & Remote and prints the four
# GitHub secrets the "Android build" workflow needs.
#
# Run from PowerShell:   ./tools/create-keystore.ps1
#
# The keystore is written OUTSIDE the repository. Back it up (and the password):
# without the same key, future versions cannot be installed as updates.

param(
    [string]$OutDir = (Join-Path $env:USERPROFILE ".android-keys"),
    [string]$Alias = "lgcastremote"
)

$ErrorActionPreference = "Stop"
$keytool = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\keytool.exe" } else { "keytool" }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$jks = Join-Path $OutDir "lgcastremote-release.jks"
if (Test-Path $jks) { throw "$jks already exists. Delete it yourself first if you really want a new key." }

$secure = Read-Host "Choose a keystore password (min. 6 characters)" -AsSecureString
$pass = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
if ($pass.Length -lt 6) { throw "Password too short." }

& $keytool -genkeypair -v -keystore $jks -storetype PKCS12 -alias $Alias `
    -keyalg RSA -keysize 4096 -validity 10000 `
    -storepass $pass -keypass $pass `
    -dname "CN=LG Cast & Remote, O=Personal, C=RO"
if ($LASTEXITCODE -ne 0) { throw "keytool failed" }

$b64File = "$jks.base64.txt"
[Convert]::ToBase64String([IO.File]::ReadAllBytes($jks)) | Set-Content -NoNewline -Encoding ascii $b64File

Write-Host ""
Write-Host "Keystore: $jks"
Write-Host "Add these secrets on GitHub (repo > Settings > Secrets and variables > Actions > New repository secret):"
Write-Host "  KEYSTORE_BASE64   = contents of $b64File"
Write-Host "  KEYSTORE_PASSWORD = the password you just typed"
Write-Host "  KEY_ALIAS         = $Alias"
Write-Host "  KEY_PASSWORD      = the same password"
Write-Host ""
Write-Host "With the GitHub CLI instead:"
Write-Host "  gh secret set KEYSTORE_BASE64 < `"$b64File`""
Write-Host "  gh secret set KEYSTORE_PASSWORD"
Write-Host "  gh secret set KEY_ALIAS --body $Alias"
Write-Host "  gh secret set KEY_PASSWORD"
Write-Host ""
Write-Host "To build a signed APK locally, set KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD, then run ./gradlew assembleRelease"
