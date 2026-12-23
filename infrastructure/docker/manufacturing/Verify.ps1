#Requires -Version 7.4
# SPDX-License-Identifier: Apache-2.0
[CmdletBinding()]
param([ValidateSet('Preflight','Candidate','Original')][string]$Phase = 'Candidate')

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$PSNativeCommandArgumentPassing = 'Standard'
$PSNativeCommandUseErrorActionPreference = $false
$demo = Join-Path $PSScriptRoot '../../../.local-demo/r1-3-e'
$original = 'karabakom-r13e-studio-1'
$runtime = 'karabakom-r13e-runtime-client-1'
$candidate = 'karabakom-gstudio-studio-1'
$replica = 'karabakom-gstudio-runtime-client-1'
$identity = 'karabakom-r13e-identity-1'
$backup = 'karabakom-d341g-backup-41c3a91e'
$release = 'karabakom:d341g-local'
$oldImage = '0384795f5b97bb17e6e674b106fc270db338381af82f96b03a0032e085cd1d10'
$newImage = 'aa7badd68d0905e5da9c558a9716ce1216255ba5843a363456c196ffb6748ba1'
$clientImage = 'b70597447a24acfc68d8dfe4e953d4732762f40d99abad8c79fca991db5454b2'
$webHash = 'e916ec932af36f0ca2f232aa3457c9e5b5fca37c003eebd18ed008f78228e621'
$jarHash = '760b1b668af5c1dcb47573205a43ab405d45813d01f94b54a6f07959c7e56941'
$base = 'https://localhost:18443'
$originalId = '2321882dd90b4732c64ebcecabf1ebd27e6d45121b8727972db06079ee56d20b'
$candidateId = 'cb33cd8b895eea04d00db5d16ef4f1b3c3dafa7f83123acea51e628d16b03850'

function Invoke-DemoDocker {
    # Never echo command output on failure. In particular, keep runtime logs private.
    $result = & docker.exe @args 2>$null
    if ($LASTEXITCODE -ne 0) { throw "Docker $($args[0]) failed ($LASTEXITCODE)." }
    return $result
}

function Assert-DemoValue($Actual, $Expected, [string]$Label) {
    if ($null -eq $Actual -or $Actual -is [array] -or $Actual -cne $Expected) {
        throw "Unexpected $Label. Stop and reconcile the installation."
    }
}

function Get-DemoState([string]$Name) {
    Invoke-DemoDocker container inspect --format '{{.State.Status}}' $Name
}

function Assert-DemoContainer($Name, $Id, $Image, $Network, $Mounts) {
    $format = '{{.Id}}|{{.Image}}|{{.HostConfig.NetworkMode}}|{{range .Mounts}}{{if eq .Type "volume"}}{{.Name}}:{{.Destination}}:{{.RW}};{{end}}{{end}}'
    $parts = (Invoke-DemoDocker container inspect --format $format $Name).Split('|')
    Assert-DemoValue $parts[0] $Id "$Name container"
    Assert-DemoValue $parts[1] "sha256:$Image" "$Name image"
    Assert-DemoValue $parts[2] $Network "$Name network"
    $actual = $parts[3].TrimEnd(';').Split(';') | Sort-Object
    Assert-DemoValue ($actual -join ';') (($Mounts | Sort-Object) -join ';') "$Name mounts"
}

