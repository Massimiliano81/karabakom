# ADR 0033. Bounded Studio read architecture

## Status

Accepted architectural direction by the maintainer for D46 on 17 December 2026. D46 passed and was accepted at commit `6930e2d` on 18 December 2026. The maintainer separately approved the provider-scoped capability [ordering chain](../analysis/d46-logical-order-access-decision.md), chronological [history chain](../analysis/d46-history-order-access-decision.md), and offering-scoped [contract and mapping section chain](../analysis/d46-nested-section-access-decision.md). D47.A accepted the [visual prototype](../analysis/d47-studio-prototype.html) and authorized a bounded, permission-checked summary projection within this architecture. The R1.3.E decision below revises the generalized work-unit rejection. The other authorization, pagination, lazy-loading and revision rules remain binding.

## Context

R1.3.E passed and was formally accepted by the maintainer on 19 December 2026
after personal evaluation of the persistent Manufacturing demonstration and
the Studio Web and Windows Desktop implementation. The maintainer's R1.3.E
decision supersedes the generalized
10,000 work-unit rejection for Studio Provider consultation reads, conditional on
resource-safety qualification. The R1.3.E Manufacturing clone and controlled
timeout qualification demonstrated worker, transaction and admission-permit
recovery; Provider consultation now uses deadline and structural bounds without
the generalized work-unit rejection. This decision does
not apply to Discovery, Describe, the Semantic Engine, registration, publication,
recovery or unrelated protections.

The D46 Alternative D experiment traversed 832 governed capabilities with bounded physical pages and selected detail, but physical TDB2 order differed from logical capability order, sparse filters and provider-wide history reached the read limit, and nested and multi-offering runtime completeness remained unqualified. The [experiment record](../analysis/d46-bounded-selection-experiment.md) is evidence for its isolated copy, not a production implementation.

## Decision

**Permanent projection equivalence.** A lightweight read must preserve the functional and semantic meaning of every represented fact in its authoritative read. For the same caller, namespace, publication head and runtime observation, optimization must preserve authorized membership, filter semantics, publication state, version identity, lease state, historical relationships and authorization boundaries. This governs Registry, Providers, Approvals and all future Studio functions. A projection may defer detail. It must distinguish deferred or unavailable evidence from absence, rejection or ineligibility. A governance-only fact remains restricted to its authorized governance view.

Studio collections retrieve only the minimum authorized identity and display information needed to identify and select an item. Capability collection items initially need a stable capability identifier, a display name, and the necessary offering and revision identities. Detail is loaded only after explicit selection. Capabilities, contracts, semantic mappings, runtime instances and history are independently retrievable. Apply this model recursively to providers, offerings, nested entities and later Studio views.

Pagination must bound backend processing and persistence access before enrichment. It must return authorized results in deterministic logical order, with stable revision-aware cursors, without first materializing the full collection. A denied or stale candidate cannot influence a visible row, count, filter result, ordering position or cursor. Selective filters must either find authorized matches within the established resource limits or fail closed explicitly; an incomplete search cannot be presented as an empty result. An aggregate is shown only when its required authorized contributions have been established. Expensive optional aggregates belong to independent on-demand reads.

Every read preserves authentication, resource and generated-subject grants, field-owner and namespace boundaries, current publication membership, exact revision identity, supersession and concurrent-version semantics, runtime lease eligibility, immutable history, final fresh grant and head checks, and fail-closed behavior. Derived indexes and witnesses may accelerate selection but remain reconstructible from immutable authoritative evidence and never grant authority or define semantic truth. A request observes one consistent storage snapshot. Related Flutter requests carry or compare revision identity and invalidate an incompatible view after publication changes; no long-lived cross-request snapshot is established.

For Provider consultation, deadline expiration signals the request budget and
the owning Persistence worker checks it around transaction entry and bounded
work. The worker closes its own TDB2 transaction. Provider HTTP admission is
released only after the accepted worker has finished its cleanup, including
when the caller's deadline expires. Caller interruption is a distinct failure
from deadline expiry. The qualified repeated-timeout measurements are recorded
in the R1.3.E resource-safety qualification.

Use the existing Registry, Persistence, REST and Flutter boundaries and Apache Jena/TDB2. Keep the effective 2,000 ms deadline, cooperative cancellation, bounded persistence operations, backend pagination, 256 KiB response limit, admission and rate limits, and actual work accounting for diagnostics. The generalized 10,000 work-unit rejection no longer applies to Studio Provider consultation. Retain specific structural and memory-safety bounds. Do not add a database, search engine, application cache, module, runtime dependency or generic CQRS framework. Retain the current Studio design, navigation, English initial localization and internationalization. The frontend requests only the visible section and explicitly selected detail, avoids duplicate and per-row HTTP requests, and discards obsolete responses.

## Consequences

The maintainer accepted [R1.5](../analysis/r1-5-acceptance-verification.md)
on 21 December 2026 with documented limitations. Preserve the approved
[login design](../studio-design-conventions.md#login), petrol-blue application
header and Enterprise Compact as permanent defaults. Present historical
validation in its authorized context under [ADR 0034](0034-registration-decisions.md#r15-exception-evidence).
The standalone Validation destination is retired. R3 must requalify Approvals
cold starts under contention with the existing bounds and release checks.

The R1.5 presentation decision of 20 December 2026 applies
[Enterprise Compact](../studio-design-conventions.md#enterprise-compact) to
the authenticated shell and its descendants. The shell owns responsive chrome
and the compact Material theme. Registry supplies the installation sectors from
the authorized page composition and clears them on loss of access. The header
adds no reads, cache, domain selection or grants. For presentation only, an
optional profile label from the server-accepted bearer must match the verified
session issuer and subject. Fall back to the session identity or localized
administrator label. The session remains authoritative for access. D46 read
boundaries, D47 meaning and the separate login hierarchy remain in force.

For R1.5 Approvals, lazily reuse the verified immutable head only inside the owning TDB2 read transaction. Charge membership traversal to the same budget and close its iterator on every exit. Reassessment may resolve a capability by namespace grant, unique active graph and exact named-graph type with the same type precedence as the catalog. Keep independent reassessment, authorization at release and the final head check. Writes keep the authoritative catalog lookup. No snapshot or grant is shared across requests by this optimization.

Further memory allocation and TDB2 transaction optimization are future
performance improvements, not conditions of R1.3.E acceptance. The historical
D46 and D47 qualification evidence remains applicable to its stated checkout.

The existing effect-subject index, provider candidate key, verified summary/admission witness, section projections and request-scoped reuse may be reused, simplified or consolidated after equivalence checks. The experiment's physical NodeId cursor does not satisfy logical ordering and cannot be adopted as the product cursor. The approved capability, history, contract and mapping chains remain non-authoritative paths in the existing journal graph; they do not authorize other indexes. D46 qualification, including the authenticated packaged Studio Web workflow and independent production review, determines PASS; the experimental measurements alone do not.
