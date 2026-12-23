# SPDX-License-Identifier: Apache-2.0
# Run offline with policy writers quiesced. Only the single known Luna row can change.
#Requires -Version 7.0
param([string]$PolicyDirectory = (Join-Path $HOME 'Karabakom-G1-Policy'))
$ErrorActionPreference = 'Stop'
$root = Get-Item -LiteralPath $PolicyDirectory
$file = Get-Item -LiteralPath (Join-Path $root.FullName 'grants')
if (!$root.PSIsContainer -or $root.LinkType -or $file.LinkType -or $file.Length -gt 128) {
    throw 'Unexpected policy path'
}
$backup = $file.FullName + '.previous'
if (Test-Path -LiteralPath $backup) { throw 'Existing migration backup' }
$expected = 'custom http://luna.valuecube.com:8000/v1 qwen4 private dns:192.168.31.91/32 - qwen4 none max_tokens 0'
$old = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($file.FullName))
if (!$old.Equals($expected) -and !$old.Equals("$expected`n") -and !$old.Equals("$expected`r`n")) { throw 'Unexpected policy' }
$new = $old.Replace('max_tokens 0', 'max_tokens allow=RadixArk/Qwen4-35B-A3B-NVFP4')
$tmp = Join-Path $root.FullName ([IO.Path]::GetRandomFileName())
$stream = [IO.File]::Open($tmp, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
try {
    try {
        $stream.Write([Text.Encoding]::ASCII.GetBytes($new))
        $stream.Flush($true)
    } finally { $stream.Dispose() }
    if (![IO.File]::ReadAllText($file.FullName).Equals($old)) { throw 'Policy changed' }
    [IO.File]::Replace($tmp, $file.FullName, $backup)
    if (![IO.File]::ReadAllText($file.FullName).Equals($new) -or ![IO.File]::ReadAllText($backup).Equals($old)) {
        throw 'Migration verification failed'
    }
} finally {
    if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp }
}
