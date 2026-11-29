# BIAN root ontology integration

The Karabakom root imports `https://example.org/independent-banking/ontology/bian/0.3.0` alongside the FIBO 2026Q3 entry. The corresponding stable IRI is `https://example.org/independent-banking/ontology/bian`. Both resolve to `external/bian/bian.ttl`. Selecting the version follows the existing release-pinned FIBO import convention and matches the versioned imports inside the approved vocabulary. The [catalog inventory](bian-catalog.md) lists each alias and physical document.

The BIAN entry directly imports interfaces, scenarios and provenance. Interfaces and scenarios import design. Design imports landscape and information. Landscape, information and provenance import core. The loader schedules each requested IRI once in breadth-first order. This closure uses version IRIs consistently, so shared dependencies are read once. Deduplication is keyed by requested IRI and does not imply general canonicalization of different aliases.

```mermaid
sequenceDiagram
    participant B as KnowledgeGraphBuilder
    participant L as OntologyLoader
    participant R as OntologyResolver
    participant P as OntologyResourceLoader
    participant C as OntologySourceClassifier
    B->>L: loadInto(root IRI, destination callback)
    loop Root and queued import IRIs
        L->>R: Resolve IRI against loaded local catalog
        R-->>L: Resource path, catalog, syntax and base
        L->>P: Parse local resource
        P-->>L: Document model
        L->>B: Select destination using document metadata
        B->>C: Classify by catalog and resource path
        C-->>B: Family and configured graph IRI
        B-->>L: Named model
        L->>L: Merge triples and schedule unseen imports
    end
    L-->>B: Closure summary
```

## Default graph inventory

| Configured family | Documents | Distinct triples in family |
| --- | ---: | ---: |
| karabakom-root | 1 | 9 |
| fibo | 156 | 134232 |
| omg-commons | 21 | 3695 |
| omg-mvf | 1 | 309 |
| omg-lcc | 8 | 16419 |
| bian-vocabulary | 8 | 573 |

The six named graphs contain 195 documents and 155237 stored quads. Reading their RDF union yields 155134 distinct triples. Catalog registration remains at 390 mappings across six XML catalogs.

The classifier requires an explicit family. Its rule in `catalog/sources.json` matches both the BIAN resource directory and the declaring BIAN catalog. Its graph identifier is exactly the manifest's `urn:bian:available-1:vocabulary`. The five earlier families retain their configured graph IRIs. The classifier and builder already accept explicit graph identifiers.

The graph integration test directly loads the manifest's eight vocabulary files for comparison with the recursively populated family graph. It checks graph isomorphism, document inventory, and the project vocabulary counts of 44 classes, 50 object properties, 35 datatype properties and three annotation properties. The JAR test loads the root closure using an isolated local resource class loader. The guarded closure tests count unresolved imports and observed proxy selections or connection attempts. The Maven resource verifier checks source and copied BIAN files against the independently pinned edition.

Assertions (including the Service Domain individuals), evidence, diagnostics and the architecture, pilot and release-acceptance shapes remain separate distribution resources. Loading those graph roles and running validation are later integration activities.
