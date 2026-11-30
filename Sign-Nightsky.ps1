# Signs an unsigned Nightsky APK with the existing Nightsky key and verifies the certificate.
# Usage: .\Sign-Nightsky.ps1 -UnsignedApk <path> -Build 144
# -Build rejects any number containing the digits 2, 6 or 8 (see BUILD-NUMBER-POLICY.txt).
param(
    [Parameter(Mandatory = $true)]
    [string]$UnsignedApk,
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[013-579]+$')]
    [string]$Build,
    [string]$KeystoreDir = (Join-Path $env:USERPROFILE 'Nightsky-Signing'),
    [string]$ApkSigner
)

$ErrorActionPreference = 'Stop'
$apk = (Resolve-Path -LiteralPath $UnsignedApk).Path
$key = (Resolve-Path -LiteralPath (Join-Path $KeystoreDir 'Nightsky-Streaming.p12')).Path
$passwordFile = (Resolve-Path -LiteralPath (Join-Path $KeystoreDir 'keystore-password.txt')).Path
if (-not $ApkSigner) {
    $command = Get-Command apksigner.bat -ErrorAction SilentlyContinue
    if ($command) {
        $ApkSigner = $command.Source
    } else {
        $sdkPaths = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path $env:LOCALAPPDATA 'Android\Sdk'))
        foreach ($sdk in $sdkPaths) {
            if (-not $sdk) { continue }
            $buildTools = Join-Path $sdk 'build-tools'
            $latest = Get-ChildItem -LiteralPath $buildTools -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' -and (Test-Path -LiteralPath (Join-Path $_.FullName 'apksigner.bat')) } |
                Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
            if ($latest) {
                $ApkSigner = Join-Path $latest.FullName 'apksigner.bat'
                break
            }
        }
    }
}
if (-not $ApkSigner) {
    throw 'Install Android SDK Build-Tools in Android Studio, or pass the path to apksigner.bat with -ApkSigner.'
}
$outDir = Split-Path -LiteralPath $apk
$output = Join-Path $outDir "Nightsky-Streaming-Build$Build-arm64.apk"
if (Test-Path -LiteralPath $output) { throw "The output already exists at $output" }
$tempApk = Join-Path $outDir ('Nightsky-signing-' + [Guid]::NewGuid() + '.apk')
$expected = '162be63796e67ed5a7143d03321b1eab991362773a482e3a0d07b0d51dfd1684'
try {
    & $ApkSigner sign --ks $key --ks-type PKCS12 --ks-key-alias nightsky-streaming `
        --ks-pass "file:$passwordFile" --v4-signing-enabled false --out $tempApk $apk
    if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
    $result = & $ApkSigner verify --print-certs $tempApk
    if ($LASTEXITCODE -ne 0 -or -not ($result -match "certificate SHA-256 digest:\s*$expected\s*$")) {
        throw 'The APK certificate does not match the Nightsky signing certificate.'
    }
    Move-Item -LiteralPath $tempApk -Destination $output
    Write-Output "Verified signed APK: $output"
} finally {
    if (Test-Path -LiteralPath $tempApk) { Remove-Item -LiteralPath $tempApk }
}
