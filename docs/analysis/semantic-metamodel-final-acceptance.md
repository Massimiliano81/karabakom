# Universal Semantic Metamodel final acceptance

Step 13.11 closes the native metamodel phase. The clean Java 27 reactor passed 508 tests. Independent consumers loaded the native schema and exercised the manufacturing scenario with the external RDF payloads physically absent. This record covers the uncommitted development baseline tested on 1 December 2026.

## Repository state and scope

The initial branch was `main` at `db229f42d5ebffe1d57733d17450acf0fad11cd7`, also the local `origin/main` reference. Eleven tracked files were modified, 31 files were untracked and the index held no staged changes. The working-tree fingerprint was `c0d87e240b25ad530cb6c9e59792574c966590ae64c7d8bcf911084d10875eae`, identical to the accepted Step 13.10 baseline. The run included the accumulated Governance corrections, alignment and validation work, integration query and reference scenarios.

## Architecture, inventory and dependency matrix

The engine implements local catalog resolution, named graph selection, SPARQL, scoped OWL Micro reasoning and explicit SHACL validation. The seven modules describe enterprise commitments independently of sector or access protocol. Isolated test graphs demonstrate revision-pinned registration data, provider additions and repeatable inspections for agents and conventional applications. Persistence, authenticated registration, operational authority decisions and discovery evaluation require the [future platform components](../semantic-metamodel.md#future-platform-responsibilities).

Counts below come from parsing each packaged native document. Imports name versioned modules. The last column includes the selected module itself.

| Module | Classes | Object properties | Datatype properties | Triples | Controlled individuals | Direct imports | Complete closure |
|---|---:|---:|---:|---:|---:|---|---|
| Core | 5 | 5 | 8 | 115 | 10 | None | Core |
| Asset | 6 | 3 | 0 | 39 | 0 | Core | Asset, Core |
| Capability | 9 | 15 | 3 | 131 | 13 | Core, Asset | Capability, Asset, Core |
| Data | 3 | 10 | 3 | 58 | 0 | Core, Asset | Data, Asset, Core |
| Interface | 10 | 14 | 15 | 167 | 13 | Core, Capability | Interface, Capability, Asset, Core |
| Mapping | 7 | 26 | 4 | 144 | 8 | Core | Mapping, Core |
| Governance | 11 | 22 | 17 | 165 | 0 | Core | Governance, Core |
| **Total** | **51** | **95** | **50** | **819** | **44** | | **Seven native documents** |

The stable identity for each row is `https://karabakom.org/karabakom/ontology/<lowercase-module>/`. Append `0.1.0-SNAPSHOT/` for the tested version alias. Both aliases resolved for every module. The direct imports form an acyclic graph. Controlled individuals designate lifecycle and reference kinds, operations, directions and effects, technical protocols, locations and modes, and mapping relations and review outcomes. Provider assets, offerings and review records come from the enterprise or test ABox.

The default banking-inclusive snapshot resolved 202 documents through a catalog with 404 mappings. Thirteen ontology families and three BIAN graphs give 16 named graphs, 155,960 ontology-union triples and 164,927 stored quads. The ontology union selects ONTOLOGY. The semantic union includes ASSERTIONS. EVIDENCE and DIAGNOSTICS require explicit selection. The two optional banking alignment revisions are explicitly selected assertions external to the universal closure.

## Packaged loading and validation

A temporary consumer classpath contained the engine JAR, Maven libraries, and a resource JAR assembled from the built native documents, shapes and local catalog metadata. External RDF payloads were omitted. The loader resolved all 14 native aliases. The consumer compared the selected shape paths to the complete-native recipe and validated the 819-triple schema with result COMPLETE / CONFORMANT. A separate consumer added only the manufacturing test resources and reran the actual three-to-four-provider test.

The [live manifest](../../ontology/karabakom-ontology/src/main/resources/shapes/validation-profiles.json) lists seven module recipes and `complete-native`, `publication`, `reviewed-publication`, `grouped-publication` and `banking-alignment`. All 12 shape-file SHA-256 digests matched the packaged bytes. A temporary classpath override changed the Governance shape bytes while retaining the original manifest. The test-side recipe consumer rejected complete-native and loaded the unaffected Core selection. No installed resource or manifest was altered.

Module checks validate the selected local descriptions. Joint checks can reject the wrong owner for an otherwise valid revision IRI. Publication recipes check descriptive prerequisites. Resolving a citation requires inspecting its identified source document. A conformant report describes the selected graph and shapes. Findings identify reported focus nodes, and the engine does not enumerate every successfully inspected node.

## Scenario, historical and reasoning acceptance

| Scenario | Executed result |
|---|---|
| Banking | The bank application and finance agent have distinct provider and offering revisions. Current and closing contracts carry distinct time bases, loan identifiers, monetary semantics and financial citations. The historical join retains mapping review, policy and evidence pins. |
| Manufacturing | Individual readings and hourly means use the same temperature capability, machine-key scheme and unit. Their grain and time qualifiers differ. The manufacturing test passed without banking fixtures or vendor RDF. |
| Semantic data provider | The reviewed historical contract slot resolves to close1Principal in close1 for archive1. Responsibility, assignment issuer, declared authority, purpose and evidence remain inspectable on that edition. |
| Agent and protocol independence | Applications, services and agents use the same offering representation. REST, MCP and A2A retain their operation and binding identities. Slot inspection distinguishes a represented field, an explicitly unsupported slot and unknown support. |
| Dynamic provider addition | The same capability input and ordered SELECT returned nine slot rows for three providers and twelve for four. The original bindings replayed independently. The fourth provider explicitly lacks required output support and acquires no authority or approval through addition. |

The tests pin their schema, ABox, contract, schema members, mapping endpoints, reviews and policies. Independent and conflicting declarations coexist. Withdrawals target named historical declarations. At 2026-11-20T00:00:00Z the authority inspection distinguished three interval members, expiry and a successor with no declaration. Starts are inclusive and ends exclusive. An unresolved historical owner breaks the join even with a successor present. The replay compares complete ordered bindings including missing optional values.

The scenario inspections use asserted data. Separate OWL Micro tests verify expected native subclass inferences and selected non-entailments. Reviewed mappings retain direction. EXACT does not assert global identity. Structural ownership, provider roles, reviewer identity, lifecycle and endpoints establish no operational mandate or reachability. This is bounded reasoning evidence. Complete OWL DL consistency, authenticated provenance, authorized publication and durable snapshot immutability remain outside the demonstrated guarantees.

## Competency traceability and limitations

The [competency register](../semantic-metamodel-competency-questions.md#reference-scenario-evidence) remains authoritative for all 18 verified inspections and their witnesses. The 30 business questions comprise 3 VERIFIED, 13 PARTIALLY_VERIFIED, 9 FUTURE_ENGINE_RESPONSIBILITY, 1 FUTURE_PLATFORM_RESPONSIBILITY, 3 MISSING and 1 OUT_OF_SCOPE.

E02 needs an identified distribution linked to an access path, dataset revision and coverage interval. B03 and B04 lack complete customer-risk and collateral scenarios. These gaps limit the corresponding business questions. The first discovery milestone needs provider, outcome, required inputs, promised outputs, usable technical descriptions and traceable evidence across provider additions. The five scenarios demonstrate that those facts can be represented and inspected. No mandatory semantic blocker was found. Implementing request evaluation, ranking, policy, publication and runtime filtering remains future work.

## Hygiene, documentation and preservation

The README now identifies the universal platform, the implemented binding and mapping model, the banking-inclusive distribution and the next roadmap phase. The [architecture and usage guide](../semantic-metamodel.md) gives native selection instructions, diagrams, provider-description steps, compatibility rules and one responsibility register. The Core, Asset, Capability, Interface and Mapping guides now describe the implemented integration points. Obsolete future-tense passages, financial-only project positioning and a superseded introductory diagram were replaced. All 17 embedded SPARQL examples in the active metamodel guides returned witnesses on synthetic fixtures using their documented prefixes.

Catalog aliases and source classifications exercise the ontology resources. The module and composition suites exercise the shapes, fixture mutations and manifest prerequisites. The alignment verifier checks edition-specific provenance and digests, while structural tests check declarations independently. These resources have distinct consumers. The review found no justified production-code, fixture, catalog or shape deletion. No production source, OWL vocabulary, dependency, API, test or validation framework was changed in this step.

Historical ADRs, licenses, acceptance records and baseline manifests were preserved. The Mapping and Governance historical digest lists still match their source bytes. The two differences against the historical alignment list are the Governance ontology and shape corrected in 13.8.1. The live shape manifest identifies the corrected bytes. Pre-existing user files remain present. The accepted scenarios and Governance corrections were retained. No commit, branch, tag or release was created.

## Build and reproducibility

| Verification | Observed result |
|---|---|
| Command | `mvn -o -B clean verify` |
| Tools | Eclipse Adoptium Temurin 27.0.1.0.2, Maven 3.9.11, Windows 11 |
| Reactor | All three projects succeeded, exit 0, elapsed 2:19 |
| Surefire | 33 XML reports, 508 tests, zero failures, errors or skips |
| Baseline comparison | 508 before and after. No tests removed, weakened or consolidated. |
| Tested tree | HEAD above, 17 modified tracked files, 31 untracked files, nothing staged |
| Tested working-tree fingerprint | `4a309f3e671343f852c8f8a5b6d7445ae6f0d72b6f5b3c6a2aef96206a080692` |
| Build log SHA-256 | `82a376571e5e6003ab20fec85bcee9fe8b4e38fa84a8c7c1187c72bfedafd622` |

The tree fingerprint hashes the sorted unique modified and untracked paths from Git, each followed by a NUL and the raw SHA-256 digest of its working-tree bytes. HEAD fixes the remaining tracked content. This acceptance record was added after the build and is excluded from that execution fingerprint.

## Development baseline and acceptance matrix

Retain the current module and term identities, catalog aliases, native closure, validated recipes and tested fixture semantics as the compatibility baseline. SNAPSHOT identifiers can be reused for changed development bytes. Preserve exact digests for replay. Future vocabulary changes should cite a demonstrated requirement or competency gap, assess entailments and SHACL compatibility, and provide migration evidence for incompatible meanings.

| Criterion | Decision |
|---|---|
| Native inventory, stable and version aliases, sector-independent closure | PASS |
| Packaged native and manufacturing execution, profile selection and integrity | PASS |
| Cross-module relationships, five scenarios and historical revision pins | PASS |
| Eighteen semantic inspections and thirty accurately scoped business questions | PASS |
| Governance, ABox, runtime, reasoning and discovery boundaries | PASS |
| Documentation, hygiene and preservation of historical evidence and user work | PASS |
| Complete offline build and regressions | PASS |

The next roadmap phase is the physical separation and organization of sector-specific ontologies.

PASS ? Step 13.11 complete. Universal Semantic Metamodel accepted.
