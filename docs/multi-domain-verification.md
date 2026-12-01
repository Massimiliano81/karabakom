# Step 16.1 verification record

## Repository and scope

The initial checkout was `main` at `51acfecf1aabc1ff3524444fd692f3e4fd00574b` (Domain Setup), tracking `origin/main`. The accepted Step 16 implementation was an overlay on that commit. The index was empty. Existing edits covered README, banking YAML, the setup, metamodel, alignment and competency guides, Composition.java, the banking descriptor, SetupCheck.java and verify.py. The banking pack guide was untracked. Those files and the historical acceptance records remain in place. During the work the IDE also added module encoding entries to its project file.

The extension reuses the native schema and root, catalog and source classifier, dependency traversal, explicit selection, lock writer, startup verifier, document index, graph-scoped SPARQL, SHACL profiles and independent-JVM verifier. Resource-only JARs supply all new production functionality. The Maven reactor adds five children under `ontology/`. The runtime Maven tree of engine contains the native ontology. Setup reaches it through engine. Optional FIBO, BIAN and banking alignment dependencies belong to historical recipes or test classpaths. IOF alone adds a new artifact dependency, on BFO.

## Admission and inventory

[Pack definitions, admission matrix, rejected candidates, upstream URLs, notices, insurance term inventory and reference scenarios](multi-domain-packs.md)

Within each new module, `src/main/resources/external/<id>/` contains the admitted payloads and notices, `catalog/` holds resolution and source metadata, and `META-INF/karabakom/` holds discovery metadata. The manifests below identify the source for every artifact and its SHA-256. IOF and BFO additionally pin each original RDF/XML blob. The distribution release pin for SAREF follows the manufacturing extension. Its source graphs individually pin the core, building and industrial versions.

| Distribution | Pin | Source documents | Catalog and source inventory |
|---|---|---|---|
| bfo | 2020 | bfo.rdf | [Catalog](../ontology/karabakom-ontology-bfo/src/main/resources/catalog/bfo.xml) · [Sources](../ontology/karabakom-ontology-bfo/src/main/resources/catalog/bfo-sources.json) |
| iof | 202502 | SupplyChain.rdf, Core.rdf, AnnotationVocabulary.rdf | [Catalog](../ontology/karabakom-ontology-iof/src/main/resources/catalog/iof.xml) · [Sources](../ontology/karabakom-ontology-iof/src/main/resources/catalog/iof-sources.json) |
| saref | 2.1.1 | saref4inma.ttl, core.ttl, saref4bldg.ttl | [Catalog](../ontology/karabakom-ontology-saref/src/main/resources/catalog/saref.xml) · [Sources](../ontology/karabakom-ontology-saref/src/main/resources/catalog/saref-sources.json) |
| ssn | 2017-10-19 | ssn.ttl, sosa.ttl | [Catalog](../ontology/karabakom-ontology-ssn/src/main/resources/catalog/ssn.xml) · [Sources](../ontology/karabakom-ontology-ssn/src/main/resources/catalog/ssn-sources.json) |
| insurance | 0.1.0 | iro-core.ttl | [Catalog](../ontology/karabakom-ontology-insurance/src/main/resources/catalog/insurance.xml) · [Sources](../ontology/karabakom-ontology-insurance/src/main/resources/catalog/insurance-sources.json) |

## Packaged installations

The table records independent consumer measurements. Each row includes the mandatory native root. The manufacturing and insurance recipes select the core profile. Banking selects the banking-alignment profile with its core, governance and mapping prerequisites. The other test installations use their configured default profile selections. The cross-domain test uses the default entries of IOF, SAREF, SSN, insurance and FIBO. The engine classifies only the reached documents, retaining the existing supplementary graph roles.

