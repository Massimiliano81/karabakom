# Native Core model

Core supplies identities, revisions and qualified citations for descriptions shared by applications, datasets, services and agents. It loads as a single Turtle document with zero imports. The composition root adds the financial and functional ontologies when a consumer needs that context. The approved namespace and release decisions are recorded in [ADR 0010](adr/0010-capability-centric-metamodel.md).

## Identity and revision history

```mermaid
flowchart LR
    V2[Revision 2] -->|isVersionOf| R[Persistent resource]
    V1[Revision 1] -->|isVersionOf| R
    V2 -->|supersedesVersion| V1
    V2 -->|hasStatus| S[ResourceStatus individual]
    V2 -->|hasSemanticReference| Q[Qualified citation]
    Q -->|referencedTermKind| K[OntologyTermKind individual]
```

A SemanticResource has a persistent IRI regardless of where its descriptions are stored. ResourceVersion identifies one revision by its own IRI. Identical labels, revision strings, schema keys or representation URLs do not identify two revisions as the same entity. An RDF serialization is a representation of statements and can change formatting without changing their meaning. A description makes no commitment to registration, availability, authorization or authority.

Assert the revision-to-resource direction. Query its inverse for a history. Core omits a redundant hasVersion predicate, inverse axioms, keys and functional properties. A generic resource may exist before its first revision. A future publisher must enforce revision immutability, scoped identifiers, atomic updates and durable historical retention. OWL and a SHACL check against one graph cannot detect replacement of yesterday's graph.

The owner-approved Core ontology IRI and term namespace are both `https://karabakom.org/karabakom/ontology/core/` (prefix `kcore`). The current version IRI appends `0.1.0-SNAPSHOT/`. Append `0.1.0/` for an immutable published release of that version. The current distribution contains development content. Exact replay needs a pinned manifest and digests. A resource revision identifier is independent of ontology release and future capability contract versions. Preserve term IRIs across compatible releases and mint a new term for an incompatible meaning.

## Class and vocabulary inventory

| Class | Meaning |
|---|---|
| kcore:SemanticResource | Persistent semantic identity shared across descriptions of a resource over time. |
| kcore:ResourceVersion | Independently identified revision describing one persistent semantic resource. |
| kcore:ResourceStatus | Lifecycle classification available for describing the state of a revision. |
| kcore:SemanticReference | Qualified citation recording a term identifier and the interpretation intended by its author. |
| kcore:OntologyTermKind | Entity category intended by a particular reference to an ontology term. |

ResourceStatus and OntologyTermKind are native OWL classes with named vocabulary individuals. SHACL explicitly lists permitted values. This keeps a small profile offline and avoids OWL enumeration or an imported classification scheme. Multiple qualified citations may interpret the same target IRI differently. Each citation chooses one kind.

| Vocabulary | Members in the kcore namespace |
|---|---|
| ResourceStatus | DRAFT under preparation, ACTIVE designated for use, DEPRECATED migration advised, RETIRED withdrawn |
| OntologyTermKind | CLASS, OBJECT_PROPERTY, DATATYPE_PROPERTY, ANNOTATION_PROPERTY, NAMED_INDIVIDUAL, DATATYPE |

A status describes its revision. Effective intervals are half-open, with an inclusive start and exclusive end. At the instant one ACTIVE revision ends, a successor ACTIVE revision can begin. A missing boundary leaves that fact unspecified. Consumers must select and document their policy for open intervals and incomplete metadata. Concurrent active revisions, authority and current eligibility require explicit policy at a pinned evaluation instant. Core defines no transition state machine.

## Property inventory

All property IRIs below expand with `kcore`. Unprefixed classes are native. Domain and range carry OWL/RDFS entailments. Counts and vocabulary checks apply only in the structural profile.

| Property IRI | Kind | Domain → range | Definition | Profile rule |
|---|---|---|---|---|
| kcore:isVersionOf | Object | ResourceVersion → SemanticResource | Identifies the persistent resource described by this revision. | Exactly one named, explicitly typed resource per revision. Its IRI must differ from the revision IRI. |
| kcore:versionIdentifier | Datatype | ResourceVersion → xsd:string | Publisher-assigned revision label within the history of one resource. | One nonempty string per revision. |
| kcore:supersedesVersion | Object | ResourceVersion → ResourceVersion | Identifies an earlier revision of the same resource replaced by this revision. | Each target is a named, typed revision of the same resource. Reject cycles and self-links. |
| kcore:hasStatus | Object | ResourceVersion → ResourceStatus | Records the lifecycle classification asserted for this revision. | At most one of the four defined values. |
| kcore:effectiveFrom | Datatype | ResourceVersion → xsd:dateTimeStamp | Inclusive instant from which the revision applies. | Optional single timestamp with timezone. Earlier than any end. |
| kcore:effectiveUntil | Datatype | ResourceVersion → xsd:dateTimeStamp | Exclusive instant at which the revision ceases to apply. | Optional single timestamp with timezone. End is exclusive. |
| kcore:hasSemanticReference | Object | Unrestricted → SemanticReference | Associates a description with a qualified interpretation of an ontology term. | Each linked value must be typed SemanticReference. |
| kcore:referencedTermIRI | Datatype | SemanticReference → xsd:anyURI | Exact absolute IRI spelling of the term being cited. | Exactly one absolute-IRI literal. |
| kcore:referencedOntologyIRI | Datatype | SemanticReference → xsd:anyURI | Stable identifier of the ontology supplying the cited declaration. | Optional single absolute-IRI literal. |
| kcore:referencedOntologyVersionIRI | Datatype | SemanticReference → xsd:anyURI | Declared version IRI of the ontology supplying the cited declaration. | Optional single absolute-IRI literal. |
| kcore:referencedOntologyRelease | Datatype | SemanticReference → xsd:string | Release designation assigned by the source distribution. | Optional single nonempty string. |
| kcore:referencedTermKind | Object | SemanticReference → OntologyTermKind | Intended entity interpretation in this specific citation. | Exactly one of the six defined values. |
| kcore:sourceDocumentDigest | Datatype | SemanticReference → xsd:string | Lowercase SHA-256 hexadecimal digest of the original source document bytes. | Optional single lowercase SHA-256 digest (64 hex digits). |

