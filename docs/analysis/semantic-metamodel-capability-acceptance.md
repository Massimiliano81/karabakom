# Step 13.4 acceptance

## 1. Executive summary

**PASS.** The final clean run passed 457 tests and the packaged runtime loaded offline. The native Capability module describes abstract outcomes, provider-specific offering histories and independently versioned semantic contracts. The banking fixture exercises two providers of principal information with different temporal guarantees. The test queries enumerate their declarations across lifecycle states.

## 2. Initial state

The working tree was on main at f1dc9b5 with the tracked and untracked Step 13.3 implementation present. Baseline inputs included all of that work. Package verification used newly built project JARs.

## 3. Baseline verification

The clean reactor passed all 450 tests on Temurin 27.0.1.0.2. The accepted inventory assertions matched. Verification saved the paths and SHA-256 digests of eight existing files under catalog, ontologies and shapes, and separately all 228 external files.

## 4. Ontology metadata

Stable ontology and term namespace https://karabakom.org/karabakom/ontology/capability/ uses prefix kcap. The version IRI appends 0.1.0-SNAPSHOT/. The Turtle document supplies English metadata, version info and the Apache-2.0 license IRI.

## 5. Classes

`Capability`, `CapabilityOffering`, `CapabilityContract`, `ContractParameter`, `Precondition`, `Effect`, `ParameterDirection`, `OperationKind`, `EffectKind`.

## 6. Properties

`realizesCapability`, `providerDeclaration`, `commitsToContractRevision`, `hasParameter`, `hasPrecondition`, `hasEffect`, `hasOperationKind`, `direction`, `minimumCardinality`, `maximumCardinality`, `valueDatatype`, `identifierScheme`, `subjectKind`, `informationRole`, `temporalBasis`, `unit`, `qualifiesParameter`, `hasEffectKind`. The [model reference](../semantic-metamodel-capability.md) lists their exact namespaces, definitions, scope, value constraints and counts.

## 7. Controlled vocabulary

* ParameterDirection uses `INPUT`, `OUTPUT`.
* OperationKind uses `READ`, `SEARCH`, `CALCULATE`, `ANALYZE`, `CREATE`, `UPDATE`, `DELETE`, `UNKNOWN`.
* EffectKind uses `INFORMATIONAL`, `STATE_CHANGE`, `UNKNOWN_EFFECT`.

## 8. Capability identity

The outcome identity survives changes to provider, binding or implementation. A materially incompatible outcome meaning requires a new IRI. A capability may have no offerings.

## 9. Offering and contract identity

Each specializes Core SemanticResource. A provider-specific realization and a reusable contract have separate histories. Several offering revisions may cite one unchanged contract revision. The shared-pin regression exercises this with two different providers.

## 10. Revisions and commitments

All revisions use Core ResourceVersion. The offering revision identifies its capability, provider declaration and exact contract revision. Neither current-version lookup nor an implicit pin update is involved. The historical successor adds a mandatory ledger identifier and keeps the earlier commitment queryable.

## 11. Provider declaration

A reverse hasProviderRole lookup identifies the declaring asset revision. Its Core isVersionOf identifies the asset. The bank application declares four offerings. The finance agent offers the same principal outcome using a draft asset revision. Structural validation accepts both.

## 12. Semantic parameters

An identified ContractParameter belongs to one contract revision, with a designation and a direction. Fresh slot IRIs preserve independent histories. An input or output qualifier can identify the slot it describes within that revision.

## 13. Cardinality and representation

Slot minimum is required and nonnegative. Zero permits omission. A supplied maximum must be nonnegative and at least the minimum. An omitted maximum leaves the bound open as a knowledge question. No explicit unbounded guarantee is encoded. Logical datatype, identifier scheme and subject and information roles qualify the slot. Slot multiplicity counts values rather than entities inside a structured value.

## 14. Financial and temporal meaning

Loan keys, amounts, currencies and observation dates are distinct slots. Keys, currencies and dates qualify the associated principal output. Subject and value role identify principal on a particular loan. Current observation and historical close use distinct temporal designations. The exposure outcome includes additional components and can share a decimal representation and label with principal. Repeated loan keys and customer-master keys illustrate different multiplicities, subjects and naming authorities.

## 15. Preconditions and effects

