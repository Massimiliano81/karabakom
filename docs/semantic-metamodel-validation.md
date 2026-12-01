# Consolidated SHACL validation model

Select a composition for the question being asked. To check a draft mapping's structure, use `mapping`. To verify that its owned schema element belongs to its pinned revision, use `complete-native` and supply the actual owner descriptions. To inspect submission metadata, use a publication composition on a scoped packet. Each run produces a detached observation about its own inputs.

The [banking-alignment manifest](../ontology/karabakom-ontology-banking-alignments/src/main/resources/shapes/banking-profiles.json) supplies the edition-specific recipe. The native [validation manifest](../ontology/karabakom-ontology/src/main/resources/shapes/validation-profiles.json) lists the exact versioned ontology IRIs, shape paths, shape-file SHA-256 values, required assertion context, targets and prerequisites. The test consumer checks each selected file against its manifest SHA-256 before creating the ShapeSet. A stale digest fails selection before SHACL execution. A composition expands to the listed shape paths in manifest order. Prerequisites describe the checks included in that expansion. They do not refer to previously cached successful decisions.

| Selection | What to provide and inspect |
|---|---|
| core | Stable descriptions, revisions, predecessor histories and typed reference nodes. |
| asset | Core and Asset schema, asset revisions, provider-role declarations and their owners. |
| capability | Core, Asset and Capability schema, offered outcomes, providers, contract revisions and owned slots. |
| data | Core, Asset and Data schema, dataset and schema revisions, their elements, qualifier associations and naming authorities. |
| interface | Core, Asset, Capability and Interface schema, versioned technical descriptions, offering and contract participants. |
| mapping | Core and Mapping schema, endpoints, histories, optional context and available reviews. Standalone owner pins may be unresolved. |
| governance | Core and Governance schema, declarations with their subjects, policy editions, evidence and withdrawals. Standalone typed participant summaries are possible. |
| complete-native | All seven native schemas and profiles with the asserted joint participant descriptions. Adds checks against the pinned native owners. |
| banking-alignment | Core, Mapping and Governance with the 64-triple banking edition and its edition-specific profile. Independently verify the manifest and three source pins. |
| publication | Complete native checks plus proposed completeness requirements for contracts of offered capabilities, bindings and mappings in the packet. |
| reviewed-publication | Publication requirements plus a documented review of each submitted mapping revision with policy edition and evidence representation. |
| grouped-publication | Publication requirements plus grouping metadata for bindings explicitly submitted as repeated observations. Supply the local schema and resolve its member citations separately. |

The [module audit](analysis/semantic-metamodel-validation-profile-audit.md) lists node shapes, targets, property paths, constraints, fixtures and the asserted participants each module needs. The joint composition preserves all seven input profiles.

## Supplying a snapshot

The input needs both the descriptions being inspected and their asserted schema closure. For example, an Application can satisfy an Asset class constraint because the relevant subclass triples are supplied. Standalone Mapping need not load external ontologies. A joint check requires the actual pinned participants including previous revisions. Inferring additional statements before validating would change the input under inspection.

For a caller-owned model, read the selected manifest entry, verify its shape resources against the raw bytes in the JAR, load its versioned schema documents through the catalog, and add the asserted descriptions. The existing invocation is:

```java
ShapeSet capture = ShapeSet.load(3000, selectedShapePaths);
ValidationResult observation = engine.validate(assertedModel, capture, ValidationOptions.defaults());
```

Here `selectedShapePaths` is the entry's explicit String array. No import triggers this invocation. The fixture consumer in ValidationCompositionIntegrationTest demonstrates assembly. For an engine-owned snapshot, use the facade overload with a QueryScope and explicitly selected named graphs. The engine copies that scoped union within a read transaction. DATASET does not identify a validation graph. A release alignment, external evidence, BIAN diagnostics and derived reasoning observations have distinct meanings and selection requirements. Adding a Turtle file to the JAR does not register it as an ontology document or named graph.

## Cross-module checks

Asset checks that each provider role has one owning asset revision; Core identifies its stable resource. Capability checks the exact role, outcome and contract. Interface checks the binding's offering and contract pins, operation owner, endpoint, specification, interaction mode, slot direction, selector and container. A provider classification supplies no offering. Combining these profiles covers the joins without copying their constraints.

Mapping can pair an owned element with an owner IRI using only local structure. In the complete selection, the extra profile checks the resource revision and native membership predicates for modeled Data, Capability and Interface participants. Its scope is the supported native ownership relationships. A declared link to an earlier revision is valid if it names the actual owner. Shared names, similar element roles and successor edges do not redirect references.

MappingReview identifies one exact revision. Governance records can identify its policy, evidence representation, reviewer, authority scope and any withdrawal separately. The existing executable `governance/review-context.rq` joins revision, actor and policy and returns the scope and withdrawal for inspection. A well-formed assertion about another revision can conform while producing no matching row. Even a matching row requires independent interpretation of scope, time, withdrawal and authority.

## Proposed publication metadata policy

