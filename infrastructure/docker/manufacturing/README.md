# D34.1.G · Manual Manufacturing deployment

## D34.1.G.2 upgrade from running G.1

Use **-G2 on every command** for the installation that already contains
the saved Luna configuration. The earlier procedures below target other
versions. Use PowerShell 7.4+ with normal execution policy, Docker Desktop
in the desktop-linux context and the existing owner account. Retain all
containers, images and volumes, including the earlier rollback copies.
The script pins both G.1 containers and reuses their exact read-only
policy directory. Do not edit grants, enable inference or recreate Luna.

Run each command separately and stop on failure. Before deployment,
obtain an approved exclusive window, check disk space for two full volume
copies and suspend business, identity and administrative writes. Record
the existing inventory for comparison. Keep writes suspended through
verification or rollback. The script does not enforce this freeze.

```powershell
Set-Location 'C:\Users\fazzini\git\karabakom'
$upgrade = '.\infrastructure\docker\manufacturing\Upgrade.ps1'
pwsh -NoProfile -File $upgrade -G2 -Action Preflight
if ($LASTEXITCODE) { throw 'Preflight failed' }
```

Require **PASS G.2 preflight** before confirming the following command.
The script stops the G.1 runtime client and Studio, copies and compares
both cold volumes, and starts G.2 using the copies. Keycloak stays running.

```powershell
pwsh -NoProfile -File $upgrade -G2 -Action Deploy -MaintenanceWindow
if ($LASTEXITCODE) { throw 'Check recovery before proceeding' }
pwsh -NoProfile -File $upgrade -G2 -Action Verify
if ($LASTEXITCODE) { throw 'Verification failed' }
```

Require **PASS Manufacturing G.2**. Checks include the image and Web
bundle, issuer, HTTPS, policy mount and five runtime client renewals.
In Studio compare the registrations, approvals, ontologies, active
selection and saved Luna configuration against the pre-upgrade inventory.
These checks do not require a live provider request.

On deployment failure the script attempts to restore G.1. For manual
rollback during the freeze run

```powershell
pwsh -NoProfile -File $upgrade -G2 -Action Rollback -MaintenanceWindow
if ($LASTEXITCODE) { throw 'Recovery failed. Keep writes suspended.' }
```

Require **PASS restored G.1**. The preserved G.1 volumes contain the
pre-upgrade data only. Reconcile any subsequent writes before rollback.
Preserve the G.2 copies for investigation. The script refuses to reuse
existing G.2 volumes.

## Earlier upgrades

