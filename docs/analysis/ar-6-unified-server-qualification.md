# AR.6 Unified Server qualification

## Status and baseline

**In progress; not ready for acceptance.** The maintainer accepted AR.5 at commit `60d0e0988b25a77d8f309109ca335962fb8e4bdd` with the documented historical compatibility exception. The original Step 18.3 check remains NOT_RUN. The accepted reference is nine Java libraries, 23 Maven projects, 964 tests and 73 suites. AR.5 qualification was not repeated for this work.

## Architecture and ownership

| Boundary | Before AR.6 | Current work | Required final state |
| --- | --- | --- | --- |
| Application artifact | `karabakom-mcp-server` | Renamed to `karabakom-server` in the reactor and active packaged paths | General Server owns installation bootstrap and assembly. |
| REST listener | `RegistrationHttp` in Registry | Still in Registry | Server owns listener implementation and lifecycle. |
| MCP listener | `McpListener` in MCP Server | Now packaged in Server | Server coordinates it with REST under one lifecycle. |
| Shared store | Opened and closed by `RegistrationService` and `RegistrationHttp` | Unchanged | Server opens exactly one TDB2 owner and closes it once after listener drain. |
| Use cases | Registration, Registry, Runtime and Discovery assembled by factories and compatibility casts | Unchanged | Server explicitly injects Persistence's six public interfaces and shared services; Registry retains use cases. |

The current `McpApplication` entry point still delegates to `RegistrationHttp.startDiscovery`. This is a compatibility entry point, but there is not yet a Server composition root. The current Registry assembly and storage casts must be removed from production application paths before AR.6 can be accepted. Independent library contracts and existing transport behavior remain supported during the migration.

## Transport assessment

The approved initial design retains JDK HTTP for REST and Jetty for MCP. Moving REST onto Jetty would remove one listener API and possibly simplify shutdown coordination, but would also require requalifying REST TLS configuration, certificate behavior, request admission, concurrency and size limits, error mapping, graceful drain, audience isolation and packaged clients. No measured maintenance or runtime benefit currently offsets that migration and its security qualification cost. Retain the two transport implementations; one composition root need not imply one listener. Revisit only with a concrete measured proposal and separate maintainer decision.

## Qualification record

| Check | State | Evidence or gap |
| --- | --- | --- |
| AR.5 baseline | REUSED | Accepted commit and AR.5 report; no AR.5 campaign repeated. |
| Renamed module focused reactor | PASS | `mvn -o -B -pl libraries/karabakom-server -am test` on Temurin 27: 21 selected/dependency projects succeeded, including 19 `McpFoundationTest` cases. Log: `%TEMP%\ar6-focused.log`. Initial default-JDK-21 attempt failed before the affected module and is not qualification evidence. |
| Complete AR.6 reactor | NOT_RUN | Required after composition and listener ownership changes. |
| REST/MCP parity, SDK, Discovery and Runtime | NOT_RUN | Server-critical packaged checks required. |
| Authentication, authorization, TLS, audience and limits | NOT_RUN | Negative and concurrent packaged checks required. |
| Disabled transports, partial startup, drain, restart and shared store | NOT_RUN | Lifecycle implementation and qualification required. |
| Independent packaged clients and dependency convergence | NOT_RUN | Final packaged artifacts and dependency tree required. |
| Ontology composition and English-3 parity | NOT_APPLICABLE | No semantic artifact or matching behavior change is planned. Reassess if inputs change. |
| Historical persisted-data compatibility | REUSED | AR.5 retained fixture result applies only while Persistence and formats remain unchanged; original Step 18.3 remains NOT_RUN. |
| Independent AR.6 review | NOT_RUN | Request after substantial implementation. |

## Acceptance recommendation

**Do not accept AR.6 yet.** The artifact rename is only a first migration step. The single composition root, explicit injection, listener and store ownership, failure rollback, restart behavior and required Full Qualification remain outstanding. AR.7 is outside this authorization.
