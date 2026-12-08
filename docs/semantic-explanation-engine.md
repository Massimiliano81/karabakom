# Semantic Explanation Engine

`org.karabakom.engine.explanation` explains observations a caller already has. A structured SemanticExplanation is the authoritative output. Rendering reads that value alone. The package accepts immutable Jena nodes and triples and detached engine records. It has no query executor, knowledge graph, session, reasoner or validator.

## Public API

```java
new SemanticExplanationEngine()
new SemanticExplanationEngine(SemanticExplanationEngine.Options options)
new SemanticExplanationEngine.Options(int maxEvidence, int maxDefinitionTriples, int maxCharacters)
new SemanticExplanationEngine.Options(int maxEvidence, int maxDefinitionTriples, int maxCharacters,
                                     int maxLookupTriples)

SemanticExplanation explain(ConceptRelationship row)
SemanticExplanation explain(EntailmentResult result)
SemanticExplanation explain(EnumerationResult result)
SemanticExplanation explain(SemanticExplorationResult result)
SemanticExplanation explain(SemanticMatchResult result)
SemanticExplanation explain(ValidationResult result)
SemanticExplanation explain(ValidationResult result, ShapeSet capture)
SemanticExplanation explainCombined(SemanticMatchResult comparison, ValidationResult report,
                                   Node candidate, Node subject, Optional<Triple> callerType)
ExplanationRenderer.Rendered render(SemanticExplanation explanation)
```

For example, a caller can release the original graph and session before either call.

```java
var engine = new SemanticExplanationEngine();
var explanation = engine.explain(detachedMatch);
var summary = (SemanticExplanation.Match) explanation.observations().getFirst().summary();
var offeredToRequired = summary.forward();
var display = engine.render(explanation);
```

## Reading an observation

An explanation holds one observation, or two in match-then-validation order. Each contains a typed summary, ordered evidence, available evidence count and limitations. The summary carries the original conclusions even when the evidence allowance is zero.

| Summary | Information retained |
|---|---|
| Ground | Original oriented claim, status, origin, detail, reasoning context and consistency |
| Inventory | Resource, operation, direction encoded by the operation, enumeration options and status, result count, context, consistency, and independent enrichment phases when present |
| Match | Offered and required terms, kind, objective, strategy, resource availability, both directional assessments, ordered relationships, original checks and completion, snapshot and selected descriptors |
| Validation | Execution status and conformance, original total and returned counts, selection, capture UUID and digest, paths, provider, data and shape sizes, and availability of the original standard report |
| Relationship | Original asserted explorer row, including relative direction and optional exact triple membership |

A reasoning context identifies its build, selected inputs, regime and provider version. Scope membership alone cannot locate a premise in an individual graph or ontology document. A ConceptRelationship can explicitly identify the graph containing its triple. A ConceptExplorer hierarchy page carries endpoint depth without the traversed edges. It has no path-explanation overload. An enriched inventory can carry the original concept descriptor with its occurrence metadata.

A Claim retains the oriented RDF triple, support kinds, available origin and actual witness edges. A class-subclass inventory reverses the requested and returned terms for SUB_CLASSES. A positive reasoning observation can have logical and asserted support simultaneously. A path consists of one observed shortest witness in endpoint order. Its depth is the number of edges. Other paths may exist. An asserted path from the matcher can have no direct-claim origin assessment. A positive inferred observation without recorded edges remains usable, with its complete derivation unavailable. Reasoning preserves NOT_CHECKED consistency.

Identity records equality of RDF terms even if neither occurs in scope. Match checks preserve TIMEOUT, EXECUTION_FAILURE, UNSUPPORTED and NOT_ESTABLISHED independently of other positive witnesses. Mutual subsumption is identified when the source retained subsumption witnesses in both orientations. A skipped reverse direction stays NOT_EVALUATED. An unevidenced reverse direction leaves strictness open. UNKNOWN supplies no negative mapping or API compatibility verdict.

## SHACL findings and combined observations

Finding retains the original SHACL entry with RDF messages, focus, optional value and structured path, severity, constraint, source shape and optional detail reference. Validation uses the provider's original outcome. A limited returned inventory can accompany NON_CONFORMANT. An incomplete execution remains UNDETERMINED. Warning and Info remain provider observations for a consumer to interpret.

