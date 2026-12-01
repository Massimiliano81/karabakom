# Audit of the seven native SHACL profiles

Paths are relative to the ontology JAR. Prefixes and shape names are local to the linked Turtle file. The rows identify each named node shape, its direct targeting predicates, and its property shapes in source order. Repeated paths occur in distinct alternatives. A nested shape with no direct target is reached through its caller.

## Core

Profile namespace `https://karabakom.org/karabakom/shapes/core/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-core-shapes.ttl). Asserted ontology closure: core. Resource histories and their prior editions; typed targets of reference links. AbsoluteIRI is reused as a value shape by several modules. Registry existence and content identity remain external checks.

Fixture directory `libraries/karabakom-engine/src/test/resources/core/` contains `history.ttl`, `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| Resource | targetClass kcore:SemanticResource | Node constraints only |
| ReferenceLink | targetSubjectsOf kcore:hasSemanticReference | kcore:hasSemanticReference |
| Revision | targetClass kcore:ResourceVersion | kcore:isVersionOf, kcore:versionIdentifier, kcore:hasStatus, kcore:effectiveFrom, kcore:effectiveUntil, kcore:supersedesVersion |
| AbsoluteIRI | Nested only | Node constraints only |
| Reference | targetClass kcore:SemanticReference | kcore:referencedTermIRI, kcore:referencedTermKind, kcore:referencedOntologyIRI, kcore:referencedOntologyVersionIRI, kcore:referencedOntologyRelease, kcore:sourceDocumentDigest |

Constraint predicates: class, datatype, in, lessThan, maxCount, minCount, minLength, node, nodeKind, pattern, sparql. SPARQL constraints: 2. A revision needs a distinct persistent identity. Supersession must stay within one resource history and be acyclic.

## Asset

Profile namespace `https://karabakom.org/karabakom/shapes/asset/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-asset-shapes.ttl). Asserted ontology closure: core, asset. Typed assets and the revisions owning declarations and provider roles. The inverse role owner plus revision identity recovers the stable asset. Classification alone supplies no offering.

Fixture directory `libraries/karabakom-engine/src/test/resources/asset/` contains `banking.ttl`, `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| Asset | targetClass kasset:DigitalAsset | Node constraints only |
| Declaration | targetSubjectsOf kasset:hasComponent, kasset:dependsOnAsset, kasset:hasProviderRole | kcore:isVersionOf, kasset:hasComponent, kasset:dependsOnAsset, kasset:hasProviderRole |
| Role | targetClass kasset:ProviderRole | [ sh:inversePath kasset:hasProviderRole ] |

Constraint predicates: class, maxCount, minCount, nodeKind, sparql. SPARQL constraints: 1. An asset cannot be its own direct component in this revision.

## Capability

Profile namespace `https://karabakom.org/karabakom/shapes/capability/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-capability-shapes.ttl). Asserted ontology closure: core, asset, capability. Offerings, outcomes, contract histories, slots, effects, preconditions and provider roles with their asset owners. Qualifiers share a contract revision. Role and commitment checks do not prove availability.

Fixture directory `libraries/karabakom-engine/src/test/resources/capability/` contains `banking.ttl`, `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| Identity | targetClass kcap:Capability, kcap:CapabilityOffering, kcap:CapabilityContract | [ sh:inversePath kcore:isVersionOf ] |
| OfferingHistory | targetClass kcap:CapabilityOffering | [ sh:inversePath kcore:isVersionOf ] |
| Offering | targetSubjectsOf kcap:realizesCapability, kcap:providerDeclaration, kcap:commitsToContractRevision | kcore:isVersionOf, kcap:realizesCapability, kcap:providerDeclaration, kcap:commitsToContractRevision |
| Contract | targetSubjectsOf kcap:hasParameter, kcap:hasPrecondition, kcap:hasEffect, kcap:hasOperationKind; targetObjectsOf kcap:commitsToContractRevision | kcore:isVersionOf, kcap:hasParameter, kcap:hasPrecondition, kcap:hasEffect, kcap:hasOperationKind |
| Parameter | targetSubjectsOf kcap:direction, kcap:minimumCardinality, kcap:maximumCardinality, kcap:valueDatatype, kcap:identifierScheme, kcap:subjectKind, kcap:informationRole, kcap:temporalBasis, kcap:unit, kcap:qualifiesParameter; targetClass kcap:ContractParameter | [ sh:inversePath kcap:hasParameter ], rdfs:label, kcap:direction, kcap:minimumCardinality, kcap:maximumCardinality, kcap:valueDatatype, kcap:identifierScheme, kcap:subjectKind, kcap:informationRole, kcap:temporalBasis, kcap:unit, kcap:qualifiesParameter, kcap:maximumCardinality, kcap:maximumCardinality |
| Effect | targetSubjectsOf kcap:hasEffectKind; targetClass kcap:Effect | rdfs:comment, kcap:hasEffectKind |
| Precondition | targetClass kcap:Precondition | rdfs:comment |

