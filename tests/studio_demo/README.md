# Studio Manufacturing demo

## Showcase

Preview the [offline examples](../../demo/manufacturing/README.md#explore-the-snapshot)
without Docker or a running server. These read-only commands work before setup.

```powershell
.\demo.ps1 scenarios
.\demo.ps1 scenarios --equipment EQ-P204
```

Showcase preparation also checks the snapshot for inconsistent IDs, dates
and schedules. The historical D and G preparations ignore the snapshot.

Use Python 3.11 or later for showcase preparation and the SDKs. The offline
preview and legacy profiles keep their previous Python requirements.
Use a fresh PowerShell session with the prerequisites below. Set the profile
for the whole session. The [showcase sources](../../demo/manufacturing/README.md)
are independent of the historical D and G scenarios. Leave AR1012_WALKTHROUGH unset.

```powershell
$env:KARABAKOM_DEMO_PROFILE = 'showcase'
.\demo.ps1 rehearse
```

The [live discovery check](../../demo/manufacturing/README.md#live-discovery)
should report `SHOWCASE_RUNTIME providers=4 capabilities=8 leases=7 PASS`.
Rehearsal removes the registrations before preparing the review cases.
For a persistent session, follow the [local Studio instructions](../../demo/manufacturing/README.md#keep-providers-online-for-a-local-studio-session)
after switching to the new showcase. Live machine credentials are external.

The [maintenance review](../../demo/manufacturing/README.md#review-a-maintenance-update)
should report `STUDIO_QUEUES pending=2 triage=3`. Expect one registration
containing three blocked operations in Triage. Use a human account with the
appropriate Registry Operator and Semantic Steward permissions. The local
administrator manages roles. Preparation does not grant them to a live user.

### Studio checks after publication

DEMO.7 repeats the Studio Web reads on a temporary copy of the closed
showcase after the approval and triage cases have been prepared. The copy
uses the Studio configuration and a disposable signed interactive token.
The account is created only on the copy. This does not test a browser login
through a live Keycloak realm or the public reverse proxy.

1. With Registry Operator and Semantic Consumer, check the exact provider
   IDs in the current list. For each, the summary, publications, capabilities
   and both capability descriptions must agree on the same revision.
2. With no active providers the four details remain available. Discovery Lab
   has no choices for this user, who can only discover active services.
3. With all four providers active, expect 14 input and 23 output
   meanings on the unmodified showcase. Choose `equipmentName`. Without
   an identifier the service reports a missing input. Add the equipment
   identifier (displayed as `application/json/equipmentId` in the rehearsal)
   to find `GetEquipmentDetails` from `industrial-asset-service`.
4. Look for `SHOWCASE_OFFLINE details=4 choices=0 PASS` and
   `SHOWCASE_STUDIO providers=4 capabilities=8 discovery=PASS`.

For an existing installation, [check the deployment](../../demo/manufacturing/README.md#verify-studio-access)
before changing the catalog. Keep historical D and G data separate.

Rehearsal is disposable. To use the dedicated Windows host, first return to
the original configured server. Run each step separately and stop on error.
Prepare once only. Resume switches servers and upgrade builds a Studio clone.

```powershell
.\demo.ps1 live prepare
.\demo.ps1 live resume
.\demo.ps1 upgrade
```

An existing showcase keeps its original data. Resume and upgrade do not
seed the new queues. Use a fresh isolated installation to see these examples
and preserve existing volumes.

The source is `karabakom-ar1010-manufacturing-showcase` and the clone adds
`-studio`. To return from the clone run `.\demo.ps1 live rollback`, then
`.\demo.ps1 live original`. Verify the original before running
`Remove-Item Env:KARABAKOM_DEMO_PROFILE`. Existing installations are preserved.

## AR.10.12.G — Paired Manufacturing walkthrough

Use a fresh PowerShell session in this checkout on the dedicated Windows demo host. See the [walkthrough record](../../docs/analysis/ar-10-12-g-studio.md) for what still needs human observation. The original configured `karabakom-ar1010` server must be running, with trusted TLS, Keycloak and both public clients available. If an earlier UX clone is running, return to its source and then the original using the instructions for that checkout before switching. Keep the existing volumes.

Use JDK 27, Maven, Python 3.10+, Flutter 3.44.8, Visual Studio desktop tooling and Docker Desktop with Linux containers. Set JAVA_HOME to JDK 27. Check that the host has the intended demo installation. The following commands build the test fixture, stop the original server at the switch and use its loopback port. Run each line separately and stop on error.

```powershell
$env:AR1012_WALKTHROUGH = '1'
.\demo.ps1 status
.\demo.ps1 live prepare
.\demo.ps1 live resume
.\demo.ps1 upgrade
```

- Keep the flag set for every G command in this session. The initial preparation expects `STUDIO_QUEUES pending=97 triage=3`. It creates `karabakom-ar1010-manufacturing-g` once. The upgrade builds image `karabakom:ar-10-12-g`, copies the stopped G installation into a separate `-studio` volume, verifies it and launches Web and Windows. The standard demo retains its own names. Never mount the preparation directory into the live server.
- For an existing G installation, skip preparation. Resume the G source if the original server is active. Run the upgrade from the same checkout to reopen the G clone. Changes made to the clone stay there. If a volume exists without its container, stop and inspect it instead of reusing it.
- Sign in to Web at https://localhost:8443/studio/ and connect Windows to https://localhost:8443. Use the same Keycloak subject on both. The local administrator can assign Registry Operator and, for authorized correction and confirmation, Semantic Steward in Users & Roles on the **active G clone**. Use a second person for confirmation of a manual correction. Keep private credentials and subject identifiers out of the report.
- Record each observation before a write. Any change on one client affects the other. Inspect the same revision first, then refresh both after the decision. Keep AI and automatic approval off for the initial review.
- To return from the G Studio clone, run `.\demo.ps1 live rollback`, then `.\demo.ps1 live original`. Verify the original server is ready before clearing the flag with `Remove-Item Env:AR1012_WALKTHROUGH`. These switches interrupt the demo briefly. TLS and Keycloak remain external.

Use Python 3.10+, Docker Desktop and a trusted localhost certificate. Run from the checkout root.
The existing karabakom-ar1010 container and its installation volume are required for live commands.

- ./demo.ps1 status checks identity and state.
- ./demo.ps1 start and ./demo.ps1 stop control only this container.
- ./demo.ps1 verify checks Web and public auth configuration over HTTPS. Test login separately.
- After stop, ./demo.ps1 snapshot copies installation state including sensitive material to a new local Docker volume. Protect it like the original. Keycloak and TLS remain separate.
- ./demo.ps1 restore --snapshot NAME verifies a fresh clone. Never replaces or switches the active volume. Keep the original until the restored instance is separately qualified.
- ./demo.ps1 rehearse needs Maven and Temurin 27. It runs the 100-offering revision, independent publication and automatic policy tests separately from a temporary four-origin industrial fixture. No live writes. Run in a disposable checkout as Maven updates target directories.

Live population still requires provider identities, source assignments, catalog grants and independent user permissions. Do not mount synthetic signing keys into the SSO installation. The existing 8443 Registry was empty on 2026-12-23. Do not count rehearsal as authenticated qualification.

## Studio UX remediation

AR.10.10.UX | 24 December 2026 | UX.A–E accepted. UX-17 allows confirmation from the first proposal page. See the operator checklist and verification boundaries below.

| ID | Resolution and acceptance check |
| --- | --- |
| UX-01 | Show the authorized display name in Users & Roles and the session menu. Fall back to the subject and keep identity details accessible. |
| UX-02 | Format last login in the user's locale and time zone. Preserve the exact timestamp in details. |
| UX-03 | Test importing JWKS after filling the OIDC form. Preserve unsaved fields on success, error and cancellation. |
| UX-04 | Suggest public-keys.json as the server filename. Keep the workstation file picker separate and explain invalid paths inline. |
| UX-05 | Distinguish discovery host restrictions, key validation and actual login. Show the exact blocked host and port and the governed activation steps. |
| UX-06 | Before leaving bootstrap, check runtime readiness, discovery status and persistence including TDB2 initialization when required. Distinguish blockers from untested checks and show recovery steps. |
| UX-07 | Separate Registry-wide role operations from exact Discovery and mapping review assignments. |
| UX-08 | Explain semantic mapping review and Registry approval separately. Show effective actions without expanding grants. |
| UX-09 | Distinguish pending access, active accounts without usable permissions and empty authorized results. Offer a safe access check without revealing hidden resources. |
| UX-10 | Publish projected JWKS on Windows PowerShell 5.1 and PowerShell 7. Test new and existing destinations and preserve the previous file on failure. |
| UX-11 | Superseded by UX.E. Verify that role assignment needs no provider picker or Registry URNs. |
| UX-12 | For Discovery, verify multiline paste, deduplication and readback of all 66 test entries. Flag partial saves. |
| UX-13 | In Triage, identify the affected offering and field, issue, owner and next action. Explain missing prerequisites for disabled actions, including the decision reason. Keep hashes and raw paths in details. |
| UX-14 | Search authorized concepts by name and description. Show the selected capability or field, current mapping and proposed replacement together. Verify the correction flow below. |

**UX-14 — Searchable concept selection in Triage (confirmed).** For a manual correction, let the operator search authorized enterprise concepts by name and select “Get maintenance work order” for the maintenance capability. Show enough context to distinguish similar matches. Resolve the concept IRI and active edition IRI automatically and expose both on demand. Require no manual IRI entry. At save time, revalidate authorization, target compatibility, qualification revision and the selected edition. If the edition changed, require a fresh selection. Preserve the decision reason, audit trail and independent reviewer confirmation.

**UX.B verification.** [Java 27](https://github.com/Massimiliano81/karabakom/actions/runs/51540256511) passed 14 administration, authorization and catalog tests. The [Flutter checks](https://github.com/Massimiliano81/karabakom/actions/runs/51541048739) use a simulated administrator and controlled responses. See [Registry access](../../docs/semantic-registry.md#assigning-registry-access-in-studio) for the read-only preview and account update boundaries.

UX.E supersedes UX-11 and the Registry parts of UX-07 and UX-12. Check Registry Operator with zero managed Registry resources on the new image. Verify all four providers and both queues and deny administrator-only previews. Prior scoped checks below refer to earlier builds.

**UX.C verification.** [Java 27](https://github.com/Massimiliano81/karabakom/actions/runs/51541939074/job/159292729128) covered administration, resource-server and human authorization tests, including rejected MCP activation before key movement. [Windows](https://github.com/Massimiliano81/karabakom/actions/runs/51542155514/job/159293435345) exercised JWKS creation, replacement and rejected input on Windows PowerShell 5.1 and PowerShell 7. [Studio checks](https://github.com/Massimiliano81/karabakom/actions/runs/51542397800) use controlled responses. See [deployment](../../docs/platform-deployment.md) for the explicit MCP activation check.

For UX.D, verify display names and local timestamps in both languages. If profile claims are missing, the session menu retains its generic label and Users & Roles can show the subject. On a disposable bootstrap installation check that draft fields survive JWKS import, cancellation and rejection, and verify missing services before activation. Do not initialize a fresh store over the populated demo. A blocked OIDC metadata probe does not establish a failed login.

**Regression checks.** Compare administrator and scoped SSO views on the same isolated installation. Exercise allowed and denied reads, stale editions, wrong target kinds, independent confirmation and unchanged publication until approval. Verify English and Italian on Web and Windows Desktop. Record any untested cases explicitly.

**Additional inspection findings.** Verify the provenance of A2A field schemas, distinguish supplemental declarations from Agent Card metadata and reproduce duplicate field labels before fixing the rendering. Keep correction of an already published mapping through a new governed revision as a separate design question.

Next live target: 12 synthetic providers across Native, OpenAPI, MCP and A2A. Keep the single-provider 97/3 case separate. No live AI or automatic approvals by default.

## Retained industrial fixture

Run ./demo.ps1 populate with the same prerequisites as rehearse to retain a fresh private installation under ~/.karabakom-demo/industrial-*/fixture/shared. Each run uses a new directory. The directory can contain signing keys and test credentials. Never commit it, share it or attach it to the running 8443 instance. The generated installation uses the packaged test issuer. This command does not enroll providers in Keycloak. Failed runs can leave incomplete private directories.

## Verification record

Run ./demo.ps1 offerings for only the three isolated offering tests. The underlying Maven run on Temurin 27 passed three tests without skips in [CI](https://github.com/Massimiliano81/karabakom/actions/runs/51393018344).

### AR.10.10.DEMO.B | Isolated Manufacturing population

[Temurin 27, Ubuntu and PowerShell run](https://github.com/Massimiliano81/karabakom/actions/runs/51396782388) passed ./demo.ps1 populate on the fixture changes. This covers the three offering tests, independent confirmations, four published origins, eight REST contract members, field-owner denial and agent discovery (one OpenAPI offering, zero rejected). Run locally to generate a fresh private installation. No CI data or signing material is exported.

The old Native interface exposed both operations together and failed scoped compilation with INSEPARABLE_BINDING. Two interfaces sharing the same contract revision produced an immutable graph conflict in [an intermediate run](https://github.com/Massimiliano81/karabakom/actions/runs/51395484927). Track that case separately. The demo now gives lookup and listing independent interfaces and contracts and checks both exact revisions. Imported multi-offering confirmation uses the individual review IDs. The initial OpenAPI history check matches both reviews to distinct current publication events and eligible pins.

Scope excludes the successor scenario, the twelve-provider target, the Windows Docker lifecycle, Keycloak enrollment and authenticated Studio inspection. The live installation remains separate. No policy change or automatic approval is required.

## DEMO.D | Switch a local Studio installation to Manufacturing

Only for the dedicated Docker Desktop installation karabakom-ar1010 on localhost:8443 with its original TLS volume, public-keys.json, admin-verifier.json and the karabakom-demo realm at https://localhost:19443. Requires Windows PowerShell, Docker Linux containers, Python 3.10+, Maven and Temurin 27 on PATH with JAVA_HOME set. Use a private checkout. Close active Studio sessions before switching.

If upgrading from DEMO.C, first run ./demo.ps1 live original with the previous checkout while its demo is active. Preserve the previous container and volume. The D commands operate on a separate container and volume. The old database cannot be repaired by assigning broader roles or restarting.

1. Run ./demo.ps1 live prepare while the original is running. It builds and qualifies fresh synthetic data in the user's private demo folder. The additional maintenance revision must produce one pending review and one triage result. The script creates a separate installation and container, both named karabakom-ar1010-manufacturing-d. It refuses to overwrite a volume. The original installation is mounted read-only. Only the closed fixture database is imported. Fixture private keys, test verifier and test public key file stay outside the demo. Local admin verifier and public keys are copied once from the original; changes afterward are independent. TLS is mounted read-only. Protect both volumes and the private temporary fixture directory.
2. Run ./demo.ps1 live resume. This stops the original before binding the same loopback port to preserve the registered redirect. The script attempts to restart the previous server on failed startup or HTTPS readiness. Use only one instance at a time. If manually recovering after interruption, inspect docker ps -a and start the original only after the demo stops.
3. Open https://localhost:8443/studio/ in a fresh session or connect Desktop to https://localhost:8443. Sign in through SSO. A new user should be pending. Verify the intended user's subject in Keycloak. Never substitute a username or the local application account ID.
4. Run ./demo.ps1 live grant --subject KEYCLOAK_SUBJECT_UUID from a private interactive terminal. Supply the demo local administrator password only at the hidden prompt. This assigns Registry Operator (including validation, rejection and withdrawal) across the entire Registry to that exact pending user. It does not grant registry:approve. For independent approval testing, use a separate authorized account and explicitly review Semantic Steward permissions in Users & Roles. The IdP must issue the matching operation scopes. No Keycloak realm changes are made.
5. Check access again. Inspect four providers, eight operations, the pending maintenance revision and Triage in Web and Desktop. The original instance has a separate user database. If no rows are visible verify scopes, roles and filters before changing roles.
6. Run ./demo.ps1 live checkpoint for a verified cold copy of the demo volume with a short outage. TLS and Keycloak are external. The existing top-level restore command targets original installation snapshots only. No automatic overwrite or rollback of the demo database is provided.
7. Run ./demo.ps1 live original to return to the original container. Use live resume to revisit the same demo. Do not rerun prepare as a reset.

The four-provider scenario is independent of the 100-offering test. No live AI, public deployment or automatic approvals. The host image must match the test code. No provider runtime leases are kept alive by this script.

### Verification boundary

[Linux CI run](https://github.com/Massimiliano81/karabakom/actions/runs/51400416973) exercised the mixed revision, four-origin publication, REST assertions and Docker startup with a Flutter release build, fresh disposable TLS certificate, synthetic public key and local administrator. The test image uses the runner JDK and Ubuntu. It checked the configured issuer, Web response, admin login, user list and logout. It did not perform a Keycloak sign-in, user grant, Windows Desktop inspection, snapshot or switch back to a running original. Those checks remain open on the local host.

### DEMO.D | Queue visibility across deployment

The isolated fixture now selects the target issuer before admitting and qualifying the mixed maintenance revision. The fixture uses independent test keys only during offline preparation. The Docker server verifies tokens with the original installation's trusted JWKS. No existing evidence is rewritten. Read access is separate from permission to approve.

[Control](https://github.com/Massimiliano81/karabakom/actions/runs/51507520936) returned zero pending and one triage row both before and after restart. [Corrected Docker test](https://github.com/Massimiliano81/karabakom/actions/runs/51507570721) built Flutter Web, assigned Registry Operator through live.grant, verified stored resources and asserted one scoped pending offering and one triage row for maintenance-management-api twice. The CI-only smoke test requires PyJWT with cryptography (tested with pyjwt[crypto]==2.10.1). Its ephemeral signing key is independent from the fixture. The test exercises signed human HTTPS requests rather than browser PKCE. Actual Windows Keycloak, Web and Desktop visual verification remain open.

## UX.D | Integrated Web and Windows inspection

Before UX-17, if a UX.D or UX.E clone is running, first run ./demo.ps1 live rollback from that clone's checkout. UX-17 uses a separate clone of Manufacturing D, so changes made on previous clones remain there. Review existing Registry role assignments before switching.

Use a fresh detached worktree of this change with JDK 27, Maven, Python, Flutter 3.44.8, Visual Studio Windows desktop tooling and Docker Desktop. Close existing Studio sessions. Keep Keycloak and the previous Manufacturing D server running. In PowerShell, run `.\demo.ps1 upgrade` from the worktree root. The command builds the Web/server image and desktop before interrupting the demo, then opens both clients. The first run stops Manufacturing D, makes a verified cold copy and verifies Setup on the clone. The original installation, previous demo volume and external TLS and Keycloak volumes are retained. The copy contains sensitive data and must be protected like the original.

Use `.\demo.ps1 live rollback` to return to the previous demo or `.\demo.ps1 live ux` to resume the clone. Changes on each volume stay on that volume. Failed starts attempt to restart the previous container. A failed copy is retained for diagnosis. Do not prepare, reseed or reset permissions to perform this check.

### Operator checklist

1. Open https://localhost:8443/studio/ and connect Windows to https://localhost:8443. Check both languages, narrow and wide layouts, account menu and local last-login time. Record any clipping or untranslated controls.
2. In Users & Roles, check the Registry-wide notice. Verify the old picker and Registry URN field are absent. Review permission previews, Identity Provider and the separate Discovery and mapping controls. Cancel without changing assignments.
3. Sign in through SSO on both clients. Compare visible providers and queues with the existing account. For the unmodified Manufacturing D fixture expect four providers, one approval and one triage row. Compare pagination, permission-dependent actions, approval origin, current and pending revisions. The independent 100-offering exercise is separate.
4. Open Maintenance Planning Agent → Plan preventive maintenance → Contract. Compare with [the skill supplement](../packaging/d40-industrial/plan-preventive-maintenance-supplement.json). The second diagnosticSeverity and maintenanceWindow labels are expansion controls for enum values and nested properties. Confirm Low/Medium/High and availableFrom/availableUntil, and record whether the controls and provenance are clear.
5. With a reviewer authorized to manage offerings, open maintenance-management-api → Triage → Review offerings. Select the capability, search for Get maintenance work order and inspect the proposed meaning and technical details. Check the reason requirement and clear the draft. Do not publish or approve during visual inspection. A Registry Operator alone cannot perform this action.

6. UX-17. On a multi-page proposal, an eligible reviewer can select Confirm proposal on the first page. Check that the dialog covers the full revision and cancel. Check that the author of a manual correction cannot confirm it. Do not change the production AI setting.

Record results separately for Web and Windows. CI cannot certify the operator's Keycloak sign-in or desktop appearance.

### Qualification evidence

[Windows release](https://github.com/Massimiliano81/karabakom/actions/runs/51543033614) built the x64 desktop client and passed 20 Flutter tests. [Disposable Linux run](https://github.com/Massimiliano81/karabakom/actions/runs/51543197335) built Web and Java, exercised signed reviewer access, used a verified cold copy, checked four administrator previews and ordinary-user denial, and switched back and forth while retaining the two queues. This uses synthetic identities, temporary HTTPS and a runner-built Ubuntu image on both sides of the switch. It does not prove migration from an older local binary, the Alpine distribution build or interactive Keycloak access.

[Integrated rerun](https://github.com/Massimiliano81/karabakom/actions/runs/51543426611) also checked PowerShell syntax on Windows and confirmed 66 exact resources on the disposable account. With scoped management rights, the capability search returned Get maintenance work order with its edition. No correction was submitted.

### UX.E and UX-17 consolidation | 24 December 2026

[Integration](https://github.com/Massimiliano81/karabakom/actions/runs/51570689079) passed 97 targeted Java tests, four AI provider tests, Web and Windows release builds, and Studio regressions. The four-provider regression now expects Registry-wide role access and still rejects revocation during reads. Registry picker checks were replaced by role-only submission and Discovery readback checks. The independent static review found no blocking issue.

[Demo rerun](https://github.com/Massimiliano81/karabakom/actions/runs/51571267307) exercised the isolated HTTPS fixture, restart, role-only access, queues and rollback. [Windows regression](https://github.com/Massimiliano81/karabakom/actions/runs/51571623833) passed 74 tests against stored visual references, including first-page confirmation with automatic, manual and isolated assisted proposals. Production AI stays locked. These checks do not certify live Keycloak, a deployment on the maintainer's PC or release readiness.
