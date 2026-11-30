# ADR 0007 — Validate detached asserted data against explicit shape sets

## Status

Accepted for trusted in-process callers and trusted local shapes.

## Context

Release acceptance needs evidence and diagnostics that operational reasoning excludes. Discovery consumers also need to validate local descriptions outside a published knowledge graph. The bundled BIAN profiles require a limited local SPARQL facility.

## Decision

Reuse the knowledge graph's read admission and graph selection, copy the selected union, then release the transaction before invoking Jena SHACL. Keep reasoning eligibility in its original entry point. Require explicit, immutable shape capture. Qualify all supplied predicates and executable forms before parsing and evaluating them. Use the same validator for captured caller data. Preserve provider conformance independently of completion, inventory size and consumer policy.

## Consequences

Validation neither changes the source graph nor extends its import closure. Detached copies cost memory proportional to the selection and shape capture. Each request reparses shapes and observes budgets synchronously. These costs buy independent lifecycle and reproducible data selection. The provider can allocate a complete report even if the returned inventory is small. Strict admission excludes some valid SHACL and SPARQL. Broader profiles require offline, failure and resource qualification before admission.

Future inferred-data validation would need an explicit mode, an identified entailment regime, bounded materialization and distinct source provenance. A future explanation component can consume the validation context, source shape, path and report alongside independent matcher evidence. Registry admission remains a consumer decision.
