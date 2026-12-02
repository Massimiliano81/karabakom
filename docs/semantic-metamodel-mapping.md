# Native Semantic Mapping

A mapping records what a publisher claims one description means in relation to another. Each claim has a direction and a revision. An agent or human can inspect the precise participants, context and review history in RDF. The engine continues to evaluate pairwise reasoning observations independently.

## Identity and history

```mermaid
flowchart LR
    Review -->|reviewedRevision| Revision
    Revision -->|isVersionOf| SemanticMapping
    Revision -->|source| SourceEndpoint
    Revision -->|target| TargetEndpoint
    Revision -->|relation| MappingRelation
    Revision -->|context| MappingContext
    Revocation -->|withdrawsApproval| Review
```

A publisher allocates a stable identity for a single editorial commitment, for example the historical principal output of a contract mapped to the closing schema maintained for that purpose. A successor edition of that contract or schema can continue the commitment. Each change to either endpoint, direction, relation or context requires a fresh MappingRevision and version identifier. Allocate an independent history for a reverse claim or a claim maintained for a different purpose. Use Core isVersionOf, versionIdentifier and supersedesVersion. The registry preserves published graph snapshots and verifies the immutable endpoint and context descriptions when it binds a review. Correcting a shared description in place would alter the interpretation of earlier claims.

## Vocabulary

Expand every local name below against `https://karabakom.org/karabakom/ontology/mapping/` (prefix `kmap`). The ontology release appends `0.1.0-SNAPSHOT/`. Term identities remain stable across compatible releases.

| Class | Responsibility |
|---|---|
| `SemanticMapping` | Persistent editorial identity for the history of a directional semantic claim. |
| `MappingRevision` | A Core revision specifying the two participants, direction and scope of one mapping claim. |
| `MappingEndpoint` | Identified participant description selecting one local referent or one qualified ontology citation. |
| `MappingContext` | Identified set of jointly applicable qualifications on the meaning of a mapping revision. |
| `MappingRelation` | Kind of semantic claim read from the source endpoint toward the target endpoint. |
| `MappingReview` | Identified declaration of a decision about one exact mapping revision. |
| `ReviewOutcome` | Decision declared by one reviewer in a particular review. |

| Property | Meaning |
|---|---|
| `source` | Endpoint from which the claim is read. |
| `target` | Endpoint toward which the claim is read. |
| `relation` | Directional meaning claimed for the pair of endpoints. |
| `context` | Qualifications that apply together to the claim. |
| `stableResource` | Persistent registry identity selected without choosing any revision. |
| `resourceRevision` | Exact registry revision selected as a participant. |
| `ownedElement` | Exact revision-owned individual participating in the claim. |
| `ownerRevision` | Exact registry revision declared to own the selected individual. |
| `designation` | Local designation of a functional or informational meaning. |
| `endpointRole` | Particular role of the selected referent addressed by the claim. |
| `businessPurpose` | Purpose for which the contextual claim was formulated. |
| `observedSubject` | Subject whose state the observation describes. |
| `informationRole` | Meaning of the participating value within the observation. |
| `identifierScheme` | Scheme used to identify the subject in this context. |
| `namingAuthority` | Authority responsible for identifiers in the stated scheme. |
| `unit` | Unit or currency designation applicable to the value. |
| `observationDate` | Designation of the date or timestamp field qualifying the observation. |
| `observationGrain` | Designation of the unit of observation, including its grouping keys. |
| `temporalBasis` | Time basis under which the observation was recorded. |
| `organization` | Organizational or ledger context of the claim. |
| `reviewedRevision` | Exact mapping revision addressed by this review. |
| `outcome` | Decision recorded in this declaration. |
| `reviewer` | Identifier supplied for the person or body making the declaration. |
| `evidence` | Identifier for material supporting the declared decision. |
| `policy` | Identifier of the scope or policy under which the reviewer acted. |
| `withdrawsApproval` | Approval declaration withdrawn by a revocation concerning the same mapping revision. |
| `reviewedAt` | Timestamp at which the decision was declared. |
| `justification` | Explanation of the grounds for the decision. |
| `validFrom` | Inclusive start of the declared review validity interval. |
| `validUntil` | Exclusive end of the declared review validity interval. |

The four literal properties are reviewedAt, justification, validFrom and validUntil. All other native predicates connect RDF resources.

## Selecting a participant

Use exactly one of stableResource, resourceRevision, ownedElement, designation and kcore:hasSemanticReference on an identified endpoint. A stable resource selects its history and leaves the revision open. Select a revision explicitly when its description matters. An ownedElement requires its exact ownerRevision, including the contract revision for a parameter, schema revision for a data element and binding revision for a field correspondence. Registry-local IRIs need no source ontology release. A designation can identify an organization-defined functional or informational role. endpointRole can narrow the aspect of a referent that participates.

