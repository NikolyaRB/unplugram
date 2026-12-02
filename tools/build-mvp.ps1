param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$Abi = 'arm64-v8a',
    [switch]$Optimized,
    [switch]$Info,
    [switch]$PrepareSources
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$repo = Join-Path $root 'telegram-android'
if (-not $JavaHome -or -not (Test-Path -LiteralPath "$JavaHome\bin\java.exe")) {
    throw 'Для полной сборки задайте -JavaHome с путём к JDK 17 (например, встроенному JDK Android Studio).'
}
$version = (& "$JavaHome\bin\java.exe" -version 2>&1 | Out-String)
if ($version -notmatch 'version "17\.') { throw 'Upstream использует JDK 17. Укажите JDK 17 через -JavaHome.' }
if (-not $AndroidSdk) { $AndroidSdk = $env:ANDROID_SDK_ROOT }
foreach ($relative in @('platforms\android-36\android.jar', 'build-tools\36.0.0\aapt2.exe',
        'ndk\27.2.12479018\source.properties', 'cmake\3.22.1\bin\cmake.exe')) {
    if (-not $AndroidSdk -or -not (Test-Path -LiteralPath (Join-Path $AndroidSdk $relative))) {
        throw "Не найден компонент Android SDK: $relative. Установка описана в docs\BUILD.md."
    }
}
if ($PrepareSources) {
    & git -C $repo sparse-checkout disable
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось загрузить полное дерево исходников' }
    $gitRoot = & git -C $repo rev-parse --show-toplevel
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось определить корень Git-репозитория' }
    & git -C $gitRoot submodule update --init --recursive --depth 1
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось загрузить submodules' }
}
if (-not (Test-Path -LiteralPath "$repo\TMessagesProj\jni\CMakeLists.txt")) {
    throw 'Загружено сокращённое дерево. Повторите команду с -PrepareSources (загрузка нескольких ГБ).'
}
$previousJava = $env:JAVA_HOME
$previousSdk = $env:ANDROID_HOME
$previousGradle = $env:GRADLE_USER_HOME
$previousAndroidUser = $env:ANDROID_USER_HOME
try {
    $env:JAVA_HOME = $JavaHome
    $env:ANDROID_HOME = $AndroidSdk
    $env:GRADLE_USER_HOME = Join-Path $root '.tooling\gradle-cache'
    $env:ANDROID_USER_HOME = Join-Path $root '.tooling\android-user'
    Push-Location $repo
    try {
        $arguments = @(':TMessagesProj_AppStandalone:assembleAfatDebug', "-PfocusAbi=$Abi", '--max-workers=4', '--console=plain', '--stacktrace')
        if ($Optimized) { $arguments += '-PfocusOptimized=true' }
        if ($Info) { $arguments += '--info' }
        $localGradle = Join-Path $root '.tooling\gradle-8.13\bin\gradle.bat'
        if (Test-Path -LiteralPath $localGradle) {
            & $localGradle @arguments
        } else {
            & "$JavaHome\bin\java.exe" '-classpath' 'gradle/wrapper/gradle-wrapper.jar' 'org.gradle.wrapper.GradleWrapperMain' @arguments
        }
        if ($LASTEXITCODE -ne 0) { throw 'Сборка APK завершилась с ошибкой; смотрите журнал Gradle выше.' }
    } finally { Pop-Location }
} finally {
    $env:JAVA_HOME = $previousJava
    $env:ANDROID_HOME = $previousSdk
    $env:GRADLE_USER_HOME = $previousGradle
    $env:ANDROID_USER_HOME = $previousAndroidUser
}
Write-Output (Join-Path $repo 'TMessagesProj_AppStandalone\build\outputs\apk\afat\debug\app.apk')
