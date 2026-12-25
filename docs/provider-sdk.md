# Java Provider SDK

For a runnable four-format walkthrough with a separate discovery client, see the [integration examples](../examples/integration/README.md). The Java example below focuses on Native registration.

An enterprise application can submit a description at an explicit point in its startup and inspect its receipt later. Use Temurin 27. The SDK runs in the provider JVM and contacts two configured HTTPS services, the external token issuer and the Karabakom registration listener.

```xml
<dependency>
    <groupId>org.karabakom</groupId>
    <artifactId>karabakom-provider-sdk</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

For a local Maven consumer, install the parent and SDK with `mvn -o -B -pl libraries/karabakom-provider-sdk -am install` from the reactor. The SDK uses the standard Java HTTP and TLS clients, the shared karabakom-duration validator, Gson 2.15.0 and its Maven dependency error_prone_annotations 2.50.0. Providers can run without any Karabakom server library, Jena, TDB2 or ontology distribution.

## Provision a provider

The administrator provisions the external machine client, assigns the resource-server audience and grants the required token scopes. In Karabakom the administrator maps that issuer's client ID to an explicitly enabled local provider, grants each needed permission, sets allowed resource namespaces and assigns exact stable and revision IRIs to their owner. Signed scopes and local grants both apply. The customer manages the signing keys, resource-server verifier and TLS trust stores. [Security configuration](provider-security.md) · [Listener deployment](platform-deployment.md)

| Operation | Required grant |
| --- | --- |
| Submit or replay | `registration:submit` |
| Inspect a receipt | `registration:read` and matching receipt ownership |
| Read context | `registration:context:read` |

## Configure and connect

Pass a trusted HTTPS origin and the administrator-supplied 64-character lowercase composition digest to `ProviderConfiguration`. Its full constructor accepts connect, request and operation timeouts and a total attempt limit of 1–8. The shorter constructor uses 5 seconds, 30 seconds, 2 minutes and 3 attempts. Use an application-managed JVM trust store containing the issuing CA for each trusted endpoint. The SDK requires hostname verification and declines redirects. Only the application supplies endpoint addresses.

`ClientCredentials` takes the trusted HTTPS token endpoint, client ID, explicit scope list and a supplier of a fresh secret character array. The SDK form-encodes the credentials for HTTP Basic and sends a form-encoded Client Credentials grant. Configure the issuer's audience selection outside the SDK. It must support this profile and return a JSON Bearer response. A positive integral `expires_in` enables caching one token for up to an hour. Renewal starts 10% before expiration, up to 30 seconds early. Concurrent callers share the acquisition. Without an expiry each call obtains a fresh credential. A supplier can retrieve its secret from a vault or a deployment environment.

For enterprise token infrastructure pass an `AccessTokenProvider` to `ProviderClient`. Its arguments are the previously rejected token (normally null) and the remaining operation budget. Honor interruption and that budget. An external supplier owns its credential lifecycle. Close the provider client first, then any application-owned token source. Calling a constructor or authoring a description performs no network operation. Secure process memory, environment, JVM diagnostics and TLS trust configuration. A bearer credential can be replayed by a party that obtains it during its lifetime. Avoid HTTP header tracing and heap dumps containing credentials.

## Author and prepare

`SemanticDescriptionBuilder` is a single-threaded writer for the native instance vocabulary. Supply module/local-name keys to `type`, `link` and `literal`. Use `label` for language-tagged descriptions. Each call specifies the assertions or governance graph. Construct stable resources and immutable revision IRIs explicitly. The exact IRI of a contract, schema, binding or offering revision is the pin. Define a changed revision under a separately assigned IRI and describe succession explicitly. An operator controls publication of the successor.

The packaged authoring example builds an application and, optionally, a provider role, capability, offering, contract and output. REST, MCP and A2A share the same interface operation, protocol and revision links. A protocol IRI in RDF is descriptive. Keep telemetry and credential material outside the document. For release citations use verified identifiers and release metadata supplied by your selected installation. Use an explicit local designation for a vocabulary gap. [Compilable authoring and bootstrap example](../examples/provider-sdk/RegisterProvider.java)

`prepare(composition,key)` freezes the writer's N-Quads. For an application-owned document use `new PreparedRegistration(composition,key,bytes)`. The SDK accepts absolute named IRIs, quoted literals, explicit graph roles and one quad per line. The authoring API uses ASCII URI spellings and selected XSD lexical forms. The server verifies all metamodel, shape, reference, revision and ownership rules, including restrictions on review evidence. Admission limits include 131072 UTF-8 bytes, 512 quad occurrences, 8192 UTF-16 units per line and 16 SemanticReference instances. [Full admission rules](registration-api.md)

## Submit, inspect and recover

Call `client.bootstrap(prepared,true)` for a context read followed by submission. `context()` exposes version, composition, entry points, release coordinates, media type, limits and description. The client checks version, media type and exact composition without fetching ontology IRIs. An installation may grant submit independently of context inspection. In that case explicitly use `client.submit(prepared)` with the administrator-pinned composition.

Persist the application identity, destination origin, version, composition, idempotency key, digest, fingerprint and original bytes together **before sending**. Keep the durable registration ID after receipt. On restart select the same origin and machine identity, require version 1, reconstruct the envelope from those exact bytes and compare its digest and fingerprint to the saved values. Store application data with appropriate access controls. Credentials are separate. Whitespace edits change the fingerprint. Concurrent matching replays converge on one receipt, while changing the bytes under an existing key raises an idempotency conflict.

Automatic retries share the frozen envelope and a monotonic operation deadline. The client backs off after transport failures and transient 429/502/503/504 responses, honors applicable Retry-After delays within budget and handles STALE_SNAPSHOT from admission. It permits one 401 renewal within the attempt budget. Use `ProviderException.status()` and `code()` to distinguish authorization, composition, ownership, idempotency and capacity failures. A 507 INBOX_CAPACITY calls for operator action. Existing matching receipts remain replayable with current authorization. An ambiguous timeout leaves the application free to replay the same envelope later. Startup fail-fast or deferred onboarding is an explicit application decision.

HTTP 202 and matching HTTP 200 submissions return the same durable registration identity. Retained Native bindings are automatically validated and privately qualified; their receipts expose `PRIVATE_QUALIFICATION` for both Pending Confirmation and Exception Triage. `client.status(receipt.registrationId())` projects the same private state to the owning provider without exposing candidate meanings or diagnostics. Other registrations retain their existing workflow status. Independent business confirmation and publication are not available through the provider client. A receipt carries no runtime availability or invocation authority. [Publication workflow](semantic-registry.md)

An authenticated exact Native replay recovers the retained receipt and recorded state without running the current semantic qualifier. This supports older installations whose policy predates the application assessor. It does not certify current semantic validity or make an offering eligible for publication or Discovery. New qualification and publication still require the current explicitly configured assessor, independent reviewer and publisher grants. An operator must add those grants deliberately during an upgrade; replay does not migrate or expand historical policy.

### Native delivery example

Reuse the prepared object for an uncertain delivery. Reconstruct the same envelope from durable storage after a restart. In this example the second call demonstrates a retry even though the first response arrived.

```java
var prepared = new PreparedRegistration(composition, savedKey, originalBytes);
var original = client.submit(prepared);
var retry = client.submit(prepared);
if (!original.registrationId().equals(retry.registrationId()))
    throw new IllegalStateException("Registration identity changed");