For native or external ontology terms, point to an identified Core SemanticReference. Copy the intended term IRI as xsd:anyURI, select the Core entity kind and identify the ontology and release when available. This preserves the distinctions between classes, properties and named individuals. The shape checks citation syntax. Resolving the declaration requires inspecting the pinned ontology document. Validating a reference never approves a claim.

## Direction and scope

| Relation IRI (prefixed) | Source-to-target claim | Supporting material and implications for consumers |
|---|---|---|
| kmap:EXACT | Same specified meaning at the stated role and scope | Compare both definitions, subject, grain, identifiers, currency and temporal basis. Discovery requires applicable independent review and policy for directional substitution. |
| kmap:CLOSE | Similar meanings with a material qualification | Record the remaining difference, such as the points at which two records are measured. A consumer needs that distinction. |
| kmap:BROADER | Source is more general than target | Document the narrower target condition. A source value alone cannot demonstrate the target condition. |
| kmap:NARROWER | Source is more specific than target | Document the restriction on the source. Coverage of all target cases remains open. |
| kmap:RELATED | Identified semantic association | Explain the association. It supplies no basis for value substitution. |

Every row applies only to the described scope. The target of skos:broadMatch is broader than the source, so that direction corresponds to native NARROWER. The target of skos:narrowMatch is narrower, corresponding to native BROADER. SKOS predicates relate concepts and come with logical semantics. Native relation values qualify a revision, including claims about technical individuals. Even EXACT supplies no symmetry, inverse, transitivity, OWL equivalence, subclass or subproperty inference. Two separately reviewed links through one intermediate meaning cannot establish a third mapping. DERIVED is deferred until the derivation, its inputs and its assumptions can be identified precisely.

