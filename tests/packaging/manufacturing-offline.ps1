#Requires -Version 7.4
# SPDX-License-Identifier: Apache-2.0
# Offline only. Replace every native boundary before exercising control flow.
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/../../infrastructure/docker/manufacturing/Deploy.ps1"
function Test-Path { return $true }
function docker.exe { throw 'Real Docker invocation prohibited in this test.' }
function New-DemoHttp { throw 'Network invocation prohibited in this test.' }
function Assert-DemoHost {}
function Assert-DemoArtifacts {}
function New-DemoColdBackup {
    Assert-DemoValue $states[$identity] 'exited' 'identity quiescence'
    if ($fault -eq 'cold') { throw 'Cold copy failed' }
    return 'cold'
}
function Test-DemoBackup { if ($fault -eq 'backup') { throw 'Rejected backup' } }
function Wait-DemoHttps { param([switch]$CandidateWeb) }
function Wait-DemoRuntime($Name) { if ($Name -eq $replica -and $fault -eq 'runtime') { throw 'No renewals' } }
function Assert-DemoEmpty { if ($fault -eq 'active') { throw 'Active provider' } }
function Invoke-DemoProbe { if ($fault -eq 'copy' -and $states[$original] -eq 'exited') { throw 'Copy mismatch' } }
function Get-DemoDigest($Volume) {
    if ($fault -eq 'digest' -and $states[$candidate] -eq 'exited') { return 'changed' }
    return 'same'
}
function Invoke-DemoDocker {
    $target = $args[-1]
    switch ($args[0]) {
        'stop' { $states[$target] = 'exited' }
        'start' {
            if ($target -eq $candidate -and $states[$original] -ne 'exited') { throw 'Concurrent owners' }
            $states[$target] = 'running'
        }
        'container' { return $states[$target] }
        'inspect' { if ($fault -eq 'forced' -and $target -eq $candidate) { return '137' }; return '0' }
        'volume' { return $target }
        'ps' {}
        default { throw 'Unexpected Docker command' }
    }
}

foreach ($fault in 'backup','cold','copy','forced','digest','active','runtime','none') {
    $states = @{$original='running'; $runtime='running'; $candidate='created'; $replica='created'; $identity='running'}
    $failure = $null
    try { Invoke-ManufacturingDeployment -MaintenanceWindow -Confirm:$false } catch { $failure = $_.Exception.Message }
    if ($fault -eq 'none') {
        if ($failure) { throw $failure }
        Test-DemoPhase Candidate
        Restore-DemoOriginal
    } elseif ($fault -eq 'backup') {
        Assert-DemoValue $failure 'Rejected backup' 'preflight refusal'
        Assert-DemoValue $states[$candidate] 'created' 'unchanged candidate'
    } elseif ($failure -notlike 'Deployment failed. Original service verified.*') {
        throw "Expected recovery at $fault, got $failure"
    }
    Test-DemoPhase Original
}
$presets = @{items=@('openai','azure','anthropic','gemini','bedrock','mistral','groq','deepseek','ollama','vllm','lmstudio','custom' | ForEach-Object { @{id=$_} })}
$empty = [pscustomobject]@{total=0; items=@(); active=$null}
Assert-EmptyCollection $empty $presets
$empty.active = 'unexpected'
try { Assert-EmptyCollection $empty $presets; throw 'Accepted an active configuration' }
catch { if ($_.Exception.Message -notlike 'Expected zero AI*') { throw } }
Write-Host 'PASS offline deployment checks'
