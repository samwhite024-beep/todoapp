# One-command build of the TEST-ONLY spike APKs.
#   powershell -ExecutionPolicy RemoteSigned -File .\scripts\build.ps1        (or just:  .\scripts\build.ps1)
# Runs: web build -> Capacitor sync -> JVM unit tests -> signed release APK v1 and v2 -> SHA-256 file.
# Refuses to produce "installable" APKs if the signing identity is missing.
param([switch]$SkipTests)
# Native tools (npm, gradle) write warnings to stderr; Windows PowerShell 5.1 would treat that as fatal,
# so failures are detected through exit codes instead.
$ErrorActionPreference = 'Continue'
$root = Split-Path $PSScriptRoot -Parent
. (Join-Path $PSScriptRoot 'env.ps1')

$signing = Join-Path $env:USERPROFILE '.familytodo\signing\release-signing.properties'
if (-not (Test-Path $signing)) { throw "Signing identity not found at $signing. Not building installable APKs." }

Push-Location $root
try {
  npm.cmd ci --no-audit --no-fund; if ($LASTEXITCODE) { throw 'npm ci failed' }
  npm.cmd run sync; if ($LASTEXITCODE) { throw 'web build / cap sync failed' }
  Push-Location android
  try {
    if (-not $SkipTests) { .\gradlew.bat testDebugUnitTest --console=plain; if ($LASTEXITCODE) { throw 'Unit tests failed' } }
    $out = Join-Path $root 'release'; New-Item -ItemType Directory -Force $out | Out-Null
    foreach ($v in 1, 2) {
      .\gradlew.bat assembleRelease "-PspikeVersionCode=$v" --console=plain
      if ($LASTEXITCODE) { throw "assembleRelease failed for versionCode $v" }
      Copy-Item app\build\outputs\apk\release\app-release.apk (Join-Path $out "familytodo-spike-TEST-ONLY-v$v.apk") -Force
    }
  } finally { Pop-Location }
  $apks = Get-ChildItem $out -Filter 'familytodo-spike-TEST-ONLY-v*.apk'
  $apks | ForEach-Object { "{0}  {1}" -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower(), $_.Name } |
    Set-Content (Join-Path $out 'SHA256SUMS.txt') -Encoding ascii
  Get-Content (Join-Path $out 'SHA256SUMS.txt')
  $bt = Get-ChildItem (Join-Path $env:ANDROID_HOME 'build-tools') | Sort-Object Name | Select-Object -Last 1
  foreach ($a in $apks) { & (Join-Path $bt.FullName 'apksigner.bat') verify --print-certs $a.FullName | Select-String 'DN:|SHA-256' }
} finally { Pop-Location }
