# Step 18.2 implementation and verification

## Repository, dependencies and architecture

1. **Initial repository state.** The checkout was on main, tracking origin/main at 54ffb87b673061a565b1806038b93e6ed26ae596. The staged, unstaged and untracked inventories were empty. The commit records Step 18.1 and its 577-test baseline.
2. **Reuse inventory.** Setup's Intent and Installation read bounded YAML and verify the accepted lock. ProviderPolicy and ResourceServer own local grants, namespace checks, token verification, principal lifetime and security audit. OntologyResourceLoader reads the seven trusted vocabulary modules. Jena RIOT parses the external byte stream. The installed engine runs its existing enterprise shapes, and EnterpriseReferences checks release-specific citations. Tdb2KnowledgeStore supplies exclusive directory ownership, transaction management and pinned snapshot views. The packaged harness already constructs isolated native and sector runtimes.
3. **Security preflight.** ARQ brings Thrift into engine, setup, persistence and registration. The security-only classpath excludes it. The TDB node table uses Thrift when writing normal nodes.
4. **Thrift remediation.** Thrift 0.24.0 broke a real TDB2 write against Jena 5.5.0. The root now manages the compatible 0.23.0 release. It remedies GHSA-7pwc-h2j2-rjgj and GHSA-gf47-qgg5-9g9q. GHSA-8wv5-x4w7-5gww remains open. [Dependency evidence and advisory sources](registration-dependencies.md)
5. **Reactor.** Seventeen projects comprise the root, ontology parent, ten ontology artifacts and five libraries. Registration is the only additional library.
6. **Production matrix.** Registration depends on persistence and security. Persistence uses setup, engine and TDB2. Engine uses the native distribution. The security-only tree retains Nimbus, SLF4J and SnakeYAML. Temurin supplies HTTP. Optional ontologies enter through installation selection. [Version matrix](registration-dependencies.md)
7. **Architecture.** RegistrationHttp adapts the wire contract. RegistrationService orchestrates identity, permission, affected resources, snapshot and intake. SubmissionPolicy admits instance data. RegistrationInbox is the trusted persistence capability implemented by the existing TDB2 owner. [Diagram](../registration-api.md)
8. **Contracts.** Version 1 accepts exact composition and an idempotency key with the RDF bytes. Receipts contain a UUID, actual intake state, provider, composition, SHA-256 digest, timestamp and location. The public receipt excludes the original bytes and authentication metadata.
9. **RDF representation.** UTF-8 N-Quads preserves named graphs with a line-oriented syntax. It avoids base directives, prefix declarations and nested list syntax. Version 1 admits two explicit graph names.
10. **Limits.** Intake counts raw bytes, quad events including duplicates, line and term lengths, explicit graphs and semantic references. The parser takes a local stream, fixes the language and disables URI resolution. The SHACL engine applies its existing limits and trusted shapes. Validation deadlines are cooperative. [Wire limits](../registration-api.md)

## Identity, effects and intake

11. **Authentication.** Each protected request authenticates the bearer token against the existing single-issuer ResourceServer. Protected startup also requires a usable local public JWKS.
12. **Preventive authorization.** The operation-level check resolves the local provider only for enabled grants with the signed scope and exact local permission. Each affected identity goes through the existing resource authorizer. Retry and inspection require contemporary permission checks.
13. **Affected resources.** The parser examines every quad. Subjects and ownership-sensitive relationship endpoints enter the affected set. Native controlled individuals and specifically classified reference and designation positions have distinct treatment. Blank nodes, default graphs, triple terms and unknown predicates fail.
14. **Authoritative ownership.** The installation administrator assigns exact IRIs to providers, including prospective identities. The TDB owner separately checks existing committed definitions and packaged collisions.
15. **Ownership rules.** A new identity needs a matching explicit assignment, confirmed absence and an authorized namespace. Existing identities require the mapped owner. Shared or missing assignments fail closed. Pending records supply no ownership facts.
16. **Immutable revisions.** Existing submitted definitions must match their stored statements. Revision and stable identities are subject to permission checks. Tests admit a successor referencing the original revision and reject conflicting reuse.
17. **Admission.** SHACL checks the selected ontology, current assertions, explicit reference pins and the proposed packet. The existing citation verifier checks local and external declarations. Only a complete conformant SHACL result permits intake. A supplied governance statement establishes no security authority.
18. **Concurrency.** The service clones submitted bytes and privately owns the parsed model. It inspects one snapshot. The writer checks that snapshot before validation and checks security context lifetime again after staging. A stale base aborts and can be retried.
19. **Inbox.** One internal graph stores receipt data, submitter, provider, original Base64 bytes, digest, fingerprint, admit decision, SHACL result, correlation, timestamp and reference snapshot. It uses the owner's existing TDB2 lifecycle. Earlier storage binaries cannot reopen a store containing the new internal graph.
20. **Lifecycle.** ADMITTED means the service committed a pending packet after its intake checks. Step 18.2 supplies no status transitions.
21. **Idempotency.** The submit slot is scoped by issuer and local provider. The fingerprint covers operation, version, composition, media type and digest. A matching retry returns the saved receipt even after the publication base advances. A changed fingerprint conflicts.
22. **Concurrent duplicate submission.** Duplicate lookup and insert share the writer transaction. The native HTTP regression submits concurrently, compares the response bodies and checks the durable registration. The admission semaphore returns 429 when both permits are occupied.

