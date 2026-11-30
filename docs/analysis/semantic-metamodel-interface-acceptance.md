# Step 13.6 acceptance

## 1. Executive summary

**PASS.** The clean Temurin 27 reactor passed 470 tests, including six new Interface integration tests. Three synthetic bindings expose the same historical principal commitment. A separate batch binding groups four technical fields within one observation. Packaged runtime verification passed offline.

## 2. Initial repository state

The working tree on main at 9335157 was clean and contained the previously accepted implementation. This differed from the earlier description of uncommitted work. There was no discrepancy in the tested baseline. Inspection included the module documents, profiles, catalog, manifest, banking fixtures, engine tests, foundation decisions and ADRs 0010 through 0013.

## 3. Baseline verification

Before implementation the clean engine reactor passed 464 tests with zero failures, errors or skips. Jena independently parsed the four native ontologies and profiles. Verification captured 228 relative external paths and SHA-256 digests, plus twelve existing native resource paths and digests.

## 4. Ontology metadata

The Apache-2.0 Turtle module uses kif for https://karabakom.org/karabakom/ontology/interface/. Its version IRI appends 0.1.0-SNAPSHOT/. The document supplies English metadata, labels, definitions and version info. Class and property names use the stable term namespace.

## 5. Native classes

`TechnicalInterface`, `InterfaceOperation`, `Endpoint`, `InterfaceSpecification`, `ProtocolBinding`, `ParameterCorrespondence`, `ObservationContainer`, `ProtocolKind`, `InteractionMode`, `ParameterLocation`.

## 6. Native properties

* Interface declarations use `hasOperation`.
* Operation declarations use `operationIdentifier`, `usesEndpoint`, `specifiedBy`, `protocol`, `protocolVersion`, `httpMethod`, `routeTemplate`, `advertisedSkill`, `inputMediaType`, `outputMediaType`.
* Endpoint declarations use `accessLocation`, `transport`.
* Specification declarations use `artifactLocation`, `artifactKind`, `dialectVersion`, `artifactDigest`.
* Binding declarations use `exposesOfferingRevision`, `implementsContractRevision`, `usesOperation`, `interactionMode`, `hasCorrespondence`, `hasContainer`, `unsupportedSlot`.
* Correspondence declarations use `contractSlot`, `withinContainer`.
* Selector declarations use `location`, `selector`, `selectorNotation`.

The [model reference](../semantic-metamodel-interface.md) defines each property, its value kind, revision scope and structural count.

## 7. Controlled vocabularies

* ProtocolKind admits `REST`, `MCP`, `A2A`.
* InteractionMode admits `REQUEST_RESPONSE`, `TASK`, `STREAM`, `UNKNOWN`.
* ParameterLocation admits `PATH`, `QUERY`, `ARGUMENT`, `RESULT`, `MESSAGE_INPUT`, `MESSAGE_OUTPUT`.

## 8. Interface identity

A TechnicalInterface is a Core SemanticResource with an identity independent of routes and endpoint locations. Core revisions describe the operations it exposes. A binding reaches the existing asset identity through its offering, the offering's provider declaration and the declaring asset revision.

## 9. Operation ownership

Each identified InterfaceOperation belongs to exactly one interface revision. Changing that revision gives the operation a fresh IRI. The operation identifier belongs to the artifact's technical vocabulary. The REST successor illustrates a changed operation identifier and endpoint while preserving the old operation.

## 10. Endpoints and specifications

An endpoint description separates location from transport and route. The operation pins it and a Core revision of an InterfaceSpecification. The artifact has a location, kind, dialect version and Core document revision identifier. The optional SHA-256 declaration is checked for lexical form. Verification did not download or authenticate specification contents.

## 11. Binding revision semantics

A ProtocolBinding identifies a technical exposure. Separate bindings and revisions may cite the same offering and contract. Binding revisions own their correspondences and containers. The precise operation supplies the endpoint, artifact revision and access convention. [ADR 0014](../adr/0014-binding-revisions-and-technical-selectors.md) records these ownership choices.

## 12. Offering and contract pins

The binding must pin a revision of CapabilityOffering and a revision of CapabilityContract. The offering's commitsToContractRevision must equal the binding's implementsContractRevision. rest1Binding retains historyOffering1 and closing1. rest2Binding explicitly pins historyOffering2 and closing2. The mismatch fixture fails even though the substituted offering revision is otherwise structurally valid.

## 13. REST, MCP and A2A fixtures

REST identifies method, route, operation, endpoint, specification and path/query/result correspondences. MCP uses different tool and argument names for the same outcome and commitments. A2A distinguishes a skill advertisement from the message interaction and declares a draft agent provider via the accepted offering chain. It leaves field correspondence partial. Each profile uses synthetic protocol and dialect versions. None of the examples constitutes standards qualification.

## 14. Interaction modes

Synchronous request/response, deferred task, streamed updates and unknown interaction are explicit controlled choices. A binding can declare several modes. The agent example declares task and stream; a SPARQL projection returns both for its one binding identity.

## 15. Technical parameter correspondence

