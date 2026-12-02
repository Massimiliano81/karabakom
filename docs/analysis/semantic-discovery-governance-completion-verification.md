# Step 22.2 implementation and verification

The first Semantic Discovery milestone remains open. Issuing a trusted semantic decision for an exact mapping revision remains the principal functional blocker. The qualification below distinguishes the current execution from the [Step 22.1 record](semantic-discovery-completion-verification.md) and [Step 22 record](semantic-discovery-verification.md).

## Repository and regression inventory

The initial checkout was main at c53c946c4355f53fd47ad26516dc47253fc3f3e9 with no staged changes. The accepted runtime work, discovery implementation, reactor, setup, persistence, security, SDK, registration, documentation and packaging changes spanned tracked and untracked paths. HEAD alone cannot reproduce that baseline. The Step 21 acceptance checkout and Step 22.1 logs were present outside the repository. The pre-clean Surefire inventory contained 639 class/name pairs across 45 XML reports. The root aggregates ontology and nine karabakom-* software libraries (engine, setup, persistence, security, registration, registry, runtime, discovery and provider-sdk).

## Admission, review and publication

Before editing, the independent banking harness reproduced the two distinct HTTP decisions. ProofDescription.java rendered the provider's N-Quads into the assertions graph. The first provider posted the bytes to /api/v1/registrations with registration version 1, the banking composition and idempotency key review-boundary. Intake returned 202. An independently authenticated operator then posted to the receipt's validate route and received 422 PROHIBITED_ASSERTION. The server reopened with the post-fourth-provider head intact.

The packet asserted map1 isVersionOf map with a directed EXACT relation from outstandingPrincipal to principalDue in the loanInquiry context. The claimReview subject asserted MappingReview, reviewedRevision map1, outcome APPROVED, reviewer namedReviewer, policy reviewPolicy, evidence claimedEvidence, reviewedAt, validFrom, validUntil and justification. SubmissionPolicy.parse admitted native classes and predicates. SemanticRegistry.transition separately restricted Mapping terms to descriptive proposals. RegistryJournal.approve binds a plan to a receipt, base, actor and publication policy. MappingCompatibility.inspect deliberately declines to promote RDF-declared approval.

RegistrationService.submit now checks the registry's descriptive Mapping vocabulary before creating the inbox packet. Both boundaries use SubmissionPolicy.requireMappingProposal. The parser remains able to decode historical bytes for authorized registry inspection and rejection. An exact authorized retry uses the original fingerprint and receipt before new admission. Old pending packets still encounter the publication prohibition. Resubmission uses a new key and preserves original evidence.

The original denial was at SemanticRegistry.java line 185 in the unmodified working tree. In the revised source, follow the shared mapping check from [RegistrationService.submit](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/RegistrationService.java) and [SemanticRegistry.transition](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) to [SubmissionPolicy.requireMappingProposal](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/SubmissionPolicy.java). The unsupported branch remains explicit in [MappingCompatibility.inspect](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/MappingCompatibility.java) and [MappingCompatibilityTest](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/MappingCompatibilityTest.java). The separately exercised publication path binds its approval to the plan in [Tdb2KnowledgeStore](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java).

### Outstanding trusted operation

The public Mapping vocabulary already describes the decision, reviewer, exact reviewed revision, evidence, policy, interval and targeted revocation. Private provenance must additionally bind the authenticated issuer and client, verified ownership, content digest, exact scope and effective administrative policy. No review operation, reviewer grant, durable trusted issuance record or positive mapping substitution was implemented here. Ordinary registry operators still have only their explicitly configured publication privileges.

For profiles admitting unreviewed proposals, the intended sequence is publication of the immutable proposal, independent review of its published bytes, then separately authorized publication of the decision and provenance in one existing store transaction. An installation selecting reviewed-publication would need a staged review tied to the immutable inbox digest and plan. Extending RegistryJournal requires a final authorization, policy and semantic head check under the writer. Retry keys need issuer- and operation-scoped fingerprints. Approval of a successor requires a new decision. Concurrent conflicts, revocation targeting, hidden evidence, independent restart and export/reload of trusted decisions require implementation and tests. An OpenAPI operation would prematurely advertise functionality.

### Minimum design for the outstanding review work

