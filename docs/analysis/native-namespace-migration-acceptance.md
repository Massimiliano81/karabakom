# Step 13.2.1 native namespace migration acceptance

**PASS.** The working tree already used the approved authority before this step. The owner decision changed release governance. The implementation required zero IRI substitutions. [ADR 0011](../adr/0011-native-namespace-authority.md) records the decision and preserves the accepted architecture and Semantic Versioning policy in [ADR 0010](../adr/0010-capability-centric-metamodel.md).

## Initial state and identifier audit

Verification started on main at `6c39f73` with pre-existing tracked modifications and untracked Step 13.1/13.2 documents, resources, fixtures and tests. The baseline was the entire working tree, including untracked files. Comparing only against HEAD would have misattributed the Core implementation to this step. A case-insensitive repository text scan including hidden and ignored files, excluding Git internals and generated target directories, found zero occurrences of `karabakom.com` before edits.

| Occurrence classification | Result |
|---|---|
| Active native identifier | Root, Core terms, controlled vocabulary and shape identities already use the approved authority. |
| Active configuration or catalog entry | The four native aliases are under the approved base. Family graph identifiers use URNs. All external catalog chains retain their original paths. |
| Test or fixture reference | Existing engine constants, queries and synthetic RDF already exercise the destination identifiers. |
| Current documentation | Existing model pages already cite the destination. The architecture and ADR 0010 now point to the release-control decision. |
| Historical acceptance or audit evidence | No pre-existing occurrence of the superseded authority was found. Earlier reports and audit files retain their original bytes. |
| External or unrelated reference | No occurrence found. No vendor identifiers or notices required editing. |

After this step the superseded spelling occurs only as explanatory text in ADR 0011 and this report. The local evidence called for neither compatibility aliases nor OWL equivalence assertions.

| Identifier | Before and after |
|---|---|
| Root | `https://karabakom.org/karabakom/ontology/` |
| Root development version | `https://karabakom.org/karabakom/ontology/0.1.0-SNAPSHOT/` |
| Core and kcore term namespace | `https://karabakom.org/karabakom/ontology/core/` |
| Core development version | `https://karabakom.org/karabakom/ontology/core/0.1.0-SNAPSHOT/` |
| Core shape namespace | `https://karabakom.org/karabakom/shapes/core/0.1.0-SNAPSHOT/` |

Immutable release IRIs would replace the development version segment with the published semantic version, for example `0.1.0/`. Terms remain version-independent. Exact SNAPSHOT reproduction needs pinned manifests and digests.

## Before and after inventory

| Metric | Before | After |
|---|---:|---:|
| Passing tests | 446 | 446 |
| Failures / errors / skips | 0 / 0 / 0 | 0 / 0 / 0 |
| Catalog mappings | 392 | 392 |
| Ontology documents | 196 | 196 |
| Named graphs / ontology families | 10 / 7 | 10 / 7 |
| Root / Core triples | 10 / 115 | 10 / 115 |
| Ontology union triples | 155250 | 155250 |
| Stored quads | 164217 | 164217 |
| Core classes / object properties / datatype properties | 5 / 5 / 8 | 5 / 5 / 8 |
| Status / term-kind individuals | 4 / 6 | 4 / 6 |
| Shape graph triples | 99 | 99 |
| Named node shapes / property shapes / SPARQL constraints | 5 / 13 / 2 | 5 / 13 / 2 |

The five classes are SemanticResource, ResourceVersion, ResourceStatus, SemanticReference and OntologyTermKind. The object properties are isVersionOf, supersedesVersion, hasStatus, hasSemanticReference and referencedTermKind. The datatype properties are versionIdentifier, effectiveFrom, effectiveUntil, referencedTermIRI, referencedOntologyIRI, referencedOntologyVersionIRI, referencedOntologyRelease and sourceDocumentDigest. Status values are DRAFT, ACTIVE, DEPRECATED and RETIRED. Intended kinds are CLASS, OBJECT_PROPERTY, DATATYPE_PROPERTY, ANNOTATION_PROPERTY, NAMED_INDIVIDUAL and DATATYPE. The named shapes are Resource, ReferenceLink, Revision, AbsoluteIRI and Reference.

