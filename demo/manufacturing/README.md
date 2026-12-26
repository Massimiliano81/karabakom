# Manufacturing showcase

This directory owns the demo vocabulary, equipment schemas, maintenance API,
diagnostic tools and planning skills. Start with the [Studio instructions](../../tests/studio_demo/README.md#showcase).
The publication harness is shared with the historical scenarios. It takes
these sources explicitly and creates a fresh registry. Existing D and G data
stay in their own volumes. Missing showcase files fail preparation.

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
There are no live readings, executed orders or simulated approval queues in
this phase. Never mount the preparation directory or its signing keys in Studio.

Run `python -B tests/studio_demo/test_showcase.py` from the repository root
to check handoffs and API revisions without starting a server.
