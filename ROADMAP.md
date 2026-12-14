# Roadmap

**Suspended.** Previous development activities, including Step 24, remain suspended. AR.0.1 and AR.2–AR.7 are completed under [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md). AR.8 has technical PASS and awaits maintainer acceptance. Each subsequent AR phase requires separate maintainer authorization. The replacement development roadmap has not been approved.

The [AR.0/AR.0.1 cleanup record](docs/analysis/ar-0-architectural-cleanup-report.md) preserves the cleanup dispositions. Historical qualification and maintainer exceptions remain in the relevant [analysis records](docs/analysis/); they do not authorize continuation of the previous sequence or establish the future architecture.

## Approved architecture qualification sequence

1. **AR.7 — Unified Registration Lifecycle: ACCEPTED AND COMPLETED.** The functional and performance checkpoint at `fd2496376d092b6db18e591b359a431506769ec8` and AR.7.2 at `dc0b035333f91e6c1abb4669b8694b716a01ae45` are accepted. The administrative listing benchmark retains its documented response-size limitation.
2. **AR.7.1 — Test Suite Reengineering and Coverage Preservation: ACCEPTED WITH DOCUMENTED LIMITATIONS.** The maintainer accepts commit `26f30fe61b65319b1e8d19683744313a88521e2a`, the [reengineering record](docs/analysis/ar-7-1-test-suite-reengineering.md) and independent static review. Ordinary regression fell from 639.47 to 292.11 seconds, and all 973 baseline invocations remain across ordinary and mandatory extended campaigns. Source size increased, whole-reactor resource accounting remains incomplete, and parallel execution remains experimental. The ordinary regression improvement is not a Full Qualification speed claim.
3. **AR.7.2 — AR.7 Full Qualification and Independent Review: ACCEPTED PASS.** The maintainer accepts the [consolidated qualification report](docs/analysis/ar-7-2-full-qualification.md), independent review, impact-based evidence reuse and documented limitations at `dc0b035333f91e6c1abb4669b8694b716a01ae45`.
4. **AR.8 — Integrated Architecture Qualification: TECHNICAL PASS, READY FOR MAINTAINER ACCEPTANCE.** The [AR.8 qualification report](docs/analysis/ar-8-integrated-architecture-qualification.md) records the fresh complete reactor, dependency/license inventory, independent review and impact-based reuse of unchanged AR.2–AR.7.2 evidence. No new functionality or architecture change was made.
5. **AR.9 — Replacement Roadmap.**

Each later phase requires separate maintainer authorization. Step 24 remains suspended.
