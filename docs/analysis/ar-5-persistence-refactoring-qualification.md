# AR.5 Persistence Internal Refactoring qualification

## Scope and baseline

The maintainer accepted AR.4 at `3241a70bc89a26eba64690d5bd748eaa70d556f8`, including its qualification report and independent static architecture review. **AR.4 — ACCEPTED.** The checkout was clean on `main` at that commit before AR.5. AR.4 qualification was not repeated as a separate campaign. Its documented direct-consumer compatibility limitations remain, and listener assembly belongs to AR.6.

AR.5 follows ADR 0032 and AR-D04: internal extraction under the existing dataset, physical file owner, transaction coordinator, writer semaphore, lifecycle lock and persistent formats. The accepted AR.4 reference baseline was nine Java libraries, 23 Maven reactor projects, 964 tests and 73 suites. This is a persistence-critical change requiring Full Qualification.

## Responsibility inventory and extraction

| Responsibility | Before | After |
| --- | --- | --- |
| Dataset opening, marker and file lock, handoff, shutdown and failure retirement | `Tdb2KnowledgeStore` | Same owner and code path. Kept together because release and handoff coordination are tightly coupled. |
| Transaction nesting, read/write access, writer semaphore and lifecycle coordination | `Tdb2KnowledgeStore.transaction` and `executeTransaction` | Same sole coordinator. The collaborator calls this method; it never begins or commits a dataset transaction. |
| Enterprise snapshot catalog, definitions, canonical identity and historical format reads | `Tdb2KnowledgeStore` | Same code path. Snapshot publication spans catalog, governance and graph state atomically. |
| Registration inbox, workflow, steward, proposal, authority and review records | `Tdb2KnowledgeStore` | Same code path because these operations share expected-head and publication transactions. |
| Published membership, description and semantic projections | `Tdb2KnowledgeStore` | Same code path; discovery reasoning and graph reads remain attached to its lifecycle. |
| Source workspace, acquisition receipts, immutable evidence, supplements, candidates and clarification records | `Tdb2KnowledgeStore` | Package-private `AcquisitionRecords`, using the same dataset object and the owning store's transaction method. The store retains public `ImportStorage` delegates. |
| Restart, recovery and persisted-format compatibility | Store opening, format checks and existing harnesses | No implementation change to marker, graph names, field names, encoded records or format checks. |

The original store was 2,601 lines. It is now 2,226 lines, a reduction of 375 lines, with a 435-line acquisition collaborator. Twenty public acquisition operations delegate to the extracted implementation. The moved method bodies match the baseline; access on three workspace helpers changed from private to package-private so import admission can use them. Record keys, authorization rechecks, idempotency checks and serialization are unchanged. Import admission continues to read the same workspace through the collaborator within the store transaction. No generic repository layer, extra interface, Maven module or dependency was added. No obsolete acquisition implementation remains in the store. A narrowly scoped packaged discovery harness correction filters optional ontology JARs from its native-only classpath before asserting their absence; the negative assertion remains in place.

This extraction removes one cohesive responsibility from the store without splitting an atomic publication operation. The remaining large responsibility groups were inventoried but not extracted where doing so would distribute transaction-sensitive logic without a clear maintenance benefit in this change.

## Verification record

| Check | State | Evidence and limit |
| --- | --- | --- |
| Focused Persistence tests | PASS | `mvn -o -B -pl libraries/karabakom-persistence -am '-Dtest=StoreTest,PersistenceExecutionTest,TransactionFailureTest,Tdb2TermCompatibilityTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` on Temurin 27.0.1.0.2: 82 tests, zero failures, errors or skips. Log: system temporary directory `ar5-focused2.log`. |
| First focused attempt | FAIL | Initial compile exposed import admission's direct workspace helper dependency. The call now goes through `AcquisitionRecords`; the corrected focused run passes. Log: `ar5-focused.log`. An earlier attempt with JDK 21 failed upstream before Persistence and was superseded by Temurin 27. |
| Complete reactor | PASS | `mvn -o -B clean verify` on Temurin 27.0.1.0.2: 23 projects succeed; **964 tests in 73 current-module suites**, zero failures, errors or skips. Log: system temporary directory `ar5-reactor.log`. Stale `target` reports in three removed AR.4 module directories were excluded from the count. |
| Packaged five-profile persistence and recovery | PASS | `python -B tests/packaging/verify.py` completed all five profile create, restart, export, cold restore, verify, Registry reopen and replay sections. Log: `ar5-packaged.log`. The driver later exited 1 in the final discovery subcommand for the native-only classpath error below; this is a section-level PASS, not a whole-command PASS. |
| First final discovery subcommand | FAIL | Its native-only classpath assertion found optional ontology JARs inherited from the Registry test classpath. The harness now filters those JARs before applying the same assertion. Log: `ar5-packaged.log`. |
| Corrected final discovery | PASS | `python -B tests/packaging/discovery/qualify.py` exited 0 on Temurin 27 after the classpath correction. Authority, duration, governed discovery, native review and sector mapping scenarios passed, including authorization negatives, rollback, restored history and changed grants. Log: `ar5-discovery-final.log`. The earlier five-profile packaged sections were unaffected by this correction and were not repeated. |
| Historical persisted-data compatibility | NOT_RUN | The five retained original installations and export archives named in the older acceptance record are absent from their recorded temporary path. The current five-profile cold restores establish compatibility with stores created in this checkout, not with those historical originals. |
| Independent review | NOT_RUN | An independent reviewer was unavailable; the complete change is author reviewed. |
| Logical repository integrity | PASS | HEAD remains `3241a70bc89a26eba64690d5bd748eaa70d556f8` on `main`; the logical index and HEAD each have 1,065 entries, staged inventory is empty, and `git diff --check` passes. A tracked Python bytecode file generated by the packaged run was restored byte-for-byte from HEAD. No staging, commit, branch switch or push occurred. Physical index verification was not performed. |

The focused tests cover rollback, nested callbacks, concurrent use and shutdown, immutable evidence, snapshot publication and stored-term compatibility. The complete reactor also covers Registry acquisition, publication and discovery behavior. The five-profile packaged sections and corrected discovery qualifier cover current-format restart, cold export and restore, snapshot readback, publication visibility, authorization rechecks and rollback. They do not prove compatibility with the missing historical originals. No ontology content, English-3, normalized technical contract, graph identifier, stored format or public Persistence interface was intentionally changed, so separate English-3 parity and ontology composition campaigns are not applicable.

## Execution efficiency and recommendation

The extraction was performed as one cohesive batch. A focused Persistence run followed it; the complete reactor was started only after the focused compile correction and passing targeted tests. Existing test and packaged harnesses were reused. The packaged driver reached every five-profile recovery section before a final discovery harness classpath error; only that affected final subcommand was rerun. No assertion was weakened. The author reviewed the complete task diff, including the new collaborator and this report. **Definitive recommendation: do not accept AR.5 yet.** The required historical-original compatibility check is NOT_RUN, so Full Qualification is incomplete. Independent review remains a documented limitation if it cannot be obtained.
