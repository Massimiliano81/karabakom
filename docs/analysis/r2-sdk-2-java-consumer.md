# R2.SDK.2 — Java Consumer SDK

25 December 2026 · Accepted with limitations at `05c8dacf130ede63c69ab19214bc5995bcb88863`. All outstanding checks remain required. · [Roadmap](../../ROADMAP.md#r2sdk2--java-consumer-sdk) · [Installation and example](../../libraries/karabakom-consumer-sdk/README.md)

The maintainer accepted [R2.SDK.1](r2-sdk-1-python-consumer.md) with its outstanding checks. This Java 27 client uses the existing public v1 contracts, MCP 2026-07-28 and Gson 2.15.0. No server, provider lifecycle or authorization changes. It never invokes a provider. The SDK requires tokens from the application and keeps REST and MCP audiences separate.

## Level 2 targeted checks

- Compiled with javac 27 and built a local snapshot with jar and the repository notices. Compiled the consumer example independently. jdeps reported java.base, java.net.http and Gson. Reproduced the generated records from the published contracts. All eight JUnit checks passed using the standalone console.
- Ran [the external Java probe](../../tests/packaging/verify-java-consumer.py) with the SDK JAR and Gson only, and reran [the installed Python wheel](../../tests/packaging/verify-python-consumer.py) using the [same assertions](../../tests/packaging/consumer_scenarios.py) in separate disposable deployments. Each used the packaged Java Server, HTTPS, a local test issuer and four Native providers.
- Two identities saw four and three conditional results respectively. All result groups, offering and binding revisions, ordering, snapshot and redactions matched the independent REST response for each identity. Verified default operational search, live registration, loss of the final lease, explicit false and fresh registration. Catalog searches preserved the independent input and output schema filters, including false and both true, on a fixture without qualifying declarations.
- Checked concept lookup, a compatible result, descriptions of the exact offering, contract and binding, and RESOURCE_NOT_AVAILABLE for a hidden revision. The test waits for the shared admission window. A 4 MiB client response bound, strict decoding, no redirects and no implicit catalog retry protect the caller.
- The packaging inventory check verified 27 project JARs, 245 ontology sources, 60 pinned runtime dependencies and the staged 83 JARs and 110 notices. This used existing packaged dependencies and the directly built consumer. The SDK remains outside the Server runtime.

## Outstanding before release

The reactor could not resolve the MCP BOM through the unavailable proxy. The module-only Maven retry could not resolve Maven Central for the resources plugin. Repeat the Maven build, installation and clean consumer checks with dependencies available. No Maven publication or full reactor PASS is claimed.

The published snapshot fixture does not establish mixed receipt governance. Repeat pending, Triage, unpublished replacement, supersession, withdrawal, denied catalog access and positive directional cases with empty, absent and unknown schema evidence across the supported origins. Independent review, final artifact checks and prior release gates remain open. No merge or release.
