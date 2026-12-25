# R2.AI — Optional registration enrichment

25 December 2026 · Accepted with limitations at `e952c4ecec383e81bb59afcc0128ffeed33646e1`. Luna checks deferred by the maintainer · **Production locked**
· [Roadmap](../../ROADMAP.md#r2ai--optional-ai-enrichment-for-the-first-release)
· [Operator instructions](../administrative-ai-providers-api.md#registration-assistance-in-studio)

The maintainer accepted [R2.SDK.4](r2-sdk-4-typescript-consumer.md) with its open checks.
No production activation, external model call, publication or merge was authorized.

## Scope

The production listener keeps the compile-time release gate in AiProvidersHttp.
No request, configuration flag or provider grant can open it. Studio keeps its
existing Local Administrator controls. The isolated test connects AiProviders
directly to the same registry. Automatic assistance starts off. It requires an
eligible HTTPS provider, a verified grant, explicit sharing consent and enabled
usage. HTTP remains available only for the existing isolated tests and diagnostics.

Consent now records whether it was given with the registry connected. Older
records default to locked drafts. A change across this boundary clears sharing
and uses the existing migration audit. A new consent decision is required.
The worker reports its actual installed revision and provider generation through
the existing effective flag. Disabling closes it and invalidates outstanding work.
Missing grants fail the authorization check, including when the file disappears.
No changes to English-3, catalog editions, graph composition, approval authority,
publication, model prompts, matching or Discovery. Assisted confirmation remains locked.

## Targeted evidence on Java 27

Compiled the changed sources directly against the staged Server classes and
dependencies. Used JUnit Platform Console in the Server module. The baseline
AI suite had 27 successes, two aborted cases and one failure.

- AiProvidersTest, AiHttpTest, AiInterruptionTest, AiCustodyTest, AiTransportTest
  and AiDestinationTest had 28 successes and one aborted private gateway test.
  The new optionalAssistance test uses disposable TDB2, synthetic verification
  evidence and no registration traffic. It verifies the listener lock, draft
  invalidation, explicit consent, actual worker installation, disable, stale
  authorization, re-enable, restart and removal of the grant file.
- AiTlsTest.privateAnonymous failed before transport because no private IPv4
  interface was present. AiTlsTest.privateGateway aborted for the same missing
  prerequisite as AiHttpTest.privateGateway. These three baseline limitations
  persist. The updated TLS scenario now uses the worker lifecycle instead of
  binding jobs manually. Its end-to-end execution remains unverified.
- RegistryTest.assistedRegistrationRestart, assistedDependencyChange and
  wrongCertainExternal passed all nine parameterized cases using doubles.
  This covers MCP and A2A restart, dependency changes and plausible incorrect
  high-confidence choices. It does not establish accuracy on unseen services.
- Separate local recovery probe passed. Repeated the first phase of
  optionalAssistance, closed the store, copied and restored it with R2.5
  ColdCopy into private Linux directories and compared digests. With the
  original test custody directories and the external grant removed, the
  restored request stayed enabled but authorization and effective status
  were false. Restoring the file alone did not allow binding.

## Required before release

Repeat the three network cases on a disposable private LAN. Complete
[the integrated gates](../adr/0036-assisted-registration.md#d341k-integrated-qualification-and-release-gates)
including separately authorized provider checks, unseen fixtures, disclosure
and fault tests, resource limits, independent security and semantic review,
all four origins, Studio, full build and final standalone and Compose recovery.
The isolated restore does not qualify key loss, physical failure or a populated
production registry. R3.14 is pending. No full qualification or production PASS.
