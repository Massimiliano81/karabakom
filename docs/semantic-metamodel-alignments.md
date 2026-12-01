# External ontology alignments

The optional banking collection supplies reusable references for describing outstanding principal, servicing responsibility and identifier schemes. Its audience includes applications and agents that can read ordinary RDF. Selection consists of reading the manifest and loading its Turtle resource into an explicitly composed graph. Existing runtime graph selectors operate on already loaded graphs. The default engine has no alignment collection loader.

## Contents and scope

The stable collection is `https://karabakom.org/karabakom/mappings/banking/`. Its release description appends `0.1.0-SNAPSHOT/`. Both stable mappings have independent revision identities under that edition. Individual endpoint descriptions and references belong to the edition. The package uses the project namespace decision in ADR 0011. A SNAPSHOT string can recur with different bytes. Consumers must retain the payload and its manifest digest information to reproduce an inspection.

The seven native modules define the vocabulary. The vendors define external terms. This collection describes selected terms and associations using instances. An organization's contracts, schema revisions and reviewer assertions belong to its own ABox. Derived matching observations concern a selected snapshot and reasoner. None of those observations creates a reviewed alignment. The catalog, root import closure, source classifications and native import matrix continue to describe the default ontology distribution.

## Financial and functional interpretation

FIBO 2026Q3 defines `hasLoanBalance` as a relationship to the principal balance on a loan as of a date. Its two direct superproperties are `hasOutstandingAmount` and `hasBalance`. The source of the first claim is the designated meaning of individual closing principal. Its target is an endpoint citing the object property with the principal amount role. RELATED records an association in this direction. The context pins one loan at historical close and the date-field role. Currency and identifier authority depend on the caller's description. A bank must resolve the loan key, observation date and currency field before comparing actual values. Summing a portfolio changes grain. Adding fees or interest changes the amount role.

The second claim associates the functional meaning of servicing responsibility with the independent 0.3.0 ServiceDomain class for servicing analysis. Native Capability describes an outcome. CapabilityOffering adds a provider realization and contract. SoftwareService describes an asset and InterfaceOperation a technical operation. The independent landscape describes business abilities and responsibilities. Its architectural ServiceOperation describes an action within a domain. A shared responsibility supplies no evidence that one asset provides a given contract.

The available-1 assertions identify release records sd-003 (Servicing Activity Analysis) and sd-012 (Operations Log). Both can contextualize descriptions of servicing activities. The scenario selects sd-003 because its published record links servicing analysis to its logical domain. Operations Log alone supplies no connection to principal. Neither name identifies a loan-servicing API. There are zero populated BusinessCapabilities and architectural ServiceOperations in this independent representation. Its admission limits, LICENSE and NOTICE govern reuse. A citation carries no certification or redistribution grant.

OMG Commons 1.3 describes IdentificationScheme as an arrangement constraining how identifiers are minted. The scheme citation is available to local schema descriptions. It creates no mapping between resource identities or between authorities assigning similarly formatted identifiers. Classifier and ClassificationScheme describe parts of a classification system. A Governance assignment additionally identifies the subject and issuer. Commons Designation denotes a referent. Mapping designation selects a local meaning. MVF VocabularyEntry needs lexical and vocabulary context, and LCC Language concerns the language used to communicate. These candidates supply no additional financial correspondence for this edition.

## Candidate assessment and provenance

The [candidate register](analysis/alignment-candidates.json) identifies each native term or local designation, proposed direction, disposition, defining document, ontology/version pair, release, kind, definition, relevant relationships and byte digest. Paths are relative to the root of the artifact that supplies each document. Source prefixes in relationship notes are those of the cited document. Reviewers should resolve both catalog aliases, inspect the exact declaration, compare participant roles and record the narrowest justified direction. Where the source is a property and the target a class, citation of the type expected in a scenario is possible without claiming property/class equivalence.

The [manifest](../ontology/karabakom-ontology-banking-alignments/src/main/resources/mappings/alignment-manifest.json) pins the three implemented source representations and the selected payload. Core sourceDocumentDigest records the observed octets for each citation. Existing license and copyright declarations stay with the source documents. Retain the bundled notices when handling them. A digest is technical evidence of which bytes were used. A MappingReview separately identifies the exact revision, reviewer, evidence and outcome. Governance EvidenceReference can identify a workpaper representation and issuer. Authority scope and policy revision require their own evidence. The package has no review declarations. Editorial rejection in the register supplies no MappingReview.

The [Banking Domain Pack](banking-domain-pack.md) selects this edition and its banking-alignment validation recipe through the ordinary installation YAML.

## Inspecting a banking graph

In the following excerpt `ed:` denotes the collection edition, `m:` Mapping, `k:` Core and `h:` the synthetic Data fixture. A consuming graph may cite the same term from different fields.

```turtle
ed:principalRevision m:source ed:closingMeaning ; m:target ed:balanceRole ;
    m:relation m:RELATED ; m:context ed:closing .
ed:balanceRole k:hasSemanticReference ed:principalReference .
h:close1Principal k:hasSemanticReference ed:principalReference .
h:live1Principal k:hasSemanticReference ed:principalReference .
```

The [executable inspection query](../libraries/karabakom-engine/src/test/resources/alignment/inspect.rq) joins the edition, accepted Capability, Data and Mapping fixtures, the alignment scenario and BIAN assertions. For example its historical join follows the original pinned owner:

```sparql
PREFIX m: <https://karabakom.org/karabakom/ontology/mapping/>
PREFIX old: <urn:fixture:mapping:>
PREFIX h: <urn:fixture:data:>
ASK {
  old:principal1 m:target old:amount1 .
  old:amount1 m:ownedElement h:close1Principal ; m:ownerRevision h:close1 .
}
```

A successor in the synthetic graph extends schema history. The earlier target still identifies its original member. A synthetic approval cites the release revision, a policy edition and an evidence record. A second mapping revision receives no such review. Technical verification, structural SHACL results, semantic disposition, authority evidence and discovery eligibility are independent questions. Core/Mapping/Governance profiles check the chosen structures. The source verifier checks bundled declarations independently. The release requires context on both claims even though ADR 0015 permits context-free revisions in general.

## Logical policy and future consumers

The universal seven-module selection omits the banking alignment collection. The [historical offering inspection](../libraries/karabakom-engine/src/test/resources/integration/historical-offering.rq) exercises enterprise Mapping assertions using the native modules alone. No equivalence, identity or subsumption axiom is published by the alignment collection. A formal proposal would need exact definitions, direction, expected and unwanted entailments, reasoning profile, compatibility analysis and separate explicit owner approval. OWL Micro checks concern only the selected model and supported rules. Neither structural conformance nor the absence of an inferred triple establishes OWL DL consistency.

A Registry could retain exact edition bytes and assign an explicitly selected graph. Studio could display the source declaration beside its local role, vocabulary version and review history. Discovery would need independent evidence of applicability, authority, currency, identifiers, temporal basis and contract requirements. The unreviewed associations carry no automatic eligibility, reverse direction, transitive closure or execution behavior.
