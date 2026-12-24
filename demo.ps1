# SPDX-License-Identifier: Apache-2.0
$ErrorActionPreference = 'Stop'
if ($args.Count -eq 1 -and $args[0] -eq 'upgrade') {
    & (Join-Path $PSScriptRoot 'tests/studio_demo/upgrade.ps1')
    return
}
if ($args.Count -gt 0 -and $args[0] -eq 'live') {
    $liveArgs = @($args | Select-Object -Skip 1)
    & python -B (Join-Path $PSScriptRoot 'tests/studio_demo/live.py') @liveArgs
} else {
    & python -B (Join-Path $PSScriptRoot 'tests/studio_demo/demo.py') @args
}
if ($LASTEXITCODE -ne 0) { throw "Studio demo failed ($LASTEXITCODE)" }
