# Roadmap

**Suspended.** Previous development activities, including Step 24, remain suspended. AR.0.1 is completed. [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md) approves the consolidated semantic platform architecture and authorizes AR.2 implementation. Each subsequent AR phase requires separate maintainer authorization. The replacement development roadmap has not been approved.

The [AR.0/AR.0.1 cleanup record](docs/analysis/ar-0-architectural-cleanup-report.md) preserves the cleanup dispositions. Historical qualification and maintainer exceptions remain in the relevant [analysis records](docs/analysis/); they do not authorize continuation of the previous sequence or establish the future architecture.

## Approved architecture qualification sequence

1. **AR.7 — Unified Registration Lifecycle:** functional completion, performance optimization and focused qualification. AR.7 remains **IN PROGRESS** until AR.7.2 passes.
2. **AR.7.1 — Test Suite Reengineering and Coverage Preservation:** may begin after acceptance of the AR.7 functional and performance implementation checkpoint. Eliminate redundant tests, consolidate shared fixtures, parameterize equivalent four-origin scenarios, reduce repeated Jena, TDB2 and Server initialization, and parallelize independent tests where safe. Preserve semantic, functional, security, governance and recovery coverage and requirement-to-test traceability. Measure execution time and resource consumption before and after. No arbitrary target test count applies.
3. **AR.7.2 — AR.7 Full Qualification and Independent Review:** perform after AR.7.1 and retain the AR.7 IN PROGRESS status until this gate passes.
4. **AR.8 — Integrated Architecture Qualification.**
5. **AR.9 — Replacement Roadmap.**

Each later phase requires separate maintainer authorization. Step 24 remains suspended.
