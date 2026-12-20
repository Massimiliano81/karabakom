# R1.4 Approvals assessment

19 December 2026 · Source baseline `eb784fa7dcacc771564569022af1415a2cdf29f0` · [Interactive prototype](r1-4-approvals-prototype.html) · [Roadmap](../../ROADMAP.md)

## 1. Executive summary

Keep **Registry → Approvals**. Ask one independent human to confirm the complete proposed meaning for one exact qualification revision. A reviewer can inspect each capability without voting on each one. Publication remains automatic and separately authorized. Preserve D47’s “Expose meaning by default. Reveal formalism on demand.”

Reuse the Registry writer. The main gap is a private, selective, authorized read path. The current UUID list mixes workflows and the detail response is too broad for row hydration. The other critical gap is connecting a proposed change to an explicit, authorized D45 intent. **Defer Reject** until its semantics are separately decided. The prototype previews that choice without recording it.

R1.3.E is accepted and closed. This assessment changes no service, grant, ontology, demo data or lifecycle. Production approval remains outstanding.

## 2. Existing implementation and evidence

The [registration API](../registration-api.md), [Registry contract](../semantic-registry.md), [Discovery contract](../semantic-discovery.md), [consolidated architecture](../adr/0032-consolidated-semantic-platform-architecture.md) and [Studio bounded reads](../adr/0033-studio-bounded-read-architecture.md) govern the design. These source references describe the checkout. The linked qualification records support only their stated scenarios and inputs.

