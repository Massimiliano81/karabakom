# Step 23.6.2 — Cross-domain historical discovery

## Acceptance decision

**CONDITIONAL.** A repeatable defect in exact-class discovery caused the reported persistence error. The correction removes the unnecessary inference operation for that request. The complete historical cross-domain manufacturing fixture still fails three later class controls under its original policy. Overall Step 23 remains FAIL and Step 24 remains on hold. Step 23.6.3 requires separate authorization.

## Original request and installation

The [Step 23.6 report](mcp-discovery-server-final-acceptance.md) records three failures in the packaged sector workflow. In the retained targeted run, the process restored the cross-domain synthetic registry, started the HTTPS REST assembly, registered the manufacturing instance and ran the machine and batch positive field checks, the missing input meaning check and the cargo meaning check. The next request asked for the batch class. Its REST response was HTTP 503 with code `PERSISTENCE_FAILURE`. This was a REST-only server. Earlier MCP failures and a successful Flight Recorder run involved a separate discovery workflow.

The [regression fixture](../../tests/packaging/discovery/cross-domain-item-batch.json) contains the reconstructed semantic body. The original Python serializer produces SHA-256 `b4c77aa57f1b24a61e062aba5f5b0b6e77b38f6b063fcf5d5eb750c8550cd17f`. The archive and the original sector harness establish the body. An original wire capture with request identifiers and timestamps for every historical failure was unavailable.

| Input | Evidence |
|---|---|
| Installation | Native, FIBO, insurance, IOF, SAREF and SSN default entries. Lock also resolves BFO and OMG. No alignment or named profile selected. 204 documents, 19 graph entries. Composition `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74`, lock file SHA-256 `d6775d58c3c8bc5c2aecb8dd889628989bbff4133c83cbe45b2302236b611716`. |
| State | Original cross-domain N-Quads SHA-256 `60f6ddf457324d0be28f7735a40df300d3212c6759b1b8816d728ce120ccdb21`. Restored response head `58350b79-076d-47eb-9a34-6818ed1fc39e`. Manufacturing control composition `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a`, archive `206c955cc3fb9dfb60d6915bdba064cb5c0206808e14bed1cf7beeb51caab035`. |
| Contract | Manufacturing service1, batchOffer1, batchContract1 and batchBinding1. Input slot batchKey uses lotNumber and identifierReference. Output batchResult cites batchReference for SAREF4INMA 2.1.1 ItemBatch. The technical description uses batchRead and spec1. This request supplies no explicit historical schema pin, mapping selector or governance review. Separate governed cases exercise those features. |
| Access and availability | Enabled manufacturing-catalog with discovery:read and the fixture's resource grants. Manufacturing-client registers acceptance for service1 with its two offerings and bindings. The expected compatible row requires the active batch binding. Probes used new synthetic credentials. |
| Runtime | Windows amd64, Temurin 27.0.1.0.2, Maven 3.9.11, Jena/TDB2 6.3.0. Original sector configuration enables discovery with the default 2,000 ms observational request deadline. The documented maximum is 5,000 ms. The supplemental MCP workflow used different settings. The sector launcher specifies no heap or processor override. Original effective heap, CPU quota, other host activity and per-request resource statistics were unavailable. |

The historical sector recording began at 16:59:03 UTC on December 3, 2026. Its extracted exception lists 17:59:13.212 local time. At ReasoningEngine.open line 66 the provider had returned from preparation and the elapsed budget check failed. The evidence supports a typed preparation expiry in this execution. The separate successful cross.jfr recording began at 16:53:56 UTC. There was no matched experiment identifying recording itself as a cause of success. Repeated uninstrumented measurements below establish the mechanism independently.

## Before-correction reproduction and isolation

| Accepted Step 23.6.1 package and conditions | Observed outcome |
|---|---|
| Cross-domain REST-only, fresh restore and JVM, original sequence twice | Field checks returned 200 with compatible counts 1, 1, 0, 0 on both runs. ItemBatch returned 503 PERSISTENCE_FAILURE at 17:37:49 UTC in 2,041.9 ms and at 17:38:12 UTC in 2,111.8 ms. |
| Manufacturing REST-only, same sequence | Exact class succeeded in 324 ms. Compatible counts for the four class controls were 1, 1, 0, 0. |
| Cross-domain combined REST/MCP, no four field warm-ups | Exact request failed on both adapters. REST 503 PERSISTENCE_FAILURE in 2,936.84 ms. MCP HTTP 200, tool error DISCOVERY_UNAVAILABLE in 2,442.71 ms. |
| Manufacturing combined control | Same effective consumer. REST 775.34 ms and MCP 797.06 ms, both successful with equal normalized content. Both combined stores passed archive verification after shutdown. |
| Single-threaded store probe, no publications, registration, mapping, historical schema or transport | At the 2,000 ms budget the cross-domain ItemBatch comparison alone threw PREPARATION_TIMEOUT after 4,298 ms. In manufacturing it succeeded in 384 ms. A deliberate 5 ms preparation limit produced the same typed expiry in each composition. |
| Cross-domain 5,000 ms low-level control | Cold call failed at 5,238 ms, warm call succeeded in 4,018 ms. This larger composition increases the work. Neither concurrency nor store mutation is necessary. A larger deadline does not guarantee success. |

## Causal path and correction

REST admission and the MCP semantic_search adapter both delegate to DiscoveryService.search. It obtains the authorized snapshot projection, queries candidate contracts, follows the mandatory output slot's class citation and calls compareClass. The per-request cache has no result for the first pair. Tdb2KnowledgeStore.compareOutputClasses takes its lifecycle read lock and selects the installed ontology union. Before this correction it always opened an OWL Micro session before calling the directional matcher. ReasoningEngine copies the selected input in a graph read transaction, releases that transaction, then binds and prepares the inference model. It discards a partially prepared model on failure. The post-prepare budget check threw ReasoningException(PREPARATION_TIMEOUT). RegistrationHttp's unmatched exception fallback emitted PERSISTENCE_FAILURE. The MCP fallback emitted DISCOVERY_UNAVAILABLE. Neither response supplied a TDB2 exception.

