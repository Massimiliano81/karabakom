# ADR 0015. Qualified directional mapping revisions

Status: Implemented in Step 13.7.

## Context

The historical contract slot, a schema member and a binding selector can describe different aspects of one loan observation. Citing the same FIBO property cannot establish that all three carry the same information. A review must survive subsequent changes to any of those descriptions.

## Decision

Give each maintained claim a Core SemanticResource history. Use a Core ResourceVersion specialization with identified source and target endpoint descriptions, a controlled relation and optional structured context. Keep an exact owner pin for local members. For ontology terms use Core SemanticReference, optionally narrowed to the financial role under discussion. Keep the direction explicit even for EXACT. Record independent identified reviews of a single revision and identify the specific approval being revoked.

## Consequences

Reversing a claim requires independent evidence. New contract and schema versions can coexist with the original mapping. Omitted context and absent reviews leave information unknown. A context or endpoint change requires a fresh revision and preservation of its prior descriptions. The RDF profile can check history within a snapshot. Durable history, evidence authentication and reviewer authority require future Registry and Governance support.

Using a binary SKOS or OWL predicate would lose the independent claim revision and its review scope. Extending Interface correspondence would couple binding structure to financial interpretation and exclude mappings without technical participants. Mapping therefore imports only versioned Core as specified in ADR 0010. The ownership decisions in ADRs 0012 through 0014 continue to govern joint resolution.
