#Requires -Version 7.4
# SPDX-License-Identifier: Apache-2.0
[CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
param([switch]$MaintenanceWindow)

. "$PSScriptRoot/Verify.ps1"

function Invoke-ManufacturingDeployment {
    [CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
    param([switch]$MaintenanceWindow)
    if (!$MaintenanceWindow) { throw 'Require an approved, exclusive -MaintenanceWindow with business writes suspended.' }
    if (!$PSCmdlet.ShouldProcess('Manufacturing https://localhost:18443/studio/', 'Stop client, Studio and Keycloak, take a cold backup, restart Keycloak and switch to keyless Studio and client copies')) { return }
    Test-DemoPhase Preflight
    # Keep both originals intact. Never mount either original store for writing.
    try {
        $null = Invoke-DemoDocker stop -t 90 $runtime
        $null = Invoke-DemoDocker stop -t 90 $original
        $null = Invoke-DemoDocker stop -t 90 $identity
        foreach ($name in $runtime,$original,$identity) {
            Assert-DemoValue (Get-DemoState $name) 'exited' 'stopped writer'
            $code = Invoke-DemoDocker inspect --format '{{.State.ExitCode}}' $name
            if ($code -notin '0','143') { throw 'Unexpected shutdown. Do not copy a potentially inconsistent store.' }
        }
        $fresh = New-DemoColdBackup
        $before = Get-DemoDigest 'karabakom-r13e_installation'
        Test-DemoBackup $fresh $before
        $null = Invoke-DemoDocker start $identity
        Copy-DemoColdVolume installation
        Copy-DemoColdVolume runtime_data
        Assert-DemoValue (Get-DemoDigest 'karabakom-gstudio_installation') $before 'cold clone'
        $null = Invoke-DemoDocker start $candidate
        Wait-DemoHttps -CandidateWeb
        # Compare before administrator reads append audit events or clients renew.
        $null = Invoke-DemoDocker stop -t 90 $candidate
        Assert-DemoValue (Get-DemoState $candidate) 'exited' 'candidate shutdown'
        if ((Invoke-DemoDocker inspect --format '{{.State.ExitCode}}' $candidate) -notin '0','143') {
            throw 'Unclean candidate shutdown.'
        }
        Assert-DemoValue (Get-DemoDigest 'karabakom-gstudio_installation') $before 'post-start dataset'
        Write-Host "PASS preserved dataset $before"
        $null = Invoke-DemoDocker start $candidate
        Wait-DemoHttps -CandidateWeb
        Assert-DemoEmpty
        $null = Invoke-DemoDocker start $replica
        Test-DemoPhase Candidate
    } catch {
        Write-Warning 'Deployment failed. Restoring the retained original pair during the maintenance window.'
        Restore-DemoOriginal
        throw 'Deployment failed. Original service verified. Preserve candidate volumes for investigation.'
    }
}

if ($MyInvocation.InvocationName -ne '.') { Invoke-ManufacturingDeployment @PSBoundParameters }
