# Step 23.6.2.2. Installed ontology reasoning lifecycle

## Executive summary

**Step 23.6.2.2 technical qualification PASS. Step 23.6.2 architectural acceptance CONDITIONAL.** One installation-owned session eliminated per-comparison preparation from hosted discovery. The final package passed all 32 historical responses, 100 original cross-domain ItemBatch calls and both manufacturing controls. All 672 previous test identities passed in the 673-case reactor. Cross-domain preparation took 1.950 s and added an estimated 58 MiB of stabilized whole-JVM heap. Measured memory and readiness costs and the earlier Git inspection exception remain open for maintainer disposition.

## Scope and implementation

The production comparator now prepares OWL Micro during discovery construction. The store already owns the loaded ontology engine. This moves the recurring cost of unequal ordered comparisons ahead of readiness. Qualification covers Standard regression, semantic equivalence, lifecycle and concurrency. The architectural disposition remains CONDITIONAL. Overall Step 23 remains FAIL and Step 24 remains on hold. [Decision](../adr/0026-installed-discovery-reasoning-session.md) · [Baseline assessment](semantic-reasoning-lifecycle-assessment.md)

| Responsibility | Implementation and contract |
|---|---|
| Installed composition | Installation.configuredStorage supplies the loaded engine and composition identity. Tdb2KnowledgeStore.connect verifies the store inventory. The comparator asks that engine for QueryScope.ontologyUnion(). |
| Semantic input | SemanticEngine.openSession delegates to ReasoningEngine.open. KnowledgeGraph.readReasoningInput copies the selected descriptors and distinct triples, including installed individuals. Enterprise packets stay in the separately owned TDB2 dataset. OWLMicroReasonerFactory creates the same Jena provider with the same distinct input cap of 200,000. |
| Ownership | Tdb2KnowledgeStore.prepareDiscoveryReasoning acquires the lifecycle write lock. Before preparation its session reference is empty. Successful synchronous preparation publishes a ready session. Calling prepare again returns with the same context. A preparation exception marks it unavailable. |
| Readiness | DiscoveryService construction requires successful preparation. DiscoveryHttp.routes allocates the one RuntimeRegistry and closes it on constructor failure. RegistrationHttp.startDiscovery attaches the routes before exposing listeners. McpApplication optionally attaches its companion to the same primary service. REST-only follows the same initialization path. |
| Serialization | Tdb2KnowledgeStore.compareOutputClasses acquires a fair interruptible gate for an unequal pair, then the lifecycle read lock. A waiter holds neither a store lock nor a TDB2 transaction. The hosted transports share the existing one- or two-slot discovery admission limit. There is no executor or work submission queue in the comparator. |
| Timing | DiscoveryService.search creates one deadline before selecting the authorized description. Both acquisitions consume that deadline. The store recomputes remaining nanoseconds, SemanticMatcher.Work.ground checks the cumulative explorer allowance, and ReasoningSession.entails clamps each provider call to the smaller remaining allowance and session operation ceiling. A late synchronous result is discarded. Interruption preserves the interrupt flag. |
| Observable context | SemanticMatchResult.request records the comparison options. ReasoningContext records the immutable installed scope, graph build, descriptors, provider version and session preparation/operation ceilings. Timing values and session ceilings can differ from fresh per-request preparation. Evidence origin, direction, availability, completion and ordered witnesses remain consequential. |
| Failure and close | Native provider failure disposes the poisoned model. The store checks the session state and matcher completion before returning. REST and MCP expose unavailability through their existing error envelopes. Closing marks the store unavailable before obtaining its write lock, drains active operations, closes the session and releases the dataset, ownership channel and installed ontology. Recovery opens a new installation. |
| Standalone callers | The public store comparison remains available outside a discovery service. With no hosted session installed it opens a private session for an unequal pair. Equal IRIs always follow asserted-only kind validation. The explicit general engine session and exploration APIs retain their own ownership. |
| Authorization and publication | Only class IRIs, declared comparison policy and ontology data cross the comparator boundary. DiscoveryService.search still obtains grants, a detached authorized snapshot, revision-specific mappings, authority and runtime observations for the request. Its bounded ordered-pair cache lasts one search. The final head check detects concurrent publication. No caller grant, identity, response, enterprise triple or runtime lease enters the session. |