## External interface and deployment

23. **Endpoints.** POST /api/v1/registrations returns 202 for a new receipt and 200 for a matching retry. GET /api/v1/registrations/{registrationId} returns owner-scoped metadata. GET /api/v1/registration-context returns selected ontology entry points and release coordinates.
24. **HTTP controls.** Loopback binding, bounded connections, header budget, deadlines, eight workers, bounded queue, two intake permits and a global minute quota protect the listener. Tests exercise real sockets, header rejection, request timeout, parallel clients and rate limiting. External HTTPS termination belongs to the explicitly selected same-host proxy deployment.
25. **Errors.** Application errors use a bounded code and request correlation. The connector can disconnect before HTTP dispatch. Status lookup returns the same 404 body for an absent or inaccessible record. [Diagnostic table](../registration-api.md)
26. **Configuration.** The existing YAML reader accepts optional registration version 1 and exact assignments. Security, persistence and setup retain their existing formats. Registration settings are separate from lock intent.
27. **Startup and requests.** The explicit RegistrationHttp main takes installation directory, port and deployment mode. The guide includes an N-Quads body and PowerShell requests. Internal references and JSON schemas in the OpenAPI file were checked. [Operator guide](../registration-api.md) · [OpenAPI](../registration-v1.yaml)
28. **Audit.** Security decisions carry the request correlation and trusted identities. The HTTP outcome records the same correlation, bounded code and available registration UUID. SLF4J sink configuration controls delivery. The provider can retrieve durable receipts independently of audit retention.

## Verification coverage

29. **Native.** The isolated native installation registers authorized synthetic descriptions using the universal metamodel. A separate native regression exercises owner-only reads, rollback, replay, restart and SPARQL isolation.
30. **Banking.** The packaged banking example describes loan principal, loan identifier scheme, BIAN functional context, the exact contract and binding revisions, and governance. Its references point to the selected banking alignment edition. [Banking fixture](../../tests/packaging/banking-registration.ttl)
31. **Insurance.** The packaged consumer submits the existing policy, coverage, claim-status and undertaking descriptions. It preserves explicit local coverage and claim designations and checks upstream references against the selected ontology.
32. **Manufacturing.** The packaged consumer submits the machine-temperature descriptions, industrial equipment, batch and cargo fixtures. It preserves observation grain, temporal fields and IOF, SAREF and SOSA/SSN citations.
33. **Combined.** One cross-domain installation admits manufacturing and insurance under distinct provisioned clients. Both use the same endpoint, contract, store and idempotency key value.
34. **Protocols.** The native manufacturing fixture includes REST, MCP and A2A binding declarations. Verification compares reconstructed payload bytes without invoking a binding.
35. **Fourth provider.** The native harness provisions four identities and checks all four durable descriptions. Only fixture configuration and provider-specific resource names change.
36. **Pending isolation.** The HTTP regression checks identical snapshot metadata and absence of the pending subject in an ordinary semantic-union ASK. The packaged consumer compares the head and original bytes after reopening.
37. **Independent restart.** Separate JVMs own the store successively. Tests verify receipt identity, submitter client, admission base, payload, retry, receipt inspection and revocation after policy restart.
38. **Transactional failure.** The store regression exercises the final reauthorization callback throwing after the receipt and idempotency index were staged. The transaction aborts, the key is absent and the earlier receipt survives. The production POST returns its 202 only after the transaction method returns.
39. **Adversarial checks.** Actual HTTP checks cover absent, malformed, expired, wrong-issuer and wrong-audience tokens, unknown or disabled clients, local and token permission denial, identity headers, oversized messages, malformed RDF, prohibited schema, unresolved references, private graph names, HTTP method and path, and foreign receipt reads. Core security and RDF/XML regressions remain in their originating modules. Environment-specific power-loss behavior and a production TLS proxy were outside the local verification.
40. **Resource attacks.** Checks include a mixed unauthorized identity, missing assignment, an object-position component belonging to another provider, prefix manipulation, conflicting revision reuse and stale publication base. Blank nodes and schema types are rejected by the parser. Receipt acceptance never updates the assignment map. [Registration tests](../../libraries/karabakom-registration/src/test/java/org/karabakom/registration/RegistrationTest.java)
41. **Registry boundary.** A trusted consumer can retrieve a Pending by UUID, including original bytes, digest, identity, authorization, validation and snapshot. A future registry must resolve overlapping pending proposals and reauthorize and revalidate before a governed enterprise commit.

