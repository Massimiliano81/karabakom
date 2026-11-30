# ADR 0012. Contract parameter ownership and commitment identity

**Status** Implemented in Step 13.4 under ADR 0010.

## Context

An outcome can have several providers. A provider can change its contract while another offering continues to cite the prior commitments. Reusing the same mutable slot IRI for both contract revisions would make a new required input or changed cardinality ambiguous in an aggregate RDF graph.

## Decision

Give the outcome, provider-specific offering and contract their own Core resource identities. Use ordinary Core revisions. Put the outcome, provider declaration and exact contract revision on the offering revision. Each parameter IRI belongs to exactly one contract revision and carries one direction. Publish fresh slot IRIs when describing a successor. Declarations shared across contracts, including effects or semantic citations, must retain their meaning. Multiple offerings may pin the same contract revision.

## Consequences

A history query can reconstruct the declared commitments using explicit revision links. Stable provider and outcome define the offering identity boundary. A change to either requires a new offering identity. Materially changing the outcome requires a new capability identity. The publisher decides semantic continuity. Single-snapshot structural validation checks links and ownership. Durable immutable storage and cross-publication policy remain future responsibilities.
