# Step 23.6.4 — Final MCP Discovery Server qualification

**Step 23.6.4 PASS.** Full Qualification on the working-tree source.

## Qualification decision

Recommend **overall Step 23 PASS** for the accepted Karabakom MCP Semantic Discovery Server profile. The clean reactor preserved all 683 test identities. All five installations, thirteen edition transitions, five recoveries, combined cold restore, seventeen historical discovery modes, governed banking and authority parity, reasoning workloads and all 55 independent HTTPS negotiation checks passed. The original cross-domain class query completed within the shipped 2,000 ms budget.

**Official suite FAIL, exit 1. Scoped product-level conformance PASS.** Every residual assertion retained its accepted disposition after the correction. No new maintainer disposition is required for this profile.

The slower first preparation observation remains in the evidence. After the other qualification workloads ended, two fresh JVMs took 1.719 and 2.587 seconds to prepare, compared with 1.698 and 2.446 seconds for two interleaved accepted-package JVMs. All four stabilized at 208 MiB. The no-session control stabilized at 150 MiB, yielding a fresh 58 MiB increment. Cross-domain launch-to-ready was 6.308 seconds versus the earlier 6.271 seconds. The paired measurements and closed heap show no material package-specific regression under this workload. They do not establish the individual cause of the 4.373-second observation.

Step 24 is ready for a separate maintainer authorization and remains on hold until then. Streaming, universal MCP compatibility and SDK tier certification remain unqualified. Production sizing, startup timeout policy, reasoning health monitoring and possible automatic recovery remain deferred to Step 26.

## Source, frozen inputs and execution order

The source is identified by the path and SHA-256 manifest entry.json under `%TEMP%/kb2364-1796364325960`. Four raw index paths were resolved from the filesystem. The live original FAIL report matched its required SHA-256 at entry. Builds and fixtures ran outside the checkout. The evidence includes the accepted 683 identities, input-check.json, expected.json and the historical acceptance requirements and pinned ADRs in inventory.json. Qualifying binaries came from one verified filesystem copy and one offline clean reactor. The historical acceptance criteria include the exact historical five installation identities, thirteen ordered edition pairs, five archive and composition pairs, seven packaged cases, seventeen legacy modes and frozen conformance inputs. The official suite was scheduled early on the completed artifact, alongside independent checks with separate installations. Timings are host observations. [Original Q01–Q36 and historical matrices](archive/historical-analysis-2026-12-12.zip "member: mcp-discovery-server-final-acceptance.md")

The accepted bootstrap and concept changes are documented in the [remediation](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation.md") and [closure](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation-closure.md"). The cross-domain incident, reasoning design, implementation and accepted operating limits are documented in the [persistence investigation](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md"), [reasoning assessment](semantic-reasoning-lifecycle-assessment.md), [implementation qualification](semantic-reasoning-lifecycle-implementation.md) and [persistence closure](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation-closure.md").

The runner reconstruction, scored and unscored obligations, weighted-JSON correction and maintainer dispositions are recorded in the [protocol remediation](mcp-protocol-conformance-remediation.md), [scoped qualification](archive/historical-analysis-2026-12-12.zip "member: mcp-scoped-conformance-qualification.md"), [negotiation qualification](archive/historical-analysis-2026-12-12.zip "member: mcp-http-content-negotiation-remediation.md") and [conformance closure](archive/historical-analysis-2026-12-12.zip "member: mcp-protocol-conformance-remediation-closure.md"). The live contracts are the [embedded listener](../adr/0022-embedded-mcp-https-listener.md), [resource server](../adr/0023-mcp-resource-server.md), [exploration](../adr/0024-semantic-exploration.md), [installed reasoning session](../adr/0026-installed-discovery-reasoning-session.md) and [operator guide](../semantic-discovery.md).

## Mandatory acceptance inventory

