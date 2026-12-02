# Step 22 implementation and acceptance report

**Decision: incomplete.** The operational service returns authorized conditional results. Established business compatibility, qualified mapping applicability, and the executable fourth-provider discovery and direct invocation milestone remain open.

## Repository, reuse and contracts

| Item | Implementation and evidence |
| --- | --- |
| 1. Initial repository | Branch `main`, HEAD `c53c946c4355f53fd47ad26516dc47253fc3f3e9`, empty index. Step 21 was present in the dirty working tree. Changes included the reactor, setup, persistence, security, registration, SDK, docs, IDE metadata and packaged harness. The runtime library, membership projection, runtime policy, verification record and runtime harness sources were untracked. Saved pre-clean Surefire reports contained all 624 identities. |
| 2. Component reuse | Installation supplies the verified ontology and strict YAML parser. Persistence owns the active membership and TDB2 transaction. Discovery uses a bounded RDF projection and ARQ parameter binding. The installed semantic engine supplies the directional class matcher. ResourceServer authenticates. Registry and runtime verify publication and leases. RegistrationHttp owns the TLS listener. |
| 3. Semantic and competency audit | Seven native modules already describe resources and pins, assets and roles, parameterized contracts, datasets and schemas, technical operations and correspondences, qualified mappings, and governance declarations. Descriptions alone do not decide caller compatibility. The accepted 30-question register records 3 verified, 13 partial, 9 future engine, 1 future platform, 3 missing and 1 out of scope, plus 18 narrower inspections. B03, B04 and E02 retain evidence gaps. Discovery does not close these questions. No new ontology term was needed for the implemented search. [Competency inventory](../semantic-metamodel-competency-questions.md) |
| 4. Architecture | The optional DiscoveryHttp launcher assembles the registration service, semantic registry, runtime registry and discovery service in one JVM. Trusted observation of expired leases no longer performs reclamation. |
| 5. Maven modules | Root, ontology aggregator, ten ontology artifacts, and nine software libraries. The new library is `libraries/karabakom-discovery`. Native ontology installation requires no sector dependency. |
| 6. Production dependencies | The direct dependency chain is discovery, runtime, registry and registration. Registration depends on persistence and security. Persistence depends on setup and Jena TDB2. Setup depends on engine. Security uses setup and Nimbus. The SDK remains an independent client artifact. [Reactor](../../pom.xml) |
| 7. Request | Versioned route accepts composition, exact enterprise capability, grouped inputs and outputs, supported protocols, optional required output class, catalog flag and result limit. Closed JSON grammar rejects executable text, unknown keys and duplicate fields. No operational values are required. |
| 8. Response | Identifies composition, snapshot and evaluation time. Conditional tuples include asset, provider, offering, contract and binding, realization evidence, scoped observations and availability. Truncation is explicit. Established results are unavailable. [OpenAPI](../discovery-v1.yaml) |
| 9. Consumer identity | Existing issuer and startup policy identify the authenticated client. The consumer may have a separate provider grant. A runtime instance ID and generation do not identify a consumer. |
| 10. Authorization | Same-verifier principal, token expiry, signed scope, enabled local consumer, local permission and exact resource grants. An additional administrator flag gates catalog mode. |
| 11. Disclosure boundary | Capability, role, asset, offering, contract and binding identify the authorized tuple. Independent grants protect operation, endpoint, correspondences and local slot metadata. Presence of an endpoint grant authorizes disclosure of its published literal address. The response omits replica lists, lease generations, JWTs and internal review data. |
| 12. Candidate selection | A read transaction copies only selected subjects from active named graphs. A fixed parameterized SELECT joins the descriptions. Stable owners, role membership, current revisions and pinned contract links are checked by runtime membership verification. Historical reference graphs, receipts and pending inbox state do not enter the query. |
| 13. Exact matching | The requested resource must be typed as a Capability. The offering must realize that exact resource unambiguously. This establishes realization identity only. |
| 14. Ontological reasoning | The optional output-class criterion uses the installed engine in ontology-only scope, validates term kinds and checks forward class compatibility. A directional Application/DigitalAsset comparison was executed on native storage. Independent HTTPS evidence of a reasoned output match remains outstanding. The service does not provide inverse input subsumption or a complete proof tree. |
| 15. Qualified mapping | **Open.** The service admits no positive mapping match. Existing review evidence has revision, direction, context and issuer semantics. The registry explicitly excludes issuance of review and validation evidence. The supplied review-authority fixture has an end date of 2026-11-22 and a withdrawal assertion. The historical witness requires temporal evaluation and independent trust. [Registry implementation](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) and [Authority fixture](../../libraries/karabakom-engine/src/test/resources/governance/banking.ttl) |
| 16. Enterprise-local designations | Local capability and slot URNs retain exact identity. Labels, domain names and fuzzy similarity do not supply equivalence. |
| 17. Input compatibility | Evaluates provider slots with positive minimum cardinality against available field descriptions. Handles identifier scheme, subject kind, meaning, datatype, unit and temporal basis. Repeated inputs and grouped qualifiers remain unresolved. |
| 18. Output compatibility | A guaranteed output requires a positive declared minimum and matching requested attributes on one slot. Per-slot evidence is partial. Citation alone does not establish a complete output contract. |
| 19. Identifier schemes | The synthetic machine and batch keys are distinct. Available customer or policy identifiers cannot satisfy a different exact scheme. The full requested banking and insurance negative suites remain outstanding. |
| 20. Temporal basis and grain | The industrial fixture distinguishes sample time and window end. Independent observation-grain evaluation from an exact Data schema pin is outstanding. |
| 21. Technical bindings | Inspects the exact operation, protocol, selector and endpoint under grants. Protocol filter uses REST, MCP and A2A. Unknown metadata stays absent; unsupported visible slots are explicit. No network request follows a returned address. |
| 22. Governance | Administrative consumer rights, verified ownership and current publication are enforced. Business usage, authority intervals, responsibility, review and validation eligibility are incomplete. Every candidate remains conditional. |
| 23. Runtime availability | Default requires an eligible unexpired lease. Explicit catalog access can return a separately verified tuple without a lease. An unavailable backend produces a failed evaluation. An active lease supplies no endpoint health or invocation guarantee. |
| 24. Snapshot consistency | Semantic reads carry a UUID. Runtime pins are validated against that same UUID and the head is checked again. A mismatch fails search. Runtime availability and semantic publication can change after the response. |
| 25. Ordering | The implemented conditional group sorts by offering revision, binding revision and asset revision after authorization and runtime filtering. Full semantic category and preference ordering remain open. |
| 26. Explanations | Evidence identifies the realization, exact contract and binding, field witnesses or limitations, and optional class comparison origin. No confidence score is produced. All five requested final compatibility outcomes are not yet exposed independently. |
| 27. HTTPS | `POST /api/v1/discovery/search` uses the existing direct TLS listener, verifier, transport rejection codes and workload budget. [Deployment](../platform-deployment.md) |
| 28. OpenAPI | Documents the actual conditional response, grammar, limits, authorization requirements and error statuses. [Specification](../discovery-v1.yaml) |
| 29. Configuration | `karabakom.discovery` contains version, enablement and workload limits. Consumer grants live in the security policy and activate on restart. The discovery options are separate from lock selection. |
| 30. Workload | Up to 256 exact grants, 8192 asserted projected triples, 256 candidate tuples, 16 input/output criteria, 32 results, two distinct class comparisons and 65536 serialized response bytes. One discovery handler by default, configurable up to two, with ten requests per minute. Deadlines are cooperative. Large stores and intermediate joins need deployment qualification. [Fields and limits](../semantic-discovery.md) |