| Decision point | Required contract before implementation can qualify |
|---|---|
| Identity and permission | Authenticate with the existing verifier. Resolve the enabled reviewer by issuer and client, intersect token permission with local review permission for read, approve, reject or revoke. A machine reviewer is a valid principal. Identity recorded in RDF must derive from authentication |
| Jurisdiction and independence | Bind each local authorization to the exact stable mapping, immutable revision, owner, source and target including roles, context and policy. Resolve ownership from administrator facts. Reject the proposing principal and identities assigned to the owning provider. Distinct clients do not prove distinct employers |
| Content binding | Inspect the actual published definition and its endpoint/context dependencies in one read view. Compare the expected revision, composition, snapshot, content digest and policy. Bind the decision to those verified bytes. Never substitute the latest revision |
| Issuance and effect | Store an immutable, authenticated decision with server time, explicit rationale, supporting references and authorization provenance. While pending it cannot satisfy Discovery. A separately authorized publication transaction must bind the decision and review content, create published assertions and history, and recheck all preconditions. Inject failure after staging and prove rollback |
| Effective decision | Evaluate a specific revision, relation, direction, context and half-open validity interval. Preserve decisions and targeted revocations. Multiple unresolved effective decisions preclude an established substitution. Exact idempotent retries must preserve one decision. Under the proposed conservative rule, reevaluate reviewer enablement, exact jurisdiction and policy identity under the active startup policy. A grant removal or incompatible policy change prevents current use after restart and preserves historical validity. This offers no immediate upstream token revocation guarantee |
| Confidentiality and recovery | Project only independently granted reviewer, evidence, endpoints, policy and revision. Withheld conflict or withdrawal must prevent an unsafe positive result without revealing the concealed identity. Verify private issuance metadata, public assertions and prior snapshots after cold restore in a different process |
| External contract | A versioned TLS operation can accept an expected content digest, context, decision, reason, evidence and idempotency key. Use separate local and token permissions for review inspection, approval, rejection and revocation. A distinct authorized publisher still needs the applicable publication permission. Forbid caller-selected reviewer, timestamps and arbitrary RDF. Scope authorization precedes historical inspection. Reuse bounded request handling, rate limits and admission permits. The Provider SDK has no administrative review operation |

## Original acceptance matrix

The previous decision is scoped to the executed Step 22.1 fixtures. A retained positive result never awards credit for a missing mandatory path.

| Area | Previous | Current implementation and evidence boundary | Outstanding work and qualification |
|---|---|---|---|
| Consumer security | Verified | ResourceServer checks token, issuer-qualified enrollment, scopes and local grants | Retain bounded verdict. Production identity deployment is separate |
| Resource visibility | Partial | Grant-filtered projection and restricted banking client | Partial. Exercise shared contracts, cross-domain grants, hidden policies and trusted reviews before truncation |
| Candidate selection | Partial | The primary join uses an optional visible binding only for explicit includeUnbound catalog requests, with independent current offering pin checks | DiscoveryCatalogCheck independently exercised an offering with no binding and a second offering whose binding was withheld. Both appeared in the authorized semantic-only catalog, and neither exposed technical selectors. The operational path kept its binding and lease requirements. A catalog result can have insufficient binding evidence |
| Exact matching | Verified | Exact capability or requested slot meaning. Canonical banking request | Retain scoped verdict |
| Ontological reasoning | Partial | Directional engine matcher now also accepts offeredClass on available input occurrences. Two distinct oriented pairs per request | Full kind-mismatch and incomplete-citation test matrix outstanding |
| Qualified mapping | Blocked | Provider review assertions denied early. Direct designation and citation inspection | Blocked. Trusted issuance, publication and selector/role/owner witnesses required for F01 |
| Contract compatibility | Partial | Scalar occurrences allocated without reuse via deterministic augmenting paths. Fields compete for distinct witnesses | Partial. Correlated groups, nested selectors and full cardinality qualification outstanding |
| Context | Partial | Exact scheme, temporal basis, unit, datatype and pinned schema grain | Partial. Independent interval cannot be established from grain |
| Governance | Partial | UsageEligibility checks policy edition, purpose, validity, visible declarations and trusted local consumer attributes | Partial. Qualifier and trusted authority evidence below |
| Runtime availability | Partial | Active and absent results preserved. Closed lease store yields UNKNOWN in authorized catalog mode after independent semantic membership check. Operational mode propagates service shutdown | Scoped to the implemented in-memory backend |
| Snapshot consistency | Verified | Captured semantic UUID, lease pin checks and final head check | Verified previously within one store. Review publication race untested |
| Explainability | Partial | Allocation conditions identify slot and occurrence. Class match has a distinct code | Partial. Missing authenticated review, detailed input-class and correlated group provenance |
| Deterministic ordering | Partial | Mandatory protocol filter, then outcome category, preferredProtocol, offering, binding, asset | Explicit preference applies within existing categories only |
| HTTPS transport | Verified | Existing bounded listener, JWT and distinct provider connection | No deployment capacity claim |
| Native discovery | Verified | Sector-free catalog rehearsal with historical data and class witnesses | Bounded to exercised contracts |
| Banking discovery | Partial | Four-provider operational principal fixture, review packet and negative requests | The additional five-provider gold set publishes operational, original-principal, closing-principal, general balance and customer-key contracts. Independently approved mapping remains outstanding |
| Insurance discovery | Partial | Previously exercised policy, coverage, claim and undertaking contracts | Partial. Live per-scenario governance, grouping and operational evidence incomplete. Local designations remain necessary |
| Manufacturing discovery | Partial | Common evaluator, equipment and observation fixtures | Partial. Batch, supply chain, aggregation interval and grouped operational evidence incomplete |
| Combined-domain discovery | Verified | Same deployment supports explicitly granted manufacturing and insurance searches | Bounded. New review paths and broader cross-domain confidentiality unverified |
| Dataset discovery | Partial | Current dataset with exact pinned historical schema and Data element | Partial. Historical correlated groups outstanding. E02 coverage is separate |
| Protocol-independent representation | Verified | REST, MCP and A2A binding projection | Execution proof covers the generic REST GET/query/JSON adapter |
| Fourth provider | Verified | Fresh separately packaged HTTPS reproduction. Preassigned grants, pending exclusion, unchanged consumer, independent provider credential | Synthetic providers share a demonstration invocation realm |
| Independent packaged execution | Verified | Independent server, provider JVMs and deterministic Python consumer | No actual LLM or MCP/A2A execution |
| Platform integrity | Verified | All 336 tracked ontology paths compared byte for byte with retained Step 21 | Review recovery remains unqualified until issuance exists |

