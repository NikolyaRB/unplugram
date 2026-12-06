param(
    [Parameter(Mandatory)][string]$InputApk,
    [Parameter(Mandatory)][string]$OutputApk
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$signing = Join-Path $root '.signing'
$keystore = Join-Path $signing 'eclipse-release.p12'
$passwordFile = Join-Path $signing 'keystore-password.txt'
$lineage = Join-Path $signing 'eclipse-restricted.lineage'
$previousLineage = Join-Path $signing 'eclipse.lineage'
$jdk = Get-ChildItem (Join-Path $root '.tooling/jdk17') -Directory | Select-Object -First 1
$env:JAVA_HOME = $jdk.FullName
$signer = Join-Path $root '.tooling/android-sdk/build-tools/36.0.0/apksigner.bat'
$inputPath = [IO.Path]::GetFullPath($InputApk)
$outputPath = [IO.Path]::GetFullPath($OutputApk)
if ($inputPath -eq $outputPath) { throw 'Use a separate output APK so the previous signature stays reviewable.' }
if (-not (Test-Path -LiteralPath $inputPath)) { throw 'Input APK not found.' }
New-Item -ItemType Directory -Force -Path $signing | Out-Null
# The encrypted keystore and its password are local build credentials, never APK assets or source files.
$acl = [Security.AccessControl.DirectorySecurity]::new()
$acl.SetAccessRuleProtection($true, $false)
$currentUser = [Security.Principal.WindowsIdentity]::GetCurrent().User
$inherit = [Security.AccessControl.InheritanceFlags]'ContainerInherit,ObjectInherit'
foreach ($sid in @($currentUser, [Security.Principal.SecurityIdentifier]::new('S-1-5-18'))) {
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($sid, 'FullControl', $inherit, 'None', 'Allow'))
}
[IO.FileSystemAclExtensions]::SetAccessControl([IO.DirectoryInfo]::new($signing), $acl)
if ((Test-Path -LiteralPath $previousLineage) -and -not (Test-Path -LiteralPath $lineage)) {
    throw 'Restore the restricted signing lineage before building a release.'
}
if (-not (Test-Path -LiteralPath $keystore)) {
    if (Test-Path -LiteralPath $passwordFile) { throw 'Signing password exists without its keystore; restore the key before continuing.' }
    $random = [byte[]]::new(32)
    [Security.Cryptography.RandomNumberGenerator]::Fill($random)
    [IO.File]::WriteAllText($passwordFile, [Convert]::ToBase64String($random), [Text.UTF8Encoding]::new($false))
    & (Join-Path $jdk.FullName 'bin/keytool.exe') -genkeypair -noprompt -storetype PKCS12 -keystore $keystore -alias eclipse -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 10000 -dname 'CN=Eclipse,O=Eclipse' '-storepass:file' $passwordFile
    if ($LASTEXITCODE -ne 0) { throw 'Eclipse key creation failed.' }
}
if (-not (Test-Path -LiteralPath $passwordFile)) { throw 'Restore the local keystore password; a replacement key would break future updates.' }
$aapt = Join-Path $root '.tooling/android-sdk/build-tools/36.0.0/aapt2.exe'
$badging = & $aapt dump badging $inputPath
if ($LASTEXITCODE -ne 0 -or -not ($badging -match "^(?:minSdkVersion|sdkVersion):'(2[89]|[3-9][0-9]|[0-9]{3,})'$")) {
    throw 'Release APKs must declare Android 9 (API 28) or later.'
}
$options = @('--v1-signing-enabled', 'false', '--v2-signing-enabled', 'false', '--v4-signing-enabled', 'false')
if (Test-Path -LiteralPath $lineage) {
    $options += @('--lineage', $lineage, '--rotation-min-sdk-version', '28')
}
& $signer sign --out $outputPath @options --ks $keystore --ks-key-alias eclipse --ks-pass "file:$passwordFile" $inputPath
if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
& $signer verify --verbose --print-certs $outputPath
if ($LASTEXITCODE -ne 0) { throw 'Signed APK verification failed.' }
Write-Output "Signed Eclipse APK: $outputPath"
