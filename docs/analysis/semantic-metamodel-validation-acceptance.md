# Step 13.10 acceptance ? Consolidated SHACL validation model

## Decision and scope

**PASS.** The deliverables comprise twelve explicit validation compositions, five supplementary shape files, the native profile audit, ADR 0018, a usage reference and executable test-side verification. Production Java, Maven dependencies, ontology imports, graph selection and the validation result model retain their existing behavior.

## Starting state and baseline

The complete status inspection included untracked files. HEAD was `db229f42d5ebffe1d57733d17450acf0fad11cd7`. The accepted Step 13.9 implementation was present in the working tree, including modified architecture documentation and attributes, an untracked integration test, the release alignment resources, test fixtures, ADR, register, checksum inventory and report. That working tree supplied the baseline. The 489-test clean reactor passed on Temurin 27.0.1.0.2 with zero failures, errors or skips.

The [accepted 242-path inventory](semantic-metamodel-alignment-baseline.sha256) identifies every protected file by repository-relative path and SHA-256. Before editing, the actual 228 external paths plus fourteen native paths matched it exactly. Before and after, the alignment payload digest was `d796a23b61762546d65fa39eed317604daec8d367e93e994ac847af30b0e1ce5` and the manifest digest was `bbb5af279a0d3c4e7190f979661ee6f9ab0cbe22605dfa9faf0d36de4c00ae7b`. There was no inventory discrepancy.

## Native audit and selection

The [profile audit](semantic-metamodel-validation-profile-audit.md) records each shape's targets, property paths, constraints, SPARQL checks, fixture context and limitations. The seven profiles contain 56 named node shapes and 217 property shapes. Generic revision rules intentionally participate alongside specialization and inverse owner checks. Interface already validates that bindings agree with offering commitments and that correspondence locations agree with contract slot directions.

The [manifest](../../ontology/karabakom-ontology/src/main/resources/shapes/validation-profiles.json) pins all twelve Turtle resources and describes the complete input requirements for each composition. Its own SHA-256 in this package is `21016b90d5624f5cb9cb55b78dfb6f9045c86edefdccfe65b7fcc920beb78126`. Accepted shape files have mixed LF and CRLF byte representations. Checkout attributes reproduce the measured bytes on each platform. The tests compare packaged file digests, independently of ShapeSet's capture-specific digest.

The five supplementary shape files contain 18 cross-module triples, 15 preliminary publication triples, 5 reviewed-publication triples, 22 grouped-publication triples and 58 banking-edition triples. Each count was measured by loading its packaged resource as a separate ShapeSet.

## Verification matrix

| Question | Observed result |
|---|---|
| Can each module be selected explicitly? | All seven standalone compositions conform with their required TBox and accepted fixture participants. The manifest test checks stable identity, version, resource membership, byte digests and prerequisite inclusion. |
| Does the complete native packet conform? | All seven profiles plus the joint ownership checks conform on the accepted joint banking descriptions. Changing an endpoint's owner to a successor or substituting stable identity for the revision fails the joint check. |
| Can an earlier citation remain valid? | The closing slot and grouped amount identify the original historical member. A different edition's member and an unknown member each fail local resolution while the structural graph conforms. |
| Can the caller distinguish representations? | The fully represented REST binding has no missing-slot finding. The A2A binding reports the explicitly unsupported currency slot and an unrepresented amount. Each finding identifies the binding and slot. |
| Are repeated fields allowed? | The grouped packet has four field correspondences to one contract slot. Its schema, member ownership, principal, identifier, currency, date and qualifier links are inspected. Removing the date's group link preserves generic publication conformance and fails grouped readiness. |
| Does the banking edition require its original claims? | Both unreviewed RELATED claims and the scheme citation conform. A context-free EXACT passes standalone Mapping but fails the banking profile. Restoring only the context still fails the edition-specific relation check. |
| How is review completeness distinguished? | The edition can satisfy generic publication metadata with no review. A synthetic exact-revision review with evidence and policy satisfies the reviewed-packet rule for that revision only. Existing Governance tests retain withdrawals and a well-formed authority assertion that no longer joins the review. |
| Is source verification independent? | The test-side external procedure checks both aliases, source-family release, digest, document declaration and kind. It rejects a false release even if both the manifest entry and citation agree on it. Local participants resolve against asserted owner histories. |
| Can a truncated response be interpreted safely? | With zero retained findings the detached result still carries RESULT_LIMIT, NON_CONFORMANT and a positive total. An input limit returns INPUT_LIMIT and UNDETERMINED. The provider/version, shape capture ID, source paths and capture digest survive model closure. |
| Are runtime boundaries retained? | Existing facade, graph, reasoning, SPARQL, Concept Explorer and SHACL tests pass. No automatic profile loading, approval, publication, policy evaluation or request-specific eligibility computation was added. |

## Before and after

| Measure | Baseline | Completed |
|---|---:|---:|
| Passing tests | 489 | 498 |
| Failures / errors / skips | 0 / 0 / 0 | 0 / 0 / 0 |
| Ontology documents / catalog aliases | 202 / 404 | 202 / 404 |
| Ontology families / named graphs | 13 / 16 | 13 / 16 |
| Ontology union triples / stored quads | 155,960 / 164,927 | 155,960 / 164,927 |
| External files / protected paths | 228 / 242 | 228 / 242 |
| Optional alignment triples / references | 64 / 3 | 64 / 3 |
| Unreviewed RELATED / approved mappings / formal alignment axioms | 2 / 0 / 0 | 2 / 0 / 0 |
| BIAN distribution resources / unresolved operation mappings | 27 / 18 | 27 / 18 |

Native ontology/profile counts in both runs were Core 115/99, Asset 39/35, Capability 131/202, Data 58/135, Interface 167/349, Mapping 144/241 and Governance 165/536. The engine's ONTOLOGY graphs and the existing BIAN ASSERTIONS, EVIDENCE and DIAGNOSTICS graphs preserve their roles. The Maven distribution verifier and the BIAN architecture, pilot and release-acceptance tests passed. The protected diagnostic file retains all 58 diagnostics, including the 18 unresolved operations.

## Packaging and commands

The packaged ontology JAR contains the declarative manifest and the twelve shape files at their listed classpath locations. An independent ZIP comparison matched all 242 protected files, both alignment resources and the validation manifest and its twelve shape pins. A separate Java 27 consumer used only packaged engine, ontology and dependency JARs. It required JAR URLs for the manifest and all shape files, opened the default engine, and validated the 115-triple Core named graph through the facade. The detached result retained its snapshot, selected graph and shape capture identities and reported COMPLETE with Apache Jena SHACL 5.5.0. This last probe verifies selection and packaging; the populated scenario tests provide the instance coverage.

```powershell
git status --short --untracked-files=all
git rev-parse HEAD
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-27.0.1.0.2"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am test '-Dtest=ValidationCompositionIntegrationTest,AlignmentCollectionIntegrationTest' '-Dsurefire.failIfNoSpecifiedTests=false'
mvn -o -pl libraries/karabakom-engine -am clean package
git diff --check
```

Python hashlib compared the original working-tree path set and file bytes against the previous acceptance inventory, then inspected the packaged entries with ZipFile. The nine new test methods execute through the existing SHACL engine and the existing alignment integration tests reuse the external verification procedure.

## Boundaries for future consumers

Selecting profiles also selects assumptions about the completeness of an asserted graph. Independent models need an application-owned capture identity for replay. A generic context, a represented slot or a review with complete metadata supplies inspectable evidence. Financial meaning, trust in the representation and reviewer, authorization to publish and eligibility for a specific discovery request remain separate decisions. No later implementation step is included.
