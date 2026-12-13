[CmdletBinding()]
param([switch]$CreateUploadKey)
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
    & .\gradlew.bat --offline --no-daemon --console=plain :app:bundleRelease
    if ($LASTEXITCODE) { throw 'Bundle build failed.' }
    $bundle = 'app\build\outputs\bundle\release\app-release.aab'
    $report = & $jarsigner '-J-Duser.language=en' -verify -keystore $env:PEAK_UPLOAD_STORE -storepass:env PEAK_UPLOAD_PASSWORD $bundle $env:PEAK_UPLOAD_ALIAS
    if ($LASTEXITCODE -or !($report -match 'jar verified') -or ($report -match 'unsigned entries|not signed by')) {
        throw 'Could not verify the bundle signer.'
    }
    Write-Output 'Verified upload signature'
    Get-FileHash -Algorithm SHA256 -LiteralPath $bundle
} finally {
    if ($local) {
        $env:PEAK_UPLOAD_PASSWORD = $null
        $env:PEAK_UPLOAD_STORE = $null
        $env:PEAK_UPLOAD_ALIAS = $null
    }
    Pop-Location
}
