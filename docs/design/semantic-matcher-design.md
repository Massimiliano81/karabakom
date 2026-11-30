# Semantic Matcher design

The operation matches two named schema resources from one published build. A directional request asks whether the offered resource satisfies the required class or property under the selected semantics. BOTH assesses reverse subsumption independently. Classification of individuals stays with the ground type API.

```mermaid
classDiagram
    SemanticMatcher --> KnowledgeGraph
    SemanticMatcher --> SemanticMatchRequest
    SemanticMatcher --> SemanticMatchResult
    SemanticMatcher --> ConceptExplorer
    ConceptExplorer --> SparqlQueryEngine
    SemanticMatcher --> ReasoningAwareExplorer
    ReasoningAwareExplorer --> ReasoningSession
    SemanticMatchResult --> EntailmentResult
    SemanticMatchResult --> Witness
    SemanticMatchRequest --> Options
    Options --> ExplorerOptions
```

## Admission and execution

```mermaid
sequenceDiagram
    participant C as Trusted caller
    participant M as SemanticMatcher
    participant G as KnowledgeGraph
    participant E as ConceptExplorer
    participant R as ReasoningAwareExplorer
    participant S as Prepared ReasoningSession
    C->>M: match(request, session)
    opt Reasoning enabled
        M->>R: Bind session and requested scope
        R->>G: Compare selected descriptors and snapshot UUID
    end
    opt Asserted only
        M->>G: Resolve eligible selection
    end
    M->>E: Inspect endpoint roles in scope
    opt Distinct qualified endpoints
        M->>E: Check oriented equivalence and requested direct edges
        loop Each requested direction
            opt Missing support and positive path depth
                M->>E: Traverse sorted frontier until target or bound
            end
            opt Strategy requires ground observation
                M->>R: check(ground subsumption)
                R->>S: entails(claim)
            end
        end
        opt Equivalence check required
            M->>R: check(ground equivalence)
        end
    end
    M-->>C: Detached assessments, witnesses, checks and limitations
```

Each call creates private work state. The session monitor covers admission and the entire combined comparison. The elapsed budget starts before waiting for that monitor. Asserted reads finish their transactions before ground reasoning. Effective descriptor membership allows an equivalent explicit graph list with a different order. The result retains both the requested scope and the session context. Ineligible roles and DATASET fail admission. Import statements and references never enlarge the selection.

A single SELECT checks the expected schema role and occurrence for each distinct endpoint. Class positions include subclass and equivalence subjects and objects, type objects and domain/range objects, as in the reasoning class inventory. Properties require the requested object or datatype declaration. One further SELECT checks the exact pair in both equivalence orientations and the requested hierarchy orientations. One predecessor per newly visited named resource gives a reproducible shortest witness. The generic explorer traversal accepts the hierarchy predicate and target, retaining its original subclass enumeration behavior for existing callers.

Asserted-only support uses the existing SemanticEvidence.Kind vocabulary. The matcher has a detached Witness because the existing SemanticEvidence value always includes logical entailment among its kinds. A sequence of asserted triples can establish reachability without any provider observation. Each ground call additionally retains its original EntailmentResult, including exact origin, context, duration and status. An equivalence assertion pointing from required to offered retains that orientation even when used for forward compatibility.

The query and materialized row quotas apply to one Explorer operation. Each query receives the remaining timeout and row allowance. ARQ intermediate scans and provider-internal inference are outside those counters. A failed SELECT does not expose partially consumed rows. The match never retries a failed query with a fresh allowance. Each ground call consumes a slot and has the session's own observational deadline. Late returns can exceed the aggregate deadline. Counters, completion and limitations accompany positive results as well as unknowns.

## Integration boundary

A discovery caller can retain the request, exact selection, observations and independent directional results as candidate-selection evidence. A subsequent SHACL step would need its own shapes, data selection, validation semantics and report. A positive schema match supplies neither a validation report nor evidence that an API accepts a particular payload. Authorization must precede graph selection. No session pool, background job, ontology alignment or application discovery workflow is part of this component.
