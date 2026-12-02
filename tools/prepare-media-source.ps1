$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$repo = Join-Path $root 'telegram-android'
$module = Join-Path $repo 'TMessagesProj_Modules\media'
$metadata = Join-Path $repo '.git\modules\TMessagesProj_Modules\media'
$revision = '09b6c97c0d691c50cd4541e1573995d4066d6f5c'
if (Test-Path -LiteralPath (Join-Path $module 'core_settings.gradle')) {
    $current = & git -C $module rev-parse HEAD
    if ($current -eq $revision) { Write-Output 'Media source already ready'; return }
}
$fetches = @(Get-CimInstance Win32_Process -Filter "name = 'git.exe'" |
    Where-Object { $_.CommandLine -like "*fetch --depth 1 origin $revision*" })
$ids = @($fetches.ProcessId)
foreach ($fetch in ($fetches | Where-Object { $_.ParentProcessId -notin $ids })) {
    $shell = Get-CimInstance Win32_Process -Filter "ProcessId=$($fetch.ParentProcessId)"
    if (-not $shell -or $shell.CommandLine -notlike "*$revision*") {
        throw 'Unexpected media download parent; leaving it untouched'
    }
    & taskkill.exe /PID $shell.ProcessId /T /F | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Unable to stop the previous media checkout safely' }
}
$lock = Join-Path $metadata 'shallow.lock'
if (Test-Path -LiteralPath $lock) { Remove-Item -LiteralPath $lock -Force }
$options = @('-c','core.longpaths=true','-c','http.sslBackend=openssl','-c','http.version=HTTP/1.1','-C',$module)
& git @options config remote.origin.promisor true
& git @options config remote.origin.partialclonefilter blob:none
& git @options config core.sparseCheckout true
& git @options config core.sparseCheckoutCone false
$patterns = @('/*', '!/demos/', '!/docs/', '!/playbacktests/', '!/testdata/', '!/test_data/',
    '!/**/src/test/', '!/**/src/androidTest/', '!/**/src/sharedTest/',
    '!/libraries/test_data/src/main/assets/')
$info = Join-Path $metadata 'info'
New-Item -ItemType Directory -Force -Path $info | Out-Null
[IO.File]::WriteAllLines((Join-Path $info 'sparse-checkout'), $patterns, [Text.UTF8Encoding]::new($false))
& git @options fetch --depth 1 --filter=blob:none origin $revision
if ($LASTEXITCODE -ne 0) { throw 'Media metadata fetch failed' }
& git @options checkout --detach FETCH_HEAD
if ($LASTEXITCODE -ne 0) { throw 'Media source checkout failed' }
if (-not (Test-Path -LiteralPath (Join-Path $module 'core_settings.gradle'))) {
    throw 'Media checkout is missing core_settings.gradle'
}
Write-Output 'Pinned Media3 production sources ready; test media assets omitted'
