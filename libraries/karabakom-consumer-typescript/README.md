# Karabakom TypeScript consumer

Search visible services and read current contract references. This ESM preview targets Node.js 22+ with built-in fetch and standard TLS. It includes TypeScript declarations and has no runtime dependencies. No npm registry publication.

## Start without a capability identifier

Use a trusted HTTPS origin and a supplier of installation tokens with `discovery:read`.
The REST client's `bootstrap()` reads `/.well-known/karabakom` without calling the supplier.
`choices()` performs this check automatically, then posts an empty JSON object to the authorized
same-origin choices endpoint. Select a key from the returned output map for the following search.
The application handles token acquisition and renewal. Existing direct searches do not require the index.
An optional MCP address is informational and requires its own trusted audience and token.

```typescript
import { RestClient } from "@karabakom/consumer";

const client = new RestClient(origin, { token: tokenSupplier });
const choices = await client.choices();
console.log(choices.outputs);
// After selecting an output by its meaning
const result = await client.search({ composition: choices.composition, outputs: [{ meaning: selectedIri }] });
```

## Install and run

In this directory run `npm ci`, `npm test` and `npm pack`. In your application run `npm install /path/to/karabakom-consumer-0.1.0-dev.1.tgz`. Use a TypeScript ESM project with NodeNext resolution. Copy [example.ts](example.ts) into that project, or run the example from this directory after building using Node 24 with `node example.ts`.

Set KB_MCP_URL to the exact HTTPS MCP resource, KB_COMPOSITION to the installation's composition digest and KB_CAPABILITY to an exact capability IRI. Supply KB_TOKEN privately via the host application. The example uses a short-lived access token issued for this MCP resource with matching local permissions and scopes discovery:read and describe:read. Configure trusted private roots through NODE_EXTRA_CA_CERTS before starting Node. Keep certificate verification enabled. Never store personal or service credentials in frontend code.

```ts
import { Client, KarabakomError, type Search } from "@karabakom/consumer";

const client = new Client(resourceUrl, { token: getAccessToken, timeoutMs: 10000 });
const query: Search = { composition, capability, requireInputSchema: true };
try {
  const page = await client.search(query);
  for (const match of page.compatible) {
    console.log(match.offering, match.contract);
  }
} catch (error) {
  if (error instanceof KarabakomError) console.error(error.status, error.code);
  throw error;
}
```

## API and compatibility

- `Client(resourceUrl, options)` uses Karabakom MCP 2026-07-28 HTTPS JSON tools. `RestClient(origin, options)` accepts the HTTPS installation origin without a path and exposes v1 search and choices. REST requires a separate installation-audience token. The application supplies a token without the Bearer prefix or a sync/async supplier called for each request. It owns renewal and the supplier's timeout. The default 10 second network deadline includes the body. Responses are limited to 4 MiB. No redirect, provider invocation, cache or automatic fallback.
- `search(Search)` needs discovery:read. Specify composition and either capability or required outputs such as `outputs: [{ meaning: outputIri }]`. Inspect compatible, conditional and rejected groups in server order, including availability and truncated. Each candidate carries its capability, exact offering and contract references and any visible binding. Omitting includeUnavailable or setting it to false requires a live service. Explicit true needs a catalog grant and may return NO_ACTIVE_INSTANCE.
- `describe({ kind: "CONTRACT", iri: match.contract })` needs describe:read. OFFERING and BINDING refer to their exact revisions. Check the composition and snapshot before combining responses. Direct capability description is unsupported. Read the capability identifier from the candidate.
- `concepts({ mode: "LABEL", value: "temperature" })` needs concepts:read and returns authorized concepts and composition. Every call also needs corresponding local grants.
- The independent requireInputSchema and requireOutputSchema flags preserve default discovery when omitted or false. Setting both requires both declarations on the same binding. MCP tools require an input schema and may omit output. A2A skills may omit either. Explicit empty schemas count. Absent and unknown declarations do not. OpenAPI parameters count as input. Native and OpenAPI follow published evidence rules. Keep omitted keys, empty collections and UNKNOWN distinct. The client never infers schema presence or ranks results.
- KarabakomError exposes code and optional status. Check audience and expiry for 401, permissions for 403 and wait before retrying 429 or RATE_LIMITED. RESOURCE_NOT_AVAILABLE can also hide a restricted revision. TIMEOUT, TOKEN_UNAVAILABLE, TRANSPORT_ERROR, RPC_ERROR, RESPONSE_TOO_LARGE and INVALID_RESPONSE indicate failures. Invalid local arguments raise TypeError. Incomplete or unrecognized v1 projections are rejected.

## Development

From the repository root, regenerate types and structural checks with `python3 tests/packaging/typescript-consumer-models.py > libraries/karabakom-consumer-typescript/src/models.ts` using PyYAML. The [discovery](../../docs/discovery-v1.yaml) and [exploration](../../docs/exploration-v1.yaml) contracts are authoritative. With the packaged Server and its test prerequisites, run `python3 tests/packaging/verify-typescript-consumer.py PATH_TO_TGZ`. The test uses a disposable installation and private test identities.