## Scenarios, integrity and qualification

| Item | Result |
| --- | --- |
| 31. Native | Sector-free contract, read isolation and class-comparison tests passed. The transport fixture requests the published temperature capability. Full operational compatibility remains open. |
| 32. Banking | HTTPS returned the granted published banking binding and returned no row for a hidden sibling. Complete disambiguation among original, outstanding, closing and generic balance semantics is outstanding. |
| 33. Insurance | The transport fixture requests local policy information. Full coverage, claim-status and undertaking compatibility remains open. |
| 34. Manufacturing | Real accepted fixture used to compare machine input keys, temporal basis, datatype and unit. The transport fixture requests equipment information. Batch, supply-chain and grain acceptance remains open. |
| 35. Combined | The transport fixture on the manufacturing/insurance composition grants an insurance projection and queries an ungranted manufacturing capability. Independent business compatibility in both domains remains open. |
| 36. Dataset | Runtime accepts Dataset asset revisions. The discovery graph join can inspect such an offering, but dataset/schema/element pin resolution and an end-to-end dataset access scenario remain open. |
| 37. Protocols | Common operation and correspondence model with a protocol filter. A packaged catalog rehearsal distinguished all three protocols, selected REST, retained an explicitly unsupported output on the fourth binding, and marked truncation. Complete invocation contract qualification remains open. |
| 38. Mapping scenario | Existing inspection and historical evidence retained. No qualified mapping scenario establishes business compatibility through discovery. |
| 39. Fourth provider | Existing registry and runtime rehearsals publish and register a fourth provider. A separate trusted-writer rehearsal authenticated distinct providers, registered their real leases, and repeated the same operational request at three and four live providers. Existing result tuples and the restricted consumer projection were identical across heads. Governed fourth-provider publication followed by direct invocation through the discovered contract remains open. [Packaged catalog rehearsal](../../tests/packaging/DiscoveryCatalogCheck.java) |
| 40. Direct invocation | No demonstration consumer obtained a sufficient contract from discovery and invoked a separately secured synthetic provider. |
| 41. Agent evidence | The guide includes an offline request-construction example and conditional-result handling. No LLM-based client or production protocol adapter was tested. |
| 42. Adversarial security | Tests exercise unknown and disabled consumers, absent token scope or local permission, cross-verifier principals, absent authentication, unknown criteria, malformed and duplicate fields, query text and size/count bounds. Coverage of the entire requested adversarial inventory remains open. |
| 43. Unauthorized disclosure | A missing slot grant produces a redacted incomplete-contract result. An ungranted operation suppresses the technical projection. The packaged test compares visible and hidden capability searches. A fourth hidden provider left the narrow consumer's three ordered tuples unchanged. Broader adversarial verification across mappings, diagnostics and policy combinations remains open. |
| 44. Negative compatibility | Regression cases distinguish machine and batch identifier schemes, sample and aggregate temporal semantics, and missing witnesses. A complete incompatibility classifier and mapping negatives remain open. |
| 45. Performance | The table below records measured subsets. Qualified mapping evaluation and a standalone measurement of candidate-join and exact-realization cost remain open. |
| 46. Persistent isolation | A read remains detached while a successor snapshot moves its graph to historical references. The next current read is empty. Ontology comparison preserves the complete Snapshot object. |
| 47. Runtime isolation | A deterministic test crosses the exact lease deadline, observes no candidate, then reclaims the still-retained slot through explicit expiry. Search no longer mutates the lease table. |
| 48. Native ontology | All seven modules and their accepted native inventory are preserved. The packaging harness checks class, property and individual counts, 819 metamodel triples and composition identities. |
| 49. Third-party integrity | Compared all 336 tracked ontology paths byte-for-byte against the retained Step 21 qualification checkout. Zero differences. |
| 50. Dependencies and advisories | Inspected the offline assembled discovery runtime tree. Jena 6.3.0 and upstream libthrift 0.25.0 remain. On 2026-12-01 OSV querybatch returned 35 results with no matched advisories for the 35 third-party Maven coordinates. This observation covers indexed package-version advisories on that date. [OSV API](https://google.github.io/osv.dev/api/) |
| 51. Hygiene | Inspected the reactor and changed production, test, packaged consumer, configuration, and documentation paths. Both Git diff whitespace checks passed. |
| 52. Obsolete code | Removed the obsolete expiry-exception branch from runtime lookup when the recheck became a non-mutating deadline observation. Existing registration, SDK and runtime public entry points have live consumers. No historical resources were deleted. |
| 53. Obsolete documentation | Replaced the duplicate active Step 22 roadmap entry with a link to the current implementation. No whole-document deletion was justified. The accepted records describe earlier releases and remain historical evidence. |
| 54. Active documentation | Updated README reactor/roadmap, provider security, deployment, discovery guide, API and this qualification report. Domain guides cross-reference discovery qualification. Remaining semantic scenarios are marked open. |
| 55. User work | Preserved the original dirty working tree, empty index and Git references. No commits, tags, releases or remote writes. All implementation and verification changes are local. |
| 56. Complete Maven regression | Temurin 27.0.1.0.2+1, Windows 11 amd64. Offline clean verification succeeded in 4m 07s. Surefire recorded **631 passing tests**, zero failures, errors or skips. A multiset comparison retained all 624 baseline identities and added seven tests. |
| 57. Independent packaging | See execution evidence below. The packaged controller, server and SDK provider run in distinct JVMs. |
| 58. Limitations | Manual approval remains the default. Automatic approval remains limited to the four-statement application addition. Applications manage heartbeat timing. Terminal receipts consume inbox capacity. Withdrawal needs a separately stored offering revision. SHACL focus-node coverage is unmeasured. Insurance vocabulary is partial. TDB2 has one owner. Customer production deployment requires separate qualification. |
| 59. Acceptance matrix | See individual decisions below. |
| 60. First milestone | Mandatory acceptance criteria remain unresolved. Product usability phases remain deferred. |

### Bounded measurement run

Windows 11, 24 logical processors, Temurin 27.0.1.0.2+1. The native installation contained one 251-triple enterprise graph, 74 selected subjects/designations and one synthetic lease. Each timing is elapsed wall time from one process. The warm column is the median of five measurements after the first call. Other verification workloads were active.

| Operation | First, ms | Warm median, ms |
| --- | ---: | ---: |
| Active subject projection | 16.298 | 6.354 |
| Native directional class comparison including session creation | 291.367 | 39.876 |
| Same-slot contract evaluation | 6.128 | 0.427 |
| Single live lease table probe | 4.155 | 0.020 |

Run the source-file launcher with the discovery test runtime classpath and an unused installation directory argument. The class comparison uses a fresh bounded reasoner session on each call. The lease probe measures the table alone. [Reproducible measurement](../../tests/packaging/DiscoveryMeasurements.java)


### Packaged execution evidence

The complete packaged harness exited 0 against the final clean reactor. The additional catalog check now listed in the harness was also launched separately against the final packaged JARs and exited 0. Thirteen composition identities matched the retained Step 21 delivery log exactly. The five persistent compositions completed publication, export, restore and verified reads. The separate historical upgrade qualifier exited 0 for all five retained stores. Each original archive SHA-256 matched its manifest, and each direct logical comparison exited 0.

Each HTTPS scenario exercised an authenticated consumer separate from the provider, an absent bearer, a provider token with no consumer grant, an ungranted capability, a wrong composition, catalog denial, an unsupported query field and repeat ordering. Two concurrent requests then competed for one discovery handler. One completed and the other received 429 in every run. The table gives end-to-end elapsed milliseconds including TLS, JWT verification, current membership, lease lookup, projection and serialization. Each cell represents a single observation on the synthetic fixture.

| Installation | First authorized | Hidden capability | Authorized repeat | Concurrent pair |
| --- | ---: | ---: | ---: | ---: |
| Native | 280.68 | 43.81 | 47.17 | 45.66 |
| Manufacturing | 105.98 | 34.81 | 44.47 | 47.73 |
| Insurance | 52.66 | 24.68 | 24.95 | 21.05 |
| Manufacturing and insurance | 98.94 | 20.35 | 21.27 | 20.28 |
| Banking | 33.57 | 16.37 | 17.35 | 19.16 |

The unchanged operational request also observed three, then four live provider tuples in the trusted-writer catalog rehearsal. With the fourth provider outside a consumer's grant, the original three positions, tuple contents and truncation flag remained identical. Moving the fourth provider's graph to historical-only membership suppressed its still-live lease. This exercise used the real runtime registry and TDB2, with no network calls to providers. The separately tested governed admission path still lacks a single integrated fourth-provider discovery and direct invocation proof.

### Individual acceptance decisions

A partial result leaves the corresponding mandatory criterion open.

| Criterion | Decision | Scope |
| --- | --- | --- |
| Consumer security | PASS | Issuer-qualified authenticated client, enabled local consumer, token and local permission, exact grant checks. |
| Resource visibility | Partial | Exact-resource projection and hidden-sibling cases exercised. Full adversarial disclosure matrix outstanding. |
| Candidate selection | Partial | Current active graph membership and exact pins. Dataset and offering-without-binding coverage incomplete. |
| Exact semantic matching | PASS for capability identity | Asserted, unambiguous exact enterprise capability realization. |
| Ontological reasoning | Partial | Native directional class result exercised. Full input/output discovery scenarios and unsupported relationships outstanding. |
| Qualified mapping | FAIL | No reviewed mapping establishes correspondence in search. |
| Contract compatibility | Partial | Grouped field comparisons and missing inputs. Complete slot cardinality and binding correspondence coverage outstanding. |
| Context compatibility | Partial | Exact temporal, scheme, type and unit observations. Grain, currency qualifiers and historical elements incomplete. |
| Governance evaluation | FAIL | No complete usage-purpose, authority and validity evaluator. |
| Runtime availability | Partial | Default active lease lookup, non-mutating reads, authorized catalog option. Catalog and operational modes, live fourth-provider registration and obsolete-pin suppression exercised. Unknown-backend injection outstanding. |
| Snapshot consistency | Partial | Detached current read, immutable snapshot identity, final head check. Full concurrent HTTPS publication rehearsal outstanding. |
| Explainability | Partial | Assertions, pin identities, individual field and ontology observations. Missing mapping, governance and final incompatibility evidence. |
| Deterministic ordering | Partial | Stable sort and truncation in the conditional group. Established and optional-preference ordering outstanding. |
| HTTPS transport | PASS for implemented route | Existing direct TLS assembly with bearer authentication and bounded POST. |
| Native discovery | Partial | Exact conditional native projection. Established compatible result outstanding. |
| Banking discovery | Partial | Exact local capability and projection. Complete principal semantics outstanding. |
| Insurance discovery | Partial | Local capability search. Full requested insurance scenarios outstanding. |
| Manufacturing discovery | Partial | Equipment projection and industrial field tests. Full grain and batch cases outstanding. |
| Combined-domain discovery | Partial | Exact-grant access test. Independent full business matching across domains outstanding. |
| Dataset discovery | FAIL | No verified dataset access response with historical schema and Data element pins. |
| Protocol-independent discovery | Partial | Shared REST, MCP and A2A binding representation. Catalog rehearsal exercised protocol filtering and published unsupported slots. Invocation qualification outstanding. |
| Fourth-provider integration | FAIL | Same-request operational discovery passed on trusted snapshot commits. Governed fourth-provider discovery and direct invocation remain open. |
| Independent packaged execution | Partial | Separate HTTPS server and provider JVMs. Discovery-to-invocation consumer rehearsal outstanding. |
| Platform integrity | PASS for tested baseline | All 624 baseline identities, thirteen ontology compositions, five persistent compositions, 336 ontology files and five historical archive qualifications verified. |

FAIL — Mandatory acceptance criteria are not satisfied.
