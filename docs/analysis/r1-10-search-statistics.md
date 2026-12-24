# R1.10 — Search statistics

24 December 2026 · Screen, Local Administrator access and seven-day in-memory history approved. Implementation accepted by the maintainer with the limitations below at `ed0cbb355b6df907ebf1e8b313cec96fa8098825`. See [R1.11](r1-11-integrated-studio.md) for subsequent checks. [Roadmap](../../ROADMAP.md#r110--search-statistics)

## Try Statistics

Open the [interactive HTML](r1-10-search-statistics.html) locally. The seven days of shipping examples are fictional. All calculations use the same fixed sample. No network calls, real queries or stored user history.

1. Choose the last hour, 24 hours or seven days. The counts, timings and ranking follow the selected period.
2. Select a bar to isolate a search. The total and line chart now refer to that search. The ranking continues to show the whole period. Select the same row again or **Show all** to reset.
3. Touch, hover over or focus a point to see its interval, count and timings. **View values** opens the same information as a table. Changing the header language preserves the selection.

The remaining System Health, administration, policy extension and Audit Trail work has been removed from R1.10 pending a later decision. Preserve existing screens and audit collection. R1.11 remains integrated qualification.

## Approved measurements

- Measure completed semantic Discovery queries, including searches from Studio, REST clients and MCP agents. Count once at the shared [DiscoveryService.search](../../libraries/karabakom-registry/src/main/java/org/karabakom/discovery/DiscoveryService.java) boundary. Start a monotonic timer on entry and include successful authorized returns, even if no matches are found. Exclude failures, denials, selector reads, internal subqueries, network transfer and provider execution. Never count the Studio request twice.
- Rank the five most frequent semantic requests by exact capability or requested output meanings, using a stable sorted set for multiple outputs. Group requests for the same result regardless of optional inputs. Use only resolved, authorized, published identities. Keep distinct meanings separate even if their labels coincide. Include remaining and unclassified searches under Other to reconcile totals. Never display arbitrary text or supplied identifiers as labels.
- Show count, mean elapsed milliseconds and the time within which 95% of searches finished. The example uses nearest rank on the combined samples. Use weighted totals and merged timing distributions for rollups. Never average interval percentiles. Use five-minute, hourly and daily buckets respectively. Distinguish no traffic, missing history and unavailable measurements. Gaps must not appear as zero latency.

## Implementation

Open **Statistics** as Local Administrator after bootstrap. The [Studio screen](../../frontend/lib/app/search_statistics.dart) reads [statistics](../semantic-discovery.md#search-statistics) on entry, period selection and refresh. Select one of the five bars to filter times locally. The arrows and table expose values without relying on pointer hover or color. Empty intervals have no latency. Studio clears earlier results on failed reads and permission loss.

The HTTP and MCP adapters share one Discovery instance. The [collector](../../libraries/karabakom-registry/src/main/java/org/karabakom/discovery/SearchStatistics.java) counts a successful engine return before transport serialization. Failed evaluations, denied searches, option lists and chart reads contribute nothing. A search without a resolved name contributes to the total and Other. The engine's publication, grant and matching checks remain authoritative. No new dependency, ontology, graph, mapping, AI, provider interaction or persistent store was added.

- A confirmed exact capability takes precedence. Otherwise a named series requires all requested output meanings to be established against visible published parameters. Group by a digest of sorted unique identities. A mapping or unresolvable output without a direct match stays in Other. Labels come from published metadata or the final component of a confirmed capability. Separate identities with matching labels remain separate.
- Keep 2,016 five-minute buckets per process. The displayed window ends now and includes the current partial bucket. Its start is aligned to the next five-minute boundary after the nominal cutoff, or server startup if later. Older buckets expire on the next read or write. Restart clears history. Servers are not combined.
- Each bucket tracks totals and up to 32 distinct named series. Additional identities count toward Other and set the partial ranking warning. A contended write skips recording and sets a partial counts warning. A separate bounded read merges weighted durations and histogram counts. The displayed 95th percentile is an estimated upper bound. These are operational observations and cannot serve as an audit log.

## Checks and limitations

Level 2 targeted evidence for the affected Discovery, authorization, HTTP and Studio paths. The original HTML passed Chromium checks in both languages at four widths. The implementation was checked separately.

- Java 27 packaging passed. Seventeen distinct tests passed across the focused runs, including four collector tests, Discovery request, release and choice tests, MCP dispatch, and five Registry scenarios for MCP, A2A and OpenAPI. Cases include grouping, expiry, restart, unavailable latency, overflow, denied ordinary access and revoked sessions. Existing publication and compatibility assertions passed. The extra MCP run repeated the four collector tests.
- A local synthetic probe populated 2,016 buckets with 32 different groups each under a 128 MiB Java heap. The report reconciled 64,512 observations and returned five entries. One run measured 989 ns per aggregate write on average and 259 ms for the full read. These figures exclude semantic resolution, serialization and concurrent traffic.
- Flutter analysis, release Web build and 17 focused widget and shell tests passed. Cases cover selection, 320-pixel Italian layout, tables, errors, revocation and late replies. The Registry-only navigation test now checks the absence of Statistics and scrolls to Semantic Quality because the deferred System Health item was replaced. The complete Flutter run had 197 passes and the same four failing visual comparisons as R1.9 (login, account access, Registry and user administration). Reference images were retained. Existing translation and Cupertino font warnings remain.
- Chromium used a disposable local HTTPS installation and a test font. A synthetic option in the selector response enabled one actual empty-result search. The protected statistics request used CSRF and returned one search, no named series and no supplied identifier. Switching to seven days retained the count and returned seven intervals.
- Still open are populated live Web and desktop checks, concurrent workload impact, independent review, full Java regression, visual reconciliation and earlier release limitations. The review here was a self-review. No release or merge.
