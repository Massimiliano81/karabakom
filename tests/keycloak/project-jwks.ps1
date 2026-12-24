# SPDX-License-Identifier: Apache-2.0
param(
    [Parameter(Mandatory = $true)][string] $InputPath,
    [Parameter(Mandatory = $true)][string] $OutputPath
)

$ErrorActionPreference = 'Stop'
$source = Get-Content -LiteralPath $InputPath -Raw | ConvertFrom-Json
if ($null -eq $source.keys) { throw 'Expected a JWKS keys array' }
$seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$public = @(
    $source.keys | Where-Object { $_.kty -eq 'RSA' -and $_.alg -eq 'RS256' -and $_.use -eq 'sig' } | ForEach-Object {
        foreach ($privateField in @('d', 'p', 'q', 'dp', 'dq', 'qi', 'oth')) {
            if ($_.PSObject.Properties.Name -contains $privateField) { throw 'Private key in source JWKS' }
        }
        if (-not $_.kid -or $_.kid -cnotmatch '^[A-Za-z0-9_-]{1,128}$' -or -not $seen.Add($_.kid)) {
            throw 'Invalid or duplicate signing key identifier'
        }
        if ($_.PSObject.Properties.Name -contains 'key_ops' -and
                (@($_.key_ops).Count -ne 1 -or $_.key_ops[0] -cne 'verify')) {
            throw 'Unsupported signing key operation'
        }
        if (-not $_.n -or -not $_.e) { throw 'Incomplete signing key' }
        $modulus = $_.n.Replace('-', '+').Replace('_', '/')
        $modulus = $modulus.PadRight($modulus.Length + (4 - $modulus.Length % 4) % 4, '=')
        $exponent = $_.e.Replace('-', '+').Replace('_', '/')
        $exponent = $exponent.PadRight($exponent.Length + (4 - $exponent.Length % 4) % 4, '=')
        $n = [Convert]::FromBase64String($modulus)
        $e = [Convert]::FromBase64String($exponent)
        if ($n.Length -lt 256 -or $n.Length -gt 512 -or $e.Length -lt 1 -or $e.Length -gt 8) {
            throw 'Unsupported signing key size'
        }
        $rsa = [Security.Cryptography.RSA]::Create()
        try { $rsa.ImportParameters([Security.Cryptography.RSAParameters]@{Modulus=$n;Exponent=$e}) }
        finally { $rsa.Dispose() }
        [ordered]@{ kid = $_.kid; kty = 'RSA'; alg = 'RS256'; use = 'sig'; n = $_.n; e = $_.e }
    }
)
if ($public.Count -lt 1 -or $public.Count -gt 32) { throw 'Invalid signing key count' }
$json = @{ keys = $public } | ConvertTo-Json -Depth 4
$target = [IO.Path]::GetFullPath($OutputPath)
$staged = Join-Path ([IO.Path]::GetDirectoryName($target)) ('.jwks-' + [Guid]::NewGuid().ToString('N') + '.tmp')
try {
    [IO.File]::WriteAllText($staged, $json + [Environment]::NewLine, [Text.UTF8Encoding]::new($false))
    if ([IO.File]::Exists($target)) {
        # File.Replace also works on Windows PowerShell 5.1 (.NET Framework).
        $backup = $staged + '.previous'
        [IO.File]::Replace($staged, $target, $backup)
        [IO.File]::Delete($backup)
    } else {
        [IO.File]::Move($staged, $target)
    }
} finally {
    if ([IO.File]::Exists($staged)) { [IO.File]::Delete($staged) }
}
