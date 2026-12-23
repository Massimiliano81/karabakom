# Semantic Matcher

Use `SemanticMatcher` to compare two absolute RDF IRIs as named classes, object properties or datatype properties. Supply the class or property offered by the candidate first and the requirement second. For initial operational discovery, use REASONING_ON_DEMAND with a prepared session and depth zero. Increase the depth when the caller needs an actual asserted hierarchy witness. The caller selects an authorized scope before invoking the matcher.

```java
var scope = QueryScope.ontologyUnion();
var options = new SemanticMatchRequest.Options(
        SemanticMatchRequest.Strategy.REASONING_ON_DEMAND,
        ExplorerOptions.defaults().withScope(scope), 0, 3);
var request = new SemanticMatchRequest(
        NodeFactory.createURI("https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Person"),
        NodeFactory.createURI("https://www.omg.org/spec/Commons/PartiesAndSituations/Agent"),
        SemanticMatchRequest.Kind.CLASS, SemanticMatchRequest.Objective.DIRECTIONAL, options);
var matcher = new SemanticMatcher(graph);
try (var session = new ReasoningEngine().open(graph, scope, ReasoningOptions.defaults())) {
    var result = matcher.match(request, session);
    // Use the same prepared session for further requests against this selection.
}
```

## Public API

Matcher types live in `org.karabakom.engine.explorer`. The public constructors and operations below use the nested type names from their enclosing records.

```java
SemanticMatcher(KnowledgeGraph graph)
SemanticMatchResult match(SemanticMatchRequest request)
SemanticMatchResult match(SemanticMatchRequest request, ReasoningSession session)

SemanticMatchRequest(Node offered, Node required, Kind kind, Objective objective, Options options)
SemanticMatchRequest.Options(Strategy strategy, ExplorerOptions explorer, int pathDepth, int maxReasoningCalls)

SemanticMatchResult(SemanticMatchRequest request, UUID snapshotId, List<GraphDescriptor> graphs,
    Optional<ReasoningContext> context, Set<Relation> relationships, Assessment forward, Assessment reverse,
    Availability offeredAvailability, Availability requiredAvailability, List<Witness> evidence,
    List<EntailmentResult> checks, Completion completion, List<String> limitations, int assertedQueries,
    int assertedRows, Duration duration)
SemanticMatchResult.Witness(Triple claim, SemanticEvidence.Kind kind, List<Triple> path)
EntailmentResult.Consistency consistency()
```

Records provide accessors named after their components. The selected scope and strategy are available through the retained request. The optional reasoning context carries provider, version, profile, session options and exact descriptors. The number of ground calls is `checks().size()`. The matcher owns neither resource. Detached results contain immutable terms and metadata and may outlive both resources.

## Reading a comparison

| Observation | Meaning |
|---|---|
| EXACT_IDENTITY | Same RDF term, including an IRI absent from the selected graphs. Inspect availability for each endpoint. |
| OFFERED_SUBSUMED_BY_REQUIRED | The offered class or property satisfies the directional schema requirement. |
| REQUIRED_SUBSUMED_BY_OFFERED | The reverse direction has positive support. By itself this leaves forward compatibility open. |
| EQUIVALENT | Identity, a positively supported equivalence claim, or independently established subsumption in both directions. |
| UNKNOWN | No positive relationship was established. Inspect completion and availability for the reason. |

`DIRECTIONAL` leaves the reverse assessment NOT_EVALUATED. `BOTH` retains two assessments, even when a single equivalence assertion suffices for both. A completed miss is NOT_ESTABLISHED. An interrupted direction may be INCOMPLETE. Failure of reverse subsumption to be established never proves strict subsumption. The matcher makes no disjointness or inconsistency finding. Consistency is always NOT_CHECKED.

Each endpoint is EXPECTED_KIND, ABSENT, OTHER_KIND, or UNCHECKED. A term in an asserted class position can qualify as an implicit class. Object and datatype property comparison require explicit scoped declarations of the corresponding kind. RDF punning can give a resource more than one valid role. A referenced term without the expected role produces an unsupported comparison. A missing term supplies no evidence for a schema relationship. Exact term identity remains observable independently.

| Strategy | Work |
|---|---|
| ASSERTED_ONLY | Checks exact identity, explicit equivalence in either orientation, requested hierarchy edges and optional bounded reachability. Requires no session. |
| REASONING_ON_DEMAND | Uses asserted support first and checks unresolved claims through the supplied session. A positive forward-only answer completes a directional request. |
| REASONING_ALWAYS | Also obtains ground observations for supported requested subsumptions and equivalence when an asserted witness already exists. Identity bypasses provider work. |