| Boundary | Observed behavior and evidence |
| --- | --- |
| [RegistrationService](../../libraries/karabakom-registry/src/main/java/org/karabakom/registration/RegistrationService.java) and [RegistrationInbox](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistrationInbox.java) | Provider submission, authenticated retry, technical acquisition and supplements retain owner, issuer, source and digest. `Receipt.registrationId` identifies the retained registration. Receipt also carries provider, status, composition, digest, received time and location. Provider GET checks owner and issuer, plus applicable import access. Native status considers latest PUBLISHED/REJECTED. Technical status can say PRIVATE_QUALIFICATION on qualification presence alone. Neither is the reviewer queue. |
| [SemanticRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) | Qualification around lines 1013–1159 checks target coverage, English-3 decisions, editions, contracts and publication validation. Private evidence retains assessments and association identity, with compiled publication where applicable. See `currentQualification`, `reuseTechnicalPublication`, `confirmReplacing`, `publishNative` and `nativePublicationEligible`. [AR.7](ar-7-unified-registration-lifecycle-qualification.md) and [AR.7.2](ar-7-2-full-qualification.md) cover qualification, independent confirmation, replay, invalidation and automatic publication. |
| [RegistryJournal](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistryJournal.java) and [Tdb2KnowledgeStore](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java) | Private qualification, confirmation, decision chain, publication effects, snapshot and withdrawal evidence. `confirmReplacing` and `publishConfirmedNative` use distinct transactions. [D40 consolidation](d40-consolidation-qualification.md) records D45 exact successor and intentional concurrency for all four origins. [RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) covers interactive publication, denial, Native rejection replay and offering withdrawal/history. |
| [RegistrationHttp](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java) and [OpenAPI](../registry-v1.yaml) | Provider intake/status under `/api/v1/registrations`. Management-exposed GET `/api/v1/registry/registrations` returns up to 16 scoped UUIDs in Java UUID order with `After-Registration`. GET `/{id}` uses Native packet description and recent history or `inspectTechnical` source metadata. Both gate qualification evidence by scope. POST suffixes include validate, approve, reject, publish, withdraw and confirm. Only confirm serves this decision. The YAML describes Native confirmation and omits the implemented predecessor pair. |
| [ResourceServer](../../libraries/karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java), [ApplicationRole](../../libraries/karabakom-security/src/main/java/org/karabakom/security/ApplicationRole.java) | Live identity, jurisdiction, retained authority and generated-source checks. HTTP audit includes correlation and result. Journal decisions and selected denials/failures are separate from audit logs. See [persistent human grants](../adr/0033-persistent-human-authorization-foundation.md) and [Administrator qualification](r1-10-b-1-b-2-local-administrator-all-qualification.md). |
| [Flutter Registry](../../frontend/lib/app/registry_screen.dart#L404) and [Provider HTTP](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/ProviderHttp.java) | Non-Providers tabs show `destinationPending`. Published Provider reads establish patterns for bounded pages, selected sections, grant rechecks and revision-aware navigation. They cannot disclose pending evidence. See [D46](d46-production-qualification.md), [D47](d47-studio-implementation-qualification.md) and [R1.3.E](r1-3-e-resource-safety-qualification.md). |

## 3. Functional gap matrix

“Qualified” below refers to existing backend or shell evidence above. No R1.4 production feature has been qualified. Transport includes a safe Studio projection when a broader management response already exists.

| Required capability | Classification | Consequence |
| --- | --- | --- |
| Startup submission, acquisition, receipt and ownership | IMPLEMENTED AND QUALIFIED | Preserve origin-specific provider routes and retry identity. |
| Automatic association, technical validation and private exception routing | IMPLEMENTED AND QUALIFIED | Preserve English-3 and existing admission controls. |
| Independent exact confirmation, publisher and discovery eligibility | IMPLEMENTED AND QUALIFIED | Reuse the governed path. |
| Unchanged retries, eligible reuse and material requalification | IMPLEMENTED AND QUALIFIED | No instance voting. |
| Explicit supersession, concurrent versions, withdrawal and immutable history | IMPLEMENTED AND QUALIFIED | Keep exact relationships and effects. |
| Grant enforcement, administrative path and decision records | IMPLEMENTED AND QUALIFIED | Recheck actual authority. |
| Authorized UUID paging and individual management inspection | IMPLEMENTED AND QUALIFIED | Mixed workflow, limited scale. |
| Selective pending-only list, provider search, period and origin filters | MISSING | New bounded read projection. |
| Displayable provider identity, date, revision and technical references | IMPLEMENTED BUT REQUIRES TRANSPORT | Redacted, pinned fields only where evidenced. |
| Proposed capabilities, contracts, input/output selectors, canonical targets and provenance | IMPLEMENTED BUT REQUIRES TRANSPORT | Project private assessments with original editions and authorized definitions. |
| Safe count, type and previous-publication hints | IMPLEMENTED BUT REQUIRES QUALIFICATION | Prove complete authorized contributions and linkage before enabling each. Omit otherwise. |
| Authorized structured change comparison | MISSING | Derive from exact evidence on demand. |
| How Studio obtains explicit replacement versus concurrency intent | REQUIRES MAINTAINER DECISION | Existing POST accepts intent. There is no general pending-intent field. |
| Confirmation POST, replacement pair and outcome presentation | IMPLEMENTED BUT REQUIRES TRANSPORT | Align schema and Flutter client with existing writer. |
| End-to-end inspected evidence binding, revocation, conflict and lost response across new reads | IMPLEMENTED BUT REQUIRES QUALIFICATION | Exercise writer guards with proposed read contract. |
| Legacy Native packet rejection and terminal receipt replay | IMPLEMENTED AND QUALIFIED | Narrow scope only. |
| Independent four-origin rejection with exact pins, reason and correction policy | REQUIRES MAINTAINER DECISION | Missing as a unified action. Defer. |
| Review-specific audit receipt display and selected history | IMPLEMENTED BUT REQUIRES TRANSPORT | Expose only permitted decision facts. |
| Registry tab location and shell | IMPLEMENTED AND QUALIFIED | Preserve D47. |
| Flutter queue, detail, comparison, modal, cancel and feedback | MISSING | Isolated HTML simulation only. |

## 4. Authoritative approval unit

**One complete association for a registration’s exact qualification revision.** The receipt UUID locates the registration. The reviewer supplies the qualification UUID and 64-hex association digest. Neither the receipt alone, a provider version, a generic approval plan, a matching candidate nor a single offering identifies this decision.

`AssociationIdentity` v2 binds provider, packet digest, composition, policy, matching policy, evaluated head, scope, contract pins (binding, revision, document digest) and targets (category, selector path, canonical concept, edition). The digest covers this identity. The writer also verifies publication effects and retains confirmation UUID, actor, time, head and any replacement pair. Keep source digest, association digest and publication effect digest distinct. No per-field, per-capability or bulk approval. Separate mapping review, authority attestation and catalog stewardship remain separate.

## 5. Proposed reviewer workflow

1. Open Approvals. Show provider business name with authorized reference fallback, short capability labels only when cheap, origin, proven type and submission time. Use an authorized discriminator for otherwise identical rows. Avoid UUID columns, redundant badges, totals and tab counts. Filter by provider, origin and submitted interval. Offer New/Updated only with reliable classification. Unknown history never proves “New”. No invented decision categories.
2. Select a row. Show authorized provider identity, origin/version, purpose if supplied, date, private status and eligibility. Put material change and publication consequences first. Expand capabilities in place. Keep provider descriptions separate from canonical definitions. Show received and returned information beside each other.
3. Inspect the contract, proposed source-to-concept links, granularity, input/output direction, definition, enterprise or standard provenance and edition. A field association does not establish substitution, equivalence or an executable conversion. Show retained matcher evidence only. Qualification checks for a unique strong proposal with no rejected candidates do not yield a confidence percentage. Preserve absent, unavailable and restricted evidence without inferring meaning. Block decisions if material evidence cannot be reviewed.
4. Disclose exact receipt, revision, digest, contract and concept IRIs, policy, snapshot and permitted provenance on demand. Confirm once in a dialog naming the entire proposal and consequences. Cancel or Back changes nothing. Return to the filtered page with accessible outcome feedback.

**Comparison.** Join authorized predecessor publication and proposed qualification by stable contract identity and pinned selectors. Use each side’s own edition. Identify added/removed capabilities, modified contracts, requiredness/type and input/output changes, changed concept or edition, description-only differences and unchanged content. Distinguish absent evidence from deletion. Uncertain correspondence stays unpaired. Show exact before/after pins. Never derive replacement from timestamps, labels or version ordering. D45 requires matching stable contract identity sets, so an added or dropped contract may rule out replacement even if it is useful to compare. Do not silently downgrade to concurrent publication.

## 6. Pending registration lifecycle

Provider startup → automatic intake/acquisition → association and qualification with security and governance checks → private pending confirmation → independent confirmation → automatic governed publication → authorized Discovery and Describe. Availability still depends on runtime and query-specific eligibility.

* Derive pending from the current authorized envelope, valid qualification and effective journal facts. `PENDING_CONFIRMATION` can persist on qualification after a decision. Exclude stale source, failed checks, triage, rejected, already confirmed, reused, published, superseded and withdrawn work. Never interpret a lost grant as a fresh review. Distinguish `PENDING_GOVERNED_PUBLICATION` from work awaiting a reviewer.
* Replays can recover the same receipt. Additional instances do not change meaning. Technical reuse requires eligible offerings from one original publication, matching targets, contracts, scope and compiled publication digest, plus surviving authority. Changed contract or meaning requires automatic reassessment and fresh confirmation where required. Refresh only with current evidence.
* D45 replacement pins predecessor registration **and** publication decision. The writer checks same provider, origin, applicable technical source, active offering effect and stable contract set. Successful publication supersedes that exact predecessor for current discovery and retains history. Omitted pair means no replacement. Concurrent publications can remain eligible. Withdrawal is a separate authorized operation with exact effects and dependency checks. Missing membership alone proves no withdrawal.

## 7. Reviewer permissions

| Identity | Effective checks |
| --- | --- |
| Interactive operator | Verified issuer, audience, session and expiry. OIDC human path requires `authorization_code`, distinct subject from client and matching `azp`. Require effective human grants and applicable token scopes. |
| SEMANTIC_STEWARD | Includes `registry:read` and `registry:approve`. Still needs jurisdiction and independence. Role membership alone cannot decide. |
| REGISTRY_OPERATOR / SEMANTIC_REVIEWER | Operator has read and reject but lacks approve from that role. Semantic Reviewer grants mapping review operations only. No pending visibility from that role alone. |
| Built-in Local Administrator | Verified exception. The active administrator session authenticates a human with nonassignable ALL and special jurisdiction handling. The B.2 record demonstrates Native confirmation. Preserve independent identity checks. Never infer authority from a UI label or extend that qualification to untested cases. |
| Provider or machine | Receipt access and submission authority do not confer independent human confirmation. Application publishing uses a separate principal. |

Default Approvals to eligible reviewers. If scoped inspection-only access is retained, require independent authorization to read the entire displayed scope, with no action. The prototype explicitly simulates read-only and submitting viewers with such read grants. No access returns no rows, filters derived from data, details, counts or existence hints.

## 8. Segregation of duties

Reuse `requireReviewer`, `requireImportOperator` and `govern`. Validate subject against submitter, provider ownership and owner-client rules, including the shared human-client exception. Check READ and APPROVE over affected resources, qualification scope including namespace grants, generated subjects through exact source grants and predecessor jurisdiction. Preserve field ownership and canonical visibility. Generated identifiers must resolve through verified source relationships. Never infer grants by matching arbitrary prefixes.

At publication recheck submission authority, ownership, surviving reviewer authority and the distinct application publisher’s PUBLISH scope, including generated and replacement resources. Preserve final authorization callbacks in the writer. Existing role changes and session revocation must apply before releasing private data or committing a decision. Audit correlation, permitted actor identity, decision, pins, time and effects through the existing audit and journal paths. Keep credentials, raw submissions and free text out of logs.

## 9. Confirmation and rejection behavior

**Confirm.** Submit only the exact inspected pins. The writer validates current qualification against the live head, checks digest, rechecks authority and can retry a snapshot race up to three attempts. A successful confirmation records CONFIRMED before automatic publication. A successful publication response is a journal Decision. Do not promise publication if the second transaction fails. Reconcile retained state through authorized inspection and existing restart repair. Never present a manual publish button.

**Reject.** POST `/{id}/reject` is real. `SemanticRegistry.handle` dispatches technical GET separately, then requires a Native pending packet for this operation. It checks `registry:reject` over the packet and calls `journal.reject`. The open-workflow guard and REJECTED decision with fixed OPERATOR_REJECTION evidence support Native terminal receipt replay. There is no reason payload, category, provider-readable explanation, return action, qualification/digest binding or equivalent independent reviewer gate here. Neither qualification state nor the replay test establishes mutual exclusion with exact confirmation. In particular `confirmReplacing` checks qualification and prior confirmation without the same explicit terminal guard. Treat cross-path behavior as unqualified and test it before relying on it. No production defect fix is assumed or authorized.

**Separate proposal.** Omit Reject initially. If required later, reuse the journal’s REJECTED outcome and route with exact qualification/digest, scoped READ and REJECT, independent human checks for all origins and atomic exclusion against confirmation, publication, retries and reuse. Require a short internal reason, no taxonomy initially. Keep it access-controlled in existing decision evidence, expose only status to the authorized owner unless separately approved, and define identical-retry versus conflicting-decision semantics. No return state or automatic Triage transfer. The preview validates a nonblank reason and discards it.

## 10. Minimum REST proposal

Use the existing authenticated management listener, versioned schemas, closed inputs and bounded header conventions. Raw query strings are rejected. The following GETs are **proposals** relative to `/api/v1/registry/registrations`. Keep the old UUID and detail routes compatible. No new decision service.

| Operation | Input and output |
| --- | --- |
| GET `/pending` | Optional bounded provider, origin, UTC received-from inclusive / until exclusive, supported type, page size and continuation headers. Return authorized summaries with registration, qualification revision, permitted display facts, revision context and next cursor. Default 16, maximum 64 subject to byte budget. No total. |
| GET `/{id}/review` | Require expected qualification from selection. Return inspected registration, qualificationRevision, associationDigest, provider, source revision, received, qualification and effective state, permitted actions, revision context, known intent and authorized comparison pins if established. Include bounded material warnings. |
| GET `/{id}/review/{section}` | Closed set `capabilities`, `contracts`, `associations`, `changes`, `evidence`. Require review pins and revision context, section cursor and selected parent where relevant. Return one authorized page with echoed pins, scoped references and availability. Bundle labels and definitions needed for that page. Changes require both exact sides. Evidence discloses only allowed technical references. |
| Existing POST `/{id}/confirm` | JSON with exactly `qualificationRevision` and `associationDigest`, adding both `predecessorRegistration` and `predecessorPublication` only for explicit replacement. Current handler rejects other fields and reads up to 4,097 bytes for strict JSON parsing. Preserve existing response and correlation. No POST for cancel or preview. |

Keep a consistent read context across pages. Check origin, policy, authorized revisions, source, digest, predecessor and head at release. Reject mismatch and discard dependent views. Refresh the selected projection before submission and compare it to the inspected pins. Never replace those pins silently. A preflight GET cannot close a race. Bind every decision-relevant fact to immutable checked evidence. If a mutable comparison or consequence cannot be validated by the existing writer, disable that action until a minimal transactional precondition is approved and qualified. The existing POST has no client head pin. An unrelated head movement alone need not invalidate an otherwise identical association.

Use 401 for renewed authentication, 403 or concealed 404 for inaccessible data, 409 for conflicting or stale decisions, 429 for backoff. Separate malformed filters, explicit limits and interrupted reads from empty results. Align [registry-v1.yaml](../registry-v1.yaml) with observed four-origin behavior, errors and D45 pair before shipping.

## 11. Persistence and performance implications

* Reuse Registry, Persistence, Jena/TDB2 and Flutter boundaries. `Tdb2KnowledgeStore.candidates` scans retained receipts with a 10,000-receipt / two-second guard and orders UUIDs before envelope reads. The legacy route is unsuitable for a selective pending page. Leave it intact. Do not import its scan guard or the superseded generalized 10,000-work-unit rejection into Studio consultation.
* Select only necessary receipt, current qualification and decision facts before enrichment in one consistent snapshot. Use a deterministic received-time descending, UUID tie-break order if supported cheaply, otherwise prove an existing stable order first. Bind opaque continuation to authorized position, filters and revision context. Do not encode hidden IDs or let hidden rows affect visible ordering. Refill sparse pages. Fail explicitly on incomplete search. No aggregate query, row-by-row HTTP, whole-queue graph reconstruction or unbounded sort.
* Eligibility is the hard part. Some scope, selector and descriptive facts live inside retained evidence, which may reach 1,048,576 characters. Existing detailed validation can parse models and reassess targets. A cheap current-eligibility witness and ordered private access have **not** been demonstrated. Prove a bounded selective path with existing facts before offering each filter, hint or action. Never list unverified candidates as qualified. If infeasible, return measured constraints for a separate decision. No new index, parallel persistence, cache or engine is proposed.
* Apply [R1.3.E controls](r1-3-e-resource-safety-qualification.md) to proposed reads explicitly. Provider route budgeting does not automatically cover Registry management. Preserve two-request admission, shared 120/minute limit, bounded workers/queue, 2,000 ms cooperative deadline, structural bounds and 256 KiB serialized response. Count actual work diagnostically. Signal cancellation around transaction entry and bounded operations, close models, iterators and transactions on the owning worker, and release admission after cleanup. Distinguish timeout from interruption. Never hold a transaction across human review.

## 12. Flutter integration and prototype

Replace only the Approvals placeholder after approval. Reuse shell, authentication, localized strings, Material 3 controls, Registry selection/back behavior, page size and narrow layouts. Preserve filters on Back. Load one list page, selected overview and visible capabilities only, then selected contract, association, comparison or technical pages on demand. Cancel obsolete requests on filter, navigation, logout and dispose, discard late responses by selection epoch and pins, and clear restricted state on denial. Serialize decision taps. Support keyboard focus, dialog dismissal, accessible announcements and text alternatives to color.

The [prototype](r1-4-approvals-prototype.html) embeds the [D47 shell and logo](d47-studio-prototype.html) and follows the [accepted Registry reference](evidence/d47/studio-registry-wide.png). English selector only. Adjacent destinations are context. Five-row pages make navigation visible. Role switching, reset and changed submission are local test controls. Production must authorize before sending data. Embedded examples cannot protect secrets.

Try North Plant for replacement, South Plant on page two for coexistence, Workshop for first OpenAPI, Equipment Master Data for Native, Diagnostics for MCP and Planning for A2A. Expand a contract and compare its field meanings. Simulate a changed submission, then inspect the new receipt and added plant input. Switch access to test denial or independence.

Examples adapt [industrial sources](../../tests/packaging/d40-industrial/README.md) and [enterprise definitions](../../tests/packaging/D40IndustrialCatalog.java). Simplified claims, associations, edition, pins and outcomes are synthetic. The hypothetical 3.0 change is separate from the fixture’s descriptive 2.1.0 → 2.2.0 update. MCP listing supplies no implied provider version. A2A fields use declared supplement semantics. The two example intents are explicit scenario inputs. Neither is inferred by Studio.

## 13. Relationship with R1.5 Triage

Only currently qualified proposals awaiting a human decision enter Approvals. Incomplete, ambiguous, contradictory or invalid evidence stays private in the existing exception path. A reviewer cannot repair fields, override qualification or import a replacement. A provider corrects its source and resubmits through normal intake for automatic reassessment. A hypothetical rejection closes that proposal only. The new assessment outcome determines routing. No Triage workspace or transition is added.

## 14. Security and concurrency acceptance scenarios

| Scenario | Required observation in future qualification |
| --- | --- |
| Machine, self, wrong provider, revoked user, missing namespace or generated/field grant | No unauthorized bytes, totals, cursor leakage or decision. Verify session and grants again before release and write. |
| Qualified read-only user or expired administrator session | Suppress decisions or clear all data respectively. Exercise direct requests as well as UI. |
| Changed digest, qualification, source, policy, edition or predecessor during review | Fail closed, clear intent and require reinspection. An independent new receipt alone does not invalidate another valid concurrent version. |
| Two reviewers confirm identical pins | Journal reauthorizes and can return the original confirmation. Preserve first actor and one publication effect. Do not credit a replaying reviewer. |
| Different predecessor pair, withdrawn predecessor or mismatched contract set | Conflict or denial. No fallback to ordinary publish. |
| Lost reply or failure after confirmation | Inspect exact decision and publication evidence before retry. Use only identical intent if still permissible. Replacement replay can face stale predecessor checks. No duplicate or false success. |
| Rejection races confirmation | Prove terminal exclusion before enabling rejection. Check legacy interaction even for confirm-only rollout. |
| Sparse grants, large evidence, slow worker or abandoned request | Deterministic complete authorized pages or explicit failure, no partial success, orphan transaction, leaked permit or stale rendering. |

## 15. Proposed implementation phases

1. After separate authorization, prove pending selection and eligibility under representative dense, sparse and mixed-history workloads. Resolve intent and evidence preconditions. Freeze read schemas and qualify four-origin private reads and existing confirmation, including negative cases.
2. Integrate the approved Registry tab and confirmation workflow. Exercise accessible narrow/wide Web and Windows Desktop, navigation, denial, stale responses, loss and replay. Keep rejection outside this scope.
3. Qualify integrated workflows on disposable fixtures, verify history, Discovery and Describe, profile heap, allocation, latency, transaction counts and cancellation, and obtain independent review and maintainer acceptance. Preserve accepted D46/D47/R1.3.E scope. No automatic progression to R1.5.

## 16. Independent review and verification

An independent read-only reviewer challenged the drafts against service, security, persistence and qualification evidence. Findings corrected here include the Native-only rejection path and missing cross-path guarantee, qualified Administrator exception, role distinctions, technical versus Native detail, misleading qualification-only pending selection, UUID scan cost, header transport, stable contract sets and replay attribution. The prototype now separates rejection preview, clears inaccessible selections, preserves successful feedback on the last row and changes evidence on stale refresh.

A second independent static pass checked the revised design. Corrections preserve the roadmap blocker for unfinished Approvals and Triage, distinguish rejection preview from shipping authorization, clarify request parsing and show changed input and contract references in comparison. No independent execution of production services was requested or performed.

**Level 1 verification record.** PASS for scoped source and evidence review, local links, whitespace and logical Git index comparison. Semantic presentation was checked against the industrial source definitions, including the distinction between recommended and planned start, input/output selectors, original editions and A2A supplement provenance. This checks illustrative meaning only. PASS for the self-contained HTML in local Playwright Chromium at 1320, 768 and 360 CSS pixels, covering all eight rows, expanded sections, navigation, filters, pagination, cancellation, roles and denial, reason preview, stale reload with changed pins and confirmation through the empty page. The first stale assertion selected hidden dialog evidence too. The dialog now clears and the check targets the visible review workspace. No external requests or script errors in the final run.

NOT_APPLICABLE for ontology, Java and Flutter regression suites because this work changes none of those inputs. NOT_RUN for future production transport, resource profiling, integrated authorization, concurrency and Web/Desktop qualification. The historical records above are inventory evidence only. No new runtime qualification or acceptance is claimed.

## 17. Original decision requests

The [accepted registration decisions](../adr/0034-registration-decisions.md) and [final qualification](r1-4-production-qualification.md#final-maintainer-acceptance) supersede these proposals, including the suggestion to defer rejection.

1. Accept or revise the Registry workflow, bounded private views and whether separately scoped read-only inspection belongs in Approvals.
2. Decide who supplies explicit D45 intent and predecessor pins. Prefer an authorized explicit choice with verified candidates where no authoritative intent exists. Block ambiguous cases until resolved.
3. Defer rejection as recommended, or separately specify exact independent rejection, terminal exclusion, internal reason, provider visibility and correction semantics.
4. Authorize production work separately, starting with the bounded-read and evidence-binding proof. No implementation, release or R1.5 authorization follows from this assessment.
