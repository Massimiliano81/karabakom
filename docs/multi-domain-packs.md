# Sector ontology packages

The Java provider rehearsal registers the insurance and manufacturing descriptions separately and together in a combined installation. Both provider processes use the same SDK classpath. [Multi-domain provider examples](provider-sdk.md#execute-the-examples)

The recipes use format 1 administrator intent and artifact version `0.1.0-SNAPSHOT`. Copy the relevant YAML to the installation directory as `karabakom.yaml`. Use the existing Setup CLI to list the installed distributions, plan, apply and verify. Startup recomputes the lock against local resources. Adding a JAR makes its descriptor discoverable. Selection determines which graphs enter the dataset. [Installation guide](domain-setup.md)

## Manufacturing 1.0.0

`org.karabakom.manufacturing` selects native, IOF Supply Chain, SAREF4INMA and SSN. The recipe requests the core SHACL profile. It covers equipment identifiers, production equipment and item batches, supply-chain roles, observations and features of interest. The previous OMG Classifiers example remains an independent shared-vocabulary regression. [Manufacturing YAML](../config/manufacturing.yaml) · [Classifiers YAML](../config/omg-classifiers.yaml)

| Distribution | Declared ontology and exact OWL dependencies | Artifact dependency |
|---|---|---|
| IOF 202502 | SupplyChain → Core → AnnotationVocabulary and BFO 2020. Both IOF import targets use version IRIs. | IOF → BFO |
| BFO 2020 | BFO, no imports | None |
| ETSI SAREF | SAREF4INMA 2.1.1 → Core 4.1.1 and SAREF4BLDG 2.1.1. BLDG → Core 4.1.1. | All three documents in SAREF |
| W3C/OGC Recommendation 2017-10-19 | SSN → SOSA. SOSA has no imports. Neither declares an OWL version IRI. | Both documents in SSN |
| IRO 0.1.0 | IRO core, no imports or OWL version IRI | None |
| FIBO 2026Q3 | Existing production closure and its reached OMG documents | FIBO → OMG |

The native root is mandatory in every installation. Each new JAR provides one `catalog/<id>.xml`, a source classification manifest, a descriptor indexed by `META-INF/karabakom/distributions`, and `external/<id>/SHA256SUMS`. Manifests list original download URLs, exact identities, version aliases, immediate imports and digests for every document. Each source family owns a distinct ontology graph. The three SAREF documents have separate graphs so each retains its own source version. The native Mapping and Governance modules remain available to describe local assertions. The recipes introduce no formal cross-vocabulary alignments.

### Acquisition and admission

| Candidate | Decision | Evidence and redistribution |
|---|---|---|
| IOF Core, annotation vocabulary and Supply Chain | ADMITTED_NATIVE_RDF_OWL | Release_202502, commit `237af4fc7c66e3801faa4c65876b4327b62a5029`. All three ontology headers declare Released. The repository overview still describes Supply Chain as provisional. Retain the IOF MIT notice. [Tagged release](https://github.com/iofoundry/ontology/tree/Release_202502) |
| BFO | ADMITTED_NATIVE_RDF_OWL | The IOF Core catalog maps its BFO version import to the release's cached BFO 2020 RDF/XML. That document identifies the BFO authors and CC BY 4.0. The optional BFO JAR retains attribution and identifies the serialization change. [IOF catalog](https://github.com/iofoundry/ontology/blob/Release_202502/core/catalog-v001.xml) · [BFO publisher](https://github.com/bfo-ontology/bfo-2020) |
| ETSI | ADMITTED_NATIVE_RDF_OWL | Versioned Turtle payloads. The INMA imports determine both required releases. All three reference the ETSI software license. The separate project notices preserve copyright, BSD redistribution conditions and disclaimer. [INMA](https://saref.etsi.org/saref4inma/v2.1.1/) · [BLDG](https://saref.etsi.org/saref4bldg/v2.1.1/) · [Core](https://saref.etsi.org/core/v4.1.1/) · [License](https://forge.etsi.org/etsi-software-license) |
| SSN and SOSA | ADMITTED_NATIVE_RDF_OWL | Recommendation-date integrated Turtle sources at `de09c8175fba1b29b7860189aa60fa2eca146d8a`. Preserve W3C/OGC 2017 copyright, license notices and disclaimers. The optional alignment, system capability and example graphs fall outside the import closure. [Recommendation](https://www.w3.org/TR/2017/REC-vocab-ssn-20171019/) · [RDF sources](https://github.com/w3c/sdw/tree/de09c8175fba1b29b7860189aa60fa2eca146d8a/ssn/integrated) |
| Additional industrial vocabularies | OUT_OF_SCOPE | The selected ontologies answer the equipment, observation and production batch questions. The scenario's Celsius unit, identifier schemes and hourly aggregation grain are explicit local designations. |

IOF's original RDF/XML files, including its BFO dependency, declare internal entities. The engine's XML guard rejects DOCTYPE. During acquisition, RDFLib 7.6.0 parsed each Git blob with literal normalization disabled, wrote Turtle, parsed the result and verified graph isomorphism. The JAR preserves both the original and the loading serialization. Both are pinned. The catalog resolves the stable and version IRIs to a single loading document. This accounts for four additional original files without increasing the ontology document count. BFO resides only in its own artifact.

### Reference inspections

The packaged consumer adds test descriptions to a detached model of the selected graph. The equipment input uses the plant machine key and returns a result citing SAREF4INMA ProductionEquipment. The batch input identifies a lot, cites IOF Identifier and returns an ItemBatch. Its optional cargo result cites IOF Supply Chain Cargo and has its own field correspondence. The temperature fixture distinguishes a measurement at one machine and instant from a historian's hourly mean and window end. The added references identify the individual observation grain and the machine as a feature of interest. The existing provider-slot query exposes the exact contract, binding, unit, time basis, grain and field support. Adding the fourth provider changes the temperature provider count from three to four.

## Limited insurance 1.0.0

`org.karabakom.insurance` selects native, the FIBO production entry and the IRO register core. FIBO brings the existing OMG catalog. The core profile applies. The insurance-specific JAR contains only the released register vocabulary and its accompanying license. [Insurance YAML](../config/insurance.yaml)

| Candidate | Decision | Findings |
|---|---|---|
| FIBO and OMG | REUSE_EXISTING_DISTRIBUTION | Production FIBO 2026Q3 and existing compatible OMG releases provide financial contracts, amounts, legal entities and policy roles. |
| Insurance Register Ontology | ADMITTED_NATIVE_RDF_OWL | Fabio Rovai, v0.1.0, commit `164854d4ef1a0e3db3a0b652a490f599386c74a8`. The Turtle ontology and scoped LICENSE assign CC BY 4.0 to vocabulary. MIT applies to pipeline code. Retain author, license link and original notice. Register rows, LEI records, reports and SKOS registries are outside the pack. [Source and license](https://github.com/fabio-rovai/insurance-register-ontology/tree/v0.1.0) |
| Schema4i | CONVERSION_REQUIRED | Inspected commit `2c5c8d380438029052f8ffa36b80799570a49096`, dated 2026-11-11. The repository distinguishes published and pending definitions. For example, HealthCoverage has a base type, documentation, examples and a JSON-LD 1.1 context referencing Schema.org. Its build produces contexts. No pinned RDF vocabulary graph with an ontology identity was established. The schema license is CC BY-SA 3.0. [Repository](https://github.com/b-ox/schema4i.org) · [Website](https://schema4i.org/) |
| Global Insurance Ontology | CONVERSION_REQUIRED | Riskine's Apache-2.0 data model at `4cd6876ac305e5e10adeefc400548dc6e96b0a0f` describes insurance API resources using JSON Schema. A future mapping would need curated identifiers, source pointers and versioned mappings for reviewed concepts. JSON validation requirements, alternatives and closed object shapes require separate constraint semantics. Each release would require reviewing schema changes, regenerating mappings and rerunning competency checks. [Repository](https://github.com/riskine/ontology) |
| ACORD | LICENSE_RESTRICTED | The public overview describes capability, process, information and product models covering parties, policies and claims. Model access requires subscription or membership terms. No open redistribution grant was established. Only the public description was consulted. [Reference Architecture](https://www.acord.org/standards-architecture/reference-architecture) |

### Verified coverage

FIBO term identifiers below append the named local part to the indicated ontology IRI. The FIBO path prefix is `https://spec.edmcouncil.org/fibo/ontology/`.

| Ontology path or IRI | Verified vocabulary and limits |
|---|---|
| `FBC/DebtAndEquities/Guaranty/` | InsurancePolicy, Insurer, Policyholder, Guaranty and InsuranceBackedGuaranty. InsurancePolicy is a WrittenContract. Its definition discusses an insurance agreement, indemnity cover, risks and premium payment. These mentions do not supply a structured coverage, peril or premium schedule. |
| `FND/Agreements/Agreements/`, `FND/Agreements/Contracts/` | Beneficiary and WrittenContract, respectively. General agreement and contract semantics. |
| `FBC/FunctionalEntities/FinancialServicesEntities/` | InsuranceCompany, InsuranceService and RiskPoolingInstitution. General service and organization semantics. |
| `FBC/DebtAndEquities/Debt/`, `FBC/ProductsAndServices/FinancialProductsAndServices/` | CreditAgreement and FinancialProduct give financial contract and product context. The more general Product class is in `FND/ProductsAndServices/ProductsAndServices/`. |
| `FND/Accounting/CurrencyAmount/` | MonetaryAmount supports amount descriptions. The BasketIndices property's market premium has different semantics from an insurance premium. |
| `https://www.omg.org/spec/Commons/Organizations/` | LegalEntity. Existing OMG identifiers and organizations remain shared. |
| `https://gov.tesseract.academy/def/insurance` | Terms use the fragment namespace. InsuranceUndertaking covers both insurers and reinsurers. Registration, SupervisoryAuthority, LEI and CrossBorderOperation support register and authorization descriptions. The OWL class does not distinguish a pure reinsurer or represent a reinsurance treaty. |

Policy and undertaking providers cite the matching FIBO and IRO classes. The coverage and claim-status providers use explicit enterprise-local DataElement definitions. All four bind a revision-one contract and offering to a revision-one REST binding with a represented result. The register authority assertion is a synthetic scoped declaration. A declared identifier scheme or governance role alone does not establish technical field support. The scenarios contain no customer records. Product catalogs, policy-level coverage rules, claims adjudication and reinsurance agreements remain gaps.

## Compatibility and reproduction

Run `mvn -o -B clean verify` on Temurin 27, then `python tests/packaging/verify.py --setup-persistence-only` with that JDK's JAVA_HOME. The harness launches separate JVMs for apply and restart, reverses JAR order, compares document provenance and named graph isomorphism, and checks JAR payloads against source bytes. The two industry recipes share the native root. The industrial OWL closure has no imports into OMG, FIBO or IRO. Existing OMG releases remain those selected by FIBO. The engine and setup have no production dependencies on the new modules. The harness exercises an incompatible BFO version catalog and a missing BFO artifact.

The persistence harness also creates independent manufacturing and limited-insurance stores, then commits both sets of provider descriptions under a combined composition. The tests supplement the compact inspection fixtures with the interface and schema fields required by complete-native validation. [Enterprise persistence](enterprise-persistence.md)

The registry verification consumer admits and publishes the synthetic native, loan, policy, claim, equipment and observation descriptions under the same workflow. The combined installation assigns the insurance and manufacturing packets to separate provider clients. Each run compares the union of published registry graphs with the admitted RDF and replays its outcomes after cold reload. [Registry workflow](semantic-registry.md)

## Runtime availability

Insurance and manufacturing providers may register replicas in the same installation. A provider announces only the exact offerings and bindings supported by each replica. Published observations retain their original grain and time basis. Each provider has separate administrative assignments and generation-fenced leases. [Runtime configuration and availability](runtime-registry.md)

## Semantic Discovery qualification

Insurance and manufacturing share the same contract evaluator and search operation. The combined installation exercises an insurance-only consumer grant against a request for manufacturing metadata. Sector selection supplies vocabulary. Discovery rights come from the explicit consumer grant.

## Retail and E-commerce

D34.8 provides a [combined recipe](../config/retail.yaml) and two independent local distributions. Either selected root supplies the RETAIL sector. Selecting both yields one sector with two distinct sources. Studio displays the sector in English and Italian. A provider acquires a domain only through the existing verified reference and graph checks. A provider name or commercial keyword alone cannot classify it.

| Distribution | Evidence and scope | Source |
| --- | --- | --- |
| gs1 | Trade items and GTIN, products included in offers, price value, price currency and discounts | [GS1 Web Vocabulary 1.19.0](https://ref.gs1.org/voc/data/1.19.0/gs1Voc.ttl), OWL versionInfo 1.19, unchanged Turtle, Apache-2.0 |
| goodrelations | Commercial offerings, business functions, methods of payment and price specifications | [GoodRelations 1.0](https://www.heppnetz.de/ontologies/goodrelations/v1.owl), 2011-10-01, unchanged RDF/XML, CC BY 3.0 |

This work is based on the GoodRelations ontology, developed by Martin Hepp. [GoodRelations](http://purl.org/goodrelations/) · [Attribution and retained notices](../THIRD-PARTY-NOTICES) · [Inventory](../licenses/ontology-inventory.csv).

### Install and verify

1. Build the [GS1](../ontology/karabakom-ontology-gs1/) and [GoodRelations](../ontology/karabakom-ontology-goodrelations/) modules with the Maven reactor. Put only the desired JARs on the server classpath before startup. Each includes its own catalog, source manifest, checksum list and license. Neither has OWL imports or an OWL version IRI. The distribution release and byte pins identify each edition.
2. For a fresh fixed baseline, follow [domain setup](domain-setup.md) with the combined recipe. Remove the unused selection for a single source. Setup-selected roots belong to the baseline. For management via Studio, keep the initial configuration Native-only and follow the [reviewed installation and activation workflow](administrative-ontologies-api.md#d347-studio-administration). Presence on the classpath leaves a root available. Installing it leaves it inactive until separately confirmed and verified on restart.
3. Check Registry composition after restart. RETAIL remains while either root is selected. Removing a required JAR from an accepted configuration prevents verification. Back up before changes. The existing usage and migration restrictions apply.

An item offered points from a GS1 offer to its product. A GTIN identifies the trade item. The price value and currency remain separate properties. A GoodRelations price specification stays in its own namespace. No new cross-vocabulary equivalence, standards download, identifier allocation, GS1 lookup, GPC data, automatic publication or AI inference is introduced.

### D34.8 evidence and limits

The offline Java 27 build exercised sector selection, lexical policy, administrative HTTP and lifecycle regressions. [RetailPackTest](../libraries/karabakom-registry/src/test/java/org/karabakom/integration/RetailPackTest.java) verifies preview isolation, release mismatch, individual and joint selection, graph provenance, English labels, direction of relationships, distinct price and currency proposals and an unrelated negative query. The original source SHA-256 values match the two publisher records in the D34.1 inventory. The packaging check verified 241 ontology sources across the build, 23 project JARs and 59 pinned runtime dependencies including Studio notice verification.

The focused [packaged check](../tests/packaging/verify.py) applied the combined recipe and verified it with reversed JAR order. Both runs produced 10 documents, 10 graphs and 21,493 quads with the same composition and isomorphic graph snapshots. Omitting either module was rejected. On a disposable HTTPS installation, each root activated and deactivated across verified restarts. An initial run during packaging missed the GoodRelations sector. After the build finished, the packaged Setup JAR matched the reactor artifact and all five starts passed. The earlier mismatch was not independently isolated.

Flutter analysis, 12 focused tests and a release Web build passed. Existing D34.7 visual and desktop limits remain. The evidence covers asserted RDF and English-3 candidate selection. Full OWL consistency, sector-specific SHACL, provider-to-consumer qualification, historical duration migration, independent review and public release clearance remain outside this result. Existing licensing holds remain in force.

## Energy, IoT and Smart Buildings

D34.9 adds two optional ETSI packages and reuses three existing roots. Each recipe below includes Native. The counts come from independent packaged JVM runs with the selected JARs in forward and reverse order.

| Setup recipe | Explicit sector entries | Documents | Named graphs | Quads |
| --- | --- | ---: | ---: | ---: |
| [Energy](../config/energy.yaml) | saref4ener and saref4grid | 11 | 11 | 5,209 |
| [IoT](../config/iot.yaml) | ssn | 10 | 9 | 1,676 |
| [Smart Buildings](../config/smart-buildings.yaml) | saref/saref4bldg | 10 | 10 | 4,390 |
| [Combined](../config/energy-iot-buildings.yaml) | All four selections | 14 | 13 | 8,225 |

### Choosing sources

- For energy flexibility, use [SAREF4ENER 2.1.1](https://saref.etsi.org/saref4ener/v2.1.1/). For smart grid operations, use [SAREF4GRID 2.1.1](https://saref.etsi.org/saref4grid/v2.1.1/). Each requires the existing saref JAR. Its catalog resolves the exact [Core 4.1.1](https://saref.etsi.org/core/v4.1.1/) import once. Selecting either or both contributes one ENERGY sector. Core alone supplies no energy attribution. Keep the upstream [ENER notice](../ontology/karabakom-ontology-saref4ener/src/main/resources/external/saref4ener/LICENSE) and [GRID notice](../ontology/karabakom-ontology-saref4grid/src/main/resources/external/saref4grid/LICENSE) with the unmodified Turtle. The manifests pin the original ETSI download bytes. IEC CIM, Open Energy Ontology and protected industry data are excluded.
- For IoT, use the existing W3C/OGC 2017 SSN distribution. The ssn entry imports SOSA. The smaller sosa entry also works independently. SSN and SOSA share a family graph and 52 identical triples. A complete Manufacturing recipe already uses SSN as infrastructure and retains its previous sector classification. In that composition the shared sensor vocabulary supplies no separate IOT sector.
- For smart buildings, select saref4bldg explicitly. SAREF Core and SAREF4INMA imports alone cannot establish SMART_BUILDINGS. Attribution requires an exact building ontology reference. Setup currently accepts one explicit entry per distribution, so the existing Manufacturing selection and a separate explicit building root cannot both occupy the saref entry. A building import within Manufacturing remains available under its existing rules.

Use [Setup](domain-setup.md) for a fixed baseline or make the JARs available to a Native installation before using [Studio administration](administrative-ontologies-api.md#d347-studio-administration). Studio displays non-default entry names alongside the publisher to distinguish roots such as ETSI · core and ETSI · saref4bldg. Review dependencies before activation. Restart and refresh to see the effective sectors. The existing usage and migration restrictions remain in force.

### D34.9 verification

The [semantic tests](../libraries/karabakom-registry/src/test/java/org/karabakom/integration/EnergyIoTBuildingsTest.java) check isolated previews, disabled dependencies, sector witnesses, source graphs, English labels and deterministic matching. Contractual power limits and tariff activity calendars resolve to their respective sources. Both Core Meter and GridMeter carry the English label Meter. The bare term remains ambiguous. The matcher and thresholds are unchanged.

The focused [packaged tests](../tests/packaging/verify.py) verified equivalent graph snapshots, stable provenance and composition identities under reversed classpaths. Omitting the shared saref package failed verification. The combined composition identity is e009a61bbdd0768a8c36ad40d9c788bdfe312258507e9d819cc27d9136e22544.

The Java 27 build passed 22 selected tests. Flutter analysis, 14 selected tests and the release Web build passed. The [offline notice check](../tests/packaging/licenses.py) verified 25 project JARs, 243 ontology sources and 59 pinned runtime dependencies. The inventory and notices record source and packaging evidence. Outstanding third-party rights reviews, including the W3C/OGC release gate, remain open.

A disposable HTTPS installation exercised seven server starts. Registry returned no sectors initially, then ENERGY for either or both extensions, then IOT and SMART_BUILDINGS alongside ENERGY. Deactivation of the last energy extension left the other two sectors active. Invalid plan digests, replayed writes and missing dependency confirmation were rejected. The original setup lock stayed unchanged.

Scope covers the asserted graphs and candidate selection. Full OWL consistency, sector-specific SHACL, end-to-end provider publication and consumption, native desktop, visual acceptance, independent review and public release clearance remain outside this result.

## Healthcare

The [Healthcare recipe](../config/healthcare.yaml) selects Native and the optional `karabakom-ontology-fhir` JAR, release 5.0.0, with the core profile. A Native installation can also preview and install the local FHIR distribution through the existing ontology lifecycle. Activation and deactivation take effect on restart. The registry reports HEALTHCARE only while the root is selected. Studio displays Healthcare or Sanità.

### Schema boundary

Karabakom projection 1 preserves the original HL7 term IRIs, named OWL classes and properties, labels, and direct named subclass, subproperty, domain and range links between retained terms. The two new ontology identities prevent substitution for the original schema. The FHIR projection imports the versioned W5 projection in the same JAR. W5 has preliminary status and its original version identifier is a literal. The [generator](../tools/healthcare/project_fhir.py) checks this explicitly before emitting a separate version IRI.

| Source | Named graph | Triples |
|---|---|---:|
| [HL7 FHIR R5](https://hl7.org/fhir/R5/fhir.ttl) | urn:karabakom:graph:ontology:fhir-r5 | 10,137 |
| [HL7 W5](https://hl7.org/fhir/R5/w5.ttl) | urn:karabakom:graph:ontology:fhir-w5 | 139 |

Keep [HL7 terms](https://hl7.org/fhir/R5/license.html), [derivative notice](../ontology/karabakom-ontology-fhir/src/main/resources/external/fhir/NOTICE.txt) and [source digests](../ontology/karabakom-ontology-fhir/src/main/resources/catalog/fhir-sources.json) together. With RDFLib 7.6.0 and both original files in a separate input directory, reproduce the projection from the repository root using a fresh output directory.

```sh
python3 tools/healthcare/project_fhir.py "$HL7_R5" "$OUTPUT"
cmp "$OUTPUT/fhir.ttl" ontology/karabakom-ontology-fhir/src/main/resources/external/fhir/fhir.ttl
cmp "$OUTPUT/w5.ttl" ontology/karabakom-ontology-fhir/src/main/resources/external/fhir/w5.ttl
```

Anonymous restrictions, instance data and external code systems are excluded. Untagged labels still require corroborating identifiers. No matcher, publication rule or AI setting changes. This scope provides schema discovery only. It cannot validate FHIR resources, establish clinical equivalence or support clinical decisions.

### Restricted terminology

**Real SNOMED CT use remains on hold.** Obtain licensed access and complete [vendor licensing review](https://docs.snomed.org/snomed-ct-practical-guides/vendor-introduction-to-snomed-ct/7-licensing) for the applicable deployment and territory before processing any release. The [standalone checker](../tools/healthcare/check_snomed.py) has no server, Studio, catalog, discovery or network integration. No terminology content ships. Keep all customer material outside the checkout, build, image and logs.

In a trusted read-only directory supply the unmodified International RF2 Concept Snapshot named `sct2_Concept_Snapshot_INT_YYYYMMDD.txt` and a UTF-8 `review.json`. The following template is deliberately incomplete. A responsible operator must verify the release digest against approved evidence and record both approval references. These are local attestations. The program cannot verify legal rights, location, signatures or revocation.

```json
{
  "decision": "PENDING",
  "vendorApproval": "",
  "customerApproval": "",
  "territory": "",
  "release": "YYYYMMDD",
  "validThrough": "YYYYMMDD",
  "sha256": ""
}
```

The reviewed decision must be `APPROVED_FOR_LOCAL_LOOKUP` with two nonempty reference IDs, a two-letter uppercase territory, inclusive UTC dates and lowercase SHA-256. Use Python 3.10 or later. Pipe a single minimal JSON object with exactly three string fields into `python3 tools/healthcare/check_snomed.py --directory "$REVIEWED_DIR"`. Supply `system` equal to `http://snomed.info/sct`, `version` equal to `http://snomed.info/sct/900000000000207008/version/YYYYMMDD` for that release, and `code` as a 6–18 digit concept identifier. Never submit records, patient data or credentials.

The checker scans the whole file per query and checks the digest before answering. It accepts a strict CRLF five-column snapshot up to 128 MiB and JSON inputs up to 4 KiB each. It reports ACTIVE (0), INACTIVE (1), ABSENT (2) or REJECTED (3). Only ACTIVE confirms an active row for this identifier in this snapshot. Duplicate queried rows, invalid fields, mismatched versions, missing approval and expired reviews fail closed. There is no full RF2 validation, SCTID check-digit verification, lookup by description, extension support, subsumption, mapping or clinical interpretation.

### D34.10 verification

The [Java tests](../libraries/karabakom-registry/src/test/java/org/karabakom/integration/HealthcarePackTest.java) cover preview isolation, release mismatch, distinct Patient and patient identities, Observation inheritance across graphs, untagged label evidence, MedicationRequest matching and an unrelated negative query. Java 27 packaging passed 24 selected tests. The packaged recipe yielded 10 documents, 10 graphs and 11,139 quads in both classpath orders, with composition identity `dffdf150c48ccb8e9a4a745180d77cc963a0e4ad76eb3a3237b7c5c553ee4885`. Generation reproduced both files byte for byte and rejected a different input digest.

Three disposable HTTPS starts exercised preview, install, activation, deactivation and retirement. The sector appeared and disappeared after the respective restarts. Anonymous access, wrong acceptance digests and replayed actions were rejected. The setup lock remained unchanged. The notice check covered 26 project JARs, 245 ontology sources and 59 pinned runtime dependencies. Flutter analysis, 15 selected tests and the release Web build passed with existing translation and font warnings.

Run `python3 -m unittest discover -s tools/healthcare` for six synthetic RF2 tests. No licensed release or vendor approval was available. Real terminology qualification, independent review, visual and desktop acceptance, end-to-end provider qualification and release clearance remain open.

## Integrated qualification

D34.11 · 24 December 2026 · Level 3 · [D34.10 baseline](https://github.com/Massimiliano81/karabakom/commit/c5ba1df3c34590852513a0f992b4bf06b633dbe3)

**Overall status — NOT PASS.** This qualification changes tests and evidence only. Native remains the default. Production AI stays locked. No change to SHACL budgets, semantic thresholds, trust policy, shipped content or licensing. D34.12 and public release remain open.

### Cross-sector installations

The two [packaged setup checks](../tests/packaging/verify.py) use current editions and the banking alignment profile. Each configuration passed apply and startup in a fresh JVM, followed by verification with the JAR order reversed. The [consumer](../tests/packaging/SetupCheck.java) checks the selected sectors, nonempty roots, graph counts and snapshot consistency. The fixtures are qualification inputs only.

| Fixture | Reported sectors | Documents | Graphs | Quads | Distinct union triples |
|---|---|---:|---:|---:|---:|
| [Connected](../tests/packaging/connected.yaml) | Banking, Insurance, Retail, Energy, IoT, Smart Buildings, Healthcare | 213 | 27 | 203,398 | 194,313 |
| [Industrial](../tests/packaging/industrial.yaml) | Banking, Insurance, Manufacturing, Retail, Energy | 216 | 28 | 201,696 | 192,559 |

- Connected identity `dab2bfac885f766e6ef531a85410a3dd2581414d60ce0574a79b17c80f3baf20`. Verification rejected a missing FHIR JAR.
- Industrial identity `a606e1fd2879849b887a2654907f3a914b9e3d4b75c73f74110d62db354d472d`. Manufacturing selects SSN as infrastructure and imports building vocabulary. Neither warrants separate sector attribution here.
- The [TDB2 matching test](../libraries/karabakom-registry/src/test/java/org/karabakom/integration/IntegratedSectorsTest.java) preserves separate SOSA and FHIR Observation identities and editions. The bare label remains ambiguous. Medication Request and Contractual Power Limit retain their expected leading candidates. An unrelated query remains unmatched. These checks cover candidate selection only.

**D34.11 capacity finding — [addressed for this composition in D34.11.A](#configurable-shacl-budget).** Adding FHIR 5.0.0 to Industrial loads 218 documents, 30 graphs and 211,972 quads. The union contains 202,835 distinct triples, exceeding the [SHACL default](shacl-validation-engine.md) by 2,835. Banking alignment validation returns `INPUT_LIMIT/UNDETERMINED`. This is an unevaluated composition, with no conclusion about conformance. The first combined apply failed. A separate regression test then confirmed that the rejected change preserves the accepted lock byte for byte and that restoring the prior configuration verifies. The rejection safeguard passed. The larger combination remains unsupported at the default limit. The following D34.11.A record covers the opt-in budget.

### Lifecycle and regression

**PASS — disposable HTTPS.** Eleven server starts from Native used local administrator authentication, temporary TLS and an isolated store. Install GS1, GoodRelations, SAREF4ENER with Core, SSN, Buildings, FHIR and an internally declared English class. Activate each in that order, restarting after each transition. Deactivate GS1 while GoodRelations keeps Retail active. Deactivate FHIR, restart and retire it. Deactivate the customer import, restart and retire it. Confirm the sector list after each restart, reject anonymous inventory reads, invalid plan digests and replayed actions, and compare the original setup lock after each step. No production service or licensed data was used.

**PASS — focused packaging.** The current-edition portion of the packaging driver ran in isolation with Temurin 27.0.1.1, setup and server runtime JARs. It included Retail, both new fixtures, Healthcare, Energy, IoT, Smart Buildings and the combined energy recipe. This covers the setup portion only. The six synthetic RF2 tests and offline Studio notice check passed. The latter checked 26 project JARs, 245 ontology sources and 59 pinned runtime dependencies. No legal clearance follows from inventory checks.

**FAIL — Flutter regression.** Analysis passed. The complete Linux run passed 146 tests and failed four image-comparison tests covering login, pending access, Registry and Users/Roles. The same eleven image names occur in the [D34.7 record](administrative-ontologies-api.md#d347-studio-administration) and the current run. No golden references were changed. Visual acceptance remains deferred.

**PASS — current four-origin fixture.** Run `python3 tests/packaging/verify-four-origin-canonical.py` with JAVA_HOME set and AR72_BATCH unset. The packaged Native, OpenAPI, MCP and A2A providers reached pending review, rejected wrong revisions, wrong digests and provider self-confirmation, then published under independent reviewer authority. Reopening yielded four offerings and one for the restricted view. Exact replay, unchanged submissions, replica availability, distinct meaning and ambiguous routing to Triage passed. This run uses the driver’s own catalog, separate from the sector configurations above.

**FAIL — historical selector.** Running that driver with `AR72_BATCH=A` stopped at Native confirmation with RESOURCE_DENIED. The selector does not enable the current human reviewer fixture in `PackagedFourOriginCheck.usesHumanReviewer()`. Keep this as separate historical compatibility evidence. No authorization policy was relaxed.

**FAIL — Java regression.** The offline reactor package run with `--fail-at-end` reported 813 tests, three errors and one skip. Integration stopped Registry and Server from running downstream. A separate package run selected the Registry and Server test classes with `-Dmaven.test.failure.ignore=true` to collect both sets of results. Its process exit is not a pass criterion. Registry reported 133 tests with one error. Server reported 163 tests with one error and three skips. Across the two disjoint sets Surefire reported 1,100 passes, five errors and four skips. This was an incremental build with no claim of clean release qualification.

- Only loopback was available. AcquisitionTest initialization requires a private IPv4 address, affecting AcquisitionTest, McpTransportTest and A2aCardAdapterTest. AuthorizedSupplementTest and AiTlsTest.privateAnonymous also failed selecting a private address. Failures during class initialization can mask further methods.
- KeycloakCompatibilityTest and three server network checks were skipped. Rerun with Keycloak prerequisites and a private interface. RegistryTest passed 53 cases and QualificationCrashTest passed 12. These process-level checks do not qualify physical storage failure.

**Evidence boundaries.** Multi-sector coexistence and the capacity boundary were previously unqualified. The affected matching and packaged setup cases and uncertain regression paths were rerun. D34.6 usage limits, D34.7 visual deferral, D34.9 attribution and D34.10 licensing restrictions remain in force. No earlier pass substitutes for an integrated run. Independent review, Windows desktop, live Keycloak, licensed RF2, physical failure recovery, full OWL consistency and a provider rehearsal inside both large catalogs remain NOT_RUN here. Production AI stays outside first-release qualification. Recheck networking on a private IPv4 runner and disposition the capacity and visual findings before final acceptance.

## Configurable SHACL budget

D34.11.A · 24 December 2026 · [D34.11 baseline](https://github.com/Massimiliano81/karabakom/commit/ac93f2c79d5ecf571b75023d4faeff1ff7d830ba)

**PASS for the capacity finding with explicit configuration.** Add `max-data-triples: 250000` under `karabakom.setup` while keeping the Industrial selections and FHIR release 5.0.0. Follow the [installation procedure](domain-setup.md#shacl-data-budget). The 500,000 upper bound is a configuration guardrail selected for this implementation. The largest union exercised here contained 202,835 distinct triples before enterprise writes.

### Packaged checks

The [current-edition checks](../tests/packaging/verify.py) ran separately with Temurin 27.0.1.1 and a 3 GiB maximum heap per setup JVM. Nine recipes passed both apply and reversed-classpath startup. Industrial plus FHIR still failed closed with the default 200,000 budget, preserving the previous lock. At 250,000 the [packaged consumer](../tests/packaging/SetupCheck.java) verified 218 documents, 30 named graphs, 211,972 quads, the distinct union count and all six expected sectors. Both orders produced identity `9c07164d973961f71c00048a2d2900ca1b80cff80b3a9a393449c18ef120d142`.

| Fixture | Operation | Elapsed seconds | Observed process high-water RSS (KiB) |
|---|---|---:|---:|
| Industrial | Apply and open | 13.49 | 1,976,940 |
| Industrial | Verify | 11.70 | 1,890,624 |
| Industrial with FHIR | Apply and open | 13.39 | 1,987,056 |
| Industrial with FHIR | Verify | 14.02 | 1,966,592 |

Each observation covers one JVM including snapshot checks. Linux process memory was sampled from VmHWM at roughly 100 ms intervals. Other tests ran concurrently. These observations cannot establish a performance guarantee or the cost of the budget setting alone.

### Regression and scope

The focused Java 27 package build passed 154 tests with no errors, failures or skips. The selection covered ShaclValidationEngineTest, InstallationTest, StoreTest, IntegratedSectorsTest, OntologyLifecycleTest, RegistrationTest, AdministrativeHttpTest and the RegistryTest methods validationBudgetBindsGlobalAndProviderPolicies and retainedSdkNativeDeclarationProducesAuthorizedTechnicalContract.

- At 863 Native triples a budget of 862 failed and 863 succeeded. Explicit 200000 matched the omitted default lock. A different budget required reapplying intent without changing the catalog identity. Invalid types, duplicate keys and out-of-range values failed.
- An enterprise write over the accepted budget left the head unchanged. Reopening with the default allowed the same packet. The expanded Industrial fixture committed an enterprise graph and recovered it on reopen. A customer ontology activation preserved the limit across restart.
- Changing the budget changed global and provider policy fingerprints. The offline notice check covered 26 project JARs, 245 ontology sources and 59 pinned runtime dependencies.
- The [four-origin driver](../tests/packaging/verify-four-origin-canonical.py) passed with AR72_BATCH unset. In the disposable fixture, immediately after preparation, add `max-data-triples: 250000` to the setup mapping and invoke Setup apply before registering providers. Native, OpenAPI, MCP and A2A passed independent confirmation, publication, restricted reads, exact replay and unchanged resubmission. Ambiguous evidence reached Triage. This driver used its own catalog.

The scope is the focused capacity correction. Full reactor regression, independent review, private-interface and live Keycloak checks, Flutter visuals and production-scale load testing remain outside this result. The D34.11 release disposition is unchanged.
