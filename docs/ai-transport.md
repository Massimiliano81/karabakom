# AI Providers diagnostic transport

## Installation policy

Without a grant the Server cannot dispatch. Set the JVM property
`karabakom.ai.grants` to an absolute path on an operator-controlled,
read-only mount outside the installation and its backups. Keep both that
directory and all ancestors protected against replacement. No secrets here.
Use UTF-8, up to 256 KiB, one space between columns and one line per exact
preset, base URL, model and zone. Duplicate matches fail closed.

```text
custom https://ai.example/v1 test private 10.1.2.3 0000000000000000000000000000000000000000000000000000000000000000 test,other bearer max_tokens deny
```

1. Use the preset ID below. Use the exact base from the capabilities API,
   substituting host or resource where required. Use canonical lowercase
   ASCII DNS names and no trailing slash, user information, escapes, query or
   fragment. Custom allows a configured HTTPS port and base path.
2. The model ID is the Azure deployment name for Azure. Use only a reviewed
   model, deployment, protocol and destination combination. Verify underlying
   model behavior, unchanging deployment mapping, token accounting
   independently before granting. Operators attest this evidence by installing
   the grant. Discovery cannot expand authority.
3. Use `public` for hosted presets, `private` or `local` for self-hosted,
   any of these for Custom. Column five authorizes the network. Use
   `dns` for public addresses or a narrow RFC 1918 scope such as
   `dns:10.20.30.0/24` for private or local (canonical network, /16 to /32).
   Existing single IPv4 grants still work. Migrating a grant requires
   rebinding once. Address rotation inside the approved scope does not.
   Never include infrastructure, management or metadata services.
   Mirror these restrictions and ports at the egress firewall.
4. Replace the zeros with the lowercase SHA-256 of a reviewed root CA's DER
   encoding. Put that certificate alone in a sibling file named with the
   digest followed by `.pem`. TLS uses that root only, ordinary PKIX, SNI
   and HTTPS hostname verification with TLS 1.2 or newer. Leave remote
   certificate fetching disabled. No remote issuer resolution.
5. The comma-separated display allowlist must include the configured model.
   Up to 100 IDs of at most 128 ASCII characters each. Use `default default`
   for authentication and token cap except for Custom. Custom uses
   `bearer` or `api-key`, then `max_tokens` or `max_completion_tokens`.
6. Column ten authorizes synthetic inference only. Use `deny`, `allow`
   or `allow=exact-response-id`. Missing or legacy numeric values (including
   positive values) preserve discovery only. Reauthorize and rebind explicitly.
   Plain allow checks a supplied response model against the requested ID.
   A mapped grant requires the exact mapped label on every response. Neither
   form changes the request ID or discovery catalog. No wildcard or fallback.
   Public inference may incur external charges. Set upstream hard limits for
   4096 framed input tokens and eight output tokens. The fixed prompt and
   output cap constrain dispatch. Excess reported counts fail verification.
   Only the provider can enforce tokenizer-specific framing before execution.
   UTC installation limits are 100 diagnostics including at most ten inferences.
7. For mutual TLS only, append an eleventh column containing the lowercase
   SHA-256 of a protected, password-encrypted PKCS12 file of at most 64 KiB.
   Place it beside the CA file under that digest followed by `.p12`.
   Use one non-CA identity with the fixed alias `client`, a complete client
   chain and the same strong, unique store and key password. Restrict access
   to custodians and the runtime account. No browser uploads or ambient
   JVM identities. Replacing the file requires a new digest, grant and
   credential bundle. The server requires client certificate presentation
   for that grant. Verify the remote peer enforces client authentication.

Disable TLS debugging, body capture, diagnostic dumps and wire recording.
The [Studio contract](administrative-ai-providers-api.md) specifies how to
set the associated write-only password. Enter it only for the exact target.

Install grants atomically, quiescing calls before changes. Any line change
invalidates the stored grant fingerprint and requires explicit rebinding.
Revoke credentials before withdrawing authority. The running operation
checks grant drift before sending, periodically during I/O and at settlement.
File edits alone cannot recall sent bytes or reliably detect a short-lived
change followed by rollback. Never restore an obsolete grant. Treat these
files as part of the trusted installation boundary.

## DNS and reverse proxies

