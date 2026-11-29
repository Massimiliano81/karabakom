# BIAN integration acceptance

**Decision: PASS, 29 November 2026.** The independent, partial BIAN available-1 edition is accepted for asserted semantic discovery. The normal engine bootstrap and a fresh process using the Maven-built ontology JAR produced the expected knowledge inventory. All 340 engine tests passed. No production changes were required.

## Acceptance decisions

| Criterion | Decision | Evidence from this acceptance run |
| --- | --- | --- |
| Public distribution (7.1.1) | PASS | The lifecycle verifier accepted the source and copied edition. Binary and source archives matched source bytes. |
| Offline catalog resolution (7.1.2) | PASS | Six catalogs, 390 distinct mappings. The artifact check resolved every key and found each target at a local JAR URL. The integration suite parsed both aliases for each of eight BIAN documents. |
| Root closure (7.1.3) | PASS | Both version-pinned root imports, 195 distinct document paths, all transitive imports resolved, and the six family counts below. |
| Named graphs and roles (7.1.4) | PASS | Nine graph descriptors, three explicit resource paths, zero supplementary ontology documents. Four BIAN graphs were individually isomorphic to their approved files. |
| Semantic exploration (7.1.5) | PASS | Role-selected union, scoped provenance, financial vocabulary queries and 17 logical Service Domains verified. |
| End-to-end initialization | PASS | Reactor tests and a separate Java process completed catalog-to-explorer startup. The latter supplied the binary ontology JAR to a parentless resource class loader. |
| Lifecycle and failure handling | PASS | KnowledgeGraphTest exercised abort, end and close on failed builds, caller-owned snapshots, closed reads and read-view lifetime. |
| Query isolation, limits and offline policy | PASS | Scope inventory checked against descriptor identities, explicit and variable GRAPH clauses, subqueries, time and result budgets and prohibited query features covered by the query and explorer suites. Guarded runs observed zero runtime network attempts. |
| Evidence and diagnostics | PASS | Source descriptors, witnesses, assertion support and unresolved mappings verified below. |
| SHACL profiles | PASS | Architecture, pilot and release-acceptance each conformed against the explicit four-graph union. Shapes were outside operational graphs. |
| Artifact packaging | PASS | 235 file entries in each archive, including the same 27 approved BIAN resources. |
| Performance review | PASS | Equivalent scope searches and representative operations measured against the real graph. |
| Regression and architectural constraints | PASS | Requested clean build passed, public APIs and dependencies preserved. Production Java search found no BIAN identifiers. |
| Readiness for Step 8 assessment | PASS | Asserted inputs, isolation and transaction boundaries are available. Reasoner selection, OWL profiles, logical consistency and inference performance are **NOT TESTED**, outside acceptance. |

## Bootstrap and architecture

Application code composes the services. The main catalog is `catalog/catalog-v001.xml`; enabled source rules come from `catalog/sources.json`. The dataset is private until the write transaction succeeds.

```mermaid
sequenceDiagram
    participant A as Caller
    participant C as OntologyCatalogLoader
    participant B as KnowledgeGraphBuilder
    participant L as OntologyLoader
    participant R as OntologyResolver
    participant P as OntologyResourceLoader
    participant F as OntologySourceClassifier
    participant D as Jena Dataset
    participant K as KnowledgeGraph
    participant Q as SparqlQueryEngine
    participant E as ConceptExplorer
    A->>C: load(main catalog)
    A->>F: fromSources(input)
    A->>B: build(rootIri)
    B->>D: begin(WRITE)
    B->>L: loadInto(rootIri, destination)
    loop Requested root and transitive imports
        L->>R: resolve(iri)
        L->>P: load(resource path, syntax, base)
        L->>B: destination.apply(document)
        B->>F: classify(document)
        B-->>L: Family named model
        L->>L: Merge triples and schedule unseen imports
    end
    B->>D: Measure ontology union
    loop Configured supplementary resources
        B->>L: loadResource(path, graphIri)
        L->>P: load(path, base)
        B->>D: Add parsed model to configured named graph
    end
    B->>D: commit()
    B->>K: Construct snapshot
    B->>D: end()
    B-->>A: Return snapshot
    A->>Q: new SparqlQueryEngine(graph)
    A->>E: new ConceptExplorer(engine)
    A->>E: getIndividuals(classIri, page, semanticOptions)
    E->>Q: execute(query, scope, options)
    Q->>K: executeQuery(sparql, scope, options)
    K->>K: Execute scoped ARQ view in read transaction
    E-->>A: Detached descriptors
```

