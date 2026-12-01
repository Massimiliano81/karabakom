# Step 20 implementation and verification

## Repository and API

| Item | Implementation and evidence |
| --- | --- |
| 1. Initial repository | Clean index, working tree and untracked inventory on `main` at `60ba935a4b574e6b3d6db60c8088573bda1a6a03`. The commit identifies Step 19. Before cleaning the reactor, the existing Surefire reports supplied 597 baseline test identities. |
| 2. Component reuse | Inspected the reactor, RegistrationHttp routes, RegistrationService projections and fingerprint, SubmissionPolicy grammar, provider configuration, exact assignments, RegistryJournal states, registry permissions, publication rules, domain fixtures and packaging/restore harness. The wire specification, native term names and fixture descriptions can cross the provider boundary. The verifier, ontology loader, admission parser, writer transactions and operator workflow stay on the server. [Step 19 registry](../semantic-registry.md) |
| 3. SDK architecture | One library in `org.karabakom.provider`. A shared internal transport handles HTTPS and bounded JSON. Each configured endpoint owns a connection pool opened on first use. The application owns the credential source and durable retry state. |
| 4. Maven structure | Root, ontology aggregator, ten ontology artifacts and seven software libraries. The existing engine, setup, persistence, security, registration and registry modules retain their original dependency edges. |
| 5. Public API | ProviderConfiguration, AccessTokenProvider, ClientCredentials, SemanticDescriptionBuilder, PreparedRegistration, ProviderClient, RegistrationContext, RegistrationReceipt with nested Status, and ProviderException. The synchronous client exposes context, submit/replay, status, explicit bootstrap and close. [Provider guide](../provider-sdk.md) |
| 6. SDK runtime | Temurin 27 standard HTTP, TLS and cryptography, Gson 2.15.0 and its Maven transitive annotation library error_prone_annotations 2.50.0. JUnit is test scope. |
| 7. Server boundary | The offline runtime dependency tree contains no server-to-SDK or SDK-to-server edge. Server Jena remains 6.3.0 with upstream Thrift 0.25.0. Standalone provider JVMs launched with just the SDK and Gson JARs. A separate Maven project resolved the sole documented SDK dependency from a disposable local repository, compiled the example and generated a 24-quad offering. Its runtime classpath contained exactly the SDK, Gson and error_prone_annotations. |

## Configuration, credentials and semantics

| Item | Implementation and evidence |
| --- | --- |
| 8. Provider configuration | Programmatic trusted HTTPS origin, exact composition and bounded connection, request and operation durations and attempt count. Provider startup needs neither installation YAML nor a lock file parser. JVM TLS configuration supplies trust anchors. |
| 9. Client Credentials | Form-encoded grant and scopes with client_secret_basic at an explicitly trusted HTTPS endpoint. Actual TLS token exchanges ran against controlled synthetic endpoints. The production SDK contains no issuer. |
| 10. External credentials | AccessTokenProvider supports enterprise credential infrastructure and receives the remaining time budget and any rejected credential. Standalone negative and concurrent replay checks used this path. |
| 11. Credential handling | Secrets come from an external supplier. The built-in source clears the supplied character array. Requests, cache and bearer headers live in process memory. Error messages use bounded SDK diagnostics. The example prints only the receipt ID and workflow state. Application-owned secret sources, logging, heap diagnostics and process environment protection remain operational responsibilities. |
| 12. Caching and renewal | One cached token per ClientCredentials instance. A timed interruptible lock serializes acquisitions. The cache uses a monotonic renewal deadline, an early renewal margin and a one-hour ceiling. Missing expiry disables reuse. SDK tests exercised expiry, concurrent acquisition, replacement and persistent authentication rejection. |
| 13. HTTPS transport | Certificate and hostname verification, fixed same-origin registration paths, no redirects, 64 KiB response limit and strict JSON parsing. The client verifies receipt locations against the expected registration path. Tests covered certificate trust, hostname mismatch, connection and request deadlines, malformed/oversized responses and redirects. |
| 14. Authoring | A single-threaded native instance builder supports explicit types, relations, typed literals and labels. Compared all 196 packaged authoring names and kinds against the native declarations, covering 51 classes, 95 object properties and 50 datatype properties. Every historical resource IRI and external citation is supplied explicitly. |
| 15. N-Quads | The writer emits one quad per line in the assertions or governance graph. It validates IRI spellings, roles, literal forms, language labels, escaping and revision links. Preparation checks UTF-8, document/line/quad limits and the registration line grammar. Advanced callers can supply frozen N-Quads bytes. Jena and the installed admission rules make the authoritative semantic decision. |
| 16. Resources and revisions | Stable assets, capabilities, contracts and bindings have caller-assigned IRIs. Immutable revisions link back to stable identities and preserve exact historical pins. The builder detects contradictory local revision identifiers. Server history and ownership checks govern immutable definitions. |
| 17. REST, MCP, A2A | The banking rehearsal uses three explicit protocol values on interface operations with exact contract and binding revisions. All use one description format and the same HTTPS intake. No invocation occurs. |

