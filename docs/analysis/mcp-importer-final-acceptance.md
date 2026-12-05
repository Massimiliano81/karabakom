# Step 24.7 final MCP importer acceptance

**Executive decision: Step 24.7 PASS.** All mandatory Full Qualification gates passed or have admissible accepted targeted evidence. This separate decision does not revise the historical Step 24.5.3 FAIL or earlier Step 24.7 FAIL decisions. Step 24.8 is ready for explicit authorization and has not begun.

## Supported result and boundary

The restricted importer acquires modern MCP metadata over an authorized, peer-bound HTTPS destination. It sends `server/discover` and bounded `tools/list` JSON-RPC POST requests only, requires advertised version `2026-07-28` and tools capability, and accepts a single `application/json` document per response. It rejects SSE, redirects, legacy versions, sessions, protocol fallback, malformed envelopes and incomplete catalogs. Limits are eight listing pages, 128 tools, 65,536 bytes per response and 131,072 bytes across the catalog. No imported external tool is executed.

Private normalization retains exact technical selectors and diagnostics. The supported publication converter requires one required string input property and one required string `structuredContent` output property, with an owner-supplied endpoint and reviewed READ commitment. An authenticated owner may supplement an absent output schema with that exact scalar shape through `SemanticMappingService.manual`; the original acquired evidence remains unchanged. The supplement is bound to the source, draft revision, content fingerprint, composition, tool and authenticated owner, and is independently reviewed before publication. Incomplete and unsupported contracts remain private. There is no public REST supplementation API or additional lifecycle state. Studio is a future client of this application service.

## Qualification matrix

| Gate | State | Evidence |
| --- | --- | --- |
| Complete 26-project reactor | PASS | `mvn -o -B -q clean verify` on Temurin 27.0.1.0.2 exited zero; `%TEMP%/kb247-final-reactor.log`. 63 Surefire XML suites, 884 distinct identities, 884 executions, zero failures, errors or skips. The accepted 874 count is preserved with ten added identities; the Step 24.7 test-source history adds suites and extends `ImportPublicationTest` without deleting its earlier declarations. |
| Semantic admission, selectors and discovery | PASS | Fresh reactor coverage plus the accepted three-sector semantic pin and REST/MCP parity runs in [the closure ledger](mcp-importer-acceptance-closure.md). No ontology distribution or edition changed. |
| Secure acquisition and POST adversarial cases | REUSED | Accepted transport, DNS, TLS, credential, page, timeout, interruption, source-head and aggregate-limit results in [the closure ledger](mcp-importer-acceptance-closure.md). Production source and fixture inputs have not changed since those final targeted runs. |
| Six MCP cold restores | PASS | Fresh `py -3.14 -X utf8 tests/packaging/discovery/import_publication_parity.py --cold-restore` exited zero on final JARs; `%TEMP%/kb247-final-mcp-parity-cold.log`. Banking, Insurance and Manufacturing each passed published and withdrawn transfers into fresh stores, private acquisition evidence recovery, active REST/MCP discovery, withdrawn absence and replay consistency. |
| Packaged REST/MCP parity and 2,000 ms deadline | PASS | Both final-artifact parity modes exited zero: `%TEMP%/kb247-final-mcp-parity-cold.log` and `%TEMP%/kb247-final-mcp-parity.log`. Banking, Insurance and Manufacturing returned equivalent authorized REST/MCP bindings, exact pins, denied views and withdrawn absence. The Banking mixed workload performed 12 writes and eight HTTPS reads; maximum observed read was 56.6361 ms against the configured 2,000 ms deadline. |
| Mandatory packaged driver, five installation profiles and compatibility | PASS | `py -3.14 -X utf8 tests/packaging/verify.py` exited zero on the final reactor artifacts; `%TEMP%/kb247-final-packaged.log`. Native, Banking, Insurance, Manufacturing and Combined installations exercised SDK registration, governed review, REST discovery, runtime registry, Enterprise ABox persistence and authentication/authorization. |
| Existing OpenAPI acquisition and publication | PASS | `py -3.14 -X utf8 tests/packaging/discovery/import_publication_parity.py --source-type openapi` exited zero on final JARs; `%TEMP%/kb247-final-openapi-parity.log`. All three sectors passed governed imported REST/MCP discovery parity. Banking's 12-write/eight-read workload peaked at 57.7738 ms. |
| Inbound MCP three-tool server | PASS | `py -3.14 -X utf8 tests/packaging/verify-mcp.py` exited zero on final JARs; `%TEMP%/kb247-final-inbound-mcp.log`. Its native, Banking, Insurance, Manufacturing and Combined profiles exercised the existing catalog, semantic search, semantic concepts and semantic describe behavior, parity and security cases. |
| Historical upgrade and recovery | PASS | The previous five-installation result predates `ImportStorage.appendCurrentCandidate` and `Tdb2KnowledgeStore` changes and was not reused. Fresh `py -3.14 -X utf8 tests/packaging/verify-upgrade.py qualify . <retained-originals> <retained-archives>` exited zero; `%TEMP%/kb247-final-upgrade.log`. All five modes passed direct logical comparison, archive verification, replay, isolated writes and restored reopen on disposable copies. |
| Exact external dependency inventory | PASS | The retained 55-coordinate `supply.json` was compared with all current packaged MCP `target/lib` files and local Maven coordinate JARs; 55 matches, zero issues. No POM or dependency change. |
| Independent critical-path review | REUSED | The [closure ledger](mcp-importer-acceptance-closure.md) records independent supplementation review, correction of the source-head race, and independent re-review of atomic persistence with no remaining material finding. Later targeted changes affect tests and harnesses, not production behavior. |

