# Native Capability and Contract model

Identifying providers that describe the outstanding principal of a loan takes three pieces of information. The **capability** identifies the outcome. An **offering revision** identifies who makes a commitment. The **contract revision** describes the information accepted and promised, with any declared prerequisites and consequences. This module supplies metadata for inspecting those commitments across applications and agents.

## Identities and histories

```mermaid
flowchart LR
    O[Offering revision] -->|isVersionOf| I[Offering identity]
    O -->|realizesCapability| C[Outcome identity]
    O -->|providerDeclaration| R[Provider role]
    A[Asset revision] -->|hasProviderRole| R
    A -->|isVersionOf| P[Provider identity]
    O -->|commitsToContractRevision| K[Contract revision]
    K -->|isVersionOf| H[Contract identity]
    K -->|hasParameter| S[Revision-owned slot]
```

Capability, CapabilityOffering and CapabilityContract specialize Core SemanticResource. Core ResourceVersion can describe any of them. Give a materially incompatible outcome a new Capability IRI. A provider-specific offering retains its identity across revisions describing the same provider and outcome. Each offering revision cites its own role declaration and exact contract revision. More than one offering can cite the same role or contract revision. Asset, offering and contract revisions can have different lifecycle states. An active offering can structurally cite a draft asset declaration.

An abstract outcome may exist without offerings. Equality of outcomes says nothing about compatibility of identifier schemes, guarantees or effects. A contract successor gets a fresh revision IRI and fresh slot IRIs. Existing offerings retain their exact pins. The [ownership decision](adr/0012-revision-scoped-contract-parameters.md) records the history boundary.

## Vocabulary

Every kcap local name below expands against `https://karabakom.org/karabakom/ontology/capability/`. Versioned IRIs identify ontology documents and validation profiles. The term namespace is stable.

| Class | Meaning |
|---|---|
| `kcap:Capability` | Persistent identity of an achievable outcome independent of provider and implementation. |
| `kcap:CapabilityOffering` | Persistent identity of one provider-specific realization of an outcome. |
| `kcap:CapabilityContract` | Persistent identity of a semantic specification of accepted information and promised behavior. |
| `kcap:ContractParameter` | Identified information slot in one semantic contract revision. |
| `kcap:Precondition` | Declared requirement for performing an operation. |
| `kcap:Effect` | Declared consequence of an operation. |
| `kcap:ParameterDirection` | Direction of information flow relative to the provider. |
| `kcap:OperationKind` | Classification of the activity described by a contract revision. |
| `kcap:EffectKind` | Classification of the declared consequence, independent of the activity kind. |

### Properties

Subject labels Offering and Contract below denote **revisions**. Parameter denotes a revision-owned slot. Effect denotes an identified declaration cited by a contract revision. All relationships are direct. The shapes enforce the listed counts, value types and controlled lists against the selected graph. OWL adds no global property domain, range or multiplicity axioms.

