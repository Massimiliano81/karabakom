# R2.3 — Server readiness

25 December 2026 · Accepted with limitations at `189d2135d6f0cec0d62a42b13f930f9bf7563f79`. Outstanding release checks remain required. · [Roadmap](../../ROADMAP.md#r23--server-readiness) · [Operator guide](../platform-deployment.md#server-health)

The maintainer accepted [R2.2 with limitations](r2-2-application-logging.md) at `87735142998514225a01b65874a511f606035ec7`. Prior checks remain open. No UI, external service, new dependency or change to semantic decisions was added.

## Behavior

- The existing REST listener serves exact public GET paths for liveness and readiness. Responses carry only a fixed status and forbid caching by clients. Protected routes keep their normal access checks.
- Bootstrap remains live and cannot report ready. Normal startup enables readiness after the listener, companion startup and shutdown hook are in place. Shutdown disables it before draining requests. Reading the current TDB2 head uses the existing read-only transaction with a 500 ms deadline. The handler shares results for one second and returns 503 on failure without returning diagnostic data.
- Compose replaces the TCP port check with a local Java GET. The probe shares the existing identity loader, verifies the exact configured certificate on 127.0.0.1, refuses redirects and checks both HTTP status and body. It sends no user credentials. Monitoring never runs a semantic search or contacts providers.
- The combined Server test fixture now reserves stdout for its startup signal. R2.2 application events previously reached that pipe before the signal. Only the fixture redirects those logs to its diagnostic stream.

## Level 2 verification

Java 27 compiled all Server and Server test sources with the existing R2.2 runtime and test dependencies. A locally assembled Server JAR was used for packaged checks. The full Maven reactor was not rebuilt.

- 31 JUnit cases passed across ServerHealthTest, RegistrationTest, AdministrativeHttpTest, ProviderHttpTest and DiscoveryRequestTest. The initial combined run could not start McpFoundationTest from the repository root because its configuration path is module-relative. Rerunning from the Server module passed all 19 MCP cases. Total 50 distinct passes.
- Checks included restricted bootstrap, normal HTTPS, a mismatched certificate, unsupported requests, simulated store failure and recovery, suppression of repeated reads, and shutdown during a read.
- `python3 tests/packaging/verify-mcp.py --profile security` passed against the packaged Server with MCP disabled and enabled. Both paths checked the JSON responses, cache headers and Java probe. Protected access and audit assertions passed.
- The offline staging check verified 83 JARs and 110 notice files. Parsed Compose YAML and verified that the command names the probe class in the staged Server JAR.

Docker was unavailable. Verify startup, bootstrap, normal health, restart and failure transitions on a rebuilt image with actual volume permissions and resource limits. A successful read does not prove write access, external issuer availability, semantic query correctness or recovery from physical storage failure. Independent review and wider release gates remain open.
