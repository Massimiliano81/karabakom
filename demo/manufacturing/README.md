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