### Source and fixture index for the 24 decisions

The table identifies the component responsible for each contract and the next discriminating test where qualification is incomplete. Authentication, runtime and transport controls are administrative or operational contracts. They have no OWL term or SHACL profile of their own.

| Area | Source, vocabulary and profile | Fixture, gap classification and needed regression |
|---|---|---|
| Consumer security | ResourceServer, ProviderPolicy, strict setup parser | ResourceServerTest and packaged limited consumer. Production IdP is an external deployment qualification |
| Resource visibility | Tdb2KnowledgeStore.describe, PublishedDescription, TechnicalBinding; Core references and Governance aboutRevision | Withheld fourth provider and historical schema. Missing tests combining shared contracts, hidden inbound restrictions and trusted review history |
| Candidate selection | DiscoveryService.CANDIDATES, RuntimeRegistry.currentlyPublished; Asset role, Capability realization/contract, Interface binding | DiscoveryCatalogCheck. Explicitly authorized catalog consumers may opt in to an offering without a visible binding |
| Exact matching | ContractCompatibility.compare, Capability informationRole and identifierScheme | ContractCompatibilityTest, banking-registration.ttl. Existing affirmative behavior needs original requests retained |
| Ontological reasoning | DiscoveryService.compareClass, engine matcher, Core SemanticReference with CLASS kind | Native SoftwareSystem fixture. New input variance checks plus output checks. Missing complete discovery tests for wrong entity kind and ambiguous citations |
| Qualified mapping | SubmissionPolicy, SemanticRegistry.transition, RegistryJournal, MappingCompatibility; Mapping and Governance profiles | ProofDescription review and proposal variants. Missing trusted operation, publication support and evaluator logic. Test independently issued revision-bound decisions under concurrency, invalidation and restart |
| Contract compatibility | ContractCompatibility.allocateInputs and TechnicalBinding; Capability ContractParameter, DataElement, Interface correspondences | Repeated and alternative scalar allocation tested. Missing evaluator logic for group verification and contradictory/unknown multiplicities |
| Context compatibility | ContractCompatibility.DataPin and compare; Data and Capability profiles | machine-temperature.ttl. Individual observation and aggregate differ. Independent duration is a metamodel expressiveness gap |
| Governance evaluation | UsageEligibility, ResourceServer.discoveryGrant; GovernancePolicy, UsageConstraint, AuthorityAssertion | UsageEligibilityTest and banking gold set. Missing trusted issuance for independently verified authority and wider conflicting-authority cases |
| Runtime availability | MemoryRuntimeStore, RuntimeRegistry.lookup and DiscoveryService.availability | Closed backend and stale revisions in DiscoveryCatalogCheck. Deployment health and reachability are separate |
| Snapshot consistency | PublishedDescription, runtime snapshot qualification and final semantic head check | Concurrent writer in DiscoveryCatalogCheck. Missing review-revocation race test depends on publication support |
| Explainability | DiscoveryService.Candidate, ContractCompatibility.Condition, UsageEligibility.Decision; exact RDF subject pins | Missing explanations for effective mapping and complete group matches. Positive provenance requires real issuance |
| Deterministic ordering | DiscoveryService.search, TechnicalBinding.protocol; Interface REST/MCP/A2A | Packaged preference tests before one-result truncation and the restricted consumer. No semantic score assigned to a protocol |
| HTTPS transport | RegistrationHttp, DiscoveryHttp and ResourceServer | RegistrationCheck and independent client. Missing HTTPS review surface |
| Native discovery | Same engine and complete-native shapes; native sample contract | Native dataset and exact class searches in DiscoveryCatalogCheck. No sector dependency |
| Banking discovery | Same evaluator; banking alignment profile, FIBO/BIAN references and local designations | Governed five-provider operational gold set. Positive reviewed-mapping provider still blocked on trusted operation |
| Insurance discovery | Common evaluator, insurance installation; FIBO and Insurance Register Ontology citations | insurance-providers.ttl. Missing live evidence for all four meanings. Local claim/coverage names are a domain vocabulary coverage limitation |
| Manufacturing discovery | Common evaluator, manufacturing installation; IOF, SAREF and SOSA/SSN citations | manufacturing-providers.ttl and machine-temperature.ttl. Missing live batch and supply-chain acceptance, plus interval expressiveness |
| Combined-domain discovery | Common evaluator and issuer-qualified grants in one installed composition | Packaging cross-domain fixture. Missing broader cross-provider conflict and review confidentiality coverage |
| Dataset discovery | PublishedDescription.references, DataPin, Data describedBySchemaRevision and hasElement | Historical Data fixture. Missing grouped membership logic and negative tests with mis-correlated elements. E02 has a separate distribution identity gap |
| Protocol-independent representation | TechnicalBinding with Interface operation, selectors and container | Native REST/MCP/A2A fixture and independent REST client. MCP/A2A invocation is outside this proof |
| Fourth provider | ProviderClient, SemanticRegistry, RuntimeRegistry, DiscoveryService | qualify.py, SyntheticProvider.java and consumer.py. Exact preassigned grants, ephemeral routes and independent invocation realm |
| Packaged execution | Standalone launcher, JAR classpaths, independent Python client | verify.py and qualify.py. Authenticated review lifecycle requires its own separate-process qualification |
| Platform integrity | Setup composition manifests, engine native inventory, TDB2 cold transfer and restore | Thirteen installation identities, five historical store qualifications, byte comparison and Surefire identity multiset. No review recovery evidence yet |

