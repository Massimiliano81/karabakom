# Step 21 implementation and verification

## Repository and design

| Item | Implementation or evidence |
| --- | --- |
| 1. Initial repository | Clean index, worktree and untracked inventory on main at c53c946c4355f53fd47ad26516dc47253fc3f3e9. Its subject mentioned Step 21, but the tree contained the Step 20 SDK, seven software modules and no runtime module. Saved Surefire reports supplied the 613 baseline identities before the first clean. |
| 2. Component reuse | Inspected ProviderClient, Wire, trust configuration, access-token sources, ResourceServer, ProviderPolicy, Intent, Installation, RegistrationHttp, RegistrationService, SemanticRegistry, RegistryJournal, EnterpriseKnowledgeStore, Tdb2KnowledgeStore and the packaged fixture controllers. Registration already owned the bounded listener and TDB2 handle. Its management factory supplied the pattern for composing runtime routes without a dependency cycle. |
| 3. Architecture | RuntimeHttp starts the production listener and attaches the existing SemanticRegistry plus RuntimeRegistry. The latter owns its process-local store. The persistence owner supplies a read-only PublishedMembership projection. There is one TDB2 process. |
| 4. Maven reactor | Root, ontology aggregator, ten ontology artifacts and eight software libraries. The new runtime module depends on registry, which depends on registration. The provider SDK is a sibling. Optional domain packs remain installation selections. |
| 5. Storage contract | RuntimeStore provides register, get, renew, remove, candidates, expire and close to trusted Java callers. Its private receipts include a generation. Discovery-facing results have a separate projection. |
| 6. Implementation | A single monitored HashMap holds immutable lease entries and monotonic deadlines. Registration reclaims expired slots and checks global and provider limits inside the same critical section. Close clears the table. |
| 7. Identity | Administrative provider mapping plus case-sensitive process-chosen instance ID. Semantic references preserve exact revision IRIs. The server assigns timestamps, verified snapshot and generation. |
| 8. Fencing | A random UUID identifies a generation. An identical active replay returns that generation without renewal. Conflicting pins return 409. Explicit removal or expiration allows fresh registration. Renewal and removal compare the supplied generation inside the store monitor. |
| 9. Published revisions | A single TDB2 READ captures current head, composition and URI facts from active named graphs for selected subjects and their related roles, contracts and stable identities. Eligibility checks exact revision ownership, types, declared provider role, contract and binding-to-offering links. |
| 10. Endpoint integrity | The JSON grammar admits only instanceId, composition, asset, offerings and bindings. It rejects duplicate keys, endpoint overrides and unknown fields. Published bindings retain all network addresses, operations, authentication and protocol metadata. No runtime code follows a provider address. |
| 11. Security | Separate runtime:register, runtime:heartbeat, runtime:deregister and runtime:read grants use the existing issuer, JWT verifier, signed scopes and startup provider policy. Operator publication permissions remain separate. |
| 12. Ownership | The service derives the provider from the verified principal. Exact assignments and namespace checks govern requested revisions. All instance operations scope the key by this provider. A shared credential proves provider authority and can recover an identical active registration. |
| 13. Lease creation and renewal | Defaults are a 90-second server lease and a 30-second heartbeat recommendation. Renew verifies the live grant, publication context, current generation and elapsed deadline. Replays of POST do not advance the deadline. |
| 14. Expiration | Enforced on access even without cleanup. Registration and candidate lookup reclaim elapsed entries. Idle expired records remain within the hard table limit. Store close invalidates every generation. |
| 15. Availability | ACTIVE records a recently communicating provider with a live lease and eligible pins at the indicated snapshot. Health, service reachability, latency, client access and business outcomes require separate evidence. |
| 16. Reconciliation | Register, renew, inspect and trusted lookup read current membership. Successors do not implicitly withdraw predecessors. Binding pins never float to a later revision. An ineligible pin suppresses the entire replica. Startup policy changes require restart, which also clears leases. |
| 17. Concurrency | Service operations serialize eligibility checks with local lease changes. TDB2 independently serializes publications. A lookup checks all matching candidates against one observed snapshot and rechecks elapsed deadlines. A subsequent publication or expiration can supersede an observation immediately. |
| 18. Capacity | Total and per-provider slots, references, identifier length, JSON bytes, duration and minute budgets have validated ceilings. Active records are never discarded to admit a different registration. Exhaustion returns 507. |
| 19. Audit | Security decisions use the verified security sink. Lifecycle samples cover creation, replacement of an expired record, replay, conflict, deregistration, stale generation, expiration, eligibility and capacity. Successful heartbeats omit per-resource authorization and transport success events. Sampled lifecycle events are operational diagnostics, outside the semantic journal. |

