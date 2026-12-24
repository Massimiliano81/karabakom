# AR.10.12.B — Four-origin qualification

24 December 2026 · [Assessment](ar-10-12-a-assessment.md) · [Test changes](https://github.com/Massimiliano81/karabakom/compare/1f097da5...befa395944fda8937a791cbf0446b3f5d1ee8923)

**B1 PASS. B2 PASS within the tested boundaries.** The shared selector archive was tested at the persistence layer. Protocol-specific end-to-end correction removal remains unverified. Only fixtures and tests changed. This is part of Level 3 qualification. C–H, production AI and release approval remain outside this decision.

## B1 — Packaged lifecycle

The [initial run](https://github.com/Massimiliano81/karabakom/actions/runs/51595491132) passed ordinary Registry tests and the combined rehearsal. Standalone Native confirmation failed. I reproduced RESOURCE_DENIED locally. The fixture lacked an independent human grant and live grant lookup. The standalone preparation now configures the public OIDC client, human subject, existing reviewer scope and persisted authorization binding. No production authorization changed.

[Repeat CI at f43189c0](https://github.com/Massimiliano81/karabakom/actions/runs/51597044128) passed Maven packaging, five focused tests, standalone Native and the four-origin driver on Ubuntu with Temurin 27. The temporary branch workflow was removed. The [additional replay check](https://github.com/Massimiliano81/karabakom/commit/befa395944fda8937a791cbf0446b3f5d1ee8923) runs the existing exact submission checks in the default four-origin rehearsal without entering the equivalent-revision campaign. It was executed locally after CI's tested revision.

Both local drivers used the same Linux Temurin 27.0.1.1+4 server JAR (SHA-256 `b1e7dd69c5a6d5b0649310692f189b40858db7feab5896bc00f4dd6e6eead032`) and ontology JAR (`df45df7015739fc9de3455f9b2d1a3d7b1c23aeb864a35444fa4f534f9e13ac4`). Local offline runtime dependency copying lacked Maven plugin artifacts. The drivers consumed reactor JARs directly with the Surefire dependency classpath. CI supplied the successful Maven package check.

| Origin | Registration | Publication |
| --- | --- | --- |
| Native | 820a0915-107f-432c-86b3-d05fdde5776d | cb142926-d422-4ccc-88ea-9219704f92ec |
| OpenAPI | e84575df-9683-4923-a215-6c182fca4b5f | b5b4f3b9-173d-411f-b9ac-55fb5f91dfc1 |
| MCP | eee92db9-c22a-47e6-9cd9-58a61a726a75 | 3798fb5e-be24-4870-a082-ac5ca9011273 |
| A2A | ec53fbc3-0c37-476e-b2f9-899bd5703a19 | a0db5ce3-d63b-4cef-a8cf-ec15abf8dddb |

Each origin rejected a wrong revision, wrong digest and provider self-confirmation. After independent approval, registration, qualification, association digest, confirmation and publication matched across publication, exact resubmission and unchanged requalification. Four distinct offerings shared the expected canonical targets. Two active enterprise vocabulary graphs remained two. The restricted consumer saw one offering. Native standalone also preserved the publication ID on repeated confirmation.

## B2 — Isolation and persistence

| Check | Result and boundary |
| --- | --- |
| Native | PASS. One sibling in Triage, one independently published. The excluded offering was absent from the registration index and compiled graph. After retiring the common output meaning, both fresh dependent offerings stayed in Triage without review IDs. |
| OpenAPI | PASS. The 100-operation fixture retained the 97/3 local split. Correction on 24 December 2026. A loop continuation skipped the shared-root assertion in B, so the original B run established only the local split. [AR.10.12.C](ar-10-12-c-acceptance.md) moved the check onto the executed path and verified that an unsupported root field put all 100 operations in Triage without review IDs. |
| MCP and A2A | PASS separately. One unrelated tool or skill stayed private while the expected selector remained reviewable. An unknown output across both schemas blocked both. Exact submission reused each receipt. Separate full and minimal protocol tests covered supplement handling and retry boundaries. |
| Selector removal | PASS at the shared OfferingRecords boundary. An incomplete assessment and empty inventory preserved the correction. A complete replacement archived the removed selector with its removal receipt. Reintroduction did not reactivate it. NOT_RUN for four separate adapter-to-archive journeys. The fixture supplies normalized selectors directly. |

## Verification record

Run from the reactor root using Maven 3.9.11 locally. All nine focused invocations passed with zero skips over two runs. Earlier local concurrent runs hit the existing persistence deadline during filtered Approvals reads. Isolated execution and CI passed without changing the deadline. Carry contention into D/F. Initial test development also corrected the all-private parent state to EXCEPTION_TRIAGE, used the publication index to check absence, and separated immutable Native revisions.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am test '-Dtest=OfferingRecordsTest,RegistryTest#externalOfferingIsolation+nativeOfferingClosure+mixedOfferingQualification' -Dsurefire.failIfNoSpecifiedTests=false
mvn -B -ntp -pl libraries/karabakom-server -am test '-Dtest=RegistryTest#externalProductionPublicationAndDiscovery+protocolNativePublication' -Dsurefire.failIfNoSpecifiedTests=false
# After Maven package with the same server tests and a Surefire report
python3 -B tests/packaging/verify-native-confirmation.py
python3 -B tests/packaging/verify-four-origin-canonical.py
```

Self-review checked the six changed test files against the executed copies, parsed both Python drivers and compared replay IDs. No independent review, final full reactor, live identity provider, Studio or release qualification is claimed.
