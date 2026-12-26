# Manufacturing showcase

This directory owns the demo vocabulary, equipment schemas, maintenance API,
diagnostic tools and planning skills. Start with the [Studio instructions](../../tests/studio_demo/README.md#showcase).
The publication harness is shared with the historical scenarios. It takes
these sources explicitly and creates a fresh registry. Existing D and G data
stay in their own volumes. Missing showcase files fail preparation.

## Explore the snapshot

The [fictional readings and work orders](scenarios.json) are fixed at 17 December
2026, 11:00 UTC. Three plants each have two lines and two machines per line.
Vibration is in mm/s and bearing temperature in degrees Celsius. Assessments
are recorded examples with equipment-specific context. No thresholds are inferred.

From the repository root with Python 3.10 or later, list the fleet and then
inspect an individual sequence of requests and responses.

```sh
python -B demo/manufacturing/scenarios.py
python -B demo/manufacturing/scenarios.py --equipment EQ-P204
```

| Equipment | What to look for |
| --- | --- |
| EQ-C205 | A stable conveyor stays under observation. No plan or order follows. |
| EQ-E502 | The extractor has a proposed preventive plan with no order. |
| EQ-S501 | An open corrective order has no scheduled start. |
| EQ-P204 | A two-hour bearing inspection fits the 06:00–08:00 UTC window on 18 December. |
| EQ-P801 | A spare bench allows medium work priority despite high diagnostic severity. |

For a scheduled order the start is the beginning of the available window.
The equipment ID accompanies the assessment. Order creation is a separate
example of an authorized request. The lookup uses API 2.1.0.
These examples are local to the demo and are never inserted as Registry data.

## What the contracts mean

1. List equipment by plant and production line. Each returned record identifies
   the equipment and its name. Looking up the identifier also gives its type
   and plant. The manufacturer and line name are optional.
2. Keep the equipment identifier alongside the diagnostic result. Pass the
   assessment and severity to the recommendation tool or preventive planner.
   Severity describes the condition. Priority describes the proposed work.
3. For corrective planning use the recommendation and priority returned by
   the second tool. A proposed plan does not create an order.
4. An authorized client can request an order. When provided, its duration is
   at least one minute. A rejected request and an unknown order have different
   meanings. The initial API is 2.1.0. The staged 2.2.0 contract adds an optional
   creation timestamp to lookup, matching the creation response.

The registry describes these operations. The addresses are placeholders.
The readings and order examples are offline. Never mount the preparation
directory or its signing keys in Studio.

## Live discovery

Run the [showcase rehearsal](../../tests/studio_demo/README.md#showcase) with
Python 3.11 or later. No external identity server is needed for this isolated
check. The packaged server listens on loopback HTTPS and shuts down after
the check. The four demo providers run together using the Python Provider SDK.

| Provider | Published capabilities |
| --- | --- |
| industrial-asset-service | Equipment details and production line equipment |
| equipment-diagnostics | Condition analysis and maintenance recommendation |
| maintenance-planning-agent | Preventive planning and corrective coordination |
| maintenance-management-api | Create and retrieve a maintenance work order |

The rehearsal reads the eight current offerings from the catalog, including
their exact asset revisions and protocol bindings. Before advertising them,
the runner checks that the scenario set covers those operations. Seven runtime
registrations cover the eight offerings because the two Native operations
share an asset. The SDK renews each registration and removes it on normal exit.

The Consumer SDK searches for equipment details before startup, searches all
eight capabilities while active and repeats the first search after shutdown.
Only active results are requested. An available result may still be conditional
on the caller supplying required inputs. A search does not call an industrial
endpoint, take a measurement or create an order. The sample exchanges remain
available separately through the offline preview.

### Keep providers online for a local Studio session

Use a fresh showcase installation. `live prepare` prints the path to
`showcase-pins.json`. Use the file from the exact installation being viewed.
The file contains references to published revisions. Do not copy the preparation
directory or any signing material into the running server.

The fresh showcase uses the Studio issuer and desktop client identity from
provider admission onward. Changing either after publication can invalidate
the reviewed offers. A randomly named demo reviewer is retained in the
isolated registry so the original approvals remain verifiable. It has no
Keycloak login. The import removes the seed grant from configuration and
uses the destination public keys. Keep the demo separate from production.

The standard demo realm lacks these four machine clients. For a live session,
configure a confidential service account per provider with client ID
`<provider>-client`, subject `<provider>`, audience `karabakom` and the
`client_credentials` grant. The installation uses the `client_id` claim.
Use the [demo machine claim mappings](../../tests/keycloak/README.md) with
the new provider-specific subject and client ID. Include only the Karabakom
audience and use access tokens of type `at+jwt`.
Request only `runtime:register`, `runtime:heartbeat` and `runtime:deregister`.
Use the configured demo issuer and trusted TLS. Keep one current access token
per provider in a private directory outside the checkout, named e.g.
`equipment-diagnostics.token`. The runner reads the file again on each
request. Refresh the files before expiry. No client secrets are needed by
the runner.

From the checkout root, set `$pins` and `$tokens` to those two paths and run
the following in a separate PowerShell window while Studio is running.

```powershell
python -B demo/manufacturing/providers.py --pins $pins --tokens $tokens
```

Add `--ca` with a trusted PEM certificate if the server CA is private.
Add `--provider equipment-diagnostics` to run a single provider. Stop with
Ctrl+C. After an abrupt termination, visibility can persist until the lease
expires. Restart the runner if the server is replaced. A new publication
requires fresh revision references. Never reuse the disposable check tokens.

## Verify Studio access

Use the Server and Studio built from the same commit. Back up the current
installation before an upgrade. Preserve the issuer, keys, client identities
and existing approvals. The local setup scripts assume localhost and are
not a migration procedure for an externally hosted realm.

- Check the intended account in Users & Roles. The demo grant command assigns
  Registry Operator alone. Discovery Lab also needs Semantic Consumer and
  the assigned resources for the four providers. Use only the exact
  `discoveryResources` from this installation's new `showcase-pins.json`,
  after comparing them with `registration.assignments`. Older files lack
  this list. In that case select the resource keys assigned to the four
  demo providers in the current installation. Preserve unrelated grants.
  Do not import fixture identities or enable unavailable results to mask
  missing providers.
- Verify `registry:read` and `discovery:read` in the signed Studio token and
  in `effectivePermissions` from `GET /api/v1/auth/session`. Recheck the
  [additional Studio scopes](../../tests/keycloak/README.md#existing-studio-realms).
- Check `POST /api/v1/discovery/choices` while the provider processes
  are active. Follow the [Studio checks](../../tests/studio_demo/README.md#studio-checks-after-publication).
  A stopped runner can explain empty lists for an active-only account.
- If a provider detail fails, compare Server and proxy responses using the
  same authorized session. Under `/api/v1/registry/providers/` check
  `POST search-light`, then `GET {id}/summary-light`, followed by
  `POST {id}/publications-light/search` and `POST {id}/capabilities-light/search`.
  Preserve the provider ID, `Provider-Visibility: CURRENT`, the list ETag
  and subsequent `If-Match`. Record HTTP status and request ID for the first
  failed call. Never include credentials in a report.

## Review a maintenance update

A fresh showcase starts with the published 2.1.0 API. The provider submits
one proposed 2.2.0 revision assembled from the [two order operations](maintenance-management-openapi-v2.json)
and [three proposed extensions](review-paths.json). The Registry qualifies
each operation. The preparation checks the stored decisions after reopening
the store and leaves human decisions untouched.

In **Approvals**, inspect the two pending operations from
`maintenance-management-api` before making any changes.

| Operation | What to check |
| --- | --- |
| Create maintenance work order | The creation contract is carried forward. Priority is the urgency of work and the creation response includes its timestamp. |
| Get maintenance work order | The optional creation time now appears on lookup too. It is separate from the planned start. |

In **Triage**, open the single registration and inspect its three blocked
operations. Two have unresolved meaning and one has an incomplete contract.
The following explanations describe the source issues. Studio may group
different semantic issues under the same reason.

| Operation | Question for the provider |
| --- | --- |
| Get maintenance status | Does “status” refer to the order or the equipment? Name the state explicitly and declare its possible values. |
| Record maintenance completion | The external form reference does not describe the submitted fields. Include the completion report schema in the request and resubmit. |
| Get equipment maintenance priority | The field says priority but its description and annotation refer to diagnostic severity. Which value does the service actually return? |

Use EQ-P801 to explain the last case. The pump has a high diagnostic severity
and medium work priority because another bench is available. Both fields use
the same three labels. Substituting one for the other changes the decision.
The three incomplete proposals remain private. Provider corrections require
a new submission. No automatic confirmation or artificial queue entries
are used for this update.

Run `python -B tests/studio_demo/test_showcase.py` from the repository root
to check handoffs and API revisions without starting a server.

The full offline contract check additionally uses Python `jsonschema[format]`
4.18 or later for tests only. Run `python -B -m unittest discover -s tests/studio_demo`.
The demo itself uses the standard library.
