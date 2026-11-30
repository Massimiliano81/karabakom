# Scoped discovery reasoning

**Steps 8.2 through 8.4 implemented.** The ground-claim API and snapshot/session lifecycle are specified in the [implementation record](../reasoning-engine.md). The session implements bounded named-class and type enumeration. Higher-level matcher, explanation and inferred query designs remain proposals. A request to prove that an API implements an architectural operation requires an axiom or assertion linking those resources.

```mermaid
flowchart LR
  L[OntologyLoader and local catalog] --> B[KnowledgeGraphBuilder]
  D[OntologySourceClassifier and descriptors] --> B
  B --> K[Immutable KnowledgeGraph snapshot]
  K --> Q[Scoped asserted ARQ view]
  K --> S[Copy selected graphs in one read transaction]
  S --> I[Session-owned Jena OWL Micro view]
  I --> E[Ground entailment and bounded enumeration]
  E --> M[Directional Semantic Matcher]
  E --> X[SemanticExplanation]
```

## Snapshot and scope

OntologyLoader resolves the import closure before publication. KnowledgeGraphBuilder classifies each document by catalog and path, attaches supplementary resources by descriptor and commits the nine named graphs atomically. Preserve the loader's document-scoped blank nodes, graph IRIs and source identities. The loader's merged model alone loses the partitions needed for isolation.

KnowledgeGraph.select resolves descriptors for both asserted SPARQL and reasoning. For explicit reasoning requests every descriptor must be eligible, otherwise the entire request fails. A named graph can reference a term from another family without granting access to its definitions. Imports are resolved only during bootstrap. ONTOLOGY_UNION serves vocabulary work and SEMANTIC_UNION adds individual assertions. Shapes, witnesses and diagnostics are outside the operational reasoning input. Access control precedes scope selection.

KnowledgeGraph.readReasoningInput is a public, read-only callback boundary between the graph and reasoning packages. It shares the existing lifecycle read lock and READ transaction with other reads. The engine copies the selected union and retains its exact descriptors separately. Jena prepares after detachment. The original build UUID identifies the immutable snapshot in every result, alongside profile, provider version and options. Parent closure blocks new admission. Every open creates a private scope-specific view.

## Session contract

A single closeable session and an immutable capability descriptor suffice initially. Open it with snapshot, scope, profile and budgets. Do not expose reasoner implementation objects. Serialize operations per session, detach returned terms, and reject calls after close. Give concurrent requests independent sessions or bounded leases. A shared result cache needs exact context keys, a memory bound and eviction on close. Concurrent inference-model access has not been qualified by this assessment.

| Operation | Contract |
|---|---|
| classify | Prepare the selected regime. Return preparation coverage and duration. |
| entails | Check a ground claim. Return ENTAILED, NOT_ESTABLISHED, UNSUPPORTED, INCONSISTENT_CONTEXT, TIMEOUT or EXECUTION_FAILURE with context. |
| getSuperClasses, getSubClasses | Bounded named-class enumeration with explicit directness, stable order and truncation indicator. |
| getEquivalentClasses | Check mutual subsumption or supported equivalence. Retain directional evidence. |
| getTypes | Separate asserted types and derived named types, scoped to the selected individual. |
| checkConsistency, getUnsatisfiableClasses | Capability-gated. Expose an unknown/unsupported result for discovery profiles without a qualified decision procedure. |
| getCapabilities, close | Declare supported query forms, explanation level, limits and lifecycle. Release all worker resources idempotently. |

A failed lookup under an incomplete regime yields NOT_ESTABLISHED. A query outside its advertised language yields UNSUPPORTED. A known inconsistent context inhibits ordinary entailment. Exhausted resources produce neither a cached negative answer nor an assertion. Keep ordinary limits in options and include the failed phase and underlying cause in execution failures. Avoid a provider SPI until there is a second production provider.

## Query, explorer and explanation

SparqlQueryEngine should retain its asserted defaults. SparqlExecution already evaluates restricted GRAPH patterns against a selected transaction-local dataset. A future explicit combined mode can expose a session-local inferred union as a default graph while GRAPH clauses keep their scoped asserted meaning. An inferred-only view needs a documented definition such as entailed triples minus selected asserted triples, and bounded extraction. Defer unrestricted inferred SPARQL until shape, paging and timeout behavior have been measured.

ConceptExplorer should label a direct asserted edge, an asserted multi-edge path, and a logical consequence separately. A transitive search result can carry its path. A rule result may have several justifications. SemanticExplanation should attach the exact claim, matched assertions where available, graph membership, snapshot, regime and provider/version. Enable derivation recording only for supported rules and limited requests. Absence of a proof trace limits explanatory detail. Exact document attribution requires independent occurrence evidence within the selected graph.

The matcher can compare exact IRIs, equivalence, strict broader and narrower classes. Record direction from offered type to requested type and test both directions before calling a relationship strict. Return unknown when reverse subsumption cannot be decided under the selected regime. Report supported positive disjointness independently. Combine classification, subproperties, inverse properties and domain/range with scope-aware individual lookup. Keep disjointness, unsatisfiability, consistency, arbitrary restrictions, cardinality and chains outside the mandatory matcher contract. Parameter shape, required fields, direction, protocols and effects require separate API contract checks.

## Inference management

| Strategy | Startup, query and memory costs | Ownership and invalidation |
|---|---|---|
| Virtual session view | Copy and prepare once per scope. Ground queries reuse rule indexes. Enumeration can be expensive. | Close the private model. Scope and snapshot identify all supporting graphs. |
| Eager materialized graph | Full extraction and deduplication before queries. Indexed reads become predictable at the cost of storage and rebuild time. | A global derived graph can leak excluded premises. Requires atomic per-context publication and provenance. |
| On-demand entailment | Open or reuse a bounded virtual session. Ground answer latency includes any lazy rule evaluation. | No persistent deductions. Cap concurrency and evict sessions with their snapshot. |
| Selective materialization | Cache frequently used named-class or type results after workload evidence establishes a benefit. | Key each positive result by exact context and record completeness of enumerations. |

Prefer on-demand entailment over a scope-specific virtual view. Preserve asserted graphs and keep optional extraction local to the caller. Avoid eager inference storage. For hard deadlines use an owned subprocess with a heap cap, wall-clock deadline, bounded output and forced termination on overrun. A future in-process provider must demonstrate enforceable cancellation before serving untrusted workloads. Transaction lifetime, scope and term identity must survive either transport.

## Review and implementation sequence

1. **8.2** Implemented scoped detached inputs, ownership and ground entailment with production regression tests. Sessions use a synchronous open and observational deadlines. The parent close flag prevents new admission. An admitted operation can finish without delaying parent close.
2. **8.3** Implemented bounded hierarchy, equivalence and type enumeration on the serialized session. Candidate collection uses the scoped class inventory and existing inference view. Directness uses the observed subsumption relation. The explicit integration is documented below. [Algorithm, ownership and workload measurements](../reasoning-exploration.md)
3. **8.4** Implemented explicit evidence integration for oriented claims, asserted hierarchy witnesses and scoped metadata. Matching decisions and proof generation remain future work.

## Step 8.4 reasoning integration

The integration binds a session to an asserted explorer only after validating snapshot identity and effective graph descriptors. A single optional traversal retains the predecessor edges needed for shortest-path witnesses. [Integration contract and acceptance](../reasoning-integration.md)
