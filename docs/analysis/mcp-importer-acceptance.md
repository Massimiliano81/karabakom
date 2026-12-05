# Step 24.7 MCP importer acceptance

**Decision: FAIL pending Full Qualification.** The implementation is retained for continued qualification. This report does not claim general MCP protocol compatibility or Step 24.8 authorization. The historical Step 24.5.3 FAIL remains unchanged.

## Implemented profile

The compiled importer uses modern MCP `2026-07-28` Streamable HTTP over an approved HTTPS destination. It sends `server/discover` and bounded `tools/list` requests only. The client supplies required version, method and client metadata on each JSON-RPC POST. The stock SDK HTTP transport is not used because it cannot enforce the installation's exact peer binding. The existing `OutboundDestination` verifies pinned DNS answers, TLS certificates and hostnames. `SecureAcquisition` supplies destination-specific bearer credentials, request budgets, audit events and immutable private receipts. No inbound token, tool invocation, prompt, resource, roots, sampling or elicitation operation is forwarded.

Each response must be one bounded `application/json` document. SSE, redirects, legacy versions, sessions and protocol fallback are unsupported. The discovery result must advertise `2026-07-28` and tools capability. The collector admits at most eight pages and 128 tools; duplicate names, repeated cursors, missing pages, inconsistent page cache scope, malformed JSON and nonterminal final pages fail without advancing the source head. Strict JSON decoding rejects duplicate keys. Acquisition success is metadata access and creates no runtime lease.

The adapter records source-local tool names, descriptions, optional titles, bounded input and optional output schemas and supported annotation hints. It retains private diagnostics for a missing or unsupported output schema. The initial publication converter accepts one required string input property and one required string output property in `structuredContent`, with a reviewed request-response READ contract and owner-supplied endpoint and labels. It emits an MCP protocol binding and exact argument/result correspondences through the existing immutable intent and registration services. More complex tool contracts remain private.

## Evidence and gate accounting

| Check | State | Evidence and limit |
|---|---|---|
| Restricted transport and exact methods | PASS | `McpTransportTest` uses a TLS fixture, pinned peer, mounted bearer, required headers and rejects `tools/call`, redirects, SSE and oversized JSON responses. Existing `AcquisitionTest` covers the shared TLS, peer and credential controls. The complete POST-specific adversarial matrix remains open. |
| Catalog normalization and selectors | PASS | `McpCatalogAdapterTest` covers a complete listing, exact capability/input/output selectors, missing output, duplicate tools, partial catalog, unsupported version, duplicate JSON keys and malformed JSON field types. |
| Three sector application workflow | PASS | `ImportPublicationTest#acquiredMcpToolUsesGovernedPublication` uses synthetic authenticated servers in Banking, Insurance and Manufacturing. It exercises private acquisition, English-3 evaluation, owner assertion, immutable intent, pending registration, independent approval, publication, MCP discovery, no native lease, atomic imported withdrawal, and private revision and normalization-receipt recovery after reopening the service. This is an in-process application check, not packaged HTTPS parity. |
| Existing OpenAPI and affected module regression | PASS | The settled complete reactor includes all existing integration, registration, native SDK and publication tests. The three MCP sector tests also passed as a focused run after adding receipt recovery. |
| Complete 26-project reactor and baseline identities | PASS | Final `mvn -o -B -q clean verify` exited zero on Temurin 27.0.1.0.2. The 63 Surefire XML suites contain 874 distinct test identities, zero failures, zero errors and zero skips: the accepted 862 plus 12 added MCP cases. Earlier development runs found and corrected sector fixture initialization and a source typo before this final pass. |
| Packaged REST/MCP discovery parity and 2,000 ms deadline | PASS | `py -3.14 tests/packaging/discovery/import_publication_parity.py` exited zero, including governed Banking, Insurance and Manufacturing imported discovery and the concurrent workload. `py -3.14 tests/packaging/verify-mcp.py` exited zero for the five existing installations and security cases. These harnesses exercise the qualified inbound discovery profile and existing imported OpenAPI fixtures; the three new MCP source workflows are exercised by the Java application test. |
| Complete packaged driver | PASS | `py -3.14 -X utf8 tests/packaging/verify.py` exited zero on the clean reactor artifacts. It exercised the native Provider SDK, five installation profiles, packaged HTTPS registration and discovery, restored stores, governed review and historical mapping. The subsequent MCP-only JSON type validation does not enter this driver; its affected tests passed in the final reactor. |
| MCP private revision recovery | PASS | Each new sector test reopens the service and recovers its MCP revision and normalization receipt. The packaged driver passed existing five-profile cold restore and historical checks. |
| Retained historical upgrade | PASS | Fresh `py -3.14 -X utf8 tests/packaging/verify-upgrade.py qualify . <retained-originals> <retained-archives>` exited zero on 5 December 2026. All five disposable copies passed direct logical comparison, archive verification, application replay, isolated writes and restored reopen. The retained originals and archives were not modified. |
| MCP-specific cold restore | NOT_RUN | The available tests do not cold-restore a newly acquired MCP revision. The application tests reopen each MCP private revision and normalization receipt, but do not exercise transfer into a new store. |
| Outbound security controls | PASS | Shared acquisition tests cover denied destinations, TLS, unauthorized peers, redirect rejection, credentials and limits. New MCP tests cover the restricted method, pinned peer, bearer, headers, redirects, SSE, oversized responses and malformed catalog fields. |
| Complete MCP-specific adversarial matrix | NOT_RUN | MCP POST-specific DNS rebinding, credential-isolation and all failure permutations were not executed. |
| MCP-specific packaged REST/MCP parity | NOT_RUN | The three MCP source workflows publish and query `DiscoveryService` in-process. No packaged HTTPS REST and inbound MCP comparison against those newly published MCP bindings was executed. |
| Dependency and advisory screen | PASS | No POM changed; an offline integration runtime tree was regenerated. The current packaged MCP classpath has 55 external Maven coordinates, the accepted inbound baseline count. A fresh OSV Maven querybatch returned 55 results with zero indexed matches on 4 December 2026. |
| New-dependency licensing review | NOT_APPLICABLE | No dependency was added. New Java sources carry Apache-2.0 SPDX identifiers. |
| Exact retained dependency inventory comparison | NOT_RUN | The retained baseline filename and digest inventory was unavailable for an exact comparison. |
| Independent critical-change review | NOT_RUN | The author reviewed the affected diff and corrected malformed response handling. An independent reviewer was unavailable in this task; the critical-change review gate remains open. |

