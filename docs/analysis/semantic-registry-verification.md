# Step 19 implementation and qualification

Assessment scope is a single embedded TDB2 owner, a verified local installation, synthetic provider descriptions, locally administered machine identities and the direct HTTPS listener.

## Repository, architecture and governance

| Item | Implementation and evidence |
|---|---|
| 1. Initial repository | Clean index, working tree and untracked inventory on `main` at `1f2970906b2e5978e3253963844986d9245a8ad6`, the committed Step 18.3 hardening baseline. The starting Surefire reports contained 587 identities. |
| 2. Component reuse inventory | Preflight identified the native instance grammar in SubmissionPolicy, the original submitter and payload in RegistrationInbox, Setup's exact assignments, ResourceServer's verifier-bound principal, installation-selected SHACL and EnterpriseReferences, snapshot pins, graph immutability and the single writer in Tdb2KnowledgeStore. RegistrationHttp already owns TLS, request admission and shutdown. StoreTransfer already exports the entire dataset. The packaging harness supplies domain fixtures and per-composition classpaths. |
| 3. Registry architecture | SemanticRegistry orchestrates decisions. A trusted factory attaches management to the registration listener's existing verifier, assignments and open store. RegistryJournal gives the owner typed transitions and immutable decision projections. |
| 4. Maven reactor | Root, ontology aggregator, ten ontology artifacts, engine, setup, persistence, security, registration and the new registry library. Registration can still run independently. |
| 5. Production dependency matrix | Registry depends directly on registration. Registration uses security and persistence. Persistence uses setup, the semantic engine and TDB2. Setup uses engine, YAML and JSON. Security uses its restricted setup dependency, Nimbus and SLF4J. Engine has the native ontology and Jena. Optional domains come from the selected installation. |
| 6. Permissions | Signed and local `registry:read`, `validate`, `approve`, `publish`, `reject`, `withdraw` and supplemental `declaration` grants use the registry prefix. Registration keeps its three signed scopes. |
| 7. Governance principals | Administrator-configured machine client IDs under the trusted issuer. Configuration rejects a client serving as both submitting provider and operator. Validation, review and publication may use separately granted clients. |
| 8. Jurisdiction | A scoped operation covers every affected IRI in the immutable packet. The server derives these IRIs with the registration grammar. Deployment configuration supplies exact operator grants and provider assignments. |
| 9. Lifecycle | Intake returns ADMITTED. Successful validation records VALIDATED, or a separately recorded system decision moves an eligible plan to APPROVED. Manual approval also requires VALIDATED. APPROVED can publish. Rejection closes an unpublished workflow. Inspection derives STALE for superseded context. |
| 10. Workflow metadata | Private inbox resources retain the original envelope, idempotency key and receipt. Decision records link to preceding events, validation, approval, effect digest and outcome. Withdrawal and failure records leave the publication outcome inspectable. |
| 11. Semantic validation | Reparse the retained bytes, compare their SHA-256, check composition, resolve immutable definitions, then validate the selected base and candidate with complete-native and applicable installation profiles. Verify enterprise and external citations. Evidence includes shape paths, capture digest and aggregate outcome. Focus coverage is unmeasured. |
| 12. Ownership | Recheck the historical issuer and client, enabled local provider, submit permission, namespace and exact administrator assignments before approving or publishing. The original signed token expires normally. |
| 13. Conflicts | Reject different outgoing RDF definitions for an existing subject, ambiguous historical packets, reused stable-resource/version keys, invalid references, prohibited vocabulary and graph collisions. An equivalent active legacy subject can reuse its original packet. Inactive definitions cannot silently re-enter active membership. |
| 14. Plan | Deterministic SHA-256 of a canonical JSON value binds registration, payload, composition, base head, owner, scope, existing subjects, new graph names, stable revision links, explicit successor links and policy. Validation stores the described effect, historical pins and shape evidence. |
| 15. Approval binding | An approval links to the validated decision, expected base, fingerprint and digest of exact additions. The writer compares the staged graph contents before commit. Distinct signed permissions apply to approval and publication. |
| 16. Manual approval | Manual is the default. A reviewer can inspect submitted N-Quads, the plan and validation evidence. Approval and publication each require the reviewed fingerprint. |
| 17. Automatic approval | The opt-in initial-application policy requires an enabled rule, exact provider, composition, resource set, no existing affected identity, conformance, and four classified triples describing an application and its first revision. The recorded actor is a system policy. A publisher still makes the publication request. |
| 18. Current authorization | Restart activates policy. A changed provider mapping, disablement, removed assignment or changed policy prevents reuse of an old approval. A completed retry checks the current caller's jurisdiction. |
| 19. Governance and Mapping | Scoped manual review can publish supported declarations with the additional declaration grant. Native descriptive mappings retain their semantics. Provider-supplied review outcomes and validation observations are refused. Registry decisions stay outside the public ontology. |
| 20. Atomic transaction | The TDB2 writer checks the head, approval and graph digest, stages immutable definitions, validates membership, writes the snapshot and links the outcome before commit. Failure aborts all publication writes. |
| 21. Idempotency | Intake retries compare the original request fingerprint. Publication retries return the durable outcome. A distinct equivalent registration has its own approval and outcome and may reference the existing head. |
| 22. Concurrency | Management calls serialize within the service. The store independently guards transitions under one writer. Tests race duplicate and incompatible requests and inspect the resulting lineage. |
| 23. Staleness | Any head change conservatively invalidates an outstanding plan. Startup grant and assignment changes, validator version and validation limits participate in policy identity. Revalidation replaces the approved decision and records invalidation. |
| 24. Succession | New revision subjects have independent immutable graphs. Explicit supersession preserves previous exact pins. Selecting a withdrawn single-subject revision as a historical pin preserves the separation between current offers and history. |
| 25. Withdrawal | The request identifies a published offering revision and a reason. The writer checks current dependencies and records actor, base, resulting snapshot and withdrawn identity. Historical graph bytes and intake outcomes survive. |
| 26. Capacity | All retained receipts, including published and rejected entries, count toward the existing ceiling. No slot is freed. The tests replay the original intake at capacity. Additional decisions, snapshots and security events require disk budgeting. |
| 27. Management API | Bounded authorized list and detail, plus validate, approve, reject, publish and targeted withdraw. The three prior intake paths remain available. Provider status projects workflow state without operator decisions. [OpenAPI](../registry-v1.yaml) |
| 28. Configuration | The existing strict setup parser reads disjoint operators and the optional fixed policy under security.authorization. Issuer and audience remain shared. Operators have exact resources and operation grants. [Configuration and deployment](../semantic-registry.md) |
| 29. HTTPS | Registry startup requires direct HTTPS. Existing certificate, hostname, protocol and lower-level transport regressions remain active. A new real-socket test checks invalid authentication, scoped list filtering, masked detail, authenticated inspection and operation denial. |
| 30. Workload | The registry shares the listener's bounded worker queue, global rate budget and two expensive-operation permits. Lists return at most 16 IDs and have a cooperative scan budget. Detail returns eight recent events plus the linked validation and approval. Revision-key checks stop at 1,024 prior matching revisions. |
| 31. Audit | The business journal records decisions, revalidation, publication, no-op, failures and withdrawals. Verified access denials have private audit records. Authentication diagnostics use the existing redacted sink. Storage protection depends on operator filesystem controls. |