## Expressiveness and scope decisions

**Aggregation interval.** The missing question is whether a guaranteed observation aggregates over a specified elapsed duration irrespective of the name of its grain. Data schema revisions carry observedSubject, observationGrain and temporalBasis. Contract timestamps and review validity bounds describe different facts. A citation of an external duration concept does not bind a quantitative interval to the exact schema revision. Keep AGGREGATION_INTERVAL_UNSUPPORTED for an independent interval request.

Proposed for separate architectural approval: one optional Data property on the exact observation schema revision for the elapsed aggregation window. Use a positive fixed elapsed duration (for example xsd:dayTimeDuration, compared by exact elapsed seconds). Exclude calendar months and years, sliding-window step, calendar boundaries and timezone assumptions. Grain identifies what one row represents, temporal basis identifies the time reference, and aggregation function needs its own explicit semantic declaration when the request depends on it. None determines the other two. SHACL should target only applicable schema revisions, allow at most one well-typed positive duration and reject unsupported precision. Missing duration leaves the comparison unknown.

A new ontology and shape edition would change packaged digests, distribution manifests, composition identities and installation locks. Keep historical editions and their import aliases resolvable. Qualify an explicit upgrade on copied stores, including restoration against the original lock. Existing revisions acquire no inferred interval. SDK authors would supply the typed value in successor revisions. Intake would need to admit its precise datatype, registry validation would check the new profile, and Discovery would need a version-compatible duration request and explicit witness. The native module can serve banking reporting windows, insurance aggregation periods, industrial telemetry and combinations without sector-specific rules. No public vocabulary was changed. **Separate approval is requested before implementing this extension.**

