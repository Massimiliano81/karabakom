# AR.10.12.F — Offering scale and bounded discovery

24 December 2026 · [Matrix](ar-10-12-a-assessment.md) · [Baseline E](https://github.com/Massimiliano81/karabakom/tree/45a75ba4d25471a1d816a00c7e7470cd0ffc0b2d) · [GitHub Actions](https://github.com/Massimiliano81/karabakom/actions/runs/51604508051)

**F1 and F2 pass within the measured scope.** The 32-result ceiling and the 65,536-byte response budget both apply. In the 33-offering fixture, the 16-row request succeeded and the 32-row request exceeded the byte budget. No production code, grants or default limits were changed.

## F1 — Exact OpenAPI revisions

The [independentOfferingPublication case](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) uses a separate disposable TDB2 installation. The provider submits 100 operations, an independent human confirms each and the application publisher publishes them. Only the description of operation 37 changes. The test records the revision IRI from each publication’s active members, checks its journal registration and evaluates every revision against one head per observation. It compares sets of review IDs and verifies that the head did not change during each scan.

| Observation | Distinct revisions inspected | Eligible | Excluded |
| --- | ---: | ---: | --- |
| First publication | 100 | 100 | None |
| Replacement and exact replay | 101 | 100 | Predecessor of operation 37 |
| Withdrawal of a different, reused offering | 101 | 99 | Predecessor and withdrawn revision |

The second receipt reused 99 assessments and 99 review IDs. The only fresh review required explicit replacement intent. Replay returned the same publication ID. These counts measure publication eligibility independently of leases, consumer grants and search pagination.

## F2 — Search and admission

The [driver](../../tests/packaging/verify-four-origin-canonical.py) copies a closed four-origin store after unchanged replay. The [population helper](../../tests/packaging/PackagedFourOriginCheck.java) adds 29 independently confirmed technical registrations to the four initial publications. The old benchmark omitted required publication intent and stopped at `PUBLICATION_INTENT_REQUIRED`. Each additional provider now declares coexistence against its own original publication. The 33 offers comprise one Native, 11 OpenAPI, 11 MCP and 10 A2A.

| Boundary | Evidence |
| --- | --- |
| Default joined-tuple budget | [Detached projection probe](../../tests/packaging/PackagedDiscoveryBounds.java) adds ungranted assets to a single Native role. At 1 and 256 distinct joins only the authorized offer is visible. Join 257 raises `DISCOVERY_LIMIT`. This is a query-boundary test, separate from the durable population. |
| Cooperative deadline | With the explicit override removed, policy reads 2,000 ms. Delaying the projected read until expiry caused `DISCOVERY_TIMEOUT` at 2,002 ms locally. No result escaped. |
| Page size and byte limit | Service returned 32 distinct offerings with truncation and rejected a requested size of 33. The 32-row JSON consumed 100,240 bytes locally. Both HTTPS adapters rejected that oversized response with `DISCOVERY_LIMIT` and no candidate page. |
| Candidate exhaustion | On a fresh listener with a three-tuple budget, even a one-row request failed on both adapters. REST returned 413. MCP returned a tool error with no structured results. |
| Shared admission | Following five REST/MCP pairs in one window, the next one-row call on each adapter returned `RATE_LIMITED` (REST 429). This exercises the listener ceiling. Worker-queue saturation under concurrent load was not measured. |

### Timing observations

[Authenticated HTTPS probe](../../tests/packaging/PackagedLeaseRecovery.java) with the same composition, semantic head, search grant, exact capability and no registered leases, including unavailable offers. REST ran first in every pair. MCP used protocol `2026-07-28`. Four 16-row pairs matched in full after removing evaluation time. The ordered rows remained stable between requests and the MCP text agreed with its structured content.

| Local pair | REST ms | MCP ms | JVM heap in use after pair, MiB |
| --- | ---: | ---: | ---: |
| First request on each transport | 2515.77 | 1271.88 | 114.6 |
| Warm 1 | 567.02 | 675.37 | 423.0 |
| Warm 2 | 747.53 | 369.09 | 359.6 |
| Warm 3 | 476.94 | 464.45 | 297.6 |

These wall times include token creation, transport, TLS and parsing. The first REST exchange exceeded two seconds end to end. The cooperative search deadline covers only the server search. MCP benefited from a shared, already active server. Heap samples include the client and server in the same JVM and do not establish peak RSS or a capacity target. No production latency percentile is inferred.

### D46 — Studio read budgets

Each provider read used its own default two-second budget. Work units are diagnostics. On the 33-offer store the OpenAPI reader traversed all 11 distinct revisions and 11 history events at a fixed head.

| Local projection | Rows | Work units |
| --- | ---: | ---: |
| OpenAPI capabilities | 8 + 3 | 1,985 + 683 |
| OpenAPI history | 8 + 3 | 4,291 + 1,454 |
| Industrial provider collection | 4 | 2,558 |
| Maintenance API summary | 1 | 538 |
| Maintenance capabilities | 2 | 469 |
| Maintenance history | 2 | 1,413 |
| Maintenance history detail | 1 | 1,272 |

The industrial fixture activates 43 catalog entries. The original successor rehearsal assumed a single parent publication and failed to locate that event. Its projected detail assertion also expected version 2.2.0. The scoped run uses the existing baseline mode with two independent OpenAPI publications, verifies both 2.1.0 contracts and reads history separately. The legacy industrial successor scenario remains unqualified. Replacement is covered by F1. The historical 832-capability dataset was not rerun.

## Reproduction and limits

Linux, Temurin 27.0.1.1+4, Maven 3.9.11, Python 3.12.16 and packaged JVMs with a 3 GiB heap ceiling. Select Java 27 through `JAVA_HOME` and `PATH`.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am package '-Dtest=RegistryTest#independentOfferingPublication' -Dsurefire.failIfNoSpecifiedTests=false
AR1012_SCALE=1 AR1012_RECOVERY=1 python3 -B tests/packaging/verify-four-origin-canonical.py
D40_INDUSTRIAL_CHECK=1 D40_INDUSTRIAL_SKIP_SUCCESSOR=1 AR1012_SCALE=1 python3 -B tests/packaging/verify-four-origin-canonical.py
```

[CI revision e862e8d2](https://github.com/Massimiliano81/karabakom/commit/e862e8d22d45f506fb40a4ec1fee2635316b6505) passed the targeted Maven package, four-origin scale and recovery run, and industrial baseline. The same scenarios passed locally. The additional shared-rate assertion was then verified locally against the 33-offer store, along with candidate exhaustion and all 14 recovery comparisons. The timing table uses that local rate run. In a separate integrated run the first pair took 1,592.78 and 1,069.78 ms, warm REST ranged from 349.19 to 818.38 ms and warm MCP from 413.61 to 725.97 ms. Sampled heap reached 662.5 MiB. The CI job status and steps were available, but fetching the complete log failed. Artifact hashes below identify the local packages only.

- Server SHA-256 `bfdae45205565f9982a1322c4ecaf7053111310d5d7f3be4c70d63a11e323751`
- Ontology SHA-256 `df45df7015739fc9de3455f9b2d1a3d7b1c23aeb864a35444fa4f534f9e13ac4`

The targeted runs leave the paired Studio walkthrough, integrated review and release qualification open.
