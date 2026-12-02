param([ValidateSet(30,35)][int]$Api = 30, [int]$Port = 5556)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$sdk = Join-Path $root '.tooling\android-sdk'
$jdk = Get-ChildItem (Join-Path $root '.tooling\jdk17') -Directory | Select-Object -First 1
$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = $sdk
$env:ANDROID_USER_HOME = Join-Path $root '.tooling\android-user'
$env:ANDROID_AVD_HOME = Join-Path $root '.tooling\avd'
$image = Join-Path $sdk "system-images\android-$Api\google_apis\x86_64"
if (-not (Test-Path -LiteralPath (Join-Path $image 'system.img'))) {
    $archive = Join-Path $root ".tooling\android-image$Api.zip"
    $checksum = if ($Api -eq 30) { '6ae21030eaadc041078444d3798e4b399f3e787d' } else { '0103e6dab21290c4b9d16550a3ce99476f884eef' }
    if ((Get-FileHash -LiteralPath $archive -Algorithm SHA1).Hash -ne $checksum) {
        throw 'Android image checksum mismatch'
    }
    $parent = [IO.Path]::GetFullPath((Split-Path -Parent $image))
    if (-not $parent.StartsWith([IO.Path]::GetFullPath($sdk) + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Android image target escaped the project SDK'
    }
    New-Item -ItemType Directory -Force -Path $parent | Out-Null
    [IO.Compression.ZipFile]::ExtractToDirectory($archive, $parent, $true)
}
New-Item -ItemType Directory -Force -Path $env:ANDROID_AVD_HOME | Out-Null
$avdName = "focus_api$Api"
$avdPath = Join-Path $env:ANDROID_AVD_HOME "$avdName.avd"
if (-not (Test-Path -LiteralPath (Join-Path $avdPath 'config.ini'))) {
    'no' | & "$sdk\cmdline-tools\latest\bin\avdmanager.bat" create avd -n $avdName -k "system-images;android-$Api;google_apis;x86_64" -p $avdPath -d pixel_4
    if ($LASTEXITCODE -ne 0) { throw 'AVD creation failed' }
}
$emulator = Join-Path $sdk 'emulator\emulator.exe'
& $emulator -accel-check
if ($LASTEXITCODE -ne 0) { throw 'Android hardware acceleration unavailable' }
$ram = if ($Api -ge 35) { '3072' } else { '2048' }
$process = Start-Process -FilePath $emulator -ArgumentList @('-avd',$avdName,'-port',"$Port",'-no-window','-no-audio','-no-boot-anim','-no-snapshot','-gpu','swiftshader','-memory',$ram,'-cores','4') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $root ".tooling\focus-emulator-$Api.out.log") -RedirectStandardError (Join-Path $root ".tooling\focus-emulator-$Api.err.log")
Write-Output "Started isolated emulator process $($process.Id), device emulator-$Port"
