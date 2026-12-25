# R2.SDK.3 — Python Provider SDK

25 December 2026 · Accepted with limitations at `e6599fd3` · [Roadmap](../../ROADMAP.md#r2sdk3--python-provider-sdk) · [Installation and example](../../libraries/karabakom-provider-python/README.md)

The maintainer accepted [R2.SDK.2](r2-sdk-2-java-consumer.md) with its outstanding checks. This increment adds a Python provider client for explicit startup submission, receipt retention and separately managed runtime presence. It changes no server semantics, grants or production configuration. The approved [optional AI release scope](../../ROADMAP.md#r2ai--optional-ai-enrichment-for-the-first-release) is recorded separately. No AI provider was activated.

## Targeted evidence

- Built and installed karabakom-provider 0.1.0.dev1 in an isolated Python 3.12 environment. The wheel contains typing metadata, LICENSE and NOTICE, with no runtime dependencies. The example command line loaded and all 12 unit tests passed.
- Ran the [packaged HTTPS check](../../tests/packaging/verify-python-provider.py) using the installed wheel and disposable Java 27 Server with OAuth and a private test CA. Initial runs exposed missing fixture resource ownership and assessment grants. Configured the dedicated fixture with exact resources and separate assessor and uniqueness roles. The default consumer fixture keeps its original permissions.
- Native, OpenAPI, MCP and A2A supplied documents returned the original UUID on exact replay and distinct receipts for new attempts. Altered Native bytes under the same key returned 409. An unauthorized resource returned 403. MCP and A2A supplement replays and new attempts with identical evidence returned the same state. The client does not decide evidence equivalence.
- A separate authorized runtime identity advertised an existing published revision. Repeated registration preserved its generation. Automatic heartbeats kept it available beyond the original seven-second lifetime. Removal while the context was active triggered re-registration. Exiting removed the renewed generation, a subsequent registration obtained a new one and a stale heartbeat was rejected. This does not establish publication of the newly submitted documents.
- Checked the Java onboarding example for exact delivery and updated both guides. Reviewed changed paths and patch whitespace. No new Python token issuer or background semantic polling was added.

## Outstanding before release

Live server acquisition with administrator-pinned destinations was exercised only at the request-construction boundary in this SDK. Verify remote acquisition, persisted evidence cardinality and conflicting supplement remediation, full provider restart with durable application records, multi-replica failures, minimum Python 3.11, independent review and R3 end-to-end release artifacts. Prior checks including Maven remain open. No PyPI publication, merge or release.