## Catalog, closure and graph inventory

The root declares two imports: `https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/` and `https://example.org/independent-banking/ontology/bian/0.3.0`. The main catalog declares two root aliases, then delegates to FIBO (312 mappings), OMG Commons, MVF and LCC (60 mappings together), then BIAN (16). The eight BIAN documents are the entry, core, service design, business information, interfaces, landscape, provenance and scenarios. The [catalog record](../bian-catalog.md) enumerates every stable IRI, version IRI and path; the [root record](../bian-root-integration.md) traces the dependency edges. The exercised closure had 195 distinct paths.

| Family or role | Graph IRI | Source documents or resources | Triples |
| --- | --- | ---: | ---: |
| Karabakom Root | `urn:karabakom:graph:ontology:karabakom-root` | 1 | 9 |
| FIBO | `urn:karabakom:graph:ontology:fibo` | 156 | 134232 |
| OMG Commons | `urn:karabakom:graph:ontology:omg-commons` | 21 | 3695 |
| OMG MVF | `urn:karabakom:graph:ontology:omg-mvf` | 1 | 309 |
| OMG LCC | `urn:karabakom:graph:ontology:omg-lcc` | 8 | 16419 |
| BIAN vocabulary | `urn:bian:available-1:vocabulary` | 8 | 573 |
| ASSERTIONS | `urn:bian:available-1:assertions` | 1 | 546 |
| EVIDENCE | `urn:bian:available-1:evidence` | 1 | 7850 |
| DIAGNOSTICS | `urn:bian:available-1:diagnostics` | 1 | 468 |

The first six graphs have the ONTOLOGY role. The nine graphs store 164101 quads. The ontology union contains 155134 distinct triples, the four BIAN graphs together contain 9437, and querying a selection of all nine graphs yields 163998.


The supplementary files are assertions.ttl, evidence.ttl and diagnostics.ttl under external/bian/data. Each inherits the BIAN family and version, carries its own role and resource path and contributes zero to the ontology document index. The 573-triple vocabulary contains 44 project classes, 50 object properties, 35 datatype properties and three annotation properties.

## Scoped queries and discovery

| Scope | Distinct default triples | Named graphs observed in packaged check |
| --- | ---: | ---: |
| ONTOLOGY_UNION (default) | 155134 | 6 |
| SEMANTIC_UNION | 155680 | 7 |
| NAMED_GRAPH (diagnostics) | 468 | 1 |
| SELECTED_GRAPHS | Distinct union of the selection | 2 for assertions plus evidence |
| DATASET | 0 | 9 |

A subquery enumerated graph variables for each scope and compared the complete set with the expected graph IRIs. Explicit GRAPH patterns for an excluded graph returned no matches. Ordinary semantic descriptions expose scoped graph membership. Document enrichment is restricted to matching visible ontology identities. Snapshot metadata remains available to snapshot owners. These are query boundaries, not an authorization system.