| Installation | Explicit selection beyond native and required artifacts | Documents | Graphs | Quads | Composition identity |
|---|---|---:|---:|---:|---|
| karabakom.example | native | 8 | 8 | 829 | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` |
| financial | FIBO default → OMG | 194 | 12 | 155,484 | `a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036` |
| bian | BIAN default | 16 | 12 | 10,266 | `7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304` |
| omg-classifiers | OMG classifiers | 13 | 9 | 1,364 | `08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494` |
| manufacturing | IOF supplychain, SAREF saref4inma, SSN ssn → BFO | 17 | 14 | 13,743 | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` |
| insurance | FIBO default, insurance iro-core → OMG | 195 | 13 | 155,595 | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` |
| bfo | BFO default | 9 | 9 | 2,209 | `0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455` |
| ssn | SSN default | 10 | 9 | 1,642 | `84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab` |
| saref | SAREF default | 11 | 11 | 4,733 | `20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186` |
| iof | IOF default → BFO | 12 | 10 | 9,026 | `eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6` |
| iro | Insurance default | 9 | 9 | 940 | `6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689` |
| cross-domain | IOF, SAREF, SSN, insurance, FIBO defaults → BFO, OMG | 204 | 19 | 168,509 | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` |
| banking | FIBO, BIAN and banking alignments → OMG | 202 | 17 | 164,985 | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` |

Apply and startup run in separate processes with reversed artifact order. The harness compares the full document index and provenance and tests isomorphism for each named graph. Native and configured banking also verify their existing locks with every optional artifact on the classpath. The historical explicit banking engine recipe and configured banking pack have separate assertions and separate expected graph inventories.

## Scenario evidence

| Question | Executable check |
|---|---|
| What identifies a production machine, and which interface returns equipment details? | The machine provider exposes an input identifier scheme and an output field citing ProductionEquipment. The slot query returns the exact offering, contract and binding revisions. |
| Can a raw observation be distinguished from an hourly mean? | The established machine-temperature scenario inspects unit, time basis, feature and grain. The new fixture cites SOSA classes for the individual observation and feature. The fourth-provider fixture runs against the same query. |
| Which batch does the lot identifier identify, and can the provider describe transported cargo? | The input cites IOF Identifier. Distinct result slots cite SAREF4INMA ItemBatch and IOF Supply Chain Cargo. The optional cargo field has a binding correspondence. |
| Which insurance terms resolve upstream? | The policy output cites FIBO InsurancePolicy and the undertaking output cites IRO InsuranceUndertaking. The coverage and claim-status result slots cite declared enterprise-local DataElements. |
| Does governance imply wire support? | The undertaking fixture records a scoped authority declaration. Each provider declares its input scheme separately from its represented output field. The inspection expects unknown technical support for the inputs. |

## Negative regressions and hygiene

The packaged tests exercise a missing BFO JAR, a BFO catalog advertising a different version under its stable identity, an unknown entry, a missing distribution, an unsupported release, a broken catalog target, changed BFO bytes, missing classification, conflicting catalog declarations and document identities, and changed accepted bytes. The engine's alignment regression exercises invalid semantic references. The startup tests detect unapplied intent and the lock remains intact after failed application. Fixture modifications happen in temporary JARs. The positive factory and insurance inspections check cited class declarations in the selected vocabulary.

The maintained examples include the original isolated Classifiers case under its own name. The old active description of manufacturing as the Classifiers-only selection was replaced. The root architecture diagram, reactor tree, installation examples, distribution inventory and competency documentation point to the implemented configurations. The new payloads are referenced through catalogs, manifest support or integrity indexes. Source originals used for derivation remain part of the provenance record. The harness checks unique packaged resource paths except for the intentionally repeated discovery index, and compares packaged bytes to the resource tree. No deletion of historical code, public APIs, accepted test fixtures or manifests was warranted.

Acquisition checkouts and build logs were kept outside the repository. Automatic approval review blocked recursive removal of the task-specific Windows Temp directory after verification. Its contents are outside the reactor and packaged artifacts.

## Acceptance

| Acceptance item | Result |
|---|---|
| Temurin 27.0.1.0.2, Maven 3.9.11, offline clean verify | PASS. Engine 511 and Setup 18. Total 529 with zero failures, errors or skips. |
| Packaged acceptance | PASS. Thirteen configured installations, two independent JVMs per installation, plus historical engine-only scenarios and negative CLI cases. The new acceptance checks run outside Surefire. No tests were removed or consolidated. |
| Production boundaries | PASS. Offline Maven runtime dependency trees retain native-only ontology dependencies for engine and setup. |
| Native inventory | PASS. Seven modules, 51 OWL classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 metamodel triples. Native default stores 829 quads. |
| Upstream bytes and compatibility | PASS. Ten admitted documents, seventeen distinct stable/version aliases, all direct import targets present. Original IOF/BFO bytes and isomorphic loading copies are pinned. |
| Hygiene | PASS. Full working diff reviewed, new descriptor, catalog, support and digest references checked, git diff whitespace check passed. Historical manifests and acceptance evidence preserved. |
| Manufacturing Domain Pack | PASS. Equipment, observations, production batch and cargo references resolve in the offline composition. |
| Insurance Domain Pack | CONDITIONAL PASS. General financial semantics and register coverage are executable. Detailed policy coverage, claims, products and treaty semantics remain limited. |
| Overall extension | PASS under the stated partial-insurance admission criterion. The remaining sector vocabulary gaps do not block Enterprise ABox Persistence. Persistence remains a separate roadmap step. |

