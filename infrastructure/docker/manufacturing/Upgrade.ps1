#Requires -Version 7.4
# SPDX-License-Identifier: Apache-2.0
[CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
param([ValidateSet('Preflight','Deploy','Verify','Rollback')][string]$Action='Preflight',
      [switch]$MaintenanceWindow, [switch]$G2)

. "$PSScriptRoot/Verify.ps1"
Assert-DemoHost
$project = 'karabakom-g1'
$version = 'G.1'
$previous = 'G'
$tag = 'karabakom:d341g1-local'
$compose = Join-Path $demo 'd341g-isolated-compose.yaml'
$nextImage = 'f73196480c2e0e39c5637455d4e9e55c2f2c60aee8107b6977f0459003efe93b'
$nextWeb = '26fc5c844f447a3ba133980765beca0936fbadf7402d4cabd5b9eae50d9d2c43'

function Assert-PolicyMount($Name) {
    $format = '{{range .Mounts}}{{if eq .Type "bind"}}{{.Source}}|{{.Destination}}|{{.RW}}{{end}}{{end}}'
    Assert-DemoValue (Invoke-DemoDocker inspect --format $format $Name) "$env:G1_POLICY|/run/ai-policy|false" 'read-only policy'
}

if ($G2) {
    $candidate = 'karabakom-g1-studio-1'
    $replica = 'karabakom-g1-runtime-client-1'
    $sourceId = 'ab26d154c1adea8ec8bad9d7c93e4259ac7b211aacfdc96271aba65aec309d6c'
    Assert-DemoContainer $candidate $sourceId $nextImage 'karabakom-r13e_default' @(
        'karabakom-r13e_tls:/run/karabakom-tls:false','karabakom-g1_installation:/var/lib/karabakom:true')
    Assert-DemoContainer $replica '78c1cf3c251ac76b2e65ab17395defee5785709d359ac915dd9c161a446a01fc' $clientImage "container:$sourceId" @(
        'karabakom-g1_runtime_data:/demo-runtime:true')
    $env:G1_POLICY = 'C:\Users\fazzini\Karabakom-G1-Policy'
    Assert-PolicyMount $candidate
    $release = "sha256:$nextImage"
    $webHash = $nextWeb
    $project = 'karabakom-g2'
    $previous = 'G.1'
    $version = 'G.2'
    $tag = 'karabakom:d341g2-local'
    $nextImage = '3f836dfdde531406400e41f2d8161483c7135392ca91704294d612578a84b390'
    $nextWeb = 'e76cbd3aca4241e81c445647e5c313e008e7f7108caee44efe0c0ee2528429fb'
}
$server = "$project-studio-1"
$client = "$project-runtime-client-1"

function Test-Upgrade {
    $id = Invoke-DemoDocker inspect --format '{{.Id}}' $server
    Assert-DemoContainer $server $id $nextImage 'karabakom-r13e_default' @(
        'karabakom-r13e_tls:/run/karabakom-tls:false',"${project}_installation:/var/lib/karabakom:true")
    if ($G2) {
        Assert-PolicyMount $server
        $null = Invoke-DemoDocker exec $server sh -ec 'test -r /run/ai-policy/grants'
    }
    $clientId = Invoke-DemoDocker inspect --format '{{.Id}}' $client
    Assert-DemoContainer $client $clientId $clientImage "container:$id" @("${project}_runtime_data:/demo-runtime:true")
    $webHash = $nextWeb
    Wait-DemoHttps -CandidateWeb
    Wait-DemoRuntime $client
    Write-Host "PASS Manufacturing $version"
}

function Restore-PreviousStudio {
    foreach ($name in $client,$server) {
        if (Invoke-DemoDocker ps -aq --filter "name=^/$name$") {
            $expected = if ($name -eq $client) { $clientImage } else { $nextImage }
            Assert-DemoValue (Invoke-DemoDocker inspect --format '{{.Image}}' $name) "sha256:$expected" 'upgrade owner'
            $null = Invoke-DemoDocker stop -t 90 $name
        }
    }
    foreach ($name in $candidate,$replica) {
        if ((Get-DemoState $name) -eq 'exited') { $null = Invoke-DemoDocker start $name }
    }
    Wait-DemoHttps -CandidateWeb
    Wait-DemoRuntime $replica
    Write-Host "PASS restored $previous"
}

if ($Action -eq 'Verify') { Test-Upgrade; return }
if ($Action -ne 'Preflight') {
    if (!$MaintenanceWindow) { throw 'Require an approved exclusive window with writes suspended.' }
    if (!$PSCmdlet.ShouldProcess('Manufacturing Studio and runtime client during exclusive write freeze', $Action)) { return }
}
if ($Action -eq 'Rollback') { Restore-PreviousStudio; return }
if (!$G2) { Assert-DemoArtifacts }
Assert-DemoValue (Get-FileHash $compose).Hash 'A2298E8A945277D720E349A493C034E1F3A24E37C2903530245E00D4E81BFD16' 'compose source'
Assert-DemoValue (Invoke-DemoDocker image inspect --format '{{.Id}}' $tag) "sha256:$nextImage" "$version image"
Assert-DemoValue (Invoke-DemoDocker image inspect --format '{{.Id}}' karabakom:r1-3-e-local) "sha256:$clientImage" 'runtime image'
if (!$env:G1_POLICY -or ![IO.Path]::IsPathFullyQualified($env:G1_POLICY) -or
    !(Test-Path -LiteralPath "$env:G1_POLICY/grants" -PathType Leaf)) { throw 'Set G1_POLICY to the absolute protected policy directory.' }
$plan = @('compose','-p',$project,'-f',$compose,'-f',"$PSScriptRoot/g1.yaml")
if ($G2) { $plan += @('-f',"$PSScriptRoot/g2.yaml") }
$null = Invoke-DemoDocker @plan config -q
if (Invoke-DemoDocker ps -aq --filter "label=com.docker.compose.project=$project") { throw "$version project exists." }
if (Invoke-DemoDocker volume ls -q --filter "name=^${project}_") { throw "Preserve existing $version volumes." }
Wait-DemoHttps -CandidateWeb
Wait-DemoRuntime $replica
if ($Action -eq 'Preflight') { Write-Host "PASS $version preflight"; return }
try {
    foreach ($name in $replica,$candidate) {
        $null = Invoke-DemoDocker stop -t 90 $name
        if ((Invoke-DemoDocker inspect --format '{{.State.ExitCode}}' $name) -notin '0','143') { throw 'Unclean shutdown.' }
    }
    foreach ($kind in 'installation','runtime_data') {
        $null = Invoke-DemoDocker volume create "${project}_$kind"
        Copy-DemoColdVolume $kind -Upgrade -G2:$G2
    }
    $null = Invoke-DemoDocker @plan up -d --no-build --pull never
    Test-Upgrade
} catch {
    Restore-PreviousStudio
    throw
}