The measured cross-domain input had 168,320 distinct triples. Copy took 237 ms and preparation took 3,532 ms. Manufacturing had 13,692 triples with 10 ms copy and 67 ms preparation. For equal IRIs the matcher checks the resource kind and resolves identity without any entailment check. On cross-domain input the same comparison took 5.5 ms with a previously prepared session and 5.7 ms with asserted-only matching. Both issued one query, returned EXPECTED_KIND and ESTABLISHED, and produced identical relationships and witnesses. Removing enterprise assertions preserved the failure. No transaction nesting, ownership duplication, cancellation, mapping error, resource leak, upstream defect, deadlock or particular GC event was established as its cause.

The store now selects the existing asserted-only matcher for equal IRIs. The matcher still validates kind and scope. The lifecycle lock and absolute completion deadline apply to both branches. Unequal IRIs keep the same on-demand reasoning strategy, budgets and session lifetime. A typed preparation timeout becomes DISCOVERY_TIMEOUT with the original exception as its cause. Other exceptions propagate. The exact-identity store result now records the asserted-only strategy and has no reasoning context. Discovery projects the same eligible relationship and evidence as before. No configuration, ontology, dependency, grant, ordering rule, historical pin, registry or persistence format changed.

## Regression, semantic and persistence results

The new StoreTest identity case asserts expected kind and established direction for an installed class, no prepared session or entailment calls, and ABSENT for a missing IRI. Against the original implementation the no-session assertion failed. An earlier test draft failed compilation because it called the comparison on the store's general interface. After correcting that draft the before run had one assertion failure. After the production correction all 25 StoreTest cases passed. The [sector harness](../../tests/packaging/discovery/sector_contracts.py) checks its constructed request against the preserved fixture on the original composition and sends that fixture through the REST entry point.

The fresh corrected cross-domain HTTPS restore reproduced all four prerequisite category counts. In order, the compatible/conditional/rejected counts were 1/0/0, 1/0/0, 0/1/0 and 0/0/1. The original ItemBatch call took 115 ms and returned 1/0/0 with the active binding. The post-correction reopened store probe independently established identity in 181 ms and preserved the head. All four manufacturing class controls completed in 48–353 ms in the store probe.

| Remaining sector assertion | Original 2,000 ms policy, final package | Diagnostic 5,000 ms policy, same package and archive |
|---|---|---|
| ItemBatch, expect one | 200, 115 ms | 200, 134 ms, one compatible |
| Batch, expect one | 503 DISCOVERY_TIMEOUT, 3,105 ms | 200, 4,210 ms, one compatible |
| Item, expect zero | 503 DISCOVERY_TIMEOUT, 2,417 ms | 200, 2,870 ms, zero compatible |
| belongsToItemBatch, expect zero | 503 DISCOVERY_TIMEOUT, 2,719 ms | 200, 2,408 ms, zero compatible |

These three unexpected application failures keep the original historical sector qualification at **FAIL**. The diagnostic continued after each assertion to account for every outcome. Its process exit alone would be a false pass. All eight calls met their expectations in the isolated 5,000 ms experiment. The documented budget observes elapsed time at safe points, so a failed request may exceed 2,000 ms before returning. For Item the matcher used two genuine entailment checks. Substituting asserted-only on that comparison changed its assessment from NOT_ESTABLISHED to INCOMPLETE. The measurements support a separate maintainer decision about qualification policy or inference lifecycle. This report grants no exception.

The governed banking archive with fingerprint `88b4529a1121603cc413ed5c2722a03a06b07077eb3f995509a9877b268fdb4c` was restored and verified using the corrected package. The packaged governed workflow passed, including REST/MCP parity for historical grouping and mapping decisions across revocation, issue and publication. The independent-client authority and duration workflow also passed. Store-level transaction rollback, reopen, historical revision and isolation cases passed in the full reactor. Closed dataset verification and successful application shutdown exercise cleanup. These observations do not establish a general long-running memory-leak bound.

## Build and packaged identity

**PASS.** A complete offline clean reactor in an isolated source tree took 3 min 10 s. Surefire reported 672 tests with zero failures, errors or skips. All 671 accepted (class, test name) identities were present. The additional test accounts for the increase. The MCP module's verify-bound Enforcer dependencyConvergence rule ran in this reactor. The packaged lib directory has the same 65 JAR names and the 55 external runtime JARs have identical SHA-256 fingerprints to the accepted installation. No dependencies or BOMs changed.

| Packaged JAR | Final SHA-256 |
|---|---|
| karabakom-persistence | `0f5644091268a6d768e3134e06eb78b99d5e2c35e1c86799dcd76f5cf88174cb` |
| karabakom-engine | `7b1dc78b44a3af2e3a478b72d5b27c289f907bd286cc639fe376ea0ebe0d453c` |
| karabakom-discovery | `80216bc57128bb8f1e4d068f133e0a703f3bc1d1bce24930015b24dcc2cef28f` |
| karabakom-mcp-server | `b28c5b73197347aecf2eb179ed2413bf96a8a209ea8b11f2cac3431e299d816b` |

The accepted reproduction persistence and engine JARs have SHA-256 `00b17d9ce9cae462df18612a802309e00c35b8f65c69174cd7227df778d1e0ec` and `ac5bd7f6d7b5f98a8703905324d49ec5271e6002ac7c22ea3c518f157645f012`. The earlier Step 23.6 persistence JAR was `9df5eae8f6f33e38703333322f772cd0d7577815547fc9e8693376cb405b4ad2`. The retained original sector fixture Python source matched the accepted copy byte-for-byte before this change. The final library and ontology fingerprint manifest is runtime-sha256.json, SHA-256 `e5854467194d3ea00a0231d77fc54cdb02c908fc1caebc88cd5b9a94275ed3cb`, in the isolated build evidence directory.

## Preservation, hygiene and independent review