The Discovery service consumes authenticated reviews of exact directed mappings with typed selectors in a named business purpose. Other relation types remain descriptive. The registry binds exact authorized definitions for citation, stable-resource, revision and owned-element selectors. [Discovery relation and selector support](semantic-discovery.md#governed-directional-substitution)

An identified context requires a businessPurpose. Its remaining dimensions are optional single IRI designations. Each supplied dimension qualifies the same claim. Missing context or a missing dimension records insufficient information. This release has no unrestricted-scope marker. Purpose, subject, role, identifier scheme, authority, unit, date field, grain, time basis and organization are inspectable. Explanations of the financial interpretation and the reviewer's reasoning remain descriptive. Revision validity uses Core effectiveFrom (inclusive) and effectiveUntil (exclusive). Source and target revision and release pins reside on their own endpoints. The model supplies no executable context predicates.

## Banking interpretation

The historical fixture uses exact identities from the accepted Capability, Data and Interface examples. The following extract uses the prefix declarations in [the fixture](../libraries/karabakom-engine/src/test/resources/mapping/banking.ttl).

```turtle
ex:principal1 a kmap:MappingRevision ;
    kcore:isVersionOf ex:principal ; kcore:versionIdentifier "1" ;
    kmap:source ex:slot1 ; kmap:target ex:amount1 ;
    kmap:relation kmap:EXACT ; kmap:context ex:closing .
ex:amount1 a kmap:MappingEndpoint ;
    kmap:ownedElement hist:close1Principal ; kmap:ownerRevision hist:close1 .
```

A closing report concerns a specific loan at close, the principal amount role, the currency of the amount, the observation date, the loan key scheme and its authority. The fixture restricts the currency to EUR. An operational observation of the same loan has a different time basis. The FIBO Loans property hasLoanBalance relates a loan to a dated principal balance. The balanceRole endpoint cites that object property and selects the principal amount role. A scalar contributes that role. It cannot stand for the entire subject-to-balance relationship. Property-level aggregated principal, total exposure including fees and interest, and accrued interest require distinct descriptions.

The accepted technical selector remains attached to tech:rest1Amount under tech:rest1Binding. The field, its contract slot and a reviewed semantic claim have separate identifiers. The proposal and the reviewed revision can cite the same field. Inspection of an Interface graph alone supplies no evidence of a review. Local ex: and hist: role, authority, unit and purpose designations are synthetic. Two fixtures illustrate loan identifiers sharing a lexical sample and datatype under different issuing authorities.

## Review declarations

Each identified review supplies one exact revision, reviewer IRI, outcome, zoned timestamp and nonempty justification. APPROVED also requires an evidence IRI. A policy IRI and a half-open validity interval may qualify the statement. REJECTED records disagreement. REVOKED identifies the particular APPROVED review it withdraws on the same revision. Concurrent and conflicting declarations remain independently queryable. A missing declaration means unreviewed in the selected graph. There is no PROPOSED outcome or duplicated status field. A Core lifecycle such as ACTIVE concerns the revision itself. Review scope, timestamps and evidence identifiers provide inputs for Governance declarations. Consumers independently evaluate reviewer authority, evidence authenticity, applicability and conflict policy. Reading a graph never selects a winning declaration.

## Inspection

The query below returns endpoints for all representations, with optional local revision pins and citation details. OPTIONAL preserves unreviewed or incompletely qualified records.

```sparql
PREFIX m: <https://karabakom.org/karabakom/ontology/mapping/>
PREFIX k: <https://karabakom.org/karabakom/ontology/core/>
SELECT ?mapping ?rev ?relation ?side ?endpoint ?participant ?owner ?term ?kind ?release
       ?subject ?grain ?unit ?basis ?review ?outcome ?why ?evidence WHERE {
  ?rev a m:MappingRevision ; k:isVersionOf ?mapping ; m:relation ?relation ; ?side ?endpoint .
  VALUES ?side { m:source m:target }
  ?endpoint (m:ownedElement|m:resourceRevision|m:stableResource|m:designation|k:hasSemanticReference) ?participant .
  OPTIONAL { ?endpoint m:ownerRevision ?owner }
  OPTIONAL { ?participant k:referencedTermIRI ?term ; k:referencedTermKind ?kind .
             OPTIONAL { ?participant k:referencedOntologyVersionIRI ?release } }
  OPTIONAL { ?rev m:context/m:observedSubject ?subject }
  OPTIONAL { ?rev m:context/m:observationGrain ?grain }
  OPTIONAL { ?rev m:context/m:unit ?unit }
  OPTIONAL { ?rev m:context/m:temporalBasis ?basis }
  OPTIONAL { ?review m:reviewedRevision ?rev ; m:outcome ?outcome ; m:justification ?why .
             OPTIONAL { ?review m:evidence ?evidence } }
}
```

For a joint graph, resolve field and slot membership through their owning revisions. This query follows two *asserted* claims and returns their identifiers separately.

```sparql
PREFIX m: <https://karabakom.org/karabakom/ontology/mapping/>
PREFIX c: <https://karabakom.org/karabakom/ontology/capability/>
PREFIX d: <https://karabakom.org/karabakom/ontology/data/>
PREFIX i: <https://karabakom.org/karabakom/ontology/interface/>
SELECT ?technical ?binding ?field ?selector ?slot ?historical ?schema ?element WHERE {
  ?technical m:source [ m:ownedElement ?field ; m:ownerRevision ?binding ] ;
             m:target [ m:ownedElement ?slot ; m:ownerRevision ?contract ] .
  ?binding i:hasCorrespondence ?field . ?field i:selector ?selector ; i:contractSlot ?slot .
  ?contract c:hasParameter ?slot .
  ?historical m:source [ m:ownedElement ?slot ; m:ownerRevision ?contract ] ;
              m:target [ m:ownedElement ?element ; m:ownerRevision ?schema ] .
  ?schema d:hasElement ?element .
}
```

## Validation and deployment

Select Mapping and Core TBoxes, the asserted descriptions and both versioned profiles explicitly. Core validates revision history and the internals of SemanticReference. Mapping checks identity, typed directional participants, one selection per endpoint, matching member and owner pins, controlled values and review structure. Class targets include otherwise-empty declarations. Property-subject targets expose partial declarations missing their expected type. Inverse Core ownership checks catch incompletely typed mapping revisions. Standalone conformance accepts unresolved local pins and vendor IRIs. A joint inspection must select the actual owning ontology, profile and descriptions, then verify membership in that revision. A successful structural report establishes neither publication nor discovery eligibility.

The stable and development aliases resolve through catalog-v001.xml to one bundled Turtle file. sources.json assigns it the ONTOLOGY graph urn:karabakom:graph:ontology:karabakom-mapping. The full composition imports its version IRI. Shape graphs and test assertions stay outside the ontology union.

FIBO supplies a financial relationship, independent BIAN supplies an architectural ServiceDomain class, and OMG Commons supplies IdentificationScheme. OMG MVF distinguishes meanings from vocabulary expressions and provides a reuse reference for future terminology work. None supplies this registry's version-specific review identity. RDF and OWL supply term declarations and Core subclass classification. SKOS and PROV-O add no import. The [alignment collection](semantic-metamodel-alignments.md) records separately selected descriptive correspondences. The registry authenticates and persists reviews. Discovery compares the authorized context and consumes effective approvals. Transformation execution remains outside Discovery.
