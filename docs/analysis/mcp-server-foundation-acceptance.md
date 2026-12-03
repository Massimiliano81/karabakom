# Step 23.2 — MCP server foundation

## Decision and scope

**PASS on 3 December 2026.** The owner approved an embedded Jetty HTTPS listener in the REST JVM, and authorized qualification of the Reactor Core 3.9.0 GA. The adapter exposes no operational tools. Step 23.3 can use this foundation for the existing ResourceServer integration. Approval of the machine-token profile, audience, challenges and resource metadata remains open. Step 23.4 owns search parity, Step 23.5 owns exploration and historical visibility, and Step 23.6 owns full qualification. [Hosting decision](../adr/0022-embedded-mcp-https-listener.md)

## Module and runtime ownership

```mermaid
flowchart TD
    Main[McpApplication] --> Registration[RegistrationHttp.start]
    Main --> Factory[DiscoveryHttp.routes]
    Registration --> Store[RegistrationService and TDB2 store]
    Registration --> Factory
    Factory --> Registry[One live RuntimeRegistry]
    Factory --> Discovery[DiscoveryService]
    Registration --> REST[JDK HTTPS]
    Registration --> Companion[MCP companion with validated SSLContext]
    Companion --> Jetty[Jetty EE11 HTTPS]
    Jetty --> Gate[Unconditional HTTP 403 filter]
```

The reactor adds `org.karabakom:karabakom-mcp-server` above discovery. Discovery still depends on runtime, registry and registration through its existing chain. Setup parses the optional versioned YAML section using its existing bounded node reader. Registration gains a TLS companion callback and retains sole lifecycle ownership. No MCP, Jetty or servlet type crosses that callback. The MCP module neither opens a store nor constructs a registry. Jena, Nimbus, Gson and the journal remain under their existing owners.

The combined main supplies the existing discovery factory. Registration opens the service, validates TLS, attaches the routes and initializes the optional companion before binding and starting REST. On failure it releases the companion, server, workers, routes and installation. Deferring the REST bind fixed an observed port leak following a companion bind failure. Shutdown stops the optional MCP connector first, then Jetty and its servlet, REST workers, routes and the store. A focused test keeps a partial handshake open during shutdown. A separate packaged check reopens the REST port and store in the very JVM where startup failed.

## Transport, configuration and security