Constraint predicates: class, datatype, in, lessThan, maxCount, minCount, minInclusive, minLength, node, nodeKind, not, or, sparql. SPARQL constraints: 1. A qualifier must describe a different slot in the same contract revision.

## Data

Profile namespace `https://karabakom.org/karabakom/shapes/data/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-data-shapes.ttl). Asserted ontology closure: core, asset, data. Dataset and schema histories, elements, qualifiers and scheme authorities. Bounds describe one observation. The profile does not follow a technical selector or resolve a citation.

Fixture directory `libraries/karabakom-engine/src/test/resources/data/` contains `banking.ttl`, `contract-citation.ttl`, `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| Dataset | targetClass kdata:Dataset | [ sh:inversePath kcore:isVersionOf ] |
| DataSchema | targetClass kdata:DataSchema | [ sh:inversePath kcore:isVersionOf ] |
| DatasetRevision | targetSubjectsOf kdata:describedBySchemaRevision | kcore:isVersionOf, kdata:describedBySchemaRevision |
| SchemaRevision | targetObjectsOf kdata:describedBySchemaRevision; targetSubjectsOf kdata:observedSubject, kdata:observationGrain, kdata:temporalBasis, kdata:hasElement | kcore:isVersionOf, kdata:observedSubject, kdata:observationGrain, kdata:temporalBasis, kdata:hasElement |
| Element | targetClass kdata:DataElement; targetSubjectsOf kdata:elementRole, kdata:logicalDatatype, kdata:minimumOccurrences, kdata:maximumOccurrences, kdata:fixedUnit, kdata:identifierScheme, kdata:qualifiesElement | [ sh:inversePath kdata:hasElement ], kdata:elementRole, kdata:logicalDatatype, kdata:minimumOccurrences, kdata:maximumOccurrences, kdata:maximumOccurrences, kdata:maximumOccurrences, kdata:identifierScheme, kdata:fixedUnit, kdata:qualifiesElement |
| ScalarAssociation | targetSubjectsOf kdata:qualifiesElement; targetObjectsOf kdata:qualifiesElement | kdata:maximumOccurrences |
| Scheme | targetObjectsOf kdata:identifierScheme; targetSubjectsOf kdata:namingAuthority | kdata:namingAuthority |

Constraint predicates: class, datatype, hasValue, lessThan, maxCount, minCount, minInclusive, node, nodeKind, not, or, sparql. SPARQL constraints: 1. A qualifier must describe a different element in the same observation structure.

## Interface

