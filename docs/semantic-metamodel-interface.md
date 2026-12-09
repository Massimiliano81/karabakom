# Native Interface and Protocol model

A provider can describe the same loan-principal commitment through an HTTP route, an MCP tool and an A2A interaction. A binding identifies the exact offering revision, the contract revision it implements and the technical operation to inspect. The provider is recovered through the offering's role declaration. Nothing in that chain grants permission or proves that the endpoint is live.

## Ownership and histories

```mermaid
flowchart LR
  B[Binding revision] -->|exposesOfferingRevision| O[Offering revision]
  B -->|implementsContractRevision| C[Contract revision]
  O -->|commitsToContractRevision| C
  B -->|usesOperation| P[Operation definition]
  I[Interface revision] -->|hasOperation| P
  P -->|specifiedBy| S[Specification revision]
  P -->|usesEndpoint| E[Endpoint description]
  B -->|hasCorrespondence| F[Field correspondence]
  F -->|contractSlot| K[Contract parameter]
  C -->|hasParameter| K
  F -->|withinContainer| G[Repeated technical container]
  B -->|hasContainer| G
```

TechnicalInterface, ProtocolBinding and InterfaceSpecification specialize Core SemanticResource. Their histories use Core ResourceVersion, isVersionOf and versionIdentifier. Stable identities need independent IRIs. A name, route, skill or URL can change or be shared. Give each new interface revision fresh operation definitions and each binding revision fresh correspondences and containers. An endpoint IRI identifies a particular location/transport description. Operations can reuse that description; a changed location receives a new description IRI.

An asset can expose several interfaces through offerings and bindings. Interface identity carries no exclusive asset ownership axiom. Multiple independent bindings can expose one offering revision. Old pins continue to identify old operations and artifact revisions when successors are added. This policy extends the ownership boundary of ADR 0012 and the observation grouping boundary of ADR 0013. [ADR 0014](adr/0014-binding-revisions-and-technical-selectors.md)

## Classes and properties

The prefix kif expands to `https://karabakom.org/karabakom/ontology/interface/`. Version 0.1.0-SNAPSHOT uses the version IRI under that base and Apache-2.0 metadata. The profile applies local constraints to the following terms. The ontology has no property chains, global domain/range assertions, disjointness or equivalence axioms.

| Class | Meaning |
|---|---|
| TechnicalInterface | Persistent identity of a technical surface exposing operations. |
| InterfaceOperation | Technical interaction entry defined in one interface revision. |
| Endpoint | Identified description of an access location and its transport. |
| InterfaceSpecification | Persistent identity of a technical description artifact with independently identified revisions. |
| ProtocolBinding | Persistent identity of one technical exposure of a provider offering. |
| ParameterCorrespondence | Binding-revision declaration of the technical representation of a specific semantic slot. |
| ObservationContainer | Binding-revision description of a repeating technical container within which member selectors are relative to one occurrence. |
| ProtocolKind | Application-level access convention used by a technical operation. |
| InteractionMode | Declared pattern of interaction supported by a binding revision. |
| ParameterLocation | Direction-specific region of a technical interaction containing a representation. |

In the table, Interface, Binding and Specification denote **revisions**. Selector denotes either a field correspondence or a container. Revision values are identified Core revisions; Slot values are identified Capability ContractParameters. URI literals must satisfy the existing Core absolute-IRI check. All strings are nonempty, and a digest has 64 lowercase hexadecimal characters.