~~~mermaid
sequenceDiagram
    participant H as Registration / discovery bootstrap
    participant S as Installation store
    participant E as Installed SemanticEngine
    participant R as OWL Micro session
    H->>S: Prepare before service construction returns
    S->>E: Open installed ontology union
    E->>E: Copy in short ontology READ
    E->>R: Prepare detached inference model
    R-->>S: Ready
    H->>H: Attach REST and optional MCP
    H->>S: Unequal pair with absolute search deadline
    S->>S: Timed gate then timed lifecycle read lock
    S->>R: Directional match with remaining budget
    R-->>S: Evidence or failure
    S->>S: Check expiry and release locks
    H->>S: Close and drain
    S->>R: Dispose
~~~

## Workload and criteria

The final package must pass five separate cross-domain JVM starts with 20 sequential ItemBatch calls each, alternating REST/MCP, plus two manufacturing controls. Start two reopens the store from start one. The historical workload uses eight ordered sector bodies on each protocol twice, with a closed-store verification between starts. The oracle pins the composition, head and SHA-256 of compatible, conditional and rejected arrays with their complete contents, ordering and truncation. Timestamp varies by observation. The distinct-consumer contention case uses four simultaneous Item pairs and one Batch pair with a more restricted MCP caller. A subsequent eleventh admission must be rate limited. All attempts have ledger entries, with no request retries. The one-minute pause respects the installed rate window. The acceptance threshold is zero unexpected failures or semantic differences and a 2,000 ms service deadline. Client wall time includes TLS, protocol and serialization.

Lifecycle tests must distinguish a queued expiry, a provider overrun, a waiting interruption and a provider failure, and demonstrate safe reuse or restart. The supplemental two-caller store workload records every actual inference comparison and exercises repeated close/reopen. The heap and startup experiment uses the same Temurin 27, G1, 256 MiB initial heap and 2,500 MiB maximum for control and candidate. Separate packaged hosted runs measure process launch to both routes ready. Results are local to the exercised workload.

## Semantic equivalence, transactions and recovery

The independent store probe compared six ordered cases across native, banking, insurance, manufacturing and cross-domain, then six more on reopened cross-domain. All 36 normalized comparisons matched their fresh-session controls, including scoped graph descriptors, asserted query and row counts, forward/reverse assessments, relationship set, evidence paths, term kinds, ground triple, status and origin. Cross-domain ItemBatch identity and Batch require zero ground calls. Item retains the two negative ground observations. The wrong-kind property remains unsupported for a class request. Application to DigitalAsset exercises positive inference on the native vocabulary. General property matching remains covered by the engine regression.

ReasoningEngine.open ends the ontology read before binding and preparing. Enterprise reads in Tdb2KnowledgeStore.describe collect detached active and historical reference models. No reasoning call retains a TDB2 transaction. The real-store catalog rehearsal exercises publication during a search, historical schema pins, denied resources and live registry availability. The banking governed fixture and native authority fixture exercise changes in mapping approval/revocation, registration, publication and withdrawal, grouped historical schemas, successor durations, authority and REST/MCP parity. The persistence suite covers failed writes, rollback and reopen. Restored archive digests and post-shutdown verification check persistent integrity independently of successful discovery. The 13-transition and five-recovery matrix belongs to Step 23.6.4.

## Packaged historical requests and concurrent consumers

PASS. All 32 calls returned the expected ordered result, once per protocol on each of two starts. Each ordinal had one normalized full-response digest across both protocols and starts. All responses cited the restored composition and snapshot 58350b79-076d-47eb-9a34-6818ed1fc39e. The categories match the authoritative five-second control. Across all 32 the minimum, median, nearest-rank p95 and maximum were 18.83, 59.47, 428.58 and 583.68 ms. Both closed archives verified. The following are client wall times from the first final-package start. The earlier assessment's published two-second failing sequence is the before comparison for class requests.

