# Step 13.5 native Data acceptance

## 1. Executive summary

The Data module describes repeatable logical observations and their revision-owned information elements. A dataset revision names one exact schema revision. The synthetic banking tests distinguish operational principal, historical closing principal and exposure without storing loan records.

## 2. Baseline

The main working tree included tracked and untracked accepted Step 13.3 and 13.4 work. The baseline used that entire checkout. Before edits, verification captured 228 external paths and SHA-256 digests and ten existing native catalog, shape and ontology files. The clean reactor passed 457 tests on Temurin 27.0.1.0.2 with zero failures, errors or skips.

## 3. Architectural decisions

The [Data design](../semantic-metamodel-data.md) was recorded before the ontology was implemented. The module reuses Core identity, revisions, lifecycle and qualified citations, Asset DigitalAsset and ADR 0012's ownership principle. [ADR 0013](../adr/0013-observation-granularity.md) records the consequential decision to repeat the observation as a whole and scope multiplicity to one occurrence. Directional contract slots and observation elements have different validation requirements. Neither module imports the other.

## 4. Classes and properties

Dataset specializes Asset DigitalAsset. DataSchema specializes Core SemanticResource. DataElement identifies an observation member belonging to a single schema revision. The ten object properties are describedBySchemaRevision, hasElement, observedSubject, observationGrain, temporalBasis, elementRole, identifierScheme, namingAuthority, fixedUnit and qualifiesElement. Three datatype properties describe logicalDatatype, minimumOccurrences and maximumOccurrences. Definitions, subject scopes, value kinds and validation bounds appear in the model reference. No relationship, representation or granularity class hierarchy was needed.

## 5. Identity and revision

Dataset and schema identities have independent histories. An element IRI names its definition in exactly one schema revision. A successor schema takes new element IRIs even when it retains labels and meanings. Core effective dates concern description validity. Observation dates concern the information described.

## 6. Schema commitments

archive1 describes its structure through close1. archive2 supersedes archive1 and explicitly pins close2. The new revision requires a ledger identifier under its own naming authority. The original schema lacks that element and the earlier dataset revision retains its original pin.

## 7. Capability integration

The separate contract-citation overlay extends the accepted closing1Amount parameter with a Core SemanticReference. Its xsd:anyURI literal names close1Principal with intended kind NAMED_INDIVIDUAL. The target is explicitly a named individual owned by close1. A joint query resolves the original element in a graph containing the successor. Citing archiveSchema alone would leave revision selection open. The example supplies no mapping or compatibility entailment.

## 8. Banking scenarios

| Scenario | Evidence in the banking descriptions |
|---|---|
| A. Operational principal | Live schema describes the loan key, principal, currency and observation date with an operational temporal basis. |
| B. Historical principal | Archive schema describes one loan at close with its closing date. |
| C. Exposure | The risk schema separately identifies principal, interest, fees and exposure. The exposure and principal amount descriptions share label and decimal datatype and retain distinct roles under OWL Micro. |
| D. Repetition | Whole observations repeat. Loan key, date and currency each qualify the scalar principal in the same observation. Optional repeated domain codes are independent members of an exposure observation. |
| E. Schema evolution | New required ledger member and separate issuer appear on the successor. The SPARQL regression checks both old and new commitments. |
| F. Contract citation | The original parameter and historical element resolve together with both modules' asserted data and all four profiles. |

## 9. External references

Each Data citation was resolved through its declared version alias. The test parsed that packaged source document and checked its stable ontology, version IRI and the referenced entity declaration.

| Role | Exact term | Kind | Bundled release |
|---|---|---|---|
| Financial relationship | https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasLoanBalance | Object property | 2026Q3 |
| Functional context of domain codes | https://example.org/independent-banking/vocab/ServiceDomain | Class | Independent BIAN 0.3.0 |
| Interpretation of the identifier scheme | https://www.omg.org/spec/Commons/Identifiers/IdentificationScheme | Class | Commons 1.3, version IRI dated 20221101 |

