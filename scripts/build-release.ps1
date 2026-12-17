[CmdletBinding()]
param([switch]$CreateUploadKey, [switch]$IncludeApk)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$signing = Join-Path $env:LOCALAPPDATA 'PeakCalendar\signing'
$store = Join-Path $signing 'upload.p12'
$protected = Join-Path $signing 'password.dpapi'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$jarsigner = Join-Path $env:JAVA_HOME 'bin\jarsigner.exe'
if (!(Test-Path -LiteralPath $keytool)) { throw 'Set JAVA_HOME to your JDK.' }
$local = !$env:PEAK_UPLOAD_STORE
if ($CreateUploadKey -and (!$local -or (Test-Path -LiteralPath $signing))) {
    throw 'Existing signing configuration found. Will not create or replace an upload key.'
}
Push-Location -LiteralPath $root
try {
    if ($local) {
        $env:PEAK_UPLOAD_ALIAS = 'peak-upload'
        $env:PEAK_UPLOAD_STORE = $store
        if ($CreateUploadKey) {
            New-Item -ItemType Directory -Path $signing | Out-Null
            $sid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
            & icacls.exe $signing /inheritance:r /grant:r "*$($sid):(OI)(CI)F" | Out-Null
            if ($LASTEXITCODE) { throw 'Could not protect the signing directory.' }
            $bytes = New-Object byte[] 36
            $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
            try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
            $env:PEAK_UPLOAD_PASSWORD = [Convert]::ToBase64String($bytes)
            ConvertTo-SecureString $env:PEAK_UPLOAD_PASSWORD -AsPlainText -Force |
                ConvertFrom-SecureString | Set-Content -LiteralPath $protected
            & $keytool -genkeypair -keystore $store -alias $env:PEAK_UPLOAD_ALIAS -storetype PKCS12 -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Peak Calendar Upload" -storepass:env PEAK_UPLOAD_PASSWORD
            if ($LASTEXITCODE) { throw 'Key generation failed.' }
        } else {
            if (!(Test-Path -LiteralPath $store)) { throw 'Configure an upload key or initialize one once with -CreateUploadKey.' }
            $secure = Get-Content -LiteralPath $protected | ConvertTo-SecureString
            $env:PEAK_UPLOAD_PASSWORD = [System.Net.NetworkCredential]::new('', $secure).Password
        }
    }
    $tasks = @(':app:bundleRelease')
    if ($IncludeApk) { $tasks += ':app:assembleRelease' }
    & .\gradlew.bat --offline --no-daemon --console=plain --max-workers=2 @tasks
    if ($LASTEXITCODE) { throw 'Bundle build failed.' }
    $bundle = 'app\build\outputs\bundle\release\app-release.aab'
    $report = & $jarsigner '-J-Duser.language=en' -verify -keystore $env:PEAK_UPLOAD_STORE -storepass:env PEAK_UPLOAD_PASSWORD $bundle $env:PEAK_UPLOAD_ALIAS
    if ($LASTEXITCODE -or !($report -match 'jar verified') -or ($report -match 'unsigned entries|not signed by')) {
        throw 'Could not verify the bundle signer.'
    }
    Write-Output 'Verified upload signature'
    Get-FileHash -Algorithm SHA256 -LiteralPath $bundle
    if ($IncludeApk) {
        $sdk = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk") |
            Where-Object { $_ -and (Test-Path -LiteralPath "$_\build-tools") } | Select-Object -First 1
        if (!$sdk) { throw 'Set ANDROID_HOME to the Android SDK.' }
        $tools = Get-ChildItem -Directory -LiteralPath "$sdk\build-tools" |
            Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' -and (Test-Path -LiteralPath "$($_.FullName)\apksigner.bat") } |
            Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
        if (!$tools) { throw 'Install Android SDK Build Tools.' }
        $apk = 'app\build\outputs\apk\release\app-release.apk'
        $pem = & $keytool -exportcert -rfc -keystore $env:PEAK_UPLOAD_STORE -storepass:env PEAK_UPLOAD_PASSWORD -alias $env:PEAK_UPLOAD_ALIAS
        if ($LASTEXITCODE) { throw 'Could not read the public certificate.' }
        $cert = [Convert]::FromBase64String(($pem | Where-Object { $_ -notmatch '^-----' }) -join '')
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $fingerprint = [BitConverter]::ToString($sha.ComputeHash($cert)).Replace('-', '').ToLowerInvariant() }
        finally { $sha.Dispose() }
        $signatures = & "$($tools.FullName)\apksigner.bat" verify --verbose --print-certs $apk
        if ($LASTEXITCODE -or !($signatures -contains 'Number of signers: 1') -or
            !($signatures -contains "Signer #1 certificate SHA-256 digest: $fingerprint")) {
            throw 'Could not verify the APK against the configured certificate.'
        }
        $manifest = & "$($tools.FullName)\aapt2.exe" dump badging $apk
        if ($LASTEXITCODE -or !($manifest -match "^package: name='com.peakcalendar.app' ") -or
            ($manifest -match '^application-debuggable')) { throw 'Unexpected package or debuggable APK.' }
        Write-Output "Verified non-debuggable APK, signing certificate SHA-256 $fingerprint"
        Get-FileHash -Algorithm SHA256 -LiteralPath $apk
    }
} finally {
    if ($local) {
        $env:PEAK_UPLOAD_PASSWORD = $null
        $env:PEAK_UPLOAD_STORE = $null
        $env:PEAK_UPLOAD_ALIAS = $null
    }
    Pop-Location
}