| ID | Mandatory requirement | Evidence | Fresh assessment |
|---|---|---|---|
| Q01 | Architecture and module boundaries | accepted source comparison, module inventory | PASS |
| Q02 | Java 27 reactor regression | java.json | PASS |
| Q03 | MCP protocol compliance | official, identity-wire, wire, scoped-production, scoped-tls, scoped-controls, scoped-patterns, scoped-fixture | PASS scoped / official FAIL |
| Q04 | Three-tool production catalog | native, banking, insurance, manufacturing, cross-domain | PASS |
| Q05 | Versioned tool contracts | concept-schema, native | PASS |
| Q06 | OAuth interoperability | security | PASS |
| Q07 | Machine-client authentication | identity-wire, security | PASS |
| Q08 | Route-specific audience isolation | security | PASS |
| Q09 | Scope and local grant enforcement | security, native, banking, insurance, manufacturing, cross-domain | PASS |
| Q10 | Zero Trust controls | identity-wire, wire, scoped-production, scoped-tls, scoped-controls, scoped-patterns, scoped-fixture | PASS |
| Q11 | Semantic Discovery | package, legacy-fourth, legacy-gold, legacy-edition, legacy-authority-None, legacy-duration-None, legacy-authority-banking, legacy-duration-banking, legacy-authority-insurance, legacy-duration-insurance, legacy-authority-manufacturing, legacy-duration-manufacturing, legacy-authority-cross-domain, legacy-duration-cross-domain, legacy-mapping-None, legacy-mapping-banking, legacy-mapping-insurance, legacy-mapping-manufacturing, history, sequential, mixed | PASS |
| Q12 | REST/MCP semantic parity | authority, governed, native, banking, insurance, manufacturing, cross-domain, history | PASS |
| Q13 | Concept exploration | native, banking, insurance, manufacturing, cross-domain | PASS |
| Q14 | TBox/ABox isolation | native, banking, insurance, manufacturing, cross-domain | PASS |
| Q15 | Authorized current description | native, banking, insurance, manufacturing, cross-domain | PASS |
| Q16 | Related-resource authorization | membership, cold, governed | PASS |
| Q17 | Historical description denial | membership | PASS |
| Q18 | Historical discovery compatibility | governed, authority | PASS |
| Q19 | Five installations | package, native, banking, insurance, manufacturing, cross-domain | PASS |
| Q20 | Thirteen composition transitions | package | PASS |
| Q21 | Five historical recoveries | recovery | PASS |
| Q22 | Combined cold restore | cold | PASS |
| Q23 | Knowledge Store integrity | cold, recovery, fault, history | PASS |
| Q24 | Runtime Registry | insurance, native, security | PASS |
| Q25 | Combined HTTPS lifecycle | security | PASS |
| Q26 | Independent MCP workflow | native, banking, insurance, manufacturing, cross-domain | PASS |
| Q27 | Operational security | security, mixed | PASS |
| Q28 | Audit | security, banking | PASS |
| Q29 | Packaged runtime | package, cold, governed, security, native, banking, insurance, manufacturing, cross-domain | PASS |
| Q30 | Dependency convergence | reactor.txt | PASS |
| Q31 | Dependency vulnerability assessment | osv.json, supply.json | PASS |
| Q32 | Licensing | supply.json and accepted licensing | PASS |
| Q33 | Documentation consistency | independent documentation inspection | PASS |
| Q34 | Engineering quality | source review, reactor | PASS |
| Q35 | Protected artifacts | preservation.json | PASS |
| Q36 | Git index preservation | indexes.json, preservation.json | PASS |

## Original blocker resolution

| Gates | Original failure | Accepted remediation | Fresh supporting evidence |
|---|---|---|---|
| Q03 | Nonzero runner and incomplete applicable controls | Scoped protocol closure and weighted JSON correction | Official 50-scenario run, 173 assertions, new HTTPS and fixture controls |
| Q05, Q06 | Invalid label and language admitted by contract, restricted client bootstrap failed | OAuth and concept remediation and closure | Draft 2020-12 positive and negative vectors, security profile and packaged negotiation |
| Q11, Q19, Q29 | Cross-domain ItemBatch class lookup reported persistence failure under the discovery deadline | Persistence and reasoning lifecycle remediation, ADR 0026 | Canonical packaged sector loop and independent sequential, historical and mixed ledgers. See fresh outcomes below. |

## Reactor and historical identity preservation

The offline Temurin 27 reactor completed clean verify, dependency convergence and runtime dependency tree. All 25 reactor projects succeeded. The multiset of Surefire class and case names matched all 683 accepted identities. Both directions of the multiset subtraction were empty. The canonical identity digest is `b1d15459b5a6bc1257a8a80c411828b407fd2b56969bf644b77c1654b4e53df7`. The entry and fresh inventories are in expected-identities.json, java.json and the isolated Surefire results. The aggregate contains zero failures, errors or skips.

| Module | Tests | Failures | Errors | Skips |
|---|---|---|---|---|
| root | 0 | 0 | 0 | 0 |
| libraries/karabakom-discovery | 27 | 0 | 0 | 0 |
| libraries/karabakom-duration | 0 | 0 | 0 | 0 |
| libraries/karabakom-engine | 514 | 0 | 0 | 0 |
| libraries/karabakom-mcp-server | 16 | 0 | 0 | 0 |
| libraries/karabakom-persistence | 27 | 0 | 0 | 0 |
| libraries/karabakom-provider-sdk | 19 | 0 | 0 | 0 |
| libraries/karabakom-registration | 9 | 0 | 0 | 0 |
| libraries/karabakom-registry | 12 | 0 | 0 | 0 |
| libraries/karabakom-runtime | 10 | 0 | 0 | 0 |
| libraries/karabakom-security | 31 | 0 | 0 | 0 |
| libraries/karabakom-setup | 18 | 0 | 0 | 0 |
| ontology | 0 | 0 | 0 | 0 |
| ontology/banking-edition-0.2 | 0 | 0 | 0 | 0 |
| ontology/edition-0.2 | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-banking-alignments | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-bfo | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-bian | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-fibo | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-insurance | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-iof | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-omg | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-saref | 0 | 0 | 0 | 0 |
| ontology/karabakom-ontology-ssn | 0 | 0 | 0 | 0 |

