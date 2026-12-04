param()
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$jdk = Get-ChildItem (Join-Path $root '.tooling\jdk17') -Directory | Select-Object -First 1
$env:JAVA_HOME = $jdk.FullName
$sdk = Join-Path $root '.tooling\android-sdk'
$buildTools = Join-Path $sdk 'build-tools\36.0.0'
$android = Join-Path $sdk 'platforms\android-36\android.jar'
$output = Join-Path $root '.tooling\focus-smoke'
$classes = Join-Path $output 'classes'
$dex = Join-Path $output 'dex'
New-Item -ItemType Directory -Force -Path $classes,$dex | Out-Null
& "$env:JAVA_HOME\bin\javac.exe" --release 8 -encoding UTF-8 -classpath $android -d $classes (Join-Path $root 'focus-tests\android\FocusInstrumentation.java')
if ($LASTEXITCODE -ne 0) { throw 'Smoke test compilation failed' }
& "$env:JAVA_HOME\bin\jar.exe" cf (Join-Path $output 'tests.jar') -C $classes .
& "$buildTools\d8.bat" --lib $android --min-api 23 --output $dex (Join-Path $output 'tests.jar')
if ($LASTEXITCODE -ne 0) { throw 'Smoke test D8 failed' }
& "$buildTools\aapt2.exe" link -I $android --manifest (Join-Path $root 'focus-tests\android\AndroidManifest.xml') -o (Join-Path $output 'unsigned.apk')
if ($LASTEXITCODE -ne 0) { throw 'Smoke manifest linking failed' }
& "$env:JAVA_HOME\bin\jar.exe" uf (Join-Path $output 'unsigned.apk') -C $dex classes.dex
& "$buildTools\zipalign.exe" -f 4 (Join-Path $output 'unsigned.apk') (Join-Path $output 'aligned.apk')
& "$buildTools\apksigner.bat" sign --ks (Join-Path $root 'telegram-android\TMessagesProj\config\release.keystore') --ks-key-alias androidkey --ks-pass pass:android --key-pass pass:android --out (Join-Path $output 'FocusSmoke.apk') (Join-Path $output 'aligned.apk')
if ($LASTEXITCODE -ne 0) { throw 'Smoke APK signing failed' }
Write-Output (Join-Path $output 'FocusSmoke.apk')