The structural shapes already require the provider declaration, outcome, commitment and the technical operation, endpoint, specification revision, protocol and interaction mode. Publication additionally asks for an operation kind on a committed contract, one or more declared representations for each positive-minimum slot on its binding, and context for each submitted mapping revision. Consumers can inspect the indicated kinds and modes, including declared unknowns. These rules do not certify operational suitability.

A binding may declare a slot unsupported or leave its correspondence unknown. Both states can occur in a valid draft. Neither supplies a representation of a mandatory slot. The readiness result identifies each missing slot on its binding. Multiple technical fields may describe a single contract slot. Grouped publication requires a container, fields assigned to it, and semantic citations on group and fields. Sibling fields for the same grouped slot and technical location require a container. A bank-specific technical check resolves the actual container schema, member ownership, amount role and the loan-key, currency and date qualifiers. Generic SHACL cannot establish what an arbitrary external selector means.

The reviewed-publication composition operates on a submitted mapping packet and requires at least one review of each included MappingRevision, with a policy edition and an evidence representation. Native Mapping supplies review identity, outcome, reviewer, time and justification. A declared rejection or withdrawal remains inspectable. The rule does not select a winning review. Include only the revisions intended for submission and the participants necessary to inspect them, or interpret findings on other included revisions separately.

The banking selection names its two exact revisions, endpoint directions, RELATED relations and edition-specific contexts. It requires the standalone scheme citation. The closing context preserves subject, amount role, date field, grain and temporal basis. A context-free EXACT passes standalone Mapping but fails this edition. Adding context to EXACT still cannot reproduce the accepted association. Independent semantic review is necessary for any different claim.

## Verifying references offline

1. Identify whether the description cites a bundled external declaration or an identified participant in the supplied local snapshot. Entity kind alone cannot decide this: both categories can include individuals.
2. For a pinned external term, read the release manifest. Check the citation's term, intended kind, declaring ontology and version IRIs, release and digest against the entry. Resolve both aliases using the bundled catalog. Require the exact declared classpath path. Check the owning source family's release in `catalog/sources.json` and hash the actual file bytes.
3. Parse that single document locally. Check its ontology declaration, exact version assertion and the RDF type of the term in that document. A declaration found only in some imported document is insufficient. The test utility PackagedReferenceChecks implements the checks without a production service. An absent pin or unresolved target leaves technical verification incomplete.
4. For a local historical citation, read the named participant's description from the chosen snapshot. For a schema member, require the pinned schema's hasElement link. Check the role, occurrence and qualifier relationships needed by the use case. Preserve the reference when a successor appears. The executable grouped example includes all four field citations. A wrong-edition or unknown target fails this inspection even when its IRI literal conforms structurally. A local citation needs no invented external release or digest.

## Reading a detached result

| Dimension | Evidence and interpretation |
|---|---|
| Structural conformance | Execution status and conformance outcome for the named capture; findings include focus, severity, constraint component and any reported path, value, source shape, messages and detail. |
| Cross-module consistency | A separate joint result over participant descriptions. An absent required owner in a deliberately complete graph can produce a finding. |
| Reference resolution | Local catalog, document, release and byte checks, or an exact participant/owner join. Record its own result. |
| Semantic review | Exact reviewed claim revision, declared outcome, reviewer and evidence. A review can be absent, conflicting or withdrawn. |
| Authority and evidence | Inspect the issuer, evidence representation, declared information purpose, organizational scope, policy edition, validity interval and targeted withdrawal. A digest identifies bytes. |
| Preliminary publication readiness | Findings for the submitted packet and selected proposed metadata policy. Organization-specific publication decisions remain separate. |
| Discovery eligibility | Requires a particular request, direction, compatible semantics, freshness, constraints and authority. The validation model produces no eligibility decision. |

For a graph-backed run the result retains the dataset snapshot ID, scope and selected graph descriptors. Independent models have no engine-owned data snapshot ID. A caller that needs replay must retain its chosen graph capture. ShapeSet assigns a capture UUID and hashes sorted N-Triples with that capture's blank-node labels. The manifest separately pins the original serialized bytes. Its file digest is reproducible across captures; a capture digest need not be. The provider string includes the installed Jena version.

The defaults allow 200,000 data triples, 10,000 shape triples and 1,000 retained findings, with one minute for preparation and two for validation; RDF report export is disabled by default. These synchronous budgets are checked during capture and after provider work. COMPLETE can accompany NON_CONFORMANT. RESULT_LIMIT retains the provider decision when finding retention or optional RDF export was limited. Compare total and retained findings; an omitted export can also explain this status. INPUT_LIMIT, UNSUPPORTED, INVALID_SHAPES, TIMEOUT and EXECUTION_FAILURE yield UNDETERMINED. Report a vacuous run over no relevant focus population as such. Zero returned findings alone cannot certify conformance. The result does not enumerate every inspected focus node. See the [Governance evidence example](semantic-metamodel-governance.md#following-evidence-from-a-declaration) for capture, profile and coverage records.

The registry links aggregate validation evidence and the installed shape profile to its publication plan. Studio can show a finding against its focus and path. Mapping services can display declaration checks beside review evidence. Discovery can consume a result in its original request-independent scope. No publication workflow, authorization rule or discovery service is introduced by this selection model.