Profile namespace `https://karabakom.org/karabakom/shapes/interface/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-interface-shapes.ttl). Asserted ontology closure: core, asset, capability, interface. Binding, offering and contract editions; owned operations, endpoints, specifications, selectors and containers. An unsupported slot is allowed. Slot ownership and technical direction are already checked.

Fixture directory `libraries/karabakom-engine/src/test/resources/interface/` contains `bindings.ttl`, `invalid.ttl`, `observations.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| TechnicalInterfaceHistory | targetClass kif:TechnicalInterface | [ sh:inversePath kcore:isVersionOf ] |
| InterfaceSpecificationHistory | targetClass kif:InterfaceSpecification | [ sh:inversePath kcore:isVersionOf ] |
| ProtocolBindingHistory | targetClass kif:ProtocolBinding | [ sh:inversePath kcore:isVersionOf ] |
| Interface | targetSubjectsOf kif:hasOperation | kcore:isVersionOf, kif:hasOperation |
| Operation | targetSubjectsOf kif:operationIdentifier, kif:usesEndpoint, kif:specifiedBy, kif:protocol, kif:protocolVersion, kif:httpMethod, kif:routeTemplate, kif:advertisedSkill, kif:inputMediaType, kif:outputMediaType; targetClass kif:InterfaceOperation | [ sh:inversePath kif:hasOperation ], kif:operationIdentifier, kif:usesEndpoint, kif:specifiedBy, kif:protocol, kif:protocolVersion, kif:httpMethod, kif:routeTemplate, kif:advertisedSkill, kif:inputMediaType, kif:outputMediaType |
| Endpoint | targetSubjectsOf kif:accessLocation, kif:transport; targetClass kif:Endpoint | kif:accessLocation, kif:transport |
| Specification | targetSubjectsOf kif:artifactLocation, kif:artifactKind, kif:dialectVersion, kif:artifactDigest; targetObjectsOf kif:specifiedBy | kcore:isVersionOf, kif:artifactLocation, kif:artifactKind, kif:dialectVersion, kif:artifactDigest |
| Binding | targetSubjectsOf kif:exposesOfferingRevision, kif:implementsContractRevision, kif:usesOperation, kif:interactionMode, kif:hasCorrespondence, kif:hasContainer, kif:unsupportedSlot | kcore:isVersionOf, kif:exposesOfferingRevision, kif:implementsContractRevision, kif:usesOperation, kif:interactionMode, kif:hasCorrespondence, kif:hasContainer, kif:unsupportedSlot |
| Correspondence | targetSubjectsOf kif:contractSlot, kif:withinContainer; targetClass kif:ParameterCorrespondence | [ sh:inversePath kif:hasCorrespondence ], kif:contractSlot, kif:withinContainer, kif:location, kif:contractSlot, kcap:direction, kif:location, kif:contractSlot, kcap:direction |
| Container | targetClass kif:ObservationContainer | [ sh:inversePath kif:hasContainer ] |
| Selector | targetSubjectsOf kif:location, kif:selector, kif:selectorNotation; targetClass kif:ParameterCorrespondence, kif:ObservationContainer | kif:location, kif:selector, kif:selectorNotation |
| OfferingPin | targetObjectsOf kif:exposesOfferingRevision | kcore:isVersionOf |
| ContractPin | targetObjectsOf kif:implementsContractRevision | kcore:isVersionOf |

Constraint predicates: class, datatype, hasValue, in, maxCount, minCount, minLength, node, nodeKind, or, pattern, sparql. SPARQL constraints: 4. Offering and binding must commit to the same contract revision. An unsupported slot must belong to this contract and have no declared representation. The slot must belong to the contract pinned by the owning binding. The container must share the binding revision and technical location.

## Mapping