**Supported grouping versus missing expressiveness.** Interface ObservationContainer scopes relative selectors to one repeated observation. Capability minimum/maximum bounds apply to a contract slot, while the Data member bounds apply inside one schema observation. The accepted batch example has one collection-valued output slot and four relative fields. Evaluating the container, exact schema, member citations, bounds and scalar qualifiers together is missing evaluator logic. A requirement for nested repeated groups with independent identities and cross-level occurrence correlations is different. The Data specification explicitly defers it. The current model does not name a parent occurrence relationship between repeated groups. An extension would need revision-owned group definitions, parent membership, occurrence bounds, and a rule for the scope of each qualifier, with acyclic depth-bounded validation. Decide that requirement separately before changing Data or Interface. A nested technical selector string alone cannot supply logical membership. [Data semantics](../semantic-metamodel-data.md) and [Interface semantics](../semantic-metamodel-interface.md).

**Dataset distribution.** E02 asks which accessible distribution actually covers a requested month end. A dataset revision, schema, binding and endpoint describe logical content and access. Coverage requires an identified distribution linked to an exact dataset revision, an access offering and a governed coverage interval with explicit boundary semantics. Such an extension would require versioned Data and governance shapes, retained prior locks and revision-specific scope. Dataset discovery can verify structural access independently. The broader E02 coverage question remains open. B03 and B04 need enterprise assertions for customer risk and collateral. Neither warrants an invented ontology term.

| Governance requirement | Supported evidence | Gap |
|---|---|---|
| Purpose, exact policy edition, valid interval | Published UsageConstraint and exact revision pins | Existing supported evaluation |
| Consumer category and organization | Governance provides designations | Exact organization and consumer-category designations now come from restart-activated local consumer grants. An absent configured attribute or concealed qualifier leaves eligibility unresolved. A mismatch fails |
| Source authority | Named declaration, actor, purpose, role, scope, validity and withdrawal | Provider declaration has no independent authority attestation. Require trusted issuance for any positive verified-authority claim |
| Conflicts and unsupported conditions | Conservative outcomes | Tests of hidden/visible conflicts, competing scoped declarations and required evidence incomplete |

## Operational boundaries and hygiene

The accepted default remains manual publication approval. The automatic path is restricted to the four-statement application addition. Heartbeats are application-controlled, terminal receipts consume capacity and withdrawal requires a separately stored offering revision. SHACL focus coverage remains unmeasured. TDB2 requires one owner. A lease is an observation of registration, and invocation authorization belongs to the provider. No production capacity or customer deployment qualification follows.

The corrective changes replace the registry-local mapping vocabulary check with the same shared check, replace greedy input reuse detection with bounded allocation, and update the outdated HTTPS expectation and its fixture comment. Existing public constructors, receipt replay and the historical parser remain necessary. No dependency, ontology, module, database or historical report was removed. The historical FAIL reports retain SHA-256 b2088ec44b2670f11025f9e1574437a848808655d8f1556bb30ee92249c5b206 (Step 22) and 37761dd5aea951aa210f2c2fd238918801a474a5a1ecfc4e9c95228d95b86178 (Step 22.1).


## Verification evidence and remaining implementation dependencies