The explorer tests found FinancialInstitution by lexical search, retrieved the English Person definition and navigated from FIBO Person to OMG Party. They inspected hasCitizenship with Person as its domain and OMG Country as its range, listed country individuals and selected Italy's Italian label `Italia (l')` while retaining its English definition.

Ontology-only lookup found the ServiceDomain class and zero asserted members. Semantic exploration returned 17 members. The first three records name Legal Advisory (sd-001), Interactive Help (sd-002) and Servicing Activity Analysis (sd-003). The names belong to release records linked by describesDomain. The suite followed sd-003's definesRecord edge to its control record and the Charge/Created.publish AsyncOperation's inPublication edge to an AsyncAPIPublication. BusinessObjectDefinition had a vocabulary declaration and zero explicitly typed members.

## Evidence, diagnostics and SHACL

Semantic provenance for Legal Advisory identified the assertions graph. An explicit assertions-plus-evidence join returned two witness rows for its ServiceDomain type. Across the edition, all 546 assertions had matching subject/predicate/object evidence, and all 767 witnesses were accessible. The added runtime check found zero witnesses lacking a wasDerivedFrom link to a SourceArtifact with sourcePath, sourceURL and a 64-character lowercase hexadecimal digest. These descriptors identify inputs without fetching upstream content. Graph membership alone does not attribute a statement to a document.

All 18 unverified-operation-mapping diagnostics remained queryable explicitly; the assertions graph had zero representsServiceOperation links. Semantic queries returned no witness or diagnostic rows for those probes. Each operational BIAN graph matched its source by RDF isomorphism. architecture.ttl, pilot.ttl and release-acceptance.ttl each conformed against their explicit 9437-triple union. SHACL checks establish these profile results only.

## Public distribution and packaging

The offline packaging command was `mvn -o -pl ontology/karabakom-ontology clean package source:jar-no-fork`. The lifecycle executed VerifyDistribution against both directories. The admission remains PUBLIC_DISTRIBUTION_APPROVED for karabakom-bian-available-1-public-1. The independent SHA-256 pin for SHA256SUMS is `863ab0efbe4d73270d5d0c3e196a477b81b12aca607f7fa7f601df9f1efb494f`. Both archives contained exactly the 27 approved BIAN paths, including both licenses, NOTICE and admission metadata. Each archive contained 232 byte-identical source resources plus MANIFEST.MF and two Maven metadata files. There were no duplicate file entries. This comparison included FIBO and OMG resources. The Maven-built binary was copied before the final clean and exercised with no resource parent fallback and a rejecting proxy. No artifacts were published.

## Performance review

Windows 11 amd64, 24 available processors, OpenJDK 27.0.1.0.2, Jena 5.5.0. In the guarded graph build, traversal took 1.623 s and end-to-end initialization took 1.895 s. In the alternating warmed measurement, aggregate ontology loads took 835 and 899 ms; complete graph builds took 2134 and 2218 ms. Post-GC JVM heap observations were approximately 39 MiB for the aggregate and 139 MiB for the full dataset. These include JVM state.

The explorer measured the first call, two warm-ups and seven timed samples. Both lexical searches used the same ServiceDomain local-name search, ranking and page configuration. The ontology search ran first. Full scans and result enrichment can dominate the cost; these sequential measurements provide reproducible workloads rather than throughput or latency guarantees.

| Operation | First ms | Warm median ms | Results |
| --- | ---: | ---: | ---: |
| search ontology | 1081.145 | 395.280 | 2 |
| search semantic | 365.383 | 394.444 | 2 |
| lookup | 6.497 | 5.481 | 1 |
| individuals | 8.926 | 12.469 | 17 |
| relationships | 8.102 | 1.725 | 1 |
| cross graph | 6.076 | 1.595 | 17 |
| evidence | 1.157 | 1.028 | 2 |
| diagnostics | 1.800 | 1.113 | 18 |

## Readiness, limitations and technical debt

The first milestone is semantic discovery of banking data, APIs and agent capabilities. For Step 8 assessment, GraphDescriptor.role() and immutable snapshot statistics identify asserted inputs. QueryScope.semanticUnion() or an explicit graph selection provides an isolated read view. KnowledgeGraph.readGraph supplies transaction-bound graph inspection, and SparqlQueryEngine can return detached query results. A future reasoning consumer must finish reading within the existing ownership rules or own a detached input. The published snapshot exposes no general write API. Publishing inferred results would need a separate design for ownership, provenance, graph identity and scope defaults. The current nine graphs contain no inference output.

OntologyLoader schedules by requested IRI. Two aliases of the same file could be scheduled separately in a different closure; the current version-pinned closure reads each path once. Other limitations include one file per supplementary declaration, partial coverage of the BIAN release, provisional ontology namespaces and the lack of document-level provenance from graph membership alone. OWL expressivity and engine selection remain questions for Steps 8.0 and 8.1. No reasoning or orchestration was implemented.

## Changes and final verification

Created this report. Extended the existing manifest integrity scenario in `libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java` to validate source descriptors for every witness. No new test method, production class, dependency or configuration was needed. The archive inspection and packaged bootstrap used temporary local tooling.

The final command was `mvn -pl libraries/karabakom-engine -am clean test` with JDK 27. The parent, ontology module and engine all succeeded: **340 tests, 0 failures, 0 errors, 0 skipped**. Both guarded SPARQL and explorer baselines recorded zero unresolved imports and zero observed runtime network attempts. No mandatory criterion failed or remains blocked.