A decimal amount contributes the value role in the cited FIBO relationship; the loan, observation time and currency supply context. The BIAN reference concerns banking responsibility. OMG supplies the scheme concept. No vendor ontology is imported into the native Data closure.

## 10. SHACL results

The Data fixture conforms under Core, Asset and Data. Its typed populations include three datasets, three schemas, eight Core revisions, 21 elements and three external citations. The joint contract graph also conforms when Capability and its profile are included. Incoming revision paths target empty revisions through their identified owners. Subject and object targets check partial declarations. The combined negative graph yields exactly 21 findings. Below, focus names use the data fixture namespace. Component names omit the SHACL ConstraintComponent suffix.

| Focus | Components | Reason |
|---|---|---|
| emptyData | Node | Incoming dataset revision has no pin |
| emptySchema | Node, Class, MinCount four times | Incoming schema revision lacks its structure. A bad pin also uses the schema identity as a revision lacking owner, subject, grain and elements. |
| badData, identityPin | Node and Class respectively | Dataset history contains a pin to an identity |
| live1Currency | SPARQL | Cross-revision qualification |
| close1Loan | MaxCount, SPARQL | Two owners and a qualifier target outside one owner's observation |
| risk1Domains | HasValue | A repeatable member attempts to act as a scalar qualifier |
| orphan | MinCount, Node, Or | Missing owner, relative datatype IRI and reversed bounds |
| untyped | Class, MinCount, MinInclusive | Missing type and owner, negative minimum |
| ledgerKeys | MaxCount | Ambiguous naming authority |
| badCitation | Node | Relative term IRI in Core reference |

## 11. SPARQL inspection

The [model reference](../semantic-metamodel-data.md) includes queries for archived observation members and exact parameter citations. The automated inspection retrieves exactly close1Loan, close1Currency and close1Date as qualifiers of close1Principal for archive1. A separate query resolves the contract citation and checks the successor does not own that element.

## 12. Import topology

Both aliases for https://karabakom.org/karabakom/ontology/data/ resolve to the native Data Turtle document. The development version appends 0.1.0-SNAPSHOT/. Direct imports are the versioned Core and Asset only. Both standalone loads yield exactly those three ontology identities and 212 triples.

## 13. Catalog, classification and provenance

The root adds one versioned import. The catalog adds two aliases and the manifest adds one exact source path, ontologies/metamodel/karabakom-data.ttl. The provenance regression locates the requested version IRI, source path, ONTOLOGY role and urn:karabakom:graph:ontology:karabakom-data containing 58 triples. Profiles and fixtures are outside the persisted ontology union.

## 14. Packaged offline verification

The classloader-isolated resource JAR regression builds the aggregate graph and loads Data by each alias. An independent Maven-package probe requires jar URLs for each native document and profile, the catalog and manifest. It checks all native aliases and standalone closure sizes, counts the individual packaged inventories and opens the full root. A rejecting ProxySelector fails on attempted network use.

Verification commands included:

```powershell
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$env:TEMP/kdata135/lib"
javac -cp 'lib/*' PackagedData.java
java -cp '.;lib/*' PackagedData
git diff --check
```

The final Java commands use a temporary working directory and freshly built project JARs alongside runtime dependencies. They require no repository resource directories on the classpath.

## 15. Test counts

Baseline 457/457. Final clean reactor 464/464, including seven dedicated Data integration tests and additional Data assertions in existing graph tests. Failures, errors and skips all zero.

## 16. Before and after

| Measure | Accepted baseline | Step 13.5 |
|---|---:|---:|
| Documents | 198 | 199 |
| Catalog mappings | 396 | 398 |
| Named graphs | 12 | 13 |
| Ontology families | 9 | 10 |
| Ontology union triples | 155,422 | 155,481 |
| Stored quads | 164,389 | 164,448 |
| Core ontology / shape triples | 115 / 99 | 115 / 99 |
| Asset ontology / shape triples | 39 / 35 | 39 / 35 |
| Capability ontology / shape triples | 131 / 202 | 131 / 202 |
| Data ontology / shape triples | absent | 58 / 135 |