function Assert-DemoHost {
    Assert-DemoValue (Invoke-DemoDocker context show) 'desktop-linux' 'Docker context'
    if ($env:DOCKER_HOST -or $env:DOCKER_CONTEXT) { throw 'Remove Docker endpoint overrides before maintenance.' }
    Assert-DemoValue (Invoke-DemoDocker context inspect desktop-linux --format '{{.Endpoints.docker.Host}}') 'npipe:////./pipe/dockerDesktopLinuxEngine' 'local engine'
    $network = 'karabakom-r13e_default'
    Assert-DemoContainer $original $originalId $oldImage $network @(
        'karabakom-r13e_tls:/run/karabakom-tls:false','karabakom-r13e_installation:/var/lib/karabakom:true')
    Assert-DemoContainer $runtime '54eab131b32c7c42b50e0d8bae5cc84ab49959508562959e3b1710fb2bb5d406' $clientImage "container:$originalId" @('karabakom-r13e_runtime_data:/demo-runtime:true')
    Assert-DemoContainer $identity 'aa260312f93380e0da3335d138ae0ef2690bd459fdbbd48bd33842b212ae282a' '9409c59bdfb65dbffa20b11e6f18b8abb9281d480c7ca402f51ed3d5977e6007' $network @(
        'karabakom-r13e_idp_data:/opt/keycloak/data:true','karabakom-r13e_idp_tls:/run/demo-tls:false')
    Assert-DemoContainer $candidate $candidateId $newImage $network @(
        'karabakom-r13e_tls:/run/karabakom-tls:false','karabakom-gstudio_installation:/var/lib/karabakom:true')
    Assert-DemoContainer $replica '1eb2013df9e7d06c744d7d03ddd3f05650339efc8f415a2cdcd6741633a9edbe' $clientImage "container:$candidateId" @('karabakom-gstudio_runtime_data:/demo-runtime:true')
    foreach ($server in $original,$candidate) {
        $ports = Invoke-DemoDocker container inspect --format '{{json .HostConfig.PortBindings}}' $server
        Assert-DemoValue $ports '{"8443/tcp":[{"HostIp":"127.0.0.1","HostPort":"18443"}],"8553/tcp":[{"HostIp":"127.0.0.1","HostPort":"18553"}]}' 'published ports'
    }
}

function Assert-DemoIdleVolume([string]$Volume) {
    Assert-DemoValue (Invoke-DemoDocker volume inspect --format '{{.Name}}' $Volume) $Volume 'required volume'
    if (Invoke-DemoDocker ps -q --filter "volume=$Volume") { throw "Volume $Volume has a running owner." }
}

function Invoke-DemoProbe([string[]]$Mounts, [string]$Script) {
    $options = @('run','--rm','--pull','never','--network','none','--read-only','--user','0:0',
        '--tmpfs','/copy:rw,size=2g','--tmpfs','/tmp:rw,size=128m','--entrypoint','sh')
    foreach ($mount in $Mounts) { $options += @('--mount',$mount) }
    Invoke-DemoDocker @options $release -ec ($Script.Replace("`r",''))
}

function Assert-DemoArtifacts {
    Assert-DemoValue (Invoke-DemoDocker image inspect --format '{{.Id}}' $release) "sha256:$newImage" 'release tag'
    Assert-DemoValue (Invoke-DemoDocker image inspect --format '{{.Id}}' karabakom:d341g-recovery-0384795f) "sha256:$oldImage" 'recovery tag'
    $hashes = @(Invoke-DemoProbe @() 'sha256sum lib/karabakom-server-0.1.0-SNAPSHOT.jar studio/main.dart.js')
    Assert-DemoValue ($hashes[0].Split(' ')[0]) $jarHash 'Server JAR'
    Assert-DemoValue ($hashes[1].Split(' ')[0]) $webHash 'Web release'
}

function Copy-DemoColdVolume([ValidateSet('installation','runtime_data')]$Kind, [switch]$Upgrade, [switch]$G2) {
    $source = "karabakom-r13e_$Kind"
    $target = "karabakom-gstudio_$Kind"
    if ($G2) {
        $source = "karabakom-g1_$Kind"
        $target = "karabakom-g2_$Kind"
    } elseif ($Upgrade) {
        $source = $target
        $target = "karabakom-g1_$Kind"
    }
    Assert-DemoIdleVolume $source
    Assert-DemoIdleVolume $target
    $null = Invoke-DemoProbe @("source=$source,target=/src,readonly","source=$target,target=/dst") @'
entries=$(ls -A /dst)
test -z "$entries"
cp -a /src/. /dst/
chown "$(stat -c %u:%g /src)" /dst
chmod "$(stat -c %a /src)" /dst
diff -qr /src /dst
'@
}

function New-DemoColdBackup {
    $volume = 'karabakom-d341g-cold-' + [guid]::NewGuid().ToString('N')
    $mounts = @("source=$volume,target=/safe")
    foreach ($kind in 'installation','runtime_data','tls','idp_data','idp_tls') {
        $source = "karabakom-r13e_$kind"
        Assert-DemoIdleVolume $source
        $mounts += "source=$source,target=/src/$kind,readonly"
    }
    foreach ($file in 'compose.yaml','accept-compose.yaml','d341g-isolated-compose.yaml','../../tests/keycloak/realm.json') {
        $path = (Resolve-Path -LiteralPath (Join-Path $demo $file)).Path
        $mounts += "type=bind,source=$path,target=/inputs/$(Split-Path -Leaf $file),readonly"
    }
    Assert-DemoValue (Invoke-DemoDocker volume create $volume) $volume 'new cold volume'
    Write-Host "Cold backup allocated (unverified): $volume"
    $null = Invoke-DemoProbe $mounts @'
entries=$(ls -A /safe)
test -z "$entries"
chmod 700 /safe
for v in installation runtime_data tls idp_data idp_tls; do
  cp -a /src/$v /safe/$v
  diff -qr /src/$v /safe/$v
done
for f in compose.yaml accept-compose.yaml d341g-isolated-compose.yaml realm.json; do
  cp /inputs/$f /safe/$f
  cmp /inputs/$f /safe/$f
done
'@
    return $volume
}

