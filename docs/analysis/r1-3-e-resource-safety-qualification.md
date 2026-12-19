# R1.3.E Provider consultation resource-safety qualification

## Scope and evidence state

This record covers the 19 December 2026 Production remediation on the existing
Manufacturing installation. It does not revise the historical D46 or D47
qualification records. The accepted diagnostic baseline used a copy of the
populated installation and the real `manufacturing-reviewer` account. The
production candidate repeated the same 17 requests, filters, revisions, active
leases and identities on that copy. The original installation kept all 12
providers, including withdrawn providers; its volumes were not replaced during
the isolated measurements. The candidate runs used the configured 4 GiB server
memory cap and preserved the two-request Provider admission limit, persistence
worker/queue bounds, 120/minute rate limit, 2,000 ms deadline, backend page
bounds and 256 KiB serialized response limit.

The baseline had a diagnostic-only 1,000,000-unit ceiling to expose work after
the production 10,000-unit rejection. The corrected candidate has no global
consultation work ceiling; work units remain diagnostic. Thus the same
Manufacturing requests can be compared without changing the dataset. Values
below are one cold or cooling observation per route, not latency distributions.
Elapsed time is server handler time. CPU and allocated bytes sum caller and
Persistence worker threads; allocated bytes are not retained heap. TDB2 counts
completed top-level transactions. Authorization decisions count correlated
audit decisions, including the final exact grant rechecks. Bytes are exact
serialized response bytes. Every before and after route returned HTTP 200 on
the diagnostic installations; the unmodified production image returned 413
for several of these operations.

The original diagnostic table's audit parser counted `AUTHORIZED` but missed
`RESOURCE_DENIED`. This record recounts both codes from the retained raw logs;
the baseline report itself has not been rewritten. Denied candidates remained
withheld and did not appear in partial results.

## Manufacturing matrix

Each cell is **before → after** on the same operation.

| Operation | Work | Elapsed ms | CPU ms | Alloc MiB | TDB tx | Auth decisions | Bytes | Records |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Default Registry | 25,636 → 25,612 | 339.1 → 314.5 | 306.5 → 275.4 | 275.4 → 166.8 | 83 → 71 | 739 → 739 | 2,209 → 2,209 | 10 → 10 |
| Exact provider text | 25,636 → 25,612 | 262.0 → 200.5 | 234.6 → 180.2 | 270.1 → 161.6 | 83 → 71 | 739 → 739 | 279 → 279 | 1 → 1 |
| Partial provider text | 25,636 → 25,612 | 227.5 → 199.3 | 204.0 → 176.5 | 270.1 → 161.5 | 83 → 71 | 739 → 739 | 495 → 495 | 2 → 2 |
| Empty provider text | 19,876 → 19,852 | 212.0 → 143.7 | 201.9 → 138.3 | 225.8 → 120.2 | 80 → 68 | 724 → 724 | 68 → 68 | 0 → 0 |
| OpenAPI origin | 25,668 → 24,750 | 242.0 → 193.6 | 219.9 → 163.1 | 270.2 → 155.7 | 94 → 76 | 739 → 695 | 1,565 → 1,565 | 7 → 7 |
| Active lease | 25,636 → 25,612 | 243.3 → 175.7 | 217.2 → 157.7 | 269.3 → 161.4 | 83 → 71 | 739 → 739 | 279 → 279 | 1 → 1 |
| Exact summary | 12,973 → 12,971 | 125.9 → 85.8 | 107.9 → 74.5 | 121.2 → 81.9 | 21 → 20 | 267 → 267 | 211 → 211 | 1 → 1 |
| Provider detail | 13,694 → 13,694 | 103.2 → 86.8 | 86.0 → 70.1 | 95.4 → 66.2 | 3 → 3 | 199 → 199 | 430 → 430 | 1 → 1 |
| Capabilities page 1 | 3,505 → 3,505 | 49.2 → 41.4 | 48.1 → 40.5 | 47.7 → 29.8 | 10 → 10 | 123 → 123 | 7,020 → 7,020 | 16 → 16 |
| Capabilities page 2 | 2,677 → 2,677 | 38.0 → 29.2 | 37.2 → 28.2 | 41.4 → 27.6 | 10 → 10 | 95 → 95 | 5,276 → 5,276 | 13 → 13 |
| Selected contracts | 3,272 → 3,272 | 34.1 → 36.9 | 32.7 → 32.6 | 27.6 → 22.7 | 15 → 15 | 36 → 36 | 851 → 851 | 1 → 1 |
| Functional contracts | 6,121 → 6,121 | 56.8 → 41.2 | 51.4 → 35.5 | 61.7 → 32.8 | 3 → 3 | 199 → 199 | 1,348 → 1,348 | 3 → 3 |
| Semantic mappings | 2,891 → 2,891 | 45.4 → 40.1 | 42.8 → 37.2 | 32.9 → 23.7 | 25 → 25 | 68 → 68 | 3,641 → 3,641 | 4 → 4 |
| Selected instances | 11,794 → 5,989 | 120.6 → 64.8 | 92.8 → 52.8 | 100.5 → 52.2 | 9 → 9 | 45 → 36 | 388 → 388 | 2 → 2 |
| Full instances | 32,498 → 32,498 | 194.2 → 73.6 | 178.0 → 62.5 | 208.4 → 73.5 | 3 → 3 | 926 → 926 | 1,373 → 1,373 | 2 → 2 |
| History events | 7,180 → 7,180 | 29.3 → 26.7 | 28.2 → 25.5 | 24.5 → 19.2 | 14 → 14 | 36 → 36 | 495 → 495 | 1 → 1 |
| Selected history | 5,002 → 5,002 | 17.5 → 14.6 | 16.5 → 13.9 | 15.6 → 12.7 | 13 → 13 | 19 → 19 | 199 → 199 | 1 → 1 |

