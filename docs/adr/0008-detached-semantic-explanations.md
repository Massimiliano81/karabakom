# ADR 0008 — Explain detached observations

## Status

Accepted for trusted in-process consumers.

## Context

A discovery client can receive a directional match, a reasoning inventory with incomplete enrichment, or a validation report with a limited finding inventory. These results can outlive the snapshot and session that produced them. A single success flag would lose the distinction between source completion, a semantic conclusion and available evidence.

## Decision

Use a stateless projection over the engine's detached records. Keep operation-specific summaries, original source statuses, independent contexts and bounded supplementary evidence. Render deterministic English from those records. Accept optional shape definitions only for the exact capture. Permit pairing a comparison with a graph-wide validation only through an explicit caller association. Verify RDF term roles and identify returned report focus separately.

## Consequences

A caller can explain a historical result without repeating an expensive or scope-sensitive operation. Keeping original direction and typed findings lets machine consumers interpret evidence without parsing text. Explanations are limited by the evidence the producing component retained. Scope descriptors cannot locate premises, a recorded path cannot enumerate alternatives, and a conformant report cannot establish individual focus coverage. Future proof or provenance enrichment needs independently identified evidence and context. The facade can expose these records without adding execution, admission or scoring policy.