function Test-DemoBackup([string]$Volume = $backup, [string]$Expected = '81652 f5ff93c16d3834a8e955939108e37f1d392f5f1ed8cd084a13beb5eaa2590c97') {
    Assert-DemoIdleVolume $Volume
    $null = Invoke-DemoProbe @("source=$Volume,target=/safe,readonly") @'
test "$(stat -c %a /safe)" = 700
for v in installation runtime_data tls idp_data idp_tls; do
  test -n "$(ls -A /safe/$v)"
  mkdir /copy/$v
  cp -a /safe/$v/. /copy/$v/
  diff -qr /safe/$v /copy/$v
done
test -s /copy/tls/server.p12
test -s /copy/runtime_data/runtime-key.json
test -d /copy/installation/db/database
cd /safe
sha256sum -c - <<'HASHES'
a79c92b07256053fbbb57f17778006f6effad316033615e4af71c83d51f050b3  compose.yaml
6598d112865aded5b2c528f5ccf6dc3050c46479ddf54b9951039532349a522c  accept-compose.yaml
0ed60db07e4ea80e8a2f11dfd1538603cec4b9d4baa4f896fbfec1d5a12662b4  realm.json
HASHES
'@
    Assert-DemoValue (Get-DemoDigest $Volume -FromBackup) $Expected 'backup dataset'
    Write-Host "PASS verified cold backup $Volume"
}
function Get-DemoDigest([string]$Volume, [switch]$FromBackup) {
    Assert-DemoIdleVolume $Volume
    $work = [IO.Directory]::CreateTempSubdirectory('karabakom-audit-').FullName
    try {
        $compiler = Join-Path $env:JAVA_HOME 'bin/javac.exe'
        $libs = Join-Path $PSScriptRoot '../../../libraries/karabakom-server/target/lib/*'
        $source = Join-Path $work 'ManufacturingDigest.java'
        @'
// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.riot.out.NodeFmtLib;
import org.apache.jena.tdb2.TDB2Factory;

/** Compares only temporary TDB2 restores using the Manufacturing qualification digest. */
class ManufacturingDigest {
    /** Print count and digest without logging quads. Never open a live dataset. */
    public static void main(String[] args) throws Exception {
        var dataset = TDB2Factory.connectDataset("/copy/db/database");
        var hash = MessageDigest.getInstance("SHA-256");
        var rows = new ArrayList<byte[]>();
        dataset.begin(ReadWrite.READ);
        try {
            var quads = dataset.asDatasetGraph().find();
            while (quads.hasNext()) {
                var q = quads.next();
                for (var node : new org.apache.jena.graph.Node[]{
                        q.getGraph(), q.getSubject(), q.getPredicate(), q.getObject()}) {
                    hash.update(NodeFmtLib.strNT(node).getBytes(StandardCharsets.UTF_8));
                    hash.update((byte) 0);
                }
                rows.add(hash.digest());
            }
        } finally {
            dataset.end();
            dataset.close();
        }
        rows.sort(Arrays::compareUnsigned);
        for (var row : rows) hash.update(row);
        System.out.println(rows.size() + " " + HexFormat.of().formatHex(hash.digest()));
    }
}
'@ | Set-Content -LiteralPath $source -Encoding utf8NoBOM
        & $compiler -proc:none -cp $libs -d $work $source
        if ($LASTEXITCODE) { throw 'Cannot compile the offline digest reader.' }
        $tree = if ($FromBackup) { '/src/installation' } else { '/src' }
        $script = @'
cp -a TREE/. /copy/
diff -qr TREE /copy
chown 10001:10001 /copy
exec su -s /bin/sh karabakom -c 'java -Xmx2g -cp "/opt/karabakom/lib/*:/check" ManufacturingDigest'
'@
        $result = Invoke-DemoProbe @("source=$Volume,target=/src,readonly","type=bind,source=$work,target=/check,readonly") ($script.Replace('TREE',$tree))
        if ($result -isnot [string] -or $result -cnotmatch '^[1-9][0-9]{3,} [a-f0-9]{64}$') {
            throw 'Invalid logical digest.'
        }
        return $result
    } finally {
        $file = Join-Path $work 'ManufacturingDigest.class'
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file }
        $java = Join-Path $work 'ManufacturingDigest.java'
        if (Test-Path -LiteralPath $java) { Remove-Item -LiteralPath $java }
        [IO.Directory]::Delete($work)
    }
}

