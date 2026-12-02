# Native Governance model

Governance describes the context in which a consumer might evaluate a registered resource. An accounting application can say which policy edition it followed, which office stewards the data, and which capture was validated. A reader can inspect those records and their limits. The publisher remains responsible for each declaration.

## Identity and scope

```mermaid
flowchart LR
    Declaration -->|aboutResource| History
    Declaration -->|aboutRevision| Edition
    Edition -->|Core isVersionOf| History
    Declaration -->|policyRevision| PolicyEdition
    PolicyEdition -->|Core isVersionOf| Policy
    Review -->|Mapping reviewer| Actor
    ResponsibilityAssignment -->|actor| Actor
    ResponsibilityAssignment -->|optional issuer| Issuer
    AuthorityAssertion -->|issuer| Issuer
    AuthorityAssertion -->|optional purpose| InformationPurpose
    AuthorityAssertion -->|scope| BusinessScope
    AuthorityAssertion -->|actor| Actor
    AuthorityAssertion -->|aboutRevision| MappingRevision
    Review -->|Mapping reviewedRevision| MappingRevision
    Withdrawal -->|withdrawsAuthority| AuthorityAssertion
    Review -->|Mapping evidence| EvidenceReference
    EvidenceReference -->|representation| Representation
```

GovernancePolicy specializes Core SemanticResource. An edition is an ordinary Core ResourceVersion with an exact owner, version identifier, optional lifecycle and Core effective interval. A policyRevision pin must identify an edition of a GovernancePolicy. Reusing a policy IRI in a new statement never advances an older pin. Stable subjects and exact editions have separate predicates. Each scoped declaration uses exactly one of them.

The seven subclasses of GovernanceDeclaration describe individually identified statements. Evidence records and withdrawals likewise have their own IRIs. These records have no implicit successor. Issue a fresh identifier for a changed responsibility, scope, subject, decision context or evidence description. Keep the old declaration and interval available. Only policy histories require a Core revision series in this model. The registry retains old graph snapshots and immutable revision definitions.

## Vocabulary

The stable prefix `kgov` expands to `https://karabakom.org/karabakom/ontology/governance/`. The development ontology IRI appends `0.1.0-SNAPSHOT/`. The ontology directly imports versioned Core. Every class and property carries an English label and definition.

| Class | Definition | Consumer and reason for introducing the class |
|---|---|---|
| `GovernancePolicy` | Maintained identity of a policy whose editions use Core resource revisions. | Policy maintainers need to distinguish a policy history from other Core histories when validating an edition pin. |
| `GovernanceDeclaration` | Identified statement about one resource history or one exact revision. | Catalog readers need to distinguish statements about an entire history from statements about one revision. Core supplies the targets but has no qualified statement about them. |
| `ResponsibilityAssignment` | Statement assigning a particular duty to an actor for a governed subject. | Stewards need an identified duty with a party and business scope. Asset provider roles describe delivery of a service. |
| `AuthorityAssertion` | Issuer declaration that an actor holds a specified authority in a specified scope. | Reviewers need to inspect who asserted a scoped authority under which edition. A responsibility assignment supplies no such mandate. |
| `AuthorityWithdrawal` | Dated issuer declaration withdrawing one identified assertion of authority. | Auditors need to identify a particular assertion and retain both its issuer and the later withdrawing party. Core retirement concerns a resource revision. |
| `AccessRequirement` | Declared security scheme and permission required for access to the subject. | Consumers need a designated security scheme and permission. Interface describes technical access and the realization of contract slots. |
| `UsageConstraint` | Policy condition describing an intended purpose of use for the subject. | Consumers need business purpose, audience and organizational restrictions independently of the technical scheme used for access. |
| `ClassificationAssignment` | Issuer assignment of a designation from an identified classification scheme. | Data stewards need a local scheme, assigned designation and assigning party on one subject. An ontology term citation alone cannot record that assignment. |
| `EvidenceReference` | Identified provenance record describing the origin of one cited representation. | Auditors need an origin, observation time and representation identifier usable by other modules. Core SemanticReference describes an ontology term and the document that defines it. |
| `ValidationObservation` | Historical declaration of a provider result over a data capture and shape capture. | Publishers need to preserve the execution status and outcome on a captured input. Core lifecycle and Mapping review outcomes describe different events. |
| `FreshnessRequirement` | Declared maximum age of the source observation used for the subject. | Consumers need an age bound on observations. Core effective dates describe a revision and cannot express an acceptable age. |

