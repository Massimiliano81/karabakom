# R2.SDK.1 — Python Consumer SDK

25 December 2026 · Accepted with limitations at `530c147c80ce9c15a1de0e31f56f82528ea7f145`. All outstanding checks remain required. · [Roadmap](../../ROADMAP.md#r2sdk1--python-consumer-sdk) · [Installation and example](../../libraries/karabakom-consumer-python/README.md)

The maintainer accepted [R2.5](r2-5-cold-recovery.md) with its outstanding checks. This development package searches through authenticated REST or MCP. Machine clients use MCP for concepts and descriptions because the corresponding REST routes are reserved for local administration. A separate token is needed for each audience. Capability identity comes from the authorized candidate. Only offering, binding and contract revisions support direct description.

## Targeted evidence

- Built and installed `karabakom_consumer-0.1.0.dev1-py3-none-any.whl` in a fresh Python 3.12.16 environment. The wheel includes LICENSE, NOTICE and the typing marker. It declares no runtime dependencies. Eleven unit tests passed against the installed package. The generated models matched regeneration from both server contracts.
- Ran [the integration check](../../tests/packaging/verify-python-consumer.py) against the Java 27 packaged server with disposable HTTPS trust, a test OAuth issuer and four Native providers. The harness uses its own test dependencies and the installed SDK. Two consumers saw four and three conditional results respectively. REST and MCP groups matched the independent REST response including ordering, exact offering and binding revisions, availability, snapshot and redactions.
- Verified that default operational search initially returned no candidates, registration exposed the exact live revision, expiry of the last lease hid it with includeUnavailable false, and a fresh instance restored it. The fixture uses seven-second leases.
- Compared omitted and false schema requirements and tested each direction and both on this catalog without qualifying structured schemas. Checked concept lookup, a compatible result and the three supported description kinds. A hidden binding returned RESOURCE_NOT_AVAILABLE.
- A first run hit RATE_LIMITED. The SDK surfaced it. The test now waits for the next shared admission window without retrying in the client. A failed search never broadens access or returns a cached result. No provider invocation, server change, new matching logic or extra grant was introduced.

## Before release

Repeat the mixed receipt scenario with pending and Triage entries, unpublished replacements, supersession and withdrawal under two scopes. Cover denied catalog access on the live server and positive directional cases across Native, OpenAPI, MCP and A2A including declared empty, missing and unknown schema evidence. The Native catalog is a published snapshot fixture and does not prove these governance transitions. Test the Python 3.11 minimum, review independently and repeat against release artifacts in R3. No PyPI publication, release or merge.
