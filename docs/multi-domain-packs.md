# Manufacturing and insurance domain packs

The Java provider rehearsal registers the insurance and manufacturing descriptions separately and together in a combined installation. Both provider processes use the same SDK classpath. [Multi-domain provider examples](provider-sdk.md#execute-the-examples)

Both recipes use format 1 administrator intent and artifact version `0.1.0-SNAPSHOT`. Copy the relevant YAML to the installation directory as `karabakom.yaml`. Use the existing Setup CLI to list the installed distributions, plan, apply and verify. Startup recomputes the lock against local resources. Adding a JAR makes its descriptor discoverable. Selection determines which graphs enter the dataset. [Installation guide](domain-setup.md)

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

Run `mvn -o -B clean verify` on Temurin 27, then `python tests/packaging/verify.py` with that JDK's JAVA_HOME. The harness launches separate JVMs for apply and restart, reverses JAR order, compares document provenance and named graph isomorphism, and checks JAR payloads against source bytes. The two industry recipes share the native root. The industrial OWL closure has no imports into OMG, FIBO or IRO. Existing OMG releases remain those selected by FIBO. The engine and setup have no production dependencies on the new modules. The harness exercises an incompatible BFO version catalog and a missing BFO artifact.

[Packaged acceptance results](multi-domain-verification.md)


The persistence harness also creates independent manufacturing and limited-insurance stores, then commits both sets of provider descriptions under a combined composition. The tests supplement the compact inspection fixtures with the interface and schema fields required by complete-native validation. [Enterprise persistence](enterprise-persistence.md)

The registry verification consumer admits and publishes the synthetic native, loan, policy, claim, equipment and observation descriptions under the same workflow. The combined installation assigns the insurance and manufacturing packets to separate provider clients. Each run compares the union of published registry graphs with the admitted RDF and replays its outcomes after cold reload. [Registry workflow](semantic-registry.md)

## Runtime availability

Insurance and manufacturing providers may register replicas in the same installation. A provider announces only the exact offerings and bindings supported by each replica. Published observations retain their original grain and time basis. Each provider has separate administrative assignments and generation-fenced leases. [Runtime configuration and availability](runtime-registry.md)

## Semantic Discovery qualification

Insurance and manufacturing share the same contract evaluator and search operation. The combined installation exercises an insurance-only consumer grant against a request for manufacturing metadata. Sector selection supplies vocabulary. Discovery rights come from the explicit consumer grant. [Discovery qualification](analysis/semantic-discovery-completion-verification.md)