| Property | RDF value | Definition |
|---|---|---|
| `aboutResource` | IRI | Stable resource history addressed without choosing an edition. |
| `aboutRevision` | IRI | Exact resource revision addressed by the statement. |
| `policyRevision` | IRI | Exact edition of the policy under which the statement was made. |
| `actor` | IRI | Identified party assigned the duty or described as holding authority. |
| `issuer` | IRI | Party identified as the originator of this statement or evidence record. |
| `scope` | IRI | Identified business or organizational boundary of a duty or authority. |
| `evidence` | IRI | Evidence record cited in support of the declaration. |
| `responsibilityRole` | IRI | Locally designated duty such as ownership or stewardship. |
| `authorityRole` | IRI | Locally designated authority claimed for the actor. |
| `withdrawsAuthority` | IRI | Specific authority assertion to which the withdrawal applies. |
| `securityScheme` | IRI | Designation of the security scheme required by the publisher. |
| `requiredPermission` | IRI | Permission designation specified as an access prerequisite. |
| `consumerCategory` | IRI | Category of consumer covered by a usage condition. |
| `purpose` | IRI | Information purpose covered by an authority assertion or required by a usage condition. |
| `organization` | IRI | Organizational boundary attached to the usage condition. |
| `classificationScheme` | IRI | Scheme within which the assigned classification has meaning. |
| `classification` | IRI | Designation selected from the stated classification scheme. |
| `representation` | IRI | Exact identified representation described by this evidence record. |
| `sourceRevision` | IRI | Source resource revision from which the cited representation originates. |
| `dataCapture` | IRI | Identifier for the asserted data capture submitted for validation. |
| `shapeCapture` | IRI | Identifier for the detached set of shapes submitted for validation. |
| `reportEvidence` | IRI | Evidence reference identifying the representation of the validation report. |
| `declaredAt` | xsd:dateTimeStamp | Instant at which the party made the declaration. |
| `validFrom` | xsd:dateTimeStamp | Inclusive start of the declared effective interval. |
| `validUntil` | xsd:dateTimeStamp | Exclusive end of the declared effective interval. |
| `observedAt` | xsd:dateTimeStamp | Instant at which the cited source representation was observed. |
| `sha256` | xsd:string | Lowercase hexadecimal SHA-256 of the octets of the specified representation. |
| `mediaType` | xsd:string | Declared media type of the cited representation. |
| `validatedAt` | xsd:dateTimeStamp | Instant recorded for this validation operation. |
| `shapeDigest` | xsd:string | SHA-256 reported by the provider for the identified shape capture. |
| `shapeSource` | xsd:string | Source identifier or resource path included in the shape capture. |
| `provider` | xsd:string | Name of the validation provider recorded for the operation. |
| `providerVersion` | xsd:string | Version of the validation provider when known. |
| `executionStatus` | xsd:string | Execution status name from the detached validation result. |
| `conformanceOutcome` | xsd:string | Provider conclusion about the entire validated data capture. |
| `returnedFindings` | xsd:integer | Number of findings retained in the detached result. |
| `totalFindings` | xsd:integer | Number of findings reported before retention limits. |
| `maximumAgeSeconds` | xsd:integer | Maximum acceptable age in whole seconds of a source observation. |
| `assessedAt` | xsd:dateTimeStamp | Instant of a recorded freshness assessment, when one was performed. |

## Actors, policies and authority

An actor, issuer, organization or local role is an identified IRI. A publisher can reuse an organization or person already described elsewhere. Governance requires no additional actor class or account. It describes responsibility and authority independently. An owner and steward can coexist, and two offices can both claim the same ownership role. AuthorityAssertion requires an actor, issuer, role, subject, scope and exact policy revision. AuthorityWithdrawal names one assertion, its withdrawing party and declaration time. A publisher may also state an effective interval. Preserve both records even if the parties disagree.

The historical Mapping example already uses distinct IRIs for approvalReviewer, closingPolicy and approvalRecord. In the composed graph, closingPolicy is the first edition of a separately named policy history. approvalRecord identifies a provenance-bearing evidence record. The approval and the authority refer to the same reviewer and principal1. The successor principal2 has its own identity. Mapping retains its own outcomes, review validity and withdrawal links. A Governance withdrawal concerns a declaration of authority. Neither the presence of a matching interval nor the existence of a review authenticates its issuer.