## Service, SDK and execution

| Item | Implementation or evidence |
| --- | --- |
| 20. REST contract | Provider-scoped POST, GET, PUT heartbeat and DELETE. POST takes JSON, PUT and DELETE take a private Runtime-Lease header. GET omits the generation. [OpenAPI](../runtime-v1.yaml) |
| 21. HTTPS integration | Direct TLS 1.2/1.3, the existing certificate and key checks, JWT verifier, request deadlines, connection limits and bounded executor. Two runtime handler permits and separate runtime minute budgets preserve admission for other operations. TLS, network and host resources remain shared. |
| 22. Configuration | Optional versioned runtime section under karabakom. Activation requires an enabled section and the runtime HTTPS launcher. Limits are parsed by the existing strict YAML mechanism and excluded from composition selection. [Fields and defaults](../runtime-registry.md) |
| 23. SDK APIs | ProviderClient adds Instance, Lease, RuntimeStatus, registerInstance, heartbeat, inspectInstance and deregister. The unchanged semantic registration API and new calls share Wire and the caller's access-token source. |
| 24. Bootstrap | Application code observes PUBLISHED through the existing workflow where necessary. An already published provider registers its replicas directly. The runtime client never submits an unchanged description or triggers approval. |
| 25. Heartbeats | Manual synchronous calls only. Applications retain the lease, honor the interval and decide when to stop. No heartbeat scheduler or background recovery worker is created. |
| 26. Recovery | Bounded transport deadlines and safe diagnostics. Permanent denials terminate calls. A server restart or expired generation requires explicit fresh registration. Graceful deregistration is best effort. Closing the SDK releases its HTTP client. |
| 27. Native | Governed native application and offering fixtures on a sector-free installation. Independent SDK consumers create and inspect leases. |
| 28. Banking | Separate banking, closing and operational providers use the published loan descriptions, REST/MCP/A2A pins and distinct generations. The fixture retains FIBO and BIAN references. |
| 29. Insurance | Runtime references use the published provider role, offerings and exact protocol bindings of the insurance fixture. Existing graph checks preserve external references and local designations. |
| 30. Manufacturing | The equipment, observation and batch fixtures retain their published definitions, grain and temporal semantics. Replicas share the same domain-independent lease contract. |
| 31. Combined domains | Manufacturing and insurance use one process, independent principals and exact assignments. Authenticated reads inspect simultaneous provider-scoped instances with the same local ID. |
| 32. Replicas | The deterministic store test registers three instances, renews two and advances elapsed time to the third deadline. Exactly two candidates remain. |
| 33. Fourth provider | The accepted native scenario still queries three and four published providers at their respective snapshots. The packaged registry scenario also checks four providers on the same runtime infrastructure. |
| 34. Unpublished resources | The packaged SDK attempts runtime registration before publication. Upper-level workflow state and possession of a receipt cannot satisfy the active subject query. |
| 35. Withdrawal and succession | The native registry rehearsal publishes an explicit offering successor, registers a replica against it, withdraws it, rejects renewal and returns no eligible replica. On a disposable native store copy, a trusted writer also replaces a binding graph. Lookup and renewal reject the obsolete pin, its graph survives in the original snapshot, and explicit registration of the new pin succeeds at the new head. [Binding membership rehearsal](../../tests/packaging/RuntimePinsCheck.java) |
| 36. Runtime restart | A separate production listener JVM is closed with an active lease. Its successor returns 404 to the old heartbeat, accepts fresh registration and returns 409 to the old generation after replacement. The parent compares the persistent head and original receipt bytes. |
| 37. Fencing verification | Deterministic store tests and independent HTTPS consumers submit old heartbeats and removals after replacement. The replacement remains removable by its own generation. |
| 38. Concurrent capacity | Concurrent duplicate registration converges on one generation. A pool competes for two remaining provider slots. Another provider fills the global limit. Expiration frees all four slots. Concurrent renewal, cleanup and removal at the deadline leave no active record. |
| 39. Adversarial checks | Tests cover authentication and scope failures, local grants, owner masking, foreign renewal and removal, endpoint and provider overrides, duplicate JSON fields, attempted publication, incorrect binding, expired and stale generations, conflicting registrations, invalid IDs and bounds, configuration errors, deadline handling and malformed SDK receipts. |
| 40. Packaged execution | The controller, HTTPS server and SDK consumers run in different JVMs. The provider classpath contains the SDK and Gson. A separate offline Maven consumer compiled RuntimeCheck and RegisterProvider using the SDK as its sole declared dependency. Its runtime classpath contained exactly the SDK, Gson and error_prone_annotations. The compiled example generated 24 native quads. Signing keys, certificates, credentials, snapshots and databases are synthetic fixtures in temporary directories. [Controller](../../tests/packaging/RegistrationCheck.java) |

