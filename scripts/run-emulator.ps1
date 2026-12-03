$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$sdk = $env:ANDROID_HOME
$propertiesFile = Join-Path $projectRoot 'local.properties'
if (Test-Path -LiteralPath $propertiesFile) {
    $properties = Get-Content -LiteralPath $propertiesFile -Raw | ConvertFrom-StringData
    if ($properties['sdk.dir']) { $sdk = $properties['sdk.dir'] }
}
if (!$sdk) { throw 'Set ANDROID_HOME or sdk.dir in local.properties to your Android SDK.' }

$adb = Join-Path $sdk 'platform-tools/adb.exe'
$emulator = Join-Path $sdk 'emulator/emulator.exe'
$apk = Join-Path $projectRoot 'app/build/outputs/apk/debug/app-debug.apk'
if (!(Test-Path -LiteralPath $apk)) { throw 'Build the debug APK before running the emulator task.' }

function Get-EmulatorSerial {
    $devices = & $adb devices
    if ($LASTEXITCODE -ne 0) { throw 'ADB could not list devices.' }
    foreach ($line in $devices) {
        if ($line -match '^(emulator-\d+)\s+(device|offline)\b') { return $Matches[1] }
    }
}

$serial = Get-EmulatorSerial
if (!$serial) {
    $avd = & $emulator -list-avds | Select-Object -First 1
    if (!$avd) { throw 'Create an Android Virtual Device in Device Manager, then run this task again.' }
    Write-Host "Opening $avd..."
    $logDir = New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot 'build/emulator-run')
    Start-Process -FilePath $emulator -ArgumentList '-avd', $avd.Trim() `
        -RedirectStandardOutput (Join-Path $logDir 'launcher.log') `
        -RedirectStandardError (Join-Path $logDir 'launcher-errors.log')
}

Write-Host 'Waiting for Android to start...'
$deadline = (Get-Date).AddMinutes(5)
do {
    if (!$serial) { $serial = Get-EmulatorSerial }
    if ($serial -and ((& $adb devices) -match "^$serial\s+device\b")) {
        $boot = & $adb -s $serial shell getprop sys.boot_completed
        if ($boot -eq '1') {
            $user = & $adb -s $serial shell am get-current-user
            $state = & $adb -s $serial shell am get-started-user-state $user
            if ($state -eq 'RUNNING_UNLOCKED') { break }
        }
    }
    if ((Get-Date) -ge $deadline) { throw 'Android did not finish starting. Check the emulator window and build/emulator-run logs.' }
    Start-Sleep -Seconds 2
} while ($true)

$installedPath = & $adb -s $serial shell pm path com.peakcalendar.app | Select-Object -First 1
$installedHash = $null
if ($installedPath -match '^package:(\S+/base\.apk)$') {
    $digest = & $adb -s $serial shell sha256sum $Matches[1]
    if ($digest -match '^([0-9a-fA-F]{64})\s') { $installedHash = $Matches[1] }
}
if ($installedHash -ne (Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash) {
    Write-Host "Installing Peak Calendar on $serial..."
    & $adb -s $serial install -r $apk
    if ($LASTEXITCODE -ne 0) { throw 'The Android package manager could not install the debug APK.' }
}
Write-Host "Opening Peak Calendar on $serial..."
& $adb -s $serial shell input keyevent KEYCODE_WAKEUP
& $adb -s $serial shell wm dismiss-keyguard
$launch = & $adb -s $serial shell am start -W -n 'com.peakcalendar.app/.MainActivity'
if ($LASTEXITCODE -eq 0 -and !($launch -match '^Activity: com\.peakcalendar\.app/')) {
    $launch = & $adb -s $serial shell am start -S -W -n 'com.peakcalendar.app/.MainActivity'
}
$launch | Write-Output
if ($LASTEXITCODE -ne 0 -or $launch -notcontains 'Status: ok') { throw 'Android did not confirm the calendar launch.' }
