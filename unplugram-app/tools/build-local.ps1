param([string]$Abi = 'arm64-v8a', [switch]$Info, [switch]$DebugBuild)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$mapping = @(& subst) | Where-Object { $_.StartsWith('T:\:') }
if ($mapping -or (Test-Path -LiteralPath 'T:\')) {
    # Compare the actual directory through a temporary probe, avoiding native console code pages.
    $identity = [Guid]::NewGuid().ToString('N')
    $probeName = "mapping-probe-$identity.txt"
    $probe = Join-Path $root ".tooling\$probeName"
    [IO.File]::WriteAllText($probe, $identity)
    try {
        $mappedProbe = "T:\.tooling\$probeName"
        if (-not (Test-Path -LiteralPath $mappedProbe) -or [IO.File]::ReadAllText($mappedProbe) -ne $identity) {
            throw 'Диск T: занят другой папкой. Освободите букву T: или используйте build-mvp.ps1 с путями без кириллицы.'
        }
    } finally { Remove-Item -LiteralPath $probe -Force }
} else {
    & subst T: $root
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось подключить папку проекта как T:' }
}
$mapped = 'T:\'
$jdk = Get-ChildItem -LiteralPath 'T:\.tooling\jdk17' -Directory |
    Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'bin\java.exe') } | Select-Object -First 1
if (-not $jdk) { throw 'В .tooling\jdk17 не найден установленный JDK 17.' }
$previousJava = $env:JAVA_HOME
try {
    $env:JAVA_HOME = $jdk.FullName
    & 'T:\tools\build-mvp.ps1' -JavaHome $jdk.FullName -AndroidSdk 'T:\.tooling\android-sdk' -Abi $Abi -Info:$Info -Optimized:(!$DebugBuild)
    $apk = 'T:\telegram-android\TMessagesProj_AppStandalone\build\outputs\apk\afat\debug\app.apk'
    if (-not (Test-Path -LiteralPath $apk)) { throw 'Gradle завершился без ожидаемого APK.' }
    & 'T:\.tooling\android-sdk\build-tools\36.0.0\apksigner.bat' verify --verbose $apk
    if ($LASTEXITCODE -ne 0) { throw 'Проверка подписи APK не пройдена.' }
    $artifacts = Join-Path $root 'artifacts'
    New-Item -ItemType Directory -Force -Path $artifacts | Out-Null
    $suffix = if ($DebugBuild) { 'debug' } else { 'optimized' }
    $destination = Join-Path $artifacts "Eclipse-$Abi-$suffix.apk"
    if ($DebugBuild) {
        Copy-Item -LiteralPath $apk -Destination $destination -Force
    } else {
        & (Join-Path $PSScriptRoot 'sign-eclipse.ps1') -InputApk $apk -OutputApk $destination
    }
    $hash = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText($destination + '.sha256', $hash + '  ' + [IO.Path]::GetFileName($destination) + "`n")
    & 'T:\.tooling\android-sdk\build-tools\36.0.0\aapt2.exe' dump badging $apk
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось прочитать метаданные APK.' }
    Write-Output "APK: $destination"
    Write-Output "SHA256: $hash"
} finally { $env:JAVA_HOME = $previousJava }
