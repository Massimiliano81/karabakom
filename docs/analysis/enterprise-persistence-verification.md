# Step 17 implementation and verification

## Repository and architecture audit

1. **Initial repository state.** The checkout was on `main` at `9fb0b5bd489479e83c7149fa8a69566eea6c7f60` (Step 16.1), aligned with the local `origin/main` reference. The index and working tree were clean, including untracked files. The accepted test baseline was 511 engine and 18 setup tests.
2. **Dataset and transaction architecture.** KnowledgeGraphBuilder uses a single write transaction on a private transactional memory dataset. KnowledgeGraph exposes guarded scope-specific read callbacks and detached query results. Its lifecycle lock coordinates close with reads. Standalone startup still uses this path.
3. **Reuse inventory.** Installation, Intent and Composition supply strict parsing, normalized intent, local dependency resolution, resource pins, profile manifests and exact accepted identity. KnowledgeGraph retains document provenance, query scope, read transactions and reasoning inputs. The implementation uses ShapeSet, the existing SHACL engine, strict local RDF loading, document-scoped blank-node copying and SemanticReferenceVerifier's OWL declaration check.
4. **Module structure.** The reactor adds one library, `libraries/karabakom-persistence`. The two existing libraries and ten ontology artifacts retain their boundaries.
5. **Production dependencies.** Persistence depends on Setup and Jena TDB2. Setup depends on Engine, Gson and SnakeYAML. Engine depends on the native ontology, ARQ, SHACL and SLF4J. The resolved runtime tree places the five Jena DBOE artifacts exclusively below TDB2. Optional sector dependencies are absent from this tree. [Dependency matrix](../enterprise-persistence.md#module-and-lifecycle-boundaries)
6. **Enterprise Knowledge Store API.** The backend-independent interface exposes current and selected snapshots, history enumeration, commit, detached view and close. A snapshot carries its store metadata. The concrete implementation exposes explicit configured create and open entry points.
7. **Backend architecture.** Format 1 stores immutable RDF packets once and stores membership per snapshot in TDB2. Every semantic view obtains its packaged knowledge from the verified installation.
8. **Lifecycle and ownership.** One owner holds an exclusive filesystem lock. Startup checks the lineage and graph inventory. Close waits for in-flight transactions and releases both the Jena connection and ontology engine. Views have independent lifetimes.
9. **Persistence YAML.** The optional `karabakom.persistence` mapping accepts integer version 1, type `tdb2` and an explicit directory. Relative paths resolve from the YAML file's directory.
10. **Executable examples.** The guide includes YAML, explicit setup apply, create, commit, close, reopen and scoped ASK. PersistenceCheck is the executable packaged consumer. [Configuration and Java example](../enterprise-persistence.md#installation)
11. **Ontology lock independence.** Persistence settings stay outside the serialized Intent. Location-change tests compare the complete plan and lock, create a second store with the same composition and reopen the first store with its original identity.
12. **Named graphs.** Three enterprise namespaces distinguish assertions, governance and evidence. Callers choose a packet identifier within one of them. Packaged graph names, internal graph names and previously owned subject definitions are protected.
13. **Internal metadata.** A private index records the store UUID, format, exact composition, current UUID, creation times, parent links and immutable memberships. Startup rejects unreachable metadata or unexpected graphs. [Format 1](../enterprise-persistence.md#format-1-and-revisions)
14. **Revision integrity.** A packet owns all its defining subjects, including revision-scoped children. New packets cite existing IDs as objects. Equivalent graph resubmission uses RDF isomorphism. It can publish a new snapshot. A new review or authority assertion owns its own subject.
15. **Snapshot model.** The initial snapshot is empty. Successors carry independent UUIDs and parent links. A caller supplies the complete active set and explicit historical dependencies. Dropping active membership leaves the earlier snapshot intact.
16. **Transactions.** TDB2 checks the expected head inside the writer transaction. The writer stages content, validates, then writes membership and head. A conflict or exception aborts all writes.
17. **Validation and reference integrity.** Mandatory complete-native validation composes all seven structural profiles and cross-module shapes. Selected profiles and alignment shapes participate. The commit verifies local references, container-relative schema members and external citations against selected declaring documents. A successful write attests to the executed checks. Trust and authorization require independent evidence.
18. **Query scopes.** Ontology-only inspection uses existing startup or ontologyUnion. Detached snapshot views support semanticUnion, explicit named graphs, evidence, SPARQL, concept exploration, SHACL and reasoning. Reference-inclusive views are an explicit historical inspection option. An ordinary active view omits withdrawn packets.
19. **Composition binding.** Each snapshot inherits the store's exact accepted composition identity. Open verifies availability, lock and identity before admitting a reader. Historical inspection requires the matching distribution set.
20. **Configured startup.** The persistence bootstrap verifies a single read of the YAML against the lock. Packing the storage settings alongside the verified engine avoids a second parser. Initialization failures close acquired resources.

## Acceptance procedures

21. **Native.** The native-only classpath creates a store, commits factory asset, role, capability, contract and binding definitions, and inspects two nonempty snapshots.
22. **Banking.** The Banking Domain Pack consumer persists applications, agent offerings, schema revisions, three protocols, mappings and governance declarations. It reruns the alignment ASK and historical-offering SELECT against persisted descriptions and checks the exact closing principal element.
23. **Manufacturing.** The industrial consumer checks the machine and batch contract and binding pins. The fixtures include observation grain, temporal basis, required identifiers and cargo output. Enterprise citations use SAREF, IOF, SOSA and SSN. The packaged classpath excludes banking resources.
24. **Limited insurance.** The consumer checks four provider capabilities and their contract and binding revisions, including FIBO and insurance-register terms, local coverage and claim-status meanings, and a scoped authority declaration. Its classpath excludes BIAN. Upstream vocabulary limitations remain as recorded in Step 16.1.
25. **Combined domains.** Independently named industry packets share one transaction and snapshot history. The test checks each graph by isomorphism and queries each sector's pins. This detects changes to asserted content. It does not certify logical consistency under every reasoner.
26. **History and fourth provider.** A contract successor and a later authority assertion can refer to an explicitly retained older packet. Active-only inspection excludes that packet. The packaged consumer runs the same provider query at two snapshot IDs, returning four and three providers and distinguishing represented, unsupported and unknown slots.
27. **Invalid input and revision conflicts.** Tests cover nonconforming revision data, unresolved citations, stale heads, redefinition across packets and non-isomorphic reuse. Reopen checks the retained lineage. Equivalent resubmission with renamed blank nodes succeeds.
28. **Controlled rollback.** A package-private failure seam throws after staging the new graph, snapshot metadata and current pointer. The test checks the old head, history, missing staged graph and subsequent reopen.
29. **Concurrency.** Two writers race from one base. One succeeds. A separate latch-controlled test pauses the writer after staging publication while two readers inspect the previous lineage.
30. **Independent restart.** Create and reopen run sequentially in independent JVMs. The consumer compares store and snapshot identities, composition, graph equivalence and query results. Classpath order reverses at reopen.
31. **Composition mismatch.** A separately applied native composition with an explicitly selected core profile attempts to open each populated store. Each subsequent matching reopen checks the retained identities and RDF.
32. **Negative regressions.** Coverage includes missing persistence configuration, invalid fields, duplicate keys, invalid versions and backend, invalid directory and nonempty foreign TDB2 store, missing database, unsupported format, missing current metadata, unknown snapshot, reserved graph names, closed handles and repeated startup after failure. The original harness covers altered and unavailable ontology payloads. Privilege-dependent OS access denial is documented separately.
33. **Storage observations.** The measurements below are single runs from the packaged acceptance procedure. Snapshot creation is included in commit time.
34. **Native inventory.** The packaged native inventory checks the seven source modules, 51 classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 metamodel triples. The native aggregate contributes ten more quads.
35. **Third-party integrity.** The existing harness checks packaged resource bytes against source files in all ten artifact directories. Domain Setup verifies the recorded pins. No files under the ontology tree were changed.
36. **Hygiene.** The review covered tracked changes and new module, test and documentation files. Public engine APIs, historical acceptance tests, distribution catalogs and fixture consumers retain direct or packaged uses.
37. **Removed obsolete code.** The engine-local Jena version moved to the parent for both libraries. The shared OWL declaration check replaced the inline check. No existing public API, admitted resource or test was deleted.
38. **Obsolete documentation.** Superseded roadmap entries and descriptions of enterprise data as test-only were updated in place. Historical ADRs and acceptance records were preserved.
39. **Updated documentation.** The README, project diagram, Domain Setup, Semantic Engine, metamodel and domain integration guides link the implementation to its configuration, scope and operational contract. [Enterprise persistence guide](../enterprise-persistence.md)
40. **User work and history.** No Git branch, commit, tag or remote change was made. During the work the IDE added persistence module encoding entries to its tracked configuration. Those entries were left in place.
41. **Offline reactor.** The pinned TDB2 artifact was initially absent. Maven's dependency plugin retrieved `org.apache.jena:jena-tdb2:5.5.0` and its transitive dependencies from configured Maven Central. Verification uses `mvn -o -B clean verify` on Eclipse Adoptium Temurin 27.
42. **Packaged verification.** Run `python tests/packaging/verify.py` from the repository root with the same JAVA_HOME after the reactor. The harness tests the thirteen existing installations and five packaged persistence compositions in temporary directories.
43. **Operational limitations.** One owning process, one writer, memory-resident combined views, retained graph content and growing membership metadata bound the MVP. Back up the entire closed store and its matching ontology artifacts. Retention, compaction, live backup, migration, multi-node coordination and power-loss testing remain future work.
44. **Acceptance matrix.** The measured results follow below.


## Measured results

The final offline clean reactor completed in 1 minute 23 seconds on Windows 11 amd64 with Temurin 27.0.1.0.2 and Maven 3.9.11. The 549 tests comprised 511 engine, 18 setup and 20 persistence tests, with zero failures, errors or skips. All 529 baseline tests were retained. The final packaged harness exited successfully after the original thirteen installation cases and all five persistence cases. The native-only guide example was also run directly from its documented YAML and Java source and returned true.

Each packaged JVM used a 3 GiB maximum heap. Times are milliseconds. Create includes verified configured startup and initialization of the empty snapshot. Open measures matching configured startup in the independent JVM. Each commit time includes staging, validation and snapshot publication. The two inspect columns time opening the detached view, graph equivalence and semantic queries after restart. Whole process includes source launch, startup, both inspections and close.

| Composition | Ontology quads | Enterprise triples, first / second | Create | Commit 1 / 2 | Open | Current / historical inspect | Whole reopen process |
|---|---:|---:|---:|---:|---:|---:|---:|
| Native | 829 | 251 / 293 | 475 | 463 / 189 | 390 | 180 / 37 | 1969 |
| Banking | 164,985 | 1611 / 1653 | 3212 | 1207 / 895 | 3443 | 841 / 657 | 6270 |
| Manufacturing | 13,743 | 414 / 456 | 1148 | 514 / 308 | 1007 | 200 / 78 | 2770 |
| Limited insurance | 155,595 | 499 / 541 | 2562 | 1124 / 884 | 2597 | 648 / 642 | 5056 |
| Manufacturing and insurance | 168,509 | 662 / 704 | 2338 | 1427 / 946 | 2277 | 1029 / 817 | 5658 |

Logical file sizes include backend preallocation. Snapshot memberships reuse previously stored packets. These observations characterize this bounded workload only.

| Store | Empty bytes | After first commit | After second commit | After reopen and close |
|---|---:|---:|---:|---:|
| Native | 201,327,434 | 201,337,461 | 201,338,287 | 201,338,287 |
| Banking | 201,327,431 | 201,363,117 | 201,363,872 | 201,363,872 |
| Manufacturing | 201,327,434 | 201,340,861 | 201,341,687 | 201,341,687 |
| Limited insurance | 201,327,434 | 201,342,046 | 201,342,872 | 201,342,872 |
| Manufacturing and insurance | 201,327,431 | 201,345,056 | 201,345,882 | 201,345,880 |

## Final acceptance matrix

| Criterion | Result | Verified evidence |
|---|---|---|
| Native persistence | PASS | Native-only classpath, initial snapshot, two commits, independent restart |
| Banking persistence | PASS | Exact closing element, three protocols, alignment ASK, immutable RDF |
| Manufacturing persistence | PASS | Industrial declarations and references, machine and batch pins, synthetic observations |
| Insurance persistence | PASS | Four capabilities, external and local meanings, authority and revision pins |
| Combined-domain persistence | PASS | Independent packets and sector queries under a single history |
| Transactional integrity | PASS | Controlled post-publication exception, stale writer, concurrent readers |
| Historical knowledge integrity | PASS | Explicit reference membership, successor, later authority, three and four providers |
| Configured startup | PASS | Lock independence, marker, metadata, matching and mismatched compositions |
| Production dependency boundaries | PASS | Runtime dependency tree and five isolated packaged classpaths |

Final hygiene checks included `git diff --check`, whitespace and Java license checks for newly added files, and inspection for generated databases and installation lock files outside build outputs. The ontology tree, historical evidence and Git HEAD remained unchanged.

The next roadmap phase is the Semantic Registration API.
