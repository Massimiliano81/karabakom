# ADR 0017. Select release-managed alignment assertions explicitly

Status: Implemented in Step 13.9.

## Decision

Package the banking alignment as ordinary Turtle beside a content-pinned JSON manifest in `mappings/`. Identify the collection and its Core release separately. Describe each maintained relationship with ADR 0015 endpoints and a Mapping revision. Use identified local designations when a reusable business role has no native OWL class of its own. Cite the declaring external ontology through a Core SemanticReference. Keep local schema members, offerings, reviewers and review evidence in separately supplied graphs.

## Rationale

Importing assertions from the root would alter every caller's ontology union. Registering them as supplementary source graphs would change dataset membership on opening the default engine. Existing selection works on graphs already loaded. A caller can instead read these classpath resources into a detached model. A separate manifest can pin a Turtle payload without a self-referential digest.

## Consequences

The catalog continues to resolve ontology documents. Version identifiers and digests travel together. A future loader needs explicit graph selection and retention of historical bytes. Formal OWL publication requires a separate owner decision with reviewed entailments, reasoning requirements and compatibility evidence. An absent review leaves a proposal unreviewed.