## Findings and limitations

The pinned SDK 2.2.0 modern `DiscoverResult` uses `supportedVersions`; an initial parser and fixture incorrectly required `protocolVersion`. This was corrected and the focused tests passed. The first full reactor run found that the new sector test opened the persistent store before creating it. The fixture now initializes the store, and all three focused sector runs pass.

The final sector test timings were 20.880 s for Banking, 6.366 s for Insurance and 7.279 s for Manufacturing, including fixture setup and service reopen. These are workflow timings, not discovery latency measurements. The packaged parity run exercised the existing 2,000 ms discovery policy. The final reactor passed after tightening JSON-RPC response ID and metadata field validation, adding POST negative cases, and adding MCP private revision recovery.

The first profile rejects SSE despite the general modern transport permitting it. It does not support legacy MCP revisions or source synchronization. It retains no independent server identity when `server/discover` does not declare one. A tool without an output schema remains private; explicit owner-supplied output schema supplementation is not yet implemented. The current first-release conversion supports only the stated scalar shape. MCP-specific packaged parity, MCP cold restore, remaining adversarial cases and independent review remain open before an overall PASS.

The coordinate screen uses the [OSV Maven batch API](https://google.github.io/osv.dev/post-v1-querybatch/). Its zero-match result covers indexed package-version advisories at query time; it does not assess the JDK, operating system, private code or later disclosures.

A fresh 5 December 2026 `mvn -o -B -q clean verify` on Temurin 27.0.1.0.2 exited zero. The resulting 63 Surefire suites contain 874 distinct identities with zero failures, errors or skips. A fresh `py -3.14 -X utf8 tests/packaging/verify.py` on those artifacts also exited zero. The first attempted reactor command selected the shell's Java 21 and stopped at compilation before tests; selecting the installed Java 27 resolved that environment mismatch. The packaged driver generated a tracked Python bytecode file; it was restored to its entry state after the run. These fresh runs corroborate the earlier reactor and packaged results above without closing the MCP-specific gates.

## Changed-file inventory

| Area | Files |
|---|---|
| Restricted acquisition | `MetadataTransport.java`, `SecureAcquisition.java`, `McpCatalogAcquisition.java` |
| Workspace and mapping | `ImportWorkspace.java`, `McpCatalogAdapter.java`, `MappingTarget.java`, `MatchingEvidence.java` |
| Publication | `ImportPublication.java`, `OpenApiPublicationPacket.java` (added the MCP conversion branch without changing the OpenAPI branch) |
| Tests | `McpCatalogAdapterTest.java`, `McpTransportTest.java`, `ImportPublicationTest.java` |
| Documentation | `README.md`, `ROADMAP.md`, ADR 0027, `ecosystem-integration.md`, `ecosystem-import-controls.md`, `ecosystem-standards.md`, this report |

The reactor module count and installed ontology distributions remain unchanged. No new Maven module, database, registry or runtime dependency was introduced.
