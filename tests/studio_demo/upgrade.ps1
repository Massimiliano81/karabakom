# SPDX-License-Identifier: Apache-2.0
# Run only in the isolated UX-17 checkout. Build both clients before stopping the demo.
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Push-Location $root
try {
    $tag = 'karabakom:ux17-d555bb3'
    $candidate = 'karabakom-ar1010-manufacturing-d-ux17-d555bb3'
    $source = 'karabakom-ar1010-manufacturing-d'
    if ($env:KARABAKOM_DEMO_PROFILE) {
        if ($env:KARABAKOM_DEMO_PROFILE -cne 'showcase' -or $env:AR1012_WALKTHROUGH -eq '1') {
            throw 'Choose either showcase or the historical walkthrough.'
        }
        $source = 'karabakom-ar1010-manufacturing-showcase'
        $tag = 'karabakom:demo-2'
        $candidate = "$source-studio"
    } elseif ($env:AR1012_WALKTHROUGH -eq '1') {
        $source = 'karabakom-ar1010-manufacturing-g'
        $tag = 'karabakom:ar-10-12-g'
        $candidate = "$source-studio"
    }
    $containers = @(docker ps -a --format '{{.Names}}')
    if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop is unavailable.' }
    $desktop = Join-Path $root 'frontend/build/windows/x64/runner/Release/karabakom_studio.exe'
    if ($containers -notcontains $candidate) {
        $running = @(docker ps --format '{{.Names}}')
        if ($LASTEXITCODE -ne 0 -or $running -notcontains $source) {
            throw 'Start the existing Manufacturing demo with ./demo.ps1 live resume first.'
        }
        $release = Join-Path $env:JAVA_HOME 'release'
        if (!(Test-Path -LiteralPath $release) -or !(Select-String -LiteralPath $release -Pattern '^JAVA_VERSION="27[."]' -Quiet)) {
            throw 'Set JAVA_HOME to JDK 27.'
        }
        $env:Path = "$env:JAVA_HOME\bin;$env:Path"
        & ./infrastructure/docker/build.ps1 -WithStudio -ImageTag $tag
        if ($LASTEXITCODE -ne 0) { throw 'Studio image build failed.' }
        Push-Location frontend
        try {
            & flutter.bat build windows --release --no-pub
            if ($LASTEXITCODE -ne 0) { throw 'Windows build failed.' }
        } finally { Pop-Location }
    }
    if (!(Test-Path -LiteralPath $desktop)) { throw 'Missing Windows release in this checkout.' }
    & python -B ./tests/studio_demo/live.py ux
    if ($LASTEXITCODE -ne 0) { throw 'UX switch failed. Check container status before retrying.' }
    Start-Process -FilePath $desktop -WorkingDirectory (Split-Path $desktop)
    Start-Process 'https://localhost:8443/studio/'
} finally { Pop-Location }
