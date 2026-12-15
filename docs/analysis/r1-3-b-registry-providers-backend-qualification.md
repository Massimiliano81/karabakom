# R1.3.B — Registry and Providers backend qualification

**Disposition: Implemented. Level 2 results are scoped to the executed checks below.** The maintainer formally accepted R1.3.A and D01–D25 on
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
sector. Positive provider attribution on a packaged combined-sector installation
and historical edition contrast remain **NOT_RUN**.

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
| Serialized response size | **PASS** at the transport writer | `ProviderHttpTest#responseLimitChargesSerializedUtf8`. A packaged workload producing a 256 KiB response is **NOT_RUN**. |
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

## Remaining qualification boundaries

Positive provider sector attribution on a combined-sector packaged installation,
cross-edition presentation of historical associations, a physically retained
format-2 OpenAPI archive, and a packaged response-size workload remain
**NOT_RUN**. The report also distinguishes the synthetic fan-out probe from a
mass publication workload, and the Registry withdrawal fixtures from a packaged
complete withdrawal. The packaged idle result covers the unchanged normal
refresh path. The final package re-exercised the changed early error authorization
with the disabled reader's own expired anchor and another caller's token.
Combined-sector publication attempts reached Exception Triage before a publication
could be confirmed. They supply no evidence of a positive attribution through
Providers. The packaged combined-sector context and empty filter checks are
separately qualified.

**Commit and push.** Baseline `f23f9c3bd818831b1f78d2e19fcb1bc9eb72ffdd`.
Implementation commit `a97bce9eeed3d29ce14af1cf79a81b2584a1f1d6` was pushed to
`origin/main` on 2026-12-15. The remote branch resolved to that SHA immediately
after the push.
