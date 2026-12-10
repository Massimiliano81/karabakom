# AR.6 Unified Server qualification

**Maintainer disposition (2026-12-10): AR.6 — ACCEPTED WITH DOCUMENTED RESIDUAL LIMITATION.** The maintainer accepts commit `0e43f5801050514f0d4bd1cb3dbf71d0607b7fdd`, its qualification evidence and independent static review. The historical MCP HTTP 200 empty response remains unexplained. Exceptional shutdown recovery can retain shared resources when MCP close is unconfirmed; automatic recovery of that exceptional state is not established. The historical recommendations below remain as recorded at their respective checkpoints.

## Historical technical status before maintainer acceptance

**Implementation and technical qualification complete; maintainer acceptance and independent AR.6 review remain open.** The maintainer accepted AR.5 at commit `60d0e0988b25a77d8f309109ca335962fb8e4bdd` with the documented historical compatibility exception. The original Step 18.3 check remains NOT_RUN. The accepted reference is nine Java libraries, 23 Maven projects, 964 tests and 73 suites. AR.5 qualification was not repeated for this work.

## Architecture and ownership

| Boundary | Before AR.6 | Current work | Required final state |
| --- | --- | --- | --- |
| Application artifact | `karabakom-mcp-server` | Renamed to `karabakom-server` in the reactor and active packaged paths | General Server owns installation bootstrap and assembly. |
| REST listener | `RegistrationHttp` in Registry | Moved into Server; `ServerApplication` coordinates startup and shutdown | Server owns listener implementation and lifecycle. |
| MCP listener | `McpListener` in MCP Server | Now packaged in Server | Server coordinates it with REST under one lifecycle. |
| Shared store | Opened and closed by `RegistrationService` and `RegistrationHttp` | Server opens one concrete TDB2 owner; its borrowed RegistrationService does not close it | Server opens exactly one TDB2 owner and closes it once after listener drain. |
| Use cases | Registration, Registry, Runtime and Discovery assembled by factories and compatibility casts | Profile entry points assemble explicit shared capabilities in Server; compatibility factories remain | Server explicitly injects Persistence's six public interfaces and shared services; Registry retains use cases. |

`RegistrationHttp`, `RuntimeHttp`, `DiscoveryHttp` and `McpApplication` now delegate to `ServerApplication`. The production profile path passes capabilities from one `Tdb2KnowledgeStore` into a shared Registry, Runtime and Discovery assembly. The older `RegistrationHttp.start` and `DiscoveryHttp.routes` factories remain for independently assembled callers and their existing qualification helpers. The complete reactor, packaged clients and lifecycle checks passed; independent review remains unavailable in this run.

## Implementation checkpoints

| Checkpoint | State | Evidence or remaining work |
| --- | --- | --- |
| 1. Storage ownership | PASS | `Tdb2KnowledgeStore.openOwned` retains public interface-returning `open` and `create`; Server owns close; borrowed registration checks the existing composition context. |
| 2. Transport ownership | PASS | Three HTTP classes and five affected test classes moved to Server. Registry has no listener source or Server dependency. |
| 3. Shared composition | PASS | Server profile assembly supplies the same store and mapping reviews to registration, governance and discovery; packaged governance and discovery checks passed. |
| 4. Entry points | PASS | Four listed mains delegate to the common profile assembly; packaged local, runtime, discovery and combined modes passed. |
| 5. Lifecycle | PASS | Coordinated startup, rollback, request drain, companion shutdown and protected store close run in `ServerApplication`; isolated packaged shutdown checks passed. |
| 6. Focused verification | PASS | Initial selected run had one expected-error ordering failure in `MemoryRuntimeStoreTest`; the corrected case passed. Moved transport tests and isolated packaged lifecycle checks passed. |
| 7. Full Qualification | PASS for technical checks | Fresh clean reactor, packaged REST/SDK driver, MCP security/native/banking and isolated shutdown suites exited 0. Independent review is separately NOT_RUN. |

## Transport assessment

The approved initial design retains JDK HTTP for REST and Jetty for MCP. Moving REST onto Jetty would remove one listener API and possibly simplify shutdown coordination, but would also require requalifying REST TLS configuration, certificate behavior, request admission, concurrency and size limits, error mapping, graceful drain, audience isolation and packaged clients. No measured maintenance or runtime benefit currently offsets that migration and its security qualification cost. Retain the two transport implementations; one composition root need not imply one listener. Revisit only with a concrete measured proposal and separate maintainer decision.

## Qualification record