## Supply chain, licenses and vulnerability screen

The freshly built application SHA-256 is `af3f258abc1395f35d715861ca9a40c849b03866c1fbbfa661bb88681fe207cf`. All application and library ZIP entry payloads matched the accepted build. Whole-JAR fingerprints for newly built project artifacts can differ. The exact 65 dependency names and current hashes are in acceptance.json. supply.json binds each of the 55 external coordinates to the packaged filename, the previously reviewed checksum and local Maven coordinate. All matched. The effective runtime graph independently resolved the same 55 external coordinates. A supplemental graph-export invocation exited 1 before producing the graph. The argument-vector invocation in tree.py completed successfully without recompiling. This supports reuse of the binary licensing, attribution and notices review for these files. All external coordinates are releases. The alpha runner is test tooling outside the package. [Accepted licensing review](mcp-server-foundation-acceptance.md)

OSV Maven querybatch returned zero known advisory matches across 55 results at 2026-12-04T06:09:53.212793+00:00. osv.json retains the queried coordinates and results. The service did not return a database snapshot identifier. Coverage is limited to known advisories for the shipped Maven coordinates and excludes JVM, operating system, test and build tooling.

## Official conformance and assertion-level reconciliation

Runner 0.2.0-alpha.12 executed the frozen 2026-07-28 manifest against the corrected production package using renewable, exact-resource synthetic credentials, normal TLS and paced scenarios. Exit **1 (FAIL)**. The 50-scenario run recorded 66 scored passes and 36 scored failures, 15 unscored passes and 44 unscored failures. Seven skips, four warnings and one informational record bring the ledger to 173 records. The executable and YAML fingerprints are in input-check.json. renew-full.json records the inner exit, scenario totals and rate-limit observations. Each scenario directory retains sanitized check and wire ledgers. Resolution evidence is indexed in reconciliation.json by scenario, assertion ID, assertion name and occurrence. All 173 complete check projections match the historical authenticated run.

The table lists every residual failure. The detailed production probes, isolated fixture and normative rationale are in the previous closure and fresh controls. Streaming remains unqualified. The synchronous production path returned complete single JSON responses without protocol notifications in the no-log-level control. [Accepted assertion dispositions](archive/historical-analysis-2026-12-12.zip "member: mcp-protocol-conformance-remediation-closure.md")

