# Installs a spike APK on the single connected device/emulator.   .\scripts\install-emulator-or-phone.ps1 -Version 1
# Version 2 over version 1 = the manual in-place update test (uses -r, never uninstalls, so data is kept).
param([ValidateSet(1,2)][int]$Version = 1)
. (Join-Path $PSScriptRoot 'env.ps1')
$apk = Join-Path (Split-Path $PSScriptRoot -Parent) "release\familytodo-spike-TEST-ONLY-v$Version.apk"
adb devices
adb install -r $apk
