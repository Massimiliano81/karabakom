# D46 Registry read scalability qualification

**State: in progress, architectural scalability checkpoint; mandatory first-release blocker.** This record concerns the 17 December 2026 working tree after the approved D46 assessment and both explicit maintainer approvals for a derived journal effect-subject key and summary/admission witness. It claims neither release nor maintainer acceptance. The subsequent [architectural review](d46-architectural-scalability-review.md) records the quantitative 50/100-offering root cause and decision request. Further production remediation is paused pending explicit maintainer approval; existing implementation and evidence are retained.

## Baseline and dominant costs

The original packaged post-successor four-origin installation (Native, OpenAPI, MCP, A2A, with a governed OpenAPI successor) failed unfiltered collection at 10,000 work units / 309 ms and raw selected detail with history at 10,000 / 245 ms. Both failed closed. Diagnostic profiling found 10 offering candidates and 109 units after effect lookup in collection; the first six raised work to 5,756, the seventh with history to 7,692, and the ninth exhausted the cap. A selected detail had four effect candidates and 120 units after ordering, then exhausted during historical offering reconstruction.

Within one four-origin collection, temporary probes counted four distinct receipt validations (2,382 units), 273 distinct snapshot/subject graph reads (2,567), 288 grant constructions (844), 349 grant lookups and 238 actual authorization checks. Eight full offering reconstructions consumed 403–651 units each; core pins cost 82–127. The first distinct history scopes cost about 1,021 and 1,028 units, while repeated cached scopes cost about five. The approved effect-subject key alone reduced those scopes to 567 and 555 units but did not make raw full-history detail pass. The probes were removed from production source.

## Retained implementation and authority

One **derived, reconstructible witness** sits on each existing TDB journal effect row. Its graph-subject set serves history-scope lookup. A compact difference from that set reconstructs the qualification publication subject set; publication operation/offering/identifier pins have a digest. The provider candidate value comes from the original receipt envelope. New effect rows write these fields atomically. Bounded cold-open verification rederives them from immutable effect graphs, envelope, confirmation and qualification evidence. Reads fail closed until verification finishes. This consolidates the earlier effect-subject representation with the admission witness. No database, module, dependency, global cache, separate projection store or additional index was added.

The witness has no authorization or eligibility flag. Registry still checks exact source ownership, receipt and qualification identity, generated-subject/resource grants, field-owner grants, current graph membership, supersession, snapshot composition, and final fresh grants and head. `ProviderReadBudget` limits, deadline and response-size enforcement were not changed.

Registry now applies exact provider/query/keyset filters before irrelevant enrichment, uses a provider-specific effect candidate lookup for selected detail, skips semantic mapping work for search when no sector roots are installed, and constructs historical core pins without mappings when only history names are needed. HTTP detail header uses the summary projection; history and contract routes use their required projections. Capability, instance and semantic-mapping routes retain full mapping construction because capability names depend on canonical mapping labels. Imported field association owners are calculated once per offering with the original pointer, direction, witness and grant conditions.

## Four-origin read results

Fresh packaged measurements after successor publication follow. Elapsed times are local observations with uncontrolled JVM/cache variation. The unchanged limits are 10,000 units and 2,000 ms per request. Section work includes selected metadata enrichment. The full raw `read(... includeHistory=true)` development API still exceeds 10,000; HTTP serves bounded sections separately.

| Route/projection | Before | After work / elapsed | Remaining work headroom |
| --- | --- | ---: | ---: |
| Current collection, four rows | 10,000 / 309 ms, limit | 3,747 / 188 ms | 6,253 (62.5%) |
| Selected detail header | 10,000 / 245 ms for old full history read | 2,040 / 111 ms | 7,960 (79.6%) |
| History section, three events | 10,000, old full history read | 4,471 / 252 ms | 5,529 (55.3%) |
| Semantic mapping, 16 selected rows | Not separately baselined | 7,089 / 266 ms | 2,911 (29.1%) |
| Capabilities, two selected rows | Not separately baselined | 7,333 / 260 ms | 2,667 (26.7%) |
| Contracts / functional contracts, two rows | Not separately baselined | 2,574 / 118–119 ms | 7,426 (74.3%) |
| Instances, zero active instances | Not separately baselined | 6,757 / 293 ms | 3,243 (32.4%) |

