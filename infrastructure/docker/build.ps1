param([switch]$WithStudio, [string]$ImageTag = 'karabakom:local')
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$payload = Join-Path $PSScriptRoot 'payload'
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to a Java 27 JDK before building.' }
$maven = (Get-Command mvn.cmd -ErrorAction Stop).Source
$flutter = if ($WithStudio) { (Get-Command flutter.bat -ErrorAction Stop).Source } else { $null }
Push-Location $root
try {
    & $maven -B -DskipTests clean package
    if ($LASTEXITCODE -ne 0) { throw 'Maven packaging failed.' }
    if ($WithStudio) {
        Push-Location frontend
        try {
            & $flutter pub get --enforce-lockfile
            if ($LASTEXITCODE -ne 0) { throw 'Flutter dependency resolution failed.' }
            & $flutter build web --release --no-pub --base-href /studio/ --no-web-resources-cdn
            if ($LASTEXITCODE -ne 0) { throw 'Flutter Web build failed.' }
        } finally { Pop-Location }
    }
    if ($payload -ne (Join-Path $root 'infrastructure/docker/payload')) { throw 'Unexpected payload path.' }
    if (Test-Path $payload) { Remove-Item -LiteralPath $payload -Recurse -Force }
    New-Item -ItemType Directory -Path (Join-Path $payload 'lib') | Out-Null
    Copy-Item libraries/karabakom-server/target/karabakom-server-*.jar (Join-Path $payload 'lib')
    Copy-Item libraries/karabakom-server/target/lib/*.jar (Join-Path $payload 'lib')
    Get-ChildItem ontology -Directory | Where-Object Name -NotIn @('edition-0.2', 'banking-edition-0.2') | ForEach-Object {
        Get-ChildItem (Join-Path $_.FullName 'target') -Filter '*.jar' -File -ErrorAction SilentlyContinue |
            Where-Object Name -NotMatch 'sources|javadoc|tests' |
            Copy-Item -Destination (Join-Path $payload 'lib')
    }
    if ($WithStudio) { Copy-Item frontend/build/web (Join-Path $payload 'studio') -Recurse }
    $noticeArgs = @('--write', (Join-Path $payload 'notices'), '--payload', $payload)
    if ($WithStudio) { $noticeArgs += '--studio' }
    & (Get-Command python.exe -ErrorAction Stop).Source tests/packaging/licenses.py @noticeArgs
    if ($LASTEXITCODE -ne 0) { throw 'Offline license packaging failed.' }
    & (Get-Command docker.exe -ErrorAction Stop).Source build -f infrastructure/docker/Dockerfile -t $ImageTag .
    if ($LASTEXITCODE -ne 0) { throw 'Image build failed.' }
} finally { Pop-Location }