| Scoring | Scenario | Assertion (occurrence) | Accepted disposition or unscored obligation |
|---|---|---|---|
| Scored | caching | sep-2549-prompts-list-caching-hints #1 | Conditional |
| Scored | caching | sep-2549-resources-list-caching-hints #1 | Conditional |
| Scored | caching | sep-2549-resources-templates-list-caching-hints #1 | Conditional |
| Scored | completion-complete | completion-complete #1 | Conditional |
| Scored | dns-rebinding-protection | localhost-host-rebinding-rejected #1 | Production |
| Scored | dns-rebinding-protection | localhost-host-valid-accepted #1 | Runner limitation |
| Unscored | http-custom-header-server-validation | sep-2243-server-decode-base64 #1 | No production input schema contained x-mcp-header in the fresh catalog inspection. These tool-parameter mirroring checks depend on an annotation. Standard encoded Mcp-Name remains applicable and has separate HTTPS evidence. |
| Unscored | http-custom-header-server-validation | sep-2243-server-no-xmcp-tool #1 | No production input schema contained x-mcp-header in the fresh catalog inspection. These tool-parameter mirroring checks depend on an annotation. Standard encoded Mcp-Name remains applicable and has separate HTTPS evidence. |
| Unscored | http-custom-header-server-validation | sep-2243-server-reject-invalid-param-chars #1 | No production input schema contained x-mcp-header in the fresh catalog inspection. These tool-parameter mirroring checks depend on an annotation. Standard encoded Mcp-Name remains applicable and has separate HTTPS evidence. |
| Unscored | http-custom-header-server-validation | sep-2243-server-reject-param-mismatch #1 | No production input schema contained x-mcp-header in the fresh catalog inspection. These tool-parameter mirroring checks depend on an annotation. Standard encoded Mcp-Name remains applicable and has separate HTTPS evidence. |
| Unscored | http-custom-header-server-validation | sep-2243-server-validate-param-match #1 | No production input schema contained x-mcp-header in the fresh catalog inspection. These tool-parameter mirroring checks depend on an annotation. Standard encoded Mcp-Name remains applicable and has separate HTTPS evidence. |
| Unscored | http-header-validation | sep-2243-header-name-case-insensitive #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-header-name-case-insensitive #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-accepts-whitespace-header-value #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-reject-invalid-headers #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-reject-invalid-headers #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-reject-invalid-headers #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-reject-invalid-headers #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Unscored | http-header-validation | sep-2243-server-reject-invalid-headers #1 | Earlier independent production HTTPS checks cover missing and mismatched method/name, whitespace, case-insensitive header names and case-sensitive values. The runner's raw header fixture uses plaintext. Its eight failures remain in the ledger. |
| Scored | input-required-result-basic-elicitation | sep-2322-elicitation-incomplete #1 | Conditional |
| Scored | input-required-result-basic-list-roots | sep-2322-list-roots-incomplete #1 | Conditional |
| Scored | input-required-result-basic-sampling | sep-2322-sampling-incomplete #1 | Conditional |
| Scored | input-required-result-capability-check | sep-2322-respect-client-capabilities #1 | Production |
| Scored | input-required-result-multi-round | sep-2322-multi-round-r1 #1 | Conditional |
| Scored | input-required-result-multiple-input-requests | sep-2322-multiple-inputs-incomplete #1 | Conditional |
| Scored | input-required-result-non-tool-request | sep-2322-non-tool-incomplete #1 | Conditional |
| Scored | input-required-result-request-state | sep-2322-request-state-incomplete #1 | Conditional |
| Scored | input-required-result-result-type | sep-2322-result-type-included #1 | Production |
| Scored | input-required-result-tampered-state | sep-2322-reject-tampered-state #1 | Conditional |
| Unscored | json-schema-2020-12 | json-schema-2020-12-tool-found #1 | The named schema diagnostic was missing. The versioned production schemas, packaged Draft 2020-12 validation, successful structured output and negative argument vectors are covered by the accepted native and banking evidence. |
| Scored | prompts-get-embedded-resource | prompts-get-embedded-resource #1 | Conditional |
| Scored | prompts-get-simple | prompts-get-simple #1 | Conditional |
| Scored | prompts-get-with-args | prompts-get-with-args #1 | Conditional |
| Scored | prompts-get-with-image | prompts-get-with-image #1 | Conditional |
| Scored | prompts-list | prompts-list #1 | Conditional |
| Scored | resources-list | resources-list #1 | Conditional |
| Scored | resources-read-binary | resources-read-binary #1 | Conditional |
| Scored | resources-read-text | resources-read-text #1 | Conditional |
| Scored | resources-templates-read | resources-templates-read #1 | Conditional |
| Scored | server-stateless | sep-2575-http-server-no-independent-requests-on-stream #1 | Conditional |
| Scored | server-stateless | sep-2575-missing-capability-http-400 #1 | Isolated fixture |
| Scored | server-stateless | sep-2575-server-no-log-without-loglevel #1 | Production |
| Scored | server-stateless | sep-2575-server-rejects-undeclared-capability #1 | Isolated fixture |
| Unscored | tasks-capability-negotiation | sep-2663-server-rejects-undeclared-client #1 | Discover omitted extensions. A client-only Tasks declaration still yielded synchronous search. Task methods tested with the client declaration returned 404/-32601. |
| Unscored | tasks-capability-negotiation | sep-2663-tasks-methods-non-declaring #1 | Discover omitted extensions. A client-only Tasks declaration still yielded synchronous search. Task methods tested with the client declaration returned 404/-32601. |
| Unscored | tasks-capability-negotiation | tasks-extension-advertised #1 | Discover omitted extensions. A client-only Tasks declaration still yielded synchronous search. Task methods tested with the client declaration returned 404/-32601. |
| Unscored | tasks-capability-negotiation | tasks-per-request-meta-opt-in #1 | Discover omitted extensions. A client-only Tasks declaration still yielded synchronous search. Task methods tested with the client declaration returned 404/-32601. |
| Unscored | tasks-dispatch-and-envelope | sep-2663-durable-create-strong-consistency #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-dispatch-and-envelope | sep-2663-legacy-task-param-ignored #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-dispatch-and-envelope | sep-2663-tasks-get-invalid-task-id-32602 #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-dispatch-and-envelope | tasks-immediate-result-shortcut #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-dispatch-and-envelope | tasks-result-type-complete-on-non-task-responses #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-dispatch-and-envelope | tasks-server-directed-creation-no-hint #1 | Completed core results need resultType. All three tools supplied it. The obsolete task member did not switch a supported search into task mode. tasks/result, tasks/get and tasks/list returned method-not-found. |
| Unscored | tasks-lifecycle | sep-2663-cancel-ack-empty-result #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | sep-2663-result-type-task-on-create #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | sep-2663-tasks-get-status-completed #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | sep-2663-tasks-get-status-failed #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | sep-2663-tasks-get-status-working #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | sep-2663-tool-error-uses-completed-status #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | tasks-cancel-terminal-idempotent-ack #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-lifecycle | tasks-sync-tool-call #1 | No task creation or polling capability. Ordinary supported search returned complete; a real tool failure returned complete with isError. |
| Unscored | tasks-mrtr-composition | sep-2663-mrtr-synchronous-before-task-creation #1 | No operation composes task creation with input requests. No such output occurred on supported calls. |
| Unscored | tasks-mrtr-input | sep-2663-tasks-get-status-input-required #1 | Poll, update and partial fulfillment require a task. Authorized tasks/get and tasks/update remained unavailable. |
| Unscored | tasks-mrtr-input | tasks-mrtr-partial-fulfillment #1 | Poll, update and partial fulfillment require a task. Authorized tasks/get and tasks/update remained unavailable. |
| Unscored | tasks-mrtr-input | tasks-mrtr-tasks-update-resumes #1 | Poll, update and partial fulfillment require a task. Authorized tasks/get and tasks/update remained unavailable. |
| Unscored | tasks-request-headers | sep-2663-routing-headers-accepted-on-tasks-get #1 | Standard Mcp-Method and Mcp-Name agreement still applies to real calls. Retained HTTPS mismatch checks gave 400/-32020. Matched task headers do not create a handler. |
| Unscored | tasks-request-headers | sep-2663-server-rejects-mismatched-mcp-name-on-tasks-get #1 | Standard Mcp-Method and Mcp-Name agreement still applies to real calls. Retained HTTPS mismatch checks gave 400/-32020. Matched task headers do not create a handler. |
| Unscored | tasks-request-headers | tasks-headers-tolerate-mcp-method-on-tools-call #1 | Standard Mcp-Method and Mcp-Name agreement still applies to real calls. Retained HTTPS mismatch checks gave 400/-32020. Matched task headers do not create a handler. |
| Unscored | tasks-request-state-removal | tasks-request-state-removal-setup #1 | No Tasks handle or state-removal handler. Core opaque-state rejection and direct authorization checked separately. |
| Unscored | tasks-required-task-error | sep-2663-server-returns-missing-capability-when-required #1 | No advertised task-required tool. The genuinely required client-capability error and its HTTP mapping were separately exercised by the diagnostic. |
| Unscored | tasks-wire-fields | tasks-no-early-ttl-expiry #1 | Task fields and TTL apply to created task objects. The production search returned a complete result without a task interaction. |
| Unscored | tasks-wire-fields | tasks-no-related-task-meta-on-inlined-result #1 | Task fields and TTL apply to created task objects. The production search returned a complete result without a task interaction. |
| Unscored | tasks-wire-fields | tasks-wire-field-renames #1 | Task fields and TTL apply to created task objects. The production search returned a complete result without a task interaction. |
| Scored | tools-call-audio | tools-call-audio #1 | Conditional |
| Scored | tools-call-embedded-resource | tools-call-embedded-resource #1 | Conditional |
| Scored | tools-call-error | tools-call-error #1 | Production |
| Scored | tools-call-image | tools-call-image #1 | Conditional |
| Scored | tools-call-mixed-content | tools-call-mixed-content #1 | Conditional |
| Scored | tools-call-simple-text | tools-call-simple-text #1 | Production |
| Scored | tools-call-with-progress | tools-call-with-progress #1 | Conditional |

