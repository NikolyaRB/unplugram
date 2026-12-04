param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$AndroidJar
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $JavaHome) {
    $localJdk = Get-ChildItem -LiteralPath (Join-Path $root '.tooling\jdk17') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
    $JavaHome = if ($localJdk) { $localJdk.FullName } else { 'C:\Program Files\JetBrains\PyCharm 2026.2.2\jbr' }
}
if (-not $AndroidJar) { $AndroidJar = Join-Path $root '.tooling\android-sdk\platforms\android-36\android.jar' }
if (-not (Test-Path -LiteralPath $AndroidJar)) { throw 'Pass -AndroidJar pointing to platforms\android-36\android.jar' }
$javac = Join-Path $JavaHome 'bin\javac.exe'
$java = Join-Path $JavaHome 'bin\java.exe'
$output = Join-Path $root 'focus-tests\android-build'
New-Item -ItemType Directory -Force -Path $output | Out-Null
& node (Join-Path $PSScriptRoot 'android-contracts.mjs')
if ($LASTEXITCODE -ne 0) { throw 'Contract generation failed' }
$base = Join-Path $root 'telegram-android\TMessagesProj\src\main\java\org\telegram'
$files = @(
    Get-ChildItem -LiteralPath (Join-Path $base 'messenger\focus') -Filter '*.java'
    Get-ChildItem -LiteralPath (Join-Path $base 'ui\Focus') -Filter '*.java'
    Get-ChildItem -LiteralPath (Join-Path $root 'focus-tests\android-contracts') -Filter '*.java' -Recurse
) | ForEach-Object FullName
$argFile = Join-Path $output 'sources.txt'
$quoted = $files | ForEach-Object { '"' + $_.Replace('\', '/') + '"' }
[System.IO.File]::WriteAllLines($argFile, $quoted, [System.Text.UTF8Encoding]::new($false))
& $javac '-J-Dfile.encoding=UTF-8' --release 8 -Xlint:-options -encoding UTF-8 -classpath $AndroidJar -d $output "@$argFile"
if ($LASTEXITCODE -ne 0) { throw 'Android module compile check failed' }
Write-Output 'PASS: new Android module compiled against API 36 and Telegram API contracts (not a full APK build)'
& $javac -encoding UTF-8 -d $output (Join-Path $PSScriptRoot 'JavaSyntaxCheck.java')
if ($LASTEXITCODE -ne 0) { throw 'Syntax checker compilation failed' }
$productionFiles = @($files | Where-Object { $_ -like "$base*" }) + @(
    (Join-Path $base 'ui\ChatActivity.java'),
    (Join-Path $base 'ui\ActionBar\ActionBarLayout.java'),
    (Join-Path $base 'ui\DialogsActivity.java'),
    (Join-Path $base 'ui\ActionBar\Theme.java'),
    (Join-Path $base 'ui\LaunchActivity.java'),
    (Join-Path $base 'ui\IntroActivity.java'),
    (Join-Path $base 'messenger\ApplicationLoader.java')
    (Join-Path $base 'messenger\LiteMode.java')
)
& $java -cp $output JavaSyntaxCheck @productionFiles
if ($LASTEXITCODE -ne 0) { throw 'Production syntax check failed' }
