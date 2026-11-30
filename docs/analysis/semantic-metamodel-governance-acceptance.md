# Step 13.8 acceptance record

## 1. Executive summary

**PASS.** The clean Java 27 reactor passed 482 tests. The offline packaged consumer resolved both Governance aliases to the same two-document closure. Six new tests exercise structural declarations, historical pins, detached observation semantics and the limits of graph inspection.

## 2. Initial repository state

The checkout was clean at 50842bf88a01fc0efdb5756ca9af37f1e8e8be2a (Step 13.7). Interface and Mapping were already in that commit. There were no tracked or untracked edits to recover. No repository AGENTS.md was found. ADR 0016 was available.

## 3. Baseline verification

The pre-edit Temurin 27.0.1.0.2 reactor passed 476 tests, with zero failures, errors or skips. The pre-edit manifest captured 240 relative paths and SHA-256 digests. Baseline inventory assertions verified 201 documents, 402 aliases, 12 ontology families, 15 graphs, 155,794 distinct ontology triples and 164,761 quads.

## 4. Ontology metadata

The stable module and term namespace is `https://karabakom.org/karabakom/ontology/governance/`. The version IRI appends `0.1.0-SNAPSHOT/`. The module declares its version, English label and description, Apache-2.0 license, and sole import of the versioned Core module. All introduced classes and properties have English labels and definitions.

## 5. Actual class inventory

GovernancePolicy, GovernanceDeclaration, ResponsibilityAssignment, AuthorityAssertion, AuthorityWithdrawal, AccessRequirement, UsageConstraint, ClassificationAssignment, EvidenceReference, ValidationObservation, FreshnessRequirement.

## 6. Actual property inventory

**Object properties.** aboutResource, aboutRevision, policyRevision, actor, issuer, scope, evidence, responsibilityRole, authorityRole, withdrawsAuthority, securityScheme, requiredPermission, consumerCategory, purpose, organization, classificationScheme, classification, representation, sourceRevision, dataCapture, shapeCapture, reportEvidence.

**Datatype properties.** declaredAt, validFrom, validUntil, observedAt, sha256, mediaType, validatedAt, shapeDigest, shapeSource, provider, providerVersion, executionStatus, conformanceOutcome, returnedFindings, totalFindings, maximumAgeSeconds, assessedAt.

Definitions, identity semantics, consumers and the reason for each class are in the [model reference](../semantic-metamodel-governance.md).

## 7. Controlled vocabulary inventory

Execution status strings are COMPLETE, RESULT_LIMIT, INPUT_LIMIT, UNSUPPORTED, INVALID_SHAPES, TIMEOUT, EXECUTION_FAILURE. Outcome strings are CONFORMANT, NON_CONFORMANT, UNDETERMINED. Their spellings follow ValidationResult. Roles, schemes, permissions, classifications, purposes and organizations use local IRI designations. Mapping continues to own its review outcome vocabulary.

## 8. Identity and revision semantics

Each subject declaration addresses either a Core history or an exact edition. Each declaration, evidence reference and withdrawal has an IRI. Keeping these independent preserves simultaneous assignments and competing accounts. An edition-dependent assertion must pin its policy edition. [ADR 0016](../adr/0016-descriptive-semantic-governance.md)

## 9. Policy representation

GovernancePolicy specializes SemanticResource. Its editions use ResourceVersion, isVersionOf, versionIdentifier and supersedesVersion. The original offering duty pins closingPolicy. The successor duty pins policy2 and historyOffering2. Queries follow recorded links without a latest-version assumption.

## 10. Ownership and responsibilities

Three declarations about the principal capability assign stewardship and two competing ownership claims. Each records an actor, subject, local duty and ledger scope. The standalone and joint fixtures preserve all three. A missing policy on a responsibility remains observable as an unbound query variable.

## 11. Authority declarations