| Property | Subject | Value | Count | Meaning |
|---|---|---|---|---|
| `kif:hasOperation` | Interface | InterfaceOperation | 1..many | Includes an operation in this interface revision. |
| `kif:operationIdentifier` | Operation | xsd:string | 1 | Designates the interaction entry within the pinned description artifact. |
| `kif:usesEndpoint` | Operation | Endpoint | 1 | Identifies the access location description for this operation. |
| `kif:specifiedBy` | Operation | Revision | 1 | Pins the technical document revision describing this operation. |
| `kif:protocol` | Operation | ProtocolKind | 1 | Identifies the access convention used by this operation. |
| `kif:protocolVersion` | Operation | xsd:string | 1 | Declares the version of the access convention for the operation. |
| `kif:httpMethod` | Operation | xsd:string | 0..1 | Declares the HTTP method used by the described interaction. |
| `kif:routeTemplate` | Operation | xsd:string | 0..1 | Records the route template relative to the described endpoint. |
| `kif:advertisedSkill` | Operation | xsd:string | 0..1 | Names an advertised agent skill providing context for this interaction entry. |
| `kif:securityMetadata` | Operation | xsd:string | 0..1 | JSON encoding of bounded nonsecret acquired security requirements and referenced scheme definitions; it does not verify remote authentication behavior. |
| `kif:inputMediaType` | Operation | xsd:string | 0..many | Declares a media type accepted by the operation. |
| `kif:outputMediaType` | Operation | xsd:string | 0..many | Declares a media type produced by the operation. |
| `kif:accessLocation` | Endpoint | xsd:anyURI | 1 | Identifies the described access location without dereferencing it. |
| `kif:transport` | Endpoint | xsd:string | 1 | Names the transport or access profile for the endpoint. |
| `kif:artifactLocation` | Specification | xsd:anyURI | 1 | Identifies where the specified artifact revision is described as accessible. |
| `kif:artifactKind` | Specification | xsd:string | 1 | Designates the kind of technical description in this revision. |
| `kif:dialectVersion` | Specification | xsd:string | 1 | Identifies the description format version independently of the artifact revision. |
| `kif:artifactDigest` | Specification | SHA-256 string | 0..1 | Records the declared SHA-256 digest of the artifact bytes. |
| `kif:exposesOfferingRevision` | Binding | Revision | 1 | Pins a binding revision to the exact provider offering revision it exposes. |
| `kif:implementsContractRevision` | Binding | Revision | 1 | Pins the semantic contract revision this binding declares it implements. |
| `kif:usesOperation` | Binding | InterfaceOperation | 1 | Identifies the exact revision-owned operation used by the binding. |
| `kif:interactionMode` | Binding | InteractionMode | 1..many | Declares an interaction pattern of this binding revision. |
| `kif:hasCorrespondence` | Binding | ParameterCorrespondence | 0..many | Owns a declaration connecting one semantic slot to one technical representation. |
| `kif:hasContainer` | Binding | ObservationContainer | 0..many | Owns a repeated technical observation scope in this binding revision. |
| `kif:technicalSchemaDialect` | Binding | xsd:string | 0..1 | Names the dialect of explicitly supplied technical direction schemas. |
| `kif:technicalInputSchema`, `kif:technicalOutputSchema` | Binding | bounded JSON schema string | 0..1 each | Retain technical structure independently of the semantic contract slots. |
| `kif:emptyTechnicalInput`, `kif:emptyTechnicalOutput` | Binding | xsd:boolean true | 0..1 each | Explicitly assert a direction without technical positions. |
| `kif:unsupportedSlot` | Binding | Slot | 0..many | Explicitly declares a pinned contract slot unsupported by this binding revision. |
| `kif:contractSlot` | Correspondence | Slot | 1 | Identifies the exact contract parameter represented by the technical selector. |
| `kif:withinContainer` | Correspondence | ObservationContainer | 0..1 | Scopes this selector to a single occurrence of an identified repeated container. |
| `kif:location` | Selector | ParameterLocation | 1 | Identifies the directional region containing the selected field or container. |
| `kif:selector` | Selector | xsd:string | 1 | Records an uninterpreted field designation in the stated notation and scope. |
| `kif:selectorNotation` | Selector | xsd:string | 1 | Identifies the language or convention used to interpret the selector text. |

### Controlled terms

