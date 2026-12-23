# AR.10.0 — Baseline and lifecycle dependency inventory

23 December 2026 · AR.10.0.A inventory complete · AR.10.0.B NOT PASS · AR.10.0.C PASS WITH DOCUMENTED LIMITATIONS

Use the current code as the starting point for selective lifecycle redesign. Do not roll back. The historical AR.8 journal already keys qualification and confirmation by registration. D40 retains the human-only gate. Neither rollback resolves the central constraint.

## Frozen input and scope

| Reference | Value |
| --- | --- |
| Repository | Massimiliano81/karabakom, main |
| Source commit | [386ab75f — Test refactoring](https://github.com/Massimiliano81/karabakom/commit/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78) |
| Git tree | `1724de96cb1b34c330d9805665396e00054cf100` |
| Parent | `2ba3cf35916233373bb876542c167a4a17fef5e8` |
| Inventory | 1,293 blobs in the complete recursive tree. The 36 changed files since the parent include tests, documentation and ignore rules. No production Java or POM changed. |

The [ar-10-baseline tag](https://github.com/Massimiliano81/karabakom/tree/ar-10-baseline) identifies the immutable input. AR.10.0.A inspected the remote tree. AR.10.0.B verified isolated checkouts on GitHub Actions. AR.10.0.A and B changed no production code, tests, database or policy. The later test-only candidate is recorded separately below.

**D48.29, maintainer decision.** Future work need not migrate experimental pre-release data. Fresh disposable stores are acceptable. This removes a compatibility requirement only. It grants no permission to delete existing stores, credentials or audit records, weaken authorization, drop supported wire protocols, or remove recovery within the new format. Verify consumers before removal. Preserve Git history and the scope of previous acceptance evidence.

## Source and dependency baseline

All 214 tracked Java files under the nine libraries' src/main/java directories were read by pinned commit and checked against tree blob IDs. Counts include comments and blank lines, excluding a trailing newline as an extra line. Standalone ontology artifacts, Flutter, packaging and tests are outside the production Java denominator.

| Module | Files | Lines | Named types | Method estimate | Decision tokens | Direct internal dependencies |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| duration | 1 | 29 | 1 | 2 | 6 | — |
| engine | 91 | 7825 | 180 | 551 | 1199 | ontology |
| integration | 21 | 3393 | 52 | 197 | 1050 | engine, security |
| persistence | 18 | 9052 | 76 | 650 | 2182 | engine, setup |
| provider-sdk | 10 | 806 | 15 | 66 | 187 | duration |
| registry | 30 | 14183 | 196 | 865 | 4232 | engine, persistence, security, integration, setup, duration |
| security | 3 | 1125 | 16 | 102 | 329 | setup |
| server | 27 | 6429 | 65 | 344 | 1827 | registry, engine, persistence, setup, security |
| setup | 13 | 1945 | 29 | 141 | 509 | engine |
| **Total** | **214** | **44,787** | **630** | **2,918** | **11,521** | |

Static estimates strip text blocks, literals and comments. Types include named nested classes, records, interfaces and enums. Methods use line-anchored Java declaration patterns with a return type and a body or semicolon, excluding constructors. Annotations, complex signatures and formatting can affect these counts. The complexity proxy counts if, for, while, catch, case, && and || occurrences. It is not cyclomatic complexity. Compare like for like and inspect individual methods before moving code.

| File stem | Lines | Named types | Method estimate | Decision tokens |
| --- | ---: | ---: | ---: | ---: |
| Tdb2KnowledgeStore | 6589 | 24 | 370 | 1798 |
| SemanticRegistry | 3705 | 18 | 156 | 1075 |
| ProviderRegistry | 3273 | 56 | 195 | 1065 |
| EnterpriseSemanticCatalog | 1074 | 12 | 55 | 365 |
| ResourceServer | 1007 | 14 | 96 | 303 |
| AiProviders | 898 | 10 | 51 | 301 |
| OpenApiAdapter | 945 | 3 | 39 | 257 |
| ContractCompatibility | 528 | 13 | 42 | 226 |

The three largest decision counts belong to Tdb2KnowledgeStore, SemanticRegistry and ProviderRegistry. Together they account for 13,567 lines and 3,938 decision tokens. Treat the provider read model as a first-class consumer of approval changes. Do not infer dead code from file size.

The internal graph above is acyclic. Registry owns the runtime and discovery implementations as well as qualification. Server wires them. Integration does not depend on Registry or Persistence. Retain the SDK boundary. The nine POMs declare 18 distinct external non-test group/artifact pairs after excluding build plugins and dependency management. This is a static direct inventory, not a resolved runtime dependency closure.

- `com.google.code.gson:gson`
- `com.nimbusds:nimbus-jose-jwt`
- `io.modelcontextprotocol.sdk:mcp-core`
- `io.modelcontextprotocol.sdk:mcp-json-jackson3`
- `io.openapiprocessor:openapi-parser`
- `jakarta.servlet:jakarta.servlet-api`
- `org.apache.jena:jena-arq`
- `org.apache.jena:jena-core`
- `org.apache.jena:jena-shacl`
- `org.apache.jena:jena-tdb2`
- `org.eclipse.jetty.ee11:jetty-ee11-servlet`
- `org.eclipse.jetty:jetty-server`
- `org.eclipse.jetty:jetty-util`
- `org.slf4j:slf4j-api`
- `org.slf4j:slf4j-simple`
- `org.yaml:snakeyaml`
- `tools.jackson.core:jackson-core`
- `tools.jackson.core:jackson-databind`

## Lifecycle impact map

Line numbers refer to the frozen commit. KEEP protects a behavior. REFACTOR preserves a responsibility while adapting its consumers. REWRITE replaces the specified decision or identity rule. REMOVE marks a candidate after replacement and negative controls. UNCERTAIN requires evidence before removal.

| Boundary | Disposition | Dependencies, risk and required check |
| --- | --- | --- |
| Intake | KEEP / REFACTOR | ServerApplication 84, 131–178 wires RegistrationService, SemanticRegistry, runtime, discovery and ProviderRegistry. Keep authorized provider identity, immutable RegistrationInbox receipts, acquisition source and retry keys. Separate receipt, offering revision and instance identity. Verify replay for Native, OpenAPI, MCP and A2A. |
| Technical normalization | KEEP | Preserve adapter and MatchingSelectorAdapter coverage, declared target validation and original contract pins. MCP input is required. Optional output and A2A contracts must not become mandatory. Shared binding errors must be scoped before splitting decisions. |
| Qualification | REWRITE | SemanticRegistry 1152–1343 aggregates binding findings into one state. RegistryJournal 56–88 and Tdb2KnowledgeStore 1725–1819 key qualification and confirmation by registration. Decide per offering revision while retaining one source receipt. Split local failures from shared authorization and contract failures. |
| Mapping | KEEP / REFACTOR | Reuse EnglishCatalogAssessment, DeterministicMatching, EnterpriseSemanticCatalog and canonical uniqueness. Add scoped overrides only through common validation. Preserve edition and namespace grants. Detect collisions on synonym changes and conflicting resubmission. Never edit standard ontologies in place. |
| Assistance | REFACTOR | SemanticRegistry 1357–1359, 1424–1431 and SemanticJobs 93–101 schedule work by receipt and cancel on head changes. Test unrelated publication during inference and stale completion after a real dependency change. Preserve shortlist, semantic-v2 consent and transport limits. Model confidence is uncalibrated. No production unlock or automatic AI approval follows from this report. |
| Decisions | REWRITE | SemanticRegistry 2454–2510 enforces human confirmation and inspection for assisted cases. RegistryJournal.Confirmation stores reviewer fields. Model human and automatic authority separately from mapping provenance. Retain independent review when required, reject unchanged rejected proposals, recheck policy at commit and keep the publisher separate. |
| Transaction boundaries | REFACTOR | Tdb2KnowledgeStore 4783, 5774, 5813 handles reuse, rejection and pending reads. Preserve writer checks, audit, crash recovery and bounded pages. Prevent conflicting decisions during policy or ownership changes. Distinguish approved-but-unpublished from rejected or in Triage. |
| Compilation and replacement | REWRITE | SemanticRegistry 399–405 groups Native bindings by offering. Lines 460–472 mix the complete acquired document and target set into a revision. Preserve shared graph constraints and original provenance while scoping change detection. Apply REPLACE, COEXIST, withdrawal and supersession only to the intended offering set. |
| Reuse and availability | REFACTOR | SemanticRegistry 1530–1558, 2575–2616 and 2758–2813 recheck historical confirmation and publisher rights. RuntimeRegistry.PublicationPin and DiscoveryService 298–301 depend on eligibility. Test revocation, expired leases, replacement races and exact replay. Keep authorized REST/MCP discovery deterministic and free of inference. |
| Read models and operators | REFACTOR | ProviderRegistry 771, 2681, 3020, registry-v1.yaml 843–844, RegistrationHttp, ProviderHttp, Studio approvals.dart and triage.dart expose registration-level decisions or human confirmation. Separate origin, decision mode and publication status. Preserve D46 read limits, D47 presentation, localization and server-side authorization. |
| Provider SDK | REFACTOR | ProviderClient, RegistrationReceipt and runtime registration need per-offering outcomes without additional startup submissions. Check safe retries, partial success and lease eligibility before changing provider wire contracts. |

## Compatibility and test disposition

- **REMOVE after replacement** — the single mutable decision scope for otherwise independent offerings, unconditional human-only assumptions in policy-enabled paths, and tests requiring unrelated offerings to fail together. Retain human-only negative tests under the corresponding policy.
- **REMOVE candidate** — historical global policy digest acceptance in SemanticRegistry around 137, only if no current writer emits that form. Preserve rejection of unknown evidence. The legacyPosition checks at 1639 and 2762 currently fail closed.
- **UNCERTAIN** — withdrawImportedLegacy in Tdb2KnowledgeStore 5292/5390, the OpenAPI compatibility entry at RegistrationService 557 and ServerApplication.startLegacy. Trace live import, SDK, bootstrap and packaging callers. A legacy name does not prove a data migration dependency.
- **KEEP pending separate review** — human grant migration boundaries at Tdb2KnowledgeStore 370–451, evidence codec limits, runtime revocation, edition upgrades, audit and rollback. D48.29 does not authorize removal of these controls.
- **AFFECTED by future D48** — RegistryTest, StoreTest, QualificationCrashTest, AiInterruptionTest, provider projections, Studio review and packaged four-origin scenarios. Keep witnesses until replacement tests prove equivalent controls.
- **PREVIOUSLY UNQUALIFIED here** — mixed offering outcomes, selective dependency invalidation, automatic policy transitions, calibrated model decisions and manual override conflicts. Require new tests. No existing PASS transfers to these behaviors.

## Verification record

- **PASS, static inventory.** Reconciled all 449 rows of [TEST.1 disposition](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/docs/analysis/test-disposition.csv) to the tree. 447 retained paths and two intentionally removed Flutter captures. Verified physical line counts for all 312 retained code rows, totaling 66,431 lines. The CSV totals 1,111 Surefire invocations. RegistryTest is now 4,449 lines with 34 recorded cases. Path and line checks do not prove behavioral equivalence.
- **Historical evidence only.** [TEST.1](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/docs/analysis/test-suite-consolidation.md#verification-record) records a clean offline Maven verify over 23 projects, 1,110 passed and one environment skip, Flutter analysis and 120 passes in each of two orders, plus four Python tests. Count each case once. The initial Flutter reference failures were reported fixed. TEST.1 remains submitted for acceptance.

## AR.10.0.B — Baseline freeze and fresh ordinary regression

The [tag job](https://github.com/Massimiliano81/karabakom/actions/runs/51254164228/job/158320449255) checked the tree and created a lightweight tag without moving any existing tag. A separate read of `refs/tags/ar-10-baseline` resolved to the exact source commit above. The tag deliberately predates the assessment documents.

The reference jobs used Windows Server 2025 GitHub-hosted runners with read-only repository access. The workflow definitions ran from `ar-10-0-b`. Each checkout explicitly selected the tagged SHA and verified the tree and clean starting state. No application, test or fixture was edited. Dependency preparation and repeated test orders do not count as additional cases.

| Check | Evidence | Result |
| --- | --- | --- |
| Python | [I.4 scoring](https://github.com/Massimiliano81/karabakom/actions/runs/51254345650/job/158321051648) | PASS. Python 3.14.11 ran agreement, false-complete, integrity and second-pass checks. Four passed. |
| Flutter | [Analysis and expanded tests](https://github.com/Massimiliano81/karabakom/actions/runs/51254345650/job/158321051286) | PASS. Flutter 3.44.8 and Dart 3.12.2 resolved the lockfile, repeated resolution offline and reported no analysis issues. All 120 passed in normal order and with seed 42. |
| Flutter inventory | [Structured comparison](https://github.com/Massimiliano81/karabakom/actions/runs/51255083881/job/158323436959) | PASS. All 16 retained test files matched TEST.1. The two machine-readable runs had identical sorted file and case-name multisets. SHA-256 `b03bf5d4f5b8078ba50cda046e37558855b2d14a1188edf2eb6117075b9763d0`. |
| Java on default Windows checkout | [First reactor](https://github.com/Massimiliano81/karabakom/actions/runs/51254345650/job/158321051683) | FAIL. 687 invocations across 46 classes, one failed assertion and one skip. Maven stopped at Security. The incomplete XML inventory is a consequence of the stop. |
| Java with repository line endings | [Full Windows run](https://github.com/Massimiliano81/karabakom/actions/runs/51255237908/job/158323942701) and [summary](https://github.com/Massimiliano81/karabakom/actions/runs/51257793940/job/158332330094) | FAIL. 1,111 cases across 96 classes, eight assertion failures, two errors and one skip. |
| Java with repository line endings and canonical JVM temporary path | [Final full Windows run](https://github.com/Massimiliano81/karabakom/actions/runs/51258809135/job/158335684829) | FAIL. 1,109 passed, zero assertion failures, one HTTP I/O error and one expected skip. Counts matched all 96 TEST.1 classes. |

**Disposition — NOT PASS.** The tag is verified. The final reference set totals **1,235 cases, 1,233 passed, one error and one skip**. The error occurred in [McpFoundationTest.toolDispatchPreservesIdentityAndStrictJson at line 291](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-server/src/test/java/org/karabakom/mcp/McpFoundationTest.java#L291-L294). The client received no HTTP/1.1 response headers for a UTF-16 request before it could assert status 415. The single skip was `KeycloakCompatibilityTest.realMachineAndHumanTokensCrossProductionVerifierAndLocalGrants`, which requires external identity fixtures. The subsequent XML comparison rejected the same error. It did not expose a second failing case.

The [final workflow](https://github.com/Massimiliano81/karabakom/blob/6319ec0d82a21032ee7f190a84a9e5ea72eb47a2/.github/workflows/ar-10-0-b-platform.yml) used Temurin 27.0.1.1 and Maven 3.9.16. It populated the Maven cache, then ran `mvn -o -B -ntp clean verify` without a test filter. The sorted Java case and skip fingerprint was `1a332c33d615d2a31758508190317c5bfafdd6142b31cba78d2e37bbc5984347` in both 1,111-case runs. The reference jobs verified HEAD, tracked changes and the logical index before and after execution. The SHA-256 of `git ls-files -s -z` was `cc7d4f55ae55bd184a8fb287ec16ebec8a97c3be79ac25b54d2086d249287fb0`. The [cleanup commit](https://github.com/Massimiliano81/karabakom/commit/61a0b298a24c2d9834bf65de0d1c539eaed3dda9) returned the execution branch to the baseline tree. No workflow was added to main.

### Failure analysis on the same SHA

1. **Windows line endings.** [ResourceServerTest](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-security/src/test/java/org/karabakom/security/ResourceServerTest.java#L685) reads `config/security.example.yaml` and constructs invalid examples by literal string replacement. [The comparison](https://github.com/Massimiliano81/karabakom/actions/runs/51257793940/job/158332330094) showed 27 CRLF endings with the runner's default Git settings. Two replacements then left the original valid YAML unchanged. Both changed the input with `core.autocrlf=false`, and all 41 cases passed. Pin the fixture's line endings or normalize the test input and assert each mutation actually changes it in a separate fix.
2. **Temporary directory.** The [default Windows JVM](https://github.com/Massimiliano81/karabakom/actions/runs/51258323435/job/158334097224) reported a short-name alias in its temporary path. [Child process evidence](https://github.com/Massimiliano81/karabakom/actions/runs/51257987550/job/158332969088) points to `AiMaterial.check` at line 30. All seven [interruption tests](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-server/src/test/java/org/karabakom/registration/AiInterruptionTest.java#L35) exited 1 instead of the expected 73. The [Studio asset check](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-server/src/test/java/org/karabakom/registration/AdministrativeHttpTest.java#L535) received 404 instead of 200. With an explicit canonical `java.io.tmpdir`, [all seven interruption and ten administrative cases passed](https://github.com/Massimiliano81/karabakom/actions/runs/51258385187/job/158334293581). Preserve path and ownership checks. Use canonical test roots.
3. **MCP transport.** Different [McpFoundationTest](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-server/src/test/java/org/karabakom/mcp/McpFoundationTest.java#L121) requests received no HTTP/1.1 response headers across Windows runs. The full LF run affected `modernServlet` and `gateAndCleanup`. With a canonical temporary path, the focused run failed in `simultaneousConsumerContextsAndCapacity` at line 247. The 19 MCP cases passed in the Linux preparation run. This variation is unresolved. Capture server and connection lifecycle evidence for the 401, 403, 415 and capacity paths before changing retry or timeout behavior.
4. **Linux diagnostic.** [Ubuntu 24.04](https://github.com/Massimiliano81/karabakom/actions/runs/51258323435/job/158334097582) passed the four focused classes, then stopped at Setup after 627 invocations. [IdentityProviderConfigurationTest](https://github.com/Massimiliano81/karabakom/blob/386ab75fbf944b02ed8ed65e15e3a36fef0a3f78/libraries/karabakom-setup/src/test/java/org/karabakom/setup/IdentityProviderConfigurationTest.java#L146) sets the DOS read-only attribute and expects the editor to report read-only. It returned false. Isolate attribute semantics from effective write permissions. This is separate from the Windows count.

Targeted runs, interrupted reactors and retries are diagnostic evidence only. They are never added to the total or combined to replace a failing full run. The CSV supports per-class counts and the identity of the expected skip. The original host's per-invocation XML is not tracked, so exact Java name-by-name parity against that historical run is unverified. No test exclusion, application change or weakened security check was used. Packaged, live provider, dedicated performance and release qualification are outside AR.10.0.B.

**Gate at the end of B.** Diagnose the intermittent MCP response loss, then require a clean full regression on a separately identified candidate. Keep the existing tag fixed. Record any portability corrections separately from this baseline. No release or AR.10.1 implementation is approved here.

## AR.10.0.C — Test portability and baseline stabilization

[Candidate e5cf70cb](https://github.com/Massimiliano81/karabakom/commit/e5cf70cb6f84dc872cfc46ca8b3f4b0addee5c3a) descends from the AR.10.0.B report. The original tag stays at `386ab75f`. This increment changes six Java test files and one test-resource checkout rule. No production code, runtime policy, test exclusion, golden output or test timeout changed.

### What changed

- **MCP.** Header rejections could race a concurrent client body write. For the expected early refusals the test client now uses HTTP `Expect: 100-continue`. It can receive a final rejection before transmitting content. Status assertions remain in place, ordinary successful POSTs still send their bodies directly and no HTTP retry was added. [Five additional Windows runs](https://github.com/Massimiliano81/karabakom/actions/runs/51271274092/job/158376436877) passed 19 cases each on the same MCP source before the unrelated acquisition and checkout adjustments. This establishes fixture stability in these runs only. The original transport symptom for clients sending an immediate body on rejected requests remains unqualified. No server fix is claimed.
- **File identity.** Normalize CRLF in the test YAML before mutation and assert each invalid input differs. Canonicalize the JUnit root passed to the AI child process and the Studio handler. Use POSIX permissions where available and the DOS read-only flag otherwise, restoring the initial POSIX permissions. Preserve authorization and ownership checks.
- **Network identity.** The [first Linux reactor](https://github.com/Massimiliano81/karabakom/actions/runs/51271274092/job/158376436618) observed different local interface addresses for the accepted TLS socket and the connecting client. Assert the exact listener destination on the accepted socket and independently verify that the source address belongs to a local interface. The original requirement that the two addresses coincide was specific to a single-interface route.
- **Frozen comparison.** [Windows](https://github.com/Massimiliano81/karabakom/actions/runs/51272242219/job/158379571660) converted the AR.2 reference to CRLF. Pin LF for that file in `.gitattributes` to match the LF-delimited capture. The exact equality check and stored reference bytes remain unchanged.

### Evidence and limits

GitHub Actions checked out the candidate SHA and tree explicitly, separate from the temporary workflow commits. The initial Linux dependency download hit HTTP 429 before testing. The subsequent runners populated the cache online, then ran `mvn -o -B -ntp clean verify` without a test filter. The default Windows checkout used the runner's ordinary temporary directory.

- [Ubuntu 24.04](https://github.com/Massimiliano81/karabakom/actions/runs/51272426691/job/158380161905) passed the full reactor with Temurin 27.0.1.1 and Maven 3.10.2. All 96 Surefire class counts matched TEST.1. Of 1,111 invocations, 1,110 passed and only the external Keycloak integration was skipped.
- [Flutter 3.44.8](https://github.com/Massimiliano81/karabakom/actions/runs/51272426691/job/158380162322) passed analysis and all 120 cases in both normal and seed 42 order. [Python](https://github.com/Massimiliano81/karabakom/actions/runs/51272426691/job/158380162343) passed all four I.4 cases.
- [Windows with ambient DNS](https://github.com/Massimiliano81/karabakom/actions/runs/51272426691/job/158380162394) ran all 1,111 Java invocations. The original MCP, setup, fixture and comparison cases passed. Two TLS cases failed and one Keycloak case was skipped. [A fresh focused run](https://github.com/Massimiliano81/karabakom/actions/runs/51275713528/job/158390955661) reproduced the AI gateway latch timeout and the OIDC socket timeout before the expected certificate rejection.
- [Windows with local JVM resolution](https://github.com/Massimiliano81/karabakom/actions/runs/51276334836/job/158393006462) used a temporary hosts file only for offline JVMs. The [exact workflow](https://github.com/Massimiliano81/karabakom/blob/902c5238364e60418dd4b53d46f4ebd4b58306cc/.github/workflows/ar-10-0-c-regression.yml) maps localhost and the runner's own IPv4 addresses through `-Djdk.net.hosts.file`. It leaves system DNS, certificate verification and test timeouts intact. Both affected classes passed the focused check. The complete reactor then passed on Temurin 27.0.1.1 and Maven 3.9.16 with the same 96 classes, 1,111 invocations and single Keycloak skip as Linux. The controlled result does not prove a specific DNS root cause or a pass on Windows with ambient resolution.

**AR.10.0.C — PASS WITH DOCUMENTED LIMITATIONS for ordinary regression.** Count each case once across platforms and repetitions. Of 1,235 expected cases, 1,234 passed and one external integration was skipped. The final successful jobs verified the source SHA, tracked files and logical index. AR.10.0.B retains its historical NOT PASS. Review ordinary immediate-body refusals and environment-dependent TLS timing separately before release. No production transport, external Keycloak, live AI, packaging or release qualification is implied.

## Recommended sequence for AR.10.1

Define offering identity, shared failure scope and revision dependencies first. Next specify the journal, publication transaction and bounded read contracts together. Then address approval policy, Triage, overrides and optional assistance. Use a provider with 100 independent offerings and three local failures as the first acceptance example. Only the three should be blocked. Changing one isolated offering should not invalidate the other 99. A shared revoked grant must still block every affected offering. No implementation or production activation is authorized by this inventory.