The production baseline comprises Temurin Java 27, Apache Jena/TDB2 6.3.0, MCP revision 2026-07-28, official Java SDK 2.2.0, Jetty 12.1.15, Jakarta Servlet 6.1.0, Nimbus JOSE + JWT 10.9.1, Reactor Core 3.9.0 GA and Jackson BOM 3.2.4. The alpha.12 conformance runner executes in a separate Node process.

## Five installations and packaged runtime

| Installation | Expected composition identity | Packaged REST/MCP workflow |
|---|---|---|
| Native | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | PASS |
| Banking | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | PASS |
| Insurance | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | PASS |
| Manufacturing | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | PASS |
| Cross-domain | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | PASS |

The native, banking, insurance, manufacturing and cross-domain runs select their original domain imports. The package harness also exercises REST-only and MCP-disabled defaults, shutdown and store reopen. The security case covers both HTTPS listeners, TLS failures, bind conflicts and cleanup. Governed banking restores its independently pinned mapping archive. The original domain-pack business coverage and E02 month-end limitation continue to apply. [Domain coverage](semantic-discovery-final-acceptance.md)

## Thirteen composition transitions

| Selection | Expected predecessor | Expected successor | Exact observed pair |
|---|---|---|---|
| karabakom.example | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | 97ac0d71f462db5348acdc73d286c73459fc2fa38df6f90a5f430ad9e4025ad4 | PASS |
| financial | a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036 | a0ca089c1d144734e5fcb7a6737bea8cd7f4a5bd22c185b937820d7f8723f1ec | PASS |
| bian | 7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304 | a53cbe76442b6b430979c40402ab690b179e440ab02688400e82a144bbc6d593 | PASS |
| omg-classifiers | 08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494 | dd8684d92f4d791b770564afe4d12eea1b984b6eb65f92cc4ea3b9ac92137a0e | PASS |
| manufacturing | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | e8140655c06a2fca59b299521f8eca68915a6aad689eb33e2e90c9091995df04 | PASS |
| insurance | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | 3f40172017fbdb2f03167ea25bfd9254673e791e7e732ada58058a849d4d94b4 | PASS |
| bfo | 0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455 | f9f54c1e52b46adb4c4e1996b84300b6a1e2c4d8e96e69792f18ce41aece030c | PASS |
| ssn | 84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab | dc343b3f26c783751c58e84a6544f6b4be39632686b093772448a5b090f1c39c | PASS |
| saref | 20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186 | 4144413d9518dcdfa30cdaccb459da9cdd8e97b51668b589a046755a33c2c507 | PASS |
| iof | eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6 | 731584dd7820b6409acbd578aec103eff09deb1e0cfdbb978957e0097d7dc5a5 | PASS |
| iro | 6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689 | f401b8b3eb1445e1b2f0538c8a93ece2e05c5895bcf1aeb3ecc56ea440481b9a | PASS |
| cross-domain | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | 8f433f7a51678b96923cabae655fa47551116f4e3533f4caaee3dfb68359d609 | PASS |
| banking | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | e38775693365074a62268e18952c6ab9dde6abd1c722fddfb6845f00b4b85a43 | PASS |