The entry filesystem manifest captured 815 non-build files, including 349 ontology files and 64 pre-existing analysis reports. The Step 23.6 FAIL report retains the accepted live SHA-256 `07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0`. The manifest hashes (sorted SHA-256, two spaces, relative path, LF) for ontology and pre-existing reports are respectively `645d2df73055d1134f16cdb0c5d973209ece18626bab8c2e66873a2df9c689c1` and `e32b77cf231c3068ae8bd7f1f7b4b11c1753ebec87e2d876e8acdd8d02d003d9`.

All recorded index fingerprints came from filesystem reads. During resumption, Git status, worktree and diff inspection was launched before fresh per-command fingerprints and preventive settings were in place. The matching original and resumed index observations establish endpoint equality. Per-command preservation for that interval is unverified and requires maintainer disposition. The working source copy used for the reactor had no .git directory. The live raw index stayed at `a5026587ba669ef46eaf085db7288da8f4582ce9626dcd5ca7b50d4d8632eb30`. The retained 23.6.1 copy, 23.6 final copy and earlier 23.6 checkout indexes stayed at `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`. The live IDE workspace changed externally during the interval. Its entry SHA-256 was `bcbb8515707cdc6f116045dbf70d980abdaf3c901dfd0545ca4ebd60afc313dc` and an intervening observation was `beb04099f53fdde83b68b883373c3a334c41615b06db5469586ec57800582877`. It was left in place.

An independent reviewer traced the original fixture, adapter exception translation, scoped term-kind checks and resource closure. The review distinguished the two historical JFR workloads, verified the 2,000 ms original policy and identified the observable store-level context change. The review rejected general asserted-only treatment for the negative Item case. No new Java file, work queue, background thread, cache or diagnostic production instrumentation was introduced. The sector diagnostics used fresh restores or reopened only stores created by this investigation. Raw recordings, credential material and operational logs are excluded from this repository.

## Running the checks

Use a fresh build directory and the retained synthetic fixture directories. Preserve their archives read-only. Point JAVA_HOME at the qualified Temurin 27 installation. The original source probe and Maven driver launch their children with allowlisted environment properties. The Maven driver uses empty Maven settings and the local offline cache. Do not copy real credentials into these fixtures. From the repository root in this qualification workspace, the following commands reproduce the narrow checks. The expanded workload table below identifies the sources of the results from the experimental driver and its reusable equivalent.

~~~powershell
$work = Join-Path $env:TEMP "kb2362-root-9sfzyvn7"
$old = Join-Path $env:TEMP "kb2362-original-ecbee64b-c599-439f-bb37-5a7a20bfd5e5"
$probe = Join-Path $env:TEMP "kb2362-mech-b7cfedbd-ad0f-42ed-943b-e730446e72cb"
$built = Join-Path $work "src"
$cross = Join-Path $env:TEMP "kb236-rest-b99upyu0"
$mfg = Join-Path $env:TEMP "tmpm8e3n1l3"
$env:JAVA_HOME = Join-Path $env:USERPROFILE ".jdks/temurin-27.0.1.0.2"
# Historical invocation record. These helpers write beside their scripts.
# For a replay, first copy the drivers and isolated build to fresh sibling
# directories under TEMP and point $old, $probe, $work and $built there.
python -B "$old/original.py"
python -B "$work/maven.py" focused -pl libraries/karabakom-persistence -am test "-Dtest=StoreTest" "-Dsurefire.failIfNoSpecifiedTests=false"
python -B "$work/maven.py" reactor clean verify
python -B "$probe/sector.py" $built
python -B "$probe/limit.py" $built
python -B "$probe/identity.py" $built
python -B "$work/historical.py" governed
python -B "$work/historical.py" authority
python -B "$work/historical.py" cross
$ledger = Join-Path $env:TEMP ("batch-" + [guid]::NewGuid() + ".jsonl")
py -3 -B tests/packaging/discovery/repeat_batch_class.py --root $built --cross-fixture $cross --manufacturing-fixture $mfg --ledger $ledger
py -3 -B tests/packaging/discovery/repeat_batch_class.py --root $built --cross-fixture $cross --manufacturing-fixture $mfg --ledger "$ledger.stress" --concurrent-only
~~~

The retained probes above are local evidence aids. The portable [repeatability harness](../../tests/packaging/discovery/repeat_batch_class.py) requires a built checkout, the original synthetic archive and installation files for each fixture, and a new ledger path. The earlier uncorrected Step 23.6 package itself reproduced the error at 17:52:28 UTC. With the same four prerequisite counts, ItemBatch returned 503 PERSISTENCE_FAILURE in 6,119.5 ms. This was an additional run during other qualification activity. Absolute timing across these runs is descriptive.

The corrected, separate packaged cross-domain MCP workflow (verify-mcp.py --profile cross-domain) exited successfully. It includes the pinned-contract search in shared exploration and an authorized REST/MCP comparison. The supplemental workflow can retry an admission response; only the separate no-retry ledger supplies repeatability results. It has different fixture data from the manufacturing sector control. Independent class-kind controls used equal IRIs on the corrected cross-domain store. The installed ItemBatch class was accepted in 7 ms, the property belongsToItemBatch was excluded as OTHER_KIND in 382 ms, and a missing IRI was excluded as ABSENT in 12 ms. None used an entailment check. The head remained unchanged.

### Sanitized evidence locations

Under the local temporary directory, kb2362-root-9sfzyvn7 contains the entry manifest, filtered reactor and historical results and the final artifact digest inventory. kb2362-experiment-86ec91ce-1a38-4f4f-aecb-dafe19b17b7b/results.jsonl and workload-smoke.jsonl contain the attempt-level pre-correction observations. kb2362-original-ecbee64b-c599-439f-bb37-5a7a20bfd5e5/results.jsonl contains the original-package re-execution. The controlled measurements are in kb2362-mech-b7cfedbd-ad0f-42ed-943b-e730446e72cb. suite-before.txt has SHA-256 `3606baafeb2aba16d140798c8cf3f1ba3ae3aab92895e48e9f0d8caa4e306604`, sector-after.txt `d23faf550623f13bd24950569771989e96b552cdbe09c18d142dc228221dcd19` and sector-5000.txt `aa882f84d6820898a97ac79f358a1d19535e1d55bbecaee4a9ed13209b889bef`. The original restricted recording sector.jfr has fingerprint `29b86d5ab0b01e6fe53ff6d33d45fc755278fcdc481baca960fcc59c5d566193`. Its diagnostic extraction has fingerprint `3ae95cb9d09388e57a561e050d2fec8d3ad1e7041e622d7b81813a3ed04437b4`. No raw recording or trace is distributed.