| Check | State | Evidence or gap |
| --- | --- | --- |
| AR.5 baseline | REUSED | Accepted commit and AR.5 report; no AR.5 campaign repeated. |
| Renamed module focused reactor | PASS | `mvn -o -B -pl libraries/karabakom-server -am test` on Temurin 27: 21 selected/dependency projects succeeded, including 19 `McpFoundationTest` cases. Log: `%TEMP%\ar6-focused.log`. Initial default-JDK-21 attempt failed before the affected module and is not qualification evidence. |
| Complete AR.6 reactor | PASS | Fresh final-source `mvn -o -B clean verify` on Temurin 27, 23 projects, 80 Surefire suites, 1,012 tests, zero failures or errors; Server dependency convergence passed. Log: `C:\temp\ar6-full-final.log`. |
| REST/MCP parity, SDK, Discovery and Runtime | PASS | Final-artifact `python -X utf8 -B tests/packaging/verify.py` exited 0 (`C:\temp\ar6-packaging-final-build.log`); MCP native and banking profiles exited 0 (`C:\temp\ar6-mcp-final-native.log`, `C:\temp\ar6-mcp-final-banking.log`). |
| Authentication, authorization, TLS, audience and limits | PASS | Final-artifact MCP security profile exited 0 (`C:\temp\ar6-mcp-final-security.log`); packaged REST/SDK and MCP runs exercised negative grants, TLS, audience, shared rate and concurrency limits. |
| Disabled transports, partial startup, drain, restart and shared store | PASS | Final-artifact `python -X utf8 -B tests/packaging/verify-shutdown.py` exited 0 (`C:\temp\ar6-shutdown-final.log`): bind rollback, REST/MCP drain and reopen, concurrent shutdown, protected native read/write/deadline/queued work and terminal release diagnostics. An earlier concurrent run returned an empty MCP response; isolated final run passed. |
| Independent packaged clients and dependency convergence | PASS | Packaged Python clients, Java SDK and provider rehearsals passed in the REST/MCP drivers; Server Maven dependency convergence passed in `C:\temp\ar6-full-final.log`. |
| Ontology composition and English-3 parity | NOT_APPLICABLE | No semantic artifact or matching behavior change is planned. Reassess if inputs change. |
| Historical persisted-data compatibility | REUSED | AR.5 retained fixture result applies only while Persistence and formats remain unchanged; original Step 18.3 remains NOT_RUN. |
| Independent AR.6 review | NOT_RUN | Independent reviewer unavailable in this run. Author self-review covered the task diff, ownership, failure cleanup, compatibility and docs; this does not replace independent review. |

The first packaged REST run stopped before HTTP admission because the harness placed both the
Server dependency directory and the same ontology JAR on its classpath, making
`META-INF/karabakom/native.json` ambiguous. The corrected harness adds only absent external
Server dependencies; the final packaged run passed. The first MCP multi-profile driver passed its
security profile, then stopped at a pre-existing extra argument in its `verify_parity` call.
That invocation is corrected in the driver; native and banking discovery qualification passed.
The next REST driver reached manufacturing discovery but its helper classpath repeated external
Server dependencies; startup reported `INVALID_SHAPES/UNDETERMINED`. The helper now adds only
missing dependencies. The final packaged run exited 0; the failed attempts remain recorded.

## Semantic scope

No ontology, SHACL, mappings, reasoning engine or persisted format changed. Application assembly
now gives Discovery the effective mapping reviews of the same Registry that serves governance.
Packaged native and banking discovery checked authorized and denied decisions, published,
unreviewed, revoked and conflicting mappings, snapshot staleness and workload bounds. The
ontology composition and English-3 parity campaigns remain outside AR.6; accepted AR.5
historical storage evidence applies because the persisted format and writer logic are unchanged.

## Acceptance recommendation

**Technical qualification PASS; maintainer acceptance pending independent review.** The single
Server composition root, explicit injection, listener and store ownership, failure rollback,
restart and packaged client boundaries passed their applicable checks. The first concurrent
shutdown run's empty MCP response was not reproduced in the isolated final run and remains a
timing limitation for independent review. AR.7 is outside this authorization.

## Independent static review closure — 2026-12-10

The independent review of `3772409edf25a3681a47244d3ab79d7037096c1c` confirms Server
composition, explicit application assembly, shared storage ownership and transport migration.
Its three follow-up findings are resolved as follows. Earlier counts and recommendations above
remain historical; this section is the current disposition.

