# D46 nested section access: approved maintainer decision

**17 December 2026 — approved for production implementation, transactional maintenance, verified backfill, restart, restore and qualification. D46 remains open pending integrated qualification.**

## Demonstrated need

The production light capability route has bounded logical candidate reads, but a selected offering can still contain an arbitrarily large contract or mapping section. `ProviderHttp.selectedSection` constructs the complete contract identity list or calls `selectedMappingIdentities` for the complete mapping list before its `page` call. Registry's contract read uses `providerSubjects(..., exposesOfferingRevision, ...)`, which returns a complete `Set`; mapping admission copies the complete `offeringMappings` list. TDB2 physical subject order does not encode the REST contract and mapping sort keys. A `LIMIT` after those collection reads or a sort of the complete section would not meet ADR 0033's persistence-level pagination. The 832 fixture tests many small selected sections and therefore cannot qualify large nested sections. Runtime leases now use a bounded, ordered in-memory access path with authorized page refill and epoch-bound cursors; that path requires no persistent structure.

## Approved specific structure

Add **one offering-revision-scoped derived section chain** in the existing TDB2 journal graph, with a separate head for `CONTRACT` and `MAPPING`. Contract candidate keys use the existing REST order `(contractIri, contractRevisionIri, bindingRevisionIri)`. Mapping candidate keys use the existing REST order `(offeringRevisionIri, evidenceId, category, canonical target selector, targetIri, edition)`. Each candidate stores only section kind, exact offering revision and identity key, and next link. A head and tail link provide bounded traversal and live single-link consistency checks. It stores no authorization result, semantic label, mapping assertion, contract body, or runtime lease.

The publication transaction updates the affected chain from authoritative immutable registration evidence. A bounded cold backfill reconstructs and verifies exact membership, ordering, provider ownership, acyclicity, and authoritative key equality before enabling reads. Selected-section requests first establish current publication membership and the caller's resource and generated-subject grants, then walk only enough exact candidates to fill the authorized page. They enrich only selected rows. A denied or sparse range consumes the existing 10,000 work units and 2,000 ms; exhaustion returns the existing explicit limit error and never a false empty page. Cursors bind caller, provider, section, selected offering revision, filters, and publication head. Response size remains capped at 256 KiB.

This is a derived access path inside the current journal graph, not a database, cache, module, dependency, or semantic authority. Contracts and mappings share the narrowly scoped chain implementation. Semantic Engine, registration lifecycle, and resource limits are unchanged. The maintainer explicitly approved this additional section chain.

## Required production qualification

Use a governed single-offering fixture with large contract and mapping sections, plus a same-asset multi-offering runtime fixture. Compare every page with an independently reconstructed authorized logical sequence; test sparse grants, selected details, exact revisions, concurrent publication, cursor invalidation, restart, restore, backfill, and derived-link tamper. Reuse the retained 832 fixture for regression without rebuilding it.