| IRI | OWL kind | Subject | Value | Count | Meaning for inspecting a commitment |
|---|---|---|---|---|---|
| `kcap:realizesCapability` | Object | Offering | `kcap:Capability` | 1 | Identifies the stable outcome realized by this offering revision. |
| `kcap:providerDeclaration` | Object | Offering | `kasset:ProviderRole` | 1 | Identifies the exact provider role declaration cited by this offering revision. |
| `kcap:commitsToContractRevision` | Object | Offering | `kcore:ResourceVersion` | 1 | Pins the semantic commitment of an offering revision to a specific contract revision. |
| `kcap:hasParameter` | Object | Contract | `kcap:ContractParameter` | 0..many | Includes an identified semantic slot in this contract revision. |
| `kcap:hasPrecondition` | Object | Contract | `kcap:Precondition` | 0..many | Records a declarative prerequisite of the operation in this contract revision. |
| `kcap:hasEffect` | Object | Contract | `kcap:Effect` | 0..many | Records a declared consequence of the operation in this contract revision. |
| `kcap:hasOperationKind` | Object | Contract | `kcap:OperationKind` | 0..1 | Classifies the activity specified by this contract revision. |
| `kcap:direction` | Object | Parameter | `kcap:ParameterDirection` | 1 | Specifies whether the provider accepts or promises this information. |
| `kcap:minimumCardinality` | Datatype | Parameter | `xsd:integer` | 1 | Specifies the least number of occurrences of this slot in a conforming exchange. |
| `kcap:maximumCardinality` | Datatype | Parameter | `xsd:integer` | 0..1 | Specifies a finite upper bound on occurrences of this slot. |
| `kcap:valueDatatype` | Datatype | Parameter | `xsd:anyURI` | 0..1 | Names the logical datatype of each slot value by its absolute IRI. |
| `kcap:identifierScheme` | Object | Parameter | `IRI` | 0..1 | Identifies the issuer-qualified scheme for interpreting identifiers in this slot. |
| `kcap:subjectKind` | Object | Parameter | `IRI` | 0..1 | Identifies the kind of entity about which the slot conveys information. |
| `kcap:informationRole` | Object | Parameter | `IRI` | 0..1 | Identifies what the value contributes to the description of its subject. |
| `kcap:temporalBasis` | Object | Parameter | `IRI` | 0..1 | Identifies the temporal interpretation of the value, such as current observation or historical close. |
| `kcap:unit` | Object | Parameter | `IRI` | 0..1 | Identifies a fixed unit or currency in which values of this slot are expressed. |
| `kcap:qualifiesParameter` | Object | Parameter | `kcap:ContractParameter` | 0..many | Identifies a different slot in the same revision whose value this slot qualifies. |
| `kcap:hasEffectKind` | Object | Effect | `kcap:EffectKind` | 1 | Classifies a declared effect as informational, state-changing or unknown. |

### Controlled terms

* ParameterDirection admits `INPUT`, `OUTPUT`.
* OperationKind admits `READ`, `SEARCH`, `CALCULATE`, `ANALYZE`, `CREATE`, `UPDATE`, `DELETE`, `UNKNOWN`.
* EffectKind admits `INFORMATIONAL`, `STATE_CHANGE`, `UNKNOWN_EFFECT`.

An operation may declare one kind or leave it open. READ describes the activity. The declarations attached through hasEffect describe its stated consequences. Multiple effects can coexist. An unknown effect can be recorded explicitly with UNKNOWN_EFFECT. Precondition and Effect require a nonempty literal description via rdfs:comment. These descriptions are documentary. A missing declaration leaves the behavior unknown.

## Interpreting parameters

A parameter has one IRI, one nonempty xsd:string rdfs:label, one contract revision owner and one direction. The label is a designation local to the description. A structured representation would need a separately identified logical datatype. Schema languages and transport fields belong elsewhere.

* **Participation.** The nonnegative integer minimum is mandatory. Zero permits omission and a positive minimum requires participation. The optional integer maximum is a finite bound, including zero. Its absence leaves the upper bound unspecified. The profile has no explicit unbounded guarantee. Equal bounds are valid. Bounds count slot occurrences. One occurrence may itself encode many entities.
* **Subject and value.** A customer identifier and a loan identifier can both be strings. Subject kind and issuer-qualified identifier scheme distinguish them. A collection of loan keys can use repeated scalar occurrences. A single structured list value would instead need its own logical representation. Information roles distinguish principal from exposure including interest and fees.
* **Money and dates.** A fixed currency or unit can have an IRI. When currency varies per result, a currency output slot qualifies the amount slot. Another output can qualify that amount with the observation date. The slot's temporal basis distinguishes historical closing values from operational observations. An as-of input identifies the requested date. Precision, cutoff conventions and co-indexing of repeated amounts with repeated currencies require further metadata where relevant.
* **Qualified citations.** Use kcore:hasSemanticReference on the slot or another description. It points to a Core SemanticReference with the exact term IRI as xsd:anyURI and an intended entity kind. The fixture cites the 2026Q3 FIBO Loans hasLoanBalance object property on a loan-subject principal amount slot. Date and currency slots describe the value context. A decimal is one aspect of the dated relation. No scalar equality or mapping follows. TotalOutstandingPrincipal concerns collateral-level aggregation and would change the subject. Independent BIAN ServiceDomain and ServiceOperation can supply functional context via verified citations. Neither identifies the deployed offering. OMG Commons scheme classifiers remain optional. Synthetic scheme and role IRIs in the fixture are local designations.