### Changed files

| Path | Change |
|---|---|
| libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java | Select the existing matcher strategy for identity and preserve the typed timeout cause. |
| libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/StoreTest.java | Add the regression case. |
| tests/packaging/discovery/sector_contracts.py | Require the cross-domain class query to match the historical request. |
| tests/packaging/discovery/cross-domain-item-batch.json | Add the regression body. |
| tests/packaging/discovery/repeat_batch_class.py | Add the packaged repeatability and stress driver. |
| docs/analysis/mcp-cross-domain-persistence-remediation.md | Add this acceptance and evidence record. |

No file was removed. Step 23.6.4 retains the complete composition and recovery sweep.

## Workload definition and parity criteria

Before evaluating the correction the plan specified five independent uninstrumented cross-domain JVMs, 20 alternating sequential calls per JVM, and one additional manufacturing control JVM. The first store was reopened once. Each cross-domain server accepted ten sequential calls per rate window, with a second ten after the window and a heartbeat. Expected output for every original request was one compatible active binding, no conditional or rejected rows, no truncation and the same ordered contract and ontology evidence. The operation deadline remained 2,000 ms and the client's HTTPS timeout was 8 seconds. Equal effective grants, composition, head and availability applied within each parity pair. The check validates MCP text/structured content and evaluatedAt before comparing the remaining document. It also checks the candidate categories against the pre-correction manufacturing result. No failed discovery call was retried.

The original workload mistakenly also scheduled one simultaneous REST/MCP pair per cross-domain JVM using the original one-slot setting. Three requests were refused during admission. Those were unexpected outcomes of that experimental design. The valid stress workload was separately defined before it ran, using the supported two-slot setting, five synchronized pairs and the same ten-admissions-per-minute limit. A second independent run exercised the final version of the portable driver. All issued calls, including the three refusals, are recorded below. This tests the identified synchronous preparation trigger across cold and warm starts, different clients, and reopen. It supplies targeted repeatability evidence only.

## Packaged request ledger

Times are UTC on 2026-12-03. Latency is client-observed elapsed time in milliseconds. One-based JVM numbers restart in each experiment. An MCP tool error can have HTTP status 200. No failed request was retried.

| Before correction, REST-only JVM | Installation | End (UTC) | Ordinal | HTTP | ms | Observation |
|---|---|---|---|---|---|---|
| 1 | cross-domain | 17:37:47 | 0 | 200 | 131.5 | runtime registration · registered |
| 1 | cross-domain | 17:37:47 | 1 | 200 | 149.2 | machine field check · 1 |
| 1 | cross-domain | 17:37:47 | 2 | 200 | 41.5 | batch field check · 1 |
| 1 | cross-domain | 17:37:47 | 3 | 200 | 44.1 | missing input meaning · 0 |
| 1 | cross-domain | 17:37:47 | 4 | 200 | 48.9 | wrong output meaning · 0 |
| 1 | cross-domain | 17:37:49 | 5 | 503 | 2041.9 | ItemBatch · PERSISTENCE_FAILURE |
| 2 | manufacturing | 17:37:58 | 0 | 200 | 190.0 | runtime registration · registered |
| 2 | manufacturing | 17:37:59 | 1 | 200 | 140.2 | machine field check · 1 |
| 2 | manufacturing | 17:37:59 | 2 | 200 | 33.2 | batch field check · 1 |
| 2 | manufacturing | 17:37:59 | 3 | 200 | 37.9 | missing input meaning · 0 |
| 2 | manufacturing | 17:37:59 | 4 | 200 | 40.1 | wrong output meaning · 0 |
| 2 | manufacturing | 17:37:59 | 5 | 200 | 324.0 | ItemBatch · 1 |
| 2 | manufacturing | 17:37:59 | 6 | 200 | 142.0 | Batch · 1 |
| 2 | manufacturing | 17:37:59 | 7 | 200 | 140.1 | Item · 0 |
| 2 | manufacturing | 17:37:59 | 8 | 200 | 112.0 | belongsToItemBatch · 0 |
| 3 | cross-domain | 17:38:10 | 0 | 200 | 207.9 | runtime registration · registered |
| 3 | cross-domain | 17:38:10 | 1 | 200 | 154.3 | machine field check · 1 |
| 3 | cross-domain | 17:38:10 | 2 | 200 | 48.9 | batch field check · 1 |
| 3 | cross-domain | 17:38:10 | 3 | 200 | 44.0 | missing input meaning · 0 |
| 3 | cross-domain | 17:38:10 | 4 | 200 | 46.6 | wrong output meaning · 0 |
| 3 | cross-domain | 17:38:12 | 5 | 503 | 2111.8 | ItemBatch · PERSISTENCE_FAILURE |

The remaining tables report only discovery calls. Each server registered one live instance first. The disposable issuer issued independent tokens for the REST and MCP audiences. The same catalog identity and resource grants applied to both. The client timeout was eight seconds.