A responsibility assignment can name its issuer, including the responsible actor itself. Historical assignments can leave the issuer unknown. Even an explicit issuer IRI is a claim whose attribution requires independent verification. Provider identity, structural ownership and naming authority supply no organizational mandate.

The optional authority purpose identifies the information use for which the issuer designates the actor. Scope identifies the business or organizational boundary. Two sources can serve different purposes within one scope, and several issuers can make competing declarations. An omitted purpose leaves the intended use unknown. A UsageConstraint still requires a purpose and a policy edition.

## Access, classification and usage

AccessRequirement records one scheme and one or more required permission designations, the subject and the policy edition. The principal and exposure capabilities use different permission designations. UsageConstraint describes a purpose, with optional consumer category and organization. ClassificationAssignment identifies one scheme, a value within the scheme, an issuer and a policy edition. A classification of an archive edition does not propagate to its contract, schema members or consumers. Missing declarations leave permission and prohibition unknown. Requirement IRIs contain designations only. Technical authentication bindings belong to the technical interface.

## Evidence, provenance and time

EvidenceReference is the provenance record for one identified representation. Its issuer and observedAt identify the claimed origin and source observation instant. sourceRevision optionally pins the originating resource edition, whose owner identifies its history. The representation may also have a media type and one SHA-256 of its octets. The sha256 predicate fixes the algorithm and the profile checks 64 lowercase hex digits. SourceDocumentDigest in Core is specific to a term citation. A reportEvidence link identifies a report-backed declaration. A record without that link supplies only caller metadata about the operation. Neither form certifies the bytes or a trusted chain of custody. Graph membership alone does not attribute an individual triple to a party.

Core effectiveFrom and effectiveUntil retain their revision-specific semantics. Identified declarations and withdrawals use validFrom (inclusive) and validUntil (exclusive). declaredAt records the act of declaring. observedAt records observation of a source representation. validatedAt identifies a historical validation operation. assessedAt is optional metadata about a freshness assessment. maximumAgeSeconds is a nonnegative bound. A freshness requirement can be stated before any source has been observed. The closing fixture allows 86,400 seconds and the operational fixture 120 seconds. No shape reads a system clock.

## Validation observations

The vocabulary uses the literal enum names of the engine's detached ValidationResult. A record identifies its subject, data and shape captures, provider, validation instant, status, outcome and retained and total finding counts. Optional shapeDigest identifies the shape capture using the engine's digest convention. shapeSource can repeat for a combined set. Report evidence and provider version can be preserved separately. An independent data capture can have a caller-supplied identifier when the engine has no registry snapshot ID. Record the relationship to the validated subject explicitly. A provider outcome describes its selected graph and shape targets. Resource-by-resource focus coverage requires independent evidence.

| Execution status | Allowed outcome | Finding inventory |
|---|---|---|
| COMPLETE | CONFORMANT or NON_CONFORMANT | All findings retained |
| RESULT_LIMIT | CONFORMANT or NON_CONFORMANT | Findings or report export truncated. Counts may still be equal |
| INPUT_LIMIT, UNSUPPORTED, INVALID_SHAPES, TIMEOUT, EXECUTION_FAILURE | UNDETERMINED | Both counts zero with no provider report |

Both counts are nonnegative and returned findings cannot exceed the total. A conformant report has zero findings in this representation. A non-conformant report has a positive total. The fixtures describe synthetic observations with explicit capture identifiers. The ontology does not execute the validation or establish current conformance of successor editions.

### Following evidence from a declaration

In the synthetic archive example, follow the assignment's `evidence` to an EvidenceReference. Its `representation` identifies the packaged [execution description](../libraries/karabakom-engine/src/test/resources/governance/run.ttl). Load that Turtle alongside the selected fixture graph, then run the [evidence inspection](../libraries/karabakom-engine/src/test/resources/governance/run-evidence.rq). It returns the data and shape capture identities, profile identity and version via a cited selection record, provider and version, status, outcome, counts and represented report. The synthetic capture and report IRIs identify examples. Resolving their bytes would require a publisher archive.

For real observations, retain the exact profile selection and its manifest bytes. A mutable SNAPSHOT label alone cannot identify a historical shape set. Preserve the shape capture ID, paths and engine digest alongside the selection. ValidationResult supplies capture metadata, provider, status, outcome, returned findings, total count and optional report triples. Independent input needs a caller-supplied snapshot identity. The caller also supplies provider-version and publication metadata.