## Qualification results

| Item | Scenario and observation |
|---|---|
| 32. Native only | The registry consumer runs with just the universal ontology distribution. Four independently authorized native clients publish accepted descriptions. |
| 33. Banking | The registry rehearsal extends its disposable banking installation with closing and operational providers. The consumer checks separate temporal bases, identifier schemes, governance declarations, exact contract pins and REST, MCP and A2A protocols. Selected FIBO and BIAN references come from the existing accepted installation. |
| 34. Insurance | The scoped insurance runtime publishes the policy, coverage, claim-status and undertaking descriptions. The consumer compares the published RDF with the admitted fixture and checks it again after restore. |
| 35. Manufacturing | The selected industrial runtime exercises equipment, temperature, observation-grain, batch and supply-chain descriptions. Publication preserves the fixture's qualified domain references and observation semantics. |
| 36. Combined | Independent insurance and manufacturing clients publish to one head and history through the same authentication, planning and transaction code. |
| 37. Fourth provider | The unchanged, unbound provider-slots query returns three distinct provider assets across the local capability IRIs at the third snapshot and four at the fourth. Reopening historical views reproduces both counts. |
| 38. Manual and automatic | Cases cover separate approval/publication, provider self-approval denial, an enabled fixed rule, out-of-scope identities, additional unclassified statements and the disabled rule. |
| 39. Revision and withdrawal | Separate offering and contract successors preserve their pins. An incoming dependency blocks withdrawal. A subsequent safe withdrawal removes the eligible offer, retains the original publication and permits exact historical inspection. |
| 40. Rollback | A controlled final authorization failure after staging both knowledge and outcome leaves the old head, original approval and its decision history intact. A changed graph addition also fails the stored effect digest. |
| 41. Independent process restart | The native packaged consumer recovers ADMITTED, VALIDATED, APPROVED, REJECTED and PUBLISHED receipts plus withdrawal evidence under fresh credentials. A completed retry uses the original outcome. |
| 42. Existing stores | Qualification builds the earlier runtime from the exact accepted commit, restores the accepted cold archives, verifies original receipt replay and writes a new pending receipt and snapshot with that runtime. Step 19 opens disposable copies, checks lineage, replays the original submissions and runs the registry. |
| 43. Export and restore | The extended packaging runner exports each closed registry dataset, reloads a fresh destination, verifies whole-dataset RDF isomorphism and reruns the registry consumer under a new JVM. |
| 44. Adversarial checks | See the coverage table below. Rejected requests preserve published knowledge. Diagnostic and security records can grow independently of publication. |
| 45. Native inventory | The packaged verifier checks 819 native metamodel triples, 51 classes, 95 object properties, 50 datatype properties and 44 controlled individuals in the seven modules. |
| 46. Third-party integrity | All 336 tracked ontology paths matched the retained baseline byte for byte. The packaging harness also compares local ontology resources with their JAR entries. |
| 47. Dependency assessment | Offline production tree retains Jena 6.3.0 and upstream Thrift 0.25.0. On 2026-12-01 an OSV Maven batch query for the 35 resolved external runtime coordinates returned 35 results with zero matches. The lookup excludes the host, JDK, deployment-added agents, private code and future disclosures. |
| 48. Hygiene review | Reviewed reactor edges, JDK listener dispatch, parser reuse, policy configuration, snapshot transactions, decision links, fixtures, active documentation, tracked diffs and new source files. |
| 49. Removed code and resources | Extracted the existing inbox candidate-validation path for reuse and consolidated stale-state projection and resource-scope parsing. No deletion of baseline public APIs, resources or test fixtures was justified. |
| 50. Removed obsolete documentation | Replaced the active future-registry and ADMITTED-only status descriptions. Historical acceptance records and architectural evidence retain their original scope. |
| 51. Updated documentation | README structure and roadmap, registration specification and guide, provider security, persistence, multi-domain packaging, deployment, registry architecture, registry OpenAPI, the affected semantic-engine and metamodel guides, and this report. |
| 52. Preservation | The index remained untouched. The IDE added registry source-root encodings. No commit, branch, tag or remote change was made. Existing historical reports, licenses, manifests and ontology resources were preserved. |
| 53. Reactor | Final measurements below. |
| 54. Independent packages | Final measurements below. The per-composition classpaths select only required ontology JARs. |
| 55. Operating limits | Trusted local administrators, one process, filesystem locks, restart-activated policy, external TLS lifecycle and audit sink. Lists can exhaust their cooperative budget. Large legacy packets may prevent automatic pin selection. Operators own disk quotas, backups, process supervision, firewall rules and CPU/RSS limits. There is no binary downgrade or power-loss qualification. |
| 56. Acceptance | See the final matrix below. |