The packaged post-successor HTTPS probe returned four providers in deterministic order, two exact-filtered pages, four detail headers and 20 section responses with no limit failure. This is an API-level Web backend check; an interactive Studio Web walkthrough remains outstanding. The packaged evidence export/restore comparison retained five exact immutable publication evidence records. The selected current contract description and two distinct historical registrations were checked in separate core and history projections at 2,574 and 4,471 units.

## Growth and practical boundary

The governed CP8 fixture scales **offerings across four provider identities**, not provider count. It contains multiple capabilities and revisions. The table compares its previous implementation with a fresh current-build installation. Direct Registry `SearchCriteria` does not itself page the result; HTTPS cursor pagination was checked separately.

| Offerings | Collection before → after | Exact `api` before → after | Selected `api` detail before → after | Historical `api` after |
| ---: | --- | --- | --- | --- |
| 10 | 5,053 → 3,168 units, pass | 1,591 → 1,018, pass | 1,689 → 996, pass | 1,626, pass |
| 50 | 10,000 limit → 10,000 limit | 8,662 → 5,415, pass | 9,244 → 5,317, pass | 8,814, pass |
| 100 | 10,000 limit → 10,000 limit | 10,000 limit → 10,000 limit | 10,000 limit → 10,000 limit | 10,000 limit |

At 50 offerings the selected history has only 1,186 units of headroom; at 100 every measured Providers path fails closed. This is a material capacity boundary despite substantial four-origin improvement. The requested 10/50/100/500 **distinct-provider** characterization is not yet available; these CP8 numbers are not provider-count results. No further persistent index is authorized.

Discovery/Describe were assessed separately on the earlier governed 10/50/100-offering fixture. In 120 completed samples per operation and size, Discovery search medians were 138.058, 142.022 and 321.885 ms; Describe medians were 15.648, 60.865 and 118.485 ms. No completed sample timed out or erred. The current-build governed fixtures passed exact-result one-shot Discovery checks at 10, 50 and 100 offerings. No Semantic Engine production code changed. These observations reveal growth but do not establish a 500-provider boundary.

## Added costs, recovery and security evidence

A fresh copied post-successor store grew from 202,270,190 to 202,279,407 physical `db` bytes after one witness backfill, an increase of 9,217 bytes. The five immutable publication evidence inputs totaled 912,850 bytes. This filesystem delta is not an exact logical witness payload. One bounded cold backfill pass took 219 ms after a 1,206 ms open; later cold verification runs were roughly 130–150 ms on that installation. A current successor confirmation/publication took 1,085 ms with the witness; a pre-remediation build took 1,832 ms on a separately prepared baseline installation. These single, unpaired timings do not isolate the witness's incremental write cost. The current store's physical `db` grew by 66,868 bytes for successor publication, including all normal publication writes. A controlled paired write-cost comparison remains outstanding.

On offline restored copies of the packaged four-origin store, removal of a publication-pin digest, compiled-only subject edge, or provider candidate key each made cold verification fail closed. Removing all derived witness fields and its completion marker rebuilt the witness from authoritative data. Persistence tests also reject effect-graph divergence on cold restore and a wrong provider candidate value. Unsupported in-process mutation that deletes an indexed provider key after cold verification could hide a candidate until restart; the store owns TDB2 exclusively and has no supported mutation API for that condition. This availability/integrity assumption remains for final review.

The latest focused Maven run passed 64 `StoreTest`, 22 `RegistryTest` and one `ProviderHttpTest` cases. The post-review routing correction was package-built and exercised by the packaged successor HTTPS probe; a final focused rerun and broader impact-based server regression remain. Existing positive/negative authorization and exact Native field-owner denial passed in the packaged four-origin fixture. Final grant/head race, cursor and size boundary, restored-server startup, deadline/interruption and interactive Studio Web checks still require final evidence.

## Independent review and disposition

Independent review found a concrete regression: the initial core projection for capability and instance sections omitted canonical mapping labels. The routes were corrected to use full mapping projection, and their measured work is reported above. The reviewer found no further concrete grant bypass or accounting reduction in the corrected association-owner, section or pagination changes. It requests witness tamper/old-store evidence (now obtained), route-level semantic comparison, and final security/race and packaged workflow checks. A final review of the completed diff remains required. D46 is **not ready for maintainer acceptance, commit or push** on the evidence above.
