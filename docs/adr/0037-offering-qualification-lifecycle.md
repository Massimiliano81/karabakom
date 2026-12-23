# ADR 0037 — Offering qualification and governed publication

**AR.10.1 · Target architecture approved by the maintainer · 23 December 2026**

The maintainer approved the [AR.10.1 design](https://github.com/Massimiliano81/karabakom/commit/e7f80f9e76e12f95869f88d80c1b4c9ea8683fd5) including D48.17–D48.28. All 29 D48 decisions are now approved for the target lifecycle. Implementation remains a separate step. [AR.10.0](../analysis/ar-10-0-baseline.md) supplies the baseline. This document changes no running behavior. The [registration API](../registration-api.md), [Registry schema](../registry-v1.yaml) and existing operational rules remain authoritative until their respective replacements are implemented and qualified.

## Decision register

### Approved requirements

| ID | Product rule |
| --- | --- |
| D48.1 | Assign or reuse a persistent provider identity after authenticated admission. |
| D48.2 | Qualify individual capabilities exposed by a provider independently. |
| D48.3 | Apply deterministic English-3 first. |
| D48.4 | Optional AI may address eligible unresolved elements only. |
| D48.5 | Require 100% complete semantic mapping. |
| D48.6 | Each indispensable AI association must individually meet a verified, calibrated confidence threshold of at least 95%. |
| D48.7 | All origins share deterministic semantic validation. |
| D48.8 | Triage supports governed synonyms, requested resubmission and manual semantic correction. |
| D48.9 | Keep manual overrides versioned, attributable and separate from the provider contract. |
| D48.10 | Detect conflicts on resubmission. Never silently replace an override. |
| D48.11 | Reassess associations affected by vocabulary and ontology changes. |
| D48.12 | Acceptance supports human review or policy-controlled automatic approval. |
| D48.13 | Preserve equivalent audit evidence for both approval modes. |
| D48.14 | Preserve previous publications while they remain valid and available. |
| D48.15 | Discovery remains deterministic and independent of inference. |
| D48.16 | Preserve canonical uniqueness across providers and catalogs. |
| D48.29 | No migration obligation for experimental pre-release data. Existing stores are never silently reset. |

Initial administration defaults are AI enrichment OFF, minimum confidence 0.95, automatic approvals OFF, manual mapping ON and independent approval of manual mapping ON. Enabling a feature grants no actor permission to use it.

### Approved architectural refinements

| ID | Recommendation |
| --- | --- |
| D48.17 | Use an offering revision as the indivisible unit of qualification and decision. |
| D48.18 | Keep one immutable receipt per submission with independently evolving child outcomes. |
| D48.19 | Reuse unchanged offerings after checking their complete dependency scope. |
| D48.20 | Distinguish human and automatic authority on the same approval record. Keep publication separate. |
| D48.21 | Apply flag changes prospectively. Never mass-approve existing queues. |
| D48.22 | Keep formal rejection distinct from requesting changes or resubmission. |
| D48.23 | Route semantic contradictions to Triage even when an override exists. |
| D48.24 | Govern enterprise synonyms through the existing catalog. Keep standard editions immutable. |
| D48.25 | Require complete associations for all applicable declared targets under the protocol's native rules. |
| D48.26 | Keep semantic publication and runtime availability independent. |
| D48.27 | Withhold automatic AI approval without qualified calibration evidence. |
| D48.28 | Reuse the modular monolith, matcher, journal, publisher and TDB2 store. No parallel lifecycle. |

## Baseline and ownership

The [Registry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) currently groups Native bindings by offering at line 400, derives acquired revisions from whole-document and target material at 467, accumulates one qualification state at 1152–1425 and requires a human at 2457. [RegistryJournal](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistryJournal.java) exposes qualification and confirmation by registration at 56 and 88. Changing only the Studio switch would leave the writer, reuse and eligibility paths inconsistent.

| Existing owner | Responsibility after transition |
| --- | --- |
| Integration | Normalize protocol contracts and expose stable selectors, binding membership and referenced evidence. |
| Engine | One English-3 pass over detached targets and the authorized edition. No authorization decisions, overrides or model calls. |
| Registry | Own identity reconciliation, grouping, semantic policy, candidate validation, conflict detection, approval eligibility and compilation. Keep one final validation path. |
| Persistence | Own immutable receipts, evidence, indexed current views, transactional decisions, published graph membership and recovery. No business-policy selection. |
| Security and Setup | Resolve principals, local scope, policy revisions and administrative configuration. Preserve revocation checks. |
| Server and Studio | Expose bounded projections and explicit commands. Never infer eligibility from labels, rounded confidence or missing evidence. |
| Runtime and Discovery | Enforce exact publication and binding eligibility, grants, expiry and lease validity. No inference during lookup. |

Keep [ADR 0032](0032-consolidated-semantic-platform-architecture.md) and both ADR 0033 boundaries for [bounded reads](0033-studio-bounded-read-architecture.md) and [human authorization](0033-persistent-human-authorization-foundation.md). Choose small extractions inside existing modules. A large class by itself does not justify another service or library.

## Identity and shared failure scope

1. Authenticate and resolve the configured owner, issuer and source before allocating a provider ID. Map authorized identity rotation explicitly. Never key identity by display name, mutable URL or instance. Preserve original bytes, provenance, provider submission key and digest. An exact authorized replay returns the same receipt. A conflicting reuse of the key fails.
2. Persist a stable offering ID under the provider and source. Native uses the owned stable offering resource. Acquired sources use the adapter's stable operation, tool or skill key in the assigned source namespace. If identity cannot be distinguished safely, keep affected candidates private. A rename without explicit continuity is a new offering. Never infer replacement from similarity or a version number.
3. Group all bindings of one offering revision together. Require consistent canonical meaning for shared Native bindings. Different providers or operations may realize the same canonical capability. Preserve one canonical concept and distinct offering identities. Keep the runtime instance ID separate.
4. Calculate an offering revision from a versioned deterministic encoding of local normalized technical and descriptive evidence, selectors, binding membership, relevant supplements and the transitive closure of shared definitions actually used. Sort unordered collections and preserve ordered contracts. Keep the parent document hash as provenance outside this local identity. Include referenced content, not just reference names.
5. Give each semantic assessment its own immutable ID and association digest binding the offering revision, resolved targets, editions, evidence origins, override versions, validator and matcher policy, and relevant grants and dependencies. Keep approval policy and approval evidence separate. Persist a receipt-to-revision link on reuse. A semantic reassessment can change qualification without changing the technical revision.

| Finding | Required scope |
| --- | --- |
| Unauthenticated submitter, invalid source entitlement, unreadable envelope or untrustworthy membership | Reject intake. Do not expose private details or allocate public identities. |
| One unresolved parameter or local incompatibility | Block the owning offering, including every binding of that offering. |
| Shared schema, definition or authority becomes invalid | Block all dependent offerings. Recheck live authority before any read or publication. |
| Cannot prove the dependency set complete | Fail closed for the uncertain scope. Recompute from the source before reusing a decision. |
| One provider instance expires | Remove its runtime eligibility. Other valid instances remain independently eligible. |

An independent offering can publish only when its required graph closure is complete. For inseparable dependencies use one atomic visibility transaction for that group after every member has independently qualified and been approved. Never publish a partial graph. Do not group unrelated offerings solely because they share a document.

## Qualification and resolution

```mermaid
flowchart TD
    A["Authorized receipt"] --> B["Resolve offering revision"]
    B --> C{"Valid exact reuse?"}
    C -->|Yes| D["Return current outcome"]
    C -->|No| E["Technical checks and English-3"]
    E --> F["Reconcile overrides"]
    F -->|Conflict or invalid| T["Private Triage"]
    F -->|Complete| V["Common validation"]
    F -->|Eligible gaps| G{"AI authorized and available?"}
    G -->|No| T
    G -->|Yes| H["B2 enrichment"]
    H -->|Incomplete or below threshold| T
    H -->|Qualified| V
    V -->|Invalid| T
    V -->|Valid| K["Acceptance"]
    K --> L{"Auto policy permits?"}
    L -->|No| M["Independent review"]
    L -->|Yes| N["Automatic decision"]
    M -->|Request changes| T
    M -->|Reject| R["Rejected"]
    M -->|Approve| P["Approval evidence"]
    N --> P
    P --> Q["Governed publication"]
```

Technical blockers bypass inference. Unresolvable structural or semantic contradictions stay private. A complete assessment inventory can still contain unmatched targets. Require one compatible and unambiguous canonical association for every applicable target, including declared optional fields. MCP requires inputSchema. Omitted optional MCP outputSchema and optional A2A structured skill contracts create no invented targets. Incompatible declared content remains blocking. Preserve SHACL, ownership, edition, uniqueness and graph validation for every path. Do not claim general contract satisfiability.

| Operator command | Effect and conflict behavior |
| --- | --- |
| Revise synonyms | Require namespace stewardship and expected catalog head. Preview ambiguity and impacted offerings, including previously unmatched targets and competing candidates. Reuse catalog resolve/revise. Never duplicate a standard concept to attach a synonym. |
| Request resubmission | Record reason, owner, offering, source revision and expected prior assessment. The provider can read its own remediation. A corrected contract creates a linked immutable attempt. Unchanged replay does not clear the issue. |
| Set, revise or retire override | Require scoped authority, reason and expected revision. Bind the typed selector, context, canonical identity, edition and author. Preserve the source. Editing creates a fresh assessment and invalidates pending inspection. |
| Reconcile override | Reuse only with unchanged context and valid authority. Agreement retains provenance. Changed meaning, type, conflicting evidence or ambiguous identity requires explicit resolution. Archive removed selectors. Never transfer an override by label or position alone. |

On successful repair rerun applicable checks. Never treat a manual decision as model evidence. Maintain reverse dependencies on positive matches, competing terms and unresolved lexical contexts. When a vocabulary update introduces a new candidate, checking only prior winners is insufficient. Revalidate affected partitions conservatively if no safe narrow index exists.

### AI boundary

Use existing unresolved-only B2 with the authorized Standard and Enterprise candidate pool. Never reconsider a positive English-3 association automatically. An empty pool, denial, unavailable service, malformed batch, timeout or abstention leaves a private diagnostic. Preserve useful partial evidence. An active job is qualifying, not a simultaneous actionable Triage item. Limit work by offering revision, qualification ID and dependency snapshot. Reject stale or duplicate completions transactionally. A change to an unrelated head may reuse results only after proving current equivalence. Retain conservative cancellation until that proof exists.

The current model-reported decimal in [AI Usage](../administrative-ai-providers-api.md) is evidence only. A score of 0.95 is not a measured 95% precision. Require an independently evaluated calibration applicable to the exact model, prompt, candidate strategy and supported population. Record the calibration version, raw score, calibrated value and threshold. Apply the threshold without rounding to each indispensable AI association. Missing or invalid calibration blocks AI-derived Acceptance under D48.6. A steward can resolve an issue independently with a valid manual association. No inferred confidence transfers to that action.

Reject new threshold settings below 0.95. Existing lower values must not silently qualify results. Keep assistance locked until K.7–K.10, including the benchmark, explicit production decision and separate data-sharing grants. [ADR 0035](0035-optional-ai-providers.md) remains in force. A connection test, private transport exception or Automatic Approvals setting cannot authorize model traffic.

## Decisions, publication and recovery

The following are effective views in the target design over immutable events. They do not rename stored states in this increment. One receipt may simultaneously report a currently published revision and a candidate in Triage.

| Effective state | Transition and invariant |
| --- | --- |
| QUALIFYING | Run or resume one current assessment. Exact replay coalesces work. No discovery visibility from the candidate. |
| TRIAGE | Resolve private exceptions or request resubmission. Use EXCEPTION_TRIAGE as the current equivalent. |
| WAITING_FOR_RESUBMISSION | Await provider correction. Retain the issue and actor trail. |
| ACCEPTANCE | Complete validated proposal, equivalent to current PENDING_CONFIRMATION. Approve, request changes or formally reject the exact digest. |
| REJECTED | Terminal for that proposal. Repeated evidence under another intake key cannot bypass rejection. Preserve reason and original attribution. |
| APPROVED | Durable decision awaiting separate publication. A transient publication failure is visible and retryable. Invalid evidence requires reassessment. |
| PUBLISHED | Eligible for authorized lookup subject to current validity and runtime requirements. |
| SUSPENDED | Ineligible while a dependency or authorization is invalid. Restoration requires explicit revalidation. |
| SUPERSEDED or WITHDRAWN | Historical only. Reacquisition follows governed intake. Never resurrect by replay. |

### Approval policy

| Evidence | Automatic OFF | Automatic ON |
| --- | --- | --- |
| Valid deterministic | Independent human | Automatic if in scope |
| Valid assisted with all production and calibration gates satisfied | Independent human | Automatic if in scope |
| Any active manual contribution and independent review ON | Independent human | Independent human |
| Active manual contribution and independent review OFF | Independent human | Automatic if in scope |
| Conflict, stale evidence, incomplete mapping, formal rejection or missing authority | Block | Block |

For mixed proposals the strictest applicable rule wins. Disabling manual edits forbids new overrides. Existing overrides retain their history and must pass current validity checks. Apply the independent review policy while an override still contributes, even if English-3 later agrees. Retiring it requires an explicit recorded decision. No reviewer may approve their own correction. Keep Local Administrator configuration authority separate from reviewer authority.

On entering Acceptance persist the policy revision and route. Turning automatic approval on does not drain an existing queue. Turning it off prevents new automatic decisions immediately, including queued jobs. Recheck under the writer. Valid historical approvals are retained unless a substantive dependency or authority changes. A revoked grant always defeats replay.

Use distinct HUMAN and AUTOMATIC decision modes with authenticated human identity or a separately scoped application principal. Never create a fictitious human or reuse provider credentials. Keep a separate application publisher. Persist decision ID, actor, mode, reason, time, policy revision, correlation, qualification ID, digest, predecessor intent, affected resources and validation evidence. Preserve complete inspection for assisted human decisions. Automated decisions require equivalent machine-verifiable evidence, with no fabricated human inspection token.

### Transaction boundaries

1. **Admission.** Store immutable evidence, source pins and membership links idempotently. Keep expensive matching and network inference outside the writer. A failed intake cannot confer rights.
2. **Assessment.** Append a qualification only if the expected revision, dependencies and authorization are current. Record a new event for every correction. Do not copy previous approvals onto changed evidence.
3. **Decision.** Compare current qualification, digest, policy, evidence scope and predecessor. Append one winning decision and audit event atomically. An identical authorized retry returns the original attribution. A competing decision fails as stale. Preserve the formal refusal independently from any later proposal.
4. **Publication.** Recheck decision authority, ownership, complete graph, canonical uniqueness and predecessor under the existing writer. Commit graph membership, event, eligibility indexes and any explicit replacement in one visibility change. Failure before commit leaves the predecessor intact. Retry after commit returns the original outcome. After restart reconcile committed decisions without a publication, then retry under live policy without re-inference or duplicate effects.

Retain explicit REPLACE and COEXIST intent with exact predecessor references per affected offering. No implicit version ranking or withdrawal by omission. A new private revision never evicts a valid live one. Missing runtime leases still prevent a usable endpoint. A shared definition or binding can be retired only after checking other live references. The aggregate provider view must count current candidates separately from active publications.

## Contracts and transition

- Preserve provider startup submission and safe retries. Extend receipt detail with bounded, authorized per-offering outcomes and remediation links. Registration-level intake success must never imply that every child was published. Avoid expanding all child records during provider list reads.
- Bind approve, reject, request changes, resubmission and override commands to the exact offering revision and assessment. Return stale conflicts on concurrent edits. Retain concealed denials. Whole-receipt commands cannot silently fan out to multiple decisions. Require an explicit API transition before introducing mixed results.
- Separate ENGLISH_3, AI and MANUAL mapping origin from HUMAN or AUTOMATIC approval. The existing schema's humanConfirmed constant cannot represent automatic decisions. Keep existing clients on compatible projections or require an explicit version change. D48.29 applies only to experimental storage.
- Preserve one Registry entry, contextual validation, scoped Triage and the existing Approvals workspace for Acceptance. Show current publication and candidate separately. Preserve pagination, language selection, audit and server-side authorization. No standalone validation page or ordinary contract editor.
- Keep the existing TDB2 owner and one authoritative journal. A new store format needs an explicit version check and safe failure on unsupported input. No silent directory replacement, automatic deletion or migration of real installations. Backup and recovery of the supported format remain mandatory.

### Reconciliation of earlier decisions

| Record | Retain | Approved change once implemented and qualified |
| --- | --- | --- |
| [ADR 0031](0031-unified-enterprise-catalog-and-automatic-governance.md) | Unified catalog and canonical reuse | Constrain automation through one approval policy. |
| [ADR 0034](0034-registration-decisions.md) | Protocol requirements, explicit replacement, provenance, independent reviewer controls and immutable rejection | Replace registration-wide decisions, universal human confirmation and blanket override prohibition only for the new governed offering path. |
| [ADR 0036](0036-assisted-registration.md) | B2 scope, model evidence, consent, deterministic validation and qualification gates | Replace whole-proposal routing with offering scope and calibrated thresholds. Mandatory human review remains the default. |
| AR.7.2, D46, D47, R1.4 and R1.5 | Historical evidence for their tested scope | Requalify all changed identity, state, reader and authorization assumptions. No automatic transfer of PASS. |

Legacy manual semantic plans and the separately configured bare application inventory obtain no new automatic approval authority. Keep the existing gates until their consumers are inventoried. Do not use a compatibility endpoint to bypass the new policy.

## Acceptance examples for implementation

| Test | Required observation |
| --- | --- |
| 100 independent offerings, three local issues, AI off | 97 reach Acceptance and three enter Triage. With auto approval off none is newly published before review. With it on and valid authority exactly 97 may publish. |
| One local change on a fully published set | 99 exact reuses, one new assessment, no unrelated model calls. Shared schema changes reassess all dependent children. |
| Same canonical meaning from two providers | One canonical concept, independent offering IDs, decisions, grants and leases. |
| Two Native bindings of one offering disagree | One private conflict. Neither binding becomes partially visible. |
| Optional MCP output absent, then incompatible output declared | First proposal may qualify. The declared incompatibility blocks only affected offerings. |
| Three AI contributions at 0.99, 0.99 and 0.9499 | Triage at threshold 0.95 regardless of average. Exactly 0.95 can pass only with valid calibration and all other gates. |
| New competing synonym or conflicting override | No silent replacement. Impact preview includes prior winners, unmatched selectors and newly competing candidates. |
| Approve versus reject, grant revocation or flag toggle | One authoritative result, no stale publication, no retroactive queue drain. |
| Crash after approval or during replacement | Recover at most one publication effect. No visibility gap or duplicate canonical identity. |
| Repeated submission, new replica and expired lease | No inference for valid reuse. Expiry affects that replica only. No private candidate is discoverable. |
| Unrelated publication while AI runs | No stale completion accepted. Prove safe reuse before relaxing conservative cancellation. |
| REST and MCP reads under load and restricted grants | Same authorized deterministic results for equal inputs and snapshot. Preserve bounded reads, deadlines and private evidence isolation. |

Exercise Native, OpenAPI, MCP and A2A where applicable. These are future verification criteria, not results. The [roadmap](../../ROADMAP.md) separates design review, implementation and qualification.