Profile namespace `https://karabakom.org/karabakom/shapes/mapping/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-mapping-shapes.ttl). Asserted ontology closure: core, mapping. Mapping history, either local or cited endpoints, contexts and reviews including any withdrawn approval. A syntactically valid owner pin can identify the wrong revision. Standalone validation needs no external term graph.

Fixture directory `libraries/karabakom-engine/src/test/resources/mapping/` contains `banking.ttl`, `identifiers.ttl`, `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| SemanticMapping | targetClass kmap:SemanticMapping | [ sh:inversePath kcore:isVersionOf ] |
| MappingRevision | targetClass kmap:MappingRevision; targetSubjectsOf kmap:source, kmap:target, kmap:relation, kmap:context | kcore:isVersionOf, kmap:source, kmap:target, kmap:relation, kmap:context |
| MappingEndpoint | targetClass kmap:MappingEndpoint; targetSubjectsOf kmap:stableResource, kmap:resourceRevision, kmap:ownedElement, kmap:designation, kmap:ownerRevision, kmap:endpointRole | kmap:stableResource, kmap:resourceRevision, kmap:ownedElement, kmap:designation, kmap:ownerRevision, kmap:endpointRole, kcore:hasSemanticReference, [ sh:alternativePath (kmap:stableResource kmap:resourceRevision kmap:ownedElement kmap:designation kcore:hasSemanticReference) ] |
| MappingContext | targetClass kmap:MappingContext; targetSubjectsOf kmap:businessPurpose, kmap:observedSubject, kmap:informationRole, kmap:identifierScheme, kmap:namingAuthority, kmap:unit, kmap:observationDate, kmap:observationGrain, kmap:temporalBasis, kmap:organization | kmap:businessPurpose, kmap:observedSubject, kmap:informationRole, kmap:identifierScheme, kmap:namingAuthority, kmap:unit, kmap:observationDate, kmap:observationGrain, kmap:temporalBasis, kmap:organization |
| MappingReview | targetClass kmap:MappingReview; targetSubjectsOf kmap:reviewedRevision, kmap:outcome, kmap:reviewer, kmap:reviewedAt, kmap:justification, kmap:evidence, kmap:policy, kmap:validFrom, kmap:validUntil, kmap:withdrawsApproval | kmap:reviewedRevision, kmap:outcome, kmap:reviewer, kmap:reviewedAt, kmap:justification, kmap:evidence, kmap:policy, kmap:validFrom, kmap:validUntil, kmap:withdrawsApproval |

Constraint predicates: class, datatype, in, lessThan, maxCount, minCount, minLength, nodeKind, sparql. SPARQL constraints: 6. Select exactly one representation, even if two predicates name the same referent. A member and its exact owner revision must occur together. Descriptions of the same member must agree on its owner. A revocation identifies an approval of the same revision. Only a revocation can withdraw an approval. Approval requires an identified supporting record.

## Governance

Profile namespace `https://karabakom.org/karabakom/shapes/governance/0.1.0-SNAPSHOT/`. [Shape source](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-governance-shapes.ttl). Asserted ontology closure: core, governance. Declarations, actors, evidence representations, policy editions, intervals, withdrawals and their exact subjects. Use participant descriptions or the accepted standalone summaries. Structural links do not establish authority for a different review.

Fixture directory `libraries/karabakom-engine/src/test/resources/governance/` contains `banking.ttl`, `participant-summaries.ttl`, `attribution.ttl`, `run.ttl` and `invalid.ttl`. The corresponding module integration suite exercises its focus populations and negative cases.