| Required behavior | Evidence source and fixture | Implementation or missing dependency |
|---|---|---|
| Propose and publish a mapping | Separate provider, operator and server over HTTPS. ProofDescription and qualify.py | Secure registration, plan validation, approval and publication of map1 succeeded in the banking installation. The same service declined substitution after publication. This establishes that publication before independent review is feasible for that profile |
| Review identity, jurisdiction, self-review denial, issuance and invalidation | ResourceServer, SemanticRegistry, RegistryJournal, MappingCompatibilityTest and Mapping/Governance profiles | Missing trusted governance operation and durable publication behavior. No independently authorized approval, rejection, revocation, conflict resolution, duplicate race, rollback or reviewer restart proof. No assurance of organizational separation can be claimed |
| Mapping source and target qualification | MappingEndpoint stableResource, resourceRevision, ownedElement, ownerRevision, endpointRole, designation and Core citation. Complete-native cross-module ownership constraints | Missing evaluator logic for role-qualified and owned-element selectors. Need exact selector on the request side as well as a verified owner relationship. Direct designation comparison cannot substitute for either |
| Mapping validity | Mapping review validity is expressed on MappingReview. Direction and relation belong to MappingRevision | Do not ascribe review validFrom/validUntil to the mapping revision without an applicable semantic definition. Effective review and policy context must be checked at one evaluation instant |
| Contract variance and allocation | DiscoveryCatalogCheck and ContractCompatibilityTest. Exact, narrower and reversed input classes with class-kind checks on the installed matcher; separate output comparison | Match conditions expose the assigned request index. Positive scalar assignment uses augmenting paths with at most 16 visited occurrences per search. Matched values can remain unused if no mandatory input needs them. Full maximum multiplicity and allocation under uncertain evidence still need qualification |
| Grouped fields | Capability parameter qualification, Interface container and correspondences, Data.hasElement; machine-temperature and grouped banking fixtures | Missing compatibility logic and tests for complete groups, unsupported or unknown members, repeated correlated members, nested selectors and group-level cardinality. A field in one group cannot stand in for a different group |
| Historical metadata | PublishedDescription separates active and reference-only facts, DiscoveryCatalogCheck exercises exact historical pins, head changes and successor exclusion | Missing mandatory grouped historical schema witness. Logical compatibility gives no basis to claim record coverage |
| Context and policy | UsageEligibility and UsageEligibilityTest. DataPin, temporalBasis, observationGrain and fixedUnit | Honor declared purpose, resource/revision, policy and validity. Do not equate issuer, publication operator or mapping reviewer with an independently attested business authority. Additional authority conflict and hidden scope coverage remains incomplete |
| Result ordering, binding and availability | DiscoveryCatalogCheck uses real lease store closure, visible and hidden bindings and three protocol preferences with a one-result bound | Operates on authorized tuples, preserves original stable identities and rejects stale pins. Unknown lease availability cannot establish an operational result. No proof of endpoint reachability |
| Domain cases and competency register | The original 30-question register and 18 inspections remain bounded. F01 needs trusted review issuance; E02 needs governed coverage. B03 and B04 need enterprise assertions | Missing semantic assertions and operational scenario coverage are distinct from missing vocabulary. No new insurance standard term, BIAN assertion or sector-specific evaluator added |
| Workload, recovery and performance | Existing request, triple, subject, result and cooperative deadline limits; augmented assignment and class pair bounds. Original four-provider consumer remains unchanged | No new storage format. No executed timings for review issuance, effective-review lookup, nested groups or positive mapping. Synthetic timings cannot qualify a customer deployment |


## Execution ledger

* Windows 11 amd64 with 24 logical processors and Temurin 27.0.1.0.2. The offline Maven clean reactor completed in 3:01 in a disposable copy of tracked and non-ignored working files. The Java, fixture, ontology and configuration files compared equal to the working tree after the build. Surefire recorded **640 tests, zero failures, zero errors and zero skips**. Multiset comparison preserved all 639 prior class/name identities and added the repeated-input allocation regression.
* The final workspace run of `mvn -o -B clean verify` also exited zero in 2:47. The workspace reports again contained all 639 baseline identities and one additional passing test.
* The standalone governed run returned three, three, four and three established active results, in 80.549, 53.441, 58.061 and 58.100 ms respectively. The third provider snapshot was 296c3aae-3157-4b40-9370-0d946fd6bb46 and the fourth-provider snapshot was af44c535-37fb-4256-a34c-6ea1af545cdb. The canonical request retained digest d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839. The deterministic client made the direct TLS call using independently provisioned credentials. It observed anonymous rejection and a successful authenticated result. The subsequent secure request carrying the purported MappingReview received 422 at intake. The legitimate proposal alone received 202 and its operator published it. Discovery continued to exclude the requested substitution.
* A fresh banking installation contained five independently registered and leased synthetic providers. One unchanged outstanding-principal request with a loan key, operational time basis and EUR output established only the current loan-principal contract. Four positive counterchecks identified the other providers by their actual offered contracts. Each established result had its corresponding active lease, binding and contract revision. Local organization and category were required on the compatible provider's policy. A second consumer with a different configured organization obtained no compatible result. This proof still lacks an independently reviewed mapping provider.
* The standalone packaged native catalog check passed the directional input and output class comparisons, one-result protocol preference checks, hidden binding projection, closed lease-store checks and historical dataset assertions. A full dataset search took 9.101 ms on the first observation and 6.739 ms at the five-call warm median. Repeating the catalog test with an additional genuinely unbound offering took 12.548 ms and 7.608 ms respectively. A separate count of the packaged seven native modules returned 51 OWL classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 triples.
* The offline discovery dependency tree matched the retained Step 22.1 tree in all 46 distinct compile/runtime coordinates across its reactor output. This comparison included project artifacts. Jena 6.3.0, libthrift 0.25.0 and Nimbus 10.9.1 remained resolved. No new dependency assessment was triggered. The prior 2026-12-01 OSV observation is limited to indexed Maven advisories.
* Both Git whitespace checks passed. The staged diff was empty. Scanning tracked and non-ignored filenames found no generated TDB2 Data directory, key, certificate or keystore path. This filename inspection does not certify every string in the repository. No commits, tags, branches, releases or remote writes were made.