## Citation and reuse decisions

Ordinary resource links use RDF nodes. Citation identifiers use literals typed xsd:anyURI, preserving the supplied lexical spelling and keeping the target outside the individual position of any OWL assertion. Core never constructs a target from a version directory. Source ontology and version IRIs record declarations, the release string names a distribution, and a digest identifies particular source bytes. These optional fields are independent. The shape checks syntax and occurrence. It cannot authenticate a digest, verify a release or prove that a document contains the target. To verify a citation, read the exact literal, use it as an IRI in a separately scoped declaration lookup, and check the intended kind and any pinned document evidence. A term occurrence as an object property does not exclude other possible entity kinds.

Use rdfs:label and rdfs:comment for readable descriptions, dct:description and dct:license for ontology metadata, and owl:versionInfo and owl:versionIRI on ontology headers. An optional dct:created annotation may describe creation time independently of effectivity. These predicates require no imports. The [reuse register](semantic-metamodel-ontology-reuse.md) identifies FIBO hasLoanBalance as a reference target. BIAN landscape concepts describe banking responsibilities. OMG scheme classifiers, community vocabularies and language descriptions do not supply revision identity or an intended OWL entity kind. Core defines the two small code lists locally. PROV-O, SKOS and DCAT alignment remains deferred. No new external distributions are required.

## Example description and query

```turtle
@prefix kcore: <https://karabakom.org/karabakom/ontology/core/> .
@prefix ex: <urn:fixture:core:> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
ex:resource a kcore:SemanticResource .
ex:second a kcore:ResourceVersion ; kcore:isVersionOf ex:resource ;
    kcore:versionIdentifier "2" ; kcore:hasStatus kcore:ACTIVE ;
    kcore:hasSemanticReference ex:citation .
ex:citation a kcore:SemanticReference ; kcore:referencedTermKind kcore:OBJECT_PROPERTY ;
    kcore:referencedTermIRI "https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasLoanBalance"^^xsd:anyURI .
```

```sparql
PREFIX kcore: <https://karabakom.org/karabakom/ontology/core/>
SELECT ?revision ?id ?prior WHERE {
  ?revision kcore:isVersionOf <urn:fixture:core:resource> ;
            kcore:versionIdentifier ?id .
  OPTIONAL { ?revision kcore:supersedesVersion ?prior }
} ORDER BY ?revision
```

## Offline composition and validation

Both Core aliases in `catalog/catalog-v001.xml` resolve to `ontologies/metamodel/karabakom-core.ttl`. The root imports the development version. The source classifier assigns the exact local document to the ONTOLOGY graph `urn:karabakom:graph:ontology:karabakom-core`. The root and vendor aliases, source document index, existing graph roles and selection rules still apply. The ontology union gains a Core family. The statement delta is 115 Core triples plus the root import. This gives 196 documents, 392 mappings, seven ontology families and ten named graphs. Core adds no persisted inferred statements.

Select `shapes/karabakom-core-shapes.ttl` explicitly using ShapeSet.load and ShaclValidationEngine. Shape identities are under `https://karabakom.org/karabakom/shapes/core/0.1.0-SNAPSHOT/`. The shapes are separate from bootstrap. Record the selected profile version, capture digest, asserted data snapshot, focus coverage, execution status and outcome. The profile targets typed resources, revisions and references plus subjects of citation links. Check target membership against the expected submitted identities. Untyped, isolated descriptions may have no focus. In the positive history fixture there is one resource, two revisions and one reference, with one revision also targeted as a citation-link subject.

OWL domain and range support type entailments in the existing scoped OWL Micro regime. There is no identity inference rule, term equivalence, cardinality or disjointness introduced by Core. Missing links can remain unknown under open-world semantics. Validation uses explicitly asserted types and trusted local shapes. Standard sh:lessThan compares effective timestamps. Qualified local SHACL-SPARQL checks revision identity, supersession cycles and common ownership. The absolute-IRI lexical check requires a scheme and excludes whitespace and angle brackets. It is a structural screen rather than a full IRI canonicalizer or resolver.

[Positive history](../libraries/karabakom-engine/src/test/resources/core/history.ttl) and [invalid descriptions](../libraries/karabakom-engine/src/test/resources/core/invalid.ttl) exercise these boundaries. Publication completeness, history-wide uniqueness, lifecycle selection, tamper detection and source authority belong to future registry policy. Later modules can refer to the stable Core terms without importing the composition root.
