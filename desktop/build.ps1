# Build and run the KiloMote desktop remote on Windows.
# Usage:
#   powershell -ExecutionPolicy Bypass -File desktop\build.ps1 [run|test|build|dist|msi]
param(
    [ValidateSet("run", "test", "build", "dist", "msi")]
    [string]$Action = "run"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$jdkCandidates = @(
    "$env:ProgramFiles\Eclipse Adoptium",
    "$env:ProgramFiles\Microsoft",
    "$env:ProgramFiles\Android\Android Studio\jbr",
    "$env:LOCALAPPDATA\Programs\Eclipse Adoptium"
)
$javaHome = $null
foreach ($p in $jdkCandidates) {
    $java = Get-ChildItem $p -Recurse -Filter "java.exe" -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match "\\bin\\java\.exe$" } | Select-Object -First 1
    if ($java) { $javaHome = Split-Path -Parent (Split-Path -Parent $java.FullName); break }
}
if (-not $javaHome) {
    Write-Warning "No JDK found. Set JAVA_HOME then re-run."
    exit 1
}
$env:JAVA_HOME = $javaHome
Write-Host "Using JAVA_HOME=$javaHome"

Push-Location $root
try {
    switch ($Action) {
        "run"   { & .\gradlew.bat -p desktop run }
        "test"  { & .\gradlew.bat -p desktop test }
        "build" { & .\gradlew.bat -p desktop build }
        "dist"  { & .\gradlew.bat -p desktop createDistributable }
        "msi"   { & .\gradlew.bat -p desktop packageMsi }
    }
    if (-not $?) { exit 1 }
}
finally {
    Pop-Location
}
