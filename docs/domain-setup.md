# File-based installation

Keep the [offline notices](platform-deployment.md#offline-licenses-and-redistribution) with the application media, including inactive JARs. They are separate from the installation directory and composition lock.

An installation has an administrator-owned directory containing `karabakom.yaml` and, after acceptance, `karabakom.lock.json`. Supply this directory to every operation. The library discovers distributions on the application classpath. The configuration directory can live outside the source tree and application directory.

The optional sibling section `karabakom.persistence` configures the embedded store. Setup reads it without opening a database. Only an explicit storage create or open operation accesses the directory. [Persistence configuration and bootstrap](enterprise-persistence.md)

## Initial setup and changes

Start with one of the files in [config](../config). Copy it to the installation directory as `karabakom.yaml`. For example, from a source checkout in PowerShell:

```powershell
New-Item -ItemType Directory -Path installation
Copy-Item config/karabakom.example.yaml installation/karabakom.yaml
```

To assemble a native installation from this reactor with its locally cached build dependencies, run the following in PowerShell on Temurin 27. Start with an empty `lib` directory. Packaging in the same Maven invocation makes sibling artifacts available without installing them into the local repository.

```powershell
mvn -o -B -pl libraries/karabakom-setup -am -DskipTests package org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies "-DincludeScope=runtime"
New-Item -ItemType Directory -Path lib
Copy-Item libraries/karabakom-setup/target/dependency/*.jar lib
Copy-Item libraries/karabakom-setup/target/karabakom-setup-*.jar lib
```

Place the optional distribution JARs in the same directory. With the full reactor built, copy the JARs from the corresponding ontology modules under `target/`. For manufacturing, include `iof`, `bfo`, `saref` and `ssn`. For limited insurance, include `insurance`, `fibo` and `omg`. Use the matching recipe from `config/` as the installation YAML. The setup commands do not contact Maven or a remote catalog.

```sh
java -cp "lib/*" org.karabakom.setup.Setup list --config-dir installation
java -cp "lib/*" org.karabakom.setup.Setup plan --config-dir installation
java -cp "lib/*" org.karabakom.setup.Setup validate --config-dir installation
java -cp "lib/*" org.karabakom.setup.Setup apply --config-dir installation
java -cp "lib/*" org.karabakom.setup.Setup show --config-dir installation
java -cp "lib/*" org.karabakom.setup.Setup verify --config-dir installation
```

`list` reads local distribution metadata. Catalog aliases are resolution targets. The descriptor's `entries` map alone advertises administrator-selectable roots. Both `plan` and `validate` construct and check an isolated candidate graph and print the proposed JSON. `apply` additionally publishes the validated lock. `show` reads the accepted file. `verify` opens and closes the verified snapshot. Errors go to stderr with nonzero process status.

Edit the YAML and explicitly apply again to accept a change. Apply writes into a temporary file beside the lock, reads the serialized candidate back and requests atomic replacement from the filesystem. An unsupported atomic move fails. A failed validation leaves the old lock in place. Correct the intent or restore the pinned resources before restarting. The protocol assumes stable local JARs during an operation and a single administering writer. It makes no power-loss durability guarantee.

## SHACL data budget

The optional `karabakom.setup.max-data-triples` sets the number of distinct data triples allowed per SHACL validation. For the [Industrial plus FHIR check](multi-domain-packs.md#configurable-shacl-budget), add one field under the existing setup section. Retain the selected ontologies, alignments and profiles.

```yaml
karabakom:
  setup:
    version: 1
    max-data-triples: 250000
```

Use a plain decimal integer from 1 through 500000 without quotes, separators or leading zeros. The default is 200000. The upper bound is an administrative guardrail. It does not guarantee that a given catalog fits in memory or meets the validation deadline. Size the budget for the largest validation scope including enterprise assertions. Counts of quads across graphs can exceed the number of distinct triples.

Run `plan`, review the proposed lock, then `apply` and `verify` before restarting. A rejected apply leaves the accepted lock intact. Restore the accepted YAML before restarting if the proposed change fails. Omission and explicit 200000 produce identical lock bytes. A different value changes the configuration digest and both global and provider validation policies. Existing plans and qualifications may require fresh validation. The composition identity stays stable when only this budget changes.

This installation setting follows profile and alignment validation, managed ontology rebuilds, candidate admission and enterprise SHACL commits. Shape, report, deadline, individual request, graph assembly and traversal limits remain unchanged. The application cannot use a registration request to raise the installation budget.

## YAML format 1

```yaml
karabakom:
  setup:
    version: 1
    ontologies:
      native: {enabled: true}
      fibo: {release: "2026Q3", entry: loans}
    profiles: [core]
    resolution: {offline: true, resolve-dependencies: true, verify-integrity: true}
```

`version` is required. `ontologies` and `alignments` map stable distribution IDs to selection mappings. Presence requests the default entry with `enabled: true`. Native is implicit and mandatory. Other distributions need an explicit selection or a declared dependency. A disabled dependency conflicts with an enabled request that needs it. Pin values are exact strings. Quote versions and releases to preserve their type. Supported fields are `entry`, `enabled`, `artifact-version`, `release`, `package-version`, `vocabulary-version`, `edition`, and `version-iri`. Each pin must exist on the advertised distribution. Optional `resolution` fields accept only true. Optional `profiles` lists recipe keys from the selected profile manifests.

| Example | Selection and prerequisites |
| --- | --- |
| [Native](../config/karabakom.example.yaml) | Native composition and seven universal modules. |
| [Financial](../config/financial.yaml) | FIBO `2026Q3`, default production entry. OMG catalogs are required. OWL imports determine the loaded documents. The alternate `loans` entry limits the closure. |
| [BIAN](../config/bian.yaml) | BIAN edition `available-1`, vocabulary `0.3.0`. The upstream manifest also identifies package `0.5.0-rc.2` and release `14.0.0`. Its three supplementary graphs retain their source roles. |
| [Complete banking](../config/banking.yaml) | FIBO and BIAN, with the explicit banking alignment edition as a supplementary assertions graph. The native root replaces the historical aggregate root. |
| [Manufacturing](../config/manufacturing.yaml) | IOF Supply Chain, SAREF4INMA and SSN, including their required dependencies. |
| [Retail and E-commerce](../config/retail.yaml) | GS1 Web Vocabulary 1.19.0 and GoodRelations 1.0. Select either root independently or both. [Scope and checks](multi-domain-packs.md#retail-and-e-commerce) |
| [Healthcare](../config/healthcare.yaml) | Supply the fhir JAR for the [R5 schema and W5 projection](multi-domain-packs.md#healthcare). No clinical terminology is included. |
| [Energy](../config/energy.yaml) | SAREF4ENER and SAREF4GRID 2.1.1. Supply the saref JAR for their shared Core 4.1.1 import. Either extension works alone with that dependency. |
| [IoT](../config/iot.yaml) | SSN and SOSA in the ssn JAR. Select entry sosa for the smaller root. |
| [Smart Buildings](../config/smart-buildings.yaml) | Select the saref4bldg entry in the saref JAR. The default entry selects SAREF4INMA. |
| [Combined installation](../config/energy-iot-buildings.yaml) | Supply saref, saref4ener, saref4grid and ssn. See [sector attribution and limits](multi-domain-packs.md#energy-iot-and-smart-buildings). |
| [Limited insurance](../config/insurance.yaml) | FIBO production closure and IRO register core. |
| [Classifier regression](../config/omg-classifiers.yaml) | Reuses the OMG Commons Classifiers entry independently. OMG also advertises Identifiers as its default entry. |

No industry field is required. For the common Maven artifact version see `artifactVersion` in the inventory. Version IRIs and source releases are recorded independently. Profile prerequisites, shape paths and hashes come from the selected distribution manifests. The [Banking Domain Pack](banking-domain-pack.md) selects the edition-specific banking-alignment recipe, which includes the mapping, governance and core prerequisites. Applying a profile checks its ontology closure and executes SHACL on the candidate ontology union for native recipes. Edition-specific recipes inspect the semantic union, including assertions. Alignment resources also undergo structural and edition-pinned reference checks.

## Distribution contract

Each JAR publishes a UTF-8 `META-INF/karabakom/distributions` index containing one unique descriptor path per line. Each path is `META-INF/karabakom/<id>.json`. Format 1 descriptors identify the artifact, supported entries, coordinates, catalog, classification manifest, and available provenance and license references. Coordinates can be drawn from existing JSON manifest fields. `requires` brings dependency catalogs into resolution. `prerequisites` requires explicit compatible selections. `alignment` and `profiles` point to the respective edition and recipe manifests. Duplicate IDs or ambiguous resources fail. Inventory reads advertised metadata without loading RDF into the Knowledge Graph.

The existing catalog loader resolves local aliases. The engine traverses direct and transitive OWL imports and classifies reached documents. Supplementary data follows its reached family. The setup service checks declared document identities, manifest checksums where present, cited terms and source editions, and records the actual SHA-256 of every selected document. License references identify supplied metadata. Legal review remains an installation responsibility.

For Providers attribution, the loader also retains exact typed-term declarations
per parsed document in its existing immutable document index. This runtime
metadata preserves the source document before family-graph merge; it adds no
field to the lock or persistent catalog. A sector witness must lie in the
selected root's import closure, belong to that root's verified distribution
artifact, and identify one ontology declaration in the term's source document.
Shared dependencies and terms with ambiguous provenance supply no sector.

## JSON lock format 1

| Field | Contents |
| --- | --- |
| `lockVersion`, `configurationVersion` | Integer format versions. |
| `intent`, `configurationDigest` | Normalized selections, pins, profile choices and any nondefault `maxDataTriples`, and SHA-256 of that canonical object. |
| `distributions`, `required`, `entryPoints` | Selected descriptors, automatically required distribution IDs, and native root followed by sorted additional roots. |
| `documents` | Requested IRI to stable and version identities, imports, relative path, declaring catalog, artifact and named graph. |
| `graphs` | Named graph IRI to family, source version, role and supplementary resource path when present. |
| `alignmentEditions`, `profiles` | Active edition manifests and resolved validation recipes. |
| `resources` | Classpath-relative resource path to lowercase SHA-256 of original bytes. Includes documents, traversed catalogs, classification rules and selected supporting files. |
| `compositionIdentity` | SHA-256 of the composition fields, excluding this field, intent and its digest. |

Format 1 recursively sorts JSON object keys by Java string ordering. Unordered selections and roots use sorted sets. Ordered manifest arrays preserve source order. The hash input uses Gson 2.13.1 pretty-printed UTF-8 JSON with HTML escaping disabled and no trailing newline. The generated full lock ends with LF. Verification compares the complete generated representation. YAML comments and mapping order do not affect it. No build UUID, timestamp, machine path or graph construction duration participates. The lock detects drift relative to the accepted installation. It provides no signature or issuer authentication.

## Configured application startup

```java
try (var loaded = new org.karabakom.setup.Installation(directory).startup()) {
    var engine = loaded.engine();
    var compositionIdentity = loaded.identity();
    // Use this verified snapshot for the lifetime of the installation process.
}
```

A missing lock requires explicit apply. Startup checks both files and retains the engine used for verification. Changes take effect on subsequent startup. Applications can still call `SemanticEngine.open()`, `SemanticEngineConfiguration.banking()` or explicit catalog and root selection directly.

The setup library depends on the engine, native resources through the engine, Gson already present through Jena, and SnakeYAML 2.7 (Apache-2.0) for bounded data-node parsing. It never constructs application objects from YAML tags. Neither production library requires a sector artifact.

The optional version 1 [provider security policy](provider-security.md) configures protected consumers independently of installation intent and lock bytes.

## Runtime availability

The versioned runtime section configures lease duration, heartbeat expectations, memory capacity and HTTPS workload budgets independently of ontology selection. A deployment can activate runtime after accepting its existing lock. [Runtime configuration and availability](runtime-registry.md)

## Semantic Discovery

Enable the optional discovery service after accepting the ontology lock. Consumer grants and search limits take effect at process startup. [Discovery policy and limits](semantic-discovery.md)

## Selecting the duration edition

Use the native artifact `karabakom-ontology-0.2.0-SNAPSHOT.jar` in place of its 0.1.0-SNAPSHOT counterpart and select `native: {vocabulary-version: "0.2.0-SNAPSHOT"}` in a new installation. Banking also needs `karabakom-ontology-banking-alignments-0.2.0-SNAPSHOT.jar`. Keep the alignment edition pin at 0.1.0-SNAPSHOT. Run Setup apply and verify. Keep the original artifacts, YAML and lock together for the original installation. [ADR 0020](adr/0020-observation-aggregation-duration.md)

For milestone qualification, use the same Temurin 27 installation for the offline reactor and the packaged consumers. Run `mvn -o -B clean verify` followed by `python tests/packaging/verify.py` from the repository root. Keep the reactor artifacts fixed until the packaged processes and archive recovery have exited. Acceptance procedure and results