The four original provider grants were preassigned before startup. The full demonstration consumer additionally received the explicit proposal resources so the unreviewed substitution test could inspect the actual published proposal. Review-only resources stayed withheld. The fourth-provider transition still used the same executable, request, provider-selection logic and direct TLS adapter. The ordinary SDK gained no administrative operation.

Both the complete packaged verification harness and the standalone governed HTTPS integration exited zero. The clean-copy harness completed all five installation scenarios, the unchanged four-provider rehearsal and the separate five-provider banking gold set. The additional genuinely binding-less catalog case was also executed in a separate packaged JVM. The historical qualification used the final reactor's packaged modules and exited zero for the five restored stores. These commands exercise the implemented paths. The original matrix records the outstanding functional requirements.

### Security evidence boundary

| Check | Result in this correction |
|---|---|
| Provider-authored semantic decision and caller-selected reviewer in RDF | HTTPS intake returned 422. The subsequent proposal's validation, approval and publication retained the expected base, verifying that the denial left the semantic head intact |
| Publication approval as substitution evidence | The authenticated operator published the provider's EXACT proposal. A consumer granted the proposal's resources could not obtain a compatible result through it |
| JWT review authentication, disabled reviewer, review token/local scope intersection, out-of-jurisdiction reviewer, self-review and unauthorized revocation | Unimplemented review surface. The intake denial cannot qualify these positive and negative paths |
| Wrong revision, relation, direction, context, review expiry and concealed mapping evidence | Existing component regressions retained. No positive end-to-end issuance, invalidation, duplicate race, rollback or recovery evidence |
| Input cardinality and allocation | Repeated occurrences, shortage and displacement of an earlier flexible allocation exercised in the reactor. Correlated independent groups remain open |
| Catalog exposure and protocol | Absent and hidden bindings projected without technical evidence. Local catalog denial exercised over HTTPS. REST remained mandatory when MCP was preferred. Seven OpenAPI schema cases checked valid and invalid request forms |
| Independent invocation | Deterministic consumer enforced its loopback origin restrictions, verified TLS and consumed field selectors from Discovery. Synthetic provider rejected anonymous requests. Redirect and invalid-bearer handling beyond previously exercised cases lack separate new adversarial evidence |

### Bounded measurement fixture

DiscoveryMeasurements.java ran on the same Windows 11 / Temurin host with 251 enterprise triples, 74 subjects and designations and one lease. Other qualification processes were active. The warm column is the median of five subsequent calls.

| Operation | First call (ms) | Warm median (ms) |
|---|---:|---:|
| Authorized active subject projection | 20.543 | 7.536 |
| Directional ontology comparison | 182.055 | 27.571 |
| Contract field evaluation | 5.096 | 0.607 |
| Eligible lease table probe | 2.208 | 0.017 |

The complete packaging harness measured the authorized inventory search and two simultaneous HTTPS requests in each installation. Results include TLS and authentication. The combined installation exercised the insurance request and independently granted domain catalogs.

| Installation | Investigator search (ms) | Concurrent requests admitted (of two) | Concurrent elapsed (ms) |
|---|---:|---:|---:|
| Native | 187.912 | 2 | 47.731 |
| Manufacturing | 94.917 | 2 | 42.735 |
| Insurance | 58.994 | 1 | 24.708 |
| Manufacturing and insurance | 194.587 | 2 | 47.428 |
| Banking | 49.987 | 1 | 27.055 |

The native duration gap also affects cross-domain use. Governance maximumAgeSeconds is a freshness requirement, SOSA phenomenonTime concerns an observation, and an external declaration of xsd:duration supplies a datatype. None is a schema revision's aggregation window. The proposed Data property needs its own revision-scoped SHACL constraint, exact comparison and authoring and admission tests. Existing requests using interval as an identifier must retain their meaning if a later request version accepts a typed duration.

### Resolved external dependencies

The 35 unique third-party coordinates in the offline reactor dependency comparison were unchanged. The retained OSV batch returned no indexed advisory identifiers for that closure on 2026-12-01. No new advisory applicability decision follows from the unchanged tree.