The loan-existence requirement is textual. Returning an amount and creating an instruction have separate informational and state-changing declarations. The listing contract explicitly records unknown effects. Operation kind carries no entailment about side effects.

## 16. External reuse

The local FIBO Loans document declares hasLoanBalance as an OWL object property. The amount slot cites its exact stable IRI as an xsd:anyURI with Core OBJECT_PROPERTY, ontology identifier and release 2026Q3. Neither the citation nor shared labels assert equality. TotalOutstandingPrincipal has different collateral aggregation semantics. Independent BIAN domain and operation identities describe functional context, while OMG Commons classifiers can describe scheme categories. No external import or formal alignment enters the native closure.

## 17. Validation focus

The data graph includes the asserted native closure. Validation selects Core, Asset and Capability profiles explicitly. The positive graph contains four capabilities, five offering identities, five contract identities, nineteen parameters, three effects and one precondition. Fourteen Core revisions comprise six offering, six contract and two asset revisions. Two digital assets, two role declarations and one qualified reference exercise the inherited profiles. Six offering revisions use commitment properties, six contract revisions use contract properties, and each of the five offering identities checks its incoming history. Targets overlap. These counts describe concrete focus populations rather than a sum of unique engine invocations.

## 18. Fixtures and expected results

banking.ttl covers principal, exposure, customer loans, instruction creation, input evolution and current versus historical observations. Tests assert the two provider identities and three principal offering revision pins. The negative test adds invalid.ttl to that known-good graph. All 19 focus/component pairs are checked exactly. The table abbreviates the fixture namespace and the SHACL ConstraintComponent suffix.

| Focus | Component | Reason |
|---|---|---|
| badNoCapability, badNoRole | MinCount each | Missing outcome or provider declaration |
| badRole, badPin | Class each | Application supplied as role or contract identity supplied as revision |
| badOfferA, badOfferB, badOfferC, badOfferD | Node each | Incoming offering revision fails its commitment shape |
| history | Class and MinCount | Pin targets a stable contract, which lacks revision type and owner |
| badOfferingOwner, badContractOwner | Class each | Owner is an outcome |
| badDetached | MinCount | Role has no declaring asset revision |
| badOperation, badDirection | In each | Value outside selected vocabulary |
| badMinimum | MinInclusive | Negative lower bound |
| badBounds | Or | Finite maximum below minimum |
| badShared | MaxCount | Slot has two contract revision owners |
| badCitation | Node | Core absolute-IRI check rejects a relative reference |

A separate regression removes all three commitment predicates. Validation then reports Node on bankPrincipal through its incoming history. This covers an otherwise invisible revision in a property-targeted profile.

## 19. Import closure

Both Capability aliases load precisely Capability, Asset and Core, totaling 285 triples. Direct imports are the two versioned native dependencies. Core and Asset retain standalone closures of one and two documents. Root resolves 198 documents.

## 20. Graphs and catalog

Two exact catalog mappings lead to the new Turtle document. Its path belongs to the ONTOLOGY family karabakom-capability and graph urn:karabakom:graph:ontology:karabakom-capability. The graph integration test checks the requested version IRI, source path, role, graph IRI and 131 triples. The three existing supplementary graphs retain their roles. Profiles and fixture assertions stay outside the ontology union.

## 21. Files changed for this step

* Added ontologies/metamodel/karabakom-capability.ttl and shapes/karabakom-capability-shapes.ttl in the ontology module. Updated catalog/catalog-v001.xml, catalog/sources.json and ontologies/karabakom.ttl.
* Added engine test resources capability/banking.ttl and capability/invalid.ttl and the ontology package test CapabilityModelIntegrationTest.
* Updated exact full-composition assertions in SemanticEngineAcceptanceTest, OntologyCatalogIntegrationTest, ConceptExplorerIntegrationTest, KnowledgeGraphIntegrationTest, OntologyLoaderIntegrationTest, OntologyResolverIntegrationTest, OntologyResourceLoaderIntegrationTest, ExternalOntologyDependenciesTest, SparqlQueryIntegrationTest and ReasoningIntegrationTest.
* Added the Capability model reference, ADR 0012 and this report. Updated semantic-metamodel.md to identify the implemented module.

## 22. External integrity

The before/after maps matched every relative path and SHA-256 digest. The digest of the canonical 228-file manifest is ae9f0073b6df482bbb38f18c5124b0f4078bb4f1e27bb0e69acd7b53bedb04bf. Among the eight existing native files captured before edits, only the root document, root catalog and source manifest changed.