## Final artifacts and evidence accounting

Final source revision: `c96bb92c9176a344a92cd9a1f56edb6075ecb1a7`. The reactor has 26 POMs. Final `0.1.0-SNAPSHOT` application JAR SHA-256 fingerprints are integration `160ef57f8c80464c18070de8baf44844e700f181efeb84fafd649ec7190a1569`, MCP server `92719895d25bb8df62f4c59444439c3bd2b731f951e8aca4f87916a10a8c39be`, discovery `b75095a55419b01484f14083a357267a8812719e9fa0fbfb27ea83dc23e92fb9`, and registration `3ab5df6c4fcec7838c30d620938582b1af3319fa2dc4cc6b7801259e6957e20d`. Native ontology JAR is `151346178149d1b74067dc2dec76bb13a293f295db2c3d58d6788de8cc45d11c`; FIBO `2e34ecde8e693aede411724d063353f9066ae0f8885fcbb31b2539ad47fc236b`; Insurance `8ca2e67d16da58f407f3d662fa648e7100f717d7b42ccf26c9fe47eaa438d195`; IOF `9c5aacb9220cefffc10c7bb6c3c45f25c3e222b4fb26941162d17b0c55dbe4d6`. These differ from the earlier targeted JAR fingerprints, so earlier packaged evidence is not directly reused for final artifact qualification.

The accepted targeted evidence covers destination authorization, isolated credentials, TLS peer verification, bounded metadata-only acquisition, owner isolation, immutable acquisition evidence, supplement provenance, independent governance, atomic candidate persistence, withdrawal and replay consistency, and no external tool execution. The fresh reactor exercises the corresponding Java suites. The exact dependency comparison remains applicable because the external coordinates and binary fingerprints match the retained inventory.

Six final cold-transfer archive fingerprints (published, withdrawn): Banking `09e526e3aebb65e6bd513272eed746c67e6911b65829be6f010b01b64c42f310`, `2ce491bef960a46614591870e80a29407c1abe2680337c2909cdc357ee1a2fea`; Insurance `ffe4c8865813c50c4711a5988ece22c9ce7185417d782afdd68d74e6ac0e3145`, `8341a5cc3b85a0979c2e0e45586792b3f96da417c332884c42cc4d5ed66d6c90`; Manufacturing `601789e587230e3b12ff1424cce0e47c091bd19ea3402031b512ea89da4a5d4c`, `a08c721a70af9d41070dc80dcf7c13ee2bcccaba07aee5ba050fad754ea59f14`.

Semantic scope was application admission and discovery, not an ontology edit. The fresh reactor exercised mapping and semantic validation suites. The fresh packaged driver, inbound server harness and MCP parity checked installed Banking, Insurance and Manufacturing composition pins, reviewed input/output correspondences, authorized discovery and denied visibility. The accepted targeted sector oracle and exact RDF pin assertions remain documented in the closure ledger. No new OWL term, SHACL shape or import closure was introduced.

The remaining profile limits are the restricted scalar input/output converter and bounded modern JSON catalog only. This decision does not claim unrestricted MCP compatibility, external provider interoperability, or production readiness.

## Review, changed files and authorization

The earlier independent reviewer found the missing-output-schema publication gap and non-object output handling. Both were corrected. Independent supplementation review found the source-head race; the atomic `appendCurrentCandidate` correction received targeted independent re-review with no remaining material finding. The final implementation delta after that review consisted of qualification tests and harness cases, including the aggregate POST limit fixture; no later production security or persistence change required another independent review. The accepted review and final documentation/delta inspection found no justified cleanup removal or new component. The architecture and 26-project reactor remain unchanged.

The Step 24.7 changed-file inventory relative to the Step 24.6 baseline `c5c164a` is:

| Area | Files |
| --- | --- |
| Integration source | `ImportPublication.java`, `ImportWorkspace.java`, `MappingTarget.java`, `MatchingEvidence.java`, `McpCatalogAcquisition.java`, `McpCatalogAdapter.java`, `MetadataTransport.java`, `OpenApiPublicationPacket.java`, `SecureAcquisition.java`, `SemanticMappingService.java` under `libraries/karabakom-integration/src/main/java/org/karabakom/integration/` |
| Persistence source | `ImportStorage.java`, `Tdb2KnowledgeStore.java` under `libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/` |
| Java tests | `ImportPublicationTest.java`, `McpCatalogAdapterTest.java`, `McpTransportTest.java` under the integration test path |
| Packaged harness | `tests/packaging/discovery/ImportPublicationSeed.java`, `import_publication_parity.py`, `mcp_parity.py` |
| Earlier documentation and decisions | `README.md`, `ROADMAP.md`, `docs/adr/0027-governed-ecosystem-integration.md`, `docs/design/ecosystem-import-controls.md`, `docs/design/ecosystem-integration.md`, `docs/design/ecosystem-standards.md`, `docs/analysis/mcp-importer-acceptance.md`, `docs/analysis/mcp-importer-acceptance-closure.md` |
| This final qualification | `README.md`, `ROADMAP.md`, `docs/design/ecosystem-integration.md`, `docs/design/ecosystem-standards.md`, this report |

The historical reports remain unedited in this final qualification. `git diff --check` passed after cleanup.

The qualified scope authorizes a maintainer to decide whether to start Step 24.8. No Step 24.8 implementation or qualification was undertaken here.