The independent reviewer exercised 26 separate create/reopen JVMs across all thirteen successors. Each prepared and reused one session, verified a positive ontology comparison, preserved the snapshot and observed close. Both archived native editions reproduced 14 undeclared annotation-property findings per OWL 2 profile. review-successors/results.json retains the per-profile results. Setup checks cover compatibility and rejection on cold configurations.

## Five recovery scenarios and cold restore

| Selection | Expected archive SHA-256 | Expected composition | Restore and replay |
|---|---|---|---|
| karabakom.example | f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | PASS |
| banking | c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | PASS |
| manufacturing | ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7 | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | PASS |
| insurance | 19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40 | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | PASS |
| cross-domain | 4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317 | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | PASS |

All 316 original recovery files and the five original archives matched at preflight and after execution. The recovery driver checks snapshots, receipts, direct reopen where supported, fresh restore, application replay, writes and second reopen. Combined native cold restore was PASS. Its separate verifier compares the entire closed dataset by isomorphism after authenticated REST/MCP discovery. Evidence is in result-recovery.json and result-cold.json.

## Registration, governance, Runtime Registry and semantic parity

Governed publication and withdrawal PASS, authority and duration parity PASS, historical-only offering description denial and current successor control PASS. RegistrationService, persistence, runtime and discovery reactor tests in expected-identities.json cover ownership, receipts, idempotency, pending visibility, rollback, succession, fencing and expiration. The canonical paired client holds grants, snapshot and lease state stable and compares the complete ordered results, contracts, grants, authority, mapping, explanations and bindings. It validates evaluation times separately before discarding them from equality. The five profiles above and the eight-request historical replay establish the exercised scope. [Discovery contract](../semantic-discovery.md)

## Historical semantic workflows

| Legacy mode | Evidence outcome |
|---|---|
| fourth | PASS |
| gold | PASS |
| edition | PASS |
| authority-None | PASS |
| duration-None | PASS |
| authority-banking | PASS |
| duration-banking | PASS |
| authority-insurance | PASS |
| duration-insurance | PASS |
| authority-manufacturing | PASS |
| duration-manufacturing | PASS |
| authority-cross-domain | PASS |
| duration-cross-domain | PASS |
| mapping-None | PASS |
| mapping-banking | PASS |
| mapping-insurance | PASS |
| mapping-manufacturing | PASS |

The historical driver omits downstream invocation after binding selection. The fourth-provider and banking mapping fixtures renew synthetic credentials with the original scopes and lifetimes. Separate canonical drivers exercise governed banking, authority and duration, the manufacturing-only control and the eight-step historical replay.

## Production tool contracts, OAuth and HTTP negotiation

