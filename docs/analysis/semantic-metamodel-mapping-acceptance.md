# Step 13.7 acceptance record

## 1. Executive summary

**PASS.** The Java 27 reactor passed 476 tests. Mapping adds one Core-dependent ontology and one opt-in validation profile. The synthetic historical principal example retains its original contract, schema, technical binding and review identifiers after their successors appear.

## 2. Initial repository state

HEAD was 9335157e1ab2f1948355566f65b97ea05b097789. The accepted Interface implementation was present in the working tree, including its untracked ontology, shapes, fixtures, integration test, ADR 0014, model document and acceptance record. Tracked changes already covered the root, catalog, source classification, architecture and inventory tests. Step 13.7 extends that working baseline.

## 3. Baseline verification

The initial clean reactor on installed Temurin 27.0.1.0.2 passed 470 tests, with no failures, errors or skips. Its inventory assertions matched the supplied baseline. A pre-edit SHA-256 manifest captured the ten native files and all 228 external files, including files outside the ontology union.

## 4. Ontology metadata

The stable ontology and term namespace is `https://karabakom.org/karabakom/ontology/mapping/`. The development release appends `0.1.0-SNAPSHOT/`. The Turtle prefix is kmap. The module declares owl:versionInfo, versionIRI, an English label and description, and the Apache-2.0 license. Each class and property has an English label and definition.

## 5. Native class inventory

SemanticMapping, MappingRevision, MappingEndpoint, MappingContext, MappingRelation, MappingReview, ReviewOutcome.

## 6. Native property inventory

Object properties: source, target, relation, context, stableResource, resourceRevision, ownedElement, ownerRevision, designation, endpointRole, businessPurpose, observedSubject, informationRole, identifierScheme, namingAuthority, unit, observationDate, observationGrain, temporalBasis, organization, reviewedRevision, outcome, reviewer, evidence, policy, withdrawsApproval.

Datatype properties: reviewedAt, justification, validFrom, validUntil.

## 7. Controlled vocabulary inventory

MappingRelation has EXACT, CLOSE, BROADER, NARROWER and RELATED. ReviewOutcome has APPROVED, REJECTED and REVOKED. Omission of a review represents an unreviewed claim in the selected snapshot. Core lifecycle terms remain available on the mapping revision.

## 8. Mapping identity and revision semantics

A SemanticMapping identifies a maintained claim. Its MappingRevision is a Core ResourceVersion, with one owner and version identifier. Changes in participants, relation, direction or context require a new revision. Endpoint and context records used by older revisions must be preserved. Independent claims, including independently maintained reverse claims, get distinct histories. [Decision and consequences](../adr/0015-qualified-directional-mappings.md)

## 9. Source and target representation

Each revision has one source and one target. Each endpoint selects one local identity, exact revision, revision-owned member, designation or qualified Core term reference. ownedElement requires ownerRevision. Syntactic presence of the pin supports inspection offline. Joint inspection verifies the local owner in the selected module.

## 10. Directional mapping relations

