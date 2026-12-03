# ADR 0024. Scope semantic exploration to installed ontology knowledge and current publication

## Decision

Extend the machine admission decision in ADR 0023 to accept any one of the three exact semantic scopes with an enabled, corresponding local permission. Each application operation independently requires its own permission. Existing grants carry forward as provisioned. Catalog selection and tool resolution use the request principal. Successful authentication gives no implicit grants.

Ontology selection starts from the immutable, offline installation engine. `QueryScope.ontologyUnion()` selects descriptors with the ontology role. An explicit family graph must match an installed ontology descriptor before creating a named-graph scope. All enrichment and direct-edge queries remain inside the chosen scope. Asserted labels, annotations and named edges suffice for formal concept selection. Semantic compatibility remains the responsibility of discovery.

Enterprise detail views use the exact resource grant, active published model and the same candidate visibility rules used for discovery. The initial allowlist comprises offerings, contracts and bindings. Current contract parameters and binding protocols have separate visibility checks. A historical pin in discovery evidence confers no direct description access. Historical lookup requires a separate policy decision.

## Consequences

Studio can call the authenticated `DiscoveryService.concepts` API for its Semantic Explorer and ontology selectors. Registry, contract and binding detail views can call `DiscoveryService.describe` with the verified principal, exact revision and correlation identifier. Application responses consist of detached records. Presentation clients must preserve authorization, finite workloads and response limits at their entry points.

The installation continues to own one store and live registry. MCP stays disabled by default. No provider connection, new persistence layer, shared protected-response cache or Studio endpoint is required. [Operating guide](../semantic-discovery.md#concept-lookup-and-current-resource-descriptions)
