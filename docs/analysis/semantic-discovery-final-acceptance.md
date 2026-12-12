# Step 22.8 multi-domain final acceptance

## 1. Executive summary

**Milestone acceptance failed the raw Git index preservation gate.** The 659-test reactor, five packaged installations, unchanged fourth-provider request, banking gold set, independent authority and five historical recoveries all passed. Every protected ontology and historical analysis file matched its entry fingerprint. The staged content matched HEAD throughout the inspections, but the raw index differed at final inspection. The roadmap remains open.

## 2. Original milestone scope

A consumer starts with a business requirement and the Discovery address. It must find a compatible published capability, understand its required inputs and promised outputs, locate a usable technical binding, and discover an additional provider without changing its request or implementation. An application can consume the same API as an agent. The executable substitute specified for this qualification is an independent deterministic client. [Original roadmap](../../README.md#roadmap) · [Metamodel final acceptance, competency gap assessment](semantic-metamodel-final-acceptance.md) · [Original Step 22 decision](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-verification.md")

The qualification unit is the supported single-owner installation. ADRs 0005–0009 define bounded reasoning, matching, validation and explanation. ADRs 0010–0018 define contract ownership, grouping, interfaces, directional mapping, governance, alignments and composition. ADRs 0019–0020 govern machine security and elapsed aggregation duration. This report covers a local qualification build of this Apache-2.0 project. [ADRs](../adr) · [Installation](../domain-setup.md) · [Discovery contract](../discovery-v1.yaml)

## 3. Initial repository and regression state

On 3 December 2026 the checkout was on `main` at `1c112141072d2dadeeb2a23bf43139161847ce2c`, level with the local upstream ref. The index matched HEAD, with no tracked edits or nonignored untracked files. This is a different HEAD and raw index from the checkout described by Step 22.7. Its 399 protected content files matched the preceding 400-entry manifest. The remaining entry is the index. The entry index digest was `92fd0d8ad13787435d8fc809fde5f58e6aa8bb6d0ab83dbf2b4dfb9480246d3e`. Adding the Step 22.7 report to the protected inventory gave 401 entries, including 36 historical Markdown reports.

Before cleaning, the sorted 658 Surefire class/name pairs matched the archived `verified-tests.json` exactly. The new banking test adds one identity. The local evidence directory is `%TEMP%/karabakom228-7yeogjyo`. It holds entry and final manifests, process measurements, log files and the supplementary manufacturing archive. No Git reference or staged content was created.

## 4. Original acceptance matrix

Each row reproduces an area from the original 24 decisions. The original implementation and limits are in the Step 22 report, the first corrective matrix records the initial accepted evidence, and Step 22.2 indexes the responsible source and fixture per row. The verification column names the current execution. An installation or component verdict applies only to the behavior described. [Original matrix](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-verification.md") · [Initial corrective matrix](semantic-discovery-completion-verification.md) · [Per-row source and fixture index](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-governance-completion-verification.md")

| Original area | Required behavior and implementation | Retained evidence at Step 22.1 entry | Newly executed evidence | Remaining boundary | Status |
|---|---|---|---|---|---|
| Consumer security | ResourceServer authenticates JWT client, issuer and scope and intersects the local grant. | JWT, issuer-qualified local enrollment, scope and permission tests | ResourceServerTest, limited consumer over HTTPS | Local fixture issuer. | VERIFIED |
| Resource visibility | PublishedDescription filters active and reference subjects before review, authority and endpoint projection. | Granted subjects, missing slot/operation and hidden sibling | Withheld fourth provider, concealed issuer, hidden schema/withdrawal and cross-domain client | Exact grants only. | VERIFIED |
| Candidate selection | DiscoveryService joins current asset, role, realization, offering and contract. Authorized catalog mode permits absent bindings. | Current asset-role, realization, contract and binding query | DiscoveryCatalogCheck unbound and concealed-binding cases | Reference-only schemas cannot contribute new candidates. | VERIFIED |
| Exact semantic matching | ContractCompatibility requires the declared meaning and contextual qualifiers on the promised slot. | Exact asserted capability | Banking gold set and wrong meaning, currency and loan-key controls | Enterprise declarations. | VERIFIED |
| Ontological reasoning | Engine comparison checks oriented class compatibility of promised output and available input. | Native engine comparison | DiscoveryCatalogCheck input and output variance; supplemental CLASS_SEARCH | Asserted or installed entailment; incomplete citations cannot prove a field. | VERIFIED |
| Qualified mapping | MappingCompatibility consumes separately published and effective directional review evidence. | Descriptive mapping inspection only | Owned selector checks, mapping expiry and targeted revocation | Reviewed context, relation and edition only. | VERIFIED |
| Contract compatibility | Distinct occurrence allocation for inputs and guaranteed, represented outputs on one correlated observation. | Legacy same-slot observations | ContractCompatibilityTest, GROUPED_HTTPS and split-container rejection | Independent nested arrays and data transformation outside the supported profile. | VERIFIED |
| Context compatibility | Compare scheme, datatype, unit, currency, temporal basis, grain and elapsed duration. | Exact scheme, temporal basis, datatype and unit | Gold set, grouped schema-member and scalar/group duration controls | No conversions or calendar-month inference. | VERIFIED |
| Governance evaluation | UsageEligibility checks policy edition, purpose, validity and local consumer attributes; effective authority requires a private endorsement. | Published declarations, no usage decision | UsageEligibilityTest and AUTHORITY_HTTPS in five installations | Scoped business declaration. | VERIFIED |
| Runtime availability | RuntimeRegistry checks active leases on exact published pins. | Exact read-only lease lookup | RuntimePinsCheck, closed-backend catalog and operational checks, restart and re-enrollment | Observation of a lease, without endpoint health guarantees. | VERIFIED |
| Snapshot consistency | TDB2 captures membership and reference graphs and Discovery rechecks the head before returning. | Detached read and final head check | DiscoveryCatalogCheck concurrent writer and MappingRaceServer revocation barrier | Semantic and runtime observations have separate lifetimes. | VERIFIED |
| Explainability | Per-condition witnesses link contract slot, Data member, review, policy and effective authority to visible revisions. | Stable asserted and reasoner observations | Owned selector, grouped historical, duration and authority witness assertions | Authorized projection with bounded explanations. | VERIFIED |
| Deterministic ordering | Sort by outcome and supported protocol preference, then stable identity before truncation. | Stable conditional tuples | DiscoveryCatalogCheck and repeat/limited consumer searches | Fixed criteria and snapshot; runtime/evaluation time is material. | VERIFIED |
| HTTPS transport | RegistrationHttp and DiscoveryHttp share bounded authenticated ingress. | Bounded POST and separate concurrency budget | RegistrationCheck and independent Python client with separate TLS contexts | Single-host TLS deployment. | VERIFIED |
| Native discovery | Use native composition and exact local commitments without a sector pack. | Conditional catalog | Native catalog, edition, mapping, duration and authority rehearsals | Synthetic native temperature and inventory. | VERIFIED |
| Banking discovery | Disambiguate loan-level operational principal and discover a newly enrolled provider. | Conditional principal lookup | Banking gold set, governed fourth provider, B03/B04 component controls | Real customers and risk calculations outside this milestone. | VERIFIED |
| Insurance discovery | Resolve policy, applicable coverage, claim and undertaking within the insurance installation. | Conditional policy lookup | DOMAIN_CONTRACT, insurance authority, mapping and grouped proofs | Partial standardized vocabulary; local claim and coverage meanings. | VERIFIED |
| Manufacturing discovery | Separate equipment from lot keys, individual samples from aggregates, optional cargo from a promised batch. | Conditional equipment and field tests | DOMAIN_CONTRACT, manufacturing duration and grouped proofs, CLASS_SEARCH | Installed IOF, SAREF and SSN terms plus local contracts. | VERIFIED |
| Combined-domain discovery | Same deployment serves independently authorized manufacturing and insurance searches. | Denied sibling domain request | Both domain contract families in cross-domain lock; authority and duration there | Test grants identify exact resources. | VERIFIED |
| Dataset discovery | Expose a usable current dataset offering pinned to an exact historical schema and Data element. | No established historical Data pin | DiscoveryCatalogCheck, grouped historical HTTPS and restore checks | Month-end coverage is a separate business question (E02). | VERIFIED |
| Protocol-independent discovery | Common binding/operation/correspondence descriptions support REST, MCP and A2A. | REST, MCP, A2A binding projection | Catalog protocol and preference checks, synthetic direct REST operation | Only the REST invocation adapter executed. | VERIFIED |
| Fourth-provider integration | Identical request and consumer discover a fourth compatible provider following governed enrollment. | Direct snapshot-writer rehearsal | GOVERNED_DISCOVERY, provider-side token check, restricted consumer | Preassigned local grants; synthetic result. | VERIFIED |
| Independent packaging | Run server and SDK in separate JVMs and independent consumer over HTTPS. | Separate server and SDK provider | verify.py role-specific classpaths and consumer.py | Deterministic client; no LLM execution. | VERIFIED |
| Platform integrity | Preserve editions, historical stores, protected assets and the regression suite. | 631 tests, 13 identities, five historical qualifications | Surefire identities, 13 composition comparisons, five archive qualifications, JAR and file manifests | All protected content and staged entries agree. The raw index fingerprint changed (section 26). | PARTIALLY_VERIFIED |

## 5. Corrective acceptance criteria

| Corrective requirement and retained evidence | Current implementation and executable witness | Scope of verdict | Status |
|---|---|---|---|
| Governed enrollment and precision, Step 22.1–22.2 | SDK submits, Registry validates/approves/publishes, runtime pins enroll, consumer discovers and invokes. Five simultaneous published banking contracts discriminate loan key, principal kind and temporal basis. | Scoped caller grants and deterministic synthetic consumers. | VERIFIED |
| Visibility, unbound catalog, variance, ordering and concurrency, Step 22.2 | DiscoveryCatalogCheck exercises a hidden binding, missing binding, reference-only schema, closed runtime backend, oriented input/output class tests and head changes. RegistrationCheck exercises bounded concurrent HTTPS requests. Sector HTTPS proof requests exact class, superclass, unrelated class and an object property. | Bounded class comparison, distinct operational and catalog behaviors. | VERIFIED |
| Trusted review issuance, Step 22.3 | MappingReviews and RegistryJournal bind immutable source packet, direction, role, owner and jurisdiction. Authenticated issuance, separate publication, rejection, revocation, conflict, retry, race, restore and changed-grant checks. | Decisions scoped to exact reviewed content and composition. | VERIFIED |
| Positive qualified matching, Step 22.4 and 22.4.1 | MappingCompatibility and owned-selector proofs cover designation, stable resource, revision, exact contract parameter and exact schema element. Positive EXACT, expiration, revoked evidence and separately approved BROADER controls. | Independent issuer required. An asserted citation supplies no approval. | VERIFIED |
| Correlated observations, Step 22.5 | ContractCompatibility allocates distinct required occurrences and checks member bounds, location, nested relative selector, group and exact historical Data ownership. Grouped HTTPS rejects split containers and successor elements. | Supported one-observation group and selector profile. | VERIFIED |
| Elapsed aggregation duration, Step 22.6 | Scalar and grouped comparisons on pinned schema editions test PT30M against differing and absent durations and equivalent PT60M/PT1H. Edition transfer preserves history. | Fixed elapsed durations only. | VERIFIED |
| Governance and authority, Step 22.7 | UsageEligibility and AuthorityAttestations check policy revisions, hidden or conflicting evidence, independent declaration authority, targeted invalidation and grant changes. | Explicit scoped request and business issuer. | VERIFIED |

The historical reports preserve the failures that led to each correction. [Review issuance](archive/historical-analysis-2026-12-12.zip "member: semantic-review-verification.md") · [Governed matching](governed-mapping-compatibility-verification.md) · [Owned selectors](authenticated-mapping-selector-verification.md) · [Grouped contracts](archive/historical-analysis-2026-12-12.zip "member: grouped-contract-compatibility-verification.md") · [Duration](archive/historical-analysis-2026-12-12.zip "member: aggregation-duration-verification.md") · [Authority](governance-authority-qualification-verification.md)

### Individual corrective checks covered by the matrix

The names below index the historical acceptance checks to their current evidence. Cross-cutting regression, recovery, workload and hygiene entries use sections 18 and 20 through 25. The table above gives functional outcomes. All historical criteria requiring raw index preservation inherit the exception in section 26.

**Step 22.3**. prohibited provider review, durable legitimate proposal, independent proposal publication, initially unreviewed, self-review prevented, unauthorized reviewer, exact jurisdiction, authenticated issuance, pending decisions, separate publication authorization, authorized publication, trusted approval, revision independence, rejection and conflicts, targeted revocation, historical evidence, idempotency and concurrency, rollback, confidential inspection, restart, activation and independence, fresh-store restore, domain independence, platform integrity, scope and hygiene. SemanticRegistry and RegistryJournal regressions, REVIEW_BOUNDARY, AUTHENTICATED_REVIEW, MAPPING_REVOCATION_RACE and REVIEW_RECOVERY. [Individual acceptance checks](archive/historical-analysis-2026-12-12.zip "member: semantic-review-verification.md")

**Step 22.4**. authoritative registry integration, immutable revision evaluation, controlled relation semantics, input direction, output direction, capability compatibility, complete supported endpoint selectors, revision-owned element integrity, applicable context, effective independent review, negative review lifecycle, snapshot consistency, confidentiality, mapping explanations, positive HTTPS match, identical request throughout, no early approval, no stale approval after revocation, positive independent of direct and ontology paths, mandatory constraints preserved, native-only installation, banking, domain independence, restart and recovery, fourth-provider proof, banking gold set, platform integrity, hygiene, complete regression run. MappingCompatibilityTest, MAPPING_WITNESS, MAPPING_EXPIRY, MAPPED_HTTPS_NS and final provider and store qualifications. The selector gap in this historical FAIL is covered by 22.4.1. [Individual acceptance checks](governed-mapping-compatibility-verification.md)

**Step 22.4.1**. original owned-parameter denial, designation, Core citation, stable resource, immutable revision and owned element, heterogeneous selectors and ownership, ontology identity, kind and release, stable versus immutable identity and successors, roles, semantic positions and context, independent authorization and content binding, ineffective decisions and confidentiality, legacy review validity and authenticated history, recovery and ephemeral runtime, f01, fourth-provider, gold set and sector neutrality, ontology, dependency closure and platform regression, code and documentation hygiene. MappingReviews and qualified-selector regressions plus OWNED_SELECTOR, GROUPED_MAPPING and MAPPING_RELOAD. Original pre-fix 403 is historical. Current tests exercise the corrected authorized path and denied jurisdiction. [Individual acceptance checks](authenticated-mapping-selector-verification.md)

**Step 22.5**. supported group identity, required and optional members, unknown and unsupported members, slot cardinality, member cardinality, allocation and reuse, input direction and completeness, historical definitions, data membership and successor exclusion, scalar attributes within a group, relative selectors, nested logical groups, positive and split-group HTTPS, governed group substitution, revocation and explanations, native-only and sector neutrality, confidentiality and consistency, mapping and provider regressions, existing Discovery contracts, historical recovery, workload and timing, platform integrity, source and documentation hygiene, full Maven reactor, complete packaged run. ContractCompatibilityTest, GROUPED_HISTORICAL_HTTPS, GROUPED_MAPPING and GROUPED_RELOAD. Unsupported nested logical groups are excluded by the request grammar. [Individual acceptance checks](archive/historical-analysis-2026-12-12.zip "member: grouped-contract-compatibility-verification.md")

**Step 22.6**. single public Data property, immutable schema scope and explicit semantics, datatype and reasoning guarantees, positive elapsed duration and safe bounds, exact equality, calendar, malformed and ambiguous evidence, optionality and missing evidence, identifier-valued interval, historical and current ontology resolution, deterministic composition identity, lock and source preservation, explicit upgrade and immutable history, historical review provenance, independent current review and revocation, independent SDK, secured admission and governed publication, successor and historical schema pins, scoped grouped evaluation, independent contract constraints, protected evidence, authorized explanations, actual provider selection over HTTPS, domain-independent operation, recovery, mapping and grouped regressions, fourth-provider, banking and existing Discovery behavior, bounded work and dependencies, complete regression and hygiene. DurationEditionCheck, ContractCompatibilityTest, DURATION_COMPOSITION, DURATION_TRANSFER, DURATION_UPGRADE, DURATION_HTTPS, GROUP_DURATION and MAPPED_DURATION. [Individual acceptance checks](archive/historical-analysis-2026-12-12.zip "member: aggregation-duration-verification.md")

**Step 22.7**. supported usage qualifiers and trusted attributes, provider responsibility and declared authority remain distinct from endorsement, scoped, independently issued positive authority, actor, role, purpose, scope, policy and validity, unauthorized issuer, substituted identity, provider forgery, separate publication and ineffective pending state, content binding, replay, race and rollback, competing declarations and invalidation, hidden governance and authority evidence, unknown and unsupported mandatory requirements, independent constraints and provider invocation, bank lifecycle over actual HTTPS, domain independence, durable provenance and historical authorization, prior ontology editions and incompatible compositions, mapping, grouped, duration, onboarding and gold-set regression, full regression, dependencies and repository integrity. UsageEligibilityTest and StoreTest in the reactor, AUTHORITY_HTTPS, AUTHORITY_RESTORE and AUTHORITY_EDITION. All five profiles used the same authorization and eligibility implementation. [Individual acceptance checks](governance-authority-qualification-verification.md)

## 6. All 30 competency questions

Status applies to the whole business question within the stated evidence. Partial business coverage can coexist with a verified mandatory platform behavior. Sections 4–5 identify those requirements independently. The 18 original structural inspections retain their original scope. [Original questions and semantic inspections](../semantic-metamodel-competency-questions.md) · [Banking pack coverage audit](../banking-domain-pack.md)

| ID | Original question | Status | Milestone scope | Executable evidence or boundary |
|---|---|---|---|---|
| A01 | Which application can return principal for loan L at time T? | PARTIALLY_VERIFIED | Mandatory principal discovery. Operational values come from the provider. | Current-principal HTTPS proof verifies provider selection for a declared temporal basis. An actual observation at an arbitrary T needs provider data. |
| A02 | Which output represents the principal remaining on that loan? | VERIFIED | Mandatory contract precision. | Gold set selects the operational principal slot by loan key, amount meaning, currency and temporal basis. |
| A03 | Can accrued interest satisfy a principal request? | PARTIALLY_VERIFIED | Mandatory meaning discrimination. This business distractor extends the gold set. | Exact meaning and balance distractors tested. A standalone live interest-only provider was outside the gold set. |
| A04 | Does a property-level balance answer for one secured loan? | PARTIALLY_VERIFIED | Mandatory observation grain. The property scenario is broader. | Grain and aggregate negatives tested. The property/loan portfolio example has no operational records. |
| A05 | Can a customer number identify the requested loan? | VERIFIED | Mandatory identifier precision. | Customer-key distractor fails the mandatory loan scheme. |
| A06 | Is yesterday's closing principal eligible as current principal? | PARTIALLY_VERIFIED | Mandatory declared temporal basis. Measured operational age needs separate evidence. | Closing basis differs. A declared maximum age provides no observation timestamp for the particular result. |
| B01 | Which offering lists a customer's loans? | PARTIALLY_VERIFIED | Broader customer portfolio competency. | Slot and collection promises are inspectable. No operational list-versus-count customer scenario. |
| B02 | Can the caller use listed loan IDs to request principal? | PARTIALLY_VERIFIED | Mandatory input compatibility. Chaining operations belongs to the caller. | Directed scheme and issuer compatibility can be assessed. No chained execution of listing and principal. |
| B03 | Which source supplies the customer's risk classification? | PARTIALLY_VERIFIED | Mandatory contract-level reassessment here. Real classifier authority is enterprise evidence. | New customer/loan rating and scheme test. Issuing an enterprise classifier, verifying a real rating and governing its source require enterprise evidence. |
| B04 | Which provider identifies collateral associated with each loan? | PARTIALLY_VERIFIED | Mandatory contract-level reassessment here. Operational collateral links are enterprise evidence. | New loan-to-pledged-asset contract and customer-owned-asset negative. Operational loan and collateral associations belong to providers. |
| B05 | Who assembles the customer's credit position? | DEFERRED_BY_ACCEPTED_SCOPE | Caller-side assembly outside the platform. | The caller assembles a credit position. Discovery supplies independent candidates. |
| C01 | Which business outcome is available across REST, MCP and A2A? | VERIFIED | Mandatory protocol-independent description. | Same capability can have three protocol descriptions in DiscoveryCatalogCheck. |
| C02 | Can a REST-only client use a particular offering? | VERIFIED | Mandatory technical compatibility. | Mandatory protocol filter and independent REST invocation on exact published pins. |
| C03 | Can an MCP tool supply the required output currency? | PARTIALLY_VERIFIED | Mandatory correspondence checks. MCP execution is future work. | An absent currency correspondence cannot establish compatibility. No MCP payload execution. |
| C04 | Can an A2A skill satisfy a synchronous-only caller? | PARTIALLY_VERIFIED | Binding descriptions in scope. Client-specific execution modes require separate qualification. | Interaction mode is binding metadata. A dedicated synchronous-only A2A consumer has no executed proof. |
| D01 | Can an existing consumer discover a fourth provider? | VERIFIED | Mandatory dynamic proof using deterministic consumption. | Unchanged canonical request and consumer, three then four live providers. |
| D02 | What if the fourth provider requires a new mandatory input? | PARTIALLY_VERIFIED | Mandatory exclusion for missing input. The specific fourth-provider counterfactual is a broader scenario. | Missing mandatory input prevents contract compatibility. The canonical fourth-provider run enrolls a compatible provider; it does not replay a fourth provider with an additional mandatory slot. |
| D03 | Which lending service domain supports the new offering? | PARTIALLY_VERIFIED | Mandatory verified citations. Business classification of a deployed offering needs an assertion. | Verified BIAN context can be cited. The provider must declare an offering and contract. |
| D04 | Does a BIAN ServiceOperation identify a deployed endpoint? | VERIFIED | Mandatory distinction between semantic reference and technical binding. | Architectural operation alone has no deployed address. Catalog permits withheld/unbound descriptions; operational mode checks the live binding. |
| E01 | Which dataset is authoritative for operational principal? | PARTIALLY_VERIFIED | Mandatory scoped authority. Full dataset lineage comparison is broader. | A scoped endorsement and exact subject can qualify a source. The full operational-versus-derived duplicate dataset comparison is open. |
| E02 | Which distribution provides historical balances at month end? | DEFERRED_BY_ACCEPTED_SCOPE | Dataset access is mandatory. Historical distribution coverage is outside the accepted minimum. | Full distribution question is unrepresentable today. The original Step 22 dataset requirement explicitly names dataset/schema/element access. Step 13 final acceptance distinguishes the broader distribution competency. |
| E03 | Is a freshly republished analytical extract fresh enough? | PARTIALLY_VERIFIED | Publication provenance in scope. Measuring actual age requires operational observations. | Usage checks and lineage do not measure freshness of a specific republished extract. |
| E04 | Who attested source authority for this purpose? | VERIFIED | Mandatory independent authenticated scoped authority. | Independent issuance, separate publication, effective issuer witness and invalidation on a fixed request. |
| E05 | May a caller invoke a discovered operational source? | VERIFIED | Mandatory Discovery/invocation separation. Production authorization policy belongs to the provider. | Consumer presents a separate provider credential for REST. Each provider enforces invocation rights. |
| E06 | Which version remains usable after retirement? | PARTIALLY_VERIFIED | Mandatory current publication and runtime pins. Broader lifecycle policy stays local. | Obsolete pins and withdrawn publications lose eligibility. Production retirement policy depends on enterprise declarations. |
| F01 | Can a proposed mapping support an exact principal match? | VERIFIED | Mandatory authenticated field-level mapping. | Banking owned parameter and schema-owned element EXACT controls plus separately approved BROADER negative. |
| F02 | Can an approved local mapping be reused in another ledger? | VERIFIED | Mandatory context and revision isolation. | Context, jurisdiction, direction and owner revision constrain effective review. Changed context fails. |
| F03 | Can a directional mapping be used in reverse? | VERIFIED | Mandatory mapping direction. | Directed qualified review never supplies the reverse witness automatically. |
| F04 | Why did one offering match and another fail? | VERIFIED | Mandatory visible per-condition explanations. | Authorized element, slot, policy, review and authority witnesses identify the establishing or failing condition. |
| F05 | Can an auditor reproduce the same candidate set? | PARTIALLY_VERIFIED | Mandatory deterministic bounded evaluation. Full historical operational replay is broader. | Same-request replay, stable ordering, head-race and revocation tests. General historical replay also needs the original operational state and clock. |

E02 has a specific modeling gap. Neither edition identifies a distribution joining one immutable dataset revision, an access offering, the cutoff and a governed coverage interval with inclusive/exclusive boundaries. A month-end before or after that interval cannot be discriminated. The original final metamodel acceptance explicitly identifies this gap and defines the narrower first-milestone obligations. The original Step 22 item 36 and subsequent corrective dataset row require a dataset access result with historical schema and element pins. Those requirements remain mandatory. No source makes record coverage a condition of that result. A future distribution requirement needs a versioned design decision. Aggregation duration, validity and publication time provide no evidence of coverage. [Metamodel scope decision](semantic-metamodel-final-acceptance.md) · [Dataset requirement](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-verification.md") · [Coverage analysis](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-governance-completion-verification.md")

For B03 and B04, FIBO supplies customer, loan, collateral and guaranty terminology. BIAN describes business functions. Neither inventory identifies this bank's classifier, source of record or particular pledge. The new fixture declares synthetic, distinct contract inputs and outputs. A wrong rating scheme, loan rating and customer-owned asset fail the corresponding comparison. The fixture is a contract projection for the evaluator. It has no publication receipt or authenticated banking mandate. It does not calculate risk, traverse a portfolio or attest a real provider. [Fixture](../../libraries/karabakom-discovery/src/test/resources/banking-contracts.ttl) · [Executable contract test](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/ContractCompatibilityTest.java)

## 7. Native-only qualification

Native setup resolves the seven-module closure without sector dependencies. A dataset serves a current offering using a reference-only historical schema. The catalog rehearses missing and concealed bindings, REST/MCP/A2A descriptions and independent lease checks. Native SDK clients publish local descriptions. The native authority fixture uses a local item count.

## 8. Banking qualification

Banking setup resolves the selected FIBO/BIAN references and governed alignment edition. Published local loan, principal and currency assertions drive the contract checks. The banking mapping qualification uses real HTTPS issuer and publisher operations. The two additional local risk/collateral contract comparisons are component tests. Sections 12–17 identify the live banking proofs.

## 9. Insurance qualification

This installation tests four contracts with live published offering and binding revisions. The policy request uses a policy number, the coverage request a coverage code, the claim-status request a claim number, and the undertaking request a register identifier. The synthetic authority fixture attests the local claim-status result. The inventory includes FIBO and Insurance Register Ontology citations and enterprise-defined claim and coverage designations.

## 10. Manufacturing qualification

The consumer supplies a machine key or a lot number with its identifier meaning. The batch promises an ItemBatch. Its optional cargo field cannot guarantee a cargo result. Required ItemBatch and its Batch superclass are compatible. Item and the object property belongsToItemBatch are excluded. Supplying only the lot-number scheme leaves the required input meaning unknown. The same contract evaluator distinguishes individual observations, grouped records and elapsed aggregation windows.

## 11. Cross-domain qualification

The combined installation runs the insurance and manufacturing contract families against the same published store composition, with separate authorized consumers and provider identities. Its scoped authority fixture uses an equipment inquiry. A separate governed mapping rehearsal ran against the exact combined 0.1 composition. The full harness already exercised authority and duration there; its default mapping loop covered native, banking, manufacturing and insurance. The additional case checked pending, separately published approval, revocation and grouped historical reads. The combined fixture uses enterprise-local designations. Cross-domain projection checks exclude an ungranted sibling. The runtime dependency set and matching implementation are shared across all five installations.

| Installation | Issued authority ID | Compatible before / pending / published / invalidated |
|---|---|---|
| banking | c3bd24db-3663-4de7-8e03-8720586240eb | 0 / 0 / 1 / 0 |
| native | 57ea79a0-564b-4a71-ab11-90064f7ca1c7 | 0 / 0 / 1 / 0 |
| insurance | 77ffbccb-61dd-464b-a123-bdc78ed42788 | 0 / 0 / 1 / 0 |
| manufacturing | c3aba2e7-f1ca-4954-9bff-ed457a4f57f0 | 0 / 0 / 1 / 0 |
| cross-domain | 4fc3c05e-a0aa-42a4-8bae-1c3a1440b0cd | 0 / 0 / 1 / 0 |

The full packaged log contains 24 additional live sector queries across the individual and combined installations. Every positive asserts ACTIVE and the exact binding revision. The original catalogs also exercise access to semantic descriptions with unavailable bindings.

## 12. Canonical fourth-provider proof

The external Python consumer receives a Discovery origin, structured request and trust/credential configuration. It learns the endpoint, method, route and field selectors from compatible rows. Three providers appear initially. After the fourth provider submits its description, an independent registry operator validates, approves and publishes it, then the provider registers its live instance. The same consumer and request discover four. The restricted consumer sees exactly its original three. The new binding and contract identify the fourth provider; its address differs from all original addresses. A separate provider bearer credential authorizes the direct HTTPS read, which returns synthetic value **120.5**. [Consumer](../../tests/packaging/discovery/consumer.py) · [Lifecycle assertions](../../tests/packaging/discovery/qualify.py)

Fresh snapshot before enrollment `f6cdd0e9-5caa-4aed-ad24-7ede85944baa`, after enrollment `1568d131-d178-4f7b-bb09-dc34b330e96b`. The request SHA-256 was `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`.

## 13. Banking gold-set results

The five published active candidates represent operational outstanding loan principal, original principal, historical closing, generic account balance and a customer-key alternative. Exactly one establishes the operational EUR principal contract with the requested loan identifier scheme. Separate controls alter purpose, field semantics and temporal basis without changing candidate registration. Authorization, policy, semantics, contract, binding and runtime are independent mandatory conditions.

## 14. Governed mapping qualification

Ordinary provider RDF can propose a mapping. The independent authenticated reviewer must have signed permission, local jurisdiction, eligible scope and visible dependencies. Publication records the immutable receipt digest, revision, direction, context and issuer. Pending, rejected, expired, wrong-scope and revoked evidence cannot establish a result. The concurrent read/revocation rehearsal prevents mixing witnesses from different snapshots. The F01 parameter and Data element tests pin ownership to the named contract and schema revision respectively. The BROADER control uses the parameter citation; no separate Data-element BROADER run is claimed.

Final banking selector observations (the same request within each lifecycle).

| Selector | Published decision | Compatible | Snapshot |
|---|---|---:|---|
| citation | APPROVED | 1 | 15840113-6c4a-4c78-a943-4b9ae93b527f |
| citation | REVOKED | 0 | c50cf4d3-6bd6-458c-a7eb-c395e1c501c1 |
| citation | REJECTED | 0 | d41b5602-4245-458b-b1d9-33270123085b |
| elementCitation | APPROVED | 1 | 40a94677-05e7-4888-ad22-f01c0682fd3a |
| elementCitation | REVOKED | 0 | 860f8740-014c-472c-9f21-6e0068178022 |
| broaderCitation | APPROVED | 0 | 1841f4d0-d1f3-425e-add4-c55765709f77 |
| broaderCitation | REVOKED | 0 | ff7d9002-f349-4516-8ef1-bce93f05ce82 |

## 15. Grouped and historical schema qualification

The compatible offering binds the required fields under one observation container. Its competitor splits them across two containers. The harness changes the member selector, schema or revision-owned element independently, and exercises historical membership on reload. Exact historical pins remain usable after the schema successor becomes current. The historical-membership rehearsal uses the administrative store API on already-published graphs. The supported JSON Pointer profile excludes independent nested collection joins. [Grouped checks](archive/historical-analysis-2026-12-12.zip "member: grouped-contract-compatibility-verification.md")

## 16. Aggregation-duration qualification

The edition-specific scalar and grouped searches compare seconds and nanoseconds. The same mandatory PT30M request selects B; PT60M and PT1H select C. Missing or unequal duration evidence on the guaranteed observation cannot become a positive through another field. The pinned duration survives reload. A duration says nothing about operational age, frequency of reporting or the dates covered by a delivery.

## 17. Governance and authority qualification

A provider declaration, a pending endorsement, a separately published endorsement and a targeted invalidation produce **0, 0, 1, 0** under the unchanged authority request in each installation. The banking adversarial case retains independently endorsed but purpose-incompatible and conflicting candidates. Effective eligibility depends on the actor, role, purpose, scope, policy edition, visible support and effective interval. The manufacturing and combined profiles use stable-resource scope. The other three use exact-revision scope. A successor cannot inherit an exact-predecessor mandate.

The HTTPS suite exercises provider denial, independent issuer/publisher identities, guessed or out-of-jurisdiction inspection, immutable digest mismatch, hidden issuer, idempotency, concurrent publication and targeted invalidation. The reactor covers transactional rollback, conflicting actors and hidden withdrawal. The bank archive checks changed grants and historical inspection. A request can explicitly require authenticated authority. A UsageConstraint operator demanding an arbitrary independent endorsement would require new modeling. [Authority lifecycle and source index](governance-authority-qualification-verification.md)

## 18. Security and confidentiality

The packaged clients and listeners use separate trust contexts. JWT signature, issuer, audience, expiry, signed machine scope and exact local grants gate the operation. Provider identity and resource ownership are separate checks. Independent read/write permissions protect private review and authority records. Returned evidence contains authorized identifiers and decisions. Raw JWTs, private keys, internal journals and lease generations have no place in a Discovery response. Registration, runtime and Discovery check bounded bodies, projections, candidate counts, concurrency, rate limits, output size and cooperative deadlines. The tests preserve fail-closed outcomes and exercise bounded request admission. [Provider security](../provider-security.md) · [Operational limits](../semantic-discovery.md) · [Hardening assessment](archive/historical-analysis-2026-12-12.zip "member: platform-hardening-verification.md")

## 19. Runtime registry and direct invocation boundaries

Setup applies and verifies the explicit installation lock. The engine resolves the selected local graphs. SDK enrollment and secure N-Quads submission yield a receipt. Independent validation and governed publication make immutable revision membership durable. Exact runtime registration makes a published binding operationally eligible. Search checks semantic and contractual requirements, effective mapping and policy, binding representation and current availability. The external client calls the chosen provider directly. The registry does not execute provider operations or transfer its own authorization to that endpoint. A restarted runtime has no live lease until re-enrollment. [Registration](../registration-api.md) · [Registry](../semantic-registry.md) · [SDK](../provider-sdk.md) · [Runtime](../runtime-registry.md)

## 20. Ontology edition integrity

The preceding native inventory has seven modules, 51 classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 triples. The current edition adds one datatype property and contains 823 triples. CompositionCheck and DurationEditionCheck inspect the packaged bytes and catalog resolution. Lock verification rejects composition disagreement. The duration-edition transfer compares original graphs, preserves provenance and historical decisions, and requires current-composition eligibility to be established independently.

All 13 measured transitions match the Step 22.7 pairs byte for byte.

| Profile | Previous composition SHA-256 | Current composition SHA-256 |
|---|---|---|
| karabakom.example | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` | `97ac0d71f462db5348acdc73d286c73459fc2fa38df6f90a5f430ad9e4025ad4` |
| financial | `a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036` | `a0ca089c1d144734e5fcb7a6737bea8cd7f4a5bd22c185b937820d7f8723f1ec` |
| bian | `7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304` | `a53cbe76442b6b430979c40402ab690b179e440ab02688400e82a144bbc6d593` |
| omg-classifiers | `08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494` | `dd8684d92f4d791b770564afe4d12eea1b984b6eb65f92cc4ea3b9ac92137a0e` |
| manufacturing | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` | `e8140655c06a2fca59b299521f8eca68915a6aad689eb33e2e90c9091995df04` |
| insurance | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` | `3f40172017fbdb2f03167ea25bfd9254673e791e7e732ada58058a849d4d94b4` |
| bfo | `0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455` | `f9f54c1e52b46adb4c4e1996b84300b6a1e2c4d8e96e69792f18ce41aece030c` |
| ssn | `84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab` | `dc343b3f26c783751c58e84a6544f6b4be39632686b093772448a5b090f1c39c` |
| saref | `20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186` | `4144413d9518dcdfa30cdaccb459da9cdd8e97b51668b589a046755a33c2c507` |
| iof | `eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6` | `731584dd7820b6409acbd578aec103eff09deb1e0cfdbb978957e0097d7dc5a5` |
| iro | `6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689` | `f401b8b3eb1445e1b2f0538c8a93ece2e05c5895bcf1aeb3ecc56ea440481b9a` |
| cross-domain | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` | `8f433f7a51678b96923cabae655fa47551116f4e3533f4caaee3dfb68359d609` |
| banking | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` | `e38775693365074a62268e18952c6ab9dde6abd1c722fddfb6845f00b4b85a43` |

OwlProbe, run separately for each packaged native closure using the retained catalogs and fixtureNative, reported 14 UseOfUndeclaredAnnotationProperty results for **each** of DL, EL, QL and RL in both editions. This retains the known OWLAPI interpretation of native annotations. No complete OWL 2 DL conformance verdict follows.

## 21. Persistence and recovery

The historical qualification uses copies of the five closed original installations from Step 18.3, verifies each exported archive digest, exercises direct logical reopen, restores into a fresh database and verifies the logical contents, application reads, receipt replay and isolated subsequent writes. These archives predate review and authority issuance. The current packaged fixture separately covers issued/published/revoked mappings, published/invalidated endorsements, content digests, snapshot memberships, historical schema owners, duration and issuer provenance across restart and restore.

| Original installation | Verified archive SHA-256 |
|---|---|
| karabakom.example | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| cross-domain | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

Current-bank restoration and mapping provenance witnesses from the same packaged build:

- `AUTHORITY_RESTORE authority-published 23a12bcdbdb1566341c07fffbc165324508106823acfbf4e1c069d06e0269106`
- `AUTHORITY_RESTORE authority-invalidated 04a6f21227c5270fe56c69feb717d496c1e1246cf4d03a43563ccbcdf587657b`
- `AUTHORITY_RESTORE authority-issuer-change 23a12bcdbdb1566341c07fffbc165324508106823acfbf4e1c069d06e0269106`
- `REVIEW_RECOVERY 96cb40b1713f025e74f54480d10d3b272d6f30c63922bcb63fb57cbc2ce65aca 8dc1af28-c620-492d-9220-dc2a16b92c42 restart, restored history, rollback and changed grants verified`

## 22. Performance observations

Windows 11 x64, 24 logical processors, Temurin 27.0.1.0.2, Maven 3.9.11 and CPython 3.14.10. Measurements are wall time on one workstation under concurrent qualification load. Each engine series opens and closes one engine three times in a fresh JVM; the timer excludes JVM launch and close. OS caches were not flushed.

| Engine | First open (ms) | Second (ms) | Third (ms) |
|---|---:|---:|---:|
| native | 326.149 | 34.843 | 36.213 |
| banking | 1916.470 | 1199.691 | 929.564 |

DiscoveryMeasurements uses 251 enterprise triples, 74 subjects and one lease. Each first-call observation is followed by five warm calls. The full dataset search uses the packaged DiscoveryCatalogCheck timer.

| Operation | First (ms) | Warm median (ms) |
|---|---:|---:|
| active subject projection | 18.360 | 5.620 |
| directional ontology comparison | 153.114 | 21.534 |
| contract fields | 4.318 | 0.155 |
| one eligible lease table probe | 1.396 | 0.009 |
| Full dataset search | 8.111 | 4.327 |

HTTPS samples below include authentication and request processing. They mix positive and negative requests and multiple snapshots. The samples are not a steady-state throughput benchmark.

| Fixture | Samples | Min (ms) | Median (ms) | Max (ms) |
|---|---:|---:|---:|---:|
| Governed mapping (three elapsed calls per observation) | 18 | 26.007 | 38.267 | 51.285 |
| Grouped historical HTTPS | 5 | 242.098 | 253.287 | 291.884 |
| Scalar duration HTTPS | 25 | 18.497 | 45.660 | 65.383 |
| Historical grouped duration | 10 | 185.924 | 277.566 | 372.980 |
| Authority HTTPS, mixed requests and profiles | 89 | 18.892 | 39.608 | 109.799 |
| Runtime HTTPS inspection | 15 | 14.559 | 19.565 | 27.096 |
| Governed scalar HTTPS | 4 | 51.266 | 56.343 | 70.810 |

A process observer sampled children of the final harness every 250 ms, recording process creation to observed exit. The following fresh JVM measurements include startup and source compilation. RegisterProvider includes authenticated SDK operations. RegistryCheck includes publication and its fixture assertions. StoreTransfer includes fresh logical restore. They do not isolate server transaction latency.

| Worker | Samples | Min (s) | Median (s) | Max (s) |
|---|---:|---:|---:|---:|
| RegisterProvider.java | 37 | 0.653 | 1.272 | 2.835 |
| RegistryCheck.java | 5 | 4.962 | 10.599 | 15.402 |
| StoreTransfer.java | 8 | 1.387 | 1.721 | 1.852 |

The five persistence profiles also record fresh-process create/reopen observations in PERSIST lines. The historical restore and reopened mapping search include separate verification calls. No latency threshold or production capacity claim was part of this acceptance.

Fresh-JVM reopen wall times in milliseconds (one run per persistent fixture): karabakom.example 1860, manufacturing 2578, insurance 5105, cross-domain 5986, banking 5895. The 100-iteration grouped-duration evaluator recorded `GROUP_DURATION_EVALUATOR snapshot=5fb4fd2c-ae6e-4a52-8481-33378d83cdd7 n=100 medianNs=251700 p95Ns=870300`.

## 23. Dependency and security assessment

All 35 external Discovery runtime JAR names and SHA-256 digests, derived from the verified Surefire classpath excluding project and test dependencies, match the retained Step 22.6 runtime manifest used by Step 22.7. The closure includes Apache Jena/TDB2 6.3.0, libthrift 0.25.0 and Nimbus JOSE + JWT 10.9.1. On 3 December 2026 the OSV Maven batch query for the same 35 coordinates returned 35 results with zero indexed matches. This lookup excludes the host, JDK, deployment-added agents, unindexed findings and later disclosures. Earlier vendor findings and their reachability assessments remain available. [Approved assessment scope](archive/historical-analysis-2026-12-12.zip "member: platform-hardening-verification.md") · [Coordinate assessment](archive/historical-analysis-2026-12-12.zip "member: aggregation-duration-verification.md")

## 24. Code Hygiene & Documentation Maintenance

The changes add synthetic contract evidence and a packaged sector qualification, and correct the composition selection of the supplemental combined mapping rehearsal, using the existing evaluator, archived publication, signed fixture credentials and disposable HTTPS listener. The original registration and runtime fixtures remain in use. The README roadmap, architecture/Discovery guide, installation instructions, banking guide, competency register and OpenAPI operation description now document the qualified boundaries. Obsolete future-tense claims about live fourth-provider discovery, the gold set and missing banking contract fixtures were removed. The test additions require no production code, runtime dependency, public API or ontology changes.

Both whitespace checks passed. The repository-preservation portion of hygiene is BLOCKED by the raw index difference in section 26. No files or public helpers were removed. Shared registration, trust, lease and restore helpers have direct packaged callers. Both edition resources, licenses, notices, archived digests, historical FAIL records and ADRs remain required evidence. Python bytecode writes were disabled for verification. Maven regenerated ignored target directories. Logs and disposable evidence are outside the repository. This review covers the changed paths and their consumers. It does not certify the absence of all dead code across the repository.

## 25. Final Maven and packaged verification results

Commands ran from the repository root with JAVA_HOME set to the installed Temurin 27, its bin directory first on PATH and PYTHONDONTWRITEBYTECODE=1. The workspace default Java 21 was bypassed. Maven ran offline throughout.

| Actual command or tool | Outcome |
|---|---|
| `git status --porcelain=v2 --branch`, `git rev-parse HEAD`, index and path SHA-256, Surefire XML class/name extraction | Clean entry state, exact historical test manifest, protected bytes captured before clean. |
| `mvn -o -B -pl libraries/karabakom-discovery -am "-Dtest=ContractCompatibilityTest#customerRiskAndPledgedCollateralRequireTheirOwnSubjectAndScheme" "-Dsurefire.failIfNoSpecifiedTests=false" test` | New banking comparison passed. |
| `mvn -o -B clean verify` | BUILD SUCCESS in 2:24. All 659 distinct tests passed, including every one of the original 658. Zero failures, errors or skips. |
| `python -X utf8 tests/packaging/verify.py`, preliminary execution | Stopped at the added manufacturing batch positive. The fixture supplied a lot-number scheme but omitted the mandatory identifier meaning. The response recorded INPUT_MEANING_UNKNOWN. |
| Standalone manufacturing HTTPS check against the exported registry fixture | Reproduced the missing input and then verified the complete request, a live exact binding, positive superclass and negative class, property and optional cargo. `sector.log` records the corrected run of `python -X utf8 tests/packaging/discovery/sector_contracts.py <fixture> <archive> manufacturing`. |
| `python -X utf8 tests/packaging/verify.py`, final execution | Exit 0. Includes the original independent Discovery harness and the final supplementary sector consumer. No standalone repeat of the full Discovery harness. |
| `python -X utf8 tests/packaging/verify-upgrade.py qualify . <originals> <archives>` | Exit 0. Both directories are under `%TEMP%/karabakom-183-2qjj8n27`. An independent recovery run completed after the first packaged attempt. Final recovery repeated the five checks after the successful complete harness. The 316 original files matched their pre-final-recovery SHA-256 manifest. |
| `java -cp <hermit/cp> tests/reasoning/OwlProbe.java <edition-fixture> <edition-resources> fixtureNative profiles` | Two successful runs on previous and new packaged resources. The classpath comes from the Step 8 tool and the catalogs from the retained Step 22.6 qualification. |
| `java -cp <native-classpath> tests/packaging/DiscoveryMeasurements.java <fresh-directory>`; `java -Xmx3g -cp <packaged-classpath> EngineOpenTiming.java native` and `banking` | Successful cold/warm timing observations. Source launcher retained in the evidence directory. |
| Supplemental call to the existing `qualify.run(work, native_review=True, sector="cross-domain")` in a fresh temporary directory | An initial call exposed a fixture selector that chose native-only for this combination. Its results received no combined credit. The corrected setup explicitly selects the combined domains for this case. The unchanged default harness scenarios select the same installations as before. The isolated final call asserts the complete combined lock digest, historical grouping, positive review and revocation. |
| PyYAML comparison of OpenAPI against HEAD and six JSON Schema request controls | Only the search operation description changed. Valid requests, protocol errors, undeclared caller attributes and required authority field combinations yielded the expected validations. |
| SHA-256 of third-party Discovery JARs, OSV Maven querybatch, comparison of the two edition lists and protected path manifests | All 35 dependency JARs, 13 transitions and 400 protected content fingerprints matched. The remaining entry, the raw Git index, differed. All 22 packaged reactor JARs retained their frozen hashes across both attempts and recovery. |
| `git diff --check` and `git diff --cached --check` | Both exited 0. Git printed line-ending conversion notices. |

Only qualification drivers and documentation changed after the reactor completed. The production implementation, tested banking fixture and Java artifacts used by the final packaged processes came from that reactor. The first failed packaged attempt is retained. The final regression and packaged checks did not rebuild or replace any loaded JAR.

| Evidence artifact in the local evidence directory | SHA-256 |
|---|---|
| entry-tests.json | `9f9be7d9b144cbf04786a4ecc80a05e60ae133d74bdffbf47dea9dda5a66a859` |
| final-tests.json | `125553a737de1c7c71e37c10448ac40b4857bafc0e0b3d52c5dcdb3699bfe877` |
| entry.json | `603d39cfe53742ff3a6bcd6281fa9bef6ed90f80d1111a45ea04df4c4a03862a` |
| build.json | `1abc31909c0ec0eafb5249bc14c7ca2ddf28e1212aabe9fea4c6dd673ecabf17` |
| runtime.json | `29ad0eb3051a2794b483c2e6dd7c812efa28ea5cc41908a3403ac4cdb2e96d35` |
| osv.json | `988b2d9dcdc5f94b77add342d841fc5620a4a7b9b7cd1d1f253b2661105714cf` |
| openapi.json | `7fd289189531849e292154282586f04e6622b6e3fc694fea6d75f40bd8538628` |
| focus.log | `d4d7b47f2ffe291a9657bd7c7549805e2a093d989bfb0672c5696095f5200688` |
| reactor.log | `3c1c1add616e0ae38de424a321c95020a288b9ae92338574c4f7669c95abdb12` |
| packaged.log | `0772df1a971796ae5a8fadafba32fb13519fab8b182f0cffee4e5a7e3de39ad9` |
| sector.log | `73888b15aa0b6f911b2e244d59c1161872ed0ea951fd2957f81db261e86171ea` |
| cross-review.log | `2b5900547fca13e674845cbde89a2d89a67a4aeff06baf7cc19401625b84a05f` |
| combined-mapping.log | `f9ec5cd1d0f6040edcceb7f15e6102ab06587f192f8c19445e09f1b49c93f732` |
| final-packaged.log | `1ea8201b4488633c0f27706a59c3ea255a97fa5bbd4d91e4c854901346ffd38b` |
| recovery.log | `a47e6e6b8e1e93ffde6bf057c46022965c7fa4f936c4f0b74c82b4911937e41a` |
| final-recovery.log | `29c97aa5bee03c9c526bffdded7077522a76393f6ff2bc80a1ad1f2da91519af` |
| legacy-source.json | `21f88893dbeb9df3f16260906a6223555a7517e73b02034473d9c729785a6f24` |
| index-evidence.json | `9ac877f95f36e156eba5746b38defc7f667a7e51311ceaab9f9e07ea7f3016b4` |
| owl-new.log | `922577b9438848ebc6fb8d284eb6fbe303bfaa03e39f9a5f1cc0be1bde3a0406` |
| owl-previous.log | `0c515555cf921af506f6027134aba8dc33587b57e0313cf2d5cd83a98d04e1df` |
| measurements.log | `0f0832245d36e383980e1af9bfde12167210cb2bae8417182a902f70c325fbbd` |
| process-timings.json | `00be0b24c4eeeb69620b48a596f6fbbc89c7d724994c3208221f5c1e8798cdce` |

The frozen Discovery JAR SHA-256 is `88d07756fd1e69876b84734a2b27c41994f6036ab50d61df4411eba909e02a2d`. The final source consists of the entry HEAD plus the unstaged paths in the source manifest. The report itself is excluded to avoid a self-referential digest. Manifest SHA-256: `52aba26a2f6389a41107cef8bfa04a6eaa09095a5d9b7b45f09de9678ce6c182`.

To reproduce the additional combined mapping check after the full harness, run this Python from the repository root with the same JAVA_HOME and PYTHONDONTWRITEBYTECODE=1.

```python
import json
from pathlib import Path
import sys
import tempfile

sys.path.insert(0, "tests/packaging/discovery")
from qualify import run

with tempfile.TemporaryDirectory() as directory:
    work = Path(directory)
    run(work, native_review=True, sector="cross-domain")
    lock = json.loads((work / "installation/karabakom.lock.json").read_text())
    assert lock["compositionIdentity"] == "d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74"
```

## 26. Remaining mandatory blockers

**BLOCKED — byte-for-byte Git index preservation.** Entry SHA-256 `92fd0d8ad13787435d8fc809fde5f58e6aa8bb6d0ab83dbf2b4dfb9480246d3e`; final SHA-256 `13be1d62bae327df4922adaf6b152b2ebc09d511904891dd5e1e797fd5f4c030`. All 768 stage-zero path, mode and blob entries compared equal to HEAD. The index file modification time observed during qualification was 07:09:53 local; later inspection confirmed the byte mismatch. The final index caches the new worktree modification time of RegistrationCheck.java after the preliminary driver edit was replaced by the standalone sector consumer and the original driver bytes restored. Some Git inspections ran with default optional-lock behavior. The process that refreshed the index was not independently identified. No staging, reset or index repair was attempted. This is a repository-preservation failure. The evidence identifies no business-model or runtime architecture change needed.

For the next acceptance attempt, establish a new entry manifest in a checkout isolated from background index refresh, use read-only Git inspection with optional locks disabled throughout, and compare the raw index after every Git inspection as well as at exit. Keep this failure record. Re-baselining this attempt would lose the required entry comparison.

## 27. Accepted limitations

Manual publication approval is the default. Automatic approval covers the existing narrow application addition. Static YAML grants have administrative scaling limits. Terminal receipts consume inbox capacity. Providers own heartbeat scheduling. TDB2 requires one owner. A lease is an observation of registration. SHACL focus-node coverage and real provider payload conformance require separate evidence. Insurance vocabulary coverage is partial. Real enterprise assertions, actual observation age and source truth remain the responsibility of the data owner.

## 28. Future technical and architectural work

A governed distribution model would need a distribution identity, access offering, exact dataset revision, cutoff and coverage interval semantics. Production deployment needs independent qualification of issuer/key lifecycle, transport termination, continuous authorization and telemetry, capacity and disaster recovery. Enterprise IAM, policy execution, general migration, orchestration, MCP/A2A execution, actual LLM interoperability, CLI and Studio belong to separate decisions. None is inferred from this synthetic functional exercise.

## 29. Final milestone acceptance decision

FAIL — First functional Semantic Discovery milestone acceptance criteria remain unresolved.