## Semantic and byte-level comparisons

Before editing, verification captured the root, Core, profile and both Core RDF fixtures. Normalizing the superseded authority in the baseline is the identity operation because it occurs in none of their bytes, including embedded SPARQL and typed URI literals. Jena parsed each before/after pair with the same base and checked Model.isIsomorphicWith. All five graphs passed, including the blank nodes and RDF lists in the shapes. The history and invalid fixtures contain 22 and 37 triples, respectively. Stable identity, revision relationships, all axioms, import edges and the exact FIBO hasLoanBalance citation and OBJECT_PROPERTY interpretation were preserved.

Each of the 228 files below the external resource directory was hashed before and after. Both relative-path sets and all per-file SHA-256 values matched. The manifest uses sorted slash-separated relative paths, one lowercase digest, two spaces, path and LF per entry. Its SHA-256 in both captures was `ae9f0073b6df482bbb38f18c5124b0f4078bb4f1e27bb0e69acd7b53bedb04bf`. This includes licenses, provenance, data and catalog files as well as ontologies.

## Verification commands and acceptance matrix

Used the installed Temurin JDK 27 with JAVA_HOME set to the installation under `.jdks/temurin-27.0.1.0.2` and its bin directory first on PATH.

```powershell
git status --short --branch --untracked-files=all
rg -i -uuu -g '!.git' -g '!target' 'karabakom[.]com' --files-with-matches
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies '-DincludeScope=runtime' "-DoutputDirectory=$lib"
javac -cp 'lib/*' PackagedCore.java
java -cp '.;lib/*' PackagedCore
```

The clean test command ran twice. Packaging used a fresh temporary runtime library directory and the resulting engine and ontology JARs. From a temporary working directory, the independent driver required local JAR URLs for the catalog, Core and shapes. It checked stable/version aliases, loaded Core by both aliases, loaded the versioned root and opened the default composition. It validated a targeted synthetic resource. Its rejecting proxy selector observed no attempted remote access.

| Acceptance area | Observation | Decision |
|---|---|---|
| Owner decision and scope | ADR 0011 records development authority and the public release gate. Only governance and verification documents changed. | PASS |
| Identifiers, axioms, topology and external references | No active old authorities. Five RDF comparisons passed. Native resource bytes, catalog mappings and external manifest matched. | PASS |
| Offline standalone and root | Core closure contains one document. Root recursive closure contains 196. Maven-packaged JAR-only smoke passed. | PASS |
| Graph roles and provenance | Existing family graph tests verified exact local classification, import provenance and protected role selections. Seven ONTOLOGY graphs and three BIAN supplementary graphs. | PASS |
| SHACL and engine behavior | One resource, two revisions and one reference supplied positive focus coverage. Ten defective descriptions matched their expected focus and constraint components. Timestamp ordering, including an empty interval across timezone offsets, exercised sh:lessThan. Core's citation lookup, concept exploration, SPARQL and scoped reasoning regressions passed. | PASS |
| Integrity and historical evidence | All 228 external hashes matched. Earlier acceptance reports preserved. Zero new modules, dependencies or production changes. | PASS |

The Step 13.2 validator change adds exactly one predicate name, lessThan, to ShapeProfile's admission set. Existing Jena constraint evaluation, local-SPARQL admission and reasoning scopes continue to apply. No additional migration test was needed in the repository because the existing regressions pin the active identifiers and inventories, supplemented here by independent comparisons.

**Files changed in this step:** updated `docs/semantic-metamodel.md` and `docs/adr/0010-capability-centric-metamodel.md`. Created `docs/adr/0011-native-namespace-authority.md` and this acceptance report. No commit or push.

**Limitations:** This verifies local source and packaged offline behavior. It does not independently establish domain registration, public HTTP resolution, or the contents of artifacts outside this checkout. Establish namespace control before the first immutable public release. Work ends at Step 13.2.1.
