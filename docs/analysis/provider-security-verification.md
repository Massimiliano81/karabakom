# Step 18.1 implementation and verification

## Repository and design

1. **Initial repository state.** Local `main` and its tracking reference agreed at `b1019d56f16e34a7efc1a5c3bc6b22faa6abe58a` (Step 17 Persistence). The index and working tree were clean, including untracked files. The accepted record reported 549 tests across three libraries, thirteen installations and five persistent compositions.
2. **Reuse inventory.** Setup's `Intent.configuration` composes bounded SnakeYAML nodes and validates fields and tags. The new policy projection reuses its scalar, boolean and mapping checks. Normalized ontology intent stays a separate value. `EnterpriseKnowledgeStore.commit` takes an inspected base and immutable definitions, and detached views expose stored history. ADR 0016 defines descriptive Governance. None of those interfaces establishes caller identity. The existing SLF4J API and independently launched packaging checks supplied the logging and verification conventions.
3. **Security architecture.** A startup policy, one trusted issuer, an instance-bound authenticated principal and per-operation authorization form the boundary. All service code runs in a trusted JVM. See the [architecture and integration diagram](../provider-security.md).
4. **Threat model.** The [decision record](../adr/0019-provider-security.md) covers forged and substituted tokens, replay, unauthorized onboarding, cross-owner changes and reads, poisoned descriptions, key outages, privileged file access and operational assumptions. A future adapter must derive the write set. Publication needs independent authorization.
5. **Reactor.** The root aggregates the ontology reactor and four libraries: engine, setup, persistence and security. The ontology parent and its ten payload artifacts retain their dependency graph.
6. **Library selection.** Apache-2.0 Nimbus JOSE + JWT 10.9.1 supplies the JWS implementation. Temurin supplies the RSA cryptography. No existing project dependency supplied JWT verification. Spring Security offers HTTP-facing authentication integration and separate resource-server and JOSE components. Direct Nimbus integration keeps the public API transport-independent. [Nimbus](https://connect2id.com/products/nimbus-jose-jwt) and [Spring Resource Server](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html).
7. **Production dependencies.** The verified security runtime tree contains setup, SnakeYAML 2.7, SLF4J API 2.0.17 and Nimbus 10.9.1. The setup edge excludes Gson and engine for this consumer. Other setup consumers retain the original graph. Persistence continues to depend on setup and TDB2. Engine uses the native vocabulary, Jena ARQ/SHACL and SLF4J. Ontology artifacts acquire no code dependency.

## Configuration and authentication

8. **Schema.** Optional version 1 security sits beside setup and persistence. Protected startup requires it. Authentication specifies type, exact HTTPS issuer, audience, principal claim, local public JWKS filename and optional bounded skew. Authorization indexes explicit provider grants by stable ID. A single issuer qualifies every principal mapping within the installation.
9. **Executable example.** The [complete synthetic configuration](../../config/security.example.yaml) is the source used by the independent consumer harness. It generates an ephemeral issuer key in memory and writes only the public key to the temporary installation. The [operator guide](../provider-security.md) explains onboarding and restart.
10. **OAuth profile.** Machine clients use an external issuer that signs the actual grant type in `gty`. The library requires `client_credentials`, `at+jwt`, a signed client and subject. This is a restricted issuer profile informed by [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725) and [RFC 9068](https://www.rfc-editor.org/rfc/rfc9068).
11. **JWT behavior.** Compact input is bounded at 8,192 characters. RS256, a selected trusted RSA key, a valid signature, integer issuance and expiry times and a maximum 900-second lifetime are mandatory. Optional not-before is checked. Configured skew of 0–30 seconds applies only to start times.
12. **Issuer and audience.** The verified issuer must exactly match configuration. A string or string-array audience must include the exact recipient. Neither a client string nor an unverified claim selects an issuer.
13. **Trusted keys.** Only a configured regular local file beside the YAML supplies keys. Limits are 65,536 bytes and 32 public RSA signing keys. Key type, size, purpose, algorithm, optional operations and distinct IDs are checked. Token key references and embedded keys are rejected.
14. **Rotation.** Publish an overlapping key set before switching signers. A synchronized refresh replaces the entire set every 30 seconds on demand. The deterministic test accepted the replacement, rejected the removed key and checked that repeated unknown IDs did not force refresh.
15. **Outage.** Valid cached keys remain usable to their original deadline. Failed refresh empties the cache for one interval. Recovery requires a valid file at the next refresh. There is no network transport in this profile, so HTTP timeout, certificate and redirect tests do not apply. Operational key mirroring remains a separately trusted process.

## Authorization and lifecycle

16. **Principal.** Successful verification constructs an immutable principal with issuer, subject, client, scopes, verifier binding and expiration. No public principal constructor or raw credential accessor exists.
17. **Identity mapping.** A single issuer owns the immutable client index. Identical clients from two issuer configurations cannot exchange tokens or principal contexts. Duplicate mappings fail configuration.
18. **Preventive authorization.** Only an explicitly provisioned and enabled provider can obtain an authorized provider ID. Unknown authenticated machines and agents are denied. Submitted provider names confer no authority.
19. **Permissions.** Exact token scope and local permission are both required. Active operations use only submission, receipt-read and context-read permissions. A broader token, a broader local policy and a similarly named scope cannot bypass the intersection.
20. **Ownership.** Trusted code supplies an operation, target and storage fact. Creation requires confirmed absence. Modification, revision and reads require an authoritative matching owner. An unknown fact denies even creation. A reference grants no modification privilege.
21. **Namespace.** Every target must match a literal colon-delimited configured namespace under the documented ASCII URN subset. Overlaps fail configuration. Percent escapes, lookalike prefixes, paths, blank components and control characters are rejected. No RDF identifier rewriting occurs.
22. **Context lifecycle.** Explicit propagation binds each principal to one verifier. Expiry is rechecked on authorization. Concurrent evaluations exercised both provisioned and unknown clients. There is no thread-local identity or cached authorization decision.
23. **Revocation.** Disable the provider or remove its permissions, then restart all consumers. The same still-valid token encounters the new policy. Existing verifier instances retain their startup policy until retired. Issuer-side account closure and revocation of a previously issued JWT are independent.
24. **Audit.** Synchronous structured events carry an event UUID, timestamp, correlation, stable decision code and available trusted identifiers. Default delivery uses SLF4J. A custom thread-safe consumer can receive typed records. Deployment controls retention and durability.
25. **Credential protection.** Failure events omit unverified identities, payloads and denied target strings. The redaction regression checks raw-token exclusion and newline injection. The runtime has no facility for signing tokens or storing bearer credentials.

## Scenarios and negative verification

26. **Native.** Independent consumer authenticated and authorized the provisioned native provider on a security classpath containing zero ontology JARs.
27. **Banking.** The same compiled security library authorized the banking namespace and rejected foreign ownership and receipt access in the banking installation.
28. **Insurance.** The limited insurance composition used identical checks and generated machine credentials. Authorization depended only on policy and ownership.
29. **Manufacturing.** The industrial installation accepted its own resource creation, denied foreign scope and reopened the same persisted knowledge.
30. **Combined.** One installation configured manufacturing and insurance providers, exercised both identities and denied changes to the other configured provider's resource.
31. **Token negatives.** Tests cover absent, malformed, oversized, unsigned, wrong-type, wrong-algorithm, HS/RSA confusion, wrong signature, missing or mistyped required claims, incorrect issuer and audience, expiration, future start, excessive lifetime and incorrect grant.
32. **Authorization negatives.** Tests cover unknown and disabled providers, local permission removal, missing token scope, incorrect exact scope, context expiry, cross-verifier context and concurrent identity isolation.
33. **Key negatives.** Tests reject unknown IDs, replacement signatures, token-supplied URLs and JWK, symmetric keys, ambiguous IDs, private keys, malformed or oversized sets and missing files. An HTTP key destination is rejected during configuration. No network request can follow a redirect or be triggered by an unknown ID.
34. **Impersonation and resource boundaries.** An extra provider claim cannot change the mapping. Creation on an existing or unresolved target, foreign receipt inspection, wrong ownership, malformed target spelling and treating a referenced resource as writable all failed.
35. **Configuration independence.** The packaging harness created knowledge with Step 17 settings, added security, checked the accepted lock, and reopened the same store. Both recorded snapshot identities, store metadata, graph contents and semantic queries survived across all five compositions.

## Service responsibilities and repository maintenance

36. **Step 18.2 integration.** Authenticate each request, classify the full RDF write set, resolve trusted ownership, authorize each affected identity and bind acceptance to the resulting provider. Correlate future receipts with request audit IDs.
37. **Remaining enforcement.** Authenticate before protected HTTP work, bound inputs, apply TLS, timeouts, rate limits and proxy trust. Registry publication must reauthorize against the actual publication base. Runtime instance identity, discovery visibility and Studio human identity belong to their future services.
38. **Native inventory.** Packaged checks retained seven universal modules, 51 OWL classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 metamodel triples.
39. **Third-party integrity.** The packaging harness compared payload bytes with source resources, ran digest and corruption checks and retained the thirteen baseline installations. All thirteen composition hashes in the final harness output matched the accepted inventory in docs/multi-domain-verification.md. The ontology source tree has no Git diff.
40. **Hygiene.** Reviewed tracked changes and new files, checked SPDX headers and UTF-8, examined the packaged runtime classpath and looked for key containers, private-key blocks and serialized bearer-token fixtures. `git diff --check` passed. No generated private key was written into the checkout.
41. **Removal review.** No baseline deletion was warranted. The verified reactor, local setup CLI, packaged consumers and ontology resource loading still use the existing components. Two unnecessary runtime dependency edges were excluded only for the new consumer. There is one YAML reader and one signature-verification path.
42. **Obsolete documentation.** Replaced the active roadmap entry and the persistence guide's prior future-only description of authentication. No historical document needed deletion.
43. **Updated documentation.** Root project structure and roadmap, domain setup, persistence, the provider guide, the executable YAML, ADR 0019 and this verification record describe the new boundary.
44. **Preservation.** Original baseline tests and historical reports remain intact. IntelliJ module encoding entries appeared during the work and were preserved. HEAD and the index remained at the original baseline. No branch, commit, tag, release or remote mutation was created.

## Build and independent assessment

45. **Offline reactor.** Temurin 27.0.1.0.2 and Maven 3.9.11 executed `mvn -o -B clean verify`. Surefire XML totals were 511 engine, 18 setup, 20 persistence and 28 security tests. All 577 passed with zero failures, errors or skips.
46. **Packaged verification.** `python tests/packaging/verify.py` ran on the same JDK after the final clean reactor. It verified all thirteen installation cases, all five create/reopen scenarios and the packaged security consumer for native, banking, insurance, manufacturing and combined environments. Test private keys existed only in process memory.
47. **Dependency assessment.** Nimbus 10.9.1 was absent from the initial local cache. Maven's dependency plugin retrieved the pinned artifact via configured Central before offline verification. Runtime dependency trees were inspected with Maven. OSV's Maven query API on 2026-12-01 returned no matches for the three external coordinates in the final security tree. The broader existing engine tree matched three advisories for Thrift 0.22.0. Reachability in existing semantic consumers was not established. These findings do not apply through the security module's narrowed dependency edge. Database matches depend on available version mappings and advisory freshness. The check is not a source audit or inventory of shaded components. [OSV query API](https://google.github.io/osv.dev/api/) · [certificate host mismatch](https://osv.dev/vulnerability/GHSA-7pwc-h2j2-rjgj) · [infinite loop](https://osv.dev/vulnerability/GHSA-8wv5-x4w7-5gww) · [Java TLS hostname verification](https://osv.dev/vulnerability/GHSA-gf47-qgg5-9g9q).
48. **Operational limitations.** Bearer replay remains possible within token lifetime. Operators must protect policy, distribute fresh public keys, configure clocks, restart all replicas and configure an audit sink. Storage lookup and authorization at publication time remain trusted service responsibilities. These tests exercise libraries and packaged consumers.
49. **Final acceptance matrix.**

| Acceptance area | Result | Evidence |
| --- | --- | --- |
| Authentication | PASS | Real signatures, issuer profile, claim, algorithm and time regressions |
| Trusted provider identity | PASS | Issuer and verifier binding, unknown client denial |
| Preventive provider authorization | PASS | Explicit configuration, unknown and disabled provider tests |
| Permission evaluation | PASS | Exact local and token intersection |
| Resource authorization boundaries | PASS | Confirmed absence, authoritative owner, scoped receipt and revision checks |
| Provider revocation semantics | PASS | Same token after restart and grant removal |
| Signing-key rotation | PASS | Replacement, removal, bounded outage and recovery |
| Security audit | PASS | Correlation, redaction, configuration failures and typed sink |
| Configuration integrity | PASS | Strict YAML and unchanged locks and snapshots |
| Native-only compatibility | PASS | Minimal security classpath and native persistence reopen |
| Banking | PASS | Packaged provider and banking knowledge |
| Insurance | PASS | Packaged provider and limited insurance knowledge |
| Manufacturing | PASS | Packaged provider and industrial knowledge |
| Combined-domain security | PASS | Two provisioned clients with separate namespaces |
| Production dependency boundaries | PASS | Runtime tree and isolated packaged classpath |

The next roadmap phase is **Step 18.2 — Secure Semantic Registration API**.

PASS — Step 18.1 complete. Multi-Domain Security Foundation accepted.