| Ordered request | Compatible / conditional / rejected | Previous REST ms | Current REST ms | Current MCP ms |
|---|---|---:|---:|---:|
| Machine field | 1 / 0 / 0 | — | 583.68 | 428.58 |
| Batch field | 1 / 0 / 0 | — | 201.50 | 54.02 |
| Batch input without meaning | 0 / 1 / 0 | — | 70.82 | 52.85 |
| Cargo reference | 0 / 0 / 1 | — | 113.51 | 46.50 |
| ItemBatch | 1 / 0 / 0 | 115 | 256.83 | 40.82 |
| Batch | 1 / 0 / 0 | 3105, timeout | 173.93 | 38.68 |
| Item | 0 / 0 / 0 | 2417, timeout | 227.63 | 55.28 |
| belongsToItemBatch | 0 / 0 / 0 | 2719, timeout | 70.27 | 61.24 |

PASS. The two-slot mixed run admitted ten searches across both transports. Eight exercised the Item negative inference case. The final Batch pair returned an authorized compatible candidate to the manufacturing REST consumer and an empty category set to the insurance MCP consumer. The eleventh request received the expected HTTP 429 RATE_LIMITED. The ten admitted latencies were 66.59 minimum, 198.12 median, 852.70 p95 and 852.70 maximum ms. A deliberately blocked provider in the separate fault probe produced the expected deadline expiration. These executions are recorded independently of the uninstrumented historical workload.

## Sequential repeatability

PASS. All 100 cross-domain ItemBatch calls succeeded at the default 2,000 ms setting, fifty on REST and fifty on MCP. This includes the first call on each of five independent packaged JVM starts. Two additional manufacturing controls succeeded. Startup two reopened the same store as startup one. All six closed stores passed archive verification and each set of observations preserved the expected candidate digest and evaluation-time ordering. No discovery attempt was retried. The 100 cross-domain wall times in ms were 16.46 minimum, 43.81 median, 293.57 p95 and 839.42 maximum. The earlier portable 100-call control reported 16.12, 41.62, 268.30 and 344.15 ms for the already optimized identity path. The historical unequal comparisons show the benefit of eager preparation.

| Final sanitized attempt ledger | SHA-256 |
|---|---|
| sequential.jsonl | cb607d178cb88f0114446c41a310ddad0aa0af6a04487167b978d76368e3aaec |
| historical.jsonl | 6ec2e1d75a6118e5b439d7811a0053dc05b910729343a1d327ea31966916b9af |
| inferred-contention.jsonl | 09b006170c03bf200dc6cd8be222478d112719e87d9775db69ed43b66701e6d6 |

The final representative workload had zero unexpected timeouts, persistence failures, semantic mismatches or authorization leaks. The sole deliberate over-admission returned 429. Supplemental platform parity harnesses use their existing diagnostic deadline and rate-window handling. The mandatory timing and repeatability evidence above comes exclusively from uninstrumented final-package processes at the shipped setting.

## Five installed services

PASS. The comparable process measurements used fresh stores, Java source launcher overhead, matching G1 configuration and one combined listener start for each cell. Each pair issued an authorized REST and MCP discovery call on the empty store, compared the complete normalized responses, then shut down. Separate nonempty fixture and matcher runs establish the meaning of returned evidence. Server processes shared the qualification host. The baseline-to-candidate elapsed differences include other startup and scheduling costs. Use the preparation column in the memory table to isolate the session step.

| Installation | Effective comparator graph count | Prior launch to ready ms | Current launch to ready ms |
|---|---:|---:|---:|
| Native | 8 | 7031 | 4994 |
| Banking | 13 | 6651 | 8170 |
| Insurance | 13 | 6053 | 8226 |
| Manufacturing | 14 | 3008 | 3446 |
| Cross-domain | 19 | 4537 | 6271 |

The first supplemental readiness launcher encountered a scratch Python filename collision before initiating requests. Its first banking configuration also used an invalid selection. Both attempts are retained separately. The table uses the established installation configurations, including the banking alignment profile. The security fixture exercises MCP disabled, invalid TLS credentials, an occupied companion port after preparation, socket/store reacquisition and a subsequent clean start. The combined entry point has one registration store, one live runtime registry and shared discovery admission.

The five-profile paired store probe used the first implementation package. Engine and persistence JARs have identical names, entries and uncompressed bytes in the final package. The final correction moved the call to prepare within service construction. Fresh final-package listener runs cover that change. Build source parity covers the Java and packaging inputs. The fault probe's shutdown barrier was tightened to wait for an actually held lifecycle read lock. Its corrected driver passed on the same final artifacts.