## 23. Verification commands

Set JAVA_HOME to the installed Temurin 27 JDK and prepend its bin directory to PATH. Verification ran the following commands; the Java probe ran from a temporary directory containing only its driver, the new project JARs and runtime libraries on its classpath.

```powershell
git status -sb
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$env:TEMP/kcap134/lib"
javac -cp 'lib/*' PackagedCapability.java
java -cp '.;lib/*' PackagedCapability
git diff --check
```

The isolated probe requires local jar URLs for the catalog, manifest, native documents and profiles, checks both aliases for all three native modules, parses their individual inventories and opens the full root with a rejecting ProxySelector. Python hashlib captured and compared the file manifests.

## 24. Test counts

The clean baseline passed 450/450. The integrated suite passed 456/456 before the final shared-pin and empty-revision regression. The final clean reactor passed **457/457**, including all seven Capability tests, with zero failures, errors or skips.

## 25. Inventory

| Measure | Baseline | Final | Delta |
|---|---:|---:|---:|
| Ontology documents | 197 | 198 | +1 |
| Catalog mappings | 394 | 396 | +2 |
| Named graphs | 11 | 12 | +1 |
| Ontology families | 8 | 9 | +1 |
| Ontology union triples | 155,290 | 155,422 | +132 |
| Stored quads | 164,257 | 164,389 | +132 |
| Core ontology / profile | 115 / 99 | 115 / 99 | 0 / 0 |
| Asset ontology / profile | 39 / 35 | 39 / 35 | 0 / 0 |
| Capability ontology / profile | absent | 131 / 202 | +131 / +202 |
| External files | 228 | 228 | 0 |

Of the 131 Capability statements, eight describe the ontology, 30 describe classes and their hierarchy, 54 describe properties, and 39 describe controlled terms. Root adds one import. Shape triples contribute zero to both persisted graph deltas. The graph builder performs one extra document read; the additional independent aggregate load performs one more. Exact document and triple assertions remain in place.

## 26. Acceptance criteria matrix

| Area | Evidence | Decision |
|---|---|---|
| Namespace, metadata, documentation and scope | Stable .org terms, versioned aliases, exact class/property inventories and model reference | PASS |
| Import topology and isolation | Both aliases resolve exactly three native documents and the two approved direct imports | PASS |
| Identity and independent revision commitments | Historical offering pins survive contract evolution; provider identity is recovered through the exact role | PASS |
| Applications, agents and multiplicity | Two distinct providers of principal information, multiple bank outcomes and independently tested shared contract pin | PASS |
| Parameters and financial meaning | Single revision owner, direction, integer bounds, issuer, subject, currency, date, exact FIBO citation and distinct exposure meaning | PASS |
| Declared behavior and logic | Documentary precondition, separate operation and effect classifications, OWL Micro subclass checks and absent unintended equality | PASS |
| SHACL composition and focus | Three explicit profiles, positive typed populations, 19 exact negative focus/component pairs and the empty-revision regression | PASS |
| Local graph and packaged operation | Measured provenance, ontology role, zero unresolved imports, rejecting proxies, JAR-only alias/closure verification | PASS |
| Regression and artifact integrity | 450 prior plus seven new tests, Core/Asset byte equality, 228 external path/digest matches | PASS |
| Implementation boundaries | Native resources, tests and documentation only. Existing Java production APIs, dependencies and validation admission remain intact | PASS |

## 27. Limitations and deferred decisions

Validation examines an asserted snapshot and its selected native schema. It cannot enforce durable history, decide whether a revised meaning warrants a new identity or establish operational behavior. A structurally valid contract can omit information a given consumer requires. No explicit unbounded cardinality, cross-slot arithmetic, collection item correlation, unit conversion, mapping approval or runtime selection is supplied. Namespace control remains a prerequisite for the first immutable public ontology release.

## 28. Final decision

**PASS for Step 13.4.** Work remains uncommitted. No changes were pushed.

## 29. Recommendations for Step 13.5

Define how a dataset specializes DigitalAsset and how a contract slot may cite a pinned schema description without introducing a dependency from Capability to Data. Reuse the dated principal example to test the distinction between operational and historical representations. Give collection membership, observation granularity, identifier authority and currency association explicit treatment where a data specification can supply them.
