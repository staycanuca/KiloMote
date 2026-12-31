# Creates the release signing key for LG Cast & Remote and prints the four
# GitHub secrets the "Android build" workflow needs.
#
# Run from PowerShell:   ./tools/create-keystore.ps1
#
# The keystore is written OUTSIDE the repository. The SAME key must sign every
# future version, or Android refuses to install the update. So after this runs:
#   1. Back up the .jks file in at least two places (e.g. a USB drive + a cloud vault).
#   2. Store the password in a password manager.
# Losing either the file or the password means you can never update the app again.

param(
    [string]$OutDir = (Join-Path $env:USERPROFILE ".android-keys"),
    [string]$Alias = "lgcastremote"
)

$ErrorActionPreference = "Stop"

# Find keytool: prefer JAVA_HOME, then PATH, then a JDK checked into .tools next to the repo.
function Resolve-Keytool {
    if ($env:JAVA_HOME) {
        $p = Join-Path $env:JAVA_HOME "bin\keytool.exe"
        if (Test-Path $p) { return $p }
    }
    $onPath = Get-Command keytool -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    $repoRoot = Split-Path -Parent $PSScriptRoot
    $toolsJdk = Join-Path (Split-Path -Parent $repoRoot) ".tools"
    $found = Get-ChildItem $toolsJdk -Recurse -Filter keytool.exe -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match "\\bin\\keytool\.exe$" } | Select-Object -First 1
    if ($found) { return $found.FullName }
    throw "keytool not found. Install a JDK 17+ and set JAVA_HOME, or add keytool to PATH."
}
$keytool = Resolve-Keytool
Write-Host "Using keytool: $keytool"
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

# The SHA-256 fingerprint is the key's permanent identity. Record it: every signed
# release must show this same fingerprint, or it will not install as an update.
Write-Host ""
Write-Host "Key fingerprint (must stay the same for every future update):"
& $keytool -list -v -keystore $jks -alias $Alias -storepass $pass |
    Select-String -Pattern "SHA256:" | ForEach-Object { "  $($_.Line.Trim())" }

# Leave a plain-text reminder next to the keystore (no password in it).
$readme = Join-Path $OutDir "BACKUP-README.txt"
@"
LG Cast & Remote — release signing key
======================================
File:  lgcastremote-release.jks
Alias: $Alias
Created: $(Get-Date -Format 'yyyy-MM-dd')

THIS KEY CANNOT BE REPLACED. Android installs an update only if it is signed
with the same key. If you lose this file OR its password, you can never update
the installed app again — users would have to uninstall and reinstall.

Back up BOTH of these, separately:
  1. This .jks file  -> at least two locations (USB + cloud vault).
  2. The password    -> a password manager (it is NOT stored here).

The .base64.txt file is only the GitHub secret value; it is not a backup by itself
(it is useless without the password).
"@ | Set-Content -Encoding utf8 $readme

Write-Host ""
Write-Host "Keystore:     $jks"
Write-Host "Backup notes: $readme"
Write-Host ""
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
Write-Host "IMPORTANT: once the secrets are on GitHub, delete the local .base64.txt"
Write-Host "(it holds your key): Remove-Item `"$b64File`""
Write-Host ""
Write-Host "To build a signed APK locally, set KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD, then run ./gradlew assembleRelease"