The established packaged protocol client also passed all five nonempty installation profiles and the security profile on the final package. These supplemental suites exercise deployed semantic search, concepts, current description, restricted historical disclosure, operation grants and audience isolation. Their platform checks use the existing diagnostic configuration. The eight historical requests above supply the required evidence at 2,000 ms.

## Startup and memory

Values below are measurements in separate store JVMs. Open includes installed ontology initialization. Total runs through successful comparator preparation. Millisecond durations vary with host load, JIT and filesystem cache. Heap columns are whole-JVM MiB. Peak includes the end-of-preparation observation and 5 ms samples. The last two columns are stabilized post-GC observations from separate JVMs. They estimate incremental live heap and cannot precisely attribute retained objects to a session.

| Installation | Baseline open ms | Candidate prep ms | Candidate total ms | Before prep MiB | Peak prep MiB | Baseline post-GC MiB | Candidate post-GC MiB |
|---|---:|---:|---:|---:|---:|---:|---:|
| Native | 698 | 73 | 1037 | 33 | 41 | 16 | 18 |
| Banking | 4088 | 1970 | 6216 | 214 | 522 | 147 | 194 |
| Insurance | 5532 | 1714 | 5391 | 183 | 489 | 139 | 186 |
| Manufacturing | 2660 | 356 | 1975 | 33 | 89 | 29 | 40 |
| Cross-domain | 3218 | 1950 | 4677 | 198 | 534 | 150 | 208 |

The incremental cross-domain estimate was 58 MiB at stabilized readiness. During the first preparation the probe recorded zero automatic collections across each of the five profiles. A second same-JVM cross-domain preparation took 1,151 ms, observed one automatic collection and peaked at 684 MiB. After concurrent work, stabilized heap was 241 and 242 MiB for the two cycles. After store close both cycles reached 143 MiB. All 180 Item comparisons completed with two checks under two-caller contention. Their store latency in ms was 1 minimum, 4.5 median, 11 p95 and 15 maximum. Qualification-only explicit collections are confined to the supplemental measurement JVM.

## Sustained process memory and inference

PASS on the final package. Two callers exercised cross-domain Item continuously for 90 s at the shipped request budget. All 72,892 attempts returned PARTIAL with forward NOT_ESTABLISHED and two NOT_ESTABLISHED/NONE ground observations. No retry, in-process sampler, explicit collection, dump or profiler ran in this workload. Minimum, median, nearest-rank p95 and maximum store-call latencies were 0.756, 2.401, 3.759 and 260.835 ms. OS peak working set was 1,661 MiB and sampled peak private commitment was 1,739 MiB. From elapsed 60 s onward, working set ranged from 1,058 to 1,214 MiB. The last observed working set and private commitment were 1,058 and 1,125 MiB. These process-wide values include the JVM, loaded ontologies, dataset and transient allocations. The short steady-state interval and two post-close heap observations support bounded behavior only under the exercised load.

The first supplemental run recorded 66,888 oracle failures because its probe required COMPLETE for Item. The established bounded matcher deliberately reports PARTIAL. The scope-specific assessment and paired fresh-session control confirm that expectation. The reviewer preserved the original source and ledger and checked the corrected full run separately. The original run does not contribute successes to the acceptance count. Independent evidence under %TEMP%/kb23622-review includes sustained-rows.txt, corrected-sustained-rows.txt (SHA-256 de70ddf7e03fe53786f76068ec96c73ffc9ad37f4281b1cbfab4969df3a4b8d4) and corrected-process-memory.tsv (ea435ed5133a84fce2780fc93cad948819344fd45ed5aec84c59d502a3269618). Run corrected.py candidate against a fresh synthetic store following run.py setup. The earlier sampled peak of approximately 352 MiB additional used heap from the separate-engine prototype remains historical evidence.

## Failure and shutdown

