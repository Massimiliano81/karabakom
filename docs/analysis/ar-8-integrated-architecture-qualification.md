# AR.8 Integrated Architecture Qualification

## Scope and disposition

The maintainer accepted AR.7.2 PASS and completed AR.7 at
`dc0b035333f91e6c1abb4669b8694b716a01ae45`, then authorized AR.8
within the [approved architecture](../adr/0032-consolidated-semantic-platform-architecture.md)
and [AR.1 qualification scope](ar-1-target-architecture-assessment.md). This
qualification makes no production, ontology, POM, fixture or architectural
change. AR.9 and Step 24 remain unauthorized.

**Definitive technical disposition: AR.8 PASS, ready for maintainer acceptance.**
The integrated architecture satisfies the approved boundaries and operating
model on the evidence below. This technical disposition does not itself grant
authorization for AR.9.

## Impact and evidence reuse

The entry tree and staged inventory were clean at the accepted commit. From
the final AR.7.2 implementation commit `4fdbf8b3a1d368cac1f6ea70f58759de809571e8`
to the accepted `dc0b035`, the only changed paths are `ROADMAP.md`, the
AR.7.2 report, retained logs and their inventory. Production code, POMs,
ontology editions, packaging drivers, fixtures and configuration are identical.
The present task changes governance and qualification documents and adds
evidence; it does not change those executable inputs. The Java 27 Windows
environment and offline Maven 3.9.11 used for the fresh reactor match the
recorded AR.7.2 environment. The AR.7.2 independent reviewer verified
scenario impact and retained log hashes; the AR.8 independent reviewer
verified 233 present inventory entries against their hashes and identified
seven missing entries marked as superseded targets. The final AR.7.2 logs
used below are present and digest-verified.

The maintainer explicitly adopted impact-based incremental qualification for
AR.8. The fresh milestone reactor and current runtime dependency/license
inventory were genuine gaps. Other applicable campaigns have unchanged
inputs and are reused, without repeating AR.7.2.

| Area | State | Evidence and architectural conclusion |
| --- | --- | --- |
| Fresh complete reactor and regression | **PASS** | `mvn -o -B clean verify` on Temurin 27.0.1.0.2 and Maven 3.9.11: all 23 projects succeeded in 4:17; 76 Surefire class runs, 983 tests, zero failures, errors or skips. [AR.8 reactor log](evidence/ar-8-reactor.log), SHA-256 `91f94bf7d774f1012df069a1c1e1b7fe853176f12aa0ea695132292048b33feb`. Server runtime dependency convergence passed in the same reactor. |
| Module boundaries and direction | **PASS** | Current reactor has nine Java libraries. Direct internal POM edges are acyclic: Engine and Duration are lower layers; Setup, Persistence, Security and Integration feed Registry; Server composes them; provider SDK has no application reverse edge. Source import inspection found no Engine-to-application, Integration-to-Registry/Persistence, or Persistence-to-Registry/Server reverse edge. `ServerApplication` remains the single store and listener composition root. This matches ADR 0032 AR-D01–D06. |
| Runtime dependency and license inventory | **PASS** | [Inventory](evidence/ar-8-runtime-inventory.json), SHA-256 `d7f168ca848c768b5998310e3899d60196ef9cd54c3decd80514655d4d7c1647`, records 69 final packaged Server runtime and Server/SDK JARs, with SHA-256 per JAR, coordinates where available and license declarations from embedded or locally resolved Maven POM inheritance. All 69 have license metadata; no dependency or version changed in this task. This is a declared-license inventory, not a legal compatibility opinion. |
| Semantic meaning, edition and domain isolation | **REUSED** | [AR.7.2 mandatory scenario matrix](ar-7-2-full-qualification.md#mandatory-scenario-matrix) and fresh reactor semantic tests cover Authority, Duration, new edition, mapping review and sector contracts. Ontologies, mappings, matcher, fixtures and selected editions are unchanged. This also retains accepted AR.2 and AR.3 boundary and parity evidence in their stated scopes. |
| Packaged four-origin lifecycle, independent consumers and operating model | **REUSED** | [AR.7.2 final gates](ar-7-2-full-qualification.md#final-mandatory-gates) include CP7AC four-origin acquisition and cold restore, sector contracts, catalog/Data pin and runtime binding restart. Production and packaging inputs are unchanged. The operating model remains private qualification, independent human confirmation for first complete business associations, automatic governed publication, authorized Discovery, durable replay and bounded reconciliation. No alternate publication route was introduced. |
| Security and governance | **REUSED** | AR.7.2 CP5A–D, Authority and negative sector cases cover policy, principal/ownership separation, technical dependency changes, protected source indexing and non-disclosure. AR.6 packaged REST/MCP audience and shutdown results retain their documented limits. Trust boundaries and inputs are unchanged. |
| Recovery and historical compatibility | **REUSED** | AR.7.2 five-profile retained-original comparison, receipt replay, reopen and cold restore ran on final production artifacts. AR.5's accepted original Step 18.3 substitution and AR.6's exceptional shutdown limitation remain in force. No persistent format or transaction owner changed. |
| Performance and resource bounds | **REUSED** | AR.7.2 Native grouped Duration probe and accepted AR.7 functional/performance checkpoint retain their stated workload and comparison limits. No implementation or workload changed. This does not claim an unmeasured scalability improvement. |
| Independent critical architecture review | **PASS** | A separate read-only reviewer inspected ADR 0032, AR.1 scope, AR.2–AR.7.2 records, POM graph, representative source imports, Server composition, retained evidence and input equality. It identified the fresh reactor and runtime dependency/license inventory as the only unqualified AR.8 gates; both passed above. Its final diff review independently checked the two evidence hashes, 69 artifact digests, reactor counts, report links and status consistency and found no concrete defect. The reviewer did not execute builds. |
| Documentation and task diff | **PASS** | Acceptance status, current testing guidance, ADR and roadmap agree; links, complete diff and `git diff --check` were inspected. No production edit, new feature or architectural redesign is included. |

The accepted limitations remain: unavailable original Step 18.3 installations
under the accepted replacement-fixture exception; historical coverage limits;
AR.6's unexplained historical MCP empty response and exceptional shutdown
recovery limit; Checkpoint 5 global-policy compatibility; the unequal
administrative listing benchmark samples; AR.7.1 whole-reactor resource
accounting and experimental parallelism; performance workload bounds; and
the obsolete default packaged Native rehearsal whose applicable assertions
have equivalent final-code evidence. None is newly asserted as PASS beyond
its documented scope. No new architectural qualification gap was found.

## Maintainer acceptance

On 2026-12-14 the maintainer formally accepted AR.8 technical PASS at
`981dd1c45282fbdba6a0f6a9fbaf29480289bf4f`, including independent
review, retained evidence and documented limitations. AR.8 is completed.
AR.9 Replacement Development Roadmap is separately authorized as planning
work. Its proposed implementation phases require maintainer approval before
any implementation starts; Step 24 remains suspended.