| Build and workload | JVM | Installation | End (UTC) | Phase and ordinal | API | HTTP | ms | Result |
|---|---|---|---|---|---|---|---|---|
| before / combined | 1 | manufacturing | 17:41:57.524 | sequential 0 | REST | 200 | 775.34 | validated |
| before / combined | 1 | manufacturing | 17:41:58.324 | sequential 1 | MCP | 200 | 797.06 | validated |
| before / combined | 2 | cross-domain | 17:42:14.805 | sequential 0 | REST | 503 | 2936.84 | PERSISTENCE_FAILURE |
| before / combined | 2 | cross-domain | 17:42:17.250 | sequential 1 | MCP | 200 | 2442.71 | DISCOVERY_UNAVAILABLE |
| final / archived settings | 1 | cross-domain | 17:45:24.408 | sequential 0 | REST | 200 | 349.2 | validated |
| final / archived settings | 1 | cross-domain | 17:45:24.819 | sequential 1 | MCP | 200 | 408.92 | validated |
| final / archived settings | 1 | cross-domain | 17:45:24.887 | sequential 2 | REST | 200 | 65.29 | validated |
| final / archived settings | 1 | cross-domain | 17:45:24.953 | sequential 3 | MCP | 200 | 63.57 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.023 | sequential 4 | REST | 200 | 66.84 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.095 | sequential 5 | MCP | 200 | 69.36 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.182 | sequential 6 | REST | 200 | 84.14 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.248 | sequential 7 | MCP | 200 | 63.27 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.336 | sequential 8 | REST | 200 | 84.56 | validated |
| final / archived settings | 1 | cross-domain | 17:45:25.394 | sequential 9 | MCP | 200 | 53.89 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.465 | sequential 10 | REST | 200 | 35.62 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.497 | sequential 11 | MCP | 200 | 30.21 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.532 | sequential 12 | REST | 200 | 32.96 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.590 | sequential 13 | MCP | 200 | 55.4 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.622 | sequential 14 | REST | 200 | 30.67 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.653 | sequential 15 | MCP | 200 | 28.47 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.684 | sequential 16 | REST | 200 | 29.22 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.713 | sequential 17 | MCP | 200 | 26.25 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.756 | sequential 18 | REST | 200 | 41.7 | validated |
| final / archived settings | 1 | cross-domain | 17:46:26.804 | sequential 19 | MCP | 200 | 45.89 | validated |
| final / archived settings | 1 | cross-domain | 17:47:27.852 | concurrent 21 | MCP | 200 | 17.54 | validated |
| final / archived settings | 1 | cross-domain | 17:47:27.871 | concurrent 20 | REST | 200 | 37.37 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.106 | sequential 0 | REST | 200 | 224.52 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.356 | sequential 1 | MCP | 200 | 248.96 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.423 | sequential 2 | REST | 200 | 65.4 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.464 | sequential 3 | MCP | 200 | 39.52 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.511 | sequential 4 | REST | 200 | 44.61 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.542 | sequential 5 | MCP | 200 | 30.17 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.585 | sequential 6 | REST | 200 | 41.24 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.616 | sequential 7 | MCP | 200 | 28.93 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.665 | sequential 8 | REST | 200 | 47.22 | validated |
| final / archived settings | 2 | cross-domain | 17:47:37.698 | sequential 9 | MCP | 200 | 31.69 | validated |
| final / archived settings | 2 | cross-domain | 17:48:38.916 | sequential 10 | REST | 200 | 149.23 | validated |
| final / archived settings | 2 | cross-domain | 17:48:38.966 | sequential 11 | MCP | 200 | 46.98 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.038 | sequential 12 | REST | 200 | 64.02 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.098 | sequential 13 | MCP | 200 | 56.99 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.153 | sequential 14 | REST | 200 | 51.04 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.230 | sequential 15 | MCP | 200 | 73.67 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.287 | sequential 16 | REST | 200 | 53.22 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.343 | sequential 17 | MCP | 200 | 51.28 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.404 | sequential 18 | REST | 200 | 57.92 | validated |
| final / archived settings | 2 | cross-domain | 17:48:39.450 | sequential 19 | MCP | 200 | 42.08 | validated |
| final / archived settings | 2 | cross-domain | 17:49:40.499 | concurrent 21 | MCP | 200 | 26.55 | validated |
| final / archived settings | 2 | cross-domain | 17:49:40.526 | concurrent 20 | REST | 200 | 54.21 | validated |
| final / archived settings | 3 | cross-domain | 17:49:56.871 | sequential 0 | REST | 200 | 438.68 | validated |
| final / archived settings | 3 | cross-domain | 17:49:57.600 | sequential 1 | MCP | 200 | 724.13 | validated |
| final / archived settings | 3 | cross-domain | 17:49:57.684 | sequential 2 | REST | 200 | 79.8 | validated |
| final / archived settings | 3 | cross-domain | 17:49:57.771 | sequential 3 | MCP | 200 | 82.04 | validated |
| final / archived settings | 3 | cross-domain | 17:49:57.859 | sequential 4 | REST | 200 | 83.18 | validated |
| final / archived settings | 3 | cross-domain | 17:49:57.939 | sequential 5 | MCP | 200 | 76.7 | validated |
| final / archived settings | 3 | cross-domain | 17:49:58.036 | sequential 6 | REST | 200 | 92.62 | validated |
| final / archived settings | 3 | cross-domain | 17:49:58.093 | sequential 7 | MCP | 200 | 54.32 | validated |
| final / archived settings | 3 | cross-domain | 17:49:58.181 | sequential 8 | REST | 200 | 84.12 | validated |
| final / archived settings | 3 | cross-domain | 17:49:58.261 | sequential 9 | MCP | 200 | 73.85 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.302 | sequential 10 | REST | 200 | 24.26 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.324 | sequential 11 | MCP | 200 | 20.77 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.345 | sequential 12 | REST | 200 | 19.18 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.365 | sequential 13 | MCP | 200 | 18.33 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.409 | sequential 14 | REST | 200 | 42.62 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.440 | sequential 15 | MCP | 200 | 29.5 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.459 | sequential 16 | REST | 200 | 17.63 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.507 | sequential 17 | MCP | 200 | 47.32 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.533 | sequential 18 | REST | 200 | 23.78 | validated |
| final / archived settings | 3 | cross-domain | 17:50:59.567 | sequential 19 | MCP | 200 | 32.87 | validated |
| final / archived settings | 3 | cross-domain | 17:52:00.625 | concurrent 20 | REST | 429 | 21.63 | RATE_LIMITED |
| final / archived settings | 3 | cross-domain | 17:52:00.636 | concurrent 21 | MCP | 200 | 32.33 | validated |
| final / archived settings | 4 | manufacturing | 17:52:21.566 | sequential 0 | REST | 200 | 239.12 | validated |
| final / archived settings | 4 | manufacturing | 17:52:21.878 | sequential 1 | MCP | 200 | 310.31 | validated |
| final / archived settings | 5 | cross-domain | 17:52:42.503 | sequential 0 | REST | 200 | 475.87 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.109 | sequential 1 | MCP | 200 | 601.81 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.201 | sequential 2 | REST | 200 | 89.22 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.290 | sequential 3 | MCP | 200 | 85.13 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.378 | sequential 4 | REST | 200 | 84.17 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.453 | sequential 5 | MCP | 200 | 71.7 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.537 | sequential 6 | REST | 200 | 80.17 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.601 | sequential 7 | MCP | 200 | 61.21 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.688 | sequential 8 | REST | 200 | 84.43 | validated |
| final / archived settings | 5 | cross-domain | 17:52:43.761 | sequential 9 | MCP | 200 | 69.1 | validated |
| final / archived settings | 5 | cross-domain | 17:53:44.874 | sequential 10 | REST | 200 | 58.79 | validated |
| final / archived settings | 5 | cross-domain | 17:53:44.934 | sequential 11 | MCP | 200 | 56.77 | validated |
| final / archived settings | 5 | cross-domain | 17:53:44.996 | sequential 12 | REST | 200 | 58.45 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.065 | sequential 13 | MCP | 200 | 65.27 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.229 | sequential 14 | REST | 200 | 160.17 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.282 | sequential 15 | MCP | 200 | 49.95 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.342 | sequential 16 | REST | 200 | 56.46 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.408 | sequential 17 | MCP | 200 | 61.49 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.463 | sequential 18 | REST | 200 | 50.9 | validated |
| final / archived settings | 5 | cross-domain | 17:53:45.522 | sequential 19 | MCP | 200 | 55.96 | validated |
| final / archived settings | 5 | cross-domain | 17:54:46.571 | concurrent 20 | REST | 429 | 15.93 | RATE_LIMITED |
| final / archived settings | 5 | cross-domain | 17:54:46.580 | concurrent 21 | MCP | 200 | 24.06 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.239 | sequential 0 | REST | 200 | 292.69 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.586 | sequential 1 | MCP | 200 | 344.92 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.645 | sequential 2 | REST | 200 | 57.3 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.688 | sequential 3 | MCP | 200 | 41.05 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.752 | sequential 4 | REST | 200 | 61.54 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.813 | sequential 5 | MCP | 200 | 58.34 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.875 | sequential 6 | REST | 200 | 59.46 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.915 | sequential 7 | MCP | 200 | 36.89 | validated |
| final / archived settings | 6 | cross-domain | 17:54:59.968 | sequential 8 | REST | 200 | 50.98 | validated |
| final / archived settings | 6 | cross-domain | 17:55:00.036 | sequential 9 | MCP | 200 | 65.28 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.113 | sequential 10 | REST | 200 | 34.04 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.146 | sequential 11 | MCP | 200 | 31.22 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.193 | sequential 12 | REST | 200 | 44.48 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.239 | sequential 13 | MCP | 200 | 44.22 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.288 | sequential 14 | REST | 200 | 46.26 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.333 | sequential 15 | MCP | 200 | 43.06 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.365 | sequential 16 | REST | 200 | 29.63 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.409 | sequential 17 | MCP | 200 | 42.88 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.442 | sequential 18 | REST | 200 | 30.05 | validated |
| final / archived settings | 6 | cross-domain | 17:56:01.470 | sequential 19 | MCP | 200 | 26.86 | validated |
| final / archived settings | 6 | cross-domain | 17:57:02.502 | concurrent 20 | REST | 429 | 13.53 | RATE_LIMITED |
| final / archived settings | 6 | cross-domain | 17:57:02.510 | concurrent 21 | MCP | 200 | 21.18 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.484 | concurrent 0 | REST | 200 | 203.41 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.581 | concurrent 1 | MCP | 200 | 300.4 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.648 | concurrent 3 | MCP | 200 | 64.05 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.649 | concurrent 2 | REST | 200 | 64.08 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.704 | concurrent 4 | REST | 200 | 50.72 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.709 | concurrent 5 | MCP | 200 | 55.9 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.760 | concurrent 7 | MCP | 200 | 46.16 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.773 | concurrent 6 | REST | 200 | 59.64 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.829 | concurrent 9 | MCP | 200 | 52.49 | validated |
| final / two slots | 1 | cross-domain | 17:48:15.834 | concurrent 8 | REST | 200 | 56.65 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:05.379 | concurrent 0 | REST | 200 | 487.92 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:05.854 | concurrent 1 | MCP | 200 | 963.48 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:05.957 | concurrent 2 | REST | 200 | 93.38 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:05.987 | concurrent 3 | MCP | 200 | 124.1 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.076 | concurrent 5 | MCP | 200 | 82.96 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.080 | concurrent 4 | REST | 200 | 86.89 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.175 | concurrent 6 | REST | 200 | 85.73 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.180 | concurrent 7 | MCP | 200 | 91.75 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.256 | concurrent 9 | MCP | 200 | 67.44 | validated |
| final / two slots, pinned snapshots | 1 | cross-domain | 17:52:06.265 | concurrent 8 | REST | 200 | 74.06 | validated |

