# Step 24.4 OpenAPI integration acceptance

**PASS for the declared Step 24.4 profiles at STANDARD qualification.**

## Decision and scope

The implementation adds the first compiled production adapter to the existing integration module. The profile and limits (superseded design removed in AR.0.1) and [D27–D34](../adr/0027-governed-ecosystem-integration.md) define its contract. The 24.3 baseline is 729 passing Java test identities across 26 successful Maven projects, including 690 pre-acquisition identities and 39 acquisition cases. Historical qualification remains attributable to its original inputs. See the [Secure Acquisition record](archive/historical-analysis-2026-12-12.zip "member: secure-acquisition-acceptance.md").

## Parser assessment

Anonymous Maven Central release metadata on 4 December 2026 identified `io.openapiprocessor:openapi-parser:2026.3` and `io.swagger.parser.v3:swagger-parser:2.1.49` as releases. Both projects publish Apache-2.0 parser code. Trials resolved each candidate into a separate temporary Maven classpath and exercised it on Temurin 27.0.1.0.2. The release POMs, source archives, Maven classpaths, trial sources and advisory results were inspected outside the project. [Processor metadata](https://repo.maven.apache.org/maven2/io/openapiprocessor/openapi-parser/maven-metadata.xml) · [Swagger metadata](https://repo.maven.apache.org/maven2/io/swagger/parser/v3/swagger-parser/maven-metadata.xml)

| Dimension | OpenAPI Processor Parser 2026.3, selected | Swagger Parser 2.1.49 |
|---|---|---|
| Version and representation | Three versioned models. Accepted synthetic object documents declaring 3.0.4, 3.1.1 and 3.2.0, including a recursive component with zero reader calls. Also classified 3.20.0 as 3.2. Exact admission in the adapter corrects this. | The v3 reader returned a model with no messages for minimal 3.0.4 and 3.1.1 in JSON and YAML. For 3.2.0 it returned no model and zero messages in both syntaxes. |
| JSON/YAML and schema fidelity | Accepts a pre-parsed data model. This permits bounded token readers, duplicate detection and retention of original schema keywords before vendor model navigation. The adapter retains the exact dialect and records unsupported constraints. | Standard text entry points and Swagger models require a separate Jackson 2 family. No successful 3.2 model from which to qualify current 3.2 schema features. |
| Reference and I/O control | Source inspection found a URI reader and a separate string loader that uses a classpath resource. Both loader overloads are overridden to deny access. The production resolver handles original pointers from supplied trees. Includes separate traversal and admission budgets. | Configurable resolution and URL resolver dependencies. The release comparison used text input with resolution disabled. Alternate reader and extension paths were not qualified. |
| Dependency cost | Five artifacts including the parser. Its direct dependencies are json-schema-validator and io-interfaces 2026.3, slf4j-api 2.0.20 and checker-qual 4.4.0. No extra JSON stack. A Java 27 trial using Jackson JsonMapper 3.2.4 and the parser in the same process produced V32. Production uses existing Gson 2.15.0 and SnakeYAML 2.7. | 49 resolved artifacts including the parser. Runtime roots include swagger-parser-v3 and swagger-parser-v2-converter 2.1.49, SnakeYAML and Commons IO. Includes legacy conversion, Jackson 2, HTTP client and scripting machinery outside the requested profile. |
| License and security | Published parser, validator, interfaces and SnakeYAML use Apache-2.0. Checker Qual and SLF4J API use MIT. OSV returned no matches for the five candidate coordinates and no matches for all 39 external artifacts of the resolved integration runtime tree. These observations concern the queried Maven versions and date. | OSV identified GHSA-j288-q9x7-2f5v for commons-lang3 3.17.0 and GHSA-xxph-c9ww-hj94 for guava 32.1.3-android in the isolated candidate tree. No runtime exposure assessment was needed for this rejected dependency. |
| Maintenance and result | Current release includes 3.2 models and a configurable reader boundary. The adapter owns resource admission, fidelity diagnostics, privacy and bundle membership. | Active release line. The missing 3.2 model and additional processing stack rule it out for this increment. |

Trials concern a bounded integration profile and do not certify every operation in either library. Normative references are the [3.0.4 specification](https://spec.openapis.org/oas/v3.0.4.html), [3.1.1 specification](https://spec.openapis.org/oas/v3.1.1.html) and [3.2.0 specification](https://spec.openapis.org/oas/v3.2.0.html).

## Implementation and evidence

| Area | Observation |
|---|---|
| Normalization and identity | The adapter preserves method/path identity separately from operationId and API titles. Sorted contract objects retain ordered alternatives, media types, parameters, headers, request bodies and separate status responses. The private revision owns source identity. |
| Schemas | Structural tests compare the serialized schema with the expected input tree, including nested objects, arrays, required keys, constraints, composition and negation. Tests distinguish legacy nullable from modern null types. An unknown constraint or a privacy-driven omission marks the operation incomplete. Profiles and exclusions are enumerated in the design. |
| References and limits | Internal and bundle reference tests include an escaped pointer and a recursive definition. Reference count, operation count, schema count, nesting, size, diagnostic count, cancellation and timeout fixtures exercise rejection and cleanup. The caller-deadline fixture keeps four interrupted workers occupied, checks rejection of additional work and releases all four before checking recovery. |
| Access and privacy | Synthetic fixtures cover prohibited URI schemes, filesystem paths, network shares, YAML constructs and diagnostics. A loopback listener checks for connections. Flight Recorder observes access to a synthetic forbidden file and a separate positive-control file. Excluded examples and screened constants are checked in normalized results. No service credentials are involved in the new fixtures. |
| Private workspace | Tests exercise a supplied document with an authenticated acquisition receipt, raw-string admission denial, cross-owner denial, immutable replay, failed normalization, preservation of the prior head and read after close/reopen. The published snapshot retains its identity and discovery returns no imported operation. |
| Workload | An in-process warm native empty snapshot serves a semantic search under the 2,000 ms deadline while a worker repeatedly normalizes a synthetic document. This observation complements the earlier stalled-DNS case. Large catalogs, sustained saturation, packaged cold starts and tail-latency distributions are outside both observations. |
| Cross-domain and future mapping | Synthetic account, claim, equipment and domain-independent item contracts exercise all three patch profiles. Mapping inputs retain names, technical selectors, grouped contracts, provenance and eligible explicit annotations. No semantic term assignment or publication occurs. |
| Persistence and packaging | Optional private fields extend citation-only records. Existing constructors and journal paths remain available. No graph inventory, store version, ontology, installer, reasoning or lease format changes. The integration JAR is an outer reactor artifact. No shipping MCP module or Semantic Core module declares a dependency on it. |
| Independent review | Review found issues with write-only authorization, deterministic receipt order, bundle provenance, decoder bounds, alternate classpath loading, field types, security requirements, multiline summaries, reference privacy and deadline enforcement. Corrections received focused verification. |
| Historical evidence | Retain the Step 23 MCP product PASS and general-purpose conformance FAIL, exit 1. Historical installation, backup and recovery matrices retain their original scope. The existing credential incident remains OPEN under the maintainer's scoped exception. Rotation or revocation is unverified. |

## Final qualification and repository protection

| Check | Evidence state and result |
|---|---|
| Final reactor | PASS. Isolated Java 27 Maven clean verify completed in 4 min 56 s. All 26 projects succeeded. Surefire recorded 773 distinct test identities with zero failures, errors or skips. The 729 historical identities were compared by class and test name against the retained 690-entry manifest and 39 Step 24.3 additions. All were present. The 44 additions comprise 43 adapter cases and one workspace/mixed-load case. Existing test methods were retained. |
| Packaged outer library | PASS. The integration JAR contains the compiled adapter and excludes trial classes and Swagger implementation classes. SHA-256 `827da2bb296b2a30f12a7d2ba4f86ef24820d41de6a5cdcad7cf3ee63f5d4de8`. The reactor and scoped runtime dependency tree support the acyclic module boundary. |
| Semantic regression | PASS. The fresh reactor includes the semantic engine, persistence, setup, registration, runtime, discovery and MCP suites. The new workspace case qualifies private draft persistence and empty published discovery under concurrent normalization. |
| Historical installations and recovery | REUSED for the original installation and recovery claims. This run exercised close/reopen of the new draft, plus existing reactor recovery tests. Full historical packaged recovery, large-catalog mixed loads and a rerun of the official MCP conformance suite were NOT_RUN. Step 24.13 owns full ecosystem qualification. |
| Focused corrections | The first focus run found an unresolved bundle target could reject the whole document. Separate model navigation and contract resolution corrected that behavior. An intermediate build identified a Java local-name collision. The first file-observation test counted individual reads of its positive control; the final fixture uses distinct control and forbidden paths and observes reads by identity. The shared-reference regression separately verifies cleanup after an operation-local failure. |
| Hygiene and preservation | PASS at entry. Filesystem-only inspection identified a conventional private Git directory, one live index, no linked worktree directory and no index/worktree override. All 4,597 working and metadata file hashes matched the isolated copy. The live and isolated raw index SHA-256 was `30c811bdbb7dced5b9d8149484c96065647fc1145b742b3feea5f0519dd87019`. The three retained historical indexes matched `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`. The predelivery comparison observed one concurrent IDE-file change outside the delivery set. The acceptance interval used zero Git commands. |

All compilation, dependency trials, generated files and test evidence were isolated outside the live checkout. Evidence is under `%TEMP%/kb244-1v15vvfy`, including `entry.json`, `indexes.json`, `acceptance.log`, `qualification.json`, `runtime-osv.json`, the full dependency trees, candidate classpaths, independent trial sources and `closing.json`. Historical acceptance files and all 349 ontology source files are protected by the entry manifest.

## Next-increment decisions

Step 24.5.1 requires a separately authorized decision on manifest structure, selector syntax and stability, revision pinning and invalidation, explicit annotation conventions and reuse of the existing governed mapping review. The adapter's URN annotation is a technical candidate convention. Its presence confers no semantic approval. No metamodel extension was required for the private technical record. Any future extension needs a demonstrated semantic gap and separate approval. The approved 24.5.1–24.5.5 sequence remains pending.


## Rejected candidate runtime inventory

- com.fasterxml.jackson.core contains jackson-annotations 2.23, jackson-databind 2.23.0, jackson-core 2.23.0.
- com.fasterxml.jackson.dataformat contains jackson-dataformat-yaml 2.23.0.
- com.fasterxml.jackson.datatype contains jackson-datatype-jsr310 2.22.1.
- com.github.java-json-tools contains json-schema-validator 2.2.14, jackson-coreutils-equivalence 1.0, json-schema-core 1.2.14, uri-template 0.10, json-patch 1.13, msg-simple 1.2, btf 1.3, jackson-coreutils 2.0.
- com.google.code.findbugs contains jsr305 3.0.2.
- com.google.errorprone contains error_prone_annotations 2.21.1.
- com.google.guava contains guava 32.1.3-android, failureaccess 1.0.1, listenablefuture 9999.0-empty-to-avoid-conflict-with-guava.
- com.google.j2objc contains j2objc-annotations 2.8.
- com.googlecode.libphonenumber contains libphonenumber 8.11.1.
- commons-codec contains commons-codec 1.11.
- commons-io contains commons-io 2.22.0.
- commons-logging contains commons-logging 1.2.
- io.swagger contains swagger-core 1.6.16, swagger-models 1.6.16, swagger-annotations 1.6.16, swagger-parser 1.0.76, swagger-parser-safe-url-resolver 1.0.76, swagger-compat-spec-parser 1.0.76.
- io.swagger.core.v3 contains swagger-models 2.2.55, swagger-core 2.2.55, swagger-annotations 2.2.55.
- io.swagger.parser.v3 contains swagger-parser 2.1.49, swagger-parser-v2-converter 2.1.49, swagger-parser-core 2.1.49, swagger-parser-v3 2.1.49, swagger-parser-safe-url-resolver 2.1.49.
- jakarta.activation contains jakarta.activation-api 1.2.2.
- jakarta.validation contains jakarta.validation-api 2.0.2.
- jakarta.xml.bind contains jakarta.xml.bind-api 2.3.3.
- joda-time contains joda-time 2.10.5.
- net.sf.jopt-simple contains jopt-simple 5.0.4.
- org.apache.commons contains commons-lang3 3.17.0.
- org.apache.httpcomponents contains httpclient 4.5.14, httpcore 4.4.16.
- org.checkerframework contains checker-qual 3.37.0.
- org.mozilla contains rhino 1.7.15.1.
- org.slf4j contains slf4j-api 2.0.9.
- org.yaml contains snakeyaml 2.7.