function New-DemoHttp {
    $handler = [Net.Http.HttpClientHandler]::new()
    $handler.UseProxy = $false
    $handler.AllowAutoRedirect = $false
    $handler.UseCookies = $false
    $http = [Net.Http.HttpClient]::new($handler)
    $http.Timeout = [TimeSpan]::FromSeconds(10)
    return $http
}

function Wait-DemoHttps([switch]$CandidateWeb) {
    $http = New-DemoHttp
    try {
        for ($i=0; $i -lt 45; $i++) {
            try {
                $issuer = $http.GetStringAsync('https://localhost:19443/realms/karabakom-demo/.well-known/openid-configuration').GetAwaiter().GetResult() | ConvertFrom-Json
                Assert-DemoValue $issuer.issuer 'https://localhost:19443/realms/karabakom-demo' 'issuer'
                $null = $http.GetStringAsync("$base/studio/").GetAwaiter().GetResult()
                $null = $http.GetStringAsync("$base/api/v1/auth/configuration").GetAwaiter().GetResult() | ConvertFrom-Json
                if ($CandidateWeb) {
                    $bytes = $http.GetByteArrayAsync("$base/studio/main.dart.js").GetAwaiter().GetResult()
                    $digest = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes)).ToLowerInvariant()
                    Assert-DemoValue $digest $webHash 'served Web artifact'
                }
                return
            } catch [Net.Http.HttpRequestException], [Threading.Tasks.TaskCanceledException] {
                Start-Sleep -Seconds 2
            }
        }
        throw 'HTTPS readiness timed out.'
    } finally { $http.Dispose() }
}

