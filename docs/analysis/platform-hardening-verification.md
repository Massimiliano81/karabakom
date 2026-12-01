# Step 18.3 remediation and deployment qualification

Assessment date: 2026-12-01. Scope: the single-owner embedded registration process under Temurin 27, selected ontology JARs, verified installation, local JWKS and direct TLS. The Step 18.2 conditional decision is preserved in its original report. [Step 18.2 verification](registration-verification.md)

## 1–7. Baseline, advisories and implementation

1. **Repository.** Branch main, HEAD `54ffb87b673061a565b1806038b93e6ed26ae596`. The user’s index contained 24 Step 18.2 paths. There were no unstaged changes or untracked files at preflight. The accepted implementation was the index over HEAD. A disposable export with the working copy's original resource bytes supplied the baseline reactor. An initial archive experiment exposed CRLF conversion of a literal test fixture. Restoring those exact baseline bytes in the scratch export allowed the original suite to run.
2. **Previous runtime.** The five library POMs, common parent and ten ontology artifacts were inspected. Engine used ARQ/SHACL 5.5.0, setup added YAML/Gson, persistence used TDB2/DBOE and registration combined persistence and security with JDK HTTP. Security’s narrowed setup dependency kept Jena/Thrift outside its runtime. Direct Jena imports occurred in 73 engine, five persistence and three registration source/test files at preflight. [Per-module inventories](platform-runtime-inventory.md)
3. **Upstream audit.** The table below includes vendor findings independently of the OSV response. Evidence comes from the Apache project advisory and release records and the Maven-specific GitHub advisories. Reachability describes the reference process. Embedded library consumers choose their own inputs.
4. **Candidate.** Jena 6.3.0 requires Java 21 or later. Maven resolved its published JARs and Thrift 0.25.0 through the configured repository. The upstream TDB2 transport returns a new TConfiguration. Inspection with javap of the resolved TDB2 JAR confirmed the constructor call and return in getConfiguration(). Ordinary node writes, aborts and restarts exercise that path. The earlier 5.5.0/0.24.0 combination failed at precisely this method. Selecting Jena’s own dependency eliminates the need to pin 0.24.0. [Jena downloads](https://jena.apache.org/download/) · [Tagged transport source](https://github.com/apache/jena/blob/jena-6.3.0/jena-tdb2/src/main/java/org/apache/jena/tdb2/store/nodetable/TReadAppendFileTransport.java) · [Thrift releases](https://thrift.apache.org/download)
5. **Versions.** Jena modules 6.3.0, libthrift 0.25.0, SLF4J 2.0.20, Gson 2.15.0, SnakeYAML 2.7 and Nimbus 10.9.1. Setup's direct Gson and both direct SLF4J consumers match the Jena runtime. The production tree has one resolved version per artifact, with optional sector distributions supplied by the installation. SLF4J still needs an operator-supplied sink.
6. **Compatibility edits.** Registration uses the current RIOT parser API and rejects RDF version directives, triple terms and directional strings outside its existing contract. The original bytes remain in the inbox. The XML loader retains mandatory DTD, external-resource and XInclude protections. Only schema-location hints on the RDF wrapper can be removed before strict RIOT parsing. The existing reasoning test continues to assert the exact provider version.
7. **Superseded overrides.** Removed the root Thrift dependency-management override and the duplicated engine SLF4J property. No shadow implementation, dependency exclusion for TDB2 or private fork is involved.

| Advisory | Affected and fixed version | Code, reference exposure and disposition |
|---|---|---|
| CVE-2026-43869 / GHSA-7pwc-h2j2-rjgj | Thrift through 0.22.0, fix 0.23.0 | Client TLS hostname checks. Java transport classes transitively present. The listener uses JSSE. Both baseline and selected versions include the correction. [Advisory](https://github.com/advisories/GHSA-7pwc-h2j2-rjgj) |
| CVE-2026-41603 / GHSA-gf47-qgg5-9g9q | Thrift before 0.23.0, fix 0.23.0 | Java client TLS peer verification. No outbound Thrift client in the reference adapter. Fixed dependency present. [Advisory](https://github.com/advisories/GHSA-gf47-qgg5-9g9q) |
| CVE-2026-43871 / GHSA-8wv5-x4w7-5gww | Thrift before 0.24.0, fix 0.24.0 | Affected 0.23.0 Java codec was in the persistence path. HTTP accepts N-Quads, and TDB2 reads/writes Thrift internally. Upgrading to 0.25.0 closes the prior blocker by version. [Advisory](https://github.com/advisories/GHSA-8wv5-x4w7-5gww) |
| CVE-2026-124324 | Jena through 6.2.0, fix 6.3.0 | ARQ federation present. Fuseki administration absent from the deployment. No client SPARQL endpoint. |
| CVE-2026-120502 | Through 6.2.0, fix 6.3.0 | Jena Thrift input size handling. Registration controls serialization, while stored RDF nodes use Thrift. Upgrade supplies the upstream decoder correction. |
| CVE-2026-103333 | Through 6.2.0, controls in 6.3.0 | Expression evaluation is present. Installation-controlled queries and shapes may use it. Expensive valid work still requires resource budgets. |
| CVE-2026-97893 | Through 6.2.0, fix 6.3.0 | Property path optimizer is present on query/validation paths. Updated optimization reduces costly cases. |
| CVE-2026-86155 | Through 6.2.0, fix 6.3.0 | SHACL executes during intake. Shapes come from the accepted installation. The update restricts federation in validation. |
| CVE-2026-86156 | Through 6.2.0, fix 6.3.0 | Graph operations in SPARQL Update. ARQ is present, and registration exposes only data intake and receipt/context reads. |
| CVE-2026-86154 | Through 6.2.0, fix 6.3.0 | Turtle-family readers are installed. Packaged Turtle is trusted. External descriptions have a restricted N-Quads grammar. Updated parser limits recursion. |
| CVE-2026-61372 | Through 6.1.0, fix 6.2.0 | SPARQL Update URL access. No external update route. The selected release includes the fix. |
| CVE-2025-50151, CVE-2025-49656 | Fuseki through 5.4.0, fixed in 5.5.0 | Administration and configuration upload components absent. |
| CVE-2023-32200, CVE-2023-22665 | Jena 3.7–4.8 and 3.7–4.7 respectively, controls in 4.9 and 4.8 | Historical ARQ script integration. Both deployed library versions are later. |
| CVE-2022-45136 | SDB through its final 3.17.0 | Legacy JDBC backend absent. |
| CVE-2022-28890, CVE-2021-39239 | RDF/XML in 4.4.0 and through 4.1.0 respectively | Outside the versions considered. Hardened local XML parsing is retained. |
| CVE-2021-33192 | Fuseki 2.0–4.0 | Web UI absent. |
| Vendor-listed Log4j issues including CVE-2021-45105 and CVE-2021-44832 | Affected Log4j bundled with Jena before 4.4.0 | No Log4j implementation in the assessed registration closure. Assess any deployment-provided logging backend separately. |

Jena ranges follow Apache’s advisory page. The fixes apply to the selected coordinates. Restricting request syntax, using trusted shapes, and limiting CPU, memory and disk remain separate controls. [Apache Jena security advisories](https://jena.apache.org/security/advisories.html)

## 8–17. Semantics and durable state

8. **RDF.** Packaged and standalone loaders, classpath resolution, catalog aliases, provenance graphs, term comparisons and blank-node isomorphism are exercised by the engine suite. The registration grammar restricts the newer parser explicitly.
9. **SPARQL.** Existing scoped SELECT, ASK, CONSTRUCT and explorer regressions run against ARQ. Packaged consumers reconstruct enterprise graph packets and query two historical snapshots.
10. **Reasoning.** OWL Micro retains scoped asserted/inferred behavior and the provider-version identity follows the selected runtime.
11. **SHACL.** The engine runs the existing shape profiles for native and optional domains. Intake still validates a scoped snapshot under the single writer and rolls back a failed final authorization.
12. **Ontologies.** Ten distribution artifacts, seven universal vocabulary modules, 51 classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 metamodel triples. The native installation also includes its root document. The packaged harness compares source bytes with JAR contents and exercises the accepted digest and catalog checks.
13. **TDB2.** Five closed originals were created with the Step 18.2 runtime. Full logical N-Quads exports used separate cold copies and included the storage index and inbox. The five archives contain 3,864 quads. Both the export and the reloaded dataset were checked by whole-dataset isomorphism. [Store identities, graph counts, snapshot lineage, receipt identities and payload digests](platform-store-inventory.md) All five direct-open comparisons succeeded on disposable copies. Direct-open and reloaded copies each passed the same application checks. Each of the nine original receipt IDs appeared twice across 18 authenticated replays. A rejected staged write left its key absent. A fresh intake remained isolated, a subsequent enterprise commit extended the head, and another JVM reopened both. Direct-format results are synthetic observations. A second export from fresh cold copies produced the same five SHA-256 digests.
14. **Upgrade.** The supported rehearsal reloads into a fresh store. Each recovered installation uses its exact original lock and sector-specific packaged runtime. The packaged consumer checks history, then sends the saved payload under fresh credentials and the original idempotency key.
15. **Recovery.** Schedule a maintenance window, preserve a cold backup, export from a second copy, verify the archive, restore into a fresh directory, verify again, then inspect application history and receipts before switching traffic. Roll back using old binaries and the cold backup. [Executable procedure](../platform-deployment.md#store-upgrade-and-recovery)
A deliberately incorrect archive digest aborted a fresh restore. The resulting directory had an empty marker, failed verification, and a second restore refused to overwrite it.

16. **History.** Each original has three snapshots. Membership and original parent chains are included in the exported index. The banking consumer checks historical contract/binding pins and REST, MCP and A2A protocols at both relevant snapshots.
17. **Inbox.** Nine original payloads across the five stores retain their issuer, provider, digest, original receipt and idempotency record. A matching authenticated retry returns the saved receipt. Admission stays separate from publication.

## 18–30. Deployment and operations

18. **HTTPS architecture.** Direct JSSE termination uses JDK HttpsServer, one administrator-provided PKCS12 identity, one listener and the existing JDK limits. The JWT security layer remains the sole source of caller identity.
19. **Executable deployment.** Start RegistrationHttp with the installation path, TLS port and `https` mode. Provide the keystore and a restricted password file. Loopback is the default TLS bind. [Commands and certificate requirements](../platform-deployment.md)
20. **Transport verification.** The integration test launches a separate JVM, uses a disposable certificate and explicit client trust, and exercises the real socket. Cases include untrusted chain, wrong hostname, plaintext on the TLS port, missing security material, successful admission, authentication denial, replay and receipt ownership.
21. **Workload.** Verified application boundaries include payload and quad size, malformed input, slow requests, oversized headers, concurrent admission, repeated requests and rejection at the durable inbox ceiling. Concurrent full submissions hold permits through validation and commit. Existing receipts remain accessible at the ceiling. Timeouts on an HTTP exchange do not terminate arbitrary JVM work.
22–26. **Packaged multi-domain results.** The table gives the selected ontology inventories. All providers use the same security and persistence code.

| Domain | Documents | Named graphs | Quads | Old receipts | Composition identity |
|---|---:|---:|---:|---:|---|
| Native | 8 | 8 | 829 | 4 | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` |
| Banking | 202 | 17 | 164985 | 1 | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` |
| Limited insurance | 195 | 13 | 155595 | 1 | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` |
| Manufacturing | 17 | 14 | 13743 | 1 | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` |
| Manufacturing and insurance | 204 | 19 | 168509 | 2 | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` |

27. **Runtime matrix.** Engine has 27 external coordinates, setup 28, persistence 34, security 3 and registration 35. The direct TLS reference adds only JDK modules and the selected local ontology distributions. The resolved TDB2 JAR SHA-256 was `89dc74833d91df3804f5cbc04612a570038f1cb9c06c7c2253597c8696393520`. The libthrift digest was `0d79412164e2f48dcaab541e23a324dac44ea4574c8aa4ea1261c72fc69e73c0`. [Exact coordinates and SHA-256 digests](platform-runtime-inventory.md)
28. **Final vulnerability assessment.** OSV's Maven batch endpoint returned zero matches for the union of resolved external runtime coordinates on 2026-12-01. The registration external closure digest is `9744be147343a4d6e1e4587e494da1e64a24f1d3dfe500644ae9ca2630c50a28`. Vendor findings were evaluated above. This lookup excludes the host, JDK, deployment-added agents, logging backends and future disclosures.
29. **Residual risks.** Bearer replay until expiry, global-rate-budget contention, certificate lifecycle, expensive validation, heap/native allocation and disk exhaustion require operational controls. Provider policy changes activate on restart.
30. **Deployment limits.** Single process, local lock-capable filesystem, trusted administrators and offline packaged resources. Operators own certificate issuance, firewalling, CPU/RSS caps, disk quotas, supervision, alerting and recovery rehearsals. Plaintext local proxy mode is outside the direct TLS qualification.

## 31–39. Review and acceptance evidence

31. **Hygiene.** Reviewed the Maven dependency paths, runtime entry points, parser restrictions, XML settings, TLS initialization/cleanup, writer transaction, legacy inbox counting, test source launchers and operational documentation. The resolved registration classpath has 35 unique external JAR names matching the inventory. Both `git diff --check` and `git diff --cached --check` exited successfully. New files were checked separately for whitespace and generated artifacts. No generated database, private key, bearer credential or intermediate build log is included in the change.
32. **Removed obsolete code and resources.** Removed the old Thrift pin, duplicated logging version and retired parser API call. The original XML preflight was replaced at its existing entry point. The old three-argument storage configuration constructor still serves existing callers. No public module, ontology artifact, catalog entry or verification fixture needed deletion.
33. **Removed obsolete documentation.** Replaced the proxy-only active listener diagram and startup description, stale runtime versions and pending deployment-review wording. Historical measurements, ADRs and acceptance reports retain their original release numbers.
34. **Updated documentation.** README and roadmap, engine, reasoning, SHACL, persistence, provider security, registration guide and OpenAPI, deployment/recovery instructions, dependency inventory, cold-store evidence and this remediation report.
35. **Preservation.** All 336 tracked files under ontology matched the legacy checkout byte for byte. Historical Step 18.2 reports and the user's staged changes were preserved. Remediation changes are in the working tree. No Git reference was created or moved.
36. **Offline reactor.** Temurin 27.0.1.0.2, Maven 3.9.11, `mvn -o -B clean verify` succeeded. Engine 511, setup 18, persistence 21, security 28, registration 9. Total **587 passed, zero failures, errors or skips**. A multiset comparison of JUnit class/method identifiers kept every one of the original 583 cases. Four additional cases cover the TDB term codec, two unsupported RDF 1.2 inputs and the direct HTTPS service.
37. **Independent packaging.** The harness selects only the required ontology artifacts, verifies the source-to-JAR bytes and exercises installations in separate JVMs. All 13 installations reproduced the published composition hashes and counts. All five persistence and registration compositions passed with nine fresh durable submissions. The cross-version runner additionally compares the entire old dataset with an archive and tests metadata reconstruction, retry, rollback and extension of the original lineage on disposable copies.
38. **Production limitations.** Certificate issuance and revocation policy, client trust distribution, audit sink, network ACLs, calibrated CPU/memory and disk quotas, supervision, monitoring and customer-scale backup/restore remain deployment responsibilities. Single-process socket and admission limits cannot guarantee per-request CPU isolation or prevent one provider from consuming the shared budget. Scope the approval to the verified profile.

39. **Final acceptance matrix.**

| Area | Result | Acceptance evidence |
|---|---|---|
| Dependency remediation | PASS | One Jena 6.3.0 family and upstream Thrift 0.25.0. All three Thrift findings are fixed by version. The vendor matrix includes the eight named Jena findings. |
| Semantic compatibility | PASS | All baseline tests retained, 13 identical composition identities/inventories, unchanged vocabulary and third-party bytes, RDF 1.2 admission restrictions exercised. |
| Persistent storage compatibility | PASS for the cold reload path | Five original stores, 15 historical snapshots and nine prior receipts compared. Full dataset isomorphism, scoped queries, original bytes, rollback, new writes and restart succeeded. Binary downgrade is unqualified. |
| HTTPS reference deployment | PASS | Real JSSE client and dedicated listener, trusted certificate, unsuccessful untrusted and wrong-name handshakes, plaintext rejection, fail-closed startup, JWT and receipt checks. |
| Resource-exhaustion protection | PASS within reference limits | Verified body/quad/header, socket, admission, rate and inbox ceilings. Customer CPU, resident memory and disk isolation require host enforcement. |
| Security regression verification | PASS | 587 tests and the independent packaged and upgrade harnesses completed successfully. Pending intake stays outside published views. |

Next roadmap phase: Step 19 — Semantic Registry.

PASS — Step 18.3 complete. Security Remediation & Platform Hardening accepted for the verified deployment profile.
