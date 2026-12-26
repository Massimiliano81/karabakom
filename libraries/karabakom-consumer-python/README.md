# Karabakom Consumer for Python

Read authorized service descriptions and contracts from Karabakom. The client never invokes providers. Requires Python 3.11+ with standard TLS support. No runtime dependencies. Development preview for v1 Discovery and Exploration and Karabakom MCP 2026-07-28. No PyPI release.

## Agent discovery (AG.1–AG.3)

Install the optional integration from this directory with `python -m pip install ".[openai]"`.
The base package remains dependency-free. Use a confidential consumer registered with the
issuer and granted `discovery:read` on the intended resources in Karabakom.

```python
import os
from agents import Agent
from karabakom_consumer import Karabakom

kb = Karabakom(os.environ["KB_URL"], os.environ["KB_CLIENT_ID"],
               os.environ["KB_CLIENT_SECRET"], issuer=os.getenv("KB_ISSUER"))
agent = Agent(name="Discovery", tools=kb.tools(),
              instructions="Explore meanings first, then discover live services. Never invent results.")
```

The client reads the public index and authentication configuration before obtaining a token.
Set `KB_ISSUER` to the exact trusted HTTPS issuer including realm when it differs from
the REST origin. Without it only a same-origin issuer is accepted. OIDC metadata must
advertise the same issuer and a token endpoint beneath it. The issuer must support
client credentials with client_secret_basic and issue a Bearer access token with
positive integer expires_in for the configured REST audience. The client caches it
in memory and renews before expiry on demand. Failed calls are not replayed.

Create tools per conversation. `explore` pages authorized meanings and `discover`
searches by one exact output and optional inputs. The model handles language and
ambiguity. The server evaluates compatibility. No tool invokes providers.
To enable `describe`, pass `mcp=` with the independently trusted MCP URL. It must
match bootstrap exactly. This requires an issuer supporting the resource parameter,
a dedicated JWT audience equal to that URL and discovery:read plus describe:read.
For separate provisioning pass a Client with its own token supplier instead.
Only compatible or conditional contract references from the session are eligible.
Parameter references require matching composition and snapshot.

### Run the Luna example

Supply KB_URL (HTTPS origin), KB_CLIENT_ID and KB_CLIENT_SECRET privately, plus
KB_ISSUER when appropriate. KB_CA_FILE optionally selects a trusted PEM bundle.
Set LUNA_URL to the Chat Completions base URL including /v1 and LUNA_MODEL to a
tool-capable model ID. LUNA_KEY is optional over HTTPS. For an isolated, trusted
keyless HTTP deployment explicitly set LUNA_ALLOW_HTTP=1. The question and
visible catalog metadata reach the model in cleartext over HTTP. Use synthetic data.
Optional KB_MCP_URL enables describe. KB_MCP_TOKEN overrides automatic MCP issuance
for the single run. Tracing is disabled and the example limits the run to ten turns.

```sh
python luna_agent.py "Which service can report the status of a maintenance work order?"
```

For a live check, compare the response with the authorized active Manufacturing catalog.
Confirm that an ambiguous request prompts clarification and unavailable services are
never reported as executed. The offline test uses the real Agents runner with scripted
Chat Completions and registry responses. It cannot certify Luna or the installed issuer.

## Start without a capability identifier

Use a trusted HTTPS origin and a supplier of installation tokens with `discovery:read`.
The REST client's `bootstrap()` reads `/.well-known/karabakom` without calling the supplier.
`choices()` performs this check automatically, then posts an empty JSON object to the authorized
same-origin choices endpoint. Select a key from the returned output map for the following search.
With RestClient the application handles token acquisition and renewal. Existing direct searches do not require the index.
An optional MCP address is informational and requires its own trusted audience and token.

```python
from karabakom_consumer import RestClient

client = RestClient(origin, token_supplier)
choices = client.choices()
for iri, label in choices["outputs"].items():
    print(label, iri)
# After selecting an output by its meaning
result = client.search({"composition": choices["composition"], "outputs": [{"meaning": selected_iri}]})
```

## Quickstart