```

A deliberate fresh submission uses a separately saved key and has an independent receipt if accepted. Never invent a new key to mask `IDEMPOTENCY_CONFLICT`. Reconcile the original bytes and key first. Only submit changed declarations through governed intake. For Python, including technical origins and supplement attempt UUIDs, see the [provider guide](../libraries/karabakom-provider-python/README.md).

## Inspect offering results

This section documents optional Java inspection methods for existing clients. The application can finish startup after registration without reading individual outcomes. Karabakom handles semantic qualification and Triage. Only an explicit request for resubmission asks the provider team to correct the affected declaration and submit a new revision. A Triage entry alone requires no change.

For optional inspection with the original submission identity, call `client.offerings(receipt.registrationId())`. Each page holds up to 25 recorded assessments. The parent receipt can contain both ACCEPTANCE and TRIAGE outcomes. ACCEPTANCE indicates readiness for review. A reused evaluation can still require Triage. Use a returned child `reviewId` to check that review workflow separately.

```java
var page = client.offerings(receipt.registrationId());
while (true) {
    for (var item : page.items()) {
        if (item.reviewId() != null) {
            var review = client.status(item.reviewId());
            // Inspect review.status() under the same provider identity.
        }
    }
    if (page.nextOffset() == null) break;
    page = client.nextOfferings(page);
}
```

A 409 REFRESH_REQUIRED invalidates the traversal. Discard its accumulated rows and restart from the original receipt. A 404 can mean that the receipt has no offering view or is outside the caller's scope. Acquired sources also require integration read access.

Use `client.remediation(page, item.offeringId())` on a member of its original page to read a request for changes. A row in Triage may have no request (404). Keep the operator's reason private. WAITING_FOR_RESUBMISSION remains open across an unchanged retry. RESUBMITTED identifies a successor receipt whose own outcome needs inspection. This call performs no automatic polling or resubmission. See [offering receipt pages](registration-api.md#offering-receipt-pages).

## Execute the examples

From the repository root with Temurin 27 selected, run the complete reactor and then the packaged checks.

```powershell
mvn -o -B clean verify
python tests/packaging/verify-native-confirmation.py
python tests/packaging/verify-four-origin-canonical.py
```

These checks cover independent confirmation and canonical registration across the four origins.
The default `verify.py` rehearsal and its `--sdk-native-only` mode include historical admission assumptions.
Keep them for SDK replay and migration analysis. Use the current checks above for publication evidence.

The historical command `python tests/packaging/verify.py --sdk-native-only` runs native onboarding, restricted automatic approval, separate operator publication and historical inspection. The historical harnesses generate disposable TLS material, local token responses and scoped synthetic provider grants.

To author a synthetic native description offline, choose a new output file and the exact installation composition. Pass `false` for the four-statement application or `true` for the richer offering. The administrator must assign the resource IRIs under `urn:fixture:native:` before submission.

```powershell
java -cp $env:SDK_CLASSPATH examples/provider-sdk/RegisterProvider.java --write-native native true $env:COMPOSITION $env:DESCRIPTION_FILE
```

For an independently provisioned application, set `PROVIDER_TOKEN_ENDPOINT`, `PROVIDER_CLIENT_ID` and externally supplied `PROVIDER_CLIENT_SECRET`. Alternatively leave the endpoint unset and supply `PROVIDER_ACCESS_TOKEN` through the process environment for the external-token example. Set `SDK_CLASSPATH` to the SDK and its Maven runtime dependencies. Set `REGISTRATION_ORIGIN`, `COMPOSITION`, `PREPARED_KEY`, `DESCRIPTION_FILE` and `PROVIDER_ID` to your own installation values. The shared consumer prints the receipt ID and observed state.

```powershell
java -cp $env:SDK_CLASSPATH examples/provider-sdk/RegisterProvider.java $env:REGISTRATION_ORIGIN $env:COMPOSITION $env:PREPARED_KEY $env:DESCRIPTION_FILE $env:PROVIDER_ID
```

| Rehearsal | Application description and observation |
| --- | --- |
| Native | Explicit application and first revision. A separate richer application offers a pinned contract and output. |
| Banking | Synthetic loan identifier and principal, a local loan-currency designation and temporal basis. Three packets retain FIBO and banking functional references, exact contract and binding revisions, and REST/MCP/A2A protocol values. |
| Insurance | Policy, coverage, claim status and undertaking descriptions use the selected references and enterprise-local designations from the insurance fixtures. |
| Manufacturing | Machine identity, temperature, hourly observations, batches and supply-chain descriptions retain the accepted observation grain and temporal semantics. |
| Combined | Separate insurance and manufacturing machine clients submit independent packets to the same installation. |
| Fourth provider | Three providers publish first. A fourth uses the same client. The existing provider-slots query reads the previous and current snapshots. |

The packaging controller prepares sector N-Quads from the accepted fixture files before launching the consumer. Domain knowledge belongs to the provider description and the installation. TDB2 retains its single-owner limit, all retained receipts consume inbox capacity, and withdrawal requires a separately stored offering revision. SHACL focus-node coverage is unmeasured. Production deployment needs customer-specific qualification. For already published resources, create a `ProviderClient.Instance` with exact revision pins, call `registerInstance`, retain the lease and call `heartbeat` at the recommended interval. Call `deregister` before closing the client. The application owns the renewal loop. [Runtime lease contract](runtime-registry.md)

## Declaring an observation window

Call `builder.aggregationDuration(schemaRevision, "PT60M")` while authoring a Data schema for native edition 0.2.0-SNAPSHOT. The builder emits the original lexical form as an XSD dayTimeDuration. Package the dependency-free `karabakom-duration` JAR alongside the SDK and Gson. A different duration requires an immutable successor schema revision.