A completed execution describes a provider operation. Structural conformance describes the selected graph under the selected shapes. A profile's target descriptions and a fixture population count document intended coverage. ValidationResult exposes focus nodes for findings but does not enumerate every inspected conforming node. Neither zero findings nor COMPLETE establishes inspected coverage. A producer with independent instrumentation can cite a retained intended/inspected inventory through another EvidenceReference. Complete coverage capture still requires provider instrumentation and retention.

Integrity requires retrieving the cited bytes and independently checking their digest. Authenticated provenance requires verifying who issued them. Publication authorization requires the applicable publisher policy. Established source authority requires separately evaluating the issuer's mandate, purpose, scope, revision, interval, withdrawals and supporting evidence. The structural report performs none of those decisions.

## Banking example

```turtle
@prefix g: <https://karabakom.org/karabakom/ontology/governance/> .
@prefix ex: <urn:fixture:governance:> .
@prefix reviews: <urn:fixture:mapping:> .

ex:reviewAuthority a g:AuthorityAssertion ;
    g:aboutRevision reviews:principal1 ; g:actor reviews:approvalReviewer ;
    g:issuer ex:committee ; g:authorityRole ex:principalReviewer ;
    g:scope ex:closingLedger ; g:policyRevision reviews:closingPolicy .
```

The complete fixture adds dated limits, evidence and a later withdrawal. Its stable ownership declarations omit a policy edition where the publisher has supplied none. Its offering-specific duties retain separate editions of the governed offering and policy. The source summaries in the standalone test carry only enough Core information to check the pins. The joint test replaces them with the original Capability, Asset, Data, Interface and Mapping descriptions selected through the relevant ontology closures.

## Inspection queries

Run the following SELECTs on the explicitly composed asserted graph. The files below are also the regression test inputs. The test exercises the production query guard on the ontology union and checks the projected bindings on the synthetic graph. Optional dimensions remain unbound when absent.

The [dataset duty inspection](../libraries/karabakom-engine/src/test/resources/governance/dataset-duty.rq) projects actor, issuer, role, interval, scope and evidence on the archive edition. The [source inspection](../libraries/karabakom-engine/src/test/resources/governance/source-purpose.rq) reads the asserted archive declarations and the successor at midnight UTC on 20 November 2026. A start at that instant is included and an end at that instant is excluded. It retains expired rows, competing declarations, missing evidence and a successor with no assertion. Interval membership alone confers no authority. Add [the attribution fixture](../libraries/karabakom-engine/src/test/resources/governance/attribution.ttl) to the historical example for these inspections.

Inspect both subject predicates and optional policy editions, including stable ownership without a policy pin. [Query source](../libraries/karabakom-engine/src/test/resources/governance/declarations.rq)

```sparql
PREFIX g: <https://karabakom.org/karabakom/ontology/governance/>
SELECT ?record ?targetKind ?subject ?policy ?issuer ?purpose WHERE {
  VALUES ?targetKind { g:aboutResource g:aboutRevision }
  ?record ?targetKind ?subject .
  OPTIONAL { ?record g:policyRevision ?policy }
  OPTIONAL { ?record g:issuer ?issuer }
  OPTIONAL { ?record g:purpose ?purpose }
}
```

Join a review to the recorded actor, policy, representation and assertion for its exact revision. Compare the returned review timestamp to the recorded half-open interval. The withdrawal remains independently visible. [Query source](../libraries/karabakom-engine/src/test/resources/governance/review-context.rq)

```sparql
PREFIX g: <https://karabakom.org/karabakom/ontology/governance/>
PREFIX m: <https://karabakom.org/karabakom/ontology/mapping/>
PREFIX k: <https://karabakom.org/karabakom/ontology/core/>
SELECT ?review ?revision ?reviewer ?policy ?evidence ?representation ?authority ?scope ?at ?start ?end ?withdrawal WHERE {
  ?review m:reviewedRevision ?revision ; m:reviewer ?reviewer ; m:policy ?policy ;
          m:evidence ?evidence ; m:reviewedAt ?at .
  ?policy k:isVersionOf/a g:GovernancePolicy .
  ?evidence g:representation ?representation .
  ?authority a g:AuthorityAssertion ; g:aboutRevision ?revision ; g:actor ?reviewer ;
             g:policyRevision ?policy ; g:scope ?scope .
  OPTIONAL { ?authority g:validFrom ?start }
  OPTIONAL { ?authority g:validUntil ?end }
  OPTIONAL { ?withdrawal g:withdrawsAuthority ?authority }
}
```

