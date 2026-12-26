# SPDX-License-Identifier: Apache-2.0
param([string] $Container = 'karabakom-r11d-https')

$ErrorActionPreference = 'Stop'
$tlsDir = Join-Path ([IO.Path]::GetTempPath()) ('karabakom-r11d-tls-' + [Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($tlsDir) | Out-Null
$cert = Join-Path $tlsDir 'cert.pem'
$key = Join-Path $tlsDir 'key.pem'
try {
    & openssl.exe req -x509 -newkey rsa:3072 -sha256 -nodes -days 1 -subj '/CN=localhost' `
        -addext 'subjectAltName=DNS:localhost' -keyout $key -out $cert 2>$null
    if ($LASTEXITCODE -ne 0) { throw 'Could not create demonstration TLS certificate' }
    $password = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
    $realm = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'realm.json'))
    $theme = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'themes/karabakom')).Path
    & docker run -d --name $Container -p '127.0.0.1:8443:8443' `
        -e 'KC_BOOTSTRAP_ADMIN_USERNAME=admin' -e "KC_BOOTSTRAP_ADMIN_PASSWORD=$password" `
        -v "${theme}:/opt/keycloak/themes/karabakom:ro" `
        -v "${tlsDir}:/demo:ro" -v "${realm}:/opt/keycloak/data/import/realm.json:ro" `
        quay.io/keycloak/keycloak:26.4.7 start-dev --http-enabled=false --https-port=8443 `
        --https-certificate-file=/demo/cert.pem --https-certificate-key-file=/demo/key.pem `
        --hostname=https://localhost:8443 --import-realm | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not start isolated Keycloak' }
    Write-Output "Container=$Container"
    Write-Output "Certificate=$cert"
    Write-Output "TLS directory=$tlsDir"
    Write-Output 'Wait for /realms/karabakom-demo/.well-known/openid-configuration, then run prove-https.ps1.'
} catch { throw }