A correspondence owns one descriptive selector and cites one revision-owned semantic slot. Its direction follows the actual Capability slot and must agree with the selected technical location. The validator checks slot membership in the pinned contract. Many correspondences may describe the same slot. An explicit unsupportedSlot differs from omitted correspondence and cannot simultaneously be represented.

## 16. Grouping and optional Data join

The synthetic batch contract promises one collection slot. Four representations select loan identifier, amount, currency and observation date within one repeated technical container. Group ownership and location must agree with the correspondence. The optional overlay cites the historical schema revision and four original Data elements through qualified Core named-individual references. The joint query resolves all four fields and the accepted closing1Amount citation while the successor schema is present. No Data import or selector evaluator is needed.

## 17. Profile and focus coverage

The standalone positive validation explicitly combines Core, Asset, Capability and Interface profiles over the asserted closure and descriptions. The joint example additionally includes Data and its shapes. Focus populations include three stable interfaces, four binding identities, three specification identities, four interface revisions, four artifact revisions, five binding revisions, five operations, four endpoints, twenty correspondences and one container. Targets overlap. Identity shapes inspect incoming revisions; property targets inspect untyped declarations and pin targets. The existing validator admitted the profile without production changes.

## 18. Positive and negative fixtures

bindings.ttl extends the accepted Capability banking history. observations.ttl supplies the optional Data references. Each case in invalid.ttl makes one controlled edit to a fresh positive graph. Tests assert the complete multiset of focus/component pairs, including nested history findings. The exact expectations below omit fixture namespaces and the ConstraintComponent suffix.

| Defective edit | Expected findings |
|---|---|
| missingOffering | `rest1Binding/MinCount`, `restBinding/Node` |
| stableOffer | `rest1Binding/Class`, `rest1Binding/SPARQL`, `restBinding/Node`, `historicalPrincipal/Class`, `historicalPrincipal/MinCount` |
| stableContract | `agent1Binding/Class`, `agent1Binding/SPARQL`, `agent1Binding/SPARQL`, `agentBinding/Node`, `history/Class`, `history/MinCount` |
| mismatch | `rest2Binding/SPARQL`, `restBinding/Node` |
| twoOperationOwners | `rest1Op/MaxCount` |
| badDigest | `rest1Doc/Pattern`, `restDoc/Node` |
| badLocation | `tool1Endpoint/Node` |
| badProtocol | `tool1Op/In` |
| badMode | `agent1Binding/In`, `agentBinding/Node` |
| otherSlot | `rest1Amount/SPARQL` |
| reversedDirection | `rest1Loan/Or` |
| twoBindings | `rest1Amount/MaxCount` |
| wrongGroup | `rest1Amount/SPARQL` |
| differentRegion | `rowLoan/SPARQL`, `rowAmount/SPARQL`, `rowCurrency/SPARQL`, `rowDate/SPARQL` |
| untypedEndpoint | `partial/Class`, `partial/MinCount` |
| contradiction | `rest1Binding/SPARQL`, `restBinding/Node` |

## 19. Import closure

Both aliases load exactly Interface, Capability, Asset and Core, totaling 452 triples. Only the versioned Core and Capability are direct imports. Data and the vendor distributions remain outside this closure. The packaged probe also verifies standalone Core (one document), Asset (two), Capability (three) and Data (three).

## 20. Catalog and named graphs

The root imports the versioned Interface IRI. Two exact aliases map to ontologies/metamodel/karabakom-interface.ttl. The provenance regression checks the versioned document, resource path, ONTOLOGY role, family graph urn:karabakom:graph:ontology:karabakom-interface and its exact size. Shapes and examples remain outside the persisted ontology union. Root loads with zero unresolved imports and zero observed network attempts.

## 21. Files created and modified

