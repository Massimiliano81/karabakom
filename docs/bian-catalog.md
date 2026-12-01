# BIAN catalog integration

The BIAN artifact exposes `catalog/bian.xml`. Its vendor catalog also participates in the optional banking aggregate, alongside the native, FIBO and OMG catalogs.

## Resolution inventory

Both aliases in each row come from `external/bian/catalog/catalog-v001.xml`. The resolver uses the requested alias as the initial RDF parser base.

| Stable IRI | Version IRI | Classpath resource |
| --- | --- | --- |
| `https://example.org/independent-banking/ontology/bian` | `https://example.org/independent-banking/ontology/bian/0.3.0` | `external/bian/bian.ttl` |
| `https://example.org/independent-banking/ontology/core` | `https://example.org/independent-banking/ontology/core/0.3.0` | `external/bian/modules/bian-core.ttl` |
| `https://example.org/independent-banking/ontology/design` | `https://example.org/independent-banking/ontology/design/0.3.0` | `external/bian/modules/bian-service-design.ttl` |
| `https://example.org/independent-banking/ontology/information` | `https://example.org/independent-banking/ontology/information/0.3.0` | `external/bian/modules/bian-business-information.ttl` |
| `https://example.org/independent-banking/ontology/interfaces` | `https://example.org/independent-banking/ontology/interfaces/0.3.0` | `external/bian/modules/bian-interfaces.ttl` |
| `https://example.org/independent-banking/ontology/landscape` | `https://example.org/independent-banking/ontology/landscape/0.3.0` | `external/bian/modules/bian-landscape.ttl` |
| `https://example.org/independent-banking/ontology/provenance` | `https://example.org/independent-banking/ontology/provenance/0.3.0` | `external/bian/modules/bian-provenance.ttl` |
| `https://example.org/independent-banking/ontology/scenarios` | `https://example.org/independent-banking/ontology/scenarios/0.3.0` | `external/bian/modules/bian-scenarios.ttl` |

## Verification

The classpath integration test resolves both aliases for every document, checks catalog provenance and parses each target to confirm its OWL ontology and version declarations. The existing isolated JAR test repeats those checks using a local JAR as its sole resource source. Unknown BIAN identifiers raise the existing resolver exception. Maven runs the pinned distribution verifier against both the source tree and the copied resources during the ontology module build.

Catalog registration enables explicit lookup. Step 7.1.3 adds the versioned BIAN entry point to the [root import closure](bian-root-integration.md). Assertions, evidence, diagnostics and shapes remain outside the ontology catalog.
