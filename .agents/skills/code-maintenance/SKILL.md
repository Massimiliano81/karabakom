---
name: code-maintenance
description: Apply Karabakom coding and documentation standards while editing an affected path or cleaning up remnants of the current change.
---

# Maintain the affected paths

Use the [coding standards](../../../docs/engineering/coding-standards.md)
for code quality, hygiene, licensing and documentation decisions. Work from
the established scope and the local working-tree baseline.

## Apply the change

1. Follow the affected entry point to its owning implementation. Check the
   existing API, helpers and nearby callers before adding a competing path.
2. Implement the smallest coherent change. Check module ownership and trace
   normal and failure paths through resource acquisition, transfer and release.
   For shared state, inspect retries, concurrent access and shutdown as relevant.
3. Compare observable behavior with the supported contract. Trace newly exposed
   inputs, credentials and authorization decisions at the boundary they cross.
4. If a dependency changes, inspect its purpose, existing alternatives, license,
   security implications and effect on the packaged consumer.
5. For touched native Java sources, check the header and class and public API
   Javadoc against the standard. Update comments when their rationale changes.

## Resolve cleanup candidates

Inspect the affected diff for unused additions, superseded workarounds,
duplication and remnants of the previous implementation. For a candidate
removal, search direct callers and inspect plausible indirect uses, including
reflection, service providers, configuration, RDF references, packaging and
external consumers. Retain the component if its supported use is unresolved.

Update affected current documentation where behavior or instructions changed.
For a documentation-only correction, inspect the passage and its references.
Preserve historical ADRs and qualification evidence. Keep unrelated cleanup
outside the edit.

## Finish

Summarize consequential reuse, cleanup and documentation decisions in the
change context. Identify any retained component whose use is uncertain.
Finish when the affected paths satisfy the applicable standard or a concrete
issue is recorded for review. Pass changed inputs and contract implications
to verification without starting a separate test or final review cycle.