Follow explicit supersession of both the policy and the offering and return both responsibility declarations. [Query source](../libraries/karabakom-engine/src/test/resources/governance/history.rq)

```sparql
PREFIX g: <https://karabakom.org/karabakom/ontology/governance/>
PREFIX k: <https://karabakom.org/karabakom/ontology/core/>
SELECT ?priorDuty ?priorSubject ?priorPolicy ?nextDuty ?nextSubject ?nextPolicy WHERE {
  ?priorDuty a g:ResponsibilityAssignment ; g:aboutRevision ?priorSubject ; g:policyRevision ?priorPolicy .
  ?nextDuty a g:ResponsibilityAssignment ; g:aboutRevision ?nextSubject ; g:policyRevision ?nextPolicy .
  ?nextSubject k:supersedesVersion ?priorSubject . ?nextPolicy k:supersedesVersion ?priorPolicy .
}
```

Read required permissions for capabilities alongside dataset classifications and usage conditions under the same policy. [Query source](../libraries/karabakom-engine/src/test/resources/governance/conditions.rq)

```sparql
PREFIX g: <https://karabakom.org/karabakom/ontology/governance/>
SELECT ?subject ?policy ?scheme ?permission ?classification ?purpose ?organization WHERE {
  { ?record g:aboutResource ?subject ; g:policyRevision ?policy ;
            g:securityScheme ?scheme ; g:requiredPermission ?permission }
  UNION
  { ?record g:aboutRevision ?subject ; g:policyRevision ?policy ;
            g:classificationScheme ?scheme ; g:classification ?classification .
    OPTIONAL { ?usage a g:UsageConstraint ; g:aboutRevision ?subject ; g:policyRevision ?policy ; g:purpose ?purpose .
               OPTIONAL { ?usage g:organization ?organization } } }
}
```

Inspect captured outcomes, counts and optional reports alongside source observation times and age requirements. [Query source](../libraries/karabakom-engine/src/test/resources/governance/observations.rq)

```sparql
PREFIX g: <https://karabakom.org/karabakom/ontology/governance/>
SELECT ?subject ?status ?outcome ?capture ?report ?returned ?total ?observed ?age ?assessment WHERE {
  { ?record g:aboutRevision ?subject ; g:executionStatus ?status ; g:conformanceOutcome ?outcome ;
            g:dataCapture ?capture ; g:returnedFindings ?returned ; g:totalFindings ?total .
    OPTIONAL { ?record g:reportEvidence ?report } }
  UNION
  { ?record g:aboutRevision ?subject ; g:maximumAgeSeconds ?age .
    OPTIONAL { ?record g:evidence/g:observedAt ?observed }
    OPTIONAL { ?record g:assessedAt ?assessment } }
}
```


## Structural validation, composition and reuse

Select the Core and Governance TBoxes, both profiles and the asserted descriptions. The profile uses named class targets and property-subject targets for partial descriptions. It checks typed subjects, exact policy owners, local role and scope designations, intervals, evidence syntax and observation status/count combinations. Its constraints use admitted SHACL Core components. Structural success leaves the business applicability of a claim open. For example, moving a review authority pin to a well-formed successor passes both profiles while breaking the join to the original review.

Catalog aliases resolve to the bundled module and its ONTOLOGY named graph. Shapes and synthetic declarations are loaded explicitly. Consumers may compose the other native modules or independently pinned vendor graphs. The existing Asset provider role, Core SemanticReference, Interface binding, Mapping review and Mapping evidence IRI retain their original meanings.

PROV-O activities and agents and OMG Commons classification and designation concepts are possible references for later alignment review. This increment needs narrower resource-edition and report-capture semantics. It adds no vendor classes, imports or equivalence axioms. Local role, scheme, purpose, audience and security designations belong to the publisher.

Registry decisions link the exact plan, base, shape evidence and resulting snapshot. Independent validation captures retain their own evidence requirements. Discovery can evaluate exact usage conditions and independently authenticated endorsements of published authority assertions. A ResponsibilityAssignment identifies a duty. An AuthorityAssertion records a mandate claimed by its named issuer. A registry endorsement records a separate machine principal accepting that exact declaration and its evidence. A maximumAgeSeconds declaration specifies an age bound. Its presence, an aggregation window, a current lease or the time of publication cannot establish the age of operational data. See [Discovery](semantic-discovery.md) and [authority permissions](provider-security.md).
