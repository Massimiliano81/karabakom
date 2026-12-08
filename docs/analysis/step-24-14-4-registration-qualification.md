# Step 24.14.4 — Universal Automatic Registration qualification

## Disposition

Step 24.14.4 production implementation and product qualification are complete.
The maintainer accepted this increment with a scoped exception exclusively for its
observed physical Git index modification. The physical Git index preservation check
remains **NOT PASS**. Its two raw fingerprints and unverified cause are retained below.
This exception does not apply to subsequent tasks. The maintainer separately
authorized Step 24.14.5 implementation without repeating this qualification.

## Scope and implementation

The provider SDK now exposes `startupSource(source, attempt)` with an immutable
attempt UUID, bounded private `SourceStartupReceipt`, existing HTTPS token handling
and retry behavior. Native Java providers use the existing frozen registration
envelope at startup. The packaged integration listener exposes one
`POST /api/v1/integrations/sources/{source}/startup` operation for assigned OpenAPI,
MCP and A2A sources. It resolves the authenticated logical provider and pinned
source ownership, creates the existing private workspace, acquires through the
existing protocol adapter and records immutable source and acquisition receipts.
The caller cannot choose a destination, provenance, provider or adapter. A repeated
attempt returns its original result; a new attempt with unchanged content retains
the source revision. Incomplete normalization remains private with diagnostics.
Registration does not create an offering or grant publication or discovery rights.

The existing TDB2 private attempt transaction now handles an A→B→A source revision:
it reuses immutable draft A and restores the current source head to A. Exact
receipt replay still returns the prior result, and concurrent equivalent attempts
can converge on the already-current revision. A stale attempt for a distinct
revision is rejected before the receipt and head commit. No ontology artifact,
matcher, registry, separate persistence system or publication engine changed.

## Acceptance matrix

| Scenario | Evidence state and boundary |
| --- | --- |
| 1. Native startup | PASS: packaged independent SDK JVM submits and replays a frozen authenticated native envelope. REUSED: accepted Step F packaged four-origin fixture submits a native capability, contract and offering with exact canonical citation. |
| 2. OpenAPI startup | PASS: provider SDK invokes the packaged HTTPS startup route; the assigned Banking OpenAPI source is fetched and normalized. |
| 3. MCP startup | PASS: packaged route acquires the Insurance server discovery and tool inventory pages with authenticated metadata access. |
| 4. A2A startup | PASS: packaged route acquires the Manufacturing Agent Card and skill declaration. |
| 5. Authenticated provider binding | PASS: local provider grant and assigned source owner are checked; response identifies the bound logical provider. |
| 6. Unauthorized rejection | PASS: outsider bearer receives 403 on each source. |
| 7. Fabricated provider identity | PASS: request-supplied provider and destination fields are rejected as malformed; foreign owner receives 403. |
| 8. Immutable original evidence | PASS: post-restart TDB2 inspector hashes original acquired bytes, including all three MCP pages, against the independently served fixture bytes. |
| 9. Exact revision and selector | PASS: private draft revision and acquisition member receipts persist; normalized OpenAPI, MCP and A2A operation keys and source-specific contract content are checked against the served fixtures. |
| 10. Existing normalization adapters | PASS: all three adapters emit private operations and bounded contract JSON; no replacement adapter is introduced. |
| 11. Unchanged restart idempotency | PASS: same attempt replays without reacquisition; new attempt retains the same immutable revision. Native frozen envelope replay retains one receipt. |
| 12. Multiple provider processes and runtime instances | PASS: two separate provider SDK JVMs register the same logical Banking source with no new source revision. REUSED: [accepted runtime registry qualification](runtime-registry-verification.md) and its packaged `RuntimeCheck.java` register `replica` and `second` as distinct instances of one logical provider on unchanged runtime code. The new private fixture itself does not register leases because it has no published offering. |
| 13. No duplicate logical offerings | PASS: the startup route creates no offering. REUSED: accepted Step F four-origin qualification checks four distinct provider offerings and their retained associations. |
| 14. No duplicate canonical identities | PASS: startup performs no catalog mutation. REUSED: accepted Step F four-origin qualification verifies one canonical capability after four governed publications. |
| 15. Changed source revision | PASS: material Banking OpenAPI change creates revision B, retains draft A, and A→B→A restores A as head without rewriting either draft. |
| 16. Concurrent startup | PASS: simultaneous Banking attempts converge on one revision; the other is safely busy or equivalent. Focused workspace regression preserves concurrent same-revision behavior. |
| 17. Interrupted retry | PASS: interrupted HTTPS source response fails closed; the same attempt succeeds on retry. Redirected destination is denied. |
| 18. Restart persistence | PASS: packaged listener closes; a new `RegistrationService.open` checks original evidence, normalized drafts, member receipts, historical B and restored current A. |
| 19. Provider and namespace isolation | PASS: foreign provider and outsider denial at the packaged listener; focused integration tests check source ownership. REUSED: unchanged namespace grant regression in the accepted baseline. |
| 20. Secure acquisition failure | PASS: interrupted response and off-profile redirect fail closed; pinned peer, TLS and credential transport use the unchanged qualified acquisition implementation. |
| 21. Incomplete source | PASS: invalid Manufacturing Agent Card returns private `INCOMPLETE` diagnostics and no new revision; prior complete draft remains readable. |
| 22. Unqualified discovery exclusion | PASS: ordinary packaged REST and MCP discovery return no offering after all four startup intakes, including the incomplete attempt. |
| 23. Historical qualified references | REUSED: accepted Step F packaged four-origin qualification checks exact citations, ownership and discovery after restart; startup never edits them. |
| 24. Publication and governance protection | PASS: startup route grants no publication authority and creates no offering. REUSED: accepted Step F and the current reactor's unchanged governed admission, review and withdrawal tests. |
| 25. Private handoff evidence | PASS: owner-visible source revision, adapter result, operation selectors, contract JSON, diagnostics, acquisition member receipts and exact original bytes survive reopening. Automatic semantic association remains Step 24.14.5. |