## Adversarial coverage

| Boundary | Executed cases |
|---|---|
| Identity and jurisdiction | Invalid HTTPS bearer, ordinary provider self-approval, signed scope without a local operation grant, local read scope covering only part of a packet, empty filtered list, undisclosed foreign receipt, attempted HTTP status setter. |
| Approval and content | Approval without a matching plan, publication before approval, another registration's fingerprint, changed plan, wrong effect graph, corrupt stored payload digest, stale head, changed policy, client remapping, disabled provider and removed ownership. |
| Semantic effects | Original registration prohibitions on cross-provider writes, immutable-definition conflicts, missing historical pin, attempted provider mapping outcome, attempted governance policy declaration, automatic scope escape and unsupported extra content. |
| Concurrency and recovery | Duplicate publication race, conflicting publication race, controlled late rollback, no-op outcome, authorized retry after restart and full-store restore. |
| Withdrawal | Missing withdrawal grant, withdrawal breaking a current reference, safe withdrawal, immutable historical resource visibility and preserved original receipt. |
| Resource limits and leakage | Full inbox including terminal receipts, replay at the ceiling, bounded registration input, shared HTTPS rate gate and scoped inspection. The packaged IPv4 TLS probe received 120 authentication denials followed by HTTP 429. |

## Reactor and packaged measurements

Eclipse Adoptium Temurin 27.0.1.0.2 and Maven 3.9.11 ran `mvn -o -B clean verify`. The final run took 2 minutes 22 seconds. A multiset comparison of JUnit class and method names retained every baseline identity.

| Module | Passed | Failures | Errors | Skips |
|---|---:|---:|---:|---:|
| Engine | 511 | 0 | 0 | 0 |
| Setup | 18 | 0 | 0 | 0 |
| Persistence | 22 | 0 | 0 | 0 |
| Security | 28 | 0 | 0 | 0 |
| Registration | 9 | 0 | 0 | 0 |
| Registry | 9 | 0 | 0 | 0 |
| **Total** | **597** | **0** | **0** | **0** |

The external runtime coordinate digest is `9744be147343a4d6e1e4587e494da1e64a24f1d3dfe500644ae9ca2630c50a28`. It matches the accepted registration closure. The registry production tree selects the native ontology artifact. Selected domain JARs come from the deployment lock.

