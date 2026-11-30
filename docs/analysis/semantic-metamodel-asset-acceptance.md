# Step 13.3 acceptance report

## 1. Executive summary

**PASS.** The offline composition now includes a 39-triple Asset ontology. Both applications and agents use Core identity and history. All 450 tests passed on Temurin 27, and an independent process opened the packaged runtime with network access rejected.

## 2. Initial repository state

The working tree was clean on main at f1dc9b5, tracking origin/main. This checkout already contained the accepted architecture, namespace decision and Core implementation. The earlier migration report describes the working tree at an earlier commit. The baseline here used the files present on disk.

## 3. Baseline verification

The clean reactor ran 446 tests with zero failures, errors or skips. Existing acceptance and integration assertions matched the accepted root, graph, catalog and union inventories. Verification captured SHA-256 hashes and paths under ontologies, catalog, shapes and external before implementation.

## 4. Ontology metadata

Turtle document `ontologies/metamodel/karabakom-asset.ttl` declares `https://karabakom.org/karabakom/ontology/asset/` as its ontology IRI and term namespace. Version IRI appends `0.1.0-SNAPSHOT/`. Version info, English label, description and Apache-2.0 license follow Core. Preferred prefix is `kasset`.

## 5. Native class inventory

DigitalAsset, SoftwareSystem, Application, SoftwareService, AIAgent and ProviderRole. Each has an English label and definition. ProviderRole describes participation. The other five classify identities.

## 6. Native property inventory

hasComponent, dependsOnAsset and hasProviderRole are direct object properties with stable Asset namespace IRIs. Local profile constraints check their subjects and values. The [Asset reference](../semantic-metamodel-asset.md) gives definitions and temporal semantics for each.

## 7. Class hierarchy

DigitalAsset specializes Core SemanticResource. SoftwareSystem specializes DigitalAsset. Application, SoftwareService and AIAgent specialize SoftwareSystem and admit overlapping classifications. ProviderRole has no asserted superclass.

## 8. Core reuse

Core supplies the version owner, identifier, supersession, lifecycle and qualified citation vocabulary. Its ontology and profile are byte-identical to the baseline.

## 9. Identity and revision

A persistent IRI identifies the asset across revisions. Core ResourceVersion plus property-based shape targeting supports revision-specific declarations without an AssetVersion class. Historical immutability requires persistence guarantees.

## 10. Provider roles

The optional link runs from the revision to an identified role declaration. Validation requires one incoming revision declaration per role. A future offering can cite a role and recover both the declaring revision and the stable provider.

## 11. Components and dependencies

Both links target stable asset identities. Membership describes a direct constituent in that revision. Dependency records direct reliance. Reverse lookup uses SPARQL. Neither relation commits the target to a capability, binding or access decision.

## 12. External reuse

The approved register distinguishes OMG Commons scheme classifiers, FIBO financial relations and independent BIAN architectural concepts from deployed software identities. Asset defines its own vocabulary. Financial citations remain available through Core. Formal domain mappings are deferred.

## 13. SHACL selection and focus

Validation explicitly combines the 99-triple Core and 35-triple Asset profiles over the fixture plus the local ontology closure. Class targeting follows subclass paths. Property-use targeting catches malformed declarations even when the revision type is missing. The existing admission profile accepts the inverse path and local SPARQL test. Positive focus includes three digital identities, three revisions, two declaration subjects and two provider roles. The two declaration subjects are also revisions.

## 14. Fixture coverage

The banking history includes a retired and an active revision of one application, a service with no role, and a draft agent also classified as an application. SPARQL checks distinguish its dependency from the banking component. OWL Micro classifies all three identities as software systems. The negative fixture checks the exact multiset of results below. Local names are in `urn:fixture:asset:`. Component names omit the SHACL namespace and the suffix `ConstraintComponent`.

| Focus | Constraint | Defect |
|---|---|---|
| Sole anonymous application | NodeKind twice | Core and Asset both require an IRI |
| self | SPARQL | Owner used as its own component |
| component | Class | Component lacks a digital asset type |
| provider | Class | Role points to the application |
| orphan | MinCount | Core revision lacks its owner |
| untyped | Class | Dependency subject lacks revision type |
| detached | MinCount | Provider role lacks its declaring revision |
| wrongOwner | Class | Declaration describes a generic Core identity without an Asset classification |

## 15. Import closure

Asset imports exactly the development version of Core. Either Asset alias loads two documents and 154 triples. Core alone loads one document and 115 triples. Root loads 197 documents with zero unresolved imports.

## 16. Catalog and Named Graphs

Two exact aliases map to one local document. The manifest adds one ONTOLOGY family, karabakom-asset. The provenance index associates the requested version with its exact local path and configured graph. Root adds one import. The three BIAN supplementary graphs retain their roles. Shapes and fixtures are outside the ontology union.

