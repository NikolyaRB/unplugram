param(
    [Parameter(Mandatory)][string]$Url,
    [Parameter(Mandatory)][long]$Size,
    [Parameter(Mandatory)][string]$Output,
    [Parameter(Mandatory)][string]$Checksum,
    [ValidateSet('SHA256','SHA1')][string]$Algorithm = 'SHA256',
    [int]$Workers = 6,
    [int]$ChunkMB = 8
)
$ErrorActionPreference = 'Stop'
$Output = [System.IO.Path]::GetFullPath($Output)
if ((Test-Path -LiteralPath $Output) -and (Get-Item -LiteralPath $Output).Length -eq $Size) {
    if ((Get-FileHash -LiteralPath $Output -Algorithm $Algorithm).Hash -eq $Checksum) {
        Write-Output "Verified existing $Output"
        $global:LASTEXITCODE = 0
        return
    }
}
$parts = $Output + '.parts'
New-Item -ItemType Directory -Force -Path $parts | Out-Null
$chunk = $ChunkMB * 1MB
$count = [int][Math]::Ceiling($Size / $chunk)
$jobs = 0..($count - 1) | ForEach-Object -Parallel {
    $ErrorActionPreference = 'Stop'
    $PSNativeCommandUseErrorActionPreference = $false
    $index = $_
    $start = [long]$index * $using:chunk
    $end = [Math]::Min($using:Size - 1, $start + $using:chunk - 1)
    $part = Join-Path $using:parts ('{0:D5}.part' -f $index)
    $expected = $end - $start + 1
    if (-not (Test-Path -LiteralPath $part)) { [IO.File]::Create($part).Dispose() }
    $reader = [IO.File]::Open($part, 'Open', 'Read', 'ReadWrite')
    try { $completed = $reader.Length } finally { $reader.Dispose() }
    if ($completed -eq $expected) { return }
    if ($completed -gt $expected) { throw "Oversized download part $index" }
    $tail = $part + '.download'
    for ($attempt = 0; $attempt -lt 10 -and $completed -lt $expected; $attempt++) {
        $offset = $start + $completed
        $startInfo = [Diagnostics.ProcessStartInfo]::new()
        $startInfo.FileName = 'curl.exe'
        $startInfo.UseShellExecute = $false
        $startInfo.CreateNoWindow = $true
        $startInfo.RedirectStandardOutput = $true
        $startInfo.RedirectStandardError = $true
        foreach ($argument in @('-L','--fail','--silent','--show-error','--connect-timeout','20','--max-time','180',
                '--range',"$offset-$end",'--write-out','%{http_code}','-o',$tail,$using:Url)) {
            $startInfo.ArgumentList.Add($argument)
        }
        $transfer = [Diagnostics.Process]::Start($startInfo)
        $responseTask = $transfer.StandardOutput.ReadToEndAsync()
        $errorTask = $transfer.StandardError.ReadToEndAsync()
        $transfer.WaitForExit()
        $status = $responseTask.Result.Trim()
        $transferError = $errorTask.Result
        $transfer.Dispose()
        if (Test-Path -LiteralPath $tail) {
            $reader = [IO.File]::Open($tail, 'Open', 'Read', 'ReadWrite')
            try { $tailLength = $reader.Length } finally { $reader.Dispose() }
            if ($tailLength -gt 0 -and $tailLength -le ($expected - $completed) -and
                ($status -eq '206' -or ($offset -eq 0 -and $tailLength -eq $using:Size -and $status -eq '200'))) {
                $inputPart = [IO.File]::OpenRead($tail)
                $outputPart = [IO.File]::Open($part, 'Append', 'Write', 'Read')
                try { $inputPart.CopyTo($outputPart) } finally { $inputPart.Dispose(); $outputPart.Dispose() }
                $completed += $tailLength
            }
            Remove-Item -LiteralPath $tail -Force
        }
    }
    if ($completed -ne $expected) { throw "Download failed: part $index. $transferError" }
    Write-Output "Downloaded part $($index + 1)/$using:count"
} -ThrottleLimit $Workers
$jobs | Write-Output
$stream = [System.IO.File]::Create($Output)
try {
    for ($index = 0; $index -lt $count; $index++) {
        $part = Join-Path $parts ('{0:D5}.part' -f $index)
        $expected = [Math]::Min($chunk, $Size - [long]$index * $chunk)
        if (-not (Test-Path -LiteralPath $part)) {
            throw "Missing or incomplete download part $index"
        }
        $inputStream = [System.IO.File]::OpenRead($part)
        try {
            if ($inputStream.Length -ne $expected) { throw "Incorrect size of download part $index" }
            $inputStream.CopyTo($stream)
        } finally { $inputStream.Dispose() }
    }
} finally { $stream.Dispose() }
if ((Get-FileHash -LiteralPath $Output -Algorithm $Algorithm).Hash -ne $Checksum) {
    throw "Checksum mismatch: $Output"
}
Write-Output "Verified $Algorithm checksum: $Output"
$global:LASTEXITCODE = 0
