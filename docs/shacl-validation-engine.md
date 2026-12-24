# SHACL validation engine

`org.karabakom.engine.validation` validates an explicit asserted data graph against an explicit shape capture. Apache Jena SHACL 6.3.0 supplies the decision. A caller can validate independent application data without building the ontology closure.

## Public API

```java
static ShapeSet ShapeSet.copyOf(int limit, Model... models)
static ShapeSet ShapeSet.load(int limit, String... paths)
UUID ShapeSet.id()
List<String> ShapeSet.paths()
int ShapeSet.size()
String ShapeSet.digest()
List<Triple> ShapeSet.triples()

new ShaclValidationEngine()
ValidationResult validate(Model data, ShapeSet shapes, ValidationOptions options)
ValidationResult validate(KnowledgeGraph graph, QueryScope scope, ShapeSet shapes, ValidationOptions options)

static ValidationOptions ValidationOptions.defaults()
new ValidationOptions(int maxDataTriples, int maxShapeTriples, int maxFindings,
                      Duration preparationBudget, Duration validationBudget)
new ValidationOptions(int maxDataTriples, int maxShapeTriples, int maxFindings,
                      Duration preparationBudget, Duration validationBudget, int maxReportTriples)
```

The two static capture methods combine their inputs using RDF set semantics. Supply independently scoped blank nodes for distinct documents. Capture preserves supplied RDF terms, so equal blank nodes in two supplied models remain equal. Local loading uses OntologyResourceLoader and its strict classpath, syntax and XML handling. Loader exceptions distinguish resource access and parsing failures before there is a validation request. Capture limit overflow raises IllegalArgumentException. A ShapeSet can be reused concurrently. Its UUID identifies a particular immutable capture. Resource paths identify the source documents. The digest identifies sorted UTF-8 N-Triples lines with their captured blank labels. It is independent of iteration order. The distribution verifier separately authenticates approved resource bytes. The immutable triple list can resolve anonymous source shapes. Separately parsing the same bytes can allocate fresh blank nodes and capture IDs.

## BIAN release acceptance

```java
var base = "urn:bian:available-1:";
var scope = QueryScope.selectedGraphs(List.of(base + "vocabulary", base + "assertions",
        base + "evidence", base + "diagnostics"));
var options = ValidationOptions.defaults();
var engine = new ShaclValidationEngine();
for (String name : List.of("architecture", "pilot", "release-acceptance")) {
    var shapes = ShapeSet.load(options.maxShapeTriples(), "external/bian/shapes/" + name + ".ttl");
    ValidationResult result = engine.validate(graph, scope, shapes, options);
    // Keep status, outcome, scope and snapshot identity with the observations.
}
```

All three profiles conform over the same 9,437 distinct triples, matching direct Jena validation. Detached negative fixtures replace a registry key predicate with sourceIdentifier, remove a required registryKey, and remove the AssertionEvidence type from a witness, respectively. Architecture reports missing required identifier metadata, pilot reports minimum cardinality, and release acceptance reports a class violation on the affected witness. The release data retain 546 assertions, 767 witnesses, 17 Service Domains and 18 unresolved mappings.

## Graph selection and lifecycle

Ontology union selects the six ontology graphs. Semantic union also includes assertions. Named and selected scopes use exactly their supplied graph names, including evidence or diagnostics. DATASET returns UNSUPPORTED. An unknown graph or closed snapshot returns EXECUTION_FAILURE. Scope selection requires separate application authorization.

The knowledge graph owns lifecycle admission, one READ transaction, selection and a distinct asserted union. The engine copies triples before releasing the read view. Parent closure waits for admitted reads and may finish while validation proceeds on the copy. An external model's owner supplies its read transaction if needed and synchronizes mutation and closure during capture. The same requirement applies while copying caller-owned shapes. Supply a plain asserted model to the model overload. A provider-backed model can expose virtual triples through its own graph interface.

Each request owns fresh data and shape graphs, parsed shapes and its provider report. Temporary graphs and owned report models close in finally blocks. Jena owns its shared success report. Detached results and shape captures require no close. The engine starts no worker thread and maintains no cache.

## Qualified shapes

| Area | Implemented profile |
|---|---|
| Targets | targetClass, targetNode, targetSubjectsOf, targetObjectsOf |
| Values and cardinality | class, datatype, nodeKind, in, hasValue, minCount, maxCount |
| Strings and ranges | minLength, maxLength, pattern, minInclusive, lessThan |
| Composition | property, node, closed, ignoredProperties, and, or, not |
| Paths | IRI, sequence, inverse and alternative |
| Report annotations | message, severity |
| Queries | Restricted local SELECT described below |