## 17. Created and modified files

- `docs/analysis/semantic-metamodel-asset-acceptance.md`
- `docs/semantic-metamodel-asset.md`
- `docs/semantic-metamodel.md`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/SemanticEngineAcceptanceTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/catalog/OntologyCatalogIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/AssetModelIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ExternalOntologyDependenciesTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResolverIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResourceLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/query/SparqlQueryIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/reasoning/ReasoningIntegrationTest.java`
- `libraries/karabakom-engine/src/test/resources/asset/banking.ttl`
- `libraries/karabakom-engine/src/test/resources/asset/invalid.ttl`
- `ontology/karabakom-ontology/src/main/resources/catalog/catalog-v001.xml`
- `ontology/karabakom-ontology/src/main/resources/catalog/sources.json`
- `ontology/karabakom-ontology/src/main/resources/ontologies/karabakom.ttl`
- `ontology/karabakom-ontology/src/main/resources/ontologies/metamodel/karabakom-asset.ttl`
- `ontology/karabakom-ontology/src/main/resources/shapes/karabakom-asset-shapes.ttl`

## 18. External artifact integrity

The pre/post path and SHA-256 comparison matched every one of 228 files. The sorted relative-path manifest digest is `ae9f0073b6df482bbb38f18c5124b0f4078bb4f1e27bb0e69acd7b53bedb04bf`, matching Step 13.2.1. Among existing native catalog, shape and ontology resources, only the root, source manifest and root catalog changed.

## 19. Executed verification commands

With JAVA_HOME set to the installed temurin-27.0.1.0.2 and its bin directory first on PATH, verification used:

```powershell
git status -sb
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$env:TEMP/karabakom-asset-smoke/lib"
javac -cp 'lib/*' PackagedAsset.java
java -cp '.;lib/*' PackagedAsset
git diff --check
```

The last Java commands ran in a temporary directory with the newly packaged project JARs and runtime dependencies. The probe checked jar URLs for the catalog, native documents and profiles, resolved aliases, loaded Core, Asset and root, opened the default engine and validated an application under both profiles. A rejecting ProxySelector observed no remote access. Separate Jena parses measured both shape graphs. PowerShell Get-FileHash and Compare-Object checked file integrity.

## 20. Test counts

Baseline 446/446. The first integrated run found two stale inventory expectations. The new family adds one RDF read to construction (200) and one more to the independent comparison load (397 cumulative). Eight ontology graphs plus the assertions graph yield nine semantic-scope graphs. The corrected clean run passed 450/450 with zero errors, failures or skips.

## 21. Before and after

| Inventory | Before | After |
|---|---:|---:|
| Documents | 196 | 197 |
| Catalog mappings | 392 | 394 |
| Named graphs | 10 | 11 |
| Ontology families | 7 | 8 |
| Ontology union triples | 155,250 | 155,290 |
| Stored quads | 164,217 | 164,257 |
| Core ontology / profile | 115 / 99 | 115 / 99 |
| Asset ontology / profile | absent | 39 / 35 |
| External files | 228 | 228 |

The 40 additional union triples comprise seven Asset header statements, 23 class statements, nine property statements and one root import.

## 22. Acceptance matrix

| Area | Evidence | Decision |
|---|---|---|
| Metadata, namespace and isolation | Stable .org names, exact vocabulary, pinned Core import, standalone closures | PASS |
| Common identity, history and contextual roles | One history mechanism, optional role, positive agent/application overlap | PASS |
| Limited inference | Exact native inventory, OWL Micro and SPARQL checks for classification and absent cross-module entailments | PASS |
| Structural validation | Combined profiles, meaningful targets and exact negative results | PASS |
| Offline root, provenance and packaged loading | Root integration, classloader-isolated graph test, Maven JAR probe and rejecting proxy | PASS |
| Regression and integrity | 446 prior tests plus four Asset tests, exact inventories, external checksum comparison | PASS |
| Scope and documentation | Model reference and architecture update, existing production Java and dependency set preserved | PASS |

## 23. Limitations and deferred decisions

The checks establish conformance of a selected graph. They cannot prove complete inventory, historical retention, present availability, authority, permission or publication eligibility. Direct target identities do not select dependency revisions. An omitted relationship remains unknown. Namespace control remains a gate for the first public immutable release.

## 24. Decision

**PASS for Step 13.3.** Changes are in the working tree. No commit or push was performed.

## 25. Recommendations for Step 13.4

Specify how an offering revision refers to a provider declaration and pins the contract it supports. Test one provider with multiple offerings and two providers for the same outcome. Keep offering lifecycle and compatibility checks separate from asset classification and preserve the approved Capability import row.
