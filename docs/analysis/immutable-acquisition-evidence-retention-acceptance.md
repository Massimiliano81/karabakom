# Step 24.8.1.1 immutable acquisition evidence retention acceptance

**Decision: BLOCKED.** The authorized shared implementation is present, but mandatory critical gates remain open. This record does not revise the historical Step 24.8.1 Standard PASS, Step 24.7 PASS or Step 24.5.3 FAIL. Final Step 24.8.1 architectural acceptance and separate Step 24.8.2 authorization are not ready.

## Decision compliance and implementation

| Decision | Status | Evidence and limitation |
| --- | --- | --- |
| ER01 exact bytes | Implemented, partially qualified | The shared acquisition path passes the transport's original byte array to storage; no parse or normalization occurs before retention. OpenAPI and A2A direct fixture comparisons are in `WorkspaceTest`. MCP page fixture comparisons remain NOT_RUN. |
| ER02 existing persistence | Implemented | `ImportStorage` and `Tdb2KnowledgeStore` use the existing private workspace graph and TDB2 transaction. No new module, storage service or dependency. |
| ER03 integrity and immutability | Implemented, partially qualified | SHA-256 is checked before write and after read. Attempt replay compares receipt and base64 bytes. Rollback and defensive copy tests are in `WorkspaceTest`; tampering injection remains NOT_RUN. |
| ER04 authorized access | Partial | `ImportWorkspace.originalEvidence` checks the current owner read grant and source assignment. An independently assigned reviewer's narrow evidence access is not implemented or qualified. |
| ER05 history | Implemented, partially qualified | Missing original bytes on historical digest-only receipts produce `ORIGINAL_EVIDENCE_UNAVAILABLE`; a new retention-marked receipt missing bytes produces `EVIDENCE_INTEGRITY_FAILURE`. Historical upgrade profiles remain NOT_RUN. |
| ER06 shared contract | Implemented, partially qualified | OpenAPI, MCP discovery/pages and A2A all enter through `SecureAcquisition.acquire`. No public endpoint. MCP multi-page exact recovery remains NOT_RUN. |

The exact representation is a base64 RDF literal named `originalEvidence` on the existing private acquisition-attempt resource in `urn:karabakom:storage:import-v1`. Its owner key contains issuer, provider and source UUID; the attempt UUID completes the key. The receipt and bytes commit in one TDB2 writer transaction after a SHA-256 match. The application service obtains the digest from the stored receipt, checks source identity and the live owner grant, and returns a detached byte array. A conflicting replay fails. The store ceiling is one MiB, and the transport's configured document ceiling remains in force. Base64 increases private storage by about one third before RDF and database overhead. No credentials or transport headers are added to the record. Exact payloads can contain sensitive source fields, so source admission and current grants remain necessary.

An individual successful MCP response is retained even when a later page fails. A failed, denied or oversized response has no retained payload. The existing terminal-cursor requirement still governs whether a complete catalog draft exists. No semantic graphs, publication state, ontology content or metamodel term changed. Published snapshot IDs are checked by the existing workspace test.

## Qualification accounting

Focused execution on Temurin 27.0.1.0.2: `mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=WorkspaceTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` exited zero. The `WorkspaceTest` Surefire XML records 11 tests, zero failures, errors or skips. This is fresh evidence for the cases named below, not for unexecuted mandatory gates. An earlier Java 21 run failed against pre-existing Java 27 class files; a PowerShell argument quoting attempt failed before tests. Neither is acceptance evidence. The reactor contains 26 POMs by file count; the full dependency inventory was not compared.

| Gate | State | Evidence and outstanding work |
| --- | --- | --- |
| A exact-byte fidelity | NOT_RUN | OpenAPI JSON and A2A checks run in focused `WorkspaceTest`; YAML, MCP discovery and multi-page independent fixture comparisons are outstanding. |
| B integrity, atomicity, replay | NOT_RUN | Focused rollback, digest, replay, history and detached-buffer checks added; tampered persisted bytes, receipt substitution and failed-write cases need completion. |
| C authorization | NOT_RUN | Owner and foreign-owner checks run; independent reviewer, revocation, provider substitution, REST/MCP payload absence and unrestricted log inspection remain. |
| D boundaries | NOT_RUN | Existing bounded transport path reused; protocol-specific limit and interruption qualification remains. |
| E restart and cold restore | NOT_RUN | OpenAPI and A2A reopen checks run; archive and cold restore across all protocols remain. |
| F historical upgrade | NOT_RUN | Disposable digest-only receipt check added; five predecessor installation profiles and mixed-store archive/restore remain. |
| G regression and dependencies | NOT_RUN | Focused affected reactor test run only. Fresh complete 26-project reactor, 890 identity comparison and 55 coordinate/fingerprint comparison remain. No POM changed. |
| H independent review | NOT_RUN | No independent production-delta review has been obtained. Author diff inspection is self-review only. |

The five historical installation profiles require fresh upgrade verification because shared workspace persistence changed. The previous historical upgrade evidence cannot be reused without matching artifacts and scope. No previous acceptance report or retained original was modified. Banking, Insurance and Manufacturing semantic mappings remain outside the changed path; representative acquisition recovery in all three sectors remains unqualified. Semantic metamodel validation is NOT_APPLICABLE because no ontology or semantic admission behavior changed.

Changed files: `ImportStorage.java`, `Tdb2KnowledgeStore.java`, `ImportWorkspace.java`, `SecureAcquisition.java`, `WorkspaceTest.java`, `ROADMAP.md`, `docs/design/ecosystem-standards.md`, ADR 0029 and this report. Source and receipt are separate from exact original bytes, normalized private drafts, supplements, semantic assertions, independent review and published knowledge. A self-review of the changed paths found no new dependency, dead path, superseded workaround or unrelated cleanup. `git diff --check` exited zero. Independent full-delta inspection remains outstanding.

The outstanding reviewer boundary is an implementation gap. The other open gates are qualification gaps. Historical unavailability is a legitimate compatibility limitation, not an integrity failure. No architectural blocker requiring a new storage system has been identified. No subsequent roadmap increment was started.
