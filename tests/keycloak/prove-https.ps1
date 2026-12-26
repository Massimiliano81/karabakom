# SPDX-License-Identifier: Apache-2.0
param(
    [Parameter(Mandatory = $true)][string] $Certificate,
    [Parameter(Mandatory = $true)][string] $JdkHome,
    [string] $Container = 'karabakom-r11d-https',
    [string] $Realm = 'karabakom-demo'
)

$ErrorActionPreference = 'Stop'
$issuer = "https://localhost:8443/realms/$Realm"
$directory = [IO.Path]::GetTempPath()
$cookies = Join-Path $directory ('karabakom-cookie-' + [Guid]::NewGuid().ToString('N'))
$desktopCookies = Join-Path $directory ('karabakom-desktop-cookie-' + [Guid]::NewGuid().ToString('N'))
$rawKeys = Join-Path $directory ('karabakom-raw-' + [Guid]::NewGuid().ToString('N') + '.json')
$publicKeys = Join-Path $directory ('karabakom-public-' + [Guid]::NewGuid().ToString('N') + '.json')
$exchangeBody = Join-Path $directory ('karabakom-exchange-' + [Guid]::NewGuid().ToString('N') + '.json')
try {
    docker exec $Container sh -c '/opt/keycloak/bin/kcadm.sh config credentials --server http://localhost:8080 --realm master --user admin --password "$KC_BOOTSTRAP_ADMIN_PASSWORD" >/dev/null' | Out-Null
    $users = @(docker exec $Container /opt/keycloak/bin/kcadm.sh get users -r $Realm -q username=demo-human | ConvertFrom-Json)
    if ($users.Count -eq 0) {
        docker exec $Container /opt/keycloak/bin/kcadm.sh create users -r $Realm -s username=demo-human -s enabled=true -s firstName=Demo -s lastName=Human -s email=demo-human@example.invalid -s emailVerified=true -s 'requiredActions=[]' | Out-Null
        $users = @(docker exec $Container /opt/keycloak/bin/kcadm.sh get users -r $Realm -q username=demo-human | ConvertFrom-Json)
    }
    if ($users.Count -ne 1) { throw 'Expected one demonstration user' }
    $password = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(20))
    docker exec $Container /opt/keycloak/bin/kcadm.sh set-password -r $Realm --username demo-human --new-password $password | Out-Null
    $client = @(docker exec $Container /opt/keycloak/bin/kcadm.sh get clients -r $Realm -q clientId=karabakom-demo-machine | ConvertFrom-Json)[0]
    $secret = (docker exec $Container /opt/keycloak/bin/kcadm.sh get "clients/$($client.id)/client-secret" -r $Realm | ConvertFrom-Json).value
    $machine = (& curl.exe --silent --show-error --cacert $Certificate --data-urlencode 'grant_type=client_credentials' --data-urlencode 'client_id=karabakom-demo-machine' --data-urlencode "client_secret=$secret" "$issuer/protocol/openid-connect/token" | ConvertFrom-Json).access_token
    if (-not $machine) { throw 'Machine token not issued' }
    $consumerClient = @(docker exec $Container /opt/keycloak/bin/kcadm.sh get clients -r $Realm -q clientId=karabakom-demo-consumer | ConvertFrom-Json)[0]
    $consumerSecret = (docker exec $Container /opt/keycloak/bin/kcadm.sh get "clients/$($consumerClient.id)/client-secret" -r $Realm | ConvertFrom-Json).value
    $consumer = (& curl.exe --silent --show-error --cacert $Certificate --data-urlencode 'grant_type=client_credentials' --data-urlencode 'client_id=karabakom-demo-consumer' --data-urlencode "client_secret=$consumerSecret" "$issuer/protocol/openid-connect/token" | ConvertFrom-Json).access_token
    if (-not $consumer) { throw 'Consumer machine token not issued' }

    $verifier = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).TrimEnd('=').Replace('+','-').Replace('/','_')
    $challenge = [Convert]::ToBase64String([Security.Cryptography.SHA256]::HashData([Text.Encoding]::ASCII.GetBytes($verifier))).TrimEnd('=').Replace('+','-').Replace('/','_')
    $redirect = 'https://localhost:8397/studio/auth.html'
    $uri = "$issuer/protocol/openid-connect/auth?client_id=karabakom-studio-web&response_type=code&scope=openid&redirect_uri=$([uri]::EscapeDataString($redirect))&code_challenge_method=S256&code_challenge=$challenge"
    $html = & curl.exe --silent --show-error --cacert $Certificate -c $cookies $uri
    if ($Realm -eq 'karabakom-demo' -and ($html -join ' ') -notmatch '/login/karabakom/css/karabakom\.css') {
        throw 'Karabakom login theme missing from the Web authorization page'
    }
    $action = [Net.WebUtility]::HtmlDecode(([regex]::Match(($html -join "`n"), '<form[^>]+action="([^"]+)"')).Groups[1].Value)
    if (-not $action) { throw 'No Keycloak login form' }
    $headers = & curl.exe --silent --show-error --cacert $Certificate -b $cookies -c $cookies -D - -o NUL --data-urlencode 'username=demo-human' --data-urlencode "password=$password" $action
    $location = ($headers | Where-Object { $_ -match '^location:' } | Select-Object -Last 1) -replace '^location:\s*',''
    if ($location -notmatch '[?&]code=([^&\s]+)') { throw 'Authorization Code not returned' }
    $code = [uri]::UnescapeDataString($Matches[1])
    $response = & curl.exe --silent --show-error --cacert $Certificate --data-urlencode 'grant_type=authorization_code' --data-urlencode 'client_id=karabakom-studio-web' --data-urlencode "redirect_uri=$redirect" --data-urlencode "code=$code" --data-urlencode "code_verifier=$verifier" "$issuer/protocol/openid-connect/token" | ConvertFrom-Json
    if (-not $response.access_token -or -not $response.id_token -or $response.refresh_token) { throw 'Unexpected public-client token response' }
    $desktopVerifier = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).TrimEnd('=').Replace('+','-').Replace('/','_')
    $desktopChallenge = [Convert]::ToBase64String([Security.Cryptography.SHA256]::HashData([Text.Encoding]::ASCII.GetBytes($desktopVerifier))).TrimEnd('=').Replace('+','-').Replace('/','_')
    $desktopRedirect = 'http://127.0.0.1:8398/callback'
    $desktopUri = "$issuer/protocol/openid-connect/auth?client_id=karabakom-studio-desktop&response_type=code&scope=openid&redirect_uri=$([uri]::EscapeDataString($desktopRedirect))&code_challenge_method=S256&code_challenge=$desktopChallenge"
    $desktopHtml = & curl.exe --silent --show-error --cacert $Certificate -c $desktopCookies $desktopUri
    if ($Realm -eq 'karabakom-demo' -and ($desktopHtml -join ' ') -notmatch '/login/karabakom/css/karabakom\.css') {
        throw 'Karabakom login theme missing from the desktop authorization page'
    }
    $desktopAction = [Net.WebUtility]::HtmlDecode(([regex]::Match(($desktopHtml -join "`n"), '<form[^>]+action="([^"]+)"')).Groups[1].Value)
    if (-not $desktopAction) { throw 'No desktop login form' }
    $desktopHeaders = & curl.exe --silent --show-error --cacert $Certificate -b $desktopCookies -c $desktopCookies -D - -o NUL --data-urlencode 'username=demo-human' --data-urlencode "password=$password" $desktopAction
    $desktopLocation = ($desktopHeaders | Where-Object { $_ -match '^location:' } | Select-Object -Last 1) -replace '^location:\s*',''
    if ($desktopLocation -notmatch '[?&]code=([^&\s]+)' -or !$desktopLocation.StartsWith($desktopRedirect)) { throw 'Desktop loopback code not returned' }
    $desktopCode = [uri]::UnescapeDataString($Matches[1])
    $desktopResponse = & curl.exe --silent --show-error --cacert $Certificate --data-urlencode 'grant_type=authorization_code' --data-urlencode 'client_id=karabakom-studio-desktop' --data-urlencode "redirect_uri=$desktopRedirect" --data-urlencode "code=$desktopCode" --data-urlencode "code_verifier=$desktopVerifier" "$issuer/protocol/openid-connect/token" | ConvertFrom-Json
    if (-not $desktopResponse.access_token -or $desktopResponse.refresh_token) { throw 'Unexpected desktop token response' }
    $misuse = @(
        @('public-client-credentials', @('grant_type=client_credentials','client_id=karabakom-studio-web')),
        @('public-password', @('grant_type=password','client_id=karabakom-studio-web','username=demo-human',"password=$password")),
        @('machine-password', @('grant_type=password','client_id=karabakom-demo-machine',"client_secret=$secret",'username=demo-human',"password=$password")),
        @('public-refresh', @('grant_type=refresh_token','client_id=karabakom-studio-web','refresh_token=invalid'))
    )
    foreach ($case in $misuse) {
        $arguments = @('--silent','--show-error','--cacert',$Certificate,'-o',$exchangeBody,'-w','%{http_code}')
        foreach ($field in $case[1]) { $arguments += @('--data-urlencode',$field) }
        $status = & curl.exe @arguments "$issuer/protocol/openid-connect/token"
        if ($status -match '^2') { throw "Incompatible grant accepted: $($case[0])" }
        Write-Output "Alternate grant rejected: $($case[0])=$status"
    }
    $machineAuthorization = & curl.exe --silent --show-error --cacert $Certificate -o $exchangeBody -w '%{http_code}' `
        "$issuer/protocol/openid-connect/auth?client_id=karabakom-demo-machine&response_type=code&scope=openid&redirect_uri=$([uri]::EscapeDataString($redirect))&code_challenge_method=S256&code_challenge=$challenge"
    if ($machineAuthorization -match '^2' -or $machineAuthorization -match '^3') { throw 'Machine authorization code flow accepted' }
    Write-Output "Machine interactive authorization rejected: $machineAuthorization"
    $invalidRedirect = & curl.exe --silent --show-error --cacert $Certificate -o $exchangeBody -w '%{http_code}' `
        "$issuer/protocol/openid-connect/auth?client_id=karabakom-studio-web&response_type=code&scope=openid&redirect_uri=$([uri]::EscapeDataString('https://localhost:8397/other'))&code_challenge_method=S256&code_challenge=$challenge"
    if ($invalidRedirect -match '^2' -or $invalidRedirect -match '^3') { throw 'Unexpected redirect accepted' }
    Write-Output "Unregistered redirect rejected: $invalidRedirect"
    $exchangeGrant = 'grant_type=urn:ietf:params:oauth:grant-type:token-exchange'
    $subjectType = 'subject_token_type=urn:ietf:params:oauth:token-type:access_token'
    $publicExchange = & curl.exe --silent --show-error --cacert $Certificate -o $exchangeBody -w '%{http_code}' --data-urlencode $exchangeGrant --data-urlencode $subjectType --data-urlencode 'client_id=karabakom-studio-web' --data-urlencode "subject_token=$($response.access_token)" "$issuer/protocol/openid-connect/token"
    $publicFailure = Get-Content -LiteralPath $exchangeBody -Raw | ConvertFrom-Json
    $publicError = $publicFailure.error
    $machineExchange = & curl.exe --silent --show-error --cacert $Certificate -o $exchangeBody -w '%{http_code}' --data-urlencode $exchangeGrant --data-urlencode $subjectType --data-urlencode 'client_id=karabakom-demo-machine' --data-urlencode "client_secret=$secret" --data-urlencode "subject_token=$($response.access_token)" "$issuer/protocol/openid-connect/token"
    $machineFailure = Get-Content -LiteralPath $exchangeBody -Raw | ConvertFrom-Json
    $machineError = $machineFailure.error
    if ($publicExchange -match '^2' -or $machineExchange -match '^2') { throw 'Token exchange unexpectedly enabled' }
    $disabled = 'Standard token exchange is not enabled for the requested client'
    if ($publicFailure.error_description -ne $disabled -or $machineFailure.error_description -ne $disabled) {
        throw 'Inconclusive token exchange response'
    }
    Write-Output "Valid-token exchange disabled: public=$publicExchange machine=$machineExchange"

    & curl.exe --silent --show-error --cacert $Certificate -o $rawKeys "$issuer/protocol/openid-connect/certs"
    & "$PSScriptRoot/project-jwks.ps1" -InputPath $rawKeys -OutputPath $publicKeys
    $env:R11D_MACHINE_TOKEN = $machine
    $env:R11D_CONSUMER_TOKEN = $consumer
    $env:R11D_HUMAN_TOKEN = $response.access_token
    $env:R11D_DESKTOP_TOKEN = $desktopResponse.access_token
    $env:R11D_ID_TOKEN = $response.id_token
    $env:R11D_HUMAN_SUBJECT = $users[0].id
    $env:R11D_PUBLIC_JWKS = $publicKeys
    $env:R11D_ISSUER = $issuer
    $env:JAVA_HOME = $JdkHome
    $env:PATH = "$JdkHome\bin;$env:PATH"
    mvn -o -B -pl libraries/karabakom-security -am '-Dtest=KeycloakCompatibilityTest' '-Dsurefire.failIfNoSpecifiedTests=false' test | Select-String 'Tests run:|BUILD SUCCESS|BUILD FAILURE|ERROR'
    if ($LASTEXITCODE -ne 0) { throw 'Real Keycloak verifier test failed' }
} finally {
    Remove-Item -LiteralPath $cookies,$desktopCookies,$rawKeys,$publicKeys,$exchangeBody -ErrorAction SilentlyContinue
    Remove-Item Env:R11D_MACHINE_TOKEN,Env:R11D_CONSUMER_TOKEN,Env:R11D_HUMAN_TOKEN,Env:R11D_DESKTOP_TOKEN,Env:R11D_ID_TOKEN,Env:R11D_HUMAN_SUBJECT,Env:R11D_PUBLIC_JWKS,Env:R11D_ISSUER -ErrorAction SilentlyContinue
}
