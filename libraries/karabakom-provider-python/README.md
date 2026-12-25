# Karabakom Python Provider SDK

Register an application at startup and maintain its presence while it serves already published capabilities. Python 3.11 or later with standard TLS support. No runtime dependencies. Development preview for registration v1 and the runtime registry. No PyPI release.

## Quickstart

Run `python -m pip install .` here or install the locally built wheel in a clean environment. Supply `KB_ORIGIN` as the installation HTTPS origin without a path and `KB_COMPOSITION` as the installed composition digest. Provide a short-lived access token privately in `KB_TOKEN` for the example. For a private CA set `KB_CA_FILE` to an approved PEM bundle. The installation administrator assigns the provider, identities, resources, sources and grants in advance.

For Native registration, call the following in the application's startup hook. Save the original UTF-8 registration N-Quads, durable key, provider, origin and composition **before** sending. Use a protected storage location shared between replicas.

```python
import os
from pathlib import Path
from karabakom_provider import Client, ProviderError

client = Client(os.environ["KB_ORIGIN"], os.environ["KB_COMPOSITION"],
                lambda: os.environ["KB_TOKEN"], ca_file=os.getenv("KB_CA_FILE"))
try:
    receipt = client.native("application-v1", Path("asset.nq").read_bytes())
except ProviderError as error:
    print(error.status, error.code)
    raise
```

[example.py](example.py) writes a receipt to a fresh private file. Run `python example.py native asset.nq application-v1 receipt.json` with your own authorized document. Save each distinct receipt. If delivery was uncertain, rerun with the original key and bytes and a fresh output filename. Do not poll for semantic decisions. Karabakom handles review and Triage. A receipt alone grants no permission to advertise revisions. Change and resubmit a declaration when an authorized reviewer explicitly requests it.

For OpenAPI, MCP and A2A, see the [runnable examples](../../examples/integration/README.md#1-submit-at-startup). Each technical command takes a saved source, revision and attempt UUID alongside the document, key and receipt path.

## Published services

Use exact published asset, offering and binding revision identifiers. Assign a unique instance ID to each concurrently running replica. The serving application's own lifecycle controls this block.

```python
from karabakom_provider import Instance

instance = Instance("replica-1", "urn:fixture:one:app1",
                    ("urn:fixture:one:offer1",), ("urn:fixture:one:binding1",))
with client.online(instance) as session:
    while application.running:
        session.check()
        application.serve_one_tick()
```

To exercise the lifecycle with already published resources, run `python example.py online replica-1 ASSET_IRI --offering OFFERING_IRI --binding BINDING_IRI` and stop with Ctrl+C. Replace the illustrative identifiers. No automatic server-side invocation occurs.

## API and compatibility

- `Client(origin, composition, token, *, ca_file=None, timeout=10, attempts=2)` takes an installation-audience bearer token without its prefix or a zero-argument supplier. A production supplier must refresh credentials, preserve the identity, be thread-safe and return promptly. The SDK calls it on each attempt. Timeout is in seconds per socket operation. The one to three attempts apply only to transport failures and timeouts. Choose a budget shorter than the lease. The SDK checks TLS and never follows redirects.
- `native(key, document)` takes registration v1 N-Quads bytes up to 131072 bytes and a key of 1–96 ASCII letters, digits, underscores or hyphens. Requires `registration:submit`.
- `technical(origin, source, key, attempt, revision, document=None)` accepts `openapi`, `mcp` or `a2a`. Supply the exact installed ContractSource dictionary, a durable key, saved UUID and technical revision. Pass the original document bytes (up to 65536) for supplied-document intake. Omit the document only for administrator-configured server acquisition. Never pass a destination or credentials in the registration. Requires submission and integration read/write grants.
- `Receipt` includes registration_id, status, provider, composition, digest, received, location and replayed. A matching HTTP 200 retry recovers the original HTTP 202 registration identity. Status may evolve. A deliberate fresh intake uses a new key and, for technical documents, a new attempt UUID. Keep its separate receipt. Never change bytes or revision under a reused identity. A 409 IDEMPOTENCY_CONFLICT or ATTEMPT_USED requires reconciling the persisted attempt, not an automatic new submission.
- `supplement(origin, registration, skill_id, attempt, document)` accepts MCP tool or A2A skill evidence under the original UUID, exact tool or skill name and a separately saved attempt UUID. Supply authorized original evidence bytes before the decision closes. Returns the server state. Identical authorized evidence contributes once. Changed assertions require governed fresh intake. Never use a supplement to overwrite a decision.
- `register(instance)`, `heartbeat(lease)` and `deregister(lease)` require the corresponding runtime:register, runtime:heartbeat and runtime:deregister grants. Keep the generation private and in memory. Use the same client. Manual callers schedule renewals. Repeating an active registration recovers the generation without extending the lease.
- `online(instance)` registers immediately, renews on a background thread at the server interval, and attempts deregistration on exit. Only NOT_FOUND and EXPIRED_LEASE during renewal trigger automatic runtime re-registration. A stale generation stops renewal. No semantic registration is repeated. Call `session.check()` regularly to surface failures. The host owns recovery after exhausted retries. On abrupt termination the server expires the lease. Deregistration does not withdraw the catalog entry.
- Handle `ProviderError.code` and `status`. Check credentials for 401, provider assignments and grants for 403, exact published revisions for 422 and service capacity for 429 or 503. A missing status indicates no usable HTTP response. Never log tokens, lease generations, private documents or raw responses.

## Development

Build with `python -m pip wheel . --no-deps -w dist`. Install the wheel, then run `python -m unittest discover -s tests`. From the repository root with Java 27, packaged Server, Java provider fixtures and test prerequisites, run `python tests/packaging/verify-python-provider.py`. Java is required only by the test server and fixture preparation.
