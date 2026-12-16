# R1.3.B — Registry and Providers backend qualification

**Later D33 correction:** The accepted R1.3.B result remains scoped to its recorded checkout and fixtures. The subsequent governed 17-provider R1.3.C fixture exposed a packaged HTTPS deadline failure and, after a focused administrator-session validation correction, the unchanged 10,000-work limit. The approved D33 bounded search projection in the current R1.3.C working tree subsequently returned successful 16+1 packaged pages. An R1.3.C reactor run also exposed stale test expectations for single Banking and Manufacturing roots after the approved modular ontology attribution; the test now asserts the verified imported roots without changing their production semantics. The original failures and corrected targeted measurements are recorded in [R1.3.C qualification](r1-3-c-registry-providers-studio-qualification.md#d33-continuation-2026-12-16).

**Disposition: Accepted within the approved R1.3.B scope and documented D28–D30 exceptions; see the final D27–D30 addendum below.** The maintainer formally accepted R1.3.A and D01–D25 on
2026-12-15 and authorized the backend increment from clean `main` at
`f23f9c3bd818831b1f78d2e19fcb1bc9eb72ffdd`. D26 authorizes indexed committed
effect references and bounded compatibility backfill in the existing journal.
[Accepted assessment](r1-3-a-registry-providers-backend-assessment.md)

## Architecture and publication evidence

The bounded membership reader queries existing TDB2 facts and the active graph
links. It supports a scan of stable offering types or exact stable offering
selectors, then joins to active exact revisions. Source and revision grants
require a separate authorized expansion. The reader does not interpret revision
lineage or grant visibility. Legacy membership can retain both revisions after
supersession. The retained Native fixture confirms both revisions before
withdrawal and only the later governed publication after explicit withdrawal
and reactivation. The projection suppresses a predecessor when the same stable
offering has an authorized current successor with a verified committed effect.
A predecessor-only reader keeps its authorized view. The whole-pin rule still
excludes an instance pinned to a hidden successor or superseded predecessor.
Historical references do not enter the active result.
[Registry contract](../semantic-registry.md)

For a known receipt the journal reader starts from its immutable published
decision and follows the exact forward journal links. This recovers explicit
withdrawals without decoding later failed events. An equivalent legacy
publication with no membership change contributes no new publication effect,
but it can carry a later explicit withdrawal. The caller must still check the
exact before and after memberships and authorize the receipt and affected
resources. The helper does not attribute a generic removal or a successor
revision to a withdrawal.

The projection groups authorized contributions by exact case sensitive configured
provider ID and uses that ID as the display name. Verified Native, OpenAPI, MCP
and A2A evidence supplies the origins. Material scoped publication and withdrawal
effects supply `lastUpdated`. Equivalent submissions without an active graph
change add no effect. Membership follows immutable snapshot order. History
presentation follows event time with immutable event ID as the tie breaker.
The packaged shared-provider fixture shows all four origins in one row and only
MCP in the reader's narrower source jurisdiction.

## Verified installation context

Setup reports installed sectors from verified composition roots, loaded
document identity and edition, and the Banking alignment. The test exercises a
Native only installation, FIBO with IRO for Insurance, and the combined Banking,
Insurance and Manufacturing composition. Shared FIBO in the Insurance fixture
does not install Banking. The original verified lock and Native baseline are
preserved. Domain attribution uses visible exact confirmed references and their
verified ontology and edition. Unverified or ambiguous witnesses contribute no
sector. The residual qualification below records the additional packaged
attribution and edition checks.

## Runtime observation

The existing runtime owner snapshots candidates from the process-local table.
The Registry caller must supply the exact authorized pins, publication facts and
eligibility from one read. Runtime reuses its exact pin verifier and takes one
final clock and generation observation. It ignores a candidate with a hidden,
ineligible, removed or replaced pin. Renewal of the same generation updates the
observed deadline. Eligible instances aggregate in the approved order
`ACTIVE`, `EXPIRING`, `EXPIRED`, `UNKNOWN`. Expiry is confirmed only while an
elapsed generation is retained. The observation exposes no generation secret
or endpoint. An active lease supplies no endpoint health evidence.
[Runtime contract](../runtime-registry.md)

The fixtures cover clock boundaries, retained expiry, reclamation, renewal
between sampling and recheck, removal, replacement, and an instance hidden
by one unauthorized pin. The packaged listener exercised an eligible live
lease, the Instances section, and a passive refresh from unknown to active.
The refresh reuses saved exact revision anchors and checks the corresponding
authorized runtime pin set and publication effects.

## HTTPS contracts and authorization

The shared HTTPS listener exposes provider search, page lease refresh,
summary detail, and five paginated detail sections. Native receipt and
technical source jurisdiction precede effect projection. The service rechecks
contributing grants and eligible runtime evidence in a fresh store transaction.
Unknown and out-of-scope detail selectors share the same 404. Cursors use a
five minute lifetime and bind the normalized request and caller. The two
minute refresh cache holds exact page anchors as bounded serialized records.
Private Mapping Review records do not supply fields to these projections.
[Approved contracts](r1-3-a-registry-providers-backend-assessment.md#9-proposed-bounded-rest-contract)

The HTTP session dispatch selects passive mode for the exact lease-status POST.
This reuses administrator TLS, Web cookie Host and Origin checks, CSRF, desktop
bearer validation and live session generation. An authenticated poll does not touch
the idle timer. The controlled clock uses the production administrator timeout
and covers half minute polls to expiry, plus cookie Host, Origin and CSRF checks.
The packaged test also exercises initialized administrator cookie and desktop
bearer access through the Providers routes, including browser CSRF enforcement
and immediate disabling of a signed human user.
The packaged idle-expiry run sent a successful poll every 30 seconds from 30
through 870 seconds. It returned 401 at 905 seconds. It uses the real 15-minute
idle timeout and the packaged listener, with the original page anchor throughout.

## Measured workload and D26

The internal reads share a monotonic two second allowance and stop at 10,000
examined records or expanded facts. The storage probe uses production writer
operations for the original publication, equivalent publication, and withdrawal.
It seeds synthetic same-digest approvals and failed decisions using the TDB2
journal's stored shapes to control the amount of private evidence. It also adds
10,000 later failure events using the actual journal writer. Starting with the
known receipt, the journal reader recovered the explicit withdrawal in three
charged work units despite that later backlog.

The closest reverse lookup starts with the exact graph delta and the legacy
`effectDigest` property. It can skip distinct private effects. Committed event
state and resulting snapshot are inside decision JSON, and the membership index
has no link from a legacy offering revision or graph to the committing receipt.
The focused probe measures both the first verified matching commit and the
case where a retained snapshot has the same graph delta without an attributable
Registry decision. Exhaustive digest selection in the latter case requires
10,002 candidate rows and exhausts the 10,000 budget even before subsequent
authorization and projection. The before-D26 run found a valid commit at row
8,777. The final focused run of the same probe found it at row 4,611.
Candidate order is a TDB2 detail. The fixture verifies the match separately
from the unattributed case. On that run, the legacy unattributed probe took about
100 ms to enumerate beyond the work cap, and the known-receipt lookup took about
1.76 ms.
This is an indexed access measurement, not a fully restored sparse legacy
installation or a bound on all possible query plans.

The indexed graph lookup returned the two attributable effects in **three work
units** after D26. An absent exact graph uses **one work unit** for the readiness
check before the indexed seek. The 10,000 work and two second Providers limits
are unchanged. D26 references the graph, exact revisions, immutable decision,
and applicable technical source in the private journal. It preserves multiple
effects for one graph and emits nothing for generic membership changes or
reference-only changes. Current-format writes and rollback use the existing
writer. Backfill verifies the retained approval or confirmation, publication
digest, direction of the active delta, and attributable withdrawal workflow.
Batch progress and references commit together. The bounded sweep can be
interrupted, restarted and repeated without duplicate effects.
The packaged archive fixture removed the new private predicates from a portable
export, verified a restore into a fresh store, and then used the running
application's bounded startup sweep before all four Provider origins became
available through HTTPS. The fixture retains the actual immutable four-origin
decisions and graph memberships. Historical Native-format legacy publications
are checked separately in the extended Registry fixture.
[Persistence contract](../enterprise-persistence.md#registry-effect-references)

The packaged fixture verifies the 8 KiB request limit, caller-bound continuation
and refresh, and sparse grants. Two simultaneous incomplete request bodies
occupied the Registry permits. The third request received 429. The deadline
closed both stalled connections and a subsequent search succeeded. The response
writer test accepts exactly 256 KiB of serialized UTF-8 and rejects overflow.
In a packaged restored workload with 10,001 synthetic effect edges attached to
an A2A decision, the broad administrator read returned 413 without rows or a
cursor, and the MCP-only reader still got its page. The synthetic workload
verifies indexed iteration and fail-closed access under fan-out. A large corpus
of real published offerings and deep retained history can still hit the limit.
The reader shares a bounded ancestry walk to order candidate effects. An exact
successor lookup can require a further bounded walk when several historical
effects reference that successor.

## Evidence and review

| Scope | Disposition | Evidence |
| --- | --- | --- |
| Known receipt publication and withdrawal, retained events, legacy digest access and work limit | **PASS** for the measured access patterns | `StoreTest#providerJournalReadUsesCommittedEffectsUnderPrivateBacklog` exercises the embedded TDB2 store and checks the head after the probe. |
| D26 precise revision and graph references, attributable effect, replay, no-op, interruption, repeated sweep, evidence consistency and transaction rollback | **PASS** | `StoreTest#providerJournalReadUsesCommittedEffectsUnderPrivateBacklog`, `#journalBackfillRejectsAmbiguousAndMissingEffectsWithoutAdvancing` and `#registryRollbackPreservesApprovalAndHead`. |
| Stable and exact active offering membership, retained revisions, withdrawal and subsequent legacy publication, whole runtime pin set | **PASS** | Existing `RegistryTest#fourthProviderAndOfferingWithdrawalPreserveExactHistory` fixture extended with exact membership and runtime observations. |
| Exact managed resource revocation during projection | **PASS** | The same Registry fixture blocks the initial authorization, commits revocation, then verifies that fresh authority prevents release. |
| Generated owner precedence and unrelated assignment denial | **PASS** | `RegistryTest#generatedOwnerUsesExactAndMostSpecificSourceAssignments` checks exact assignment and longest source prefix. |
| Process-local timing and generation evidence | **PASS** | `MemoryRuntimeStoreTest#providerObservationUsesCurrentGenerationAndRetainedExpiry`. |
| Verified sector context | **PASS** | `InstalledSectorsTest` uses installed ontology distributions and a verified lock. |
| Packaged combined-sector context and Domain filter validation | **PASS** | `R13B_SECTORS=1` returns verified Insurance and Manufacturing, permits installed-sector and `UNCLASSIFIED` filters, and rejects Banking despite shared FIBO. The fixture starts with an empty provider inventory. |
| Passive Local Administrator verification | **PASS** at the session boundary | `AdministrativeHttpTest#idleAndAbsoluteExpiryRejectSessions` and `#webCookieRequiresOriginAndCsrfAndRestartDropsSession`. |
| Packaged Providers HTTPS, signed sparse scope, distinct and shared provider IDs, administrator ALL and active refresh | **PASS** for exercised scenarios | `AR72_BATCH=R13B` and `R13B_MULTI=1` modes of `tests/packaging/verify-four-origin-canonical.py`. |
| Packaged idle expiration with passive refresh | **PASS** | `R13B_REAL_IDLE=1`, 29 passive polls with the normal idle and absolute session configuration, followed by 401. |
| Retained archive and automatic startup compatibility | **PASS** | `R13B_RETAINED=1` exports, strips only D26 predicates, restores and verifies the archive, and exercises the packaged Providers routes after bounded backfill. |
| Packaged complete withdrawal, historical detail and page conflict | **PASS** | `R13B_WITHDRAW=1` withdraws a complete OpenAPI publication after restoring the retained store. The previous token returns 409. Current detail returns 404, and the withdrawn view exposes History with the committed withdrawal. |
| Shared admission, deadline cleanup, refresh idle expiry and restart, Registry-only profile | **PASS** | `R13B_LIMITS=1` on the packaged listener. |
| Restricted bootstrap isolation | **PASS** | `R13B_LIMITS=1` verifies that the active bootstrap listener rejects all four Providers route forms. |
| Listener rate limit and 256-anchor eviction | **PASS** | `R13B_EVICTION=1` crosses the listener's real rate windows. The renewed anchor becomes unavailable before its TTL elapses after issuing 256 newer anchors. The newest token still refreshes. |
| Execution bounds for high fan-out and sparse authorization | **PASS** for the indexed workload | `R13B_FANOUT=1` samples 10,001 synthetic indexed edges on top of the restored four-origin installation. |
| Serialized response size | **PASS** at the transport writer | `ProviderHttpTest#responseLimitChargesSerializedUtf8`. See the separate packaged workload result below. |
| New ontology, reasoning or SHACL campaign | **NOT_APPLICABLE** | The change contains no ontology, shape, reasoner or matching rule changes. |

Ten selected tests passed on 2026-12-15 on Temurin 27 using Maven 3.9.11 and
the local reactor (`mvn -o -pl libraries/karabakom-server -am test` with
`-Dtest` restricted to the entries above and `surefire.failIfNoSpecifiedTests=false`).
Results are in the Persistence, Registry and Server modules' `target/surefire-reports`.
Documentation checks resolved 125 local links and 52 OpenAPI references for
the affected specifications, including all four Providers routes. The initial
branch, HEAD, staged inventory and logical index were preserved during implementation.

Earlier AR.7.2 lifecycle and AR.8 architecture evidence informed fixture
selection. Unchanged ontology contracts and the lifecycle's authority and
exact revision identity are **UNAFFECTED** and their accepted evidence is
**REUSED**. New membership and withdrawal projection behavior is **AFFECTED**.
Compatibility read performance was **UNCERTAIN** and now has indexed and
packaged fixture results. R1.10.B evidence for account and role primitives is
**UNAFFECTED** and **REUSED**. Authorization across the new reads and live
revocation is **AFFECTED**. Passive lease responses, cursor and refresh scopes
were **PREVIOUSLY UNQUALIFIED**. Prior Registry and Runtime lifecycle checks
cover their existing entry points. The Providers routes have fresh evidence.
Prior milestone dispositions and residual limitations remain in their accepted
records.
[AR.7.2](ar-7-2-full-qualification.md) · [AR.8](ar-8-integrated-architecture-qualification.md)
· [R1.10.B](r1-10-b-3-users-roles-integrated-qualification.md)

Independent review identified the legacy no-op
withdrawal case, the exact selector boundary and unbounded generated owner
scans. The reader now follows withdrawal links after a no-op, documents stable
selectors, and uses budgeted exact prefix ownership lookups for generated pins.
The reviewer rechecked the corrections and found no remaining material defect
in these internal components.
Further review found and prompted corrections for generated-resource proof,
semantic reference ambiguity, unversioned resources in History, anchor pin
coverage, the fresh authority transaction, and unrelated source traversal
during refresh. Final route review found and prompted an additional live
authority check before early refresh token errors. The reviewer rechecked those
corrections and found no remaining material implementation blocker. Review also
verified that an exact successor can suppress an active predecessor only for
the caller who can inspect the successor's attributable publication. Fixture setup failures
before the passing runs involved an unconfigured interactive reviewer, inherited
Windows ACLs, and reused intake keys in the shared-provider fixture.

## Residual Level 2 qualification

The residual run started from clean `main` at
`33c6cdf479c220e18d8e14c9e82b6b8e5907ff22` on Windows with Temurin
27.0.1.0.2. The targeted package command was
`mvn -o -B -pl libraries/karabakom-registry -am -DskipTests package`.
The HTTPS harness used the packaged reactor JARs and
`python -X utf8 -B tests/packaging/verify-four-origin-canonical.py`.
Each retained installation was copied before opening its store or changing
listener settings.

### Positive sector attribution

**PASS** for Insurance and Manufacturing on the retained AR.7.2 sector
installations. Set `R13B_RETAINED_SECTOR` to the corresponding
`insurance-published` or `manufacturing-published` directory under
`tests/packaging/target/ar72-sector-stores-v18`. The current publication
heads are `29e2edf6-b225-47e6-9c97-422315a3f63b` and
`5d1d1969-be80-4091-8372-7ef6b338b635`, respectively. The HTTPS detail
identifies IRO `InsuranceUndertaking` in
`urn:karabakom:graph:ontology:insurance` on the exact undertaking offering
and SAREF4INMA `ProductionEquipment` in
`urn:karabakom:graph:ontology:saref4inma` on the exact machine offering.
Their original independently confirmed publication evidence is recorded in
the [AR.7.2 sector log](evidence/ar-7-2/ar72-final-sector-contracts.log).

Both positive publications initially returned empty domains while their
qualification and compiled RDF retained the exact confirmed targets. Their
provider-authored citations and compiler-generated references cited the same
terms. Providers counted both references as competing evidence. The correction
restricts Native projection to compiler-generated references owned by the
published witness, excludes submitted reference IDs, and scopes qualification
targets to visible bindings of the exact offering. Ambiguous remaining
associations still contribute no domain. Installed Native targets use the
live standard catalog grant for their confirmed composition. The retained
extra qualification scope describes enterprise namespaces. The correction
is confined to the Providers read and preserves qualification, independent
confirmation and the ontology artifacts.

A fresh Banking, Insurance and Manufacturing fixture returned
`UNRESOLVED_SEMANTIC_TARGET` on the `claimStatusBinding1` and
`batchBinding1` input `textValue` selectors before confirmation.
The same sector oracles pass in their original single-sector
installations. The larger combination did not establish sufficiently
distinguishing input meaning with those packet and catalog fixtures.
This occurred before the Providers read and did not demonstrate a matcher
defect. The unavailable original failure logs cannot establish that all
earlier Triage attempts had the same cause.

**PASS** for the Banking and Insurance composition with shared FIBO
(`R13B_COMBINED=1`). The original Insurance fixture oracles identified
the four exact qualified offerings. The fixture's independent signer
confirmed the publication at snapshot `943ee094-ae6f-4c92-a76f-a8da4aac13a7`.
HTTPS returned the Insurance provider with the exact `INSURANCE` domain,
and `BANKING` and `UNCLASSIFIED` returned no rows for the administrator.
A signed reviewer with the catalog grant also saw the Insurance domain.
A signed reader with the receipt and enterprise namespace grants but
without standard catalog access still saw Insurance as `UNCLASSIFIED`.
Its Insurance filter returned no rows and Semantic Mapping exposed none
of the installed references. The originally attempted composition of all
three sectors has no positive publication result.

**NOT_RUN** for a positive Banking Providers row. The retained Banking
fixtures use a qualified scenario vocabulary or shared FIBO evidence. Neither
proves that an exact, confirmed, Banking-exclusive term belongs to the BIAN
edition. The installed BIAN entry document imports term-bearing modules, and
the BIAN vocabulary graph has multiple ontology declarations. The inspected
modules do not supply a unique asserted `rdfs:isDefinedBy` for the
qualification to use as an authoritative source. Providers currently enumerates
the selected BIAN root as its Banking witness. A supported Banking witness and
qualification through the existing authority requirements remain open. No
domain is inferred from shared FIBO.

### Historical edition isolation

**PASS** for the exercised additive Native edition transfer and subsequent
withdrawal of the retained Insurance publication. The retained fixture run
with `R13B_EDITION=1` uses the AR.7.2 transition inventory, cold export
and verified transfer. The verified composition changed from
`7a7c2e6297dd26f99600afcaaccee7a68af5fbf93657cc852d45228d1d86d3fa` to
`2f0ee5a48ab7300f34b51a210c66e2edf3e200f789add9f525f63343c2e315fb`.
The source archive SHA-256 was
`eb78b502ab8767329144ac6bcaabb3996741d0a9a1f16d10caf0832e53d478ff`.
The transfer comparison checked isomorphism of all original graphs after
accounting for the documented index changes and identical active and
reference memberships. The Providers witness DTO and publication event
`c270ca60-bf99-45a3-826f-e7a042d374ed` match exactly before and after the
transition. The current row then has no domain classification in the new
composition. The production withdrawal makes current detail return 404,
keeps the original and new withdrawal events in History, and returns a
withdrawn row with no domains. Current Semantic Mapping stays unavailable
in the withdrawn view.

The existing exact supersession and predecessor-only authority results are
**REUSED** for their qualified membership scope. An independently published
successor in a different sector edition remains **NOT_RUN**.

### Original format-2 OpenAPI archive

**NOT_RUN.** The original Step 24.6 format-2 OpenAPI installation containing
an attributable governed Banking publication and withdrawal could not be
recovered. The [Step 24.6 record](governed-import-publication-acceptance-continuation.md)
records a format-1 binary rejecting the just-withdrawn copy as unsupported.
The historical driver used a disposable `karabakom-import-parity-*`
installation and none of those directories survives in the local temporary
directory.

The search covered the AR.5/AR.7.2/AR.8 compatibility records, the Step 18.3
and Step 24.6/24.8.11 records, the local retained compatibility directory,
the historical worktrees, the packaging target and temporary directory
N-Quads inventories, the tracked analysis archive and tracked archival
candidates across local Git refs. All 326 files in the manifest at
`C:/Users/fazzini/karabakom-compatibility/ar5-from-ar4-3241a70` still
match (manifest SHA-256
`e30b34aedcc60caa9ede95c157e8eb87ce4e5fcb3d75e0ab45df19847a100695`).
The five final archives and three provisional variants are format 1
with no attributable OpenAPI publication in their private records. The
Banking archive's public interface description contains an OpenAPI label.
The other portable archive candidates with recorded storage format are
also format 1. The analysis ZIP contains Markdown reports.

**REUSED** for their original scope are the five-profile retained format-1
compatibility results, the D26 predicate-stripped four-origin backfill,
and the packaged OpenAPI current and withdrawn HTTPS checks on the restored
R1.3.B fixture. None establishes D26 backfill, attribution or HTTPS
behavior on the original format-2 OpenAPI artifact. D28 below records the
maintainer's acceptance of that missing historical compatibility boundary.

### Packaged response-size workload

The packaged test uses `AR72_BATCH=R13B` with `R13B_RESPONSE_SIZE=1`.
Two independently confirmed Native receipts supply eight real offerings
and exact binding revisions. Runtime replicas register through HTTPS with
the supported pin sets. The page size, work, deadline and response byte
limits use the production defaults.

**PASS** for bounded detail and for the earlier work guard on this workload.
The installed endpoint returned 32 complete rows in 100,840 UTF-8 bytes.
With 65 leased replicas, of which 33 pinned all eight offerings, the
estimated 64-row sum was 280,512 bytes before the response envelope. Both
the single-row request and three 64-row requests returned HTTP 413 with
`PROVIDER_READ_LIMIT`, without rows or a continuation cursor. A one-row
transport response for this pin set fits under 256 KiB. Providers evaluates
the entire authorized runtime view before pagination, so the 10,000-work
allowance rejected this request before byte serialization. The subsequent
authorized Capabilities request returned the same eight rows. The
publication receipts for this run were
`c16506e7-157c-4f9c-85e2-5bc0d96fc405` and
`0dbca5bb-836b-47d1-a248-6e4931bd2054`. The current generic Native
provider in this fixture has an empty domain array.

**NOT_RUN** for a near-ceiling successful body or an HTTPS rejection
attributed to the serialization guard itself. The 256 KiB byte guard
continues to have the original component evidence. The packaged work
guard observation applies to this workload.

### Reused evidence and independent review

The D26 journal lookup and backfill probes, four-origin lifecycle evidence,
real administrator idle expiration, lease refresh, earlier pagination and
authorization, and the transport writer's exact 256 KiB check are
**REUSED** for the unchanged paths and stated fixture scope. The Native
semantic association projection is **AFFECTED** and received fresh packaged
evidence. The earlier sector inventories establish installed context only.
The changed assertions use the original verified locks, publication
records and qualified semantic references as inputs. A complete reactor,
Flutter, deployment and separate ontology or reasoning campaigns were
**NOT_APPLICABLE** to this targeted scope.

The independent reviewer checked original archive provenance and manifest
integrity, Native reference ownership and binding scope, the retained
sector witness results, live standard catalog authority and the original and
transferred edition observations. The review found no remaining material
static defect in the scoped correction. It identified a transcribed archive
hash error and a fixture assertion that could hide loss of the authorized
provider row. Both were corrected. The reviewer independently compared the
transferred witness DTO and publication event against the original.

### Pre-D27 limitations and disposition

At the original qualification baseline, the Level 2 disposition was **incomplete**. Positive Banking publication,
original format-2 OpenAPI recovery, a separately published successor sector
edition and a near-ceiling serialized HTTPS body remain unqualified. The
response workload reached the work guard before the byte guard. The original
OpenAPI archive is the specific historical
compatibility exception for the later D28 maintainer decision. The architecture and
REST contracts remain those approved for R1.3.B.

**Original implementation push.** Baseline `f23f9c3bd818831b1f78d2e19fcb1bc9eb72ffdd`.
Implementation commit `a97bce9eeed3d29ce14af1cf79a81b2584a1f1d6` was pushed to
`origin/main` on 2026-12-15. The remote branch resolved to that SHA immediately
after the push.

## D27–D30 maintainer decisions (2026-12-16)

The maintainer approved D27–D30 from clean `main` at
`49e6044d5293cf2f99e1cc3a3d1e308aaef41591`. D27 confines the remaining
implementation and Level 2 qualification to domain-agnostic modular ontology
attribution. Verified document identities, exact typed-term declarations before
graph merge, selected-root import closure and distribution ownership can identify
a uniquely sourced imported module. A shared dependency, conflicting source or
unavailable provenance contributes no sector. Exact confirmed associations,
edition identity, composition and catalog authorization remain required.

**D28 — accepted historical compatibility limitation.** The authentic original
format-2 OpenAPI archive is unavailable. Its recovery remains **NOT_RUN**, with
no historical PASS claim. Retained format-1 compatibility, D26 backfill on the
retained four-origin fixture, and current and withdrawn OpenAPI Providers HTTPS
behavior retain their separately qualified scopes. No replacement archive is
treated as original evidence.

**D29 — deferred to R3 final release qualification.** An independently
published successor in a different sector edition remains **NOT_RUN** here.
The qualified historical edition transfer, immutable exact references and
withdrawal history remain valid for their original inputs.

**D30 — accepted response-size limitation.** The exact 256 KiB serialized UTF-8
limit passed at the transport component boundary. The packaged HTTPS response
contained 32 complete rows and 100,840 bytes. The approved 10,000-work guard
rejected higher load before serialization with HTTP 413, no partial rows or
continuation cursor, and a subsequent authorized request succeeded. A
near-ceiling serialized HTTPS body was **NOT_RUN** independently. The approved
work, response-size, page-size and deadline limits remain unchanged.

### Final D27 targeted qualification and review

**PASS — modular source and negative provenance.** The focused
`SemanticOntologySourceTest` ran three tests on the final source: an exact
`BusinessScenario` declaration in the imported BIAN scenarios document, an
unavailable term, and conflicting exact declarations from two verified
document entries. The original asserted `rdfs:isDefinedBy` cases remain in
the same test class. The selected root reaches the scenarios module and
excludes shared FIBO from Banking witnesses. The 18 `InstallationTest` cases
and `ProviderHttpTest` passed. Command (Temurin 27, offline):
`mvn -o -B -pl libraries/karabakom-server -am '-Dtest=SemanticOntologySourceTest,InstallationTest,ProviderHttpTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`.
The final ambiguity test then ran as three passing tests with
`mvn -o -B -pl libraries/karabakom-registry -am '-Dtest=SemanticOntologySourceTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`.

**PASS — positive Banking through the packaged HTTPS listener.** Command:
`R13B_BANKING_MODULE=1 python -X utf8 -B tests/packaging/verify-four-origin-canonical.py`
with Temurin 27. The fixture selected verified Banking and Insurance sectors,
created the enterprise capability through the governed catalog, qualified a
Native packet with the exact BIAN `BusinessScenario` output in
`urn:bian:available-1:vocabulary`, and obtained separate human confirmation
and publication at snapshot `8d7a2e85-21c1-4896-b054-b7111711c200`.
The production Providers HTTPS projection returned the Banking provider with
`BANKING`; Semantic Mapping retained the exact term and edition. The Banking
filter returned the row, `UNCLASSIFIED` did not, and a reader without the
standard catalog grant saw the provider as unclassified and received no
Banking-filtered row. The original packet, exact qualification targets and
independent confirmation remain in the packaged run.

**PASS — affected sector regressions.** Copied retained AR.7.2
`insurance-published` and `manufacturing-published` installations still
returned `INSURANCE` and `MANUFACTURING` with their original exact offerings
and editions through HTTPS. A fresh combined Banking/Insurance fixture
published Insurance and returned only `INSURANCE`, never Banking through shared
FIBO; its Banking, Insurance and unclassified filters and signed catalog
reader boundary passed. These were run with `R13B_RETAINED_SECTOR` set to each
retained directory, and separately with `R13B_COMBINED=1`, using the same
packaged driver. The existing additive edition transfer, immutable references,
withdrawal history, format-1 compatibility, D26 backfill, current and withdrawn
OpenAPI behavior, and response-size observations are **REUSED** only for their
original unchanged inputs and scopes. No full reactor or unrelated campaign
was repeated.

The run logs under `tests/packaging/target/` have SHA-256 values:
Banking `b4f5db88d01027fd9e6f0c6cb4dcf0c89290ee77245325f515f2f31e5e1c648b`,
combined `ea7c49adb28de4e449f9ce9b2f1f928d8393ac7e779e8b021ef971981191dd10`,
Insurance `5f8b04074930321b82b6c6e093f57defacae305c1f9b4c390e8078007d00df2c`,
and Manufacturing `2d2caff390d331a03b59857a16570b01ba2de8b74a35585b1ec065ace33cd01b`.
The independent critical reviewer inspected source document provenance,
root-import and artifact ownership, shared dependency isolation, edition
identity, authorization and fixture assertions. The review found and prompted
correction of a missing named-individual term kind, an incomplete Banking
HTTPS fixture branch and an untested ambiguous-source case. Re-review found
no remaining material implementation defect. `git diff --check` passed.

**Final disposition.** R1.3.B is accepted within D27–D30 and the documented
exceptions. This is a targeted Level 2 result with explicit accepted
historical and response-size limits and an R3 successor-sector scenario;
it is not an unconditional Level 2 PASS.
