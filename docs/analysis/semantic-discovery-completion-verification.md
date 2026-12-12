# Step 22.1 corrective verification

**Decision: the first functional milestone remains open.** The governed banking rehearsal established compatible contracts and exercised direct provider authorization. The accepted governance workflow still lacks an independently issued review of the exact directional mapping revision. The original [Step 22 failure record](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-verification.md") remains the historical decision.

## Starting point and acceptance gaps (items 1 and 2)

The checkout was `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9` with an empty index. Unstaged and untracked work already implemented Step 21 and the partial Step 22, including the runtime and discovery modules, reactor edits, security and setup changes, documentation and packaged verification sources. The accepted Step 21 was a working-tree baseline with 624 test identities. Before cleaning, the Surefire reports contained all 631 identities from the partial Step 22. No Git reference identifies the entire working-tree baseline.

The following matrix covers the 24 individual decisions in the original Step 22 report. The initial column describes the evidence available before this correction. The final column gives the outstanding work and its classification. The five installed scenario outcomes are recorded separately below.

| Original acceptance area | Initial evidence | Corrective implementation and regression evidence | Outstanding dependency or limit |
| --- | --- | --- | --- |
| Consumer security | JWT, issuer-qualified local enrollment, scope and permission tests | Same ResourceServer, exact grants, independent operator, consumer and provider principals in the HTTPS proof | No production identity-provider qualification |
| Resource visibility | Granted subjects, missing slot/operation and hidden sibling | Separate active and historical projections, concealed inbound policy markers, scoped mapping inspection and withheld fourth provider | Wider combinations of hidden declarations and shared resources need adversarial coverage |
| Candidate selection | Current asset-role, realization, contract and binding query | Same parameterized query also supports mandatory output search across independently owned capability IDs. Reference-only schemas have no path into candidate selection | Offerings without a binding have no tuple in this join |
| Exact semantic matching | Exact asserted capability | Exact input/output designations, datatype and contextual evidence on individual slots. Banking demonstration uses exact shared output semantics | No authoritative text or name similarity |
| Ontological reasoning | Native engine comparison | Packaged output subclass/superclass search with explicit class citation and positive minimum cardinality. Narrower required class excluded | Input class variance and complete derivation traces unsupported |
| Qualified mapping | Descriptive mapping inspection only | Explicit field revision/context pins, single-direction inspection, rejection, scope and validity tests | **Blocked by unsupported review issuance and publication.** F01 needs trusted review provenance. Selector coverage for revision-owned mapping endpoints is incomplete |
| Contract compatibility | Legacy same-slot observations | Typed outcomes, required input allocation, guaranteed output evidence, optional slot handling and technical correspondence checks | General multiplicities, grouped value interpretation and alternative input allocations are incomplete |
| Context compatibility | Exact scheme, temporal basis, datatype and unit | Exact schema grain, Data element, contextual conflict and missing-evidence tests | No metamodel quantity for an independent aggregation interval. Currency conversions and interval inference are unavailable |
| Governance evaluation | Published declarations, no usage decision | Exact purpose, active half-open interval, exact declared authority and policy edition checks, hidden and ambiguous declarations fail closed | Unsupported non-purpose policy qualifiers and independently verified source authority |
| Runtime availability | Exact read-only lease lookup | Real SDK leases on all four newly published providers. Reference-only offering with live lease suppressed in catalog rehearsal | Backend outage is a failed evaluation. No independently qualified unknown-backend response |
| Snapshot consistency | Detached read and final head check | Pinned historical Data definitions and real TDB2 head change during detached evaluation | Semantic and operational stores retain separate transactions |
| Explainability | Stable asserted and reasoner observations | Per-component outcomes, request field index, exact Data pins, authorized container metadata, usage and access declarations | No independently authenticated mapping proof to return |
| Deterministic ordering | Stable conditional tuples | Established before unresolved before incompatible, then exact offering, binding and asset identities. Original positions survive fourth-provider exclusion | No optional protocol preference ordering |
| HTTPS transport | Bounded POST and separate concurrency budget | Same server and resource verifier used by independent provider JVMs and consumer process | Cooperative deadlines and infrastructure-specific capacity |
| Native discovery | Conditional catalog | Native installed fixture, complete sample contract, historical dataset and output-class relation | Wider protocol and multiplicity scenarios remain partial |
| Banking discovery | Conditional principal lookup | Three then four established active principal contracts through governed SDK publication | Original amount, closing balance and generic balance distractors have no combined operational gold set |
| Insurance discovery | Conditional policy lookup | Same contract evaluator exercises policy, claim, coverage and undertaking fixtures with mismatched and missing requirements | Partial standardized vocabulary. Local citations remain explicit |
| Manufacturing discovery | Conditional equipment and field tests | Sample versus aggregate, machine versus batch scheme, exact unit, temporal basis and pinned grain | Not every industrial capability/request has an established live binding |
| Combined-domain discovery | Denied sibling domain request | Same API and explicitly scoped industrial and insurance catalog clients | Grant coverage is specific to the tested resources |
| Dataset discovery | No established historical Data pin | Bounded pinned-schema projection, slot citation and current dataset revision. Native packaged dataset proof | Logical Data references do not establish distribution coverage or contents. E02 remains open |
| Protocol-independent discovery | REST, MCP, A2A binding projection | Same technical inspection and explicit unsupported slots. Separate generic REST GET adapter executed | MCP/A2A execution outside this proof. Grouped invocation semantics remain incomplete |
| Fourth-provider integration | Direct snapshot-writer rehearsal | New SDK registration, independent plan approval and publication, active lease, unchanged HTTPS client, direct invocation | Exact fourth grant preassigned before startup |
| Independent packaging | Separate server and SDK provider | Separate packaged JVM classpaths, independent Python client, isolated TLS trust and provider bearer | Deterministic integration only |
| Platform integrity | 631 tests, 13 identities, five historical qualifications | Current build, byte comparisons, runtime closure and historical recovery below | Single-owner TDB2 and customer deployment limitations remain |

The Asset, Capability, Data, Interface, Governance, Core and Mapping SHACL profiles supply admission and conformance checks in the selected compositions. Discovery uses only facts present in the selected authorized view. The catalog rehearsal uses the accepted `machine-temperature.ttl` and `fourth-provider.ttl` fixtures, domain contract tests use `insurance-providers.ttl`, and the governed integration starts from `banking-registration.ttl`. Historical semantic inspection and governed publication have separate evidentiary roles.

## Components and evaluation (items 3 through 25)

| Item | Implementation, evidence and boundary |
| --- | --- |
| 3. Component reuse | DiscoveryService, TechnicalBinding and DiscoveryHttp remain in the existing discovery library. The setup parser, engine matcher, Tdb2KnowledgeStore, SemanticRegistry, ResourceServer, RuntimeRegistry, TLS listener and independent Provider SDK retain their roles. The reactor gained no library in this correction. |
| 4. Metamodel expressiveness | Seven modules already express exact versions, slots, dataset/schema/element pins, observation grain, directional mapping, policy editions, review declarations and repeated containers. The missing trusted reviewer is an issuance problem. Data has no separate aggregation-duration predicate. B03 and B04 need enterprise assertions, E02 needs distribution/coverage information, and insurance still needs local designations. No public vocabulary changed. |
| 5. Semantic compatibility | Established, conditional, insufficient evidence, unsupported and incompatible outcomes are distinct. A mandatory mismatch takes priority over an unresolved requirement. Legacy capability-only inventory stays conditional. Runtime availability is observed independently. |
| 6. Exact matching | An unambiguous realized capability or a witnessed mandatory output selects a tuple. Same-slot identity and exact local designations support established results. The PoC uses independent capability IDs and a common output designation. |
| 7. Reasoning | The server binds a class comparison to a visible, guaranteed output slot. In the packaged test a SoftwareSystem output establishes a DigitalAsset requirement. An Application requirement fails. The installed matcher checks both term kinds. No complete OWL proof tree is available. |
| 8. Directional mapping | MappingCompatibility inspects one explicit revision. Input comparison runs available-to-required, output comparison runs offered-to-requested. The implemented selector subset covers direct designations and citations. Accepted mapping inspection fixtures include richer owned-element and endpoint-role claims. No verified approved correspondence establishes substitution. |
| 9. Mapping security and evidence | MappingCompatibilityTest exercises reversed endpoints, RELATED, unreviewed/wrong revision, declined approval, expired validity, different context, hidden evidence and an untrusted approval declaration. SemanticRegistry.transition prohibits MappingReview, outcome, reviewedRevision and supporting issuance fields. RegistryJournal.approve binds the publication plan. It supplies no semantic review decision with an authenticated reviewer for an exact mapping revision. In a separate HTTPS negative test, a provider submitted a packet with a directional EXACT claim, context, dated review, named reviewer, policy and evidence. Intake returned 202. The independently authorized operator received 422 PROHIBITED_ASSERTION on validation. The final semantic head still matched the post-fourth-provider snapshot. F01 needs a distinct authorized issuance mechanism. |
| 10. Outcome model | Per-candidate semanticOutcome, contractAssessment, governance, bindingOutcome, availability and overall outcome are additive v1 response fields. The result budget covers compatible, conditional and rejected arrays together. |
| 11. Inputs | Every required scalar input needs a matching available field. Missing inputs and mismatching schemes have different codes. Optional provider inputs need no witness. Repeated inputs and ambiguous reuse stay unresolved. |
| 12. Outputs | Positive minimum cardinality establishes a guaranteed slot. The evaluator selects a complete semantic witness and prefers a representable equivalent. Explicitly unsupported required representations prevent established compatibility. An unrelated optional output leaves a valid match intact. |
| 13. Identifier schemes | Exact scheme and subject constraints distinguish machine and batch identifiers. The insurance tests exercise the policy, claim and other local key schemes. The banking invocation consumes a loan key. No identifier resolution occurs. |
| 14. Temporal | Exact operational, observation-time and window-end designations are compared on their own fields. An unknown temporal basis produces an explicit insufficient-evidence condition. |
| 15. Grain | Exact schema evidence distinguishes an individual machine observation from an hourly mean. An unknown grain remains unresolved. A separate interval request produces AGGREGATION_INTERVAL_UNSUPPORTED. |
| 16. Dataset | The current asset revision must be the requested dataset revision and explicitly pin the schema. The result carries authorized metadata. Synthetic operational values travel on the separate provider connection. |
| 17. Historical schema | PublishedDescription separates active candidate facts from snapshot reference membership. Definition probes use exact grant IDs inside one read transaction with one combined triple budget. No scan of historical snapshots is needed. |
| 18. Data element | Exact named-individual citation, schema membership and DataElement type are required. The unit test removes the element and withholds the schema grant. A similarly named successor cannot replace the requested pin. |
| 19. Usage policy | Purpose-only UsageConstraint evaluation needs a visible exact GovernancePolicy edition. A missing purpose stays open. A different purpose fails. Unsupported qualifiers stay unsupported. Explicit prohibition and an independent rule language have no evaluator. |
| 20. Governance | Applicable AuthorityAssertion, issuer, actor, purpose, scope, role, time and visible withdrawal are inspected for an explicitly requested declaration. Expired and ungranted evidence cannot establish it. ACLs remain authoritative for discovery access. |
| 21. Explanation | Slot evaluations include reason codes, outcome, index and applicable authorized Data pins. Technical fields retain their binding-owned container and record unknown projection. Typed policy evidence includes provider-side authentication declarations. |
| 22. Ordering | Within the grant-filtered tuples, overall result class precedes stable offering, binding and asset identity. A mandatory failure cannot acquire an established position. Visible truncation is explicit. |
| 23. Authorization and confidentiality | Issuer-qualified authentication, enabled consumer, signed scope, local discovery permission and exact grants are independently necessary. The fourth provider is invisible to the restricted consumer. A hidden inbound governance declaration yields no evidence identifier. |
| 24. Runtime | Exact provider/asset/offering/binding pins are checked against the trusted runtime lookup and current membership. Catalog access requires the explicit local option. A live lease records eligibility at observation time. |
| 25. Snapshot | Composition, snapshot and evaluation time travel in the response. Runtime pins and the final semantic head must agree with the captured view. The result may be stale immediately after response. |

## Domain and integration evidence (items 26 through 42)

| Item | Qualification |
| --- | --- |
| 26. Native | The sector-free TDB2 catalog test returns an established dataset access offering with exact grain, Data element, input scheme, temporal basis, datatype and unit. A separate catalog request exercises the sample contract through the HTTPS installation. |
| 27. Banking | The governed test requests outstanding principal for a loan key, operational time basis and EUR output. It supplies the existing banking edition's scheme reference. Changing the key to a customer key prevents establishment. Changing the output to original principal, account balance or historical closing also prevents establishment. These are negative requests against the live authorized fixture. Separate published distractor products remain an open scenario. |
| 28. Insurance | The common contract evaluator checks the four admitted policy, coverage, claim-status and undertaking contract fixtures. Missing keys and wrong output meanings fail. Local claim and coverage citations remain distinct from FIBO and Insurance Register Ontology citations. HTTPS composition evidence is recorded below. |
| 29. Manufacturing | The common evaluator distinguishes machine and batch keys, single-sample and window-end time, exact degree-Celsius representation and pinned observation grain. The HTTPS equipment scenario requests its published machine contract and exact production equipment citation. Supply-chain coverage remains an inspection scenario. |
| 30. Combined | The packaging controller assigns the original limited investigator scope plus two separately authorized domain catalog clients. Both use the same search route and evaluator. Each catalog client is scoped to its exact scenario resources. |
| 31. Initial onboarding | Three separate provider JVMs use the packaged SDK to submit prepared descriptions to the HTTPS registration API. An independent JWT-authenticated operator validates, approves and publishes each plan. Each provider obtains its own active lease. The consumer obtains three established live bindings. |
| 32. Fourth provider | Exact provider ownership and discovery grants for all four providers were configured before startup. The fourth registers after the first request. Its pending receipt does not change the first consumer response. Only after independent approval, publication and runtime registration does it enter the live result. |
| 33. Consumer identity | The same client executable, credential, trust roots, adapter and configuration are used before and after the fourth publication. The restricted consumer sees the original three rows and ordering. |
| 34. Request identity | The unchanged canonical demo request bytes have SHA-256 `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`. The documented request function produced the same digest. |
| 35. Previously unknown binding | The fourth JVM chooses an ephemeral TLS port and fresh route, input key and result selector. The externally returned tuple pins `urn:demo:fourth:contract1` and `urn:demo:fourth:binding1`. The controller checks that the endpoint differs from the original three. |
| 36. Direct invocation | The independent Python client reads the method, path, query parameter convention, field selectors, media type and provider access declaration from the response. It sends a harmless synthetic key and decodes the decimal 120.50 using the discovered JSON member. Full operation and selector names are unknown to the client before search. |
| 37. Provider authorization | Each call first makes an anonymous request and requires HTTP 401. A separately provisioned invocation bearer on a distinct trusted TLS connection then succeeds. The four synthetic providers share a demonstration invocation realm and bearer. Per-provider credential acquisition requires separate deployment qualification. Providers count unexpected credential-bearing requests and fail qualification if they receive one. Loopback-only destination checks exercise rejection of foreign origins, userinfo, HTTP and embedded query/path components. |
| 38. Server boundary | The production discovery module contains no HTTP client, endpoint probe or provider invocation path. Calls originate in the independent consumer process. Only lease registration and HTTPS discovery run against the Karabakom listener. |
| 39. Agent evidence | The guide includes an executable structured request and documents how to inspect compatibility before invocation. The demonstration exercises a deterministic consumer and one GET/query/JSON adapter. An actual LLM client and MCP/A2A execution remain untested. |
| 40. Negative semantic tests | Exact contract, Data pin and usage tests distinguish missing evidence, unsupported forms and incompatibility. Wrong grain, unknown temporal basis, optional unsupported slots, wrong or unreviewed mapping revision, expired review and unsupported policy qualifiers all have focused checks. |
| 41. Security tests | Preserved JWT, local resource authorization, hidden candidate, concurrency and HTTPS regressions. Added withheld policy, ambiguous declaration type, hidden historical pin and mapping evidence tests. Discovery has no registry write path. Provider-side authorization is independently enforced. |
| 42. Competency register | Preserved the original 30-question register and its 18 scoped semantic inspections. A01/A02/A03 and F01 have additional, narrower discovery evidence. The governed dynamic provider test closes the onboarding/invocation rehearsal. It does not answer every business question in the register. [Competency questions](../semantic-metamodel-competency-questions.md) |

## Integrity and operations (items 43 through 54)

| Item | Executed evidence and limitations |
| --- | --- |
| 43. Native inventory | The offline reactor retained the native metamodel regressions. An independent Jena count over the packaged RDF returned seven modules, 51 classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 triples. All 13 setup identities and their document, graph and quad counts matched the Step 21 delivery evidence. |
| 44. Third-party integrity | Byte-for-byte comparison of all 336 Git-tracked ontology paths against the retained Step 21 qualification checkout found zero differences. |
| 45. Historical storage | `verify-upgrade.py qualify` exited 0 for the five retained cold stores. It checks archive digests, copied/restored stores, logical comparison, application reads and historical receipt replay. Originals were preserved. |
| 46. Dependency assessment | Compared the old and current assembled discovery runtime dependency trees on 2026-12-01. The sets of Maven coordinates were identical, with 35 third-party coordinates, Jena 6.3.0, libthrift 0.25.0 and Nimbus 10.9.1. No dependency or override was introduced by this correction. The Step 22 OSV batch query on the same date found no indexed matches. The unchanged closure did not trigger a repeat query. This observation covers indexed Maven advisories. [Original assessment](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-verification.md") |
| 47. Hygiene | Reviewed the affected read view, classifier, transport, fixtures, role-separated clients, security policy reuse, documentation and reactor. Both Git diff whitespace checks exited 0. The installed Git line-ending policy produced conversion notices. |
| 48. Code and resources removed | Replaced the unconditional result classification and the old one-dimensional field observation path. Existing constructors and the public evaluate projection remain in use by tests and packaged measurements. No module, ontology, dependency or historical fixture was deleted. |
| 49. Obsolete documentation | Removed the active conditional-only description and obsolete future-only language about the discovery route. The historical failure report and historical architecture decisions retain their original meaning. |
| 50. Active documentation | Updated the root roadmap, discovery guide, OpenAPI request/response definitions, deployment, combined-domain and competency documentation. The documented request is executable. [Discovery guide](../semantic-discovery.md) and [OpenAPI](../discovery-v1.yaml) |
| 51. Existing work | Original checkout, staged state, historical report and retained archives were preserved. The historical Step 22 report retained SHA-256 `b2088ec44b2670f11025f9e1574437a848808655d8f1556bb30ee92249c5b206`. No commit, branch, tag, release or remote write was created. |
| 52. Complete Maven regression | Windows 11 amd64, Eclipse Adoptium Temurin 27.0.1.0.2+1. The final `mvn -o -B clean verify` exited 0 in 02:28 min. Surefire recorded **639 tests, zero failures, zero errors and zero skips**. Multiset comparison of class and test names retained all 631 original identities and added eight. |
| 53. Packaged verification | The complete harness outcome, separate governed rehearsal and exact installation identities are recorded below. All provider SDK clients use a separate classpath without server implementation classes. |
| 54. Remaining limitations | Independently authorized mapping reviews, richer mapping endpoints/contexts, general cardinality and grouped-value processing, complete business competency coverage and optional-preference ranking remain open. Manual approval is the default. Automatic approval remains limited to the four-statement application addition. Heartbeats remain application-controlled. Terminal receipts consume inbox capacity. Withdrawal needs a separately stored offering revision. SHACL focus-node coverage is unmeasured, insurance vocabulary is partial, TDB2 remains single-owner and production deployment needs separate qualification. |

### Bounded measurement run

On Windows 11 with Temurin 27 and 24 logical processors, the native measurement fixture contained 251 enterprise triples, 74 subjects/designations and one lease. First-call and warm median timings (five subsequent calls) came from the packaged `DiscoveryMeasurements.java` launcher. Other verification processes were active.

| Operation | First, ms | Warm median, ms |
| --- | ---: | ---: |
| Active and pinned reference projection | 12.413 | 5.076 |
| Directional class comparison | 112.937 | 21.472 |
| Same-slot contract evaluation | 4.349 | 0.286 |
| One eligible lease table probe | 0.872 | 0.009 |

A separate six-call packaged run of full dataset search took 11.720 ms on its first call and 4.843 ms at the warm median. It included candidate selection, field and Data resolution, policy evaluation, technical projection, lease verification and head recheck. Isolated candidate-join and positive mapping timings remain unmeasured. The request and response budgets, 256 authorized subject limit, candidate evaluation cap and cooperative deadlines apply equally to established and conditional searches. Truncation affects only the authorized ordered result. These measurements do not qualify production capacity.

### Reproduction and scope of evidence

From the repository root with Temurin 27 in `JAVA_HOME` and the accepted offline Maven cache:

```text
mvn -o -B clean verify
python tests/packaging/verify.py
```

The packaged harness includes the governed integration. To repeat that integration alone, run `python tests/packaging/discovery/qualify.py`. The historical recovery command is `python tests/packaging/verify-upgrade.py qualify . <retained-installations> <verified-archives>`. It operates on copies.

In the schema-checked governed run, the three-provider snapshot was `68420592-e355-4a03-8abe-7ac33da0ed8f`. After the fourth publication it was `a38cb5af-59c9-4c0a-bf83-3abed9834cc4`. Composition and request bytes stayed constant. The executable documentation request had the same digest. The successful candidate projections and the five negative request/response exchanges were checked against the OpenAPI schemas. The previous snapshot could be read after closing the server. An earlier packaging attempt observed a connection close before response headers during an insurance read. The read-only test client now permits one fresh TLS connection on EOF and still requires the expected application status.

[Governed onboarding and HTTPS proof](../../tests/packaging/discovery/qualify.py), [independent direct client](../../tests/packaging/discovery/consumer.py), [schema and concurrency rehearsal](../../tests/packaging/DiscoveryCatalogCheck.java), [contract tests](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/ContractCompatibilityTest.java), [mapping review inspection](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/MappingCompatibility.java), and [registry publication restrictions](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java).

### Complete packaging result

The complete `python tests/packaging/verify.py` run exited 0. Both apply/verify orders matched all 13 prior installation identities. All five persistence cases completed their export, restore, verification and reopen paths. The native installation uses the karabakom.example recipe. The cross-domain installation combines manufacturing and insurance. The table gives first authorized inventory-search latency over HTTPS, and the number of admitted requests in the concurrent pair. A request exceeding the concurrent handler budget received 429. Timing includes TLS and authentication.

| Installation | Composition SHA-256 | First HTTPS read, ms | Concurrent requests admitted (of 2) |
| --- | --- | ---: | ---: |
| karabakom.example | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` | 112.256 | 1 |
| manufacturing | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` | 69.107 | 1 |
| insurance | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` | 62.949 | 1 |
| cross-domain | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` | 117.685 | 1 |
| banking | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` | 40.798 | 2 |

In the final governed banking run, HTTPS discovery took 72.074, 62.278, 78.604, 53.913 ms for the initial three providers, the still-pending fourth, all four live providers and the restricted consumer respectively. Measurements end before direct invocation. The original three offered tuples were identical across the authorized views.

## Reassessment of original acceptance criteria (item 55)

“Verified” is limited to the requirement named in the row. A partial or blocked mandatory requirement keeps the milestone open.

| Criterion | Decision | Scope |
| --- | --- | --- |
| Consumer security | Verified | Independent consumer, issuer-qualified JWT, scope, local permission, enabled status and finite explicit grants |
| Resource visibility | Partial | Hidden fourth provider, historical Data and mapping evidence cases passed. Exhaustive projections under conflicting policies remain open |
| Candidate selection | Partial | Exact current membership, pending receipt, withdrawn live pin and historical exclusion verified. The query requires a binding |
| Exact semantic matching | Verified | Asserted capability or same-slot output designation, with exact grouped request criteria |
| Ontological reasoning | Partial | Successful output superclass and inverse failure verified. Discovery has no general input-class comparison |
| Qualified mapping | **Blocked** | Independently authorized registry validation rejects provider-authored review outcomes. No authenticated semantic review can establish positive substitution |
| Contract compatibility | Partial | Scalar mandatory inputs/outputs, unknowns, optional/unsupported distinctions and exact pin evidence verified. Complex multiplicities and group evaluation remain incomplete |
| Context compatibility | Partial | Exact identifier, unit, datatype, temporal and grain evidence verified. Independent aggregation-interval satisfaction unsupported |
| Governance evaluation | Partial | Purpose-only restrictions, declarations, validity, missing evidence and mixed-role denial verified. Additional mandatory qualifiers stay unresolved |
| Runtime availability | Partial | Real leases and obsolete-pin suppression verified. Explicit unknown-backend result remains open |
| Snapshot consistency | Verified | Concurrent head change rejected and exact pinned definitions resolve in one semantic view |
| Explainability | Partial | Inspectable contract, governance, class and technical projections verified. Authenticated positive mapping evidence unavailable |
| Deterministic ordering | Partial | Group order and exact stable tie-breaks verified. Optional protocol preferences are not represented |
| HTTPS transport | Verified | Independent processes use TLS, JWT and bounded JSON. Concurrent admission and rejection are tested |
| Native discovery | Verified | Sector-free established sample, class and dataset results |
| Banking discovery | Partial | Governed loan-principal search and counterqueries passed. Wider published distractor and mapping scenarios remain open |
| Insurance discovery | Partial | Established policy search and four contract families verified. Full live workflow coverage for each meaning remains open |
| Manufacturing discovery | Partial | Established equipment, sample/aggregate and exact grain evidence verified. Full industrial scenario coverage remains open |
| Combined-domain discovery | Verified | Independently granted insurance and manufacturing clients obtain established domain results through the same deployment |
| Dataset discovery | Partial | Current dataset with historical schema, exact Data element, successor exclusion and hidden projection verified. Grouped historical distribution coverage remains open |
| Protocol-independent discovery | Verified for representation | Shared REST, MCP and A2A binding model, protocol filtering and unsupported fields. The independent execution adapter covers REST only |
| Fourth-provider integration | Verified | Three to four through SDK admission, independent governed publication, active leases, unchanged request and direct invocation |
| Independent packaged execution | Verified for the exercised paths | Separate server and provider JVMs and independent deterministic consumer over actual HTTPS |
| Platform integrity | Verified for the tested baseline | Test identities, ontology bytes, installation digests, retained stores, SDK independence and runtime dependency closure checked |

## First functional milestone (item 56)

The implementation has a governed, reproducible discovery-to-invocation path and establishes compatible results when the supported mandatory evidence is present. Independently reviewed directional substitution and the other partial mandatory areas in the matrix prevent milestone acceptance.

FAIL — Mandatory Semantic Discovery acceptance criteria remain unresolved.
