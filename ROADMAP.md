# Roadmap

**Suspended.** Previous development activities, including Step 24, remain suspended. AR.0.1 is completed. [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md) approves the consolidated semantic platform architecture and authorizes AR.2 implementation. Each subsequent AR phase requires separate maintainer authorization. The replacement development roadmap has not been approved.

The [AR.0/AR.0.1 cleanup record](docs/analysis/ar-0-architectural-cleanup-report.md) preserves the cleanup dispositions. Historical qualification and maintainer exceptions remain in the relevant [analysis records](docs/analysis/); they do not authorize continuation of the previous sequence or establish the future architecture.

## Approved architecture qualification sequence

1. **AR.7 — Unified Registration Lifecycle:** the functional and performance implementation checkpoint at `fd2496376d092b6db18e591b359a431506769ec8` is accepted. AR.7 remains **IN PROGRESS** until AR.7.2 passes. The administrative listing benchmark retains its documented limitation: equivalent request inputs but different baseline and current response sizes.
2. **AR.7.1 — Test Suite Reengineering and Coverage Preservation: ACCEPTED WITH DOCUMENTED LIMITATIONS.** The maintainer accepts commit `26f30fe61b65319b1e8d19683744313a88521e2a`, the [reengineering record](docs/analysis/ar-7-1-test-suite-reengineering.md) and independent static review. Ordinary regression fell from 639.47 to 292.11 seconds, and all 973 baseline invocations remain across ordinary and mandatory extended campaigns. Source size increased, whole-reactor resource accounting remains incomplete, and parallel execution remains experimental. The ordinary regression improvement is not a Full Qualification speed claim.
3. **AR.7.2 — AR.7 Full Qualification and Independent Review: AUTHORIZED, IN PROGRESS.** Qualify the completed implementation against the approved architecture and operating model. AR.7 remains IN PROGRESS until this gate passes. See the [AR.7.2 qualification report](docs/analysis/ar-7-2-full-qualification.md).
4. **AR.8 — Integrated Architecture Qualification.**
5. **AR.9 — Replacement Roadmap.**

Each later phase requires separate maintainer authorization. Step 24 remains suspended.