## Registration and governance

| Item | Implementation and evidence |
| --- | --- |
| 18. Context | Authenticated GET returns contract version, composition, entry points, release coordinates, media type, limits and description. Context inspection is an explicit permission. |
| 19. Compatibility | Context reads check version 1, exact composition and N-Quads. Submissions also require equality with the configured composition. A provider with an administrator-supplied digest can submit directly. No substitution or ontology download occurs. |
| 20. Prepared registration | Defensive byte copies, fixed version/media type, exact composition, caller key, SHA-256 digest and server-compatible request fingerprint. Preparation is independent of authentication. |
| 21. Registration client | The client calls the three existing v1 endpoints and attaches a fresh or cached bearer credential. A typed IOException exposes HTTP status and a safe diagnostic. [Wire contract](../registration-v1.yaml) |
| 22. Receipts and status | Submission validates the intake digest and ADMITTED state. Status reads expose ADMITTED, VALIDATED, APPROVED, PUBLISHED, REJECTED and STALE. The example explicitly reads status after receipt. Late manual decisions require a subsequent read. |
| 23. Retry policy | Bounded attempts, exponential backoff and an overall operation deadline. Handles transport ambiguity, 429/502/503/504 and the specific stale-snapshot admission conflict. Respects applicable Retry-After and permits one rejected-token replacement. Permanent authorization, semantic, idempotency and capacity failures surface to the caller. |
| 24. Idempotency | Every attempt uses the same key, version, composition and exact bytes. A controlled TLS intermediary discarded the first successful response after the real server had committed. The SDK recovered the same UUID. Concurrent matching requests also converged. The real server rejected changed content under the same key. |
| 25. Restart | A second independent provider JVM acquired new credentials and replayed the saved application-owned N-Quads and original key to the same live listener. It received the original UUID. The guide specifies how to persist and compare the version, composition, digest and fingerprint before replay. |
| 26. Bootstrap | Application code explicitly calls bootstrap and chooses whether to inspect context. A fresh standalone JVM measured zero additional platform threads across provider configuration, client and credential-source construction, builder initialization, an idle interval and close. The synthetic secret supplier was never invoked. The client and built-in credential source close their own transports. |
| 27. Preventive authorization | Administrator provisions a trusted machine identity, signed scopes, enabled local mapping, permissions, namespaces and exact assignments. Real SDK attempts exercised unknown clients, insufficient signed/local grants, foreign subjects, foreign receipt access and replay after disablement. |
| 28. Publication | The SDK has no management endpoints. A separately authorized operator validates, approves and publishes. Provider self-approval was denied. The opt-in automatic rule retains the four-statement limit and exact configured resource set. |

## Integration results

