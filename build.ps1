$toolchain = Join-Path $PSScriptRoot "..\.android-toolchain"
if (Test-Path $toolchain) {
    $env:JAVA_HOME = Join-Path $toolchain "jdk17"
    $env:ANDROID_HOME = Join-Path $toolchain "sdk"
    $env:GRADLE_USER_HOME = Join-Path $toolchain "gradle-home"
    $env:ANDROID_USER_HOME = Join-Path $toolchain "android-home"
    $env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
}

Set-Location $PSScriptRoot
& .\gradlew.bat testDebugUnitTest lintDebug assembleDebug @args