For a Kubernetes service, enterprise gateway or internal Custom deployment
use the full service name, HTTPS listener and its actual service subnet.
For example, replace the example's base with
`https://gateway.ai.svc.cluster.local:8443/v1` and column five with
`dns:10.96.5.0/24`. Use a dedicated segment. A reverse proxy must itself be
the granted TLS endpoint and enforce the approved backend mapping. No
forward proxy, redirect, automatic retry or fallback to another answer.

Each DNS dispatch asks the JVM system resolver once outside the writer.
The JVM and OS may cache answers and follow aliases. Operate trusted
resolvers with bounded TTLs, controlled search domains and alias policy.
The Server sees terminal addresses only. It cannot certify intermediate
CNAMEs, authoritative freshness or completeness across address families.
Sites requiring independent alias enforcement must enforce it at the
resolver or retain static grants. No DNS on credential storage.
Reject empty or more than 32 answers and reject the entire returned set
on a prohibited member. Public allows filtered IPv4 and global IPv6
unicast only. Private IPv6 is unsupported. Dial the first approved address
numerically, check the socket peer and preserve the original SNI, HTTPS
name, Host and CA. DNS changes cannot redirect an established call.
Resolution waits at most ten seconds within the socket budget. Four
outstanding native lookups can temporarily disable DNS if the OS hangs.
Fix the resolver before resuming. No worker can subsequently send data.

## Capability matrix

Each row has a preset. Local means synthetic HTTP wire fixtures in
`AiTransportTest` and a private TLS gateway in `AiTlsTest`, subject to the

All live checks remain outstanding.

Twelve configurable presets yield eleven enabled adapter profiles.
Eight share Chat Completions. Messages, generateContent and native Ollama
chat complete the four codec families in AiCodec. Bedrock has no adapter.
Wire means simulated serialization and response parsing, not vendor
certification. Pending means NOT_RUN until D34.1.H or later.

| Preset | Configuration | Wire adapter | Authentication | Discovery | Diagnostic inference | Streaming | Local fixture | Live | Limit |
|---|---|---|---|---|---|---|---|---|---|
| openai | Yes | Chat completions | Bearer | Yes | Yes | No | Wire | Pending | Completion token cap |
| azure | Yes | Chat completions v1 | api-key | No | Yes | No | Wire | Pending | Deployment as model |
| anthropic | Yes | Messages 2023-06-01 | x-api-key | No | Yes | No | Wire | Pending | Fixed API version |
| gemini | Yes | generateContent | x-goog-api-key | No | Yes | No | Wire | Pending | Restricted model ID |
| bedrock | Storage only | None | None | No | No | No | Refusal | Pending | No signer or session lifecycle |
| mistral | Yes | Chat completions | Bearer | No | Yes | No | Wire | Pending | Legacy token cap |
| groq | Yes | Chat completions | Bearer | No | Yes | No | Wire | Pending | Completion token cap |
| deepseek | Yes | Chat completions | Bearer | No | Yes | No | Wire | Pending | Legacy token cap |
| ollama | Yes | Native chat | Gateway bearer | No | Yes | No | Wire | Pending | Bearer gateway required |
| vllm | Yes | Chat completions | Bearer | Yes | Yes | No | Wire | Pending | Private or local |
| lmstudio | Yes | Chat completions | Bearer | Yes | Yes | No | Wire | Pending | Private or local |
| custom | Yes | Chat completions | Bearer, api-key or private none | Yes | Yes | No | Wire and TLS fixture | Luna private HTTP | Only approved headers and token caps |

Model discovery requires GET `/models` with a bounded data array.
Optional per-model `name` is display metadata. It grants no authority and
is discarded. Only valid `id` strings that exactly match the installation
catalog are returned. Other valid IDs are ignored, including namespaced
IDs. Unknown fields outside the supported schema and malformed IDs still
fail closed. A valid list with no matches yields an empty discovery list.
A connection probe uses that GET where supported. Otherwise `TLS_ONLY`
confirms TLS alone. Manual model entry works independently. Inference
accepts only exact single `OK` content. Unsupported or malformed content
fails locally. Model output, upstream headers and upstream errors are never
relayed. Only installation-approved IDs matching the returned set appear.
HTTP/1.1 uses identity JSON with Content-Length or plain chunking and no
trailers, 256 KiB body maximum. Ten concurrent sockets shared across diagnostics and semantic
requests, 10 s connect and read inactivity limits. Diagnostics use a 60 s
socket cancellation deadline. Semantic requests use their remaining job
budget and the socket watchdog observes worker interruption every 50 ms. A blocked
filesystem, writer or disconnected administrative client can still delay
command completion. Bedrock requires separately approved signing and
temporary credential lifecycle support.