| Vocabulary | Member | Interpretation |
|---|---|---|
| ProtocolKind | REST | REST access over HTTP. |
| ProtocolKind | MCP | An interaction described using the Model Context Protocol. |
| ProtocolKind | A2A | An interaction described using the Agent2Agent protocol. |
| InteractionMode | REQUEST_RESPONSE | A synchronous request with a corresponding response. |
| InteractionMode | TASK | An interaction whose result may be obtained after task submission. |
| InteractionMode | STREAM | An interaction delivering a sequence of updates. |
| InteractionMode | UNKNOWN | The interaction pattern has not been established. |
| ParameterLocation | PATH | An input encoded in a request path. |
| ParameterLocation | QUERY | An input in the request query. |
| ParameterLocation | ARGUMENT | An input in a structured argument or request body. |
| ParameterLocation | RESULT | An output in a structured result or response body. |
| ParameterLocation | MESSAGE_INPUT | Content accepted in an incoming message. |
| ParameterLocation | MESSAGE_OUTPUT | Content delivered in an outgoing message. |

## Technical descriptions

Native registration can carry bounded technical schemas on a binding revision in the existing N-Quads envelope. The schema covers its direction, including parent structure; correspondences keep their JSON Pointer selectors and semantic slot pins. A direction with neither schema nor explicit empty assertion remains missing. The technical datatype comes from the schema, not `kcap:valueDatatype`. The Registry qualifies only a validated retained declaration under its current provider authorization, checking the exact packet digest and the selected binding revision. Existing declarations without this evidence remain admissible and incomplete for technical qualification.

* **REST.** The example separates the endpoint base, transport, HTTP method, route template and document-local operation identifier. Named path and query inputs are distinct from fields in a result. Optional media type declarations describe representations. GET adds no semantic effect or authorization assertion.
* **MCP.** An operation identifier names a tool in a specific tool-definition revision. Access location and transport describe the server surface. Arguments and result fields can have different identifiers from a REST operation. The pinned document is the reference point for any technical schemas it supplies; this increment does not parse those schemas.
* **A2A.** A public Agent Card advertises a skill and interface, but the skill advertisement alone supplies no deterministic contract. The bounded governed publication profile represents an owner-declared JSON-RPC `SendMessage` direct-message interaction. An owner may declare multiple scalar input and output properties with explicit JSON Pointer correspondences, types and required status. Supported types are string, integer, number and boolean, including date and date-time formats for strings. Unrepresented schema constraints and nested structures are rejected. The original Card and owner supplement remain separately pinned. `kif:securityMetadata` carries bounded nonsecret Card requirements and referenced HTTP bearer definitions as JSON; it is acquired metadata, not an owner assertion or verified remote behavior. The interaction specification's artifact location identifies the advertised service endpoint under the existing service-location convention, not a Card or owner-declaration download URL. Task, stream, unsupported security and other unrepresented shapes stay private.
* **Artifact reproducibility.** Core versionIdentifier distinguishes document revisions. artifactKind and dialectVersion describe format; protocolVersion describes the access convention. An optional artifactDigest identifies declared bytes. A named revision and mutable location without verified bytes cannot establish byte-level reproducibility. Core sourceDocumentDigest describes a cited ontology document and would type the subject as a Core SemanticReference, so it is inappropriate for a technical artifact revision.

The protocol and dialect versions in the fixture are synthetic. The project has not qualified these examples against normative OpenAPI, MCP or A2A releases. The common profile admits descriptions of all three and imposes no version-specific wire requirements. Use only nonsecret access metadata. No authentication material or access flows are modeled. The profile checks structure, not the safety or secrecy of arbitrary text.

## Correspondence and repetition

Each correspondence points to one parameter of the binding's pinned contract. kcap:direction already distinguishes inputs and outputs; the technical location must agree. Multiple fields may refer to one slot, and different correspondences may use different selector notations. A field name or JSON Pointer is descriptive text. The model assigns no transformation or equivalence to it.

A missing correspondence leaves the representation unknown. unsupportedSlot makes an explicit negative declaration about one slot in this binding. The profile rejects a simultaneous field correspondence for that slot. Partial bindings remain structurally admissible. Coverage of every mandatory slot, semantic compatibility and eligibility would require stronger publication and discovery policies.

