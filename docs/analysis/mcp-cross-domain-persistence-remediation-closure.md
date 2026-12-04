# Step 23.6.2.3 — Semantic reasoning acceptance closure

**Step 23.6.2 PASS.** The maintainer accepts the installed reasoning architecture, its measured startup and memory costs, the restart policy and the documented Git resumption exception. The original Step 23.6.2 decision was **CONDITIONAL**. Its identity correction resolved ItemBatch, but three subsequent class controls still timed out. Step 23.6.2.2 resolved those failures and passed technical qualification. This closure records the outstanding decisions and preserves both the original CONDITIONAL and the historical FAIL findings. [Remediation report](mcp-cross-domain-persistence-remediation.md) · [Implementation qualification](semantic-reasoning-lifecycle-implementation.md)

## Functional resolution at the shipped deadline

The final package replayed the eight ordered requests on REST and MCP across two starts. All 32 responses matched the reference categories, candidate contents, ordering, truncation, composition and restored snapshot at the shipped 2,000 ms discovery deadline. The five-second diagnostic run supplied the expected results only. The four class requests account for the original failure and each remaining timeout. [Packaged historical replay](semantic-reasoning-lifecycle-implementation.md#packaged-historical-requests-and-concurrent-consumers)

| Class request | Historical failure | Qualified result |
|---|---|---|
| ItemBatch | REST 503 `PERSISTENCE_FAILURE` during unnecessary inference preparation | One compatible active binding. Asserted identity and expected class kind were established. |
| Batch | `DISCOVERY_TIMEOUT` | One compatible binding. The unequal-class comparison required no ground inference calls. |
| Item | `DISCOVERY_TIMEOUT` | Zero compatible candidates. Two genuine negative ground observations retained the bounded matcher's PARTIAL result. |
| belongsToItemBatch | `DISCOVERY_TIMEOUT` | Zero compatible candidates. The property remains unsupported as a class. |

## Accepted architecture and recovery

Each hosted installation reuses its existing Ontology Engine to prepare one detached, ontology-only OWL Micro session before discovery becomes ready. Preparation failure prevents service construction. The input includes installed ontology individuals. Enterprise publication updates request-visible snapshots without rebuilding the session. Grants, historical mappings, enterprise assertions and runtime observations remain outside the session. A different installation prepares its own session. [Architectural assessment](semantic-reasoning-lifecycle-assessment.md) · [ADR 0026](../adr/0026-installed-discovery-reasoning-session.md)

Equal IRIs use asserted-only identity matching with class-kind validation. Unequal pairs use the directional matcher with genuine inference. A fair interruptible gate serializes their access. Waiting for the gate and lifecycle lock, and performing the comparison, consume the same discovery deadline. Synchronous provider work can overrun before control returns and the late result is discarded. A provider failure poisons the comparator, which fails closed until installation restart. The maintainer accepts restart as the recovery policy. Controlled shutdown stops admission, drains active work and disposes of the reasoning session and owned store resources. [Lifecycle qualification](semantic-reasoning-lifecycle-implementation.md#failure-and-shutdown)

## Startup and memory disposition

The maintainer accepts the following costs for the qualified cross-domain workload. Preparation and stabilized heap came from paired store measurements. Launch-to-ready came from hosted runs and includes other startup work. [Startup and memory](semantic-reasoning-lifecycle-implementation.md#startup-and-memory) · [Sustained process measurements](semantic-reasoning-lifecycle-implementation.md#sustained-process-memory-and-inference)

| Observation | Accepted measurement |
|---|---:|
| Reasoning preparation | 1.950 s |
| Launch to ready | 6.271 s, previously 4.537 s |
| Sampled preparation heap peak in the measured first cycle | 534 MiB |
| Stabilized whole-JVM heap | 208 MiB, previously 150 MiB |
| Estimated stabilized whole-JVM heap increment | 58 MiB |
| Peak process working set during sustained inference | 1,661 MiB |
| Heap after store close | 143 MiB after each of two measured cycles |

The existing two-minute observational preparation allowance is accepted for the exercised startup profile. A late preparation can be rejected once the synchronous provider returns. This establishes no formally enforced production startup deadline. Heap samples, a 90-second sustained run and two close cycles support workload-specific observations only. They establish neither a production capacity guarantee nor a formal resource SLA.

**Step 26 Production Readiness** will assess capacity sizing, startup timeout policy, reasoning health monitoring and possible automatic recovery. Implementation of any such change requires a separate decision.

## Retained qualification and applicability

**REUSED — Step 23.6.2.2 Standard regression and packaged qualification.** Filesystem comparison with the retained final build source under `%TEMP%/kb23622-final/src` matched all 654 compared files across the reactor POM, Maven configuration, libraries, services, tests, configuration, infrastructure, tools and ontology inputs, excluding build outputs and Python caches. The SHA-256 values of the sequential, historical and contention ledgers and the independent corrected sustained rows and process-memory samples matched the published values. All 14 retained final qualification exit records reported zero. This documentation decision changes none of the tested inputs. No technical rerun was needed. [Qualification record and evidence locations](semantic-reasoning-lifecycle-implementation.md)

| Reused check | Accepted evidence |
|---|---|
| Clean reactor and dependencies | 673 passing tests, covering all 672 historical identities, with zero failures, errors or skips. Dependency convergence passed. All 65 package dependency filenames and all 55 external runtime JAR fingerprints matched the baseline. |
| Repeatability and reopen | 100/100 ItemBatch requests without retries, 50 per protocol across five independent cross-domain packaged JVM starts. The second start reopened the first store. Both additional manufacturing controls passed. |
| Sustained inference | 72,892/72,892 Item comparisons met the corrected PARTIAL oracle under two-caller contention. The earlier failed COMPLETE-oracle run remains recorded and contributes no successes. |
| Concurrent REST/MCP | Ten admitted searches preserved inference and consumer-specific visibility. The eleventh admission received the expected rate limit. |
| Installation coverage | Native, banking, insurance, manufacturing and cross-domain packaged checks passed. All 36 normalized store comparisons, including reopened cross-domain cases, matched fresh-session controls. |
| Governance and historical compatibility | Governed banking and native authority workflows preserved historical schema and mapping decisions, publication behavior, restricted disclosure and protocol parity. Closed archives verified. |
| Failure and shutdown | Qualification covered preparation failure, waiting expiry and interruption, synchronous overrun, provider poisoning, draining and exactly-once disposal, and successful inference after reopening. |

Supplemental platform checks used their diagnostic settings. The 32/32 historical comparisons and the repeatability series supply the shipped-deadline evidence. The full composition-transition and recovery matrix remains assigned to Step 23.6.4. [Qualification scope](semantic-reasoning-lifecycle-implementation.md#semantic-equivalence-transactions-and-recovery)

## Git resumption exception and repository preservation

**Exception accepted exclusively for the documented Step 23.6.2 resumption.** Git status, worktree and diff inspection began before fresh per-command fingerprints and preventive settings were in place. The remediation report records matching entry and closing raw index fingerprints over that interval. The retained `%TEMP%/kb2362-audit-preserve-v2.json` agrees with the reported live SHA-256 `a5026587ba669ef46eaf085db7288da8f4582ce9626dcd5ca7b50d4d8632eb30` and the common SHA-256 `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb` for the three retained indexes. Full per-command procedural compliance was never established. No retrospective compliance claim or index restoration or modification is authorized. Future inspections remain subject to the complete Step 22.8.2 procedure. [Historical exception](mcp-cross-domain-persistence-remediation.md#preservation-hygiene-and-independent-review) · [Preventive procedure](semantic-discovery-final-acceptance-closure-2.md)

**Closure verification — Incremental.** Filesystem inspection covered the live raw index and the three retained checkout indexes. The closure interval's live SHA-256 was `124e21c8d2ce1bbcc8242d53de57b21dabb22b1011812aa789dbe65ef2b5d5f8`. All three retained indexes had the common digest above. Entry and closing values matched for each. The 4,349 pre-existing files outside Git metadata had matching entry and closing manifests (SHA-256 over sorted UTF-8 lines of digest, two spaces, relative path and LF): `b282287c14431735ff513ada878a34aca63af1b2a605a023bfe9b130e8787755`. The only addition was this closure. The original Step 23.6 FAIL report retained SHA-256 `07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0`. No Git process ran, so the per-command inspection journal has zero entries. Nothing was staged, committed or restored. [Historical FAIL report](mcp-discovery-server-final-acceptance.md)

## Readiness decision

**Step 23.6.2 PASS. Step 23.6.3 is ready for separate maintainer authorization.** This closure ends work at Step 23.6.2.3. Step 23.6.3 has not started. Overall **Step 23 remains FAIL** and **Step 24 remains on hold**.
