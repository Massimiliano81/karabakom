# R2 — Integration examples and documentation

25 December 2026 · Accepted with limitations at `6533b81c3f71e8d6d9111dfdea94f0b887c1c3b8` · [Walkthrough](../../examples/integration/README.md) · [Roadmap](../../ROADMAP.md#r2--integration-examples-and-documentation)

R2.AI was accepted with limitations. Luna remains deferred. No AI activation,
server changes, policy changes or package publication in this increment.

## Level 2 evidence

Ran `python tests/packaging/verify-integration-examples.py` on Java 27 and
Python 3.12 with the staged Server, test issuer, temporary CA, installation
and both local Python wheels at 0.1.0.dev1. The virtual environment inherited
system packages for the harness. The run exercised the public example scripts
as separate processes. The sources match the installation pins byte for byte.

- All 12 provider and 11 consumer unit tests passed. Checked four command syntaxes and 24 local links in the walkthrough and report.
- Native N-Quads, OpenAPI, MCP and A2A each yielded a receipt. Redelivering
  the same saved request recovered the same UUID with the replay flag.
- A separate runtime identity advertised one published sensor. The MCP reader
  observed zero, one and zero conditional candidates before, during and after
  the session. The active offering was urn:fixture:factory:panel:Offer1.
- The [driver](../../tests/packaging/verify-integration-examples.py) reuses the
  existing SDK fixture. No personal token, external provider or live tenant
  was used. The scenario tests supplied documents and operational discovery.
  It does not publish the four new submissions or invoke a business service.

## Remaining work

Repeat from a clean build and release artifacts. Check the operator walkthrough
with independent users, remote acquisition, actual human review through
publication, resolution of mixed registrations and client interoperability.
The dedicated setup and persistence commands replace obsolete default Native
instructions in domain guides. Those domain suites were not rerun here.
Prior release gates, independent review and the separate demo remain open.
