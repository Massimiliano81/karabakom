# R1.4 Approvals · production qualification

20 December 2026 · **R1.4 PASS · Level 3 milestone qualification**

## Final maintainer acceptance

On 20 December 2026 the maintainer personally completed the visual and functional review of the deployed Manufacturing Studio and explicitly accepted the final implementation and visual design as delivered. Acceptance covers Approvals and the revised Provider Detail layout. Capabilities contains Contract and Semantic View. Instances and History open independently at provider scope.

The [navigation decision](../studio-design-conventions.md#provider-detail-in-r14), [projection equivalence](../adr/0033-studio-bounded-read-architecture.md#decision) and [registration decisions](../adr/0034-registration-decisions.md) remain in force. R1.5 requires separate authorization. No public release was authorized.

The final walkthrough and artifact table below take precedence over earlier runs. Private captures, raw observations, installation data and diagnostic logs remain local. The concurrent-load timeout and unexercised scenarios recorded below remain limitations.

### Closure verification

The closure edits affect documentation only. The running Studio image, Web bundle and Registry JAR matched the hashes in [deployment and recovery](#deployment-and-recovery). The deployed Server JAR matched the [cross-screen build](#deployed-and-built-artifacts) and Persistence matched the [20 December requalification](#20-december-production-requalification). The workstation Server JAR differed at archive level. Its entry names and uncompressed bytes matched the deployed JAR. The workstation Windows app.so matched the final build record.

**PASS** on 20 December at closure. Flutter analysis found no issues and 60 tests passed with the same two historical skips. Offline Maven on Java 27 passed all 38 focused tests across RegistryTest (22), RegistrationTest (10), ProviderHttpTest (2) and ProviderReadBudgetTest (4).

**REUSED** for unchanged paths. The recorded packaged, semantic, recovery, authorization and independent review results apply within their original limits. The final Provider Detail checks supersede the earlier presentation results. Closure involved no redeployment, fixture changes, live writes or changes to configuration, dependencies or semantic editions.

## Qualification baseline

The implementation was qualified on main at `eb784fa7dcacc771564569022af1415a2cdf29f0` plus the R1.4 changes in this commit. See [the assessment](r1-4-approvals-assessment.md), [approved prototype](r1-4-approvals-prototype.html), [decision](../adr/0034-registration-decisions.md) and [API](../registration-api.md). The 20 December follow-up started with uncommitted implementation, tests, documentation, screenshots and a 19 December report already present. The five original artifact hashes matched before rebuilding. The follow-up below supersedes earlier results on changed paths. The qualification runs preceded staging and commit.

## Provider Detail refinement

20 December 2026 · **Accepted as delivered.**

The [approved navigation](../studio-design-conventions.md#provider-detail-in-r14)
replaces earlier five-tab walkthroughs and captures. The written brief and
Studio design system were available. Direct comparison with the referenced
mockup was NOT_RUN because the image was absent from the task materials.

### Authenticated walkthrough

Open [Manufacturing Studio](https://localhost:18443/studio/) and select
production-planning in Registry → Providers. The reviewer used read-only
consultation throughout.

1. Inspect concurrent publications
   and page two. Search for
   Create production order
   and compare three distinct offerings.
2. Select API 1.4.0 and inspect the highlighted capability.
   Compare the offering with its canonical meaning and inspect the input and
   output properties in Contract.
3. Open Semantic View.
   Compare the capability association with individual input and output rows.
   Select input equipmentId for concept details.
   The catalog supplies a description here. Studio reserves the definition
   label for a declared definition. Use the information button for exact pins.
4. Check the 570-pixel view
   and Back to capabilities. Compare authenticated Windows Contract,
   concept,
   Instances and
   History.

### Targeted regression

Level 2 follow-up to the earlier milestone qualification. Changed presentation,
mapping label projection and their consumers received fresh checks. No change
to registration, persistence, reasoning, ontology or runtime aggregation.
Earlier captures and binaries do not qualify the revised UI.

| Check | State | Evidence and limits |
| --- | --- | --- |
| Flutter | PASS | `flutter analyze --no-pub` clean. `flutter test --no-pub -r expanded` passed 60 tests. Two historical shell and IdP captures predate R1.3.C navigation and remained skipped (NOT_RUN). Coverage includes rapid changes, late denials, cursor expiry, multiple contract choices, hidden detail, duplicate labels, exact evidence, nested arrays, enum, cardinality and unknown requiredness. |
| Registry | PASS | Java 27 offline Maven package with RegistryTest (22), ProviderHttpTest (2) and ProviderReadBudgetTest (4). The default Java 21 test runner rejected class version 71. Rerunning on Java 27 passed. Mapping page assertions compare target, selector, category, edition and label with selected detail, leaving definition and description deferred. |
| Authenticated Web and REST | PASS | Edge used the persistent reviewer. Native Get equipment details, OpenAPI Create production order, MCP Analyze equipment condition and A2A Plan preventive maintenance returned one selected contract each, respectively 8, 6, 8 and 8 associations. First-row labels were nonempty and matched describe. Multiple contracts were exercised with widget fixtures. |
| Requests | PASS | Initial provider, publication and capability reads only. Next page and search each added one capability request. Selection added one capability describe and one contract page followed by the sole contract describe. Semantic View added one mapping page. Only the chosen row added a mapping describe. No per-row HTTP loop. |
| Provider scope | PASS | Authoritative and light current, withdrawn and active provider inventories agreed. Four active providers. Production Planning returned 29 offerings for 17 canonical capabilities. Versions 1.5.0, 1.4.0 and 1.3.0 returned 17, 6 and 6 offerings and 3, 0 and 0 observed instances. History joins matched every canonical capability. A burst initially returned HTTP 429. A paced retry completed. |
| Large catalog | PASS | Existing R13e832Probe on an isolated copy of the retained D46 fixture with deployed libraries. Full and limited readers each traversed 52 pages of 16 with 832 unique MCP offering revisions. Maximum observed page times 166 and 92 ms. The packaged test identity helper required the R13B batch setting on retry. |
| Windows | PASS | Normal release built. Authenticated automation drove the production widgets in a separate Windows entry point using the existing SSO redirect helper. Manual standalone default-browser handoff NOT_RUN. |
| Independent critical review | PASS | Review identified missing list labels, stale detail and denial handling, hidden reads, choice ordering, incomplete identity checks and nested constraints. Corrected with bounded grant-checked labels, in-tree disclosures, request invalidation, explicit multiple-contract choice, exact response checks and schema rendering. Follow-up review found the narrow Back path could still load hidden detail. Corrected and covered by the no-request assertion on return from History. |
| Release and unrelated systems | NOT_APPLICABLE | No new ontology, persistence, lifecycle, protocol or release gate. No R1.5 work or release authorization. |

### Deployment and recovery

Before deployment, cold-copied and byte-compared installation, runtime data,
TLS, identity data and identity TLS plus Compose and realm configuration in
Docker volume `karabakom-r14-backup-6c95882e-v3`. Rollback image
`karabakom:r14-recovery-6c95882e`. Restore those five directories into
separate empty volumes with original ownership, use the saved configuration
and rollback image in isolation, then verify before cutover. The restored
installation opened independently with 78,287 quads. No concurrent access
to live TDB2 files.

Only the Web payload and Registry JAR changed in the deployed image.
Studio and its network-sharing runtime client were recreated on the original
volumes with the same client image. A separate post-deployment cold copy had
78,287 quads. Typed comparison isolated the reviewer's lastLoginAt and
login-driven version. All other fields and quads matched. Installation files
outside the database and runtime lock matched. The authenticated business
inventory matched across ten providers and all three pending scenarios.
No registration or decision was written by the walkthrough.

| Artifact | SHA-256 |
| --- | --- |
| Deployment image | `b7fa085040dab9c86734740bc7eca3c2f249cc626ad9aa72c8f68d2f07faf4a1` |
| Web main.dart.js | `fde6c53bdae4da83c2c753f1a9a75876f659e03f7bdbf335d96afd98a836210d` |
| Registry JAR | `b60d2a4193b543d2c764e84d92a7940ac90c5ca88f547da4317de799cde04298` |
| Windows release data/app.so | `74afc1579840f0d8e697b186aa4df7918488fc844180597748e6f2392a64418b` |
| Reviewer business inventory before and after | `b57102a4ece3ca0fa6a05fc5ec4197ca52a481ef0d3ed826275a0b791f08acac` |

## 20 December · Cross-screen remediation

**Historical walkthrough before the final navigation refinement.** Use [the persistent Manufacturing installation](https://localhost:18443/studio/) for this read-only walkthrough. The nine-item installation on port 18475 was separate. No decision or runtime modification is part of this walkthrough. [Original assessment](r1-4-cross-screen-assessment.md) · [Architecture](../adr/0033-studio-bounded-read-architecture.md#decision) · [Registry contract](../semantic-registry.md#studio-publication-and-runtime-scope).

### Visual checklist

- In Providers apply Active. Compare the four providers with the Active rows in the unfiltered list at the same observation time. Clear the filter. Inspect Industrial Asset Service without selecting an offering. Confirm the asset-only scope.
- Open Production Planning. Check All published versions, three versions plus All and 1.4.0 in Windows. Page through the offerings. Compare the version column and expand a row for exact references.
- Select Create production order on 1.4.0. Compare Contracts and Semantic Mapping. Repeat in Windows with Contracts and Semantic Mapping. Switch to another version. Verify the old selection disappears.
- Open Instances on Web and Windows. Compare the provider view with Only this offering for Authorize overtime shift on 1.5.0. Check observation time and expiry. The temporary replica cycles through live, expiring and retained expired states.
- Open History on Web and Windows before selecting any capability. Follow Next page even on a short page. Compare filtered history and the canonical capability filter. Check the two withdrawn providers separately.
- As the authorized reviewer open Approvals and compare the three pending revisions below. Leave every proposal pending. Governance screenshots remain private.

### Before and after

| Observation | Before | Corrected production observation |
| --- | --- | --- |
| Authorized inventory | Ten current and two withdrawn. Seven providers in the assessment matrix | Same IDs and visibility in both searches. The seven are a subset of the ten. |
| ACTIVE | Complete 4, lightweight 1 | Both 4. Equipment Diagnostics, Industrial Asset Service, Maintenance Planning Agent and Production Planning. |
| Production Planning | Repeated indistinguishable names | 29 distinct offering revisions, 17 canonical capabilities. API 1.3.0 has 6, 1.4.0 has 6 and 1.5.0 has 17. Filtered traversal preserves the all-version subsequence. |
| Runtime | Selected offering required, three asset-only providers missing | Three Planning registrations observed on Authorize overtime shift, none on the other 28 offerings. Retained expiry does not establish availability. Native, MCP and A2A each have one asset-only lease and no offering match. |
| History | Capability selection required for current providers | Default provider timeline, current and historical publication filters, capability identity joined across versions. All 17 Planning capability histories matched their event sets. No inferred supersession. |
| Work Order Management | Ambiguous previous proposal | API 1.3.0 current. Pending 1.6.0 proposes coexistence with 1.3.0. |
| Inventory Management | Rejection and published comparison hard to distinguish | API 1.3.0 current. Corrected pending 1.6.1 proposes coexistence. Rejected comparison 1.6.0. |
| Quality Control | Replacement could be mistaken for an existing change | API 1.3.0 current. Pending 1.6.1 proposes replacement. Rejected comparison 1.6.0. |
| Contract metadata | Blank imported contract versions | Verified OpenAPI versions and A2A agent 1.2.0. Native contract 1.4.0. MCP has no declared tool version. 2026-07-28 is a registration revision. |

### Qualification and preservation

Level 3, impact-based. Changed reads, consumer interactions, authorization and recovery were exercised afresh. OWL profile, SHACL composition, ontology editions and reasoning algorithms are NOT_APPLICABLE to this read-only projection change. No new store, access index, dependency or persistent schema.

| Check | State | Evidence |
| --- | --- | --- |
| Backend regression | PASS | Java 27, offline Maven. 22 Registry, 10 Registration and two Provider HTTP tests. Focused final rerun of the affected registry scenario and two HTTP checks after withdrawn predicates and sparse coverage. See workstation logs `.local-demo/r14-final-regression.log` and `r14-sparse.log`. |
| Bounded reads | PASS | 256 empty configured providers plus four visible providers, sparse refill, namespace and predecessor grant restrictions, status/origin/query combinations, withdrawal, Unicode-safe validation, page-size rejection, deadline cancellation and serialized UTF-8 limit. No generalized work quota restored. |
| Large installation | PASS | `r14-scale.log` on an isolated copy of the retained D46 832-offering fixture. 835 offering identities overall. MCP had 183 publications and 832 offerings. The packaged CP8 probe checks page uniqueness, anchor coverage and exact order after filtering. Run the four-origin driver with AR72_BATCH=CP8AREMEDIATION, R14_PROJECTION_CHECK=1, D40_MEASURE_ACTION=cp8-providers and D40_MEASURE_INSTALLATION pointing at a disposable copy. |
| Supersession | PASS | `r14-fixture-final.log`. Fresh isolated D40_INDUSTRIAL_CHECK=1. Before, API 2.1.0, one publication and two eligible pins. After governed replacement, only 2.2.0 current, two eligible successor pins, original pins ineligible, both publication events and the linked supersession retained. Discovery replaced its match. Packaged HTTPS checked 20 sections. Five revisions survived evidence restore. |
| Studio regression | PASS | Flutter analysis clean. 57 tests passed, two skipped. Web release and normal Windows release built. Authenticated Edge and Windows exercised the production widgets against the persistent Keycloak installation. Windows automation used a local entry point to drive pointer events and complete the browser redirect with the existing reviewer. The standalone executable's manual default-browser handoff is NOT_RUN. |
| Independent critical review | PASS with corrections | A separate reviewer traced authority, historical visibility, multi-asset scope, epoch binding, Unicode validation, cursor and selection races. Corrections included bounded asset witnesses, predecessor effect scope, both ends of replacement, filtering before paging, explicit version column and stale responses. Final review identified two Flutter integration issues. Changed filtered withdrawal to lightweight search and separated a lease race from a changed publication head. Added a regression for retry followed by a changed head. The independent reviewer rechecked both fixes and the selected role labels, with no remaining material findings in those paths. |

The initial packaged fixture needed the standard effect backfill and complete cursor traversal. Early Flutter checks exposed changed copy, scrolling requirements and a test timer leak. All were corrected. A local listener held a target dependency JAR, so packaging skipped Maven's dependency copy and assembled the Docker payload independently with the rebuilt module JARs. The deployment retained the existing Compose volumes. A client tied to the old Studio network namespace initially retried without leases. Recreating it from the original client image with the same runtime volume restored six registrations. A concurrent heartbeat produced HTTP 409 and a burst produced 429. Both were treated as transient failures and verified again, never counted as empty observations.

The verified cold backup is Docker volume `karabakom-r14-backup-22425f87-v2`. It includes byte-compared installation, runtime_data, tls, idp_data, idp_tls, Compose and realm files. The rollback image is `karabakom:r14-recovery-22425f87`. The unversioned workstation verification tools and reviewer credentials remain protected locally. For recovery, stop the stack, restore the five directories to separate empty volumes preserving owner and permissions, attach the backup configuration and rollback image to an isolated Compose project and verify before any cutover. No live TDB2 directory was opened by a second process.

A restored copy had 78,287 quads, sorted SHA-256 digest `b08463b648da07567e4ed79ca66cb397bba57d9f16fe50f4d802b3aa0c4dd015`. Full post-deployment digests changed. Exact comparison isolated one human account record. Typed equality after excluding the login timestamp and login-driven version confirmed unchanged authorization, including unordered managed grants. All other quads and installation files outside the database and runtime lock matched. The independent reviewer-view digest over all current provider IDs, offering and capability identities, event IDs and three pending rows remained `b57102a4ece3ca0fa6a05fc5ec4197ca52a481ef0d3ed826275a0b791f08acac`. There were no registration decisions on 18443.

The final cold comparison after both interactive runs counted 78,287 quads, digest `b918537b595af4fabefd96f3d1cf76cfc98f84cd374d795c8c6b9a39c3ecbfdf`. The same single account difference was verified. Both TLS volumes and runtime client files matched the backup byte for byte. Keycloak continued using its original data volume. Its running session database was excluded from the post-deployment byte comparison. Studio returned HTTP 200 after restart and the client resumed heartbeats in the Studio network namespace.

### Deployed and built artifacts

| Artifact | SHA-256 |
| --- | --- |
| Local Docker image `karabakom:r14-manufacturing` | `6c95882eddda3d3e614ccd5a4b2637ab46002c11cedb013aa85f4c3c291d5190` |
| Server JAR | `307c4240f49b121ce47c27cc098ff3c53add348fce97df472264286c5bd334ad` |
| Registry JAR | `2874c8635fb7eaedcba06d8f2ce60cb5985a38952b18c49269452b0031822fb3` |
| Web `main.dart.js` | `fd8188be10cc5237dde31f789eb86f7014e0edb1d4f1e6b1769e8b2a09d14255` |
| Standard Windows release `data/app.so` | `b28dcafdf1f04dbd5fbe5d787f07b5fb706c21adb87fb25582a0acc1a1882198` |

## Earlier Approvals and runtime walkthroughs

The original nine-item Approvals fixture was separate from the three pending scenarios in the accepted installation. Reviewers checked filtering, paging, corrected proposals, required rejection reasons and confirmation dialogs. Decision tests used isolated fixtures. The runtime observations below predate provider-wide navigation.

| Provider | Before extension | Provider-wide REST after restart | Selected offering in Studio |
| --- | --- | --- | --- |
| Production Planning · OpenAPI | Two renewing replicas | Two renewing and one temporary | All three on Authorize overtime shift during the active window |
| Industrial Asset Service · Native | Empty | asset-line-one | No offering claim |
| Equipment Diagnostics · MCP | Empty | diagnostics-main | No offering claim |
| Maintenance Planning Agent · A2A | Empty | planning-agent | No offering claim |
| Inventory Management · OpenAPI | Empty | Empty | Empty |

**Why Instances appeared empty.** The previous client registered only two renewing Production Planning instances on one exact offering. Its temporary instance had a persistent one-time marker and did not reappear after backend restart. The other sampled providers had no leases. At that stage Studio sent the selected offering revision to `instances-light/search`. A provider-wide read at `instances/search` includes authorized asset-only registrations. The difference is observable even when publication is current.

**Qualification limit.** The original installation rejected the three historical Native, MCP and A2A offering pins with HTTP 422 UNPUBLISHED_OFFERING. The [demo client](../../tests/packaging/ManufacturingRuntime.java) advertises their exact published asset revisions only. Their asset leases cannot serve as evidence of offering availability. To show those particular offerings as operational in Studio requires resolving their publication eligibility under governance. No eligibility rule, publication, database record or screen was changed to force visibility.

**PASS for the exercised runtime lifecycle.** The SDK inspected the initial two instances, then verified accepted pins and expirations against provider-scoped GET after registration and renewal. Reviewer REST captured full and selected rows before and after the Compose restart. All six clients automatically returned. During a separate shutdown test node B disappeared, node A remained, and B registered again. The temporary lease was observed ACTIVE, EXPIRING and EXPIRED. The Web capture shows last heartbeats at 07:27:03 and 07:27:09 local time. Windows shows their renewals at 07:27:33 and 07:27:39 and the temporary expiry at 07:27:49. The authenticated Windows test entry point opened the production Provider Detail widget with a real Keycloak authorization code and loopback callback. Web used the deployed app and Keycloak. The workstation files `leases-before.json`, `leases-after.json`, `leases-restarted.json` and `runtime-results.log` are under `.local-demo/r1-3-e`.

The demo configuration changed only the 600/120 second lease and heartbeat settings to 90/30 and granted register, heartbeat, deregister and read on the two existing MCP and A2A fixture principals. The SDK class and public revision pins are in the runtime volume. The original configuration and Compose file remain available locally as `runtime-config.yaml` and `compose.before-runtime.yaml`. The client uses the existing fixture signer inside the isolated runtime container. No new dependency or production runtime mechanism was added.

## 20 December production requalification

The independent reviewer identified missing comparison evidence on bare COEXIST, retirement of the exact predecessor breaking replacement replay, missing revalidation after an interrupted coexistence confirmation, model lifetime during cancellation, and unnecessary evidence reconstruction. The corrected writer requires a comparison for an explicit declaration, rechecks named publication activity on new publication, and authorizes exact replay before checking the retired predecessor. Validation, confirmation and publication retain borrowed inputs until worker cleanup. Reads reuse authorized scopes and avoid building definition models for access checks. Rejection scans compare stored packet digests before decompression. Independent static reinspection found no outstanding material issue on these fixes.

| Check | State | Fresh evidence and scope |
| --- | --- | --- |
| Offline package and Java regression | PASS | Temurin 27. Final package and 34 Server tests including 22 Registry, 10 Registration and two Provider HTTP tests. The first repackaging attempt failed on a JAR held by the local server. Stopping that process and rebuilding resolved it. See `r14fix-pkg2.log` and `r14fix-tests.log`. |
| Persistence and cancellation | PASS | 95 persistence tests and separate production-duration timeout test (124.8 seconds). See `r14check-tests.log` and `r14check-extended.log`. The final comparison guard changes did not change the exercised worker, legacy timeout or codec paths. Borrowed model use at the three new call sites was also reviewed statically. |
| Four packaged origin runs and Manufacturing restore | PASS | Native and technical runs for replacement and coexistence all exited 0. Exact replacement replay returned the same decision. Manufacturing export and restore verified five originals, nine pending rows, three pages, correction and coexistence. See `r14fix-native-*.log`, `r14fix-technical-*.log` and `r14fix-industrial.log`. |
| Authenticated HTTPS | PASS | On a fresh disposable sibling the OpenAPI race returned 200 REJECTED and 409 TERMINAL_REGISTRATION. Blank reason 400, foreign declaration 404, machine queue 403 and owner receipt checks passed. MCP and A2A rejection, reason retrieval, confirmation denial, corrected comparison, publication and duplicate suppression passed. See `r14fix-race.log`, `r14fix-technical mcp 1.log`, `r14fix-technical a2a 2.log` and matching duplicate logs. |
| Studio | PASS | Analyzer clean, 54 Flutter tests passed, two historical skips. Unchanged Studio binaries. Fresh authenticated Web queue, corrected proposal and Windows queue against the corrected backend. Earlier UI write screenshots remain historical. Fresh writes used HTTPS and packaged tests. |
| Read limits | PASS | Nine rows, sizes 1–64 sampled. Both 20-item sections traversed in three pages each. Largest sample 27,558 bytes. Five concurrent requests yielded two 200 and three 429, and the next read succeeded. See `r14fix-bounds.log`. |
| Loaded scale run | FAIL | During concurrent qualification, a page after the first eight rows returned 504 PROVIDER_READ_TIMEOUT. The 2-second deadline was preserved. See `r14fix-scale.log`. |
| Fresh scale run and changes | PASS | On a separate fixture 40 OpenAPI inputs padded to 64,000 bytes plus nine existing entries returned 49 unique rows in seven pages (62–843 ms). Removed capability, input and output asserted. Separate correction and changed-association probes traversed 49 then 50 rows and observed added, modified, reassociated and unchanged elements. See `r14fix-scale-repeat.log`, `r14fix-extra.log` and `r14fix-association.log`. The successful repeat does not establish a latency guarantee under concurrent work. |
| Independent critical review | PASS | Separate static review of corrected production paths and demo-only client and policy changes. Runtime verification recorded separately above. |
| Maintainer visual and functional acceptance | PASS | [Final decision on 20 December](#final-maintainer-acceptance) following the deployed review. |

The local HTTPS probes in `.local-demo/r14-qual-ee4aab` and `.local-demo/r14-qual-42800f` use the corresponding disposable installation's own predecessor IDs. Both disposable listeners were stopped. Logs are local to the Windows temporary directory. The final Java SHA-256 values are Server `86A3D0E08F3F8452A02671A35E509388989AB8F17054A35208BFFA90CE731E0D`, Registry `BB8E1808CB93AFB95E79256FA8FD80F72E9679D2AB4ED9D96239F8CB9E2806A5` and Persistence `046B2ECE75A8834FDE9998ED6CB51B0C4EBB1915131F4703DC59391AFBADED43`.

## 19 December baseline evidence

This section records the earlier checkout and its original artifact hashes. Its verdicts apply only to that execution. Use the 20 December results above for the corrected paths.

**AFFECTED** · Registration service, owner status and intent, management HTTP, Registry, journal, TDB2, governed publication, authentication requests, Flutter Registry navigation and localization, API descriptions and packaged successor scenarios. **PREVIOUSLY UNQUALIFIED** · private review projections, rejection and correction, recovery authorization for comparisons, decision races, Studio approvals. **UNCERTAIN** · performance on sparse or much larger queues. **UNAFFECTED** · ontology distributions, adapter normalization algorithms and matching policy. No old pass is substituted for fresh execution. No new dependency, database index, semantic edition, manual override or R1.5 feature.

| Check | State | Observations |
| --- | --- | --- |
| Java packaging and affected Server regression | PASS | Offline package and 34 tests, 0 skipped or failed. RegistryTest 22, RegistrationTest 10 and ProviderHttpTest 2. See local logs `r14-finalpkg.log`, `r14reg4.log`. |
| Four origins | PASS | Native, OpenAPI, MCP and A2A pending review, first publication, published views and successor scenarios. Packaged native and technical runs separately verified coexistence and explicit replacement, including old confirmation denial. Four invocations exited 0. |
| Independent decisions | PASS | Wrong revision, wrong digest, provider confirmation, self-rejection, read-only proposal with both decision flags false, denied mutation, blank reason, repeat rejection, conflicting confirmation and unchanged Native resubmission. Interrupted Native confirmation with a rejected comparison could not publish after removal of only the comparison grant. Restoring it allowed one publication and an idempotent restart. |
| Manufacturing and semantic integrity | PASS | Four origins, eight contract members, two field-owner denials, Discovery before and after OpenAPI replacement, atomic stale, self and unauthorized denials. Original eligible offering count remained one after replacement. Export and restore verified the dataset with 14 compressed evidence records, five original text comparisons (112,041–228,174 characters), rejection and reason, nine distinct pending rows on three pages, coexistence and corrected replacement. See `r14-final.log`. |
| HTTPS decisions on the disposable sibling | PASS | OpenAPI provider intent replay 200, foreign declaration and receipt 404, machine queue 403, blank reason 400. Concurrent confirm and reject for identical pins returned one 200 PUBLISHED and one 409 TERMINAL_REGISTRATION. Owner read the publication ID. For MCP and A2A the owner read the rejection and reason, foreign owner got 404, confirmation after rejection got 409. Corrected submissions showed modified and unchanged rows, then published. Repetition of the rejected input with a fresh key returned REJECTED_DUPLICATE for both, including A2A after supplements. Local probes `race.py`, `technical.py`, `duplicate.py` in `.local-demo/r14-demo` used disposable data. |
| Studio and localization | PASS | Generated English localizations, analyzer clean, 54 Flutter tests passed. Two explicitly skipped historical capture tests predate the R1.3.C navigation. Web and Windows production builds succeeded. See `r14an3.log`, `r14fl3.log`, `r14web2.log`, `r14win4.log`. |
| Authenticated workflows | PASS | Real Studio, HTTPS, permission checks, session validation and persisted decisions. Web reviewer rejected, confirmed coexistence and replaced an exact publication. Windows reviewer confirmed coexistence. Administrator observer views used fixture authentication. Windows used local test entry points. Reviewer sign-ins used synthetic identity providers. Earlier observer captures predate the final comparison authorization hardening. The reviewer evidence uses the final package. |
| Resource limits | PASS | With the nine pending rows, size requests 1, 4, 8, 16 and 64 returned the expected page lengths. IPv4 loopback HTTPS measured 61–199 ms for lists and 40–78 ms for sections. Proposal and changes returned 20 items each over three pages, largest body 27,558 bytes. Five parallel reads produced two 200 and three 429 responses. A subsequent read succeeded. Local probe `.local-demo/r14-final/bounds.py`. These samples are not percentile guarantees. |
| Independent critical review | PASS | A separate reviewer inspected the production diff and follow-up corrections, including authorization on historical evidence and recovery, same-source checks, status concealment and terminal decision handling. No outstanding critical issue was reported on the corrected paths. The review was static. Follow-up runtime evidence above was collected separately. |
| Persistence and deadline regression | PASS | 95 tests, including store, cancellation, provider budget, codec, term compatibility and transaction failures. The separate extended Registry test held the writer across the production timeout and verified protected model lifetime and reuse. Test duration 123.5 s. See `r14persist.log` and `r14extended.log`. |
| Larger inputs and differential cases | PASS | On the disposable sibling, 40 OpenAPI documents padded with JSON whitespace to 64,000 bytes were qualified and assigned coexistence intent. Five pages of eight matched all 40 unique IDs in 479, 367, 338, 252 and 156 ms. Removing an operation produced REMOVED capability, input and output rows. Rejecting that proposal and restoring the operation in a correction produced ADDED rows of all three kinds with the prior reason. A separate change to a parameter's provider metadata produced ASSOCIATION alongside MODIFIED and UNCHANGED. A correction reference to a different provider's MCP rejection returned 404. The final traversal found 41 of 41 across six pages. Local probes `scale.py`, `extra.py`, `association.py`. The padding tests admission size separately from semantic complexity. |
| External enterprise issuer | NOT_RUN | The available Manufacturing installation uses a fixture issuer. No organization's external credentials or tenant were used. |
| Maintainer visual and functional acceptance | NOT_RUN | Pending at this earlier run. See [final acceptance](#final-maintainer-acceptance). |
| Public release and R1.5 implementation | NOT_APPLICABLE | Outside this authorization. |

## Reproduction and limits for the original run

The commands below describe the Windows checkout with Temurin 27, offline Maven and Flutter. Logs named above are in the workstation's temporary directory. They are local diagnostics and are not release assets. The packaged harness uses [the Manufacturing fixture](../../tests/packaging/D40IndustrialFixture.java), [the four-origin consumer](../../tests/packaging/PackagedFourOriginCheck.java) and [the driver](../../tests/packaging/verify-four-origin-canonical.py). Use a fresh, empty destination for each generated installation. Do not point the fixture at a running demo.

```powershell
mvn -o -pl libraries/karabakom-server -am package -DskipTests
mvn -o -pl libraries/karabakom-server -am test "-Dtest=RegistryTest,ProviderHttpTest,*RegistryJournal*Test,*Registration*Test" "-Dsurefire.failIfNoSpecifiedTests=false"
mvn -o -B -pl libraries/karabakom-persistence -am test "-Dtest=PersistenceExecutionTest,ProviderReadBudgetTest,QualificationEvidenceCodecTest,StoreTest,Tdb2TermCompatibilityTest,TransactionFailureTest" "-Dsurefire.failIfNoSpecifiedTests=false"
mvn -o -B -Pextended-timeout -pl libraries/karabakom-server -am "-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes" "-Dsurefire.failIfNoSpecifiedTests=false" test
Push-Location frontend
flutter gen-l10n
flutter analyze --no-pub
flutter test --no-pub --reporter expanded
flutter build web --no-pub --base-href /studio/ --no-web-resources-cdn
flutter build windows --no-pub
Pop-Location
```

Run `python tests/packaging/verify-four-origin-canonical.py` in separate processes with these settings.

- For the integrated scenario, set `D40_INDUSTRIAL_CHECK=1`, `R14_APPROVALS_DEMO=1` and `D40_INDUSTRIAL_DIR` to a new disposable path. Inspect the R14_RESTORED and D40_EVIDENCE_RESTORE assertions. The restored copy is used for destructive decisions.
- For each of `D40_SUPERSESSION_ONLY=native` and `D40_SUPERSESSION_ONLY=technical`, set `AR72_BATCH=R13B` and run once with `D40_SUPERSESSION_CHECK=1` and once with `D40_SUPERSESSION_CHECK=0` plus `D40_CONCURRENT_CHECK=1`. Here concurrent means simultaneously eligible publications. The HTTP race separately exercised simultaneous decisions.

| Local artifact | SHA-256 |
| --- | --- |
| Server JAR | `4C6941C53D2A3C4C880D206BEC8415698D76F8EF3CA16E2FF24277AAA19FE469` |
| Registry JAR | `B4E6001E37489296151F3AAF5AB6BEB6E6EFA2F0BD00F16021B74BEACA647CCD` |
| Persistence JAR | `72F7F398C752636C4423FFA0C1D07B04AFFBF4F46CC6E645D003E16426D345FE` |
| Web main.dart.js | `F68E6212BAEDA6BBD9A243B270DEA18E61EBB38A363729562DA8B0CB72533B36` |
| Normal Windows data/app.so | `34F795626DB623484FC0689148637BC0DBF26819F8D20E0F23C6DC8E297BF16A` |

An initial packaged fixture compile failed on a stale integer work counter. The corrected long counter passed the rerun. Disposable HTTP setup initially used an invalid idempotency key and an unwrapped MCP catalog. The desktop test issuer initially expected the Web client ID. The successful probes used the prescribed key alphabet, MCP discovery envelope and separate desktop client. No production authorization rule was relaxed.

Bounded reads reuse the existing admission limit, deadline, serialization budget and worker-owned transaction. Queue selection retains a bounded ordered page but can examine more rows than it returns. A comparison can reconstruct both qualifications before slicing the requested section. A stale snapshot or exhausted budget must lead to a refresh or explicit error. There is no throughput guarantee for arbitrary histories, sparse grants or simultaneous writers. This is impact-based evidence. It does not cover an entire clean reactor, every cross-product of origin and failure, a long-running heap soak, or real enterprise identity infrastructure.