```text
com.apicatalog:titanium-jcs:jar:1.1.1:compile
com.apicatalog:titanium-json-ld:jar:1.7.0:compile
com.apicatalog:titanium-rdf-api:jar:1.0.0:compile
com.apicatalog:titanium-rdf-n-quads:jar:1.0.2:compile
com.github.andrewoma.dexx:collection:jar:0.7:compile
com.github.ben-manes.caffeine:caffeine:jar:3.3.1:compile
com.google.code.gson:gson:jar:2.15.0:compile
com.google.errorprone:error_prone_annotations:jar:2.50.0:compile
com.google.protobuf:protobuf-java:jar:4.36.2:compile
com.nimbusds:nimbus-jose-jwt:jar:10.9.1:compile
commons-codec:commons-codec:jar:1.23.0:compile
commons-io:commons-io:jar:2.22.0:compile
org.apache.commons:commons-collections4:jar:4.6.0:compile
org.apache.commons:commons-compress:jar:1.28.0:compile
org.apache.commons:commons-csv:jar:1.14.1:compile
org.apache.commons:commons-lang3:jar:3.22.0:compile
org.apache.jena:jena-arq:jar:6.3.0:compile
org.apache.jena:jena-base:jar:6.3.0:compile
org.apache.jena:jena-core:jar:6.3.0:compile
org.apache.jena:jena-dboe-base:jar:6.3.0:compile
org.apache.jena:jena-dboe-index:jar:6.3.0:compile
org.apache.jena:jena-dboe-storage:jar:6.3.0:compile
org.apache.jena:jena-dboe-trans-data:jar:6.3.0:compile
org.apache.jena:jena-dboe-transaction:jar:6.3.0:compile
org.apache.jena:jena-iri3986:jar:6.3.0:compile
org.apache.jena:jena-langtag:jar:6.3.0:compile
org.apache.jena:jena-shacl:jar:6.3.0:compile
org.apache.jena:jena-tdb2:jar:6.3.0:compile
org.apache.thrift:libthrift:jar:0.25.0:compile
org.glassfish:jakarta.json:jar:2.0.1:compile
org.jspecify:jspecify:jar:1.0.1:compile
org.roaringbitmap:RoaringBitmap:jar:1.6.29:compile
org.slf4j:jcl-over-slf4j:jar:2.0.20:compile
org.slf4j:slf4j-api:jar:2.0.20:compile
org.yaml:snakeyaml:jar:2.7:compile
```

### Packaged ontology identities

Both the inventory and the following digests matched the retained Step 22.1 packaging record.

| Installation | Documents | Graphs | Quads | Composition SHA-256 |
|---|---:|---:|---:|---|
| banking | 202 | 17 | 164985 | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` |
| bfo | 9 | 9 | 2209 | `0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455` |
| bian | 16 | 12 | 10266 | `7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304` |
| cross-domain | 204 | 19 | 168509 | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` |
| financial | 194 | 12 | 155484 | `a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036` |
| insurance | 195 | 13 | 155595 | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` |
| iof | 12 | 10 | 9026 | `eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6` |
| iro | 9 | 9 | 940 | `6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689` |
| karabakom.example | 8 | 8 | 829 | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` |
| manufacturing | 17 | 14 | 13743 | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` |
| omg-classifiers | 13 | 9 | 1364 | `08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494` |
| saref | 11 | 11 | 4733 | `20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186` |
| ssn | 10 | 9 | 1642 | `84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab` |

The historical store qualification ran against copies of the five closed installations and the original verified archives. All five direct logical comparisons returned zero. Verified reload, application reads, receipt replay and reopen completed in the qualification process. These stores predate trusted review issuance and cannot establish review recovery.

## Remaining qualification

Mandatory work still includes the trusted reviewer operation, exact jurisdiction and ownership checks, transactional publication of immutable review evidence, revision-specific invalidation and recovery, effective review and exact selector evaluation, complete correlated contract and historical schema evaluation, and the remaining governance and domain-specific adversarial evidence. The governed proposal and negative review tests establish only the boundary. They cannot qualify a positive F01 match. No review operation is advertised in OpenAPI. The aggregation-duration proposal requires a separate public vocabulary decision.

Additional business competencies, independent production health probes, production per-provider credential acquisition, execution of MCP or A2A operations, and actual LLM-based consumption are outside the executed demonstration. None substitutes for the missing mandatory review workflow. CLI and Studio were outside this correction.

FAIL — Mandatory Semantic Discovery acceptance criteria remain unresolved.
