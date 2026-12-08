# Semantic Engine

The foundational Java library opens one immutable, local Karabakom KnowledgeGraph. A consumer chooses a query, an exploration, a prepared reasoning session, a comparison, a validation, or a historical explanation. The facade lives in `org.karabakom.engine`. Its components use Jena 6.3.0 on JDK 27.

## Quickstart

For administrator-managed startup, the [file-based installation guide](domain-setup.md) describes the setup library, configuration directory and verified bootstrap API.

With the locally built engine, ontology and runtime dependencies on the classpath:

```java
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.query.*;
import org.karabakom.engine.reasoning.*;

try (var engine = SemanticEngine.open()) {
    var resource = engine.concepts().findConcept(
            "https://karabakom.org/karabakom/ontology/core/Resource").orElseThrow();
    try (var answer = engine.sparql().execute("ASK { ?s ?p ?o }")) {
        System.out.println(((AskQueryResult) answer).answer());
    }
    try (var session = engine.openSession(QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
        var classes = session.getSuperClasses(
                org.apache.jena.graph.NodeFactory.createURI(resource.iri()), EnumerationOptions.defaults());
        var explanations = engine.explanations();
        System.out.println(explanations.render(explanations.explain(classes)).text());
    }
}
```

The [executable loan example](../libraries/karabakom-engine/src/test/java/org/karabakom/example/LoanExample.java) locates Loan and CreditAgreement, compares them using one reusable semantic-union session, and inspects the positive evidence. It validates an independent loan instance against an application-defined localIdentifier requirement and combines the two observations using the instance's explicit type statement. Adding the identifier produces a new conformant result. The original missing-field finding remains available. The example uses only public library APIs.

## Public surface

The following methods belong to SemanticEngine.

```java
static SemanticEngine open()
static SemanticEngine open(SemanticEngineConfiguration configuration)
SparqlQueryEngine sparql()
ConceptExplorer concepts()
ReasoningSession openSession(QueryScope scope, ReasoningOptions options)
ReasoningAwareExplorer explore(ReasoningSession session)
SemanticMatchResult match(SemanticMatchRequest request)
SemanticMatchResult match(SemanticMatchRequest request, ReasoningSession session)
ValidationResult validate(QueryScope scope, ShapeSet shapes, ValidationOptions options)
ValidationResult validate(Model data, ShapeSet shapes, ValidationOptions options)
SemanticExplanationEngine explanations()
SemanticEngine.Statistics statistics()
SemanticEngine.Capabilities capabilities()
boolean isClosed()
void close()
```

`SemanticEngineConfiguration(String rootIri, String catalogResource, String sourcesResource)` accepts an absolute ontology identifier and two relative local classpath paths. Its `defaults()` selects the root `https://karabakom.org/karabakom/ontology/native/`, `catalog/native.xml` and `catalog/native-sources.json`. The defining class loaders must perform trusted local lookups. Catalogs translate ontology identifiers to local documents. The sources inventory assigns family names and graph roles. Configuration resolution uses the same local file and local-JAR checks as the loaders.

Per-operation policies use the existing query, explorer, reasoning, matching and validation records. The returned explanation component uses its standard limits. Consumers requiring different output limits can construct SemanticExplanationEngine with its existing Options and use the same detached results.

## Scope and ownership

| Operation | Scope and lifecycle |
|---|---|
| SPARQL | execute(String) uses ONTOLOGY_UNION. The explicit overload preserves named, selected, semantic and dataset behavior. SELECT and ASK return immutable values. The caller closes detached CONSTRUCT and DESCRIBE results. |
| Concept exploration | Asserted defaults, language preferences, paging, hierarchy caps and occurrence provenance follow ConceptExplorer. sparql().documents() exposes the immutable document index. |
| Reasoning | Supply a scope and options. Only eligible ontology and assertion graphs participate. A prepared session belongs to the caller and serializes its provider operations. |
| Reasoning-aware exploration | explore(session) binds the asserted side to the session's exact selection and original build UUID. |
| Matching | The sessionless overload accepts asserted-only requests. On-demand and always-reasoning strategies require an explicitly prepared compatible session. Direction, resource availability, completeness and evidence remain independent. |
| Validation | Supply a scope and ShapeSet or an independent stable model and ShapeSet. Explicit selections can include evidence and diagnostics. DATASET has no implicit validation union. The caller owns its model. |
| Explanation | The detached component accepts historical results, including results from a previous build. It performs no graph read. A combined explanation requires an explicit association. |

Close the engine to dispose its one owned dataset. Close every session separately, including when its parent has already closed. A session can still report its local READY state after parent closure, but subsequent live work checks the parent. Independent readers may overlap. Close waits for an active graph transaction, and subsequent reads in a multi-step operation can encounter closure. Detached validation can finish after its source transaction ends. No facade lock spans a provider call. The facade provides no graph attachment, replacement, session cache, or implicit reasoning preparation.

## Statistics, capabilities and errors

Statistics contains the original KnowledgeGraphStatistics (UUID, root, per-graph descriptors and counts, documents, quads, ontology union and build durations), catalogMappings, ontologyFamilies, supplementaryResources, semanticUnionTriples, allGraphUnionTriples and componentInitialization. Requesting statistics explicitly scans two distinct unions of the immutable snapshot. The returned overview remains usable after closure.

Capabilities contains the qualified OWL Micro form matrix, matching strategies, SHACL predicate local names and available explanation operations. The SHACL predicate set is subject to the validator's structural and restricted local SELECT admission checks. OWL Micro qualification describes scoped discovery. A separate explanation component projects available observations without a complete logical derivation.

Invalid configuration, missing resources, catalog failures, classification errors and graph construction failures retain their native diagnostics. An I/O exception while reading the source inventory becomes an UncheckedIOException with the original cause. Closed live entry points reject calls. After admission, each component keeps its original exception and result semantics, including partial positive evidence, UNKNOWN, NOT_ESTABLISHED, TIMEOUT and UNDETERMINED. Authorization belongs to the embedding application.

See the design (design consolidated into the active component specification), [foundation acceptance report](analysis/semantic-engine-acceptance.md) and [ADR 0009](adr/0009-owned-semantic-engine-facade.md).

Persistence consumers can open an independently closeable engine over one committed enterprise snapshot and its verified packaged composition. Named graph, ontology-union and semantic-union queries retain their established scope rules. [Enterprise persistence and read scopes](enterprise-persistence.md)