## Integrity, hygiene and deployment decision

42. **Native inventory.** The packaged checks retain ten distribution artifacts, seven universal modules, 51 classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 metamodel triples. The configured native union has 829 triples.
43. **Third-party integrity.** The harness compares packaged resource bytes with the checkout and exercises existing digest and corruption checks. All thirteen reported composition digests match the [accepted inventory](../multi-domain-verification.md). The ontology source tree has no diff.
44. **Persistent snapshots.** The five composition checks create historical snapshots, capture identities and membership, enable security and registration, admit pending content and reopen the same database. Earlier publications remain accessible through their original snapshot identities.
45. **Hygiene.** Reviewed the changed source and public entry points, Maven runtime tree, startup handling, graph inventories, receipt/error projections, installation harness and documentation. Checked new Java headers, added-file whitespace, repository status and credential patterns. OpenAPI YAML parsed, all internal references resolved and all embedded schemas passed JSON Schema meta-validation.
46. **Removed code and resources.** No baseline deletion was justified. The setup CLI, standalone security consumers, ontology loading and persistent composition checks still use their original public APIs and resources. The security permission logic was factored into one evaluator serving both existing resource checks and the service-level grant.
47. **Obsolete documentation.** Replaced future-only registration wording in the active banking and security guides and updated the active security diagram. Historical verification records and ADRs remain intact.
48. **Updated documentation.** README module structure and roadmap, provider security, enterprise persistence, banking guide, registration guide, OpenAPI contract, dependency assessment and this report.
49. **Preservation.** HEAD remains at the accepted Step 18.1 commit. The index is empty. The IDE added two registration encoding entries during the work, which were retained. No commits, tags, branches, releases or remote writes were created.
50. **Maven.** Temurin 27.0.1.0.2 and Maven 3.9.11 completed the offline clean verify in 2 minutes 48 seconds. Surefire recorded 511 engine, 18 setup, 20 persistence, 28 security and 6 registration cases. All 583 passed with zero failures, errors or skips.
51. **Packaged verification.** The final python tests/packaging/verify.py run exited 0. Thirteen ontology installations matched their recorded hashes. Five persistence compositions reopened successfully. Nine distinct registrations survived the packaged listener processes. The final harness closed each listener by normal JVM shutdown, checked its exit code, then reopened the database in another process with the selected JARs. The detailed scenario results appear in items 29 through 38.
52. **Final dependency assessment.** The version-scoped OSV query returned one remaining alert across 36 external resolved coordinates. A verbose Maven tree confirms one selected Thrift version. The two hostname-verification advisories are outside the final version range. [Assessment and limitations](registration-dependencies.md)
53. **Operational limitations.** Bearer replay, cooperative SHACL deadlines, an installation-wide request quota, administrator-maintained assignments and a single embedded database owner constrain this release. The OSV lookup is not a source audit. The generated-test-credential harness had no installed SLF4J logging provider, so its successful receipts demonstrate storage durability only.
54. **Production blockers.** TDB2 requires Thrift on a reachable persistence path. Reachability of the specific infinite-loop defect through admitted RDF remains unresolved. The compatible dependency retains that advisory. Production TLS termination, process isolation and workload-specific CPU, memory and disk budgets need deployment evidence. Keep unrestricted deployment approval withheld.
55. **Acceptance matrix.**

| Acceptance area | Result | Evidence or open condition |
|---|---|---|
| Native registration | Local pass | Native-only packaged descriptions and real HTTP |
| Banking registration | Local pass | Pinned references, contract, binding and governance |
| Insurance registration | Local pass | Four supported offerings and local designations |
| Manufacturing registration | Local pass | Equipment, temporal observations, batch, cargo and upstream citations |
| Combined-domain registration | Local pass | Independent grants and receipts sharing one installation |
| Authentication | Local pass | Real locally signed JWTs and protected startup |
| Preventive provider authorization | Local pass | Unknown or disabled provider, scope and local grant tests |
| Affected resource extraction | Local pass for v1 policy | Subjects, revisions, object effects, blank-node rejection |
| Authoritative ownership enforcement | Local pass | Exact assignments, existing definitions, namespace and stale-base checks |
| Secure RDF admission | Local pass for bounded profile | Fixed grammar, positive vocabulary, citations and SHACL |
| Durable intake | Local pass | TDB2 write transaction, independent reader and rollback |
| Idempotency | Local pass | Duplicate race, original receipt, changed fingerprint, cross-provider key reuse |
| Pending knowledge isolation | Local pass | Head equality, SPARQL absence and historical reopen |
| HTTP transport security | Conditional | Loopback limits, actual socket tests and explicit proxy mode. Production HTTPS deployment unverified |
| Production dependency boundaries | Structural pass, security finding open | Native-only runtime, one Thrift resolution, unresolved GHSA-8wv5-x4w7-5gww |

CONDITIONAL PASS — Limited unresolved findings remain.
