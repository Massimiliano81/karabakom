#Requires -Version 7.4
# SPDX-License-Identifier: Apache-2.0
[CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
param([switch]$NoBusinessWritesSinceCutover)

. "$PSScriptRoot/Verify.ps1"
if (!$NoBusinessWritesSinceCutover) {
    throw 'Rollback requires confirmation that no business or administrative changes need reconciliation.'
}
Assert-DemoHost
if ($PSCmdlet.ShouldProcess('Manufacturing https://localhost:18443/studio/', 'Stop candidate and return to preserved original stores')) {
    Restore-DemoOriginal
}