The 59 additional union triples and stored quads consist of the 58 Data statements plus the root import. Jena parsed the shape triples separately. One more document read occurs during graph construction and one more during independent aggregate comparison.

## 17. Integrity

All 228 external relative paths and per-file SHA-256 digests matched. The canonical manifest SHA-256 is ae9f0073b6df482bbb38f18c5124b0f4078bb4f1e27bb0e69acd7b53bedb04bf. Only the root ontology, root catalog and source manifest changed among the ten pre-existing native resources checked.

| Protected file | SHA-256 before and after |
|---|---|
| karabakom-asset.ttl | `fd78250c0c844e341e266c09f49b99df7bdaf594b0027be389daf360bd72c601` |
| karabakom-capability.ttl | `10c932c5b2e29114256d93d7a9c1215108f2eaa50a9a5015c271f395b6561bcc` |
| karabakom-core.ttl | `4b7609ddcd0610de5311897dbe2bdaf8d4fa50732b8c0534e5db82efb2660dc6` |
| karabakom-asset-shapes.ttl | `1ce14178e857c071513802647f2cd2453cf71d2ca2c3266f06129dbe38af92e5` |
| karabakom-capability-shapes.ttl | `205a6e8d6009a5bccc2bfd24b0d6a8afbce57fe4dc30aa6eeb3437e8f07f540f` |
| karabakom-core-shapes.ttl | `0f458fa3acdf60ab69224597f644779c62040ebc3613f6af4022f87ea107aa99` |

## 18. Files created and modified

* Created karabakom-data.ttl, karabakom-data-shapes.ttl, DataModelIntegrationTest.java and the data/banking.ttl, data/invalid.ttl and data/contract-citation.ttl test resources.
* Created the Data reference, ADR 0013 and this report. Updated semantic-metamodel.md.
* Updated catalog/catalog-v001.xml, catalog/sources.json and ontologies/karabakom.ttl.
* Updated exact aggregate expectations in SemanticEngineAcceptanceTest, OntologyCatalogIntegrationTest, ConceptExplorerIntegrationTest, KnowledgeGraphIntegrationTest, ExternalOntologyDependenciesTest, OntologyLoaderIntegrationTest, OntologyResolverIntegrationTest, OntologyResourceLoaderIntegrationTest, SparqlQueryIntegrationTest and ReasoningIntegrationTest. Graph tests also verify Data provenance and native aliases in an isolated JAR.

## 19. Known limitations

One schema revision describes one observation grain. Independent repeated members are supported, while explicit qualifiers require scalar endpoints. Nested repeating groups, key uniqueness across observations, payload validation, arithmetic checks and time-series freshness are outside this profile. Missing maximum leaves the upper bound unspecified. SHACL checks the selected snapshot. Durable historical retention and publication policy require a future registry. Semantic citations do not establish alignment, authority or discoverability.

## 20. Acceptance matrix

| Area | Evidence | Decision |
|---|---|---|
| Architecture and identity | Documented design, exact native closure, class hierarchy and revision-owned members | PASS |
| Pins and evolution | Two historical dataset pins and a parameter reference retaining its original target | PASS |
| Banking structure and meaning | Three datasets, per-observation currency/date association, issuer-qualified keys and distinct principal/exposure roles | PASS |
| Validation | Three-profile and four-profile positive graphs, exact negative findings including empty histories | PASS |
| External semantics | Three exact local declarations and source versions verified | PASS |
| Offline packaging and graph roles | Both Data aliases, isolated JAR, Maven-built runtime, exact family and provenance | PASS |
| Regression and integrity | Full clean suite, six protected file hashes and 228 external path/digest comparisons | PASS |
| Scope | Native resources, tests and documentation. Production Java and dependency declarations preserved | PASS |

## 21. Final decision

**PASS for Step 13.5.** Changes remain in the working tree.

## 22. Recommendations for Step 13.6

For Interface, use a binding example that identifies the exact offering and contract revisions it implements. Inspect how one logical observation is carried at a technical interface while preserving loan, amount, currency and date associations. Keep wire-field correspondence separate from the logical Data schema and preserve the approved Interface import row.
