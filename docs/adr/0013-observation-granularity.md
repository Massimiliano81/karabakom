# ADR 0013. Repeat the observation as a unit

**Status** Implemented in Step 13.5.

## Context

A list of loan identifiers and three independent lists of amounts, currencies and dates leave their correspondence ambiguous. Contract parameter multiplicities in ADR 0012 describe exchanges and do not specify how a dataset groups values.

## Decision

Each schema revision describes one repeatable logical observation with a subject kind and grain. Its element bounds apply within one occurrence. Contextual elements can qualify scalar values belonging to that same revision. Both endpoints declare maximum one. A dataset revision pins one schema revision, and successors give all element definitions fresh IRIs.

## Consequences

A query can inspect the subject, amount, currency and date for one observation without guessing an ordering rule. An independent repeated element can have a larger finite maximum or leave it unspecified. Nested repeating groups, cross-observation joins, tuple keys and payload conformance require other evidence or a later profile. The ontology describes structure without storing observation values.
