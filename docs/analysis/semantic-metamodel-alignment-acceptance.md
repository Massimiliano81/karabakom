# Step 13.9 acceptance ? External ontology alignment

## 1. Executive summary

One optional banking collection adds three pinned references and two unreviewed directional associations. Existing ontology loading, graph selection and BIAN diagnostics retain their accepted inventories. Source identity, structural conformance and semantic approval have separate evidence below.

## 2. Initial repository state

The working tree was clean at `db229f42d5ebffe1d57733d17450acf0fad11cd7`, including untracked-file inspection. The baseline uses working-copy bytes. No production Java, dependencies, ontology modules, profiles, external files, root or catalog changed.

## 3. Baseline verification

The requested clean test reactor passed on Eclipse Temurin 27.0.1.0.2 with Maven 3.9.11. The shell's default Maven selected Java 21, so both reactor invocations explicitly set JAVA_HOME and PATH. The 240 paths in the Step 13.8 pre-implementation manifest matched. The accepted Governance module and profile account for the two additional paths.

## 4. Alignment architecture

ADR 0017 selects ordinary RDF through explicit classpath loading. Core supplies edition identity and term citation. Mapping supplies directional, revision-scoped claims. Source definitions retain their external identity and graph role. Proposed associations coexist with organization-specific assertions only in a caller-composed snapshot.

## 5. Candidate register summary

The [register](alignment-candidates.json) records eleven source-to-target assessments. It includes alternatives involving the same external target because a role association and an equivalence proposal have different consequences. Dispositions apply to candidate designs, independently of any owner review.

## 6. Verified FIBO terms

The Loans document declares `hasLoanBalance` as an OWL object property under both `hasOutstandingAmount` and `hasBalance`. Its definition qualifies principal by loan and date. The historical claim identifies the principal amount role of that relationship. A decimal omits the subject and currency context, and an aggregate amount has different grain.

## 7. Verified BIAN terms

In the independent 0.3.0 representation, ServiceDomain and BusinessCapability specialize ArchitecturalElement in landscape. ServiceOperation specializes ArchitecturalElement in service-design. Its action concerns an asset in a domain's responsibility. The two inspected available-1 records identify Servicing Activity Analysis and Operations Log. Only the former appears in the scenario graph. A domain can describe functional context without identifying a deployed SoftwareService, an offering or a compatible contract. No architectural operation was recovered from a technical label.

## 8. Verified OMG terms

Commons IdentificationScheme specializes Arrangement and describes constraints for minting identifiers. Commons Classifier, ClassificationScheme and Designation have distinct subjects from scoped Governance declarations and Mapping endpoint properties. MVF VocabularyEntry and LCC Language concern vocabulary and language context. The candidate register contains their exact dated ontology version IRIs.

## 9. Exact source document metadata

The [manifest](../../ontology/karabakom-ontology/src/main/resources/mappings/alignment-manifest.json) pins both catalog aliases, entity kind, external release, relative path and SHA-256 for each implemented reference. All eleven register entries include the corresponding metadata and English declaration evidence. Versions come from the documents themselves. For example Commons Identifiers in distribution 1.3 declares the 20221101 version.

## 10. Implemented alignment resources

`mappings/banking.ttl` contains the complete 64-triple RDF payload. `mappings/alignment-manifest.json` describes its selection and content. The stable collection and its 0.1.0-SNAPSHOT edition are separate resources. Both native and relation vocabulary editions are pinned. The Turtle SHA-256 is `d796a23b61762546d65fa39eed317604daec8d367e93e994ac847af30b0e1ce5`.

## 11. Relation semantics and context

`closingMeaning ? balanceRole` associates an individual closing-principal designation with the dated principal role. `function ? domainType` associates a servicing responsibility designation with landscape context. Each claim uses RELATED in ADR 0015's source-to-target sense. Core citations identify an external term and edition independently of relation choice. No assertion gives the scheme citation a second mapping participant.

## 12. Review states and evidence

Both production revisions lack a MappingReview. Source digests document the representations inspected. Synthetic review, issuer, workpaper and policy edition occur only in the test snapshot. A passing shape result supplies neither reviewer authority nor evidence authenticity.

## 13. Formal OWL axiom inventory

Zero identity, equivalence and subsumption axioms. The collection contributes no imports. OWL Micro exercise includes a second edge to check that no reverse or composed claim appears. These observations apply to the tested graph and engine profile.