A witness keeps the exact claim and evidence kind. ASSERTED_EDGE retains the actual oriented triple. ASSERTED_PATH includes the ordered triples of a real multi-edge path. LOGICAL_ENTAILMENT retains no invented path. In always mode a checked edge can have asserted and logical support. Inspect the underlying ground result for ASSERTED or INFERRED origin. Raw results also retain NOT_ESTABLISHED, TIMEOUT, UNSUPPORTED and EXECUTION_FAILURE.

## Limits, scope and failures

Path depth ranges from zero (direct statements only) to 50. The explorer policy bounds total SELECT executions, materialized rows and elapsed time. All phases share the same operation. Ground checks have a separate aggregate call allowance and retain the caller's per-call session limits. Returned rows measure successful SELECT consumption. A failed SELECT can examine additional rows before its limit is detected. Work internal to ARQ or Jena can run past a deadline. These limits are suitable for trusted synchronous callers.

COMPLETE describes a completed request under the chosen policy, including a completed UNKNOWN. PARTIAL reports an exceeded search or work limit. TIMEOUT, UNSUPPORTED and EXECUTION_FAILURE retain their cause in limitations or raw checks. Positive evidence already obtained survives these outcomes. Malformed terms, missing required sessions, invalid scope, foreign builds, different graph membership and already closed resources fail admission. No cache retains incomplete observations.

Operational scopes include ONTOLOGY_UNION, SEMANTIC_UNION and eligible named or selected graphs. EVIDENCE and DIAGNOSTICS are excluded. A term reference or ontology import leaves graph membership unchanged. These checks enforce knowledge isolation. Banking authorization belongs to the application.

## Packaged comparisons

Names below use the exact module IRIs in the integration fixture. FIBO uses `https://spec.edmcouncil.org/fibo/ontology/`, OMG Commons uses `https://www.omg.org/spec/Commons/`, and BIAN uses `https://example.org/independent-banking/vocab/`.

| Offered → required | Verified observation in ONTOLOGY_UNION |
|---|---|
| FIBO FND/AgentsAndPeople/People/Person → itself | Exact identity and scoped class availability |
| Person → Commons PartiesAndSituations/Party | Asserted subclass |
| Person → Commons PartiesAndSituations/Agent | Two-edge asserted path via Party, or one inferred ground observation with path search disabled |
| FIBO LOAN/LoansGeneral/Loans/Loan → FBC/DebtAndEquities/Debt/CreditAgreement | Forward established, reverse unestablished |
| FIBO FBC/FinancialInstruments/FinancialInstruments/FinancialInstrument → FND/Agreements/Agreements/Agreement | Forward established, reverse unestablished |
| Commons BusinessAuthorizations/Authorization → FIBO BE/OwnershipAndControl/Executives/Authorization | Equivalence and both directions |
| FIBO FND/Relations/Relations/evaluates → Commons ContextualDesignators/appliesTo | Forward object-property subsumption |
| FIBO FND/Relations/Relations/hasDesignation → Commons RolesAndCompositions/hasRole | Explicit property equivalence |
| BIAN HTTPOperation → APIOperation and TechnicalElement | Forward subclass support for each, including an inferred TechnicalElement ground check |
| BIAN ServiceDomain → ArchitecturalElement | Forward subclass support |
| BIAN describesDomain → describesElement | Forward object-property subsumption |
| FIBO Person → BIAN ServiceDomain | Neither direction established |

The guarded packaged test exercises matching before comparing all nine asserted graph triple sets with their original contents. Individual classification stays in the existing reasoning API. Its scoped checks continue to cover the 17 Service Domains and the 18 unresolved technical-to-architectural mappings.

## Registration integrity

[ADR 0036](adr/0036-assisted-registration.md#d341k2a-deterministic-contradiction-detection)
applies before accepting either kind of proposal. Compare the normalized
whole name and description against eligible preferred labels in the same
authorized index. Distinct unique readings without established equivalence
leave the target ambiguous and ineligible for assistance. Incomplete postings,
shared aliases, missing descriptions and incidental mentions cannot establish
this conflict. Preserve other independent rejection and ambiguity reasons.
An explicitly negated selection fails assisted validation even outside the
displayed alternatives. This adds no minimum lexical score for assistance.