For the running G installation go directly to the
[G.1 upgrade](#d341g1-upgrade-from-running-g).

**Open pending deployment and maintainer acceptance.** These three PowerShell
files are one kit for the existing Windows demonstration. Keep them together
in this checkout. Deploy and Rollback share the functions in Verify.
There is no scheduled execution, image pull, build of the product, store
initialization, volume removal, credential enrollment or provider call.

## Before the window

- Obtain the required local deployment authorization. Use a private, interactive
  PowerShell 7.4+ console under the Windows account that owns the existing
  DPAPI files. Respect script signing and execution policies. Disable console
  recording and do not enable HTTP body tracing. Keep the protected files in
  `.local-demo/r1-3-e` and the existing realm input in place.
- Use this host's Docker Desktop Linux engine, context `desktop-linux`, without
  Docker endpoint overrides. Docker must have access to the checkout and
  private temporary directory. Allow space for both application copies, a
  five-volume backup and the temporary restores (2 GiB tmpfs limit per probe
  plus JVM memory). Keep the original and recovery images and containers.
- Use the existing JDK 27 and packaged dependencies under
  `libraries/karabakom-server/target/lib`. The scripts compile an embedded
  Java reader with annotation processing disabled. It opens disposable
  copies only. No local Java or Python helper from the demo is required.
- Trust the existing localhost certificates for Studio and Keycloak. The
  checks use normal certificate validation without a proxy or redirection.
  Keep the original ports and the external `karabakom-r13e_default` network.
- The qualified artifacts
  and exact container IDs must match. Use the already prepared
  `karabakom-gstudio` pair with empty installation and runtime volumes.
  Leave the separate `karabakom-d341g` pair stopped. It shares original
  volumes. Do not start it. A recreated container or changed image requires
  a new inventory and review. Never edit a pin merely to make a check pass.
- Reserve a maintenance window covering the backup, two candidate starts,
  verification and potential rollback. Suspend all administrative, identity
  and business changes and prevent concurrent maintenance until acceptance
  or rollback. The scripts do not block other users from writing. Expect
  temporary interruption of Studio, client leases and Keycloak sessions.

## Commands

Run one command at a time. Stop on any error or nonzero exit code. Record
the successful checks and cold volume name privately. Do not capture secrets.

```powershell
Set-Location 'C:\Users\fazzini\git\karabakom'
$env:JAVA_HOME = "$HOME\.jdks\temurin-27.0.1.0.2"
$kit = '.\infrastructure\docker\manufacturing'
pwsh -NoProfile -File "$kit\Verify.ps1" -Phase Preflight
```

Expect **PASS Manufacturing Preflight**. This checks original service health,
five distinct recent lease renewals, identity, mounted volumes, namespace,
ports, local image IDs, embedded Server JAR and Web SHA-256. It restores all
five trees from `karabakom-d341g-backup-41c3a91e` to temporary storage,
compares their contents, verifies deployment inputs and the recorded
81,652-quad digest, and requires unused targets. The probes run locally with
networking disabled. No running service is stopped by Preflight.

```powershell
pwsh -NoProfile -File "$kit\Deploy.ps1" -MaintenanceWindow
```

Confirm only in the approved window. Deployment repeats preflight, stops
the original client, Studio and identity service, then copies the five
quiescent volumes and deployment inputs to a new protected
`karabakom-d341g-cold-<GUID>` volume. An allocated volume is unverified
until **PASS verified cold backup**. The script compares a restore with
the fresh source digest. It restarts the same Keycloak container and copies
the application and runtime stores into separate empty volumes. TLS stays
mounted read-only. No original store is repurposed.

Expect **PASS preserved dataset** with the current count and digest after
the first candidate startup. This check precedes admin audit events and
lease renewals. The script then starts the candidate again, verifies the
empty installation as administrator, starts the matching runtime client
and runs the Candidate checks. Expect **PASS Manufacturing Candidate**.
The candidate uses `karabakom:d341g-local`. Subsequent restarts must retain
the new volumes and client network namespace. Keep the original pair stopped.

```powershell
pwsh -NoProfile -File "$kit\Verify.ps1" -Phase Candidate
```

Expect **PASS Manufacturing Candidate**. Verification checks the served
JavaScript digest, authentication configuration, Keycloak issuer, container
ownership, administrator login and logout, zero stored configurations, no
active selection and all twelve presets. The administrator check uses the
existing protected local password in memory and appends normal server audit
events. No AI secret is requested. Allow up to three minutes for the five
renewing instances. The sixth, temporary instance expires by design.

Open [Studio](https://localhost:18443/studio/) and use the

Verify original users, roles, registered providers, history, approvals, triage
exceptions and runtime instances against the maintenance baseline. Verify
Reviewer and Steward denial and the normal Windows release. Keep all drafts
unsaved. Defer credential enablement until the
[offline escrow procedure](../../../docs/ai-custody.md#manufacturing--deferred-first-enrollment-before-d341h)
is approved and completed. D34.1.H remains closed.

## Rollback and interrupted runs

Deploy attempts to restart the retained originals on a caught cutover error,
then exits unsuccessfully even if recovery passed. Preflight failure requires
no rollback. Cancellation, host failure or a failed recovery check may require
manual intervention. Never allow two owners of a store.

If no business, identity or administrative writes need reconciliation, use
the same console setup and confirm the following command. This returns to
the pre-switch application and runtime volumes. Candidate-only audit records
remain in the retained candidate store. Keycloak retains its existing data.

```powershell
pwsh -NoProfile -File "$kit\Rollback.ps1" -NoBusinessWritesSinceCutover
pwsh -NoProfile -File "$kit\Verify.ps1" -Phase Original
```

Expect **PASS Manufacturing Original**. Candidate client and Studio must
be stopped, original TLS and endpoints available, and original lease
renewals healthy. Inspect the business and identity baseline again.
If writes have resumed, or the original volumes, identity or checks are
unavailable, keep traffic suspended. Preserve both sets and the backup.
Reconcile writes with the maintainer and use the
[cold restoration procedure](../../../docs/platform-deployment.md#upgrading-an-existing-studio-demonstration)
on separate volumes. Never reset, overwrite or empty a store to retry.
A populated target deliberately prevents another deployment attempt.

## Offline regression

`pwsh -NoProfile -File .\tests\packaging\manufacturing-offline.ps1`
uses simulated services and storage. It exercises control flow, including
failure and recovery. It does not qualify a live switch.
## D34.1.G.1 upgrade from running G

Use this section only for the already running karabakom-gstudio pair.
The older Deploy and Rollback scripts above target the earlier R1.3.E
transition. Never use them for G.1. Use PowerShell 7.4+ with normal
execution policy and an approved exclusive window. Suspend business and
identity writes through acceptance or rollback. Leave Keycloak running.
Retain all existing containers and volumes. Check available disk for two
additional cold copies. No credential retrieval or enrollment is needed.

Run from the checkout. Use a dedicated operator-controlled directory
outside the repository. Restrict changes to custodians and allow the
container read access. Start with an empty grants file. The commands
below preserve any existing file. Review existing grants before proceeding.

```powershell
$env:G1_POLICY = Join-Path $HOME 'Karabakom-G1-Policy'
if (!(Test-Path -LiteralPath $env:G1_POLICY)) { New-Item -ItemType Directory -Path $env:G1_POLICY }
if (!(Test-Path -LiteralPath "$env:G1_POLICY/grants")) { New-Item -ItemType File -Path "$env:G1_POLICY/grants" }
$upgrade = '.\infrastructure\docker\manufacturing\Upgrade.ps1'
pwsh -NoProfile -File $upgrade -Action Preflight
if ($LASTEXITCODE) { throw 'Preflight failed' }
pwsh -NoProfile -File $upgrade -Action Deploy -MaintenanceWindow
if ($LASTEXITCODE) { throw 'Inspect recovery before continuing' }
pwsh -NoProfile -File $upgrade -Action Verify
```

Confirm the prompts only during the approved window. Require PASS
Manufacturing G.1, then compare the business inventory, registrations,
approvals, runtime and AI state in Studio before releasing writes. No live
inference is needed. The upgrade copies the stopped G installation and
runtime trees with a byte comparison. It verifies the served Web hash,
HTTPS configuration, issuer and five client renewals. On deployment error
it attempts to restart G. For manual rollback during the freeze run

```powershell
pwsh -NoProfile -File $upgrade -Action Rollback -MaintenanceWindow
```

Require PASS restored G. Never run G on G.1 volumes. Its older AI state
reader cannot interpret a grant without ciphertext. Rollback returns to the
cold G snapshot and excludes subsequent changes. If writes resumed, stop
and reconcile before recovery. Preserve G.1 copies for investigation.
See the [policy format](../../../docs/ai-transport.md#private-http-exception).