## Banking example

The [fixture](../libraries/karabakom-engine/src/test/resources/capability/banking.ttl) describes a bank application with four outcomes and a finance agent with a historical principal offering. The historical contract's second revision adds a mandatory booking ledger. The earlier offering still pins the original contract. Shared numeric representation and the label "balance" occur on distinct principal and exposure slots.

The following excerpts use kcap as above, kcore and kasset for the sibling native namespaces, and ex for urn:fixture:capability:.

```turtle
ex:historyOffering2 a kcore:ResourceVersion ;
    kcore:isVersionOf ex:historicalPrincipal ;
    kcore:versionIdentifier "2" ;
    kcore:supersedesVersion ex:historyOffering1 ;
    kcap:realizesCapability ex:principal ;
    kcap:providerDeclaration ex:financeAgentRole ;
    kcap:commitsToContractRevision ex:closing2 .
```

Inspect all declared principal commitments and their underlying providers:

```sparql
SELECT ?offer ?provider ?contract WHERE {
  ?offer kcap:realizesCapability ex:principal ;
         kcap:providerDeclaration/^kasset:hasProviderRole/kcore:isVersionOf ?provider ;
         kcap:commitsToContractRevision ?contract .
}
```

Inspect required slots and optional semantic evidence on one exact revision:

```sparql
SELECT ?slot ?direction ?min ?max ?term WHERE {
  ex:closing1 kcap:hasParameter ?slot .
  ?slot kcap:direction ?direction ; kcap:minimumCardinality ?min .
  FILTER (?min > 0)
  OPTIONAL { ?slot kcap:maximumCardinality ?max }
  OPTIONAL { ?slot kcore:hasSemanticReference/kcore:referencedTermIRI ?term }
}
```

## Loading and validation

Both catalog aliases map to ontologies/metamodel/karabakom-capability.ttl. The ontology imports the 0.1.0-SNAPSHOT versions of Core and Asset. All three documents are available offline. The manifest classifies the new path in urn:karabakom:graph:ontology:karabakom-capability with role ONTOLOGY. Shape graphs and examples are separate from the default union.

For structural validation, include the native closure and the submitted assertions in the data graph. Explicitly select the Core, Asset and Capability shape paths together. The Capability profile reuses the Core absolute-IRI shape. Subclass targeting brings all native persistent identities under Core. Asset checks that a role has one declaring asset revision. Core checks revision identity, version identifier and qualified references. Capability checks each offering's incoming history as well as subjects using commitment predicates. This catches an entirely empty offering revision. The profile checks contract-pin objects and property subjects even when their expected types are missing. A premise typed only by an OWL inference outside this graph supplies no asserted evidence.

Slot targets include declared parameters and subjects using slot-specific properties. A qualifier must point to a different slot in the same contract revision. The cardinality check admits absent maximum or rejects a present maximum strictly below the minimum, using existing SHACL components. The [acceptance report](analysis/semantic-metamodel-capability-acceptance.md) records focus populations and exact negative findings.

## Boundaries

OWL Micro supports subclass classification. Neither reasoning nor validation establishes historical immutability, semantic compatibility, availability, freshness or authorization. Open-world descriptions may omit relevant information. A future Interface module can identify a binding for a particular offering and contract revision. Mapping can supply reviewed, directional evidence about slot meaning. Discovery can evaluate a consumer request against that evidence and applicable lifecycle and governance metadata. No compatibility, conversion, eligibility or execution algorithm is defined here.
