# Selecting ontology distributions

The ten resource JARs use group `org.karabakom` and the reactor version.
`karabakom-engine` depends on `karabakom-ontology`. The native composition IRI is
`https://karabakom.org/karabakom/ontology/native/`. Its seven version-pinned imports
describe Core, Asset, Capability, Data, Interface, Mapping and Governance.

| Artifact suffix | Required ontology artifacts | Selection catalog | Source inventory |
| --- | --- | --- | --- |
| Native (no suffix) | None | catalog/native.xml | catalog/native-sources.json |
| -fibo | OMG | catalog/fibo.xml | catalog/fibo-sources.json and catalog/omg-sources.json |
| -bian | None | catalog/bian.xml | catalog/bian-sources.json |
| -omg | None | catalog/omg.xml | catalog/omg-sources.json |
| -banking-alignments | Native, FIBO, BIAN | catalog/catalog-v001.xml | catalog/sources.json (combined compatibility inventory) |
| -bfo | None | catalog/bfo.xml | catalog/bfo-sources.json |
| -iof | BFO | catalog/iof.xml | catalog/iof-sources.json |
| -saref | None | catalog/saref.xml | catalog/saref-sources.json |
| -ssn | None | catalog/ssn.xml | catalog/ssn-sources.json |
| -insurance | None | catalog/insurance.xml | catalog/insurance-sources.json |

`SemanticEngine.open()` previously opened the banking aggregate. Consumers that use
financial concepts or the BIAN supplementary graphs should add
`karabakom-ontology-banking-alignments` and call
`SemanticEngine.open(SemanticEngineConfiguration.banking())`. Its original stable
and version IRIs, 404 aliases and graph names remain available. Select
`mappings/banking.ttl` separately to inspect the alignment assertions.

For independent selection, supply the root IRIs, local catalogs and source inventories.

```java
var nativeConfig = SemanticEngineConfiguration.defaults();
try (var engine = SemanticEngine.openSelected(nativeConfig.rootIri(),
        List.of("https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/"),
        List.of(nativeConfig.catalogResource(), "catalog/fibo.xml"),
        List.of(nativeConfig.sourcesResource(), "catalog/fibo-sources.json", "catalog/omg-sources.json"))) {
    System.out.println(engine.statistics().graph().documentCount());
}
```

For BIAN select `https://example.org/independent-banking/ontology/bian/0.3.0`
and the BIAN catalog and inventory. Its vocabulary loads eight documents. Its
reference assertions, evidence and diagnostics have separate named graphs.
Only reached families contribute supplementary data. Enterprise descriptions
and ephemeral provider availability remain application inputs.

Catalog paths are unique across the classpath. `nextCatalog` can reference a
catalog supplied by a required dependency. Relative document targets belong to
their declaring catalog's artifact. Duplicate declarations require the same
identifier, normalized target and declaring catalog. Ambiguous physical paths
and conflicting definitions fail resolution. Inspect the document index for
the requested IRI, source catalog, resource path, declared identities and imports.

Eleven native validation recipes reside in `shapes/validation-profiles.json`.
The banking edition uses `shapes/banking-profiles.json` from banking-alignments.
Both specify the ordered shape paths and SHA-256 pins required for selection.
Mapping vocabulary stays native. Edition-specific directional claims, revision
pins and external citations remain in the optional mapping collection.

Run the offline Java 27 reactor with `mvn -o -B clean verify`, followed by
`python tests/packaging/verify.py --setup-persistence-only` with the same `JAVA_HOME`. The latter runs
independent consumers against built JARs in both classpath orders.

The [industrial and insurance distribution inventory](../../docs/multi-domain-packs.md) lists the optional catalogs, release pins, entry points and shared dependencies for those installations.
