# SPDX-License-Identifier: Apache-2.0
$ErrorActionPreference = 'Stop'
& python -B (Join-Path $PSScriptRoot 'tests/studio_demo/demo.py') @args
if ($LASTEXITCODE -ne 0) { throw "Studio demo failed ($LASTEXITCODE)" }
