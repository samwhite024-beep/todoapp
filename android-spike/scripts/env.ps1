# Dot-source this file:  . .\scripts\env.ps1
# Sets the toolchain for THIS PowerShell process only. Nothing is changed system-wide.
#   JDK 21 (Temurin)  - Gradle 8.14 cannot run on the JDK 25 bundled with Android Studio (see SPIKE_STATUS.md, F-02)
#   Android SDK       - installed by Android Studio's first-run wizard
$env:JAVA_HOME    = if ($env:FT_JDK21) { $env:FT_JDK21 } else { 'C:\Dev\jdk-21' }
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
Write-Host "JAVA_HOME=$env:JAVA_HOME"
Write-Host "ANDROID_HOME=$env:ANDROID_HOME"