The packaged ReasoningLifecycleCheck controls provider progress using test-only latches and a proxy. A waiting comparison expires while the first provider call remains active. An interrupted waiter retains interrupt status. The overdue active call returns timeout only after the provider yields and the subsequent call succeeds. A thrown provider exception makes the session FAILED and blocks subsequent comparisons. A second lifecycle exercises shutdown with one admitted and one waiting caller. The waiter observes unavailability, the active caller completes, and the session reaches CLOSED. Deliberate preparation against a closed ontology fails, and reopening the store allows normal inference again. Independent injection also checked exactly-once disposal. No production fault hook, forced GC, heap dump, thread dump or recording was added.

## Regression, inventory and review

The final isolated clean reactor completed in 2 min 55 s. Surefire case multisets compared with the accepted build contain all 672 historical identities plus one new case, 673 total, zero failures, errors or skips. Initial focused runs covered 25 original StoreTest cases, then 26 StoreTest and 19 SemanticMatcherTest cases after the new test and per-call budget change. The final catalog rehearsal also exercises direct Java service construction. Maven dependency convergence ran in the MCP module. All 65 package dependency filenames matched. All 55 external runtime JARs matched baseline SHA-256. Jena/TDB2 remains 6.3.0, MCP Java SDK 2.2.0 and MCP protocol 2026-07-28. MCP still defaults to disabled and serves its existing three tools when enabled.

Independent review traced store ownership, poisoned-session errors returned as data, admission and lifecycle-lock ordering, the unchanged detached-copy boundary, synchronous provider deadlines and partial startup. It found the first implementation prepared only through the listener factory. Preparation now occurs in DiscoveryService construction itself. Failed service construction closes the newly acquired runtime registry. The forwarding publication-race fixture delegates preparation to the same owner. The final build and packaged acceptance runs follow this correction. The independent lower-level measurements exercised the same engine, store and provider implementation. The author reviewed the final changes separately.

## Changed files and engineering hygiene

| Location | Changes |
|---|---|
| libraries/karabakom-engine | ReasoningSession.java, ReasoningAwareExplorer.java, SemanticMatcher.java propagate a shorter ground-check allowance without mutating session options. |
| libraries/karabakom-persistence | PublishedDescription.java defines the hosted preparation contract. Tdb2KnowledgeStore.java owns preparation, admission, deadline checks, poisoning and closure. StoreTest.java adds a context reuse and equivalence test. |
| libraries/karabakom-discovery | DiscoveryService.java requires preparation. DiscoveryHttp.java handles registry ownership during construction. |
| libraries/karabakom-registration | RegistrationHttp.java maps explicit discovery unavailability to HTTP 503. |
| tests/packaging | DiscoveryCatalogCheck.java forwards preparation. discovery/repeat_batch_class.py adds historical and inferred contention modes. New discovery/ReasoningLifecycleCheck.java provides isolated failure qualification. |
| docs | New adr/0026-installed-discovery-reasoning-session.md, new analysis/semantic-reasoning-lifecycle-implementation.md and updated semantic-discovery.md. |

No files removed. The new native Java source includes its license header and documents the boundaries and limitations of the qualification probe. The established standalone comparison path has live Java callers. The installed comparator uses the existing matcher, ontology engine, store and runtime registry. Production dependencies and persistent formats are unchanged.

## Preservation and decisions

Filesystem inspection identified a normal .git directory and no linked worktrees entry. The 1,871-file entry manifest covers live files outside Git metadata, including IDE files. The execution used filesystem comparison and isolated source copies with no .git directory. No Git command was needed. Step 22.8.2 per-command journal length is zero. The live raw index fingerprint was 124e21c8d2ce1bbcc8242d53de57b21dabb22b1011812aa789dbe65ef2b5d5f8. The retained kb2361-work/copy, kb236-final/copy and karabakom-236-4f4c0d39-d4e1-4cd0-95e2-a27242c1ef8f/checkout indexes each had 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb. The live Step 23.6 FAIL report SHA-256 was 07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0.

The earlier Step 23.6.2 Git-resumption exception remains open. Its disposition is independent of this execution. Credential revocation or rotation remains the maintainer's responsibility. The two-minute observational preparation default, measured startup and memory costs, and restart-on-poison behavior need explicit maintainer disposition. These workloads provide no production-scale capacity rating. Neither Step 23.6.3 nor Step 24 is authorized by this report.

## Protected artifacts