Core tests exercise individual violating components. Packaged profiles additionally exercise numeric bounds, alternative paths and local SELECT constraints. Jena implements native subclass traversal over the supplied data for class constraints and targets. The engine calls no reasoner and follows no imports. Jena's packaged SHACL-for-SHACL graph checks a subset of shape syntax before the provider parses the admitted graph. Empty captures, syntax failures and graphs with no recognized shapes produce INVALID_SHAPES. A well-formed shape with no matching focus nodes can conform. SHACL conformance is separate from RDF well-formedness, OWL profile membership and logical consistency.

ShapeProfile uses a positive vocabulary list. It rejects unknown predicates including annotations outside this profile, custom constraint declarations, recursive shape/list structures, imports, JS, advanced targets and unqualified extensions. SPARQL constraints use self-contained prefixes and a SPARQL 1.1 SELECT projecting this. The admitted subset supports local triple patterns, variable predicates, paths, OPTIONAL, nested SELECT, COUNT DISTINCT, GROUP BY, FILTER, EXISTS, NOT EXISTS, IN and sameTerm. Both the SPARQL parser and the token restriction must accept the query. The latter restricts IRI schemes and lexical forms, rejects IRI function calls and registered property functions, and excludes dataset selection, SERVICE, arbitrary function names, substitutions other than dollar-this, comments and string literals. A valid SPARQL query outside this subset can return UNSUPPORTED. This boundary assumes trusted shapes, stable standard Jena registries, a trusted class loader and a trusted embedding JVM. It is unsuitable as a hostile-code sandbox.

## Result interpretation

The immutable ValidationResult record includes status, outcome, scope, snapshotId, graphs, shapeSetId, shapeDigest, shapePaths, provider, duration, dataTriples, shapeTriples, totalFindings, findings, reportTriples and limitation. Scope and source UUID are optional for independent models. Data count describes the copy actually made. Total findings counts top-level provider entries on determined results. Incomplete runs expose no partial finding inventory.

| Status | Meaning |
|---|---|
| COMPLETE | Full requested inventory and any requested RDF export fit |
| RESULT_LIMIT | Report completed, finding inventory or requested export exceeded its limit |
| INPUT_LIMIT | Data copy or captured shape count exceeded a validation limit |
| INVALID_SHAPES | Empty, ill-formed, or unparseable SHACL input |
| UNSUPPORTED | Selection or shape construct outside the profile |
| TIMEOUT | An elapsed budget or interruption was observed |
| EXECUTION_FAILURE | Input access, graph lifecycle, or provider execution failed |

Only COMPLETE and RESULT_LIMIT carry CONFORMANT or NON_CONFORMANT. Other statuses carry UNDETERMINED. Warning and Info follow Jena's original report decision. Consumers can define admission policy separately.

Each Finding exposes focus, optional expanded SPARQL path, optional value, optional sourceShape and sourceConstraint, constraintComponent, severity, sorted RDF messages and optional detail reference. Nodes preserve blank-node identity, literal datatype and language. Jena 5.5.0 can summarize a nested node failure in a single parent entry. Its ReportEntry RDF generator does not expand a nested result tree. A finding's source blank node identifies the shape within that capture. Ordering is deterministic for fixed RDF terms. Blank-node labels can change between independent parses. Request a positive maxReportTriples to retain the entire standard report, including any emitted detail and structured-path triples. The optional export is all-or-nothing and can include entries beyond maxFindings. Callers can add those immutable triples to a model they own. The engine never adds report triples to the knowledge graph.

An installation may override the [SHACL data budget](domain-setup.md#shacl-data-budget) per installation through verified setup intent. Standalone engine calls retain their explicit options. The budget counts distinct triples across the selected graphs for each validation operation. A new distinct triple beyond the limit returns `INPUT_LIMIT/UNDETERMINED`.

Defaults allow 200,000 distinct data triples, 10,000 shape triples and 1,000 returned findings. Preparation has one minute, validation and report extraction have two. RDF export defaults off. Limits count triples or findings, not bytes. Resource loading parses one local resource before enforcing the capture limit. ShapeSet creation precedes the validation budgets. The engine observes elapsed time during input copying and after synchronous provider work. It cannot interrupt Jena mid-evaluation. A slow query, path, regex, deeply nested shape or large literal can consume significant time, stack or heap. Finding and export limits apply after Jena constructs its report. Hard cancellation and hard memory isolation require a separate execution boundary.

## Financial application examples

The matcher integration fixture establishes forward subsumption from FIBO Loan to CreditAgreement. The validation demonstration supplies that subclass edge and a synthetic loan, then targets CreditAgreement with an application-defined minimum count for localIdentifier. The loan fails until the application provides the identifier. Open-world class knowledge and positive matching alone cannot supply a missing record field.

A second fixture targets OMG Commons BusinessAuthorizations/Authorization. Two caller-owned shape models combine into one target and a required issuer/id path. A synthetic authorization points to an anonymous issuer. Removing its local identifier changes conformance while the original captured shape stays usable. Both profiles are application examples, independent of the official vocabulary and distribution.

See the design and measured results (design consolidated into the active component specification) and [ADR 0007](adr/0007-explicit-shacl-validation.md).
