# R2.SDK.4 — TypeScript Consumer SDK

25 December 2026 · Accepted with limitations at `8a16f0939f9d9357c61fcb80c2113adb0f3e6474` · [Roadmap](../../ROADMAP.md#r2sdk4--typescript-consumer-sdk) · [Installation and example](../../libraries/karabakom-consumer-typescript/README.md)

The maintainer accepted [R2.SDK.3](r2-sdk-3-python-provider.md) with its outstanding checks. This Node.js preview reads discovery results over REST and MCP and exposes MCP concepts and descriptions. The server owns ranking and authorization. No execution, server changes or AI activation.

## Level 2 targeted checks

- Node 24.24.0 and TypeScript 5.9.3. Strict build and 12 tests passed, including denial after success, timeout, malformed responses, revision changes and limits. Regeneration from the two API contracts matched the committed models byte for byte.
- Packed @karabakom/consumer 0.1.0-dev.1 and installed offline in a clean project with scripts disabled. No runtime dependencies. The example compiled in strict NodeNext mode with the standard ES2022 target libraries. An ES2022-only library list lacks console declarations. Use the project library settings or Node typings.
- Local tarball SHA-256 `b3eb81ffe6aad9a8891a9ec9b9cb40ff9be7950081556f0748e9a49bb54308df`.
- Ran [the packaged HTTPS probe](../../tests/packaging/verify-typescript-consumer.py) against the Java 27 server using four Native providers. Catalog and limited identities matched the server REST projection over both transports, including ordering, revisions and binding visibility. Registration, expiry of the last lease, return, operational and directional schema filters, concepts, description and restrictions passed.

## Outstanding before release

The live fixture starts with a published snapshot. Verify mixed receipts, pending and Triage entries, unpublished replacements, supersession, withdrawal, denied catalog grants and positive schema combinations with empty, absent and unknown evidence across Native, OpenAPI, MCP and A2A. Repeat on Node 22 and final artifacts. Independent review and full release qualification remain open. No npm publication, merge or release.