## Measurement and integrity

**41. Performance and storage.** Windows 11 amd64, Intel Core Ultra 9 275HX, 24 logical processors, Temurin 27.0.1.0.2. The table gives batch elapsed milliseconds from the final workspace reactor. Each row registers N distinct IDs for one provider, renews and reads each lease, renews again with four workers, advances the deterministic elapsed clock, then expires and removes all N records. Concurrent timing includes task construction and submission.

| Records | Register | Renew | Get | Concurrent renew | Expire and remove |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 16 | 2.08 | 0.13 | 0.05 | 1.60 | 0.03 |
| 128 | 7.15 | 0.50 | 0.11 | 4.02 | 0.17 |
| 1024 | 66.77 | 1.57 | 0.59 | 7.40 | 0.29 |

Across 15 independent loopback provider executions in the final packaged harness, one initial registration per process took 283.34–580.95 ms, a later heartbeat took 17.21–36.04 ms and authenticated inspection took 17.01–35.21 ms. These are elapsed ranges under the synthetic workload, including client and transport costs. The host also performed other verification work.

Separate fixed-heap JVMs used `-Xms128m -Xmx128m -XX:+UseSerialGC`, 256 warmup register/remove pairs, shared semantic pin strings and a requested collection before and after registration. Compiled RuntimeFootprint with javac against the runtime test classpath and ran its main with 128, 1024 and 4096. Observed heap deltas were 21,840, 253,504 and 1,064,976 bytes. These include JVM activity. Real descriptions with distinct strings and larger reference sets can use more memory. Initial SDK exchanges also include TLS connection setup, JWT verification and TDB2 inspection. Server admission, especially the shared heartbeat/read budget, can bind well before heap capacity. [Reproducible footprint workload](../../tests/packaging/RuntimeFootprint.java)