reviewAuthority names the reviewer, committee, role, closing scope, exact policy edition and principal1. The fixture records an interval ending November 22, 2026 UTC and a separately identified withdrawal declared November 21. Both records survive. Interpreting the effect of either record requires a qualified consumer.

## 12. Access requirements and usage constraints

The principal and exposure capabilities use distinct required permissions. Usage declarations identify closing-report and servicing purposes, with an audience or organizational restriction where supplied. Interface protocol metadata and authentication mechanisms are outside these declarations.

## 13. Classification semantics

Two dataset revisions carry different designations within an identified synthetic classification scheme. Each assignment identifies its issuing office and policy edition. The query joins usage conditions on both the subject and policy. A classification has no authorization or propagation rule.

## 14. Evidence and provenance

approvalRecord identifies the originating party, exact workpaper representation, time observed, source revision, media type and declared SHA-256. The profile checks syntax. It does not retrieve the workpaper, verify the digest or associate every statement in a selected graph with its issuer.

## 15. Validation observations

The fixtures include complete conformant, complete non-conformant, truncated non-conformant and unsupported undetermined operations. A regression also exercises truncated report export with zero findings and a determined conformant outcome. Retention and total counts, report evidence and shape identifiers are distinct. No result establishes that every member of a graph was individually targeted.

## 16. Temporal validity and freshness

Declaration time, inclusive start, exclusive end, validation time, source observation and assessment time are separate values. Core retains validity for editions. Closing and operational requirements have age bounds of 86,400 and 120 seconds. A regression validates a prospective requirement without an observation. No validation decision consults the clock.

## 17. Mapping integration

The accepted historical approval joins through its existing reviewer, evidence and policy predicates. It retains its original mapping revision. Its recorded review time falls within the authority declaration's stated interval. This comparison supplies inspection evidence only. Replacing the authority's subject with principal2 keeps structural conformance and returns zero matching review-context rows.

## 18. Cross-module banking examples

| Scenario | Observed fixture behavior |
|---|---|
| A, E. Duties and conflict | Distinct stewardship and ownership records coexist for the same capability and scope |
| B. Policy and offering history | One explicit predecessor/successor pair joins both histories |
| C, D. Approval, expiry and withdrawal | The prior approval joins its exact assertion, bounded interval and identified withdrawal |
| F. Access | The required permissions readPrincipal and readRisk remain distinct |
| G. Classification and use | Both dataset revisions retain the classifications and usage declarations under their respective policies |
| H. Validation | Captures and finding counts describe historical operations on the first offering revision |
| I. Freshness | Extracts retain distinct observation instants and age bounds |
| J. Unknown information | Missing responsibility policy and missing freshness assessment are returned as unbound values |

## 19. External vocabulary reuse findings

Core supplies history, lifecycle, exact citations and edition validity. Asset provider roles, Interface descriptions and Mapping reviews continue to serve their accepted purposes. PROV-O and OMG classification and designation patterns remain design references. Governance introduces no dependencies on external ontologies, logical alignments, actor directory or universal information classification taxonomy.

## 20. SHACL profile and focus coverage

Jena measured 536 Governance profile triples. Class and property-subject targets identify incomplete records. The standalone profile selection pairs Governance with Core. The composed selection includes all seven native modules and profiles. Positive counts in both cases were one policy, five responsibility records, one authority, one withdrawal, two access requirements, two classifications, two usage constraints, two freshness requirements, four evidence records and four validation observations. ShapeProfile and the validation engine were unchanged.

## 21. Positive and negative fixtures

Standalone tests use Core-only participant summaries. Joint tests replace them with the actual accepted graphs. Fifteen detached single-predicate mutations check the exact focus IRIs and constraint components for missing fields, bad pins, time ordering, digest syntax, invalid statuses, inconsistent outcomes, missing types and impossible counts. A separate composed mutation targets a valid successor and breaks the review join. Its expected structural outcome is CONFORMANT. [Mutation inventory](../../libraries/karabakom-engine/src/test/resources/governance/invalid.ttl)

## 22. Documented query results