The packaged scenario uses Banking, Insurance and Manufacturing examples. It tests
real HTTPS listener, provider SDK, source transports, protocol adapters and TDB2.
The source-specific discovery query is a valid unpublished capability reference;
its empty response proves no offering was published in this fresh installation.
The accepted Step F packaged discovery run separately proves valid published
offerings remain visible. Distinct runtime lease IDs and rich Native capability
declarations are evidenced by the accepted unchanged packaged runtime and Step F
fixtures, respectively, rather than by this private intake fixture.

## Verification and review

The accepted Step 24.14.3.F baseline contains 987 distinct passing tests, zero
failures, errors or skips, and a complete 26-module reactor. Its four-origin and
direct MCP private-proposal results are reused only for unchanged behavior.
The new startup route, SDK and TDB2 head handling received fresh focused tests and
packaged qualification. The testing strategy requires a complete reactor for
this security and persistence change. The full 35-scenario packaging campaign
was not triggered; the new startup scenario and directly affected packaged
four-origin regression are the proportionate packaged scope.

The independent read-only reviewer found one production defect: returning an
earlier immutable draft during A→B→A without moving the private source head.
It also identified fixture gaps for separate provider processes, selector and
contract assertions, and evidence attribution for runtime leases and rich Native
declarations. The TDB2 transaction and packaged fixture were corrected. A focused
regression exposed the pre-existing concurrent equivalent admission contract;
the rule was refined to preserve exact replay and same-revision convergence while
rejecting stale distinct revisions. Targeted independent re-review found no
remaining material defect in the corrected transaction. The reviewer did not
execute tests independently.

Historical failed attempts are retained as local diagnostic logs under
`%TEMP%/kb24144-startup-packaged-diagnostic*.log` and
`%TEMP%/kb24144-focused-replay-20261208.log`. Fixture corrections covered a
missing consumer resource grant, runtime enablement, SDK TLS trust, the safe
`INVALID_RESPONSE` result on interrupted acquisition, a required discovery
capability criterion, and omitted JSON null fields. A previous attempt to route
the older import-publication parity fixture through startup stopped at that
fixture's independent composition oracle before reaching startup; the fixture
was restored unchanged. An in-progress complete reactor was stopped when a
subsequent source correction invalidated its inputs. No failed observation is
recast as passing evidence.

Physical storage failure and supported recovery remain Step 27. Continuous
source synchronization remains Step 24.9. Automatic semantic association,
independent human confirmation and governed publication remain Step 24.14.5;
complete exception triage and targeted requalification remain Step 24.14.6.

## Final evidence and execution duration