### Latency and application outcomes

The p95 is the nearest-rank 95th percentile. The five concurrent pairs at the archived one-slot setting came from an oversight in the experimental workload. Those observations are shown separately from the five pairs executed within the explicitly configured two-slot limit.

| Final workload | REST/MCP | Validated | Errors | min | median | p95 | max |
|---|---|---|---|---|---|---|---|
| Cross-domain sequential | 50/50 | 100 | 0 | 17.63 | 56.21 | 349.2 | 724.13 |
| Manufacturing sequential | 1/1 | 2 | 0 | 239.12 | 274.715 | 310.31 | 310.31 |
| One-slot extra concurrent | 5/5 | 7 | {'RATE_LIMITED': 3} | 13.53 | 22.845 | 54.21 | 54.21 |
| Two-slot concurrent | 5/5 | 10 | 0 | 46.16 | 58.145 | 300.4 | 300.4 |
| Two-slot concurrent, final driver | 5/5 | 10 | 0 | 67.44 | 89.32 | 963.48 | 963.48 |

After removing the separately sampled and validated evaluation instant, every successfully validated cross-domain response hashed to `095a7ed78f134e99078e6c23b3d1230a03ceaf589654d3e7723ab99d7a338f20`. The manufacturing response hashed to `4372eca4fec47c99694dedbef9317e12a1de291d63e30cd0b8e826825d96430e`. Both snapshots retained every candidate and condition in the same order, matching the pre-correction manufacturing control's candidate categories, technical description, contract and governance assessment. Each MCP text result also matched its structured content.