| Finding | Resolution and evidence |
| --- | --- |
| AR-F21 direct dependencies | Server production imports were mapped to owning artifacts. The Server POM now directly declares Persistence, Setup, Security, Gson, SnakeYAML, SLF4J API, Jackson core/databind, Servlet API and Jetty server/util. Registry and the existing MCP/Jetty servlet dependencies remain direct. There is no production Engine import, so no direct Engine dependency was added. Every coordinate and version was already present in the resolved runtime closure. |
| AR-F22 shutdown | Static tracing found a concrete failure path: `ServerApplication` logged a failed MCP close and then closed routes and shared storage even though connector shutdown was unconfirmed. Both the JVM hook and startup rollback now retain those shared resources if MCP close fails, while REST admission and workers still drain. `McpListener` continues to wait for graceful handler completion before stopping connectors. The earlier HTTP 200 response with an empty body is recorded in `C:\temp\ar6-shutdown.log`; its timing cause is not established by this correction. |
| AR-F23 inventory | The 23 projects named by the current reactor POM have 73 Surefire XML suites, 964 actual testcase executions, 964 unique `(classname, name)` identities, zero duplicate identities, zero failures, zero errors and zero skips. The earlier 80/1,012 count included seven suites and 48 executions from removed module directories. The AR.5 reference likewise reports 73 suites and 964 executions. The reviewed test-source diff relocates classes and adds a helper, without new or removed test methods; there is no supported increase in test identities. Current reports were reused for this calculation; no tests were rerun for inventory alone. |

The dependency and lifecycle correction changes Server build and shutdown inputs. Focused Server
checks, dependency convergence, runtime closure inspection, bounded shutdown repetitions and one
final clean reactor verification are the delta qualification. Existing packaged parity, ontology,
semantic and historical storage evidence above is retained only for unchanged inputs. The
original empty MCP body remains an explicit residual qualification limitation unless targeted
repetitions reproduce and explain it.

| Closure check | State | Evidence and scope |
| --- | --- | --- |
| Focused Server tests and convergence | PASS | `mvn -o -B -pl libraries/karabakom-server -am -Dtest=McpFoundationTest,RegistrationTest -Dsurefire.failIfNoSpecifiedTests=false verify` on Temurin 27 exited 0; `C:\temp\ar6-closure-focused.log`. |
| Final integrated reactor | PASS | One fresh `mvn -o -B clean verify` on Temurin 27 exited 0 for 23 projects; `C:\temp\ar6-closure-reactor.log`. Current reports contain 73 suites, 964 executions and 964 unique reported identities, with zero failures, errors or skips. Server's `runtime-convergence` execution passed. |
| Runtime dependency closure | PASS | The packaged `libraries/karabakom-server/target/lib` contains every directly declared internal and external API artifact at the expected existing version. |
| Concurrent and protected shutdown | PASS | The unchanged `tests/packaging/verify-shutdown.py` exited 0 twice on final artifacts; `C:\temp\ar6-closure-shutdown-1.log` and `C:\temp\ar6-closure-shutdown-2.log`. Both runs passed the HTTP 200 nonempty MCP response assertion, REST responses, reopen and protected native drain cases. |
| Earlier empty MCP response cause | NOT_RUN | The initial empty body was not reproduced in two bounded repetitions and no causal trace was retained. A source-level review found and corrected the separate unconfirmed MCP-close/storage-close defect, but that does not prove the cause of the earlier response symptom. |
| Unrelated packaged, ontology, semantic parity and historical storage campaigns | NOT_APPLICABLE | Their inputs and contracts were not changed by this closure; the earlier AR.6 and accepted AR.5 evidence remains as scoped above. |

**Definitive recommendation: accept AR.6 with the explicit residual MCP response timing
limitation.** The three independent-review findings are resolved on the final source and
qualified at their affected boundaries. The prior empty-body observation remains unexplained;
the two bounded passing repetitions do not erase it. No AR.7 work is included.

## Maintainer acceptance and AR-F21 final dependency correction

The maintainer accepted AR.6 at `0e43f5801050514f0d4bd1cb3dbf71d0607b7fdd` with the residual limitations above. `DiscoveryHttp.java` directly references `OntologyLookup` and `ConceptType` by fully qualified Engine names. Server now declares `karabakom-engine` directly. The artifact and version were already in Server's transitive runtime closure through Registry; the direct edge changes dependency ownership, not the resolved artifact set. Focused `mvn -o -B -pl libraries/karabakom-server -am -DskipTests verify` on Temurin 27: PASS, including Server dependency convergence. The selected `McpFoundationTest` and `RegistrationTest` run also passed: 28 tests, zero failures, errors or skips. AR.6 Full Qualification was not repeated for this POM-only correction; the accepted 23-project, 964-distinct-test, 73-suite baseline remains historical evidence.