| Query | Composed rows | Evidence |
|---|---:|---|
| declarations | 18 | Stable and exact subjects, optional policy bindings |
| review-context | 1 | Prior review, exact edition, reviewer, evidence representation, interval and withdrawal |
| history | 1 | Paired offering and policy histories |
| conditions | 4 | Two access requirements and two classification/usage rows |
| observations | 6 | Four historical outcomes and two age requirements |

The five documented SELECT blocks match the query resources exercised by the tests. Each was also admitted by the production SparqlQueryEngine and returned zero instance rows on the ordinary ontology union.

## 23. Standalone import closure

Both Governance aliases yielded two documents and 280 distinct triples. The direct import set contains exactly Core 0.1.0-SNAPSHOT. The external packaged consumer checked both aliases of every native module. Document counts were Core 1, Asset 2, Capability 3, Data 3, Interface 4, Mapping 2 and Governance 2.

## 24. Named graph and catalog changes

The root gains one versioned import. Two XML catalog entries resolve to the same local Turtle resource. The document index associates that path with the ONTOLOGY graph `urn:karabakom:graph:ontology:karabakom-governance` and its 165 triples. The ontology graph excludes Governance fixtures and shapes.

## 25. Created and modified files

- Updated `docs/semantic-metamodel.md`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/SemanticEngineAcceptanceTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/catalog/OntologyCatalogIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ExternalOntologyDependenciesTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyLoaderIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResolverIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResourceLoaderIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/query/SparqlQueryIntegrationTest.java`
- Updated `libraries/karabakom-engine/src/test/java/org/karabakom/engine/reasoning/ReasoningIntegrationTest.java`
- Updated `ontology/karabakom-ontology/src/main/resources/catalog/catalog-v001.xml`
- Updated `ontology/karabakom-ontology/src/main/resources/catalog/sources.json`
- Updated `ontology/karabakom-ontology/src/main/resources/ontologies/karabakom.ttl`
- Created `docs/adr/0016-descriptive-semantic-governance.md`
- Created `docs/analysis/semantic-metamodel-governance-baseline.sha256`
- Created `docs/semantic-metamodel-governance.md`
- Created `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/GovernanceModelIntegrationTest.java`
- Created `libraries/karabakom-engine/src/test/resources/governance/banking.ttl`
- Created `libraries/karabakom-engine/src/test/resources/governance/conditions.rq`
- Created `libraries/karabakom-engine/src/test/resources/governance/declarations.rq`
- Created `libraries/karabakom-engine/src/test/resources/governance/history.rq`
- Created `libraries/karabakom-engine/src/test/resources/governance/invalid.ttl`
- Created `libraries/karabakom-engine/src/test/resources/governance/observations.rq`
- Created `libraries/karabakom-engine/src/test/resources/governance/participant-summaries.ttl`
- Created `libraries/karabakom-engine/src/test/resources/governance/review-context.rq`
- Created `ontology/karabakom-ontology/src/main/resources/ontologies/metamodel/karabakom-governance.ttl`
- Created `ontology/karabakom-ontology/src/main/resources/shapes/karabakom-governance-shapes.ttl`
- Created `docs/analysis/semantic-metamodel-governance-acceptance.md`

## 26. Artifact integrity verification

Independent re-enumeration and hashing matched every one of the 228 external files and twelve previously accepted native ontology and profile files. The repository-relative [baseline manifest](semantic-metamodel-governance-baseline.sha256) has SHA-256 a03798dc43aab4b71f6c207d234fb6d9e6592077c3a7c270316321c41085280b. The existing verify-bian-distribution Maven execution passed for the 27-resource distribution under its original independent pin.

## 27. Executed verification commands

- `git status --short`, `git rev-parse HEAD` and a recursive repository instruction-file search.
- `mvn -pl libraries/karabakom-engine -am clean test` before edits and after integration.
- `mvn -pl libraries/karabakom-engine -am test -Dtest=GovernanceModelIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false` during implementation.
- `mvn -o -pl libraries/karabakom-engine -am package -DskipTests`.
- A separate Temurin 27 source-mode consumer ran outside the checkout with the packaged engine, ontology and dependency JARs. It required JAR URLs for the engine class, catalog, source manifest, ontology and shapes, loaded all fourteen native aliases, and opened the composition under a rejecting ProxySelector.
- Jena RDFDataMgr parsed the ontology and profile independently. Python hashlib compared canonical repository-relative path/digest pairs before and after implementation. The five documented SELECT blocks were compared to the tested resources.
- `git diff --check`.

## 28. Before-and-after test counts

| Clean reactor | Passed | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| Before | 476 | 0 | 0 | 0 |
| After | 482 | 0 | 0 | 0 |

## 29. Ontology and graph inventory

| Measure | Before | After | Delta |
|---|---:|---:|---:|
| Ontology documents | 201 | 202 | +1 |
| Catalog aliases | 402 | 404 | +2 |
| Ontology families | 12 | 13 | +1 |
| Named graphs | 15 | 16 | +1 |
| Ontology union triples | 155,794 | 155,960 | +166 |
| Stored quads | 164,761 | 164,927 | +166 |
| Supplementary resources | 3 | 3 | 0 |
| Unresolved imports | 0 | 0 | 0 |
| Governance ontology / profile | absent | 165 / 536 | +165 / +536 |

The union delta consists of the Governance TBox and the root import. Core 115/99, Asset 39/35, Capability 131/202, Data 58/135, Interface 167/349 and Mapping 144/241 retain their accepted ontology/profile inventories.

## 30. Acceptance criteria matrix

| Criterion | Result | Evidence |
|---|---|---|
| All previous and new tests pass on Java 27 | PASS | Clean reactor, six new JUnit methods |
| Governance vocabulary, English metadata, version and Apache-2.0 license | PASS | Exact term inventories and header checks |
| Core-only topology, existing closures, offline aliases and concept lookup | PASS | Packaged consumer, closure tests and Concept Explorer |
| Isolated ontology graph and document provenance | PASS | Graph role, resource path, IRI, triple count and empty instance queries |
| Policy, responsibility, authority and historical integrity | PASS | Standalone and joint graphs, history and review-context joins |
| Classification, access, usage and missing information | PASS | Separate assignments and inspected bindings |
| Evidence, validation and freshness semantics | PASS | Structural profiles, status/count cases and deterministic age examples |
| Meaningful focus and negative coverage | PASS | Positive type inventories, fifteen exact defect reports, joint counterexample |
| Operational reasoning and access boundaries | PASS | OWL Micro checks, minimal OWL vocabulary, unchanged production Java |
| BIAN profiles and unresolved mappings | PASS | Facade acceptance checks architecture, pilot and release-acceptance conformance and 18 diagnostic rows |
| Protected artifacts and distribution pin | PASS | 240 path/digest matches and original Maven verifier |
| No runtime network attempts or unresolved imports in guarded runs | PASS | Rejecting proxy, document traversal and facade statistics |
| No new production dependency, policy service or later increment | PASS | Repository diff, packaged closure and test-only Java additions |

## 31. Known limitations and deferred decisions

A pin establishes the identity a publisher selected. It cannot establish suitability for a particular operation. A declared issuer, digest or review cannot authenticate itself. Validation reports concern graph captures and selected shape targets. Source freshness requires an evaluation instant and policy. Registry persistence, immutable snapshots, independent verification and conflict handling remain future work.

## 32. Final acceptance decision

**PASS for Step 13.8.** The tested artifacts satisfy the descriptive Governance scope, structural validation, offline composition and preservation checks.

## 33. Recommendations for Step 13.9

Review any proposed static alignment separately from these dynamic declarations. Record each alignment's exact source edition, term kind, intended scope and logical consequences. Recheck named graph isolation and import topology before integrating any release-managed alignment collection.
