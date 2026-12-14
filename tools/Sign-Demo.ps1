# Signs the local test build. Keep .signing private to preserve the app's update identity.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    $java = if (Test-Path '.tooling/jdk17/bin/java.exe') { '.tooling/jdk17/bin' } else { Join-Path $env:JAVA_HOME 'bin' }
    $sdk = if (Test-Path '.tooling/sdk') { '.tooling/sdk' } else { $env:ANDROID_HOME }
    $tools = Join-Path $sdk 'build-tools/36.0.0'
    $unsigned = 'app/build/outputs/apk/release/app-release-unsigned.apk'
    if (-not (Test-Path -LiteralPath $unsigned)) { throw 'Run :app:assembleRelease first.' }
    $key = '.signing/sensible-demo.p12'
    $secret = '.signing/demo-password.txt'
    $signer = Join-Path $tools 'lib/apksigner.jar'
    if ((Test-Path -LiteralPath $key) -ne (Test-Path -LiteralPath $secret)) {
        throw 'Restore the matching demo key and password before continuing.'
    }
    if (-not (Test-Path -LiteralPath $key)) {
        New-Item -ItemType Directory -Force -Path '.signing' | Out-Null
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        [IO.File]::WriteAllText((Join-Path $PWD $secret), [Convert]::ToBase64String($bytes))
        & (Join-Path $java 'keytool.exe') -genkeypair -alias sensible-demo -dname 'CN=Sensible Offline Demo' -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 10000 -keystore $key -storepass:file $secret
        if ($LASTEXITCODE -ne 0) { throw 'Could not create the demo signing key.' }
    }
    New-Item -ItemType Directory -Force -Path 'output/apk' | Out-Null
    $version = (Get-Content 'app/build/outputs/apk/release/output-metadata.json' -Raw | ConvertFrom-Json).elements[0].versionName
    if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid version name.' }
    $apk = "output/apk/Sensible-$version.apk"
    & (Join-Path $java 'java.exe') -jar $signer sign --ks $key --ks-key-alias sensible-demo --ks-pass "file:$secret" --v4-signing-enabled false --out $apk $unsigned
    if ($LASTEXITCODE -ne 0) { throw 'Signing failed.' }
    & (Join-Path $java 'java.exe') -jar $signer verify --verbose --print-certs $apk
    if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed.' }
    & (Join-Path $tools 'zipalign.exe') -c -P 16 4 $apk
    if ($LASTEXITCODE -ne 0) { throw 'APK alignment check failed.' }
    $hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  $(Split-Path -Leaf $apk)" | Set-Content -LiteralPath "$apk.sha256" -Encoding ascii
    Get-Item -LiteralPath $apk | Select-Object FullName, Length
} finally {
    Pop-Location
}
