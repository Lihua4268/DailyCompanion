# Local one-command CI for Windows PowerShell: unit tests + Debug/Release builds.
# Usage: powershell -ExecutionPolicy Bypass -File scripts\ci-local.ps1
# Optional env vars: JAVA_HOME (JDK 17), ANDROID_HOME / ANDROID_SDK_ROOT (Android SDK 35).
# This file is ASCII-only on purpose: Windows PowerShell 5.1 reads BOM-less scripts using the ANSI code page.
$ErrorActionPreference = "Stop"

function Invoke-Step {
    param(
        [string]$Title,
        [string[]]$GradleArgs
    )
    Write-Host "`n==> $Title" -ForegroundColor Cyan
    & .\gradlew.bat @GradleArgs --console=plain --stacktrace
    if ($LASTEXITCODE -ne 0) {
        Write-Host "[FAILED] $Title (exit $LASTEXITCODE)" -ForegroundColor Red
        exit $LASTEXITCODE
    }
}

Set-Location (Split-Path -Parent $PSScriptRoot)

Invoke-Step "[1/3] JVM unit tests (testDebugUnitTest)" @("testDebugUnitTest")
Invoke-Step "[2/3] Build Debug APK (assembleDebug)" @("assembleDebug")
Invoke-Step "[3/3] Build Release APK (assembleRelease, R8)" @("assembleRelease")

Write-Host "`n[OK] All steps passed" -ForegroundColor Green
Write-Host "APKs:            app\build\outputs\apk\"
Write-Host "Test HTML report: app\build\reports\tests\testDebugUnitTest\index.html"