### Per-start comparison and reopening

| Experiment | Start | PID | Profile | Reopen | All attempts validated and equal | Sequential timestamp order | Post-shutdown verification |
|---|---|---|---|---|---|---|---|
| before / combined | 1 | 25948 | manufacturing | False | True | True | True |
| before / combined | 2 | 62020 | cross-domain | False | False | False | True |
| archived settings | 1 | 64908 | cross-domain | False | True | True | True |
| archived settings | 2 | 57676 | cross-domain | True | True | True | True |
| archived settings | 3 | 67056 | cross-domain | False | False | True | True |
| archived settings | 4 | 55412 | manufacturing | False | True | True | True |
| archived settings | 5 | 68984 | cross-domain | False | False | True | True |
| archived settings | 6 | 68400 | cross-domain | False | False | True | True |
| two slots | 1 | 48256 | cross-domain | False | True | concurrent | True |
| two slots / final driver | 1 | 61756 | cross-domain | False | True | concurrent | True |

A false whole-start comparison means at least one attempt lacked a validated match. The application error is retained in the corresponding per-attempt row. Among admitted final pairs, both protocols returned the same complete normalized result. Client-side concurrency alone does not prove simultaneous server admission.

### Process observations

Windows process counters were sampled during part of the uninstrumented run. CPU seconds accumulate across JVM threads. Working set and private bytes are process-level measurements. The samples do not establish heap occupancy, leak freedom or maximum usage over the complete run.

| Final serial JVM | Samples | Max sampled working set (MiB) | Max sampled private bytes (MiB) | Max sampled threads | Max sampled cumulative CPU seconds |
|---|---|---|---|---|---|
| 2 | 11 | 956.5 | 1029.4 | 62 | 24.58 |
| 3 | 31 | 1032.9 | 2241.4 | 68 | 39.5 |
| 5 | 31 | 1015.2 | 2255.0 | 69 | 39.69 |
| 6 | 31 | 1058.8 | 1136.2 | 69 | 28.05 |

The fresh post-shutdown verifier passed after all six archived-setting starts and both separate two-slot stress JVMs. The second two-slot run used the final driver with an additional exact snapshot UUID assertion. The first and second cross-domain starts shared the same disposable store. Verification also ran immediately before reopening it.

## Fresh sequential run of the delivered harness

A second complete sequential series used the checked-in Python driver, the same final reactor and new disposable stores. The first launcher selected a Python environment missing a qualification module and exited before opening a JVM or sending any request (portable-sequential.jsonl). The py -3 interpreter with the packaged fixture dependencies executed the series below. The failed launcher is excluded from JVM and request counts.

Six independent runtime JVMs completed. All 100 original cross-domain requests (50 per transport) and both manufacturing controls passed. All six stores passed post-shutdown archive verification. The second start reopened the first store. Each response matched the pinned candidate oracle. Cross-domain min / median / nearest-rank p95 / max was 16.18 / 42.25 / 261.87 / 328.17 ms. REST was 16.83 / 46.24 / 244.00 / 308.56 ms and MCP was 16.18 / 41.13 / 315.00 / 328.17 ms.

Every latency below is in milliseconds. Each cell lists the recorded requests in order for that transport. Even ordinals are REST, odd ordinals are MCP. Each entry had HTTP 200, no tool error and the required semantic result.

| JVM | Start UTC | Profile | REST observations | MCP observations |
|---|---|---|---|---|
| 21484 | 2026-12-03T17:55:47.997775+00:00 | cross-domain, fresh | 227.1, 53.6, 54.9, 62.47, 48.47, 33.89, 27.75, 45.42, 31.18, 31.56 | 281.42, 63.49, 40.97, 48.88, 45.68, 45.95, 24.01, 28.72, 29.73, 19.28 |
| 62504 | 2026-12-03T17:56:59.209027+00:00 | cross-domain, reopened | 308.56, 85.7, 60.29, 47.79, 39.21, 57.61, 51.36, 45.45, 28.74, 45.72 | 324.9, 60.12, 47.4, 66.28, 38.97, 33.14, 42.27, 44.94, 24.07, 19.75 |
| 61016 | 2026-12-03T17:58:13.849586+00:00 | cross-domain, fresh | 261.87, 39.27, 54.27, 56.93, 47.6, 34.73, 41.87, 18.52, 28.28, 16.83 | 328.17, 67.39, 55.07, 36.29, 34.5, 29.98, 41.3, 40.67, 30.15, 27.75 |
| 67440 | 2026-12-03T17:59:26.869830+00:00 | manufacturing, fresh | 182.97 | 330.18 |
| 58392 | 2026-12-03T17:59:43.154535+00:00 | cross-domain, fresh | 232.97, 55.55, 57.23, 31.31, 57.1, 39.61, 18.11, 18.03, 19.69, 31.1 | 249.39, 47.29, 43.23, 41.63, 38.23, 19.55, 17.46, 42.22, 38.59, 35.7 |
| 56024 | 2026-12-03T18:00:58.938169+00:00 | cross-domain, fresh | 244.0, 71.87, 66.53, 46.76, 48.56, 89.26, 34.67, 31.96, 32.16, 30.71 | 315.0, 46.04, 50.03, 50.48, 48.54, 23.02, 27.6, 27.11, 28.67, 16.18 |