| Node shape | Direct targets | Property paths |
|---|---|---|
| GovernancePolicy | targetClass kgov:GovernancePolicy | [ sh:inversePath kcore:isVersionOf ] |
| PolicyEdition | targetObjectsOf kgov:policyRevision | kcore:isVersionOf |
| Subject | targetClass kgov:GovernanceDeclaration; targetSubjectsOf kgov:aboutResource, kgov:aboutRevision, kgov:policyRevision | kgov:aboutResource, kgov:aboutRevision, kgov:aboutRevision, kgov:aboutResource, kgov:policyRevision |
| ActorAndScope | targetSubjectsOf kgov:actor, kgov:scope | Node constraints only |
| Issuer | targetSubjectsOf kgov:issuer | kgov:issuer |
| DeclarationTime | targetSubjectsOf kgov:declaredAt, kgov:validFrom, kgov:validUntil | kgov:declaredAt, kgov:validFrom, kgov:validUntil |
| Support | targetSubjectsOf kgov:evidence | kgov:evidence |
| ResponsibilityAssignment | targetClass kgov:ResponsibilityAssignment; targetSubjectsOf kgov:responsibilityRole | kgov:responsibilityRole, kgov:actor, kgov:scope |
| AuthorityAssertion | targetClass kgov:AuthorityAssertion; targetSubjectsOf kgov:authorityRole | kgov:authorityRole, kgov:actor, kgov:scope, kgov:issuer, kgov:policyRevision |
| AuthorityWithdrawal | targetClass kgov:AuthorityWithdrawal; targetSubjectsOf kgov:withdrawsAuthority | kgov:withdrawsAuthority, kgov:issuer, kgov:declaredAt |
| AccessRequirement | targetClass kgov:AccessRequirement; targetSubjectsOf kgov:securityScheme, kgov:requiredPermission | kgov:securityScheme, kgov:requiredPermission, kgov:policyRevision |
| Purpose | targetSubjectsOf kgov:purpose | kgov:purpose |
| UsageConstraint | targetClass kgov:UsageConstraint; targetSubjectsOf kgov:consumerCategory, kgov:organization | kgov:purpose, kgov:consumerCategory, kgov:organization, kgov:policyRevision |
| ClassificationAssignment | targetClass kgov:ClassificationAssignment; targetSubjectsOf kgov:classification, kgov:classificationScheme | kgov:classification, kgov:classificationScheme, kgov:issuer, kgov:policyRevision |
| EvidenceReference | targetClass kgov:EvidenceReference; targetSubjectsOf kgov:representation, kgov:sourceRevision, kgov:observedAt, kgov:sha256, kgov:mediaType | kgov:representation, kgov:issuer, kgov:observedAt, kgov:sourceRevision, kgov:sha256, kgov:mediaType |
| FreshnessRequirement | targetClass kgov:FreshnessRequirement; targetSubjectsOf kgov:maximumAgeSeconds, kgov:assessedAt | kgov:maximumAgeSeconds, kgov:assessedAt, kgov:evidence |
| ValidationObservation | targetClass kgov:ValidationObservation; targetSubjectsOf kgov:dataCapture, kgov:shapeCapture, kgov:shapeSource, kgov:shapeDigest, kgov:provider, kgov:providerVersion, kgov:validatedAt, kgov:executionStatus, kgov:conformanceOutcome, kgov:returnedFindings, kgov:totalFindings, kgov:reportEvidence | kgov:dataCapture, kgov:shapeCapture, kgov:shapeSource, kgov:shapeDigest, kgov:provider, kgov:providerVersion, kgov:validatedAt, kgov:executionStatus, kgov:conformanceOutcome, kgov:returnedFindings, kgov:totalFindings, kgov:reportEvidence, kgov:executionStatus, kgov:conformanceOutcome, kgov:executionStatus, kgov:conformanceOutcome, kgov:totalFindings, kgov:conformanceOutcome, kgov:totalFindings, kgov:reportEvidence, kgov:conformanceOutcome, kgov:totalFindings, kgov:conformanceOutcome, kgov:totalFindings, kgov:executionStatus, kgov:returnedFindings |

Constraint predicates: class, datatype, hasValue, in, lessThan, maxCount, minCount, minInclusive, minLength, nodeKind, not, or, pattern. SPARQL constraints: 0. 

## Overlap and remaining gaps

Class targets validate well-typed instances. Subject and object targets also reach records using structural predicates without the expected type. Inverse paths from histories reach a typed edition with missing descriptive predicates. Core and each specialization can therefore report the same malformed revision from different focus nodes. Interface and Capability both inspect contract pins from their respective binding and offering perspectives. The absolute-IRI value shape is shared by reference. The similar cardinality checks on contract slots and schema members constrain different predicates and populations. None of these overlaps justifies changing the accepted graphs or deduplicating detached findings by message text.

Standalone Mapping cannot resolve an owner without the other modules' participant descriptions. The joint overlay checks the modeled membership predicates. The generic profiles allow partial correspondences, unsupported slots and context-free mappings. Publication and the banking edition add their own local requirements. Citation literals still require independent resolution into a declaring ontology or an asserted local snapshot. Authority scope and policy applicability remain inspection questions even when every linked record conforms.

| Module | Named node shapes | Property shapes | SPARQL constraints |
|---|---:|---:|---:|
| Core | 5 | 13 | 2 |
| Asset | 3 | 5 | 1 |
| Capability | 7 | 28 | 1 |
| Data | 7 | 21 | 1 |
| Interface | 13 | 46 | 4 |
| Mapping | 5 | 34 | 6 |
| Governance | 16 | 70 | 0 |
