# Step 13.2 Core acceptance

**PASS, 2026-11-30.** The project owner explicitly accepted ADR 0010 and confirmed the permanent domain and Semantic Versioning conventions before implementation. See the [decision](../adr/0010-capability-centric-metamodel.md) and the [Core model, term inventory and limitations](../semantic-metamodel-core.md).

## Verification record

The root reactor builds the ontology JAR and engine. The foundational baseline was rerun before modifying either module. All four existing Step 13.1 documents were untracked at the start. The architecture and ADR received the approved updates.

| Clean reactor run | Executed | Failed | Errors | Skipped | Result |
|---|---:|---:|---:|---:|---|
| Before implementation | 442 | 0 | 0 | 0 | PASS |
| Initial integration | 446 | 2 | 1 | 0 | FAIL |
| After corrections | 446 | 0 | 0 | 0 | PASS |

The initial run caught an over-escaped IRI pattern in the profile and the previous semantic-union graph count in a JAR test. Fixing the pattern removed both the unexpected positive-fixture violations and the extra negative-fixture finding. Four new JUnit tests cover standalone aliases, historical revisions, targeted negative constraints, and separate external declaration lookup. All existing test cases still execute.

Commands from the repository root, using the installed Java 27 JDK:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-27.0.1.0.2"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$lib"
git diff --check
git diff --exit-code HEAD -- ontology/karabakom-ontology/src/main/resources/external
```

Here `$lib` was an absolute temporary directory containing the runtime JARs. After adding the packaged engine JAR, an independent smoke driver compiled with `javac -cp 'lib/*' PackagedCore.java` and ran with `java -cp '.;lib/*' PackagedCore` from its temporary directory. It required JAR URLs for the Core document, catalog and profile, loaded each Core alias independently, opened the complete composition and validated a named synthetic resource. A rejecting proxy selector guarded the JVM workload. The driver passed. This verifies local resolution through these entry points, within the engine's trusted-classloader boundary.

## Acceptance matrix

| Requirement | Evidence | Result |
|---|---|---|
| Owner authorization and stable metadata | Accepted ADR, approved Core namespace, unversioned terms, development version and Apache-2.0 metadata | PASS |
| Core only, independent closure | 115 triples, five classes, thirteen properties and ten vocabulary members in one document with zero imports | PASS |
| Persistent and revision identity, lifecycle | Two distinct named revisions share a persistent IRI and label. At the boundary instant only the successor is eligible under the fixture's interval policy. | PASS |
| Exact intended term interpretation | xsd:anyURI citation, explicit kind, object-property declaration verified through engine SPARQL after opening the root. Standalone fixture contains no target resource node. | PASS |
| Logical scope | No asserted sameAs, class or property equivalences. Existing reasoning and exploration regressions pass. | PASS |
| Targeted validation | Four typed focus nodes in the positive fixture. Ten defective descriptions yield the expected focus and constraint component. | PASS |
| Offline catalog and packaging | Both aliases for root and Core resolve. Isolated local JAR test and actual Maven-packaged consumer pass. | PASS |
| Source classification and graph roles | New Core family uses existing ONTOLOGY role and exact catalog/path rule. Vendor families, supplementary graphs and document provenance retain their existing semantics. | PASS |
| Foundational regressions and Core tests | Final clean reactor ran 442 existing and four new tests | PASS |
| Scope, integration and documentation | Catalog, root, shapes and model guide agree. External artifact diff empty. No dependency, public API signature, subsequent module or registry implementation changes. | PASS |

## Inventory delta

| Quantity | Before | After |
|---|---:|---:|
| Catalog aliases | 390 | 392 |
| Ontology documents | 195 | 196 |
| Ontology families | 6 | 7 |
| Named graphs | 9 | 10 |
| Stored quads | 164101 | 164217 |
| Ontology union | 155134 | 155250 |
| Semantic union | 155680 | 155796 |
| All-graph union | 163998 | 164114 |

Each union gains exactly 115 Core triples and one root import. The root's updated comment replaces one triple. The Core graph follows the existing family naming convention. The three BIAN supplementary graphs keep their roles and original contents.

## Change inventory and next decision

Created the Core ontology, separate Core shape set, history and invalid RDF fixtures, CoreModelIntegrationTest, model guide and this record. Updated the root ontology, catalog-v001.xml, sources.json, ontology module README, ADR 0010, architecture and SHACL documentation. The sole production Java change admits the standard sh:lessThan predicate in ShapeProfile. Existing fixed-inventory regressions were updated in SemanticEngineAcceptanceTest, OntologyCatalogIntegrationTest, ConceptExplorerIntegrationTest, KnowledgeGraphIntegrationTest, ExternalOntologyDependenciesTest, OntologyLoaderIntegrationTest, OntologyResolverIntegrationTest, OntologyResourceLoaderIntegrationTest, SparqlQueryIntegrationTest and ReasoningIntegrationTest.

History retention, current-state selection, release manifests and registry publication policy require separate implementation and evidence. A conformant isolated description alone establishes neither historical immutability nor eligibility. For Step 13.3, review an application and an agent example that each reuse Core identity and revision metadata, and test Asset's standalone import closure before adding any provider-role semantics.