## 14. Deferred or rejected candidates

Six candidates are deferred pending additional participants or lexical context: business capability, service operation, classification scheme, designation, vocabulary entry and language. Two interpretations are rejected on semantic grounds: identifying a classification assignment with a classifier, and identifying scalar principal with the full loan relationship. No approval or rejection event was manufactured in RDF.

## 15. Banking scenarios

| Case | Evidence in the explicit snapshot |
|---|---|
| A | Contract slot and schema member cite the same FIBO reference. Loan key, currency, date and grain qualify the historical amount. |
| B | Synthetic analysis capability cites ServiceDomain and a witnessed snapshot record. Provider declaration and contract commitment are absent. |
| C | Two local schemes cite Commons but have distinct naming authorities. |
| D | Historical and operational amounts share a reference and retain their different temporal bases. |
| E | The risk field has the principal-plus-interest-and-fees role. It receives no principal reference. The accepted Mapping tests also compare identical field labels and datatypes. |
| F | A third synthetic schema revision supersedes the second. The earlier Mapping target still names the first schema member and owner. |
| G | A synthetic review points to one release revision. A synthetic successor receives no review. |
| H | Injected defects distinguish malformed structure, mismatched source metadata and an unsupported semantic claim. |

## 16. Structural validation findings

Core, Mapping and Governance profiles conform on the edition and on the synthetic review snapshot with participant descriptions. The initial focused test exposed an omitted Data history in the synthetic snapshot. Including the accepted Data closure and fixture resolved the missing participants. Two targets and a context with no business purpose each fail structural validation. Removing the entire optional context and selecting EXACT can still pass structural SHACL. The register rejects scalar equivalence and the edition requires contextual association.

## 17. Source-resolution verification

Both aliases resolve locally to the pinned path. The test hashes the bytes, checks ontology type and version assertion, and verifies the intended entity declaration in that document alone. The unknown term, wrong entity kind, ontology alias substituted for its version and false digest each fail technical checks.

## 18. Graph isolation verification

The inspected collection is absent from the default semantic union. The root/graph tests measure all ontology and supplementary data, and the fixture adds external assertions to a separate Jena Model. The following graph roles and IRIs apply before and after.

| Graph IRI | Role |
|---|---|
| `urn:karabakom:graph:ontology:karabakom-root` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-core` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-asset` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-capability` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-data` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-interface` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-mapping` | ONTOLOGY |
| `urn:karabakom:graph:ontology:karabakom-governance` | ONTOLOGY |
| `urn:bian:available-1:vocabulary` | ONTOLOGY |
| `urn:karabakom:graph:ontology:fibo` | ONTOLOGY |
| `urn:karabakom:graph:ontology:omg-commons` | ONTOLOGY |
| `urn:karabakom:graph:ontology:omg-mvf` | ONTOLOGY |
| `urn:karabakom:graph:ontology:omg-lcc` | ONTOLOGY |
| `urn:bian:available-1:assertions` | ASSERTIONS |
| `urn:bian:available-1:evidence` | EVIDENCE |
| `urn:bian:available-1:diagnostics` | DIAGNOSTICS |

## 19. Packaging and manifest verification

The offline package build executes the alignment tests with the ontology JAR on the Surefire classpath. Manifest payload membership, media type, digest, release identities, vocabulary and profile list are checked against the selected edition. An independent ZIP entry comparison verifies the manifest, Turtle and every protected resource in the packaged ontology JAR.

## 20. Native and external artifact integrity

The [working-tree checksum inventory](semantic-metamodel-alignment-baseline.sha256) lists all 228 external paths and all fourteen native paths. The after-build path set and all byte digests match. Checkout rules preserve LF on the pinned alignment and FIBO Loans payloads. BIAN and OMG already have byte-preserving Git attributes.

## 21. BIAN distribution verification

The existing Maven verifier checked the original 27-resource distribution. The facade tests exercised architecture, pilot and release-acceptance profiles. Of 58 diagnostics, 18 report unverified operation mappings, 18 unverified landscape memberships, 18 missing architectural identifiers and four unresolved local references. The 18 affected operations remain diagnostic results. The source pin covers their individual identities and evidence paths.

## 22. Created and modified files