All thirteen installation tuples below matched the archived Step 18.3 packaged output, including every composition hash.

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

## Reproduction and evidence

Run the offline reactor first, then `python tests/packaging/verify.py` with the same JAVA_HOME. The packaging runner creates isolated installations, supplies only their selected artifacts, starts separate consumers, checks the original registration contract, publishes the synthetic descriptions, exports the closed stores and verifies the reloaded datasets and workflows. The banking registry copy receives two additional provider grants and submissions. The original nine-submission rehearsal remains available through the existing retained-store option. [Packaged harness](../../tests/packaging/verify.py) · [Registry consumer](../../tests/packaging/RegistryCheck.java)

For the archived Step 18.2 cold-format rehearsal, run `python tests/packaging/verify-upgrade.py qualify <reactor> <closed-originals> <archives>` on copies with the saved manifests. For the Step 18.3-to-19 compatibility check, build commit `1f29709` in a scratch directory, restore each archive with its StoreTransfer, replay the saved submissions and run UpgradeWriteCheck with that prior runtime. Close the store, copy the installation, then use Step 19 to inspect its extended lineage, authenticate fresh replays and exercise RegistryCheck publish and reopen. An earlier scratch candidate differed in five production paths and did not serve as the accepted release identity. [Cold transfer procedure](../platform-deployment.md) · [Upgrade checks](../../tests/packaging/verify-upgrade.py)

The workflow suite covers the normal module entry points, scoped TLS transport, concurrent publication, historical pins and withdrawals. The persistence suite additionally injects an exception inside the final transaction boundary. [Registry tests](../../libraries/karabakom-registry/src/test/java/org/karabakom/registry/RegistryTest.java) · [Store tests](../../libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/StoreTest.java)

The separate TLS rate probe used a disposable native store, generated certificate and the packaged registry launcher. A localhost run sent requests too slowly to fill the window. An IPv4 loopback run with an IP subject alternative name reached the documented limit in one window.

The final independent packaging run completed all 13 installations and all five persistent compositions. It verified the original nine submissions, two additional banking provider packets, and publication and independent-JVM reopen after cold reload in every composition. All five prior-format upgrade rehearsals passed. All five exact Step 18.3 compatibility rehearsals passed on disposable copies. The working-tree and index whitespace checks both passed.


## Final acceptance matrix

| Acceptance area | Result | Verified boundary |
|---|---|---|
| Registry security | PASS | Real HTTPS authentication, signed/local grant intersection, scoped filtering, independent machine operators and self-approval denial. |
| Semantic validation | PASS | Installed complete-native and applicable domain profiles, original digest, base snapshot, qualified references and selected historical pins. |
| Authoritative ownership | PASS | Exact assignments and namespaces, provider rechecks after restart, denied cross-provider writes and removed grants. |
| Publication planning | PASS | Immutable plan identity, exact graph-effect digest, stale-base and changed-policy rejection. |
| Manual approval | PASS | Separate validation, approval and publication decisions. |
| Automatic approval policy | PASS | Explicitly enabled four-statement initial-application addition, system provenance, negative scope and change-category cases, and manual behavior when disabled. |
| Atomic publication | PASS | Late authorization rollback, changed effect rejection, duplicate and incompatible concurrent calls, and no-op publication. |
| Historical integrity | PASS | Original receipts, prior snapshots, explicit succession, exact historical pins and independent-JVM recovery. |
| Resource withdrawal | PASS | Targeted removal of an independent offering packet, dependency rejection, preserved definitions and restored withdrawal evidence. |
| Existing-store compatibility | PASS | Disposable copies from all five compositions written by the exact prior runtime. Original receipts, replay, extended lineage and governed publication. |
| Native registry | PASS | Native-only packaged module, four clients, manual publication, history, replay and cold reload. |
| Banking registry | PASS | Three scoped provider packets, FIBO/BIAN installation, operational and closing semantics and three protocols. |
| Insurance registry | PASS | Policy, coverage, claim and undertaking descriptions under the selected insurance composition. |
| Manufacturing registry | PASS | Equipment, individual and aggregate observations, batch and supply-chain descriptions under the industrial composition. |
| Combined-domain registry | PASS | Two independently owned provider descriptions in one lineage. |
| HTTPS and workload controls | PASS | TLS-only management assembly, scoped HTTPS tests, shared worker/admission limits and the verified rate ceiling. |
| Production dependency boundaries | PASS | One acyclic registry library, no mandatory sector artifact and unchanged 35-coordinate external closure. |

Step 20, Provider SDK, is the next roadmap phase.

PASS — Step 19 complete. Governed Multi-Domain Semantic Registry accepted.