The selected-history row above has the same 5,002 work units before and after;
its TDB2 transaction count is 13 in both runs. The serialized responses and
record counts matched for every matrix operation. Early origin filtering cut
that filter's decisions and transactions. Request-local reuse of a validated
human grant removed repeated persisted-grant decoding; final live grants and
head are still rechecked. Precompiled equivalent resource-IRI validation
patterns removed regex compilation for each grant resource. Selected instance
retrieval avoids a third semantic reconstruction while reobserving exact lease
status and rechecking grants, head and runtime epoch before release.

Exact and partial text searches still examine all provider candidates because
the supported substring search covers admitted display names and descriptions
as well as IDs. Without a persisted name index or changed search contract,
skipping a candidate on ID mismatch could omit an authorized name match. The
unchanged audit-decision counts reflect retained resource-level decisions;
live persisted-grant retrieval is now reused within each projection. The
remaining 71 collection transactions and 166.8 MiB allocation are observed
costs, not claims that internal per-candidate lookup has been eliminated.

### Repeated warm measurements

On the final candidate, 20 default Registry collections and 10 full-instance
requests all returned HTTP 200. Server elapsed median / 95th percentile was
156.9 / 169.1 ms for the collection and 78.6 / 87.1 ms for full instances.
CPU median / 95th percentile was 137.4 / 149.6 ms and 65.6 / 75.0 ms;
allocation median / 95th percentile was 160.8 / 160.9 MiB and 72.3 /
72.6 MiB respectively. The collection used 71 transactions and 739 total
authorized or denied audit decisions on each warm run; full instances used
3 transactions and 926 decisions. Every request returned the same record count
and response size as the matrix. The 4 GiB-capped container's observed memory
usage at ten-request intervals was 370.6, 365.5 and 360.9 MiB; after the run
it was 347.9 MiB. A separate Java flight recording of five repeated
Manufacturing collections showed post-GC heap returning to about 25 MiB, with
warm young-generation pauses under 7 ms. The recording used the earlier
lifecycle candidate with the same worker cleanup path; the final candidate's
steady container memory and allocation series provide its direct recovery
observation.

## Worker lifecycle and resource recovery

The Provider budget signals deadline cancellation; Persistence observes the
signal before worker entry, after its lock and TDB2 transaction entry, during
bounded traversal and before exit. The owning worker closes its transaction.
The HTTP Provider admission permit is retained until that worker finishes
cleanup. No cross-thread `dataset.end()` is used.