Complete timestamped ledger portable-final.jsonl SHA-256 `50e38fd6b97af3eab75ce96f37c1572da6d8c07c974ff8ff420ab56e87cad776`.

## Final evidence accounting

Across both complete sequential series and both two-slot stress runs, 14 independent packaged server JVMs completed and every post-shutdown dataset verification passed. The two sequential series contributed 200/200 successful cross-domain requests (100 REST, 100 MCP) and four manufacturing controls. The two valid concurrent runs contributed 20/20 successful cross-domain requests (ten per protocol). All successful cross-domain responses matched the normalized reference digest. Across the 200 cross-domain sequential observations min / median / nearest-rank p95 / max was 16.18 / 47.30 / 308.56 / 724.13 ms. Across the 20 in-limit concurrent observations it was 46.16 / 78.51 / 487.92 / 963.48 ms. There were zero unexpected application failures for the corrected identity in those in-limit workloads. The additional one-slot exercise issued ten requests, seven succeeded and three REST calls received HTTP 429. Those three outcomes and the three nonidentity sector timeouts remain in the record.

| Check | Evidence state |
|---|---|
| Original-package reproduction | PASS, the preserved query reproduced the reported error. |
| Causal isolation, focused regression, complete clean reactor and dependency convergence | PASS |
| Original request, uninstrumented sequential and two-slot concurrent workloads, reopen, authorization and semantic parity | PASS |
| Cross-domain historical pinned-contract exploration, governed mappings, authority and duration comparisons | PASS |
| Original two-second historical sector fixture beyond the exact request | FAIL, three subsequent controls time out. |
| 349 ontology files and 64 pre-existing historical reports | PASS. Final IDE workspace observation 96b2c5c9d4e6b1c5b7b454c8808fe60dbbb9179a015f094221f218f977c826ae. The external file was preserved. |
| Step 23.6.4 full composition/recovery sweep and Step 23.6.3 | NOT_APPLICABLE to this authorization. |
| Production-scale performance, exhaustive leak analysis | NOT_APPLICABLE to targeted repeatability qualification. |

An independent reviewer reconciled the initial 100/100 sequential run, its reopened store, the three one-slot refusals and the two-slot concurrent evidence against the ledgers. The reviewer confirmed that the unanswered controls prevent unconditional acceptance. The independent reviewer also reconciled the final portable series, including its 100 cross-domain successes and six post-shutdown verifications. Existing settings remain in force pending a maintainer decision. Step 23.6.2 is CONDITIONAL.


### Concurrent documentation change and Git evidence limitation

Two concurrent edits to this report recorded an inspection outside the preventive Git procedure and clarified isolation of historical replay commands. Both edits have been preserved in their entirety. The edited draft immediately before the final results were appended had SHA-256 `d9d98381083cc6fcae117b4de231b0f3da6f16d8e2a8b8f9bcc8aff7e18d0659`. The available observations verify the raw live and retained indexes at entry and close. They cannot establish per-command preservation during the reported inspection interval. The preventive-procedure criterion remains unverified and requires maintainer disposition. No restoration or exception was applied.

### Resumed checkpoint audit

A separately running Python 3.14 audit finished all six JVM starts. Its 100 cross-domain searches (50 per protocol) and two manufacturing controls returned matching normalized results. Each start passed timestamp ordering and post-shutdown verification. Cross-domain latency in milliseconds was 16.12 minimum, 41.62 median, 268.30 p95 and 344.15 maximum. All recorded package fingerprints matched the qualified build manifest. The attempt ledger is `%TEMP%/kb2362-audit-sequential-py314.jsonl`, SHA-256 `65a731d5c658105a7a37c851b8dbcf3cb69bfebb3391582e3e118faa5f9b66b9`. The preceding audit launcher recorded ModuleNotFoundError before starting a fixture in `kb2362-audit-sequential-v2.jsonl`. That attempt supplied no application observations.

After the last audit, the process inventory contained only the unrelated IDE Maven JVM. All 349 protected ontology files and 64 pre-existing analysis files matched their entry hashes. The IDE workspace continued to change externally and was left in place. Its observed closing SHA-256 was `96b2c5c9d4e6b1c5b7b454c8808fe60dbbb9179a015f094221f218f977c826ae`.

## Supplemental verification of the delivered sequential driver

A further run used the delivered driver with Python 3.14 and the final reactor package. All six JVM starts completed, including the reopen. All 100 cross-domain attempts (50 REST and 50 MCP) and both manufacturing controls passed the pinned result checks. Each start passed timestamp ordering, normalized parity and post-shutdown dataset verification. Cross-domain minimum / median / nearest-rank p95 / maximum was 16.12 / 41.62 / 268.30 / 344.15 ms. The local sanitized ledger `%TEMP%/kb2362-audit-sequential-py314.jsonl` records every attempt and has SHA-256 `65a731d5c658105a7a37c851b8dbcf3cb69bfebb3391582e3e118faa5f9b66b9`. A separate launcher using the default interpreter exited before any request because jsonschema was unavailable. Its ledger is `%TEMP%/kb2362-audit-sequential-v2.jsonl`.

A filesystem comparison covered the reactor POM and 596 production, test and distribution inputs under libraries and ontology. All matched the isolated build. Independent comparison of the Surefire case identities found exactly one addition and no omissions. All 349 protected ontology files and 64 pre-existing analysis reports matched their prior manifest. In this supplemental interval the live index and each of the three retained checkout indexes matched their respective entry hashes. The IDE workspace fingerprint changed from `06a6539bba739e59e7cc80a6676b3c8934ac4049cf8caa5841fb8822c0856ef4` to `96b2c5c9d4e6b1c5b7b454c8808fe60dbbb9179a015f094221f218f977c826ae`. These endpoint observations preserve the earlier Git evidence limitation.