The batch example has **one required output slot** containing a collection. The technical container selects the observations array. Its four relative field selectors apply within each occurrence and cite the original loan key, amount, currency and date elements in the optional Data join. The Data schema's occurrence bounds apply within one logical observation. No array-zip convention or second logical schema is needed. Nested groups and cross-observation joins remain deferred.

## Banking examples and inspection

The [bindings fixture](../libraries/karabakom-engine/src/test/resources/interface/bindings.ttl) extends the Capability banking fixture. In the following excerpts ex is urn:fixture:interface:, bank is urn:fixture:capability:, and kif, kcap, kcore and kasset are the corresponding stable native namespaces.

```turtle
ex:rest1Binding a kcore:ResourceVersion ;
    kcore:isVersionOf ex:restBinding ; kcore:versionIdentifier "1" ;
    kif:exposesOfferingRevision bank:historyOffering1 ;
    kif:implementsContractRevision bank:closing1 ;
    kif:usesOperation ex:rest1Op ; kif:interactionMode kif:REQUEST_RESPONSE .
ex:rowAmount a kif:ParameterCorrespondence ;
    kif:contractSlot ex:observations ; kif:location kif:RESULT ;
    kif:withinContainer ex:rows ; kif:selectorNotation "JSON Pointer" ; kif:selector "/amount" .
```

Inspect historical binding declarations, including the provider and specification:

```sparql
SELECT ?binding ?provider ?contract ?protocol ?mode ?entry ?access ?artifact WHERE {
  ?binding kif:exposesOfferingRevision bank:historyOffering1 ;
           kif:implementsContractRevision ?contract ; kif:usesOperation ?op ; kif:interactionMode ?mode .
  bank:historyOffering1 kcap:providerDeclaration/^kasset:hasProviderRole/kcore:isVersionOf ?provider .
  ?op kif:protocol ?protocol ; kif:operationIdentifier ?entry ;
      kif:usesEndpoint/kif:accessLocation ?access ; kif:specifiedBy ?artifact .
}
```

Inspect required slots, including slots without a declared field. The optional group identifies the scope of a relative selector:

```sparql
SELECT ?binding ?slot ?direction ?field ?notation ?selector ?group WHERE {
  ?binding kif:implementsContractRevision/kcap:hasParameter ?slot .
  ?slot kcap:minimumCardinality ?minimum ; kcap:direction ?direction .
  FILTER (?minimum > 0)
  OPTIONAL {
    ?binding kif:hasCorrespondence ?field .
    ?field kif:contractSlot ?slot ; kif:selectorNotation ?notation ; kif:selector ?selector .
    OPTIONAL { ?field kif:withinContainer ?group }
  }
}
```

## Offline composition and validation

Interface directly imports the versioned Core and Capability documents. Capability imports Asset and Core. Both Interface aliases map to ontologies/metamodel/karabakom-interface.ttl, classified in urn:karabakom:graph:ontology:karabakom-interface with role ONTOLOGY. The local closure contains four documents. Data remains independent. SHACL profiles and fixtures stay outside the default ontology union.

Validate the Interface closure and submitted assertions against the explicitly selected Core, Asset, Capability and Interface profiles. The joint example additionally selects Data and its profile. Identity targets follow incoming revision ownership; property targets catch untyped subjects, pin targets and incomplete declarations. Subclass checks use the asserted native hierarchy. The Interface checks preserve exact operation ownership, correspondence ownership, pin agreement, slot membership, direction and container location. OWL Micro supplies subclass classification. Neither OWL nor isolated validation can enforce durable historical immutability.

The [acceptance report](analysis/semantic-metamodel-interface-acceptance.md) records fixture focus populations and negative findings. Mapping reviews can qualify claims about the meaning of a technical correspondence. Governance may record authority, access requirements and validation evidence. Structural conformance itself establishes none of those claims.