| Check | State | Fresh result and retained evidence |
| --- | --- | --- |
| Focused workspace, integration management and provider SDK | PASS | JDK 27 `mvn -o -B -q -pl libraries/karabakom-integration,libraries/karabakom-provider-sdk -am '-Dtest=WorkspaceTest,IntegrationManagementTest,ProviderSdkTest' '-Dsurefire.failIfNoSpecifiedTests=false' package` exited 0 after the final transaction correction; `%TEMP%/kb24144-focused-concurrent-20261208.log`. |
| Complete reactor | PASS | JDK 27 `mvn -o -B clean verify` exited 0 on December 8, 2026, 15:28:06–15:38:16 CET, 10 min 9 s wall time (Maven reports 10:07). All 26 modules succeeded. The 77 clean Surefire XML reports enumerate 988 cases and 988 distinct `(classname, name)` identities, with zero duplicates, failures, errors or skips. The accepted Step F inventory of 987 identities is a subset; the one added identity is `ProviderSdkTest#sourceStartupUsesAssignedIdentityAndRetainsAttemptAcrossRetry`. Log `%TEMP%/kb24144-final-reactor-20261208.log`, SHA-256 `58729470B834C35D4F573546872CCA2A297B71B33D93397BDF3E11635DD24E50`. Sorted identity inventory `%TEMP%/kb24144-final-test-identities-20261208.txt`, SHA-256 `64D64388D6A659C613DE3AD8AA766E582AA3F3F1C044B9D879C1B4F33A71ED00`. |
| Packaged automatic startup | PASS | `python tests/packaging/verify.py --discovery-scenario startup-registration` exited 0 on the final reactor artifacts, 15:38:33–15:38:57 CET, 24 s. Log `%TEMP%/kb24144-final-packaged-startup-after-reactor-20261208.log`, SHA-256 `E6D2212B97765868B1050B83D9D5F612A4DE56B53E6D0FE67CE5D00F7560DFEB`. |
| Affected packaged four-origin regression | PASS | `python tests/packaging/verify.py --discovery-scenario four-origin-canonical` exited 0 on the final reactor artifacts, 15:39:12–15:40:57 CET, 106 s. It retained four exact governed offerings, REST/MCP discovery parity and unauthorized denial after the TDB2 change. Log `%TEMP%/kb24144-final-packaged-four-origin-20261208.log`, SHA-256 `631276152FCBAD5044BC8634A1756792B67F734AB4E5741B0C87D420952CD8FE`. |
| Independent review and targeted re-review | PASS for source review | A separate read-only reviewer examined the production path, packaged fixture and acceptance matrix. It found the A→B→A head defect; the corrected transaction and focused regression were re-reviewed with no remaining material defect. It verified that the Python fixture independently checks selectors and source-specific contract fields. The reviewer did not execute verification commands independently. |
| Complete 35-scenario packaging campaign | NOT_APPLICABLE | The changed TDB2 private source transaction affects the new startup scenario and the four-origin governed import fixture; both ran fresh on final artifacts. No additional packaging impact or policy trigger was established. |

## Git integrity

The raw `.git/index` SHA-256 was
`60B1B5C328C25F5214303FB9F6190FA71C85C76A6B99637D74D65376D1A2F448`
at Step 24.14.4 entry, captured before the first Git operation. It was still that
value immediately before the final Git verification commands. After those
commands it was
`621F33BBB39619F8DCB8C6425991530AEC5E553A141DA3CEFFBC922208E684D1`.
This is a **NOT PASS** for byte-for-byte physical index preservation. The
observation is retained without assigning a specific cause or claiming a repair.
No matching byte backup was found in the local task evidence. The Step F scoped
maintainer exception applies only to Step F and does not resolve this deviation.

Entry and exit HEAD are both `fae169f72320822e1bab6752263cf53340581aa4`;
the staged inventory is empty, and the index tree equals the HEAD tree
`53b6c8d3c87309a99fa771ec0fd490f21f0880da`. `git diff --check` exited 0
with line-ending warnings and no whitespace error. Pre-existing working-tree
changes from accepted earlier increments were preserved. No file was staged,
committed, pushed or switched to another branch.

**Maintainer disposition:** COMPLETED — ACCEPTED WITH SCOPED MAINTAINER EXCEPTION.
Product and test criteria PASS; physical Git index preservation NOT PASS. The
exception covers only the observed Step 24.14.4 physical index modification.
Neither optional Git locks nor another specific mechanism has been verified as
the cause. Step 24.14.5 was subsequently authorized as a separate increment.