PASS. All 349 non-build ontology files retain the entry digest 645d2df73055d1134f16cdb0c5d973209ece18626bab8c2e66873a2df9c689c1 over sorted relative paths and SHA-256 values. All 66 existing analysis files retain aggregate 00c74664a60f497b33c576f01fab2ecac35bb90dab625244e7bac8182c1affea. All pre-existing build outputs and seven IDE files match entry. The eighth, .idea/workspace.xml, changed during qualification. Its entry SHA-256 was db748955f77f0316b4300412fa7651e97a56533c586c3dab79d3c4d43efa7979 and a later observation was 961e39e7f4c49aad9b49cdb74c90edf1b35516a95078aafb1139dbfef88fa99e. No task operation wrote or restored this file. Endpoint observations cannot identify its writer. The final filesystem manifest records its last observed value. The live and three retained raw indexes have the same entry and final fingerprints. The filesystem evidence covers staged content through raw index preservation and working-tree bytes through the file manifest. The earlier resumption exception still needs a separate maintainer decision. [Preventive procedure](semantic-discovery-final-acceptance-closure-2.md) · [Earlier exception](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md")

## Reproduction and evidence

Run from the root with an isolated filesystem copy for builds, a fresh evidence directory, the original synthetic fixtures and a sanitized child environment. The accepted Maven driver restricts inherited properties to JVM, OS and filesystem paths, supplies empty Maven settings and works offline. The historical replay wrappers discard uncontrolled output. Use a fresh ledger path on each run. These local fixture archives and paired control artifacts are prerequisites for reproducing historical comparisons. [Fixture origins](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md") · [Control measurements](semantic-reasoning-lifecycle-assessment.md)

~~~powershell
$work = Join-Path $env:TEMP kb23622-final
$root = Join-Path $work src
$cross = Join-Path $env:TEMP kb236-rest-b99upyu0
$mfg = Join-Path $env:TEMP tmpm8e3n1l3
$env:JAVA_HOME = Join-Path $env:USERPROFILE .jdks/temurin-27.0.1.0.2
py -3.14 -I -B "$work/maven.py" reactor clean verify
$driver = "$root/tests/packaging/discovery/repeat_batch_class.py"
py -3.14 -B $driver --root $root --cross-fixture $cross --manufacturing-fixture $mfg --ledger "$work/new-sequence.jsonl"
py -3.14 -B $driver --root $root --cross-fixture $cross --manufacturing-fixture $mfg --ledger "$work/new-history.jsonl" --historical
py -3.14 -B $driver --root $root --cross-fixture $cross --manufacturing-fixture $mfg --ledger "$work/new-mixed.jsonl" --inferred-contention
py -3.14 -I -B "$work/historical.py" governed
py -3.14 -I -B "$work/historical.py" authority
py -3.14 -I -B "$work/extra.py" fault
py -3.14 -I -B "$work/extra.py" catalog
~~~

Local evidence roots are %TEMP%/kb23622-implementation (entry manifest, focused work and first packaged revision), %TEMP%/kb23622-final (clean reactor, final package and sanitized ledgers) and %TEMP%/kb23622-review (independent control, measurements and fault results). Invoke the retained drivers in fresh directories using the indicated source and fixture inputs. The summary.py script compares Surefire identities, package inventory and timing distributions. The five-second control is comparison evidence only.

The final supplemental commands used extra.py hosted, qual.py cross and profiles.py security native banking insurance manufacturing. For the independent diagnostics, run the retained run.py setup, run.py control, run.py candidate, faults.py candidate and corrected.py candidate in a fresh copy of the reviewer probe directory with the matching package paths. No production service needs the measurement drivers.

## Acceptance assessment

**PASS** for Standard regression, semantic equivalence, lifecycle and concurrency qualification on the measured installations. Every required representative historical attempt completed at the shipped setting. Expected overload and fault-injection failures appear separately from ordinary successes. No material independent-review finding remains unresolved in the implementation. The full composition-transition and recovery matrix is NOT_APPLICABLE to this substep.

**CONDITIONAL** for final Step 23.6.2 closure. Maintainers must dispose of the measured startup and memory costs, the bounded observational preparation and restart recovery policy, and the earlier Git resumption exception. Credential revocation or rotation remains external to implementation qualification. Overall Step 23 remains FAIL. Step 24 remains on hold.
