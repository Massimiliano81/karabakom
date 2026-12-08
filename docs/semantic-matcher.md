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

## Step 9 files

| Area | Created | Extended |
|---|---|---|
| Engine explorer package | SemanticMatcher.java, SemanticMatchRequest.java, SemanticMatchResult.java | ConceptExplorer.java, ReasoningAwareExplorer.java |
| Engine tests | SemanticMatcherTest.java | ReasoningIntegrationTest.java, ReasoningSessionTest.java |
| Documentation | semantic-matcher.md, design/semantic-matcher-design.md, adr/0006-scoped-semantic-matching.md | |

The design includes the class and sequence diagrams, isolation rules and proposed handoff to SHACL. Matcher design (design consolidated into the active component specification) · [ADR 0006](adr/0006-scoped-semantic-matching.md)

## Measurements and verification

The JDK 27 clean reactor measured 17 probes on the same built ONTOLOGY_UNION graph and prepared OWL Micro session on Windows, with 24 visible CPUs. First is the first observation for that probe. Warm is the median of five further observations. Only identity was the first matcher invocation in the session. Other probes could benefit from earlier provider work and JVM warm-up. Session opening took 2782 ms, including 284 ms for the snapshot and 2498 ms for preparation. Whole-JVM heap samples after the probe batches ranged from 542 to 634 MB. They include other tests, the published graph, its retained comparison sets and provider allocations. They do not measure retained matcher memory.

| Probe | First ms | Warm ms | Asserted queries | Returned rows | Ground calls | Completion |
|---|---:|---:|---:|---:|---:|---|
| identity | 2.704 | 1.260 | 1 | 1 | 0 | COMPLETE |
| direct | 2.588 | 2.067 | 2 | 3 | 0 | COMPLETE |
| directDemand | 2.434 | 2.106 | 2 | 3 | 0 | COMPLETE |
| directAlways | 35.550 | 1.864 | 2 | 3 | 2 | COMPLETE |
| path | 4.286 | 3.423 | 4 | 5 | 0 | COMPLETE |
| pathDemand | 2.908 | 2.918 | 4 | 5 | 0 | COMPLETE |
| ground | 1.836 | 1.656 | 2 | 3 | 1 | COMPLETE |
| loan | 2.396 | 2.639 | 2 | 3 | 3 | COMPLETE |
| instrument | 3.223 | 2.622 | 2 | 3 | 3 | COMPLETE |
| authorization | 2.908 | 2.326 | 2 | 3 | 0 | COMPLETE |
| evaluates | 2.885 | 2.270 | 2 | 3 | 2 | COMPLETE |
| designation | 2.047 | 1.665 | 2 | 3 | 0 | COMPLETE |
| http | 1.873 | 1.762 | 2 | 3 | 2 | COMPLETE |
| technical | 1.816 | 1.735 | 2 | 3 | 3 | COMPLETE |
| domain | 1.852 | 1.708 | 2 | 3 | 2 | COMPLETE |
| describes | 1.752 | 1.604 | 2 | 3 | 2 | COMPLETE |
| cross | 1.932 | 2.371 | 2 | 3 | 3 | COMPLETE |

Direct, directDemand and directAlways compare Person to Party. Path and pathDemand compare Person to Agent with depth eight. Ground compares the same pair with depth zero. Collecting the actual path used two additional queries. On-demand avoided both provider calls made by always mode on the direct comparison. A full unknown comparison made three ground calls for forward, reverse and equivalence. The matcher keeps no cross-request cache. This run measures single-process observations and supplies no production capacity or latency guarantee.

The repository-root JDK 27 command `mvn -pl libraries/karabakom-engine -am clean test` completed successfully in 1 min 24 s. Surefire XML totals were 388 tests, including 368 existing and 20 additional cases, with zero failures, errors or skips. The guarded checks recorded zero observed network attempts and zero unresolved imports. The BIAN distribution verifier passed for the 27 approved resources. All nine asserted graph triple sets compared equal before and after the guarded workload. The graph retained 195 ontology documents, six ontology families, three supplementary resources, nine named graphs, 390 catalog mappings and 164101 stored quads. Distinct union counts were 155134 for ontology, 155680 for semantic and 163998 for all graphs.

Synthetic failure coverage includes a provider exception, a session deadline and aggregate work exhaustion after a positive forward observation. The unsupported-reverse case uses a detached synthetic provider outcome in the same result reducer. Production OWL Micro qualifies both orientations of the named predicates admitted by the matcher.
