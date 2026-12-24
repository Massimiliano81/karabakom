# R1.10 — Search statistics

24 December 2026 · Scope changed by maintainer. Screen, access and collection design awaiting approval. [Roadmap](../../ROADMAP.md#r110--search-statistics)

## Try Statistics

Open the [interactive HTML](r1-10-search-statistics.html) locally. The seven days of shipping examples are fictional. All calculations use the same fixed sample. No network calls, real queries or stored user history.

1. Choose the last hour, 24 hours or seven days. The counts, timings and ranking follow the selected period.
2. Select a bar to isolate a search. The total and line chart now refer to that search. The ranking continues to show the whole period. Select the same row again or **Show all** to reset.
3. Touch, hover over or focus a point to see its interval, count and timings. **View values** opens the same information as a table. Changing the header language preserves the selection.

The remaining System Health, administration, policy extension and Audit Trail work has been removed from R1.10 pending a later decision. Preserve existing screens and audit collection. R1.11 remains integrated qualification.

## Proposed measurements

- Measure completed semantic Discovery queries, including searches from Studio, REST clients and MCP agents. Count once at the shared [DiscoveryService.search](../../libraries/karabakom-registry/src/main/java/org/karabakom/discovery/DiscoveryService.java) boundary. Start a monotonic timer on entry and include successful authorized returns, even if no matches are found. Exclude failures, denials, selector reads, internal subqueries, network transfer and provider execution. Never count the Studio request twice.
- Rank the five most frequent semantic requests by exact capability or requested output meanings, using a stable sorted set for multiple outputs. Group requests for the same result regardless of optional inputs. Use only resolved, authorized, published identities. Keep distinct meanings separate even if their labels coincide. Include remaining and unclassified searches under Other to reconcile totals. Never display arbitrary text or supplied identifiers as labels.
- Show count, mean elapsed milliseconds and the time within which 95% of searches finished. The example uses nearest rank on the combined samples. Use weighted totals and merged timing distributions for rollups. Never average interval percentiles. Use five-minute, hourly and daily buckets respectively. Distinguish no traffic, missing history and unavailable measurements. Gaps must not appear as zero latency.

## Server assessment and proposed safeguards

[Discovery](../semantic-discovery.md) exposes individual results. Its diagnostic probes time parts of a request. The [HTTP adapter](../../libraries/karabakom-server/src/main/java/org/karabakom/discovery/DiscoveryHttp.java) and [MCP tool](../../libraries/karabakom-server/src/main/java/org/karabakom/mcp/SemanticTools.java) do not provide the time series and rankings needed here. A Studio-only count would miss external clients.

Propose a read-only page and bounded aggregate endpoint restricted to the Local Administrator after bootstrap. Keep rolling in-memory aggregates for up to seven days per server, with a fixed memory budget and no raw payloads, user identifiers, business values, credentials or per-request logs. Show the start of available history after restart. Mark incomplete rankings or approximate percentiles explicitly when a bound affects precision. Updating statistics must never block or change discovery decisions. Refresh on page entry, period change and explicit refresh. No new infrastructure or external chart service.

## Evidence and next decision

Chromium checks passed at widths of 1360, 890, 390 and 320 CSS pixels in Italian and English. Checked time windows, descending counts, totals including Other, selection and reset, keyboard access, table reconciliation, layout fit and absence of external requests. No production implementation or telemetry collection in this change.

Before implementation, confirm the screen, Local Administrator access and rolling history including restart behavior. Qualify counted routes, resource limits, grants, expiry, no-traffic and failure states, timing overhead, Web and desktop during implementation. Earlier limitations remain open.
