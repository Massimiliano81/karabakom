# R2.2 — Application logging

25 December 2026 · Accepted with limitations at `87735142998514225a01b65874a511f606035ec7` · [Roadmap](../../ROADMAP.md#r22--application-logging)

The maintainer accepted [R2.1 with limitations](r2-1-compose-distribution.md) at `e5e924df5cb0333dfee3040882b1634dfcb11eaa`. Its Docker and desktop follow-ups remain open. R2.2 changes packaging and logging only. The semantic matcher, authorization rules, provider workflow and durable decisions are unchanged.

## Operator behavior

[Configuration and limits](../platform-deployment.md#application-logs) describe stdout and the Compose log volume. Defaults are INFO, 10 MB per active file, UTC daily rollover, gzip, 14 days and a 200 MB compressed archive budget. This is asynchronous retention. Enforce a separate storage quota for a hard limit.

- The Server replaces SLF4J Simple with Logback Classic and Core 1.6.10. This reuses the SLF4J API and provides JSON encoding and size/time rotation without a custom writer. The runtime inventory pins both JARs. The distribution includes source locations, the EPL option and EPL text in the packaged dependency notices.
- The application stream covers installation verification, store opening, bootstrap and normal startup, shutdown initiation, recovery, automatic publication counts and operational failures. REST decisions use mapped operation or error codes, HTTP status, correlation and available registration IDs. Receipts contribute a restricted provider identifier and selected public states. Private qualification details remain private. Successful polling reads are reduced to DEBUG where appropriate. Heartbeat suppression and rate limit sampling follow existing admission logging.
- MCP records search decisions and errors by correlation. Security audit retains its separate key=value stream. Existing administrative decisions remain in audit. Request bodies, authorization headers, raw exception messages and query terms are outside the application event schema. Operational logs do not prove a durable publication. Use the registration journal for governance history.

## Level 2 evidence

- Java 27 Maven reactor packaging and dependency convergence passed with tests run separately. The offline staging check verified 83 JARs, 110 notice files and 60 pinned third-party runtime dependencies. The four isolated R2.1 build tests passed.
- `python3 tests/packaging/verify-logging.py` passed against the packaged Server. It checks console-only behavior, 12,000 correlated events, a simulated day boundary, size rollover, gzip contents, aged and over-budget archive deletion, level filtering, omission of sensitive diagnostic values, audit isolation and a real startup rejection.
- During review, an initial escape sequence altered audit key names. Corrected the pattern and added a regression check for line breaks and intact correlation fields. The CP5 checker now recognizes the current optional subject field. Synthetic legacy and current events passed and a credential marker was rejected.
- Compose YAML inspection, shell syntax and a disposable launcher test passed. The launcher used a stand-in Java command. Checks covered restricted file creation and rejection of unsafe names, symlinks, invalid levels, absent directories and invalid limits.
- Final targeted run passed 58 tests with zero failures, errors or skips across MCP, Discovery, HTTP registration, native admission, administration, authorization, ontology lifecycle and provider reads. All 1,569 provider security decision lines in the run retained event and correlation keys. The earlier broad selection reported 29 Registry-module tests and 91 Server tests, with one environment error in AiTlsTest.privateAnonymous (no site-local IPv4 interface) and three skips. Counts overlap. An exploratory wider Registry run started with the superseded audit pattern and is excluded from final evidence.

## Remaining checks

Docker was unavailable. Verify a rebuilt image with an empty and an existing volume, ownership, restart persistence, access restrictions, storage exhaustion, quotas, compression overhead and concurrent traffic before release. Run the full four-origin and MCP audit rehearsals with real packaged fixtures. Confirm log collection policies for the combined Docker console and verify exceptional paths, independent review and outstanding earlier gates. No image was published and no merge or release was performed.