Passing the original ShapeSet requires both the UUID and digest to match. Matching captures can supply outgoing definition triples for an anonymous source shape. For a provider detail reference the engine can display outgoing statements present in the exported RDF report. Lookup stops after one hop. A parent-only report supplies only its parent finding. Blank-node identity is local to the recorded inputs.

A combined explanation requires an explicit offered candidate and a named scenario subject. When they differ, the caller must supply a detached triple with that subject, rdf:type and the offered class in that order. The engine checks the term identities and the match kind. This is caller-supplied scenario evidence. It cannot authenticate which triples the caller submitted for validation. A returned finding with exactly that focus provides an independent, report-backed link. The association exposes this distinction through observedFocus. A false value means no such entry was available among the returned findings. Graph-level conformance, a truncated inventory and an undetermined result supply no per-individual success claim.

The match and validation headers always retain their own contexts, even with different scopes, distinct snapshot UUIDs or an independent caller-owned model. A caller declaration relating an instance to a candidate never transfers a premise across snapshots. Joining an unrelated candidate, an unidentified distinct subject or a reversed type statement fails. The operation produces no score, admission decision or combined success flag.

## Limits and rendering

The defaults retain up to 128 evidence items per observation, 16 outgoing statements per definition or detail reference, and 8,192 UTF-16 units of plain English text. An optional RDF lookup examines a capture or exported report with at most 50,000 triples. Larger inputs skip that enrichment. Each observation has one primary summary statement. The largest combined response therefore contains two summaries with independently bounded supplementary evidence. Already immutable paths remain intact. Original operational failures and phase statuses survive evidence truncation.

The source status, Observation.truncated() and Rendered.truncated() answer three different questions. For example, an explanation can retain every finding supplied by a RESULT_LIMIT report while the provider counted additional findings. A display can be character-limited even when the structured explanation carries the entire available inventory. Text starts with status and conclusion, marks clipping, quotes RDF terms, escapes control characters and preserves message language and datatype. Treat the output as plain text in the display layer.

Both explanation and rendering are synchronous. Independent calls share only immutable configuration. The caller retains ownership of every input. The engine starts no threads, opens no network connection and maintains no mutable cache. Item budgets and a character cap do not bound the bytes of one literal or the cost of formatting it. Named-graph selection is separate from authorization.

## Packaged and application examples

* FIBO Person has a direct asserted subclass edge to Commons Party. Its recorded path to Commons Agent goes through Party. The FIBO Loan path to CreditAgreement goes through CreditAgreementRepaidPeriodically. The source supplies both subclass edges in order.
* Commons BusinessAuthorizations/Authorization and FIBO BE/OwnershipAndControl/Executives/Authorization have positive equivalence evidence. The matcher also supplies directed property evidence from FIBO evaluates to Commons appliesTo and equivalence between FIBO hasDesignation and Commons hasRole.
* The Italy type inventory retains LOCAL_PREMISES coverage. GeographicRegion can be established while additional types outside the locally selected candidates remain unknown.
* The packaged BIAN vocabulary supports ServiceDomain to ArchitecturalElement and HTTPOperation to TechnicalElement. The semantic union supplies an asserted ServiceDomain type and an inferred ArchitecturalElement type for a Service Domain individual. Ontology-only exploration retains UNKNOWN_RESOURCE for that individual. FIBO Person compared with BIAN ServiceDomain retains UNKNOWN. All 18 unresolved technical-to-architectural operation mappings remain diagnostics.
* Each of the three BIAN profiles reports CONFORMANT over the explicit 9,437-triple release union. Detached fixtures yield minimum-count findings for architecture and pilot and a class finding for release acceptance. The explanation retains the returned focus, source shape and original constraint component. A diagnostic or violation adds no semantic assertion.
* In the loan example, the packaged schema match establishes Loan to CreditAgreement. Independent synthetic data contain a loan instance and an application-defined shape requiring localIdentifier. The combined explanation reports the positive match and a non-conformant graph with the loan as finding focus. Adding the identifier gives a new conformant graph-level observation. The earlier finding remains available after the edit. The demonstration shape belongs to the application.

For the synthetic loan missing its identifier, the first two lines of the combined rendering retain both source conclusions.

```text
Match COMPLETE: offered to required ESTABLISHED, required to offered NOT_ESTABLISHED
SHACL COMPLETE: NON_CONFORMANT, provider findings returned 1 of 1
```

The design and measurements (design consolidated into the active component specification) cover the implementation, verification and remaining risks. [ADR 0008](adr/0008-detached-semantic-explanations.md) records the architectural decision.
