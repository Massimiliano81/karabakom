# Register a service and find a live sensor

Run a disposable example on your computer, then adapt it to your application.
You need no AI model, existing account or running Karabakom installation for the demo.

## Run the demo

From the repository root, use a JDK 27 with JAVA_HOME set, Maven, Python 3.11+
and an activated virtual environment. If the reactor has already produced the
Server, Java Provider SDK and ontology packages at this revision, skip the first command.

```sh
mvn -B package -DskipTests
python -m pip install cryptography jsonschema ./libraries/karabakom-provider-python ./libraries/karabakom-consumer-python
python tests/packaging/verify-integration-examples.py
```

The [demo](../../tests/packaging/verify-integration-examples.py) starts a temporary
HTTPS server and local test issuer. It uses synthetic data, creates short-lived
identities and deletes its temporary installation on exit. The example domains
in the documents identify services. The demo never calls those services.

1. One authorized test provider submits four descriptions in different formats.
   Each submission runs twice. Look for `accepted and replayed once` for each
   format. Both deliveries must return the same registration ID.
2. A separate application advertises a previously published temperature sensor.
   A reader searches before startup, during operation and after shutdown.
   The conditional count should change from **0 to 1 to 0**.
3. Look for `Check requirements urn:fixture:factory:panel:Offer1 ACTIVE`.
   The sensor is online. A capability-only search leaves contract compatibility
   open. No business operation runs.

Why two examples? A receipt means Karabakom received the description. Review
and publication come next. The sensor lets you try discovery immediately
without skipping review or waiting for the new descriptions to be published.

## Use your own installation

Follow [first local start](../../docs/platform-deployment.md#first-local-start)
for Docker, TLS and the one-time Local Administrator secret. Administration
mode alone cannot run these examples. Follow [bootstrap and identity setup](../../docs/platform-deployment.md#local-administrator-bootstrap-r11c-implementation)
to configure the issuer, audience, public signing keys and permissions.
See [example policy](../../config/security.example.yaml) and [direct HTTPS](../../docs/platform-deployment.md#direct-https).

Ask your administrator for the HTTPS origin without a path (`KB_ORIGIN`),
installed composition digest (`KB_COMPOSITION`) and, for private TLS, a trusted
PEM bundle (`KB_CA_FILE`). Have the application supply a short-lived access
token privately in `KB_TOKEN`. Use separate provider, runtime and reader identities.
Keep credentials out of commands, receipts and source files.

### 1. Submit at startup

Pick the format your application already produces. The commands below use the
demo files and require matching source identities, resource assignments and
grants. Replace them with your own approved values outside the demo.

| Format | Example | What to keep |
| --- | --- | --- |
| Native | [Application and revision](native.nq) | Original registration N-Quads including the named assertions graph |
| OpenAPI | [POST /work](openapi.json) and [source](openapi-source.json) | OpenAPI 3.1.1 document with operation ID and request and response schemas |
| MCP | [Tool catalog](mcp.json) and [source](mcp-source.json) | Discovery and tool page responses as strings. Input schema is required. Output schema is optional. |
| A2A | [Agent card](a2a.json) and [source](a2a-source.json) | Skill identity and description. Both skill schemas are optional and absent here. |

Keep missing evidence distinct from an explicitly empty schema or an unknown
shape. Never invent fields to pass a filter. The examples send saved documents
directly. The installation pins the source identity and adapter in advance.
The demo uses registration submission and read permissions plus integration
read and write for technical sources.

Run from the repository root in a private POSIX shell. Move the temporary receipts to protected durable storage. Use a fresh
receipt path each time. The UUIDs below are illustrative. Generate and save
your own attempt UUID before first delivery of a technical document.

```sh
P=libraries/karabakom-provider-python/example.py
D=examples/integration
R=$(mktemp -d) || exit 1
echo "Private receipts in $R"
python "$P" native "$D/native.nq" native-1 "$R/native.receipt"
python "$P" openapi "$D/openapi.json" openapi-1 "$R/openapi.receipt" --source "$D/openapi-source.json" --revision 1 --attempt b1f84cb3-269a-4938-803b-03d324f080cc
python "$P" mcp "$D/mcp.json" mcp-1 "$R/mcp.receipt" --source "$D/mcp-source.json" --revision 2026-07-28 --attempt a29ca03e-ee8d-4c87-8403-7a834615b48e
python "$P" a2a "$D/a2a.json" a2a-1 "$R/a2a.receipt" --source "$D/a2a-source.json" --revision 7 --attempt a5b324bd-7a54-4926-b352-95a56afca376
```

Persist the key, original bytes, composition, identity and any source, revision
and attempt ID **before** sending. Share this record between replicas.
After an uncertain delivery, reuse all of them and choose a new receipt file.
A fresh registration uses a new key and, where applicable, a new attempt UUID.
Preserve each receipt privately outside version control.

### 2. Wait for publication

Karabakom checks the submission. An authorized reviewer can inspect incomplete
items in Triage and confirm a complete proposal under the configured policy.
The application keeps serving its existing published revisions. It does not
poll for semantic decisions. Only change and resubmit a declaration when a
reviewer [requests a correction](../../docs/registration-api.md#offering-triage-commands).
For optional MCP or A2A evidence see [supplements and retry rules](../../libraries/karabakom-provider-python/README.md#api-and-compatibility).

### 3. Advertise a published instance

Use the runtime identity with register, heartbeat and deregister permissions.
Replace the demo identifiers with exact published revisions. Give each running
replica a unique instance name. Leave this command running while you search.

```sh
python libraries/karabakom-provider-python/example.py online example-panel urn:fixture:factory:panel:1 --offering urn:fixture:factory:panel:Offer1 --binding urn:fixture:factory:panel:Binding1
```

### 4. Search from a second terminal

Set the same composition and CA, the exact MCP resource URL in `KB_MCP_URL`
and a **reader** token for that resource with discovery:read and describe:read.
Replace the temperature identifier with a capability visible to that reader.

```sh
KB_CAPABILITY=urn:fixture:factory:temperature python libraries/karabakom-consumer-python/example.py
```

Press Ctrl+C in the runtime terminal and repeat the search. Other live replicas
can still appear. For stricter searches set requireInputSchema or
requireOutputSchema independently in the [Python search request](../../libraries/karabakom-consumer-python/README.md).
Omitting either option has the same effect as false.

## When something goes wrong

| Symptom | Next check |
| --- | --- |
| Certificate rejected | Verify the hostname and trusted CA. Keep TLS verification on. |
| 401 or 403 | Check token lifetime and audience, then role, scopes and resource assignments. |
| 409 on retry | Compare the stored attempt with the original bytes. Recover the exact request before retrying. |
| Receipt but no match | Check publication, the reader's access, exact capability and active instance. |
| 422 on startup | Check the published asset, offering, binding and composition with the administrator. |
| 429 or 503 | Respect server backoff. Preserve the same attempt if delivery is uncertain. |

## Other clients and operations

- [Java registration](../../docs/provider-sdk.md) and [Java discovery](../../libraries/karabakom-consumer-sdk/README.md)
- [TypeScript discovery](../../libraries/karabakom-consumer-typescript/README.md) for Node.js
- [Health](../../docs/platform-deployment.md#server-health), [logs](../../docs/platform-deployment.md#application-logs) and [backup and recovery](../../docs/platform-deployment.md#cold-backup-and-isolated-restore)
