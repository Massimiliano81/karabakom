# BIAN named graphs and graph roles

The optional banking bootstrap loads the 202-document Karabakom ontology closure and three additional RDF resources into one transactional dataset. The XML catalog retains its 404 ontology mappings. Supplementary resource paths are explicit classpath references and require no catalog entries.

## Source configuration

An enabled source in `catalog/sources.json` can declare an optional `additionalGraphs` array. Each entry requires an absolute `graphIri`, an uppercase `role` and one classpath-root-relative `resourcePath`. For example, the assertions declaration is

```json
{"graphIri":"urn:bian:available-1:assertions","role":"ASSERTIONS","resourcePath":"external/bian/data/assertions.ttl"}
```

The source supplies the family identifier and version once. The BIAN entries belong to family `bian-vocabulary` (ontology version `0.3.0`), and their IRIs and file assignments follow distribution edition `available-1`. The integration test compares each declaration and graph to the approved manifest. Triple counts and checksums stay in the distribution. The existing parser selects Turtle, RDF/XML or N-Triples by filename and uses the configured graph IRI as the initial base. Sources needing a different base can declare it in the RDF document where the syntax supports it.

Graph identifiers must be unique across enabled family and supplementary declarations. The source configuration rejects unknown roles, reserved graph names, relative IRIs and traversal paths. Resource lookup and parsing use the same local loader as the closure. Missing files, unsupported extensions and malformed RDF fail the build. An import statement encountered in a supplementary graph is ordinary RDF.

## Transaction and ownership

```mermaid
sequenceDiagram
    participant B as KnowledgeGraphBuilder
    participant D as Transactional Dataset
    participant L as OntologyLoader
    participant C as OntologySourceClassifier
    participant P as OntologyResourceLoader
    B->>D: Begin WRITE
    B->>L: loadInto(root, destination callback)
    L->>B: Request destination for parsed ontology
    B->>C: Classify document by catalog and path
    B-->>L: Family named model
    L-->>B: Completed closure metadata
    B->>D: Count distinct ontology union
    B->>C: Read additionalGraphs
    loop Each configured RDF resource
        B->>L: loadResource(path, graph IRI)
        L->>P: Parse one classpath resource
        P-->>B: Temporary model via loader
        B->>D: Add triples to declared graph and close temporary model
    end
    B->>D: Commit and end
    B-->>B: Publish KnowledgeGraph
```

Any parsing or insertion failure aborts the write, ends the transaction and closes the private dataset. A successful snapshot retains its existing read-transaction and close semantics. Document provenance covers OWL closure documents. Supplementary graph metadata exposes the role, family, version, graph IRI and single resource path, with zero ontology documents and the measured triple count.

## Inventory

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

## Query visibility

| Scope | Default graph | Available to GRAPH clauses |
| --- | --- | --- |
| ONTOLOGY_UNION | Distinct union of ONTOLOGY graphs | Six ontology graphs |
| NAMED_GRAPH | Selected graph | Selected graph |
| SELECTED_GRAPHS | Distinct union of selected graphs | Only the selection |
| DATASET | Empty | All nine named graphs |

An excluded graph pattern has no matches. Unknown graph identifiers supplied as scope arguments are errors. The callback API's `readUnion` also uses only ontology graphs. A future reasoning consumer can explicitly select descriptors with ONTOLOGY and ASSERTIONS roles. Role selection describes query visibility and provides no user authentication or banking access policy.

## Verification

The manifest comparison checks graph isomorphism against independently parsed files. Scoped queries establish that all 546 assertions have matching subject, predicate and object witnesses among 767 evidence resources. The assertions graph contains 17 Service Domains. Diagnostics contain 18 unverified operation mappings and the assertions graph contains zero `representsServiceOperation` links. All three SHACL profiles (architecture, pilot and release-acceptance) conform against the explicit four-graph BIAN union in isolation. Shapes are test inputs only.

The isolated JAR bootstrap loads all resources without parent classpath fallback. Guarded builds count local RDF reads and network attempts. Maven verifies the source and copied BIAN edition against the independent checksum pin. Ontology traversal retains its existing requested-IRI deduplication. Supplementary identity checks operate on configured graph IRIs before traversal. There is no permanent union copy or additional dataset.