- `docs/adr/0014-binding-revisions-and-technical-selectors.md`
- `docs/analysis/semantic-metamodel-interface-acceptance.md`
- `docs/semantic-metamodel-interface.md`
- `docs/semantic-metamodel.md`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/SemanticEngineAcceptanceTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/catalog/OntologyCatalogIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ExternalOntologyDependenciesTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/InterfaceModelIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResolverIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResourceLoaderIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/query/SparqlQueryIntegrationTest.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/reasoning/ReasoningIntegrationTest.java`
- `libraries/karabakom-engine/src/test/resources/interface/bindings.ttl`
- `libraries/karabakom-engine/src/test/resources/interface/invalid.ttl`
- `libraries/karabakom-engine/src/test/resources/interface/observations.ttl`
- `ontology/karabakom-ontology/src/main/resources/catalog/catalog-v001.xml`
- `ontology/karabakom-ontology/src/main/resources/catalog/sources.json`
- `ontology/karabakom-ontology/src/main/resources/ontologies/karabakom.ttl`
- `ontology/karabakom-ontology/src/main/resources/ontologies/metamodel/karabakom-interface.ttl`
- `ontology/karabakom-ontology/src/main/resources/shapes/karabakom-interface-shapes.ttl`

## 22. Artifact integrity

All 228 relative external paths and individual SHA-256 digests matched. The canonical sorted manifest digest is ae9f0073b6df482bbb38f18c5124b0f4078bb4f1e27bb0e69acd7b53bedb04bf. Only the composition root, root catalog and source manifest changed among existing native resources. The eight protected hashes were identical before and after.

| Native file | SHA-256 |
|---|---|
| karabakom-asset.ttl | `fd78250c0c844e341e266c09f49b99df7bdaf594b0027be389daf360bd72c601` |
| karabakom-capability.ttl | `10c932c5b2e29114256d93d7a9c1215108f2eaa50a9a5015c271f395b6561bcc` |
| karabakom-core.ttl | `4b7609ddcd0610de5311897dbe2bdaf8d4fa50732b8c0534e5db82efb2660dc6` |
| karabakom-data.ttl | `2139db1172200b44485ab762828e15280c9ac5772390bc76e277544416c35e8c` |
| karabakom-asset-shapes.ttl | `1ce14178e857c071513802647f2cd2453cf71d2ca2c3266f06129dbe38af92e5` |
| karabakom-capability-shapes.ttl | `205a6e8d6009a5bccc2bfd24b0d6a8afbce57fe4dc30aa6eeb3437e8f07f540f` |
| karabakom-core-shapes.ttl | `0f458fa3acdf60ab69224597f644779c62040ebc3613f6af4022f87ea107aa99` |
| karabakom-data-shapes.ttl | `a46a5a795fd5dfbf27e5ad52b847125cd1606bb547a6f0bc6bf06012f920cc3f` |

## 23. Verification commands

Used the installed Temurin 27.0.1.0.2 JDK with its bin directory first on PATH. The clean command ran before and after implementation.

```powershell
git status -sb
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$env:TEMP/kif136/lib"
javac -cp 'lib/*' PackagedInterface.java
java -cp '.;lib/*' PackagedInterface
git diff --check
```

The temporary verification driver ran separately from the checkout with newly packaged project JARs and runtime dependencies. It required jar URLs for the native resources and catalog, parsed all native inventories, loaded both aliases for each module and opened the full composition under a rejecting ProxySelector. A permanent classloader-isolated graph regression also loads both Interface aliases. Separate SHA-256 manifest comparisons checked file integrity.

## 24. Test counts

Baseline 464/464. Final clean reactor 470/470. Failures, errors and skips all zero. The sixteen negative cases are assertions within one of the six new test methods.

## 25. Inventory

| Measure | Before | After |
|---|---:|---:|
| Documents | 199 | 200 |
| Catalog mappings | 398 | 400 |
| Named graphs | 13 | 14 |
| Ontology families | 10 | 11 |
| Ontology union triples | 155,481 | 155,649 |
| Stored quads | 164,448 | 164,616 |
| Core ontology / profile | 115 / 99 | 115 / 99 |
| Asset ontology / profile | 39 / 35 | 39 / 35 |
| Capability ontology / profile | 131 / 202 | 131 / 202 |
| Data ontology / profile | 58 / 135 | 58 / 135 |
| Interface ontology / profile | absent | 167 / 349 |

The measured delta in union triples and stored quads is 168 each. Interface contributes 167 statements and the root adds one import. The additional family adds one RDF read during graph construction and one during the independent aggregate comparison.

## 26. Acceptance matrix

| Area | Evidence | Decision |
|---|---|---|
| Namespace, metadata, exact vocabulary and import topology | Alias and inventory checks, four-document closure | PASS |
| Stable identities, operation ownership and exact commitments | History examples, owned operation and slot checks, mismatched offering rejected | PASS |
| Common protocol model and independent modes | REST, MCP, A2A descriptions, distinct names, A2A task/stream with partial coverage | PASS |
| Direction, grouping and explicit unsupported state | Location checks, slot ownership, shared collection projection, sixteen negative cases | PASS |
| Data independence and historical identity | Optional five-profile validation and exact original-element citation joins | PASS |
| Reasoning, SPARQL and Concept Explorer | Subclass classification, distinct technical identities, four protocol/mode rows and scoped field inspection | PASS |
| Offline packaging, provenance and regression | JAR-only probe, isolated resource loader, exact graph inventories and 470 passing tests | PASS |
| Integrity and scope | Eight native files and all external files preserved. No production APIs, dependencies or execution mechanisms added | PASS |

## 27. Limitations

Validation establishes structural consistency of the selected, asserted snapshot. It cannot establish durable immutability, byte-level artifact authenticity, selector correctness, complete mandatory-slot coverage, provider availability, authorization or runtime compatibility. Artifact digests are optional declarations. No protocol version in the synthetic examples has been independently qualified. Nested repeated groups, reviewed semantic mappings and access governance are deferred.

## 28. Final decision

**PASS for Step 13.6.** The changes remain in the working tree. No commit or push was performed.

## 29. Recommendations for Step 13.7

Use the historical principal example to distinguish an unreviewed technical correspondence from a reviewed directional semantic mapping. Pin the participating descriptions and test whether the mapping evidence applies to the specified subject, currency, time basis and observation grain. Keep the accepted native import matrix intact.
