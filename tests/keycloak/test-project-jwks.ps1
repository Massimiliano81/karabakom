# SPDX-License-Identifier: Apache-2.0
$ErrorActionPreference = 'Stop'
$root = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($root) | Out-Null
$source = Join-Path $root 'input.json'
$target = Join-Path $root 'public.json'
$rsa = [Security.Cryptography.RSACryptoServiceProvider]::new(2048)
try {
    $rsa.PersistKeyInCsp = $false
    $key = $rsa.ExportParameters($false)
    $entry = @{ kty='RSA'; alg='RS256'; use='sig'; kid='one'
        n=[Convert]::ToBase64String($key.Modulus)
        e=[Convert]::ToBase64String($key.Exponent) }
    foreach ($id in @('one','two')) {
        $entry.kid = $id
        @{keys=@($entry)} | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $source
        & "$PSScriptRoot/project-jwks.ps1" $source $target
        if ((Get-Content -LiteralPath $target -Raw | ConvertFrom-Json).keys[0].kid -ne $id) { throw 'Wrong key' }
    }
    $before = (Get-FileHash -LiteralPath $target).Hash
    '{"keys":[]}' | Set-Content -LiteralPath $source
    $rejected = $false
    try { & "$PSScriptRoot/project-jwks.ps1" $source $target } catch { $rejected = $true }
    if (!$rejected -or (Get-FileHash -LiteralPath $target).Hash -ne $before) { throw 'Unsafe replacement' }
} finally {
    $rsa.Dispose()
    foreach ($file in @($source,$target)) { [IO.File]::Delete($file) }
    [IO.Directory]::Delete($root)
}
