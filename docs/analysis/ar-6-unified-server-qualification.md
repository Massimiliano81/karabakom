# AR.6 Unified Server qualification

## Status and baseline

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