EXACT specifies equal meaning within the role and context. CLOSE records qualified similarity. BROADER says the source is more general, NARROWER says it is more specific and RELATED records an association. The direction, evidence expectations and implications of each are specified in the [model reference](../semantic-metamodel-mapping.md#direction-and-scope). DERIVED is deferred pending a qualified derivation record.

## 11. Semantic context

An optional identified context has one business purpose and separately inspectable dimensions. A missing dimension remains unknown. Core interval properties qualify the revision. There is no universal-scope marker or context compatibility evaluator.

## 12. Financial relationship roles

The balanceRole endpoint cites FIBO hasLoanBalance as an OBJECT_PROPERTY and explicitly selects the principal amount role. Closing records specify the loan, currency, date, loan-at-close grain, temporal basis, identifier scheme, naming authority and ledger. The live principal and exposure elements share the label “balance” and decimal datatype. Their roles differ. A property-level aggregate would change the subject and grain.

## 13. Historical identity preservation

principal1 connects closing1Amount to close1Principal. principal2 supersedes it and selects closing2Amount and close2Principal. Its context names the successor date field. The original binding correspondence remains owned by rest1Binding. The approval record still identifies principal1. Standalone or joint inspection never advances a pin to the latest revision.

## 14. Review and evidence design

Each review has its own IRI, decision, reviewer, timestamp, justification and exact revision. Approval requires evidence. A revocation identifies a particular approval of the same revision, so independent reviewers can disagree without overwriting earlier records. Policy, evidence and validity supply future governance hooks. A timestamp and an evidence IRI cannot authenticate a reviewer or certify a decision.

## 15. SemanticReference integration

A Core citation carries the term IRI as an xsd:anyURI literal, an intended entity kind and optional source ontology and release metadata. The same mechanism accommodates classes, properties and named individuals. Registry-owned parameters and elements instead have direct IRI and revision pins. The profile needs no external ontology during structural validation.

## 16. Capability, Data and Interface integration

The joint test selects all six native profiles and TBoxes and loads the Capability banking graph, Data banking and contract-citation graphs, Interface bindings and observation graphs, Mapping banking graph and supplemental loan identifier schema. It checks exact membership for every owned endpoint. The Interface selector continues to identify the technical representation of a slot. A separate Mapping revision and review describe the semantic claim.

## 17. External ontology reuse findings

The external declaration test resolves each version alias and reads the declaring document. FIBO Loans master/2026Q3 declares hasLoanBalance as owl:ObjectProperty. Independent BIAN landscape 0.3.0 declares ServiceDomain as owl:Class. OMG Commons Identifiers 20221101 (distribution 1.3) declares IdentificationScheme as owl:Class. The fixture preserves the full IRIs and releases. MVF provides vocabulary-design context. SKOS mapping direction informed the design, but its predicates would carry different assumptions about concept identity and entailments. No external resource was downloaded or aligned.

## 18. SHACL profile and focus coverage

The 241-triple profile uses admitted SHACL predicates, property paths and restricted SELECT constraints, alongside the 99-triple Core profile. The positive graph explicitly exercises 12 mapping histories, 13 revisions, 17 endpoints, four contexts and four reviews. Standalone validation checks structural completeness and same-snapshot consistency. Verification of declarations, evidence, authority, publication and discovery are distinct operations.

## 19. Positive and negative fixtures

| Scenario | Evidence |
|---|---|
| A | Approved historical slot-to-element claim with the loan-at-close context |
| B | Proposed and separately reviewed claims about rest1Amount; selector inspected through its binding |
| C | Principal and exposure retain different roles with identical labels and types under OWL Micro |
| D | Two EXACT role mappings retain distinct closing and operational time bases |
| E | Loan identifiers with identical sample 0017 and string type resolve to different scheme authorities |
| F | Two revisions retain their original owned participants; approval remains on the first |
| G | BROADER and NARROWER explicitly name both ends; the two-hop field-to-element path generates no EXACT mapping |
| H | Approved, rejected and subsequently withdrawn declarations remain independently inspectable |
| I | Three versioned citations validate standalone and resolve against packaged source documents |
| J | Sixteen isolated edits produce exact expected focus IRI and constraint-component multisets |

The [negative fixture](../../libraries/karabakom-engine/src/test/resources/mapping/invalid.ttl) records every edit and expected finding. Removing the type of a reviewed approval triggers class constraints on both the partial declaration and its referencing revocation. The initial test oracle omitted the latter focus. The corrected regression checks both.

## 20. Ontology import closure

Both Mapping aliases resolve to exactly Mapping and Core, totaling 259 triples. Direct imports contain only the versioned Core IRI. The JAR test retains the earlier standalone Core, Asset, Capability, Data and Interface checks and opens the full composition offline.

## 21. Named graph and catalog changes

Two XML aliases point to one document in the native metamodel directory. The source classifier maps its resource path to the ONTOLOGY graph `urn:karabakom:graph:ontology:karabakom-mapping`. The document index identifies the version IRI and family graph. The sole additional root triple imports Mapping. The default ontology union excludes profiles and banking instances.

## 22. Created and modified files

Created

- `ontology/karabakom-ontology/src/main/resources/ontologies/metamodel/karabakom-mapping.ttl`
- `ontology/karabakom-ontology/src/main/resources/shapes/karabakom-mapping-shapes.ttl`
- `libraries/karabakom-engine/src/test/resources/mapping/banking.ttl`
- `libraries/karabakom-engine/src/test/resources/mapping/identifiers.ttl`
- `libraries/karabakom-engine/src/test/resources/mapping/invalid.ttl`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/MappingModelIntegrationTest.java`
- `docs/adr/0015-qualified-directional-mappings.md`
- `docs/semantic-metamodel-mapping.md`
- `docs/analysis/semantic-metamodel-mapping-baseline.sha256`
- `docs/analysis/semantic-metamodel-mapping-acceptance.md`

Updated existing working-tree files

- `docs/semantic-metamodel.md`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/SemanticEngineAcceptanceTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/catalog/OntologyCatalogIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ExternalOntologyDependenciesTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResolverIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResourceLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/query/SparqlQueryIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/reasoning/ReasoningIntegrationTest.java`
- `ontology/karabakom-ontology/src/main/resources/catalog/catalog-v001.xml`
- `ontology/karabakom-ontology/src/main/resources/catalog/sources.json`
- `ontology/karabakom-ontology/src/main/resources/ontologies/karabakom.ttl`

## 23. Native and external artifact integrity

All 238 relative path and digest pairs matched on re-enumeration. The [SHA-256 manifest](semantic-metamodel-mapping-baseline.sha256) uses repository-relative paths. Its SHA-256 is 16b9c9b9a3955262c6aab32195617f9de606781db285e8f18248aa798a470c55.

## 24. Executed verification commands

- `git status --short`, `git rev-parse HEAD`, `git diff --check`.
- `mvn -pl libraries/karabakom-engine -am clean test` before editing and after integration.
- `mvn -pl libraries/karabakom-engine -am test -Dtest=MappingModelIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false` for focused regression verification.
- PowerShell Get-FileHash -Algorithm SHA256 (default) before editing, followed by an independent Python hashlib comparison of the exact relative path set and every digest.
- Jena RDFDataMgr parsed the twelve native Turtle files individually. ShapeSet and closure assertions independently check the Mapping profile and ontology sizes.
- `mvn -o -pl libraries/karabakom-engine -am package -DskipTests`. A separate Temurin process opened the packaged engine and ontology JARs from a temporary directory, required jar URLs for the ontology, shapes and catalog, and rejected proxy requests. It also ran both documented inspection queries against the explicitly selected synthetic descriptions, returning 30 endpoint/review rows and one binding-to-schema row.

## 25. Test counts

| Run | Passed | Failed | Errors | Skipped |
|---|---:|---:|---:|---:|
| Initial clean reactor | 470 | 0 | 0 | 0 |
| Final clean reactor | 476 | 0 | 0 | 0 |

The six additional JUnit methods cover both aliases and exact vocabulary, standalone validation, joint graph inspection, OWL Micro and Concept Explorer, external declaration resolution, and the sixteen negative edits.

## 26. Before-and-after inventory

| Measure | Before | After | Delta |
|---|---:|---:|---:|
| Ontology documents | 200 | 201 | +1 |
| Catalog mappings | 400 | 402 | +2 |
| Named graphs | 14 | 15 | +1 |
| Ontology families | 11 | 12 | +1 |
| Ontology union triples | 155,649 | 155,794 | +145 |
| Stored quads | 164,616 | 164,761 | +145 |
| Core ontology / profile | 115 / 99 | 115 / 99 | 0 / 0 |
| Asset ontology / profile | 39 / 35 | 39 / 35 | 0 / 0 |
| Capability ontology / profile | 131 / 202 | 131 / 202 | 0 / 0 |
| Data ontology / profile | 58 / 135 | 58 / 135 | 0 / 0 |
| Interface ontology / profile | 167 / 349 | 167 / 349 | 0 / 0 |
| Mapping ontology / profile | absent | 144 / 241 | +144 / +241 |

## 27. Acceptance criteria matrix

| Criterion | Result | Verification |
|---|---|---|
| Documented native module, approved authority, Core-only imports | PASS | Ontology header, exact inventory, alias and closure tests |
| Stable identity, directional revisions, relation semantics and structured scope | PASS | Model reference, history and endpoint constraints, scope queries |
| Local revision pins, external entity kinds, financial and technical boundaries | PASS | Ownership joins and version-specific ontology declaration tests |
| Revision-specific reviews, lifecycle independence, authorization boundary | PASS | Multiple reviews, successor without approval, cross-revision revocation rejection |
| Ordinary mapping assertions add no logical equivalence, reverse use or composition | PASS | Logical vocabulary inventory, OWL Micro and graph inspection |
| Meaningful positive focus, targeted defects, combined profiles | PASS | Complete SHACL results; exact negative finding multisets |
| Existing engine behavior and new regressions | PASS | Clean reactor and unchanged production Java |
| Offline packaging, catalog, graphs and provenance | PASS | Isolated JAR regression, source metadata and full composition statistics |
| All external and previous native artifacts preserved | PASS | Re-enumerated path set and byte digests |
| No dependencies, services or later modules introduced | PASS | Working-tree diff and module import closure |

## 28. Known limitations and deferred decisions

Conformance is scoped to a selected asserted snapshot. Registry persistence must protect historical participants and referenced context descriptions. A review timestamp supplies no authority. Evidence integrity and conflict policy require independent qualification. Currency, grain and time basis are inspectable designations without compatibility rules. DERIVED, review authorization, static alignments, transformation execution and discovery remain deferred.

## 29. Final acceptance decision

**PASS for Step 13.7.** The baseline and final counts, structural reports, offline loads and artifact hashes meet the requested checks.

## 30. Recommendations for Step 13.8

Use review, reviewer, policy, evidence, withdrawal and mapping revision IRIs as Governance integration points. Qualify who was authorized at the effective instant and how a consumer can verify the cited record. Preserve disagreement and historical validity so a later decision can be replayed against a pinned snapshot. This report records recommendations only.