The enabled catalog is semantic_concepts, semantic_search and semantic_describe. The packaged class payloads match the accepted distribution and contain no diagnostic capability. The enabled catalog is grant-filtered, with independent checks on direct invocation. The lexical/exact, language, blank-label, class-kind, module, structured/text and UTF-8 cases use the accepted versioned schema. Authenticated search and description preserve historical compatibility and current-only detail. Timeout and infrastructure classifications are exercised separately in the semantic and fault checks. The independent schema driver passed its historical 29 valid and 54 invalid inputs. [OAuth remediation](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation.md")

The security and identity-wire fixtures qualify machine grant, trusted local JWKS, issuer, algorithm, lifetime, audience isolation, independent scopes, local consumer identity, least-privilege bootstrap and resource grants. The positive signed token received 200. The six individually signed negative wire controls received 401. Public protected-resource metadata remains available. Operational HTTPS requests required authentication.

All 55 independent checks passed (27 native, 28 insurance). The ledger retains label, HTTP status, content type and body size. It covers discovery, listing, all three tools, weights, exclusions, specificity, multiple fields, quoting, malformed/conflicting weights, byte limit and authentication precedence. Successful operations checked their complete JSON value against the control. [Canonical negotiation inventory](archive/historical-analysis-2026-12-12.zip "member: mcp-http-content-negotiation-remediation.md")

## Reasoning lifecycle, latency, startup and memory

The installation owns one ontology-only OWL Micro session, eagerly prepared through the existing engine before discovery readiness. The lifecycle probes cover serialized provider calls, deadline-aware acquisition and overrun, asserted class identity, installed individuals, enterprise ABox exclusion, provider poisoning, drain, disposal and recovery by restart. Enterprise publication preserves the prepared session. Closed dataset verification and snapshot checks exercise persistence isolation. [ADR 0026](../adr/0026-installed-discovery-reasoning-session.md)

| Workload | Transport | Successful calls | Min ms | Median ms | P95 ms | Max ms |
|---|---|---|---|---|---|---|
| Sequential | rest | 51 | 21.83 | 42.7 | 208.57 | 259.68 |
| Sequential | mcp | 51 | 21.26 | 42.4 | 287.4 | 373.22 |
| Eight-request history | rest | 16 | 26.81 | 61.37 | 206.66 | 206.66 |
| Eight-request history | mcp | 16 | 18.8 | 41.14 | 262.66 | 262.66 |
| Mixed inference | rest | 5 | 45.89 | 62.87 | 259.87 | 259.87 |
| Mixed inference | mcp | 5 | 28.03 | 62.37 | 293.9 | 293.9 |

Per-call ledgers retain start, phase, ordinal, transport, duration and semantic digest or controlled error. lifecycle-summary.json lists starts, integrity results, overload and unexpected observations. 0 unexpected error or over-budget observations across the indicated workloads. The shipped service budget remains 2,000 ms. The manufacturing control and five cross-domain starts are recorded separately. The historical matrix includes eight semantic requests per transport before and after reopening. The contention run uses two authorized consumers plus an expected overload rejection.

Launch-to-ready measurements in milliseconds use the canonical hosted probe.

| Selection | Control or current | Launch to ready (ms) | Error |
|---|---|---|---|
| native | previous | 2954 |  |
| native | current | 3085 |  |
| banking | previous | 5353 |  |
| banking | current | 6728 |  |
| insurance | previous | 4587 |  |
| insurance | current | 5867 |  |
| manufacturing | previous | 3056 |  |
| manufacturing | current | 3157 |  |
| cross-domain | previous | 4353 |  |
| cross-domain | current | 6308 |  |

The initial cross-domain preparation sample was 4,373 ms during overlapping qualification activity. The second same-JVM preparation took 1,796 ms. Sampled first preparation heap peaked at 534 MiB. Stabilized heap was 208 MiB, 58 MiB above the accepted 150 MiB no-session control. The second cycle stabilized at 209 MiB. Both cycles reached 143 MiB after close. The 90-second two-caller workload recorded 76,124 comparisons, zero semantic errors, median 2.009 ms, p95 4.409 ms and max 255.658 ms. Peak working set was 1,659 MiB (historical 1,661 MiB). The full sample series is retained. The successful workload supplies no portable throughput guarantee. The two-minute observational preparation allowance, Step 26 sizing, startup timeout policy, health monitoring and automatic recovery retain their accepted scope.

Paired run 1 (accepted), MEM opened=2568 prep=1698 total=4271 baseline=198 peak=534 ready=536 postGC=208 automaticGC=0 / LOADPOST heap=241 / CLOSED heap=143

Paired run 2 (fresh), MEM opened=2538 prep=1719 total=4263 baseline=218 peak=554 ready=554 postGC=208 automaticGC=0 / LOADPOST heap=241 / CLOSED heap=143

Paired run 3 (fresh), MEM opened=2829 prep=2587 total=5425 baseline=195 peak=531 ready=531 postGC=208 automaticGC=0 / LOADPOST heap=241 / CLOSED heap=143

Paired run 4 (accepted), MEM opened=2542 prep=2446 total=4994 baseline=195 peak=531 ready=531 postGC=208 automaticGC=0 / LOADPOST heap=241 / CLOSED heap=142

Paired run 5 (no-session control), MEM opened=2788 prep=0 total=2795 baseline=194 peak=194 ready=196 postGC=150 automaticGC=0 / CLOSED heap=142

## Independent final review and engineering hygiene

A separate reviewer inspected Q01–Q36, the accepted remediation sources, the original and new Java identity digests, the dependency tree and coordinate fingerprints, OSV coverage, the packaged profiles, transition and recovery tuples, cold-restore isomorphism marker, reasoning and memory observations, and the post-correction protocol checks. The reviewer independently executed the 13 successor create/reopen pairs and both archived edition checks. All 32 historical workflow outcomes matched their accepted transport, ordinal, semantic digest and category digest. All 55 ordered negotiation observations matched the historical ledger, including the deliberate repeated observation.

The reviewer reconciled all 173 official records, verified the 46 wire-schema successes and 25 independent HTTPS controls, and checked all 98 authenticated fetches for rate-limit or authentication interference. All 36 scored failures retain their individual dispositions (six production checks, two isolated fixture checks, 27 conditional cases and one runner limitation). All 44 unscored failures retain the obligations identified in the accepted profile. The isolated fixture still recorded 23 passes, two failures and five skips with exit 1. Its diagnostic tool does not ship.

The source review covered the outer MCP boundary and the shared discovery, security and persistence components. Static inspection of 23 production Java files found no single-type import used only by its declaration. The declared 2,000 ms deadline, weighted JSON behavior, deployment guide and ADR 0026 agree. The engine runtime tree excludes MCP and HTTP hosting dependencies. The production package has one SLF4J provider and one provider each for the SDK mapper and schema validator. The diagnostic overlay is a separate test artifact. The reviewed paths yielded no material dead code, unused dependency, obsolete workaround or documentation inconsistency requiring correction. This is a bounded hygiene review.

The reviewer flagged the first 4.373-second preparation observation. The paired follow-up and final review disposition are recorded with the startup results and acceptance decision.

The final independent reviewer verified all seventeen distinct legacy exits, the paired cold preparations, the fresh no-session control and the complete Q01–Q36 and residual-assertion accounting. The reviewer recommended Step 23.6.4 PASS and overall Step 23 PASS for the accepted profile, subject to the closing filesystem and raw-index comparison. No technical or maintainer acceptance decision remains open for Step 23.

## Protected files and Git indexes

The entry manifest SHA-256 is `4da4aa96968711166db94143c81a5fec10eda9ec47d71c0a639b53825ad0198f`. Filesystem comparison covered 1,882 pre-existing workspace files outside .git, including generated files, IDE files, source, tests, configuration, 349 ontology files, 72 existing analysis documents and 26 ADR-directory files. The original FAIL report remained byte-identical with SHA-256 `07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0`. Every entry file retained its hash. The closure report is the sole intended workspace addition. The isolated build, generated probes, ledgers and distillation of evidence live outside the repository. No existing workspace file was removed. Index preservation was checked independently from workspace file preservation.

| Raw index location | Unchanged SHA-256 |
|---|---|
| .\.git\index | 8c5efe663d08b67e4542b970b897bc9bbce6417b1d2c0cddfdce2721bdff156e |
| %TEMP%\kb236-final\copy\.git\index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |
| %TEMP%\kb2361-work\copy\.git\index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |
| %TEMP%\karabakom-236-4f4c0d39-d4e1-4cd0-95e2-a27242c1ef8f\checkout\.git\index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |

No Git command ran. The Step 22.8.2 per-command journal therefore contains zero entries. No staged-state comparison required Git to refresh the index. Other private Git metadata was outside the working-file manifest. No historical procedural exception was applied. A separate closing comparison includes the report addition and records any observed concurrent file changes in preservation.json.

## Reproduction and retained evidence

Use an isolated copy of the input manifest, Temurin 27.0.1 and Maven 3.9.11. The retained sanitized evidence bundle is `%LOCALAPPDATA%/Karabakom/qualification/kb2364-1796364325960.zip`. The execution directory is `%TEMP%/kb2364-1796364325960`. Use a new directory when repeating a run. pre.py and build.py record copy verification, offline empty Maven settings and the child environment. tasks.py, controls.py, supplement.py, package_only.py, measure.py and the independent review driver record the concrete fixture paths and sanitized projections. Do not replay drivers into the retained evidence directory.

```text
mvn -s <empty-settings> -gs <empty-settings> -B -o -ntp clean verify dependency:tree -Dscope=runtime
py -3.14 -B tests/packaging/verify-upgrade.py qualify <copy> <originals> <archives>
py -3.14 -B tests/packaging/verify-mcp.py --profile <profile>
py -3.14 -B tests/packaging/verify-mcp.py --mapping-fixture <pinned-banking-fixture>
py -3.14 -B tests/packaging/mcp_negotiation.py
py -3.14 -B tests/packaging/discovery/repeat_batch_class.py --root <copy> --cross-fixture <cross> --manufacturing-fixture <manufacturing> --ledger <new-file> [--historical | --inferred-contention]
py -3.14 -B probe.py renew
```

The authenticated runner arrangement using disposable credentials is in probe.py and renew.mjs. They renew an isolated credential for the canonical resource in memory and persist allowlisted check and traffic fields. Raw HTTP headers and bodies are outside the evidence contract. Rotation of the previously exposed credential is the maintainer's responsibility. Rotation remains unverified.
