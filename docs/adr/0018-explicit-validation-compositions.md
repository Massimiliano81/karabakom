# ADR 0018. Explicit composition of SHACL profiles

Status: Implemented in Step 13.10.

## Decision

Publish a versioned resource manifest describing complete, independently selectable validation recipes. Each recipe specifies the asserted ontology closure, shape paths, intended focus population, required descriptions and any additional technical checks. Pin the octets of each shape file. Supply the selected shapes directly to ShapeSet and the assembled graph to the existing engine. Module imports continue to resolve schema only.

Use the existing native profiles for their accepted targets. Apply additional joint ownership checks only in a graph that includes the actual native participants. Apply preliminary metadata rules to a deliberately scoped submission. The reviewed-submission option requires evidence of a documented review. The banking option inspects the exact release-managed edition and permits its unreviewed claims.

## Consequences

The default dataset, graph roles, catalog, reasoner and detached result contract keep their established meanings. The manifest is packaged data and has a test-side consumer. It neither creates a production loader nor changes the trusted SHACL predicate or SPARQL subset. A publication packet may select related historical records for inspection. Consumers must account for the shapes targeting those records when interpreting findings.

Registry and Studio can show the composition, captures, execution status, conformance outcome and findings independently. External source resolution, evidence authenticity, authority and applicability require distinct observations. Publication and request-specific discovery require later policy decisions.