| Item | Result |
| --- | --- |
| 42. Persistent isolation | RuntimeRegistry depends on a read-only membership projection. No lease, deadline or heartbeat reaches a TDB2 writer. The packaged controller compares the complete before/after Snapshot object and saved admission payloads. Runtime leases have no representation in exports. |
| 43. Native inventory | Packaged CompositionCheck asserts seven native modules, 819 metamodel triples, 51 classes, 95 object properties, 50 datatype properties and 44 controlled individuals. All thirteen installation identities match the retained Step 20 packaging log. |
| 44. Third-party integrity | Compared every one of the 336 tracked ontology paths byte-for-byte against the retained qualification checkout. Zero missing or changed files. The packaged harness compares source resources and JAR entries for all ten ontology artifacts. |
| 45. Discovery boundary | Java lookup takes provider, exact asset, optional offering and binding. Results carry supported pins, a verified snapshot and expiry. Empty means absent. Backend failure leaves availability unknown. No lease secret, raw security context, matcher, ranking or invocation API is exposed. |
| 46. Dependency assessment | Separate offline runtime dependency trees retain server Jena 6.3.0 and upstream Thrift 0.25.0. SDK resolves Gson 2.15.0 and error_prone_annotations 2.50.0. On 2026-12-01, OSV querybatch returned 35 server results and two SDK results with no matched advisories. This covers the resolved Maven versions and OSV data on that date. Host, JVM and application-supplied code require their own assessment. [OSV API](https://google.github.io/osv.dev/api/) |
| 47. Hygiene | Inspected changed source, the module graph, generated-output exclusions, public API use, packaged consumers, lifecycle ownership, credentials, policy parser, transport paths and documentation. No generated database, signing key or certificate is in the change inventory. |
| 48. Code removals | No historical code or resource deletion was justified. The registration-only launcher, SDK registration calls, original store writer and management hooks have live consumers. HTTP and YAML extensions reuse the existing implementations. |
| 49. Superseded documentation | Removed the active SDK guide's statement that runtime availability belongs to a future phase. Historical acceptance records and ADRs remain intact. |
| 50. Active documentation | Updated project structure, architecture diagram, provider SDK, provider security, deployment, runtime identity, workload limits and API specification. [Runtime guide](../runtime-registry.md) |
| 51. Existing work | Started with an empty index and clean tree. No Git reference changes, stashes, resets or remote operations. Historical archives and original store directories were used as read-only sources for disposable copies. |
| 52. Maven regressions | Temurin 27, mvn -o -B clean verify. All 624 tests passed. Compared Surefire class and test names as a multiset against the pre-clean reports. All 613 baseline identities remain. Zero failures, errors or skips. |
| 53. Packaged and recovery verification | Production HTTPS and standalone provider processes, thirteen packaged compositions and five persistence compositions. Separate upgrade qualification exercised direct logical comparison and restored reads, original receipt recovery and new writes on copies of all five retained historical stores. |
| 54. Limitations | Process-local availability is lost on restart. Provider credentials can be shared. Revocation of upstream JWTs is bounded by the existing verifier policy. Membership observations can become stale. Manual publication remains default, automatic approval is restricted, terminal receipts consume inbox capacity, withdrawal needs a separately stored offering revision, SHACL focus-node coverage is unmeasured and TDB2 is single-owner. Customer deployment needs separate qualification. |

The final complete packaged harness exited successfully against the clean verification build. The expanded local-permission case in RuntimePinsCheck was also executed separately against the final workspace JARs. The separate historical upgrade qualifier exited successfully. All five original archive digests matched, and all five direct logical comparisons returned zero. The test controller released its disposable stores, TLS password files and signing material. Automatic approval review blocked an additional recursive cleanup of temporary source/build copies outside the repository. A filename scan of those copies found no test keystores, signing keys or TDB data files.

## 55. Final acceptance matrix

| Criterion | Result | Executed evidence |
| --- | --- | --- |
| Runtime architecture | PASS | Clean reactor build, same-process HTTPS assembly and single TDB2 owner |
| Runtime instance identity | PASS | Matched registration replay, distinct replica IDs, same local ID under simultaneous providers |
| Lease lifecycle | PASS | Register, renew, inspect, deregister, expire and register again |
| Lease generation fencing | PASS | Delayed renewal and removal rejected against a live replacement |
| Runtime security | PASS | Real TLS, scoped JWTs, missing credentials, unknown and disabled clients, local permission and scope denials |
| Resource ownership | PASS | Foreign pins rejected, foreign reads masked, foreign removal leaves the owner's lease intact, restarted service honors changed assignments |
| Published semantic eligibility | PASS | Pending, approved-only, stale, rejected, withdrawn, mismatched composition and obsolete binding cases |
| Runtime capacity | PASS | Global and provider exhaustion, reference and byte limits, observed HTTPS throttling and admission of other requests |
| Concurrency | PASS | Atomic duplicate replay, simultaneous admission, concurrent renewal, removal and cleanup at deadline |
| Persistent knowledge isolation | PASS | Before/after snapshot equality, retained payloads, cold export and restore |
| HTTPS transport | PASS | Independent direct TLS processes, bounded server entry points and SDK deadline tests |
| SDK runtime integration | PASS | Independent Maven compilation and packaged HTTPS operations, malformed lease and denial handling |
| Runtime restart | PASS | Old generation absent, fresh registration without semantic resubmission, subsequent stale heartbeat rejected |
| Native integration | PASS | Minimal native installation, multi-replica and four-provider checks |
| Banking integration | PASS | Three simultaneous banking providers using exact published bindings |
| Insurance integration | PASS | Published policy, coverage, claim and undertaking pins with independent leases |
| Manufacturing integration | PASS | Published machine and batch bindings, including cargo semantics, with retained observation fixtures |
| Combined-domain integration | PASS | Simultaneous insurance and manufacturing leases in the same installation |
| Future Semantic Discovery boundary | PASS | Exact lookup, verified snapshot, obsolete pin exclusion and generation-free projection |

Reproduce the build with Temurin 27 and `mvn -o -B clean verify`, then run `python tests/packaging/verify.py` with the same JAVA_HOME. Historical recovery additionally requires the five retained cold stores and their archives. Next roadmap phase is Step 22 — Semantic Discovery.

PASS — Step 21 complete. Secure Multi-Domain Runtime Registry accepted.