function Assert-DemoEmpty {
    # Use the existing owner's DPAPI file. No bearer, password or body in a command line.
    $http = New-DemoHttp
    $url = "$base/api/v1/admin"
    try {
        $secure = Get-Content -LiteralPath (Join-Path $demo 'local-admin.dpapi') -Raw | ConvertTo-SecureString
        $json = @{secret=[Net.NetworkCredential]::new('', $secure).Password} | ConvertTo-Json -Compress
        $body = [Net.Http.StringContent]::new($json,[Text.Encoding]::UTF8,'application/json')
        $json = $null
        try {
            $response = $http.PostAsync("$url/login",$body).GetAwaiter().GetResult()
            $null = $response.EnsureSuccessStatusCode()
            $login = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult() | ConvertFrom-Json
            $http.DefaultRequestHeaders.Authorization = [Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer',$login.session)
        } finally { $body.Dispose(); $secure.Dispose() }
        try {
            $status = $http.GetStringAsync("$url/status").GetAwaiter().GetResult() | ConvertFrom-Json
            if ($status.bootstrap -isnot [bool] -or $status.bootstrap -or 'administration' -notin $status.navigationPermissions) {
                throw 'Expected a post-bootstrap administrator.'
            }
            $data = $http.GetStringAsync("$url/ai-providers").GetAwaiter().GetResult() | ConvertFrom-Json
            $presets = $http.GetStringAsync("$url/ai-providers/presets").GetAwaiter().GetResult() | ConvertFrom-Json
            Assert-EmptyCollection $data $presets
        } finally {
            $logout = $http.PostAsync("$url/logout",$null).GetAwaiter().GetResult()
            $null = $logout.EnsureSuccessStatusCode()
        }
    } catch { throw 'Administrator verification failed. Check DPAPI ownership, login, empty AI state, presets and logout privately.' }
    finally { $http.Dispose() }
}

function Assert-EmptyCollection($Data,$Presets) {
    if ($Data.total -ne 0 -or $Data.items -isnot [array] -or $Data.items.Count -ne 0 -or
        ($Data.PSObject.Properties['active'] -and $null -ne $Data.active) -or
        ($Data.PSObject.Properties['activeItem'] -and $null -ne $Data.activeItem)) {
        throw 'Expected zero AI configurations and no selection.'
    }
    $ids = ($Presets.items | ForEach-Object { $_.id } | Sort-Object) -join ','
    Assert-DemoValue $ids 'anthropic,azure,bedrock,custom,deepseek,gemini,groq,lmstudio,mistral,ollama,openai,vllm' 'preset inventory'
}

function Wait-DemoRuntime([string]$Name) {
    # One replica is deliberately allowed to expire. Require five distinct renewals.
    $start = Invoke-DemoDocker container inspect --format '{{.State.StartedAt}}' $Name
    $expected = 'asset-line-one','diagnostics-main','northstar-planning-node-a','northstar-planning-node-b','planning-agent'
    for ($i=0; $i -lt 45; $i++) {
        $since = [DateTimeOffset]::UtcNow.AddSeconds(-150)
        if ([DateTimeOffset]::Parse($start) -gt $since) { $since = [DateTimeOffset]::Parse($start) }
        Assert-DemoValue (Get-DemoState $Name) 'running' 'runtime state'
        $lines = Invoke-DemoDocker logs --since ($since.ToUniversalTime().ToString('o')) $Name
        $renewed = @($lines | ForEach-Object {
            if ($_ -cmatch '^RENEWED [^ ]+ ([^ ]+) ') { $Matches[1] }
        } | Sort-Object -Unique)
        if (!($expected | Where-Object { $_ -notin $renewed })) { return }
        Start-Sleep -Seconds 4
    }
    throw 'Missing runtime renewals.'
}

function Test-DemoPhase([string]$Stage) {
    Assert-DemoHost
    Assert-DemoValue (Get-DemoState $identity) 'running' 'Keycloak state'
    if ($Stage -eq 'Candidate') {
        foreach ($name in $original,$runtime) { Assert-DemoValue (Get-DemoState $name) 'exited' 'previous owner state' }
        foreach ($name in $candidate,$replica) { Assert-DemoValue (Get-DemoState $name) 'running' 'candidate state' }
        Assert-DemoArtifacts
        Wait-DemoHttps -CandidateWeb
        Assert-DemoEmpty
        Wait-DemoRuntime $replica
    } else {
        foreach ($name in $original,$runtime) { Assert-DemoValue (Get-DemoState $name) 'running' 'original state' }
        foreach ($name in $candidate,$replica) {
            if ((Get-DemoState $name) -notin 'created','exited') { throw 'Candidate still owns ports or data.' }
        }
        Wait-DemoHttps
        Wait-DemoRuntime $runtime
        if ($Stage -eq 'Preflight') {
            Assert-DemoArtifacts
            Test-DemoBackup
            foreach ($kind in 'runtime_data','installation') {
                $volume = "karabakom-gstudio_$kind"
                Assert-DemoIdleVolume $volume
                $null = Invoke-DemoProbe @("source=$volume,target=/dst,readonly") 'entries=$(ls -A /dst); test -z "$entries"'
            }
            if (!(Test-Path -LiteralPath (Join-Path $demo 'local-admin.dpapi'))) { throw 'Missing owner DPAPI credential.' }
        }
    }
    Write-Host "PASS Manufacturing $Stage"
}

function Restore-DemoOriginal {
    Assert-DemoHost
    foreach ($name in $replica,$candidate) {
        if ((Get-DemoState $name) -in 'running','restarting') {
            $null = Invoke-DemoDocker stop -t 90 $name
        }
        if ((Get-DemoState $name) -notin 'exited','created') {
            throw 'Cannot confirm candidate shutdown. Keep writes fenced.'
        }
    }
    if ((Get-DemoState $identity) -eq 'exited') {
        Assert-DemoIdleVolume 'karabakom-r13e_idp_data'
        $null = Invoke-DemoDocker start $identity
    }
    foreach ($name in $original,$runtime) {
        if ((Get-DemoState $name) -eq 'exited') {
            $volume = if ($name -eq $original) { 'karabakom-r13e_installation' } else { 'karabakom-r13e_runtime_data' }
            Assert-DemoIdleVolume $volume
            $null = Invoke-DemoDocker start $name
        }
        Assert-DemoValue (Get-DemoState $name) 'running' 'original owner'
    }
    Test-DemoPhase Original
}

if ($MyInvocation.InvocationName -ne '.') { Test-DemoPhase $Phase }
