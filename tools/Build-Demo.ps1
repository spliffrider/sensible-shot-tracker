# Windows build entry point for the signed two-session prototype.
[CmdletBinding()]
param([switch]$Offline)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
$before = @{}
foreach ($item in 'JAVA_HOME','ANDROID_HOME','ANDROID_USER_HOME','GRADLE_USER_HOME','GRADLE_RO_DEP_CACHE') {
    $before[$item] = [Environment]::GetEnvironmentVariable($item, 'Process')
}
try {
    $runner = Join-Path $PWD 'gradlew.bat'
    if (Test-Path '.tooling/jdk17/bin/java.exe') {
        $env:JAVA_HOME = (Resolve-Path '.tooling/jdk17').Path
    }
    if (Test-Path '.tooling/sdk/platforms/android-36/android.jar') {
        $env:ANDROID_HOME = (Resolve-Path '.tooling/sdk').Path
        $env:ANDROID_USER_HOME = Join-Path $PWD '.tooling/android-user'
        $env:GRADLE_USER_HOME = Join-Path $PWD '.tooling/gradle-home'
        $shared = Join-Path $env:USERPROFILE '.gradle/caches'
        if (Test-Path (Join-Path $shared 'modules-2')) { $env:GRADLE_RO_DEP_CACHE = $shared }
        $cached = Get-ChildItem -Path "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.13-bin\*\gradle-8.13\bin\gradle.bat" -File -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($cached) { $runner = $cached.FullName }
    }
    if (-not $env:JAVA_HOME -or -not $env:ANDROID_HOME) { throw 'Set JAVA_HOME to JDK 17 and ANDROID_HOME to the Android SDK.' }
    $options = @('--console=plain', ':app:lintDebug', ':app:lintRelease', ':app:assembleRelease')
    if ($Offline) { $options += '--offline' }
    & $runner @options
    if ($LASTEXITCODE -ne 0) { throw 'Build or lint failed. No APK was signed.' }
    & ./tools/Sign-Demo.ps1
} finally {
    foreach ($item in $before.Keys) {
        [Environment]::SetEnvironmentVariable($item, $before[$item], 'Process')
    }
    Pop-Location
}