- Modified `.gitattributes`
- Modified `docs/semantic-metamodel-ontology-reuse.md`
- Modified `docs/semantic-metamodel.md`
- Created `docs/adr/0017-release-managed-alignments.md`
- Created `docs/analysis/alignment-candidates.json`
- Created `docs/analysis/semantic-metamodel-alignment-acceptance.md`
- Created `docs/analysis/semantic-metamodel-alignment-baseline.sha256`
- Created `docs/semantic-metamodel-alignments.md`
- Created `libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/AlignmentCollectionIntegrationTest.java`
- Created `libraries/karabakom-engine/src/test/resources/alignment/banking.ttl`
- Created `libraries/karabakom-engine/src/test/resources/alignment/inspect.rq`
- Created `ontology/karabakom-ontology/src/main/resources/mappings/alignment-manifest.json`
- Created `ontology/karabakom-ontology/src/main/resources/mappings/banking.ttl`

## 23. Executed verification commands

```powershell
git status --short --untracked-files=all
git rev-parse HEAD
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-27.0.1.0.2"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
mvn -pl libraries/karabakom-engine -am clean test
mvn -o -pl libraries/karabakom-engine -am test '-Dtest=AlignmentCollectionIntegrationTest' '-Dsurefire.failIfNoSpecifiedTests=false'
mvn -o -pl libraries/karabakom-engine -am clean package
git diff --check
```

Python hashlib enumerated the three protected resource directories. ElementTree followed local catalog entries and inspected Surefire evidence. ZipFile compared packaged bytes against the SHA-256 inventory.

## 24. Tests before and after

| Reactor | Passed | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| Initial clean test | 482 | 0 | 0 | 0 |
| Final offline clean package | 489 | 0 | 0 | 0 |

All seven AlignmentCollectionIntegrationTest methods passed. The existing suites ran in the same reactor.

## 25. Default inventories before and after

| Measure | Before | After |
|---|---:|---:|
| Ontology documents | 202 | 202 |
| Catalog mappings | 404 | 404 |
| Ontology families | 13 | 13 |
| Named graphs | 16 | 16 |
| Ontology union triples | 155,960 | 155,960 |
| Stored quads | 164,927 | 164,927 |
| Unresolved imports | 0 | 0 |

Native ontology/profile counts in both runs were Core 115/99, Asset 39/35, Capability 131/202, Data 58/135, Interface 167/349, Mapping 144/241 and Governance 165/536.

## 26. Optional alignment inventory

| Measure | Count |
|---|---:|
| Collections | 1 |
| Candidates | 11 |
| Qualified references | 3 |
| Qualified mappings / exact mapping revisions | 2 / 2 |
| Unreviewed / approved mappings | 2 / 0 |
| Reference-only / deferred / rejected candidates | 1 / 6 / 2 |
| Alignment triples / formal alignment axioms | 64 / 0 |

## 27. Acceptance criteria matrix

| Criterion | Evidence |
|---|---|
| Architecture, native boundaries and historical identities | ADR 0017, unchanged imports, independent resource and revision IRIs, scenario F |
| Reproducible releases, source kinds and declarations | Catalog, manifest, working-tree and JAR verification |
| Financial roles, functional context and OMG reuse | Candidate register, scenarios A?E, executed ASK |
| Direction, scope, reviews and logical consequences | Structural mutations, OWL Micro counterexamples, revision-specific review query |
| Graph isolation, default behavior and packaged loading | Full reactor, exact inventory, semantic-union ASK and classpath checks |
| Native and external integrity, BIAN diagnostics and profiles | Path/digest equality, existing distribution verifier, graph and facade tests |
| Offline regression suite, limited scope and deferred work | Offline package run, file inventory, six deferred candidates |

## 28. Known limitations

No deployment or authority can be inferred from these assertions. In particular, qualified role associations do not verify currency compatibility or eligibility to substitute one historical observation for another. Admission of independent BIAN data remains limited to local-candidate use. Future consumers must retain exact representation bytes to replay a snapshot.

## 29. Acceptance decision

**PASS for Step 13.9.** The offline reactor, independent byte checks, graph inventories and scenario results satisfy the acceptance criteria. The two associations remain unreviewed.

## 30. Recommendation for Step 13.10

Exercise structural constraints against separately identified data and shape captures. Report failed source resolution, incomplete participant context and semantic review as separate outcomes. Carry the optional collection into validation only through explicit selection.