The combined main requires HTTPS. Omitting `karabakom.mcp` leaves Jetty unstarted. Operators can enable the deny-only connector, using a distinct port and the existing verified PKCS12 identity. The exact servlet mapping defaults to `/mcp`. The connector restricts TLS versions, worker count, idle time and shutdown time. The SDK bounds the request body. See the [runtime settings and launch command](../semantic-discovery.md#combined-https-runtime).

A filter on every path and dispatcher type returns HTTP 403 before the servlet parses requests. No setting can remove it. The SDK server is built with one protocol revision and zero features. It has no reference to DiscoveryService, ConceptExplorer, provider metadata, contracts, bindings, historical graphs or the verifier. For Step 23.3 the filter is the pre-dispatch integration point for the existing Nimbus-backed ResourceServer. Bind its authenticated result to a request-local context via the servlet extractor, and enforce existing resource-specific grants before invoking a shared service. Authentication, token metadata, bearer challenges and authorization policy remain unimplemented here.

## Dependencies and selection

The selected Jetty patch is **12.1.15**, listed by Eclipse as the stable 12.1 download. Its EE11 servlet environment supplies Servlet 6.1, the API required by the SDK. Jetty lists Java 17 as the minimum for this series. The published October advisories include fixes through 12.1.13. The exact selected jars were included in the advisory query below. [Jetty releases and compatibility](https://jetty.org/download.html) · [Jetty security reports](https://jetty.org/security.html)

The adapter imports `io.modelcontextprotocol.sdk:mcp-bom:2.2.0` and uses `mcp-core` plus `mcp-json-jackson3`. The `io.modelcontextprotocol.modern` server and servlet implement the stateless July 2026 wire generation. No legacy transport is registered. Reactor is used internally. No application-level asynchronous tool interface was added. [Official SDK release](https://github.com/modelcontextprotocol/java-sdk/releases/tag/v2.2.0) · [SDK BOM](https://repo.maven.apache.org/maven2/io/modelcontextprotocol/sdk/mcp-bom/2.2.0/mcp-bom-2.2.0.pom)

A separate unmodified Maven probe resolved the path `mcp-core:2.2.0 → io.projectreactor:reactor-core:3.9.0-RC1`. The JSON provider also depends on this core. The published core POM declares compile scope, so a stable SDK version alone would ship the RC. The owner approved the outer-module override to Reactor 3.9.0 GA. Compatibility evidence is local execution on Temurin 27. Upstream SDK certification of this override was not established. The final external graph contains no milestone, RC or snapshot. [Published core POM](https://repo.maven.apache.org/maven2/io/modelcontextprotocol/sdk/mcp-core/2.2.0/mcp-core-2.2.0.pom) · [Reactor GA release](https://github.com/reactor/reactor-core/releases/tag/v3.9.0)

The Jackson 3 provider selects databind 3.1.8 while its schema validator 3.0.8 selects YAML 3.2.1. Aligning the family at 3.2.1 yielded five OSV matches for databind (GHSA-cxp5-3px4-pw24, GHSA-gx83-3vf8-gh7j, GHSA-q4xh-88c3-wmh7, GHSA-wjgm-6hv5-3cvf and GHSA-wv8q-qhhj-9h54) and two for core (GHSA-7hhh-6rmp-j9qf and GHSA-p6pp-m3f8-5c89). The adapter imports Jackson BOM 3.2.4, a stable patch on the validator's minor line. Jackson annotations retain the 2.x coordinates used by Jackson 3. Only one databind and one MCP JSON provider ship. [Validator POM](https://repo.maven.apache.org/maven2/com/networknt/json-schema-validator/3.0.8/json-schema-validator-3.0.8.pom) · [Jackson 3.2.4 BOM](https://repo.maven.apache.org/maven2/tools/jackson/jackson-bom/3.2.4/jackson-bom-3.2.4.pom)

The adapter manages JSpecify at Reactor GA's requested 1.0.1 and SLF4J at the project's 2.0.20. Commons Codec, IO and Lang use the same versions already resolved by discovery. These scoped entries reconcile the verbose graph's alternate paths without changing existing modules. One SLF4J Simple runtime provider enables the existing audit logger in the assembled process. The module runs Maven Enforcer dependencyConvergence at verify. It uses no convergence or advisory suppression.

## Effective packaged inventory

The outer jar has 65 runtime dependencies, including ten Karabakom jars. Twenty external artifacts are added to the existing discovery runtime. Maven copies jars without shading, retaining each jar's service descriptors and license notices. The SDK and SLF4J publish MIT licenses, Reactive Streams publishes MIT-0, and Reactor and the Jackson/schema libraries publish Apache-2.0. Jetty offers Apache-2.0 or EPL-2.0. The distributed Jakarta Servlet API jar retains its EPL-2.0/GPL2-with-Classpath-Exception terms. Application Apache-2.0 licensing does not replace third-party terms.

| External runtime coordinate | New to discovery classpath |
|---|---|
| `com.apicatalog:titanium-jcs:1.1.1` | Existing |
| `com.apicatalog:titanium-json-ld:1.7.0` | Existing |
| `com.apicatalog:titanium-rdf-api:1.0.0` | Existing |
| `com.apicatalog:titanium-rdf-n-quads:1.0.2` | Existing |
| `com.ethlo.time:itu:1.14.0` | Yes |
| `com.fasterxml.jackson.core:jackson-annotations:2.22` | Yes |
| `com.github.andrewoma.dexx:collection:0.7` | Existing |
| `com.github.ben-manes.caffeine:caffeine:3.3.1` | Existing |
| `com.google.code.gson:gson:2.15.0` | Existing |
| `com.google.errorprone:error_prone_annotations:2.50.0` | Existing |
| `com.google.protobuf:protobuf-java:4.36.2` | Existing |
| `com.networknt:json-schema-validator:3.0.8` | Yes |
| `com.nimbusds:nimbus-jose-jwt:10.9.1` | Existing |
| `commons-codec:commons-codec:1.23.0` | Existing |
| `commons-io:commons-io:2.22.0` | Existing |
| `io.modelcontextprotocol.sdk:mcp-core:2.2.0` | Yes |
| `io.modelcontextprotocol.sdk:mcp-json-jackson3:2.2.0` | Yes |
| `io.projectreactor:reactor-core:3.9.0` | Yes |
| `jakarta.servlet:jakarta.servlet-api:6.1.0` | Yes |
| `org.apache.commons:commons-collections4:4.6.0` | Existing |
| `org.apache.commons:commons-compress:1.28.0` | Existing |
| `org.apache.commons:commons-csv:1.14.1` | Existing |
| `org.apache.commons:commons-lang3:3.22.0` | Existing |
| `org.apache.jena:jena-arq:6.3.0` | Existing |
| `org.apache.jena:jena-base:6.3.0` | Existing |
| `org.apache.jena:jena-core:6.3.0` | Existing |
| `org.apache.jena:jena-dboe-base:6.3.0` | Existing |
| `org.apache.jena:jena-dboe-index:6.3.0` | Existing |
| `org.apache.jena:jena-dboe-storage:6.3.0` | Existing |
| `org.apache.jena:jena-dboe-trans-data:6.3.0` | Existing |
| `org.apache.jena:jena-dboe-transaction:6.3.0` | Existing |
| `org.apache.jena:jena-iri3986:6.3.0` | Existing |
| `org.apache.jena:jena-langtag:6.3.0` | Existing |
| `org.apache.jena:jena-shacl:6.3.0` | Existing |
| `org.apache.jena:jena-tdb2:6.3.0` | Existing |
| `org.apache.thrift:libthrift:0.25.0` | Existing |
| `org.eclipse.jetty:jetty-http:12.1.15` | Yes |
| `org.eclipse.jetty:jetty-io:12.1.15` | Yes |
| `org.eclipse.jetty:jetty-security:12.1.15` | Yes |
| `org.eclipse.jetty:jetty-server:12.1.15` | Yes |
| `org.eclipse.jetty:jetty-session:12.1.15` | Yes |
| `org.eclipse.jetty:jetty-util:12.1.15` | Yes |
| `org.eclipse.jetty.ee11:jetty-ee11-servlet:12.1.15` | Yes |
| `org.glassfish:jakarta.json:2.0.1` | Existing |
| `org.jspecify:jspecify:1.0.1` | Existing |
| `org.reactivestreams:reactive-streams:1.0.4` | Yes |
| `org.roaringbitmap:RoaringBitmap:1.6.29` | Existing |
| `org.slf4j:jcl-over-slf4j:2.0.20` | Existing |
| `org.slf4j:slf4j-api:2.0.20` | Existing |
| `org.slf4j:slf4j-simple:2.0.20` | Yes |
| `org.snakeyaml:snakeyaml-engine:3.0.1` | Yes |
| `org.yaml:snakeyaml:2.7` | Existing |
| `tools.jackson.core:jackson-core:3.2.4` | Yes |
| `tools.jackson.core:jackson-databind:3.2.4` | Yes |
| `tools.jackson.dataformat:jackson-dataformat-yaml:3.2.4` | Yes |

The ten local artifacts are discovery, duration, engine, ontology, persistence, registration, registry, runtime, security and setup, all version 0.1.0-SNAPSHOT. OSV's Maven batch lookup covered the 55 selected external package versions and returned 55 results with no matched advisories. This measures database coverage as of 3 December 2026. JVM, build plugins, operating system, shaded internals and deployment-specific risks are outside that lookup. No mandatory runtime advisory remains open from this assessment. [OSV query interface](https://google.github.io/osv.dev/api/)

## Standard qualification

| Check | State | Evidence |
|---|---|---|
| Clean reactor | PASS | Temurin 27.0.1.0.2+1, Maven 3.9.11. The final clean verify and verbose runtime dependency tree completed in 4 min 16 s. Surefire recorded 662 distinct class/name pairs, zero failures, errors or skips. All 659 pairs from the retained Step 22.8 manifest are present. |
| Adapter tests | PASS | Three new cases cover configuration parsing and bounds, production admission and cleanup, and the isolated modern servlet. The fixture establishes TLS with its own trust anchor. Plain HTTP fails. Two start/stop cycles reuse the port after a stalled connection. |
| SDK protocol | PASS | The isolated servlet served two independent server/discover POSTs without initialization or session ID. Tests checked the July revision in the response, JSON media type, header mismatch, unsupported version, invalid JSON, DELETE rejection, unsupported request media type, configured Origin and Host rejection, and context extractor data at the SDK request manager. |
| Convergence and packaging | PASS | The adapter's Enforcer rule passed. The 65 filenames in the clean runtime lib directory match the resolved graph. Service descriptors identify exactly one SDK mapper supplier, schema validator supplier and SLF4J binding. The adapter jar contains only McpApplication and McpListener classes. Executed startup and servlet paths linked successfully. |
| Packaged application | PASS | The focused Python harness ran the real combined main from jars. With the section absent, port 8444 stayed closed. Both configurations returned REST 401 for anonymous discovery and 200 for an authenticated registration-context read. The enabled Jetty listener returned 403 with or without the valid REST credential. Both ports closed after normal JVM shutdown. Missing identity, incorrect password and occupied MCP port all prevented startup. After the occupied-port failure, the same process rebound REST and reopened TDB2. |
| Independent review | PASS | Static review traced the unconditional filter, single owners and shutdown sequence. It identified the stop-timeout cleanup path and missing protocol assertions. The revised tests cover a stalled socket, Host, Origin, media type and request context. The packaged readiness wait is bounded. |
| Historical and semantic qualification | NOT_APPLICABLE | Standard qualification exercised the current reactor and packaged foundation. All 349 ontology files outside build outputs match the retained Step 22.8.2 checkout byte for byte. The original, closure and closure-2 report hashes match the Step 23.1 record. Full historical recovery and composition matrices remain Step 23.6 work. |

To reproduce, select Temurin 27, run `mvn -B -ntp clean verify dependency:tree -Dscope=runtime -Dverbose` in the repository root, then run `python -B tests/packaging/verify-mcp.py` with the same JAVA_HOME. The packaging test creates an isolated native installation and disposable credentials. SDK tests and packaged tests exercise distinct entry points. Their results qualify this foundation and the authorized Reactor override. Full MCP conformance and protected-client interoperability require later evidence.

## Change and preservation record

The runtime changes are limited to the root reactor, the outer MCP module, setup's Intent, Installation and McpPolicy, and the RegistrationHttp bootstrap. The two packaging fixture files live under tests/packaging. Documentation changes comprise this record, ADR 0022, the Step 23.1 design and the existing discovery operating instructions. The IDE added the two module encoding entries in .idea/encodings.xml during Maven import. Source and artifact review found no test tools, development credentials, unused dependencies on legacy transports or changes to semantic algorithms.

The working tree was clean at entry. The sole raw index SHA-256 was `a665fdeb316a9861940c16ea8492e3dd0877702a2a394c629c3628ab2bcdd1ab` before and after the guarded inspections. Git used disabled optional locking, automatic index refresh, filesystem monitoring and untracked caching, with long-path support enabled. No staging, branch, commit or external repository operation was performed. The hosting decision and qualification apply only through Step 23.2.
