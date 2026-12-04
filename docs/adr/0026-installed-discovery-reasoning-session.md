# ADR 0026. Prepare one installed ontology session for discovery class comparison

## Context

The directional output-class comparator repeatedly copied the same immutable installed ontology union and prepared OWL Micro during unequal comparisons. The historical cross-domain Item request requires two genuine ground observations. Its preparation alone could exceed the discovery budget. Installed ontology individuals participate in that union. Registration packets, governed mappings, leases and authorized projections have different owners and lifetimes. [Assessment](../analysis/semantic-reasoning-lifecycle-assessment.md)

## Decision

Constructing a DiscoveryService requires successful preparation through PublishedDescription. The TDB2 implementation borrows the engine in its configured installation, opens one detached ontology-union session and owns it through store close. Repeat preparation on a ready owner reuses the same session. Equal IRIs use asserted kind validation. Unequal pairs use the existing directional matcher, including its ground claims, evidence and limits. Standalone store comparisons outside the discovery service can still open a private session. Other engine clients retain their existing ownership contracts.

A fair interruptible gate serializes unequal comparisons. The two transports share the existing discovery admission limit. The gate and store lifecycle read lock both consume the search deadline. Ground observations take the smaller of the remaining matcher allowance and the session operation ceiling. The matcher and store check elapsed time after synchronous work. Shutdown stops new admissions and drains active access before closing the session, dataset, store owner and ontology. The provider has observational timing guarantees.

## Consequences

The service pays preparation time and holds a detached inference model throughout its lifetime. The existing reasoning preparation default of two minutes and the comparator limit of 200,000 distinct triples bound the startup trial. The maintainer must assess readiness and resident memory before architectural acceptance. The preparation allowance defines when to reject a late open after the provider returns. The shipped discovery deadline is 2,000 ms.

Failed preparation prevents service construction. A failed provider poisons the comparator until installation restart. Enterprise publication continues to change snapshot membership and does not invalidate this immutable ontology model. A different ontology installation opens a fresh engine and session. The session context identifies the installed graph, provider and session configuration. Each comparison request records its own query options. [Implementation qualification](../analysis/semantic-reasoning-lifecycle-implementation.md)
