# Ontology reuse register

Step 13.1 design evidence. Paths in this register resolve under [the corresponding external distribution](../ontology/). Each row identifies an entity declaration in the named Turtle document. Recommendations describe the proposed use in Karabakom. Direct reuse here means referencing the existing term in its proper role. It does not introduce a native import.

## Locally verified candidates

| Source and exact document | Exact entity IRI and kind | Local meaning and dependency relevant to interpretation | Proposed use and recommendation |
|---|---|---|---|
| FIBO, `fibo/ontology/master/2026Q3/LOAN/LoansGeneral/Loans.ttl` | `https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasLoanBalance` · OWL object property | Relates a loan to its principal balance as of a date. Specializes the FBC debt outstanding amount and account balance properties. | REUSE_DIRECTLY as the financial relationship described by a contract output. Bind subject, dated amount and currency explicitly. A scalar field requires a qualified mapping to its role in that relationship. |
| FIBO, `fibo/ontology/master/2026Q3/LOAN/LoansGeneral/Loans.ttl` | `https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/TotalOutstandingPrincipal` · OWL class | Subclass of debt Principal covering the combined principal of loans secured by a property. | REJECT as an exact output meaning for one loan. Grouping by collateral changes the subject and aggregation even if the numbers happen to agree. |
| Independent BIAN, `bian/modules/bian-landscape.ttl` | `https://example.org/independent-banking/vocab/ServiceDomain` · OWL class | Elemental banking responsibility able to offer business services. ArchitecturalElement from Core. | REUSE_DIRECTLY by referencing a verified domain individual for context. A provider can implement part of a domain. |
| Independent BIAN, `bian/modules/bian-landscape.ttl` | `https://example.org/independent-banking/vocab/BusinessCapability` · OWL class | Organizational ability to achieve a purpose, within the architectural landscape. Depends on the BIAN Core via landscape. | ALIGN a native outcome to an organizational ability with scoped justification. Neither deployment nor contract follows from the architecture. |
| Independent BIAN, `bian/modules/bian-service-design.ttl` | `https://example.org/independent-banking/vocab/ServiceOperation` · OWL class | Architectural business service acting on an asset under a domain's responsibility. Design imports landscape and information. | ALIGN an offering with the supported architectural action where evidence exists. This class supplies no provider endpoint or protocol guarantee. |
| OMG Commons, `omg/Commons/1.3/Classifiers.ttl` | `https://www.omg.org/spec/Commons/Classifiers/Classifier` · OWL class | Contextual classification according to a scheme. References Aspect and ClassificationScheme. Imports AnnotationVocabulary, Collections and Designators. | REUSE_DIRECTLY for an actual scheme classifier, e.g. a governed risk category. Governance records who assigned the category and when. |
| OMG MVF, `omg/MVF/1.1/MultipleVocabularyFacility.ttl` | `https://www.omg.org/spec/MVF/MultipleVocabularyFacility/Vocabulary` · OWL class | Natural-language representations of concepts for a speech community. A StructuredCollection and MVFElement with community constraints. Depends on Commons language, context, collection and organization terms among others. | DEFER until a glossary identifies community and language. A common glossary label cannot approve a field mapping. |
| OMG LCC, `omg/LCC/1.2/Languages/LanguageRepresentation.ttl` | `https://www.omg.org/spec/LCC/Languages/LanguageRepresentation/Language` · OWL class | Communication system using signs or symbols. Local restrictions include language name metadata. No direct owl:imports in this document. | REUSE_DIRECTLY where a resource describes a language by reference. A label's language tag is sufficient for display. No mandatory LCC import for Core. |

The FIBO loan document contains its MIT notice. All three OMG rows inherit the applicable per-document MIT notices collected in `omg/LICENSES.txt`. BIAN rows are from original Apache-2.0 vocabulary contributions. Preserve `bian/LICENSE`, `bian/NOTICE`, upstream licenses, provenance manifests and the boundaries of approved upstream material. References do not relicense any shipped bytes under the native project's Apache-2.0 license. Recheck the individual document and admission record before redistributing a different release.

## Interpretation of the local editions

```mermaid
flowchart LR
  O[Native offering] -->|realizes| C[Native outcome]
  O -->|has contract| K[Slots and guarantees]
  K -->|financial relationship| F[FIBO loan balance]
  C -->|qualified functional context| B[BIAN landscape or operation]
  O -->|provider specific access| P[Binding]
```

The native metamodel of the independent BIAN distribution already covers landscape, service design, business information, interfaces, scenarios, provenance and common architectural elements. Its architectural operations and technical interface descriptions overlap parts of Capability and Interface. Reuse the edition's context and any supported operation links. DEFINE_NATIVE for provider realization, portable contract commitments and compatible binding revisions. A BIAN domain need not correspond to one application, a BusinessCapability need not be callable, and a REST operation cannot supply a missing architectural link merely through its name.

The local edition is neither a comprehensive BIAN landscape nor an official certified OWL release. The acceptance report records 17 service domains and 18 unresolved technical-to-architectural operation mappings. Assertions, evidence and diagnostics are separate from the vocabulary. Joining vendor graphs alone asserts no FIBO–BIAN correspondence. The FIBO term namespace omits the release path present in the document location. Likewise Commons Classifiers in the 1.3 directory declares a 20240801 version IRI. Resolve identifiers from declarations and the local catalogs.

## Additional standards for later evaluation

These are design comparisons, with no additional ontology downloaded, integrated or certified. Use of Dublin Core and SKOS predicates in shipped documents and PROV namespace references does not establish a catalogued standalone ontology or verified release for native imports.

| Standard | Potential fit | Decision for this increment |
|---|---|---|
| DCAT | Dataset, distribution and access descriptions | ALIGN in a future optional data profile after checking release, cardinalities and service links. |
| PROV-O | Agents, activities and derivation chains for mapping reviews | ALIGN after verifying the provenance model. A derivation alone does not grant authority. |
| SKOS | Code lists, labels and directional concept relations | ALIGN controlled vocabularies. Qualified technical field mappings need revision, review and context. |
| Dublin Core Terms | Descriptions, titles, dates and license metadata | DEFER formal import. Preserve existing root annotations. |
| OWL-S | Contract inputs, outputs, preconditions and effects | DEFER formal reuse. Process execution and service composition exceed the milestone. |
| DQV | Measurements, metrics and quality evidence | DEFER until freshness and quality profiles specify metric, unit and observation time. |
| JSON Schema | Representation constraints on payload fields | Reference a pinned artifact from a binding. DEFER dialect and compatibility rules. |
| OpenAPI | REST operation and request/response specification | Reference exact document revision and operation. DEFER profile selection and adapters. |
| MCP | Tool definitions and input/output representations | DEFER binding profile. A tool name supplies no semantic identity. |
| A2A | Agent skills and message/task interactions | DEFER binding profile. An advertised skill alone establishes no compatible contract. |

EXTEND remains an option only where a proposed subtype satisfies the existing class's full semantics and importing its closure is justified. None of the examined candidates requires introducing a subclass in this step.

## Step 13.9 release-managed alignments

The [candidate register](analysis/alignment-candidates.json) records the local declaration evidence and disposition for eleven candidates. The [banking edition](semantic-metamodel-alignments.md) implements qualified references to FIBO hasLoanBalance, independent ServiceDomain and Commons IdentificationScheme. Only the first two participate in directional RELATED claims. Classification, multilingual vocabulary and language metadata remain outside the edition.