## Supported transport matrix

| Connection | Authentication | Registration transport prerequisites |
| --- | --- | --- |
| HTTPS (recommended default) | Preset credential or Custom bearer/API key, optional approved client identity | Existing verified chat inference grant and semantic-v2 consent |
| HTTPS | Explicit None in private or local zone | Pinned CA, verified chat grant with anonymous semantic permission and semantic-v2 consent |
| HTTP | Explicit None, Private only for registration | Exact private IPv4 or private DNS /32, acknowledged save, verified chat grant with anonymous semantic permission and semantic-v2 consent |
| Public HTTP or HTTP with credentials | Any | Rejected |

For anonymous chat only, an operator can authorize semantic use by adding
the literal eleventh column `semantic-v2` after `allow` or
`allow=exact-response-id`. This replaces the client-store slot for None.
A synthetic example follows.

```text
custom http://ai.example:8000/v1 test private dns:10.1.2.3/32 - test none max_tokens allow semantic-v2
```

Adding the marker changes the fingerprint. Save again, verify and reauthorize.
Unmarked None, loopback HTTP and wider HTTP networks remain diagnostic only.
Do not change a diagnostic grant without separate operator approval.
No setting unlocks production assistance.

## Private HTTP exception

The matrix describes HTTPS defaults. Add
`-Dkarabakom.ai.grants=/run/ai-policy/grants` before the Java main class.
Mount the protected policy directory read-only. An empty file grants nothing.
The first example applies only to the approved Luna /32. Authorize only the exact reviewed mapping.

```text
custom http://luna.valuecube.com:8000/v1 qwen4 private dns:192.168.31.91/32 - qwen4 none max_tokens allow=RadixArk/Qwen4-35B-A3B-NVFP4
custom http://localhost:8000/v1 test local 127.0.0.1 - test none max_tokens deny
```

Install only approved lines. HTTP requires port 80 or 1024–65535,
a dash in column six and none in column eight. For vllm, lmstudio and
ollama use default in column nine. HTTP Ollama supports inference only.
For private HTTPS with none retain the CA digest. Never append a client
store for none. Loopback refers to the server network namespace.
Static grants pin one IP without DNS. DNS grants reject the entire answer
if any address falls outside the approved private scope. Enforce egress
filtering and exclude management services and proxies from that scope.

HTTP provides no encryption or server authentication. Use isolated
networks only. No redirects, cookies, credentials or arbitrary prompts.
Replace policy atomically and reload the collection after withdrawal to
record drift before restoring an identical line. Transient changes between
checks cannot be detected. Luna uses None. The peer is unauthenticated.

## D34.1.H chat compatibility

A chat finish reason, when present, must equal `stop`. Even exact `OK`
with `length` fails. Legacy replies may omit the field. The only new
extension fields accepted are explicit JSON nulls at the top level
(`metrics`, `prompt_logprobs`, `prompt_token_ids`, `prompt_text`,
`kv_transfer_params`, `ec_transfer_params`) or within a choice
(`routed_experts`, `weight_versions`). Populated extensions fail closed.
A successful probe proves liveness only. Response model labels do not
establish deployment identity or add authorized models.

If discovery works but inference reports POLICY, check column ten and
the saved fingerprint. Rebind explicitly after any policy edit.

## D34.1.J isolated semantic transport

The registration listener does not enable semantic calls. The internal adapter
supports the chat configurations above with a separately authorized usage policy.
Activation, a probe, or a credential-free grant cannot authorize transmission.
The existing destination and TLS checks, credential custody, HTTP framing limits
and single active pointer apply. Pin provider ID, revision, activation generation,
requested model and allowed response model. Reject drift and fail closed on
audit settlement errors. Never retry a potentially delivered call automatically.

The isolated test uses synthetic JSON and a disposable certificate. System and
user messages remain separate. Only opaque target and candidate keys accompany
bounded contextual fields. The adapter checks one complete assistant message,
exact returned model, token limits and stop reason. It rejects unexpected
reasoning, tool invocations and reflected credentials. The registry then checks
each decision and its candidate membership. An audit event indicating receipt
says nothing about semantic acceptance. No prompts or returned text enter the
provider audit.