From this directory run `python -m pip install .` or install the locally built wheel in a clean environment. Supply the exact HTTPS MCP resource URL in `KB_MCP_URL`, the installed composition digest in `KB_COMPOSITION` and an exact capability IRI in `KB_CAPABILITY`. Supply `KB_TOKEN` privately through your authorization system. Use a short-lived access token for this MCP resource with matching local permissions and scopes `discovery:read describe:read`. Optionally set `KB_CA_FILE` to a trusted PEM CA bundle. Run `python example.py`. Never commit credentials or include them in logs.

```python
import os
from karabakom_consumer import Client, Search, KarabakomError

client = Client(os.environ["KB_MCP_URL"], lambda: os.environ["KB_TOKEN"],
                ca_file=os.getenv("KB_CA_FILE"), timeout=10)
query: Search = {"composition": os.environ["KB_COMPOSITION"],
                 "capability": os.environ["KB_CAPABILITY"], "requireInputSchema": True}
try:
    result = client.search(query)
    for service in result["compatible"]:
        print(service["offering"], service["contract"])
except KarabakomError as error:
    print(error.status, error.code)
```

## Public API

- `Client(endpoint, token, *, ca_file=None, timeout=10)` takes the exact MCP HTTPS endpoint. Pass a bearer token without its prefix or a zero-argument supplier called for each request. The application owns acquisition and renewal. The timeout is in seconds per socket operation. TLS certificate and host checks are always enabled. Redirects are never followed.
- `RestClient(origin, token, *, ca_file=None, timeout=10)` supports search and choices. Supply the HTTPS origin without a path and a separate installation-audience token with `discovery:read`. Do not reuse the MCP token.
- Both expose `search(Search) -> Response`. Provide composition plus a capability or required outputs, for example `{"composition": digest, "outputs": [{"meaning": output_iri}]}`. Results retain server order, groups, availability, revision identifiers, technical fields and permitted evidence. Treat conditional and rejected groups separately. Inspect `truncated` and respect the server limit. By default only live services qualify. Explicit `includeUnavailable=True` requires the local catalog grant and may return `NO_ACTIVE_INSTANCE`. No automatic fallback or retry occurs.
- `Client.describe(DetailInput) -> DetailOutput` requires `describe:read`. Use `{"kind": "CONTRACT", "iri": item["contract"]}` or the matching OFFERING or BINDING revision. Parameters are authorized references. Compare composition and snapshot before combining results. Capability identifiers are returned in candidates. Direct capability description is unsupported.
- `Client.concepts(ConceptInput) -> ConceptOutput` requires `concepts:read`. For example `client.concepts({"mode": "LABEL", "value": "temperature"})` returns the current composition and authorized concept matches.
- Typed dictionaries in `karabakom_consumer.models` use the exact wire keys. Preserve absent keys, empty values and explicit unknown evidence separately. The client does not infer schema presence from fields. Omit the independent `requireInputSchema` and `requireOutputSchema` flags or use false for ordinary discovery. True in both directions requires both declarations on one binding. MCP tools require an input schema and may omit output. A2A skills may omit either. Explicit empty schemas count. Unknown or absent declarations do not. OpenAPI input parameters count. Native and OpenAPI follow the server's published evidence rules.
- Invalid local arguments raise `ValueError`. `KarabakomError` exposes a code and optional HTTP status. Check audience and token expiry for 401, grants for 403 and wait before retrying 429 or RATE_LIMITED. RESOURCE_NOT_AVAILABLE can also mean a hidden revision. TIMEOUT, TLS_ERROR, TRANSPORT_ERROR, INVALID_RESPONSE and RESPONSE_TOO_LARGE are failures. The response limit is 4 MiB. Never treat a failure as an empty result.

## Development

Build with `python -m pip wheel . --no-deps -w dist`. Install the wheel, then run `python -m unittest discover -s tests`. From the repository root regenerate models with `python tests/packaging/python-consumer-models.py > libraries/karabakom-consumer-python/src/karabakom_consumer/models.py` using PyYAML. Run `python tests/packaging/verify-python-consumer.py` with the packaged Server and its test prerequisites. These tools are development-only.
