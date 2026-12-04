$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = Split-Path -Parent $PSScriptRoot
$tooling = Join-Path $root '.tooling'
$sdk = Join-Path $tooling 'android-sdk'
$packages = @(
    @{Zip='build-tools_r36_windows.zip'; Target='build-tools\36.0.0'; Marker='aapt2.exe'},
    @{Zip='platform-tools_r37.0.3-win.zip'; Target='platform-tools'; Marker='adb.exe'},
    @{Zip='cmake-3.22.1-windows.zip'; Target='cmake\3.22.1'; Marker='bin/cmake.exe'}
)
foreach ($package in $packages) {
    $destination = Join-Path $sdk $package.Target
    $marker = Join-Path $destination ($package.Marker.Replace('/', '\'))
    if (Test-Path -LiteralPath $marker) { Write-Output "Already installed: $($package.Target)"; continue }
    $zipPath = Join-Path $tooling $package.Zip
    $archive = [System.IO.Compression.ZipFile]::OpenRead($zipPath)
    try {
        $entry = $archive.Entries | Where-Object { $_.FullName.EndsWith($package.Marker) } | Select-Object -First 1
        if (-not $entry) { throw "Missing executable in $zipPath" }
        $prefix = $entry.FullName.Substring(0, $entry.FullName.Length - $package.Marker.Length)
    } finally { $archive.Dispose() }
    $staging = Join-Path $tooling ('sdk-unpack\' + [System.IO.Path]::GetFileNameWithoutExtension($package.Zip))
    Expand-Archive -LiteralPath $zipPath -DestinationPath $staging -Force
    $packageRoot = if ($prefix) { Join-Path $staging $prefix } else { $staging }
    $sourceAbsolute = [System.IO.Path]::GetFullPath($packageRoot)
    $targetAbsolute = [System.IO.Path]::GetFullPath($destination)
    $allowedPrefix = [System.IO.Path]::GetFullPath($tooling) + '\'
    if (-not $sourceAbsolute.StartsWith($allowedPrefix, [StringComparison]::OrdinalIgnoreCase) -or
        -not $targetAbsolute.StartsWith($allowedPrefix, [StringComparison]::OrdinalIgnoreCase)) {
        throw 'SDK extraction target escaped the project tooling directory'
    }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $destination) | Out-Null
    Move-Item -LiteralPath $sourceAbsolute -Destination $targetAbsolute
    Write-Output "Installed: $($package.Target)"
}