In twelve controlled deadline overruns on the Manufacturing clone, each read
entered a real journal-page transaction and then exceeded a 250 ms budget.
At expiry, one worker and one transaction were active, one of eight Persistence
permits was held and the queue was empty. Before the caller returned, both
active counts reached zero and all eight permits were available. Recovery lag
was 51–82 ms (the injected work deliberately continued to 300 ms). Each
subsequent healthy head read completed in 0.3–0.9 ms without restart. A
separate diagnostic-only delayed HTTP run returned twelve 504 timeouts, then
a healthy 200 in the same process. An eight-request delayed burst returned
two 504 and six 429, then another healthy 200. A normal candidate burst of
two concurrent reads returned two 200 responses; four bursts of eight returned
two 200 and six 429 each, then a healthy 200. The persistence queue and worker
pool remain bounded. Existing exception, admission, queued-deadline,
interruption and resource-limit tests were retained; new worker and real TDB2
tests assert cleanup before caller release.

The retained 832-capability governed fixture passed a fresh current-source
traversal for full and limited identities: 52 pages, 832 unique revisions,
maximum 3,795 work units per page, with no duplicates. The qualified fixture
was not reduced. The HTTP response encoder's 256 KiB UTF-8 limit and
authorization-denial paths have focused regression coverage. These results
support removal of the generalized work rejection for Provider consultation;
they do not authorize removing specific structural, response, concurrency or
rate limits.

Cooperative cancellation cannot force an arbitrary uncooperative worker to
exit exactly at two seconds. A caller waits for that worker's owned cleanup,
so response termination may occur later if a worker fails to reach a
checkpoint. The measured Manufacturing operations and injected timeout runs
drained promptly; a hard upper bound on arbitrary third-party blocking code
is not claimed.

## Evidence and acceptance boundary

The qualified production image (`sha256:b70597447a24acfc68d8dfe4e953d4732762f40d99abad8c79fca991db5454b2`)
was deployed to the existing `karabakom-r13e` Studio and runtime-client
containers. The original installation, TLS, identity and runtime-data volumes
and the `https://localhost:18443/studio/` URL were retained. On the live
installation the reviewer account received HTTP 200 on all 17 matrix routes,
with the expected record counts and response bytes. The Registry separately
returned 10 current and 2 withdrawn providers. The runtime client continued
renewing its two active leases after deployment.

Authenticated Studio Web and Windows Desktop walkthroughs with
`manufacturing-reviewer` displayed the populated default Registry, a
two-provider `planning` search, and the production-planning capability,
contract, semantic mapping, active-instance and history sections. Web also
displayed both withdrawn providers using the visibility filter. The Windows
release build was used for the Desktop walkthrough. A permanent Provider HTTP
regression exercises the measured 25,636 and 32,498 consultation work levels
with the observed small response size. The existing governed Registry fixture
also now runs actual provider collection and selected-instance reads after
those same work levels have been charged, asserting the authorized records.
Both focused Maven regressions passed. The complete Manufacturing matrix
remains the end-to-end regression evidence.

The ignored local evidence directory `.local-demo/r1-3-e/` contains the
baseline and candidate joined matrix JSON, lifecycle probe, timeout and
concurrency sequences, warm request logs, JFR recording, 832 traversal and
build/test transcripts. Independent critical reviews identified and led to
corrections for transaction entry cancellation, timeout classification,
authorization audit, runtime admission order, clock-driven lease status and
final grant/head/epoch ordering. The last review found no remaining concrete
instance authorization or runtime-equivalence blocker.

## Formal acceptance and closure

**PASS — formally accepted by the maintainer on 19 December 2026.** The
maintainer completed personal visual and functional evaluation of the
persistent Manufacturing demonstration and accepted the current Studio Web
and Windows Desktop implementation. The maintainer confirmed removal of the
generalized 10,000-unit rejection only from Studio Provider consultation reads,
while retaining effective deadlines, worker-owned transaction cleanup,
admission limits, pagination and response-size limits. The four additional
SDKs are mandatory R2 deliverables and R3 qualification requirements.

D46 and D47 qualification records remain historical evidence for their stated
checkouts. Further memory allocation and TDB2 transaction optimization are
future performance improvements; they are not conditions of this acceptance.
R1.4 assessment and disposable visual prototyping are authorized separately.
R1.4 production implementation and public release are not authorized.