| Item | Executed scenario |
| --- | --- |
| 29. Native | Packaged SDK authored a four-statement application and native capability offerings. All provider classpaths excluded ontology artifacts. |
| 30. Banking | Synthetic principal output, loan identifier input, local currency designation and time bases. The selected banking alignments supply versioned FIBO, OMG and independent BIAN-derived references. The rehearsal compares published graphs with admitted packets and checks the exact protocol set and revision pins. |
| 31. Insurance | Policy, coverage, claim status and undertaking descriptions used the accepted selected FIBO and insurance register references and local designations. Separate HTTPS intake, governed publication and restored-state reads. |
| 32. Manufacturing | Machine identity, temperature, hourly observations, batch and supply-chain descriptions used the existing IOF, SAREF and SOSA/SSN fixtures. Publication checks preserve observation grain and temporal semantics. |
| 33. Combined | Distinct insurance and manufacturing machine clients, grants, exact ownership and receipts shared one installation. Both external provider processes used the same SDK and token profile. |
| 34. Fourth provider | Three SDK consumers registered and a distinct authorized operator published them before the fourth consumer started. The unmodified provider-slots.rq returned three distinct assets from the prior snapshot and four from the current snapshot. |
| 35. Approval | A four-statement initial application reached APPROVED through the configured rule. Rich offerings remained ADMITTED until validation and manual approval. The SDK observed publication, stale approval and rejection through the public status route. |
| 36. Negative regressions | TLS rejection, timeouts, strict JSON, response bounds, credential redaction, invalid grants, closed clients, interruption, wrong graph, malformed RDF, datatype errors, oversized payload, identity conflicts, context mismatch, retry exhaustion and deadline behavior. Against the actual resource server, unauthorized replay was denied, foreign receipts were masked, and a new envelope at capacity received 507 while the matching authorized retry succeeded. Existing server regressions cover unselected citations, immutable conflicts, forbidden predicates and request admission. |
| 37. Independent packaging | The controller, production listener and provider consumer run in separate JVMs. The controller supplies a local TLS token endpoint. The provider has no Jena, TDB2, Nimbus, registration, registry or sector JARs. A second consumer uses the SDK's external-token interface for scoped access checks. |
| 38. Reproduction | Set JAVA_HOME to Temurin 27, run `mvn -o -B clean verify`, then `python tests/packaging/verify.py`. Use `--sdk-native-only` for the short native rehearsal. [Example source](../../examples/provider-sdk/RegisterProvider.java) · [Maven coordinates and standalone commands](../provider-sdk.md) |
| 39. Native inventory | The packaged native inventory checks 819 native triples, seven modules, 51 classes, 95 object properties, 50 datatype properties and 44 controlled individuals. All thirteen composition hashes matched the Step 19 report. |
| 40. Ontology integrity | Compared all 336 working ontology paths byte-for-byte with the retained qualification checkout. Zero differences. The full harness also checks the resource entries in all ten ontology JARs. |
| 41. Dependencies | On 2026-12-01, OSV Maven batch queries returned two results for the two SDK coordinates and 35 for the external registry runtime coordinates, all without reported matches. This lookup covers those package versions and the database at query time. It cannot establish complete security or qualify JDK, host, deployment configuration or application-supplied code. [OSV API](https://google.github.io/osv.dev/api/) |
| 42. Hygiene | Reviewed the tracked diff, new sources, Maven edges, packaging entry points, fixture use, generated term inventory, Javadocs and active guides. Temporary certificates, secrets, databases and Maven build output are outside the delivery inventory. |
| 43. Removed code | Consolidated test token issuance, bounded HTTP/JSON transport and provider process receipt checks. Existing server APIs, dynamically loaded resources, accepted fixtures and licenses all have continuing uses. No historical resource deletion was justified. |
| 44. Removed documentation | Updated the active roadmap, project structure and test controller description. Historical acceptance records retain their original dates and scope. No whole-document deletion was justified. |
| 45. Updated documentation | README architecture and structure, provider onboarding guide, Maven dependency, executable examples, provider security, registration API, deployment and multi-domain pack guidance. Public SDK source includes API Javadoc. |
| 46. User work | No commit, branch, tag, release, remote publication or index mutation. The IDE added two SDK UTF-8 source-root entries during implementation. They were preserved. |

## 47. Complete Maven regression

Apache Maven 3.9.11 ran with Eclipse Adoptium Temurin 27.0.1.0.2 on Windows 11. The offline reactor passed in the workspace. A second `mvn -o -B clean verify` on a disposable copy of the exact delivery sources also passed, independently of the workspace target directories. Comparison of Surefire class and test names against the pre-clean inventory retained all 597 baseline identities.

| Module | Passed | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Engine | 511 | 0 | 0 | 0 |
| Setup | 18 | 0 | 0 | 0 |
| Persistence | 22 | 0 | 0 | 0 |
| Security | 28 | 0 | 0 | 0 |
| Registration | 9 | 0 | 0 | 0 |
| Registry | 9 | 0 | 0 | 0 |
| Provider SDK | 16 | 0 | 0 | 0 |
| **Total** | **613** | **0** | **0** | **0** |

The independent packaging and archive recovery processes run outside Surefire and are counted separately.

## 48. Independent packaged verification

The complete packaging harness passed all thirteen installation checks and all five persistent compositions. Each closed registry store was exported, restored to a fresh destination, checked for whole-dataset RDF equivalence and reopened. An independent SDK consumer then replayed the original receipt and read PUBLISHED. The separate historical upgrade qualifier also passed on disposable copies of all five retained cold archives, including original receipt recovery and new writes. Archive digests and historical store identities are recorded in the [cold-store inventory](platform-store-inventory.md).

The final native onboarding rehearsal read three providers at snapshot `0fc1c6ee-d149-4e96-8712-c37f9056f329` and four at `01bf53f0-bf1f-4c03-886a-6d803067fa1b`. The client JAR used in the domain rehearsals was 33,013 bytes with SHA-256 `b3e4568507a92740aacec3c27f0855279e66e40e9672df520e6db00d0a3baf24`. Build timestamps can change JAR digests on subsequent local builds.

## 49. Remaining limitations

- The built-in token profile supports client_secret_basic with explicit scopes. The issuer controls audience, token issuance and grants. Applications can supply another token source and are responsible for its deadline, interruption and secret-handling behavior.
- JVM trust administration, bearer replay exposure, secret rotation and protection of application memory and stored descriptions require deployment-specific controls. Qualification used local synthetic infrastructure.
- The authoring API uses a closed ASCII-URI, native-instance subset. Advanced N-Quads input still requires server admission. The SDK performs no OWL reasoning or SHACL validation.
- Manual governance remains the default. Automatic approval covers only the configured four-statement initial application addition. Rich descriptions may require manual approval. Withdrawal requires a separately stored offering revision.
- Terminal receipts count toward inbox capacity. SHACL focus-node coverage remains unmeasured. TDB2 requires one store owner. Availability and discovery remain separate future capabilities.

## 50. Acceptance matrix

| Criterion | Result | Evidence |
| --- | --- | --- |
| SDK architecture and dependency isolation | PASS | Independent runtime tree and standalone Maven consumer |
| Public Java API | PASS | Compiled consumer, checked Javadocs, explicit lifecycle |
| OAuth2 authentication | PASS | Real local HTTPS token requests, form encoding, invalid credentials, concurrent reuse and renewal |
| HTTPS transport | PASS | Verified trust and hostname, deadlines, bounded responses and redirect refusal |
| Credential handling | PASS | External secrets and tokens, redacted failure paths, zero forwarded requests in the redirect check |
| Semantic description authoring | PASS | Verified native term inventory, bounded writer, persisted native offering, domain packets |
| Registration context | PASS | Protected context read, exact composition and contract checks |
| Registration submission | PASS | Actual resource server returned durable intake receipts |
| Retry and idempotency | PASS | Dropped post-commit response, new provider JVM, concurrent replays, changed-content conflict and 507 |
| Registration lifecycle | PASS | Original ADMITTED receipt and explicit workflow projection, including stale approval and rejection |
| Provider authorization preservation | PASS | Unknown and disabled identities, grant/scope mismatch, foreign ownership and foreign receipt checks |
| Publication governance preservation | PASS | Self-approval denied, scoped operator publication and existing restricted automatic policy |
| Native-only integration | PASS | Native application and rich offerings on the minimal provider classpath |
| Banking integration | PASS | Three protocol descriptions, revision pins and temporal distinctions |
| Insurance integration | PASS | Four insurance capability descriptions admitted, published and read back |
| Manufacturing integration | PASS | Industrial descriptions admitted, published and read back |
| Combined-domain integration | PASS | Independent insurance and manufacturing clients and receipts |
| Fourth-provider integration | PASS | Three historical and four current provider assets with the unchanged query |
| Independent packaged provider execution | PASS | Separate provider JVMs, trusted token endpoint, real HTTPS listener, published status after restore |
| Platform integrity and hygiene | PASS | 613 tests, 13 composition hashes, five cold recoveries, 336 byte comparisons, working-tree and index whitespace checks |

The next roadmap phase is Step 21 — Runtime Registry.

PASS — Step 20 complete. Multi-Domain Provider SDK accepted.
