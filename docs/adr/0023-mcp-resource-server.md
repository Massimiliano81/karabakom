# ADR 0023. Authenticate MCP as a distinct OAuth resource

## Context

The installation has one Security Foundation verifier, one trusted machine issuer and explicit local grants. A second HTTPS route introduces a second audience. The foundation listener previously denied every dispatch. REST consumers already depend on its audience membership and claim rules.

## Decision

Registration passes the existing verifier and TLS identity to the companion listener. Require an administrator-supplied HTTPS resource URI for enabled MCP. Bind a machine-resource verifier to its exact audience before starting Jetty. Accept a string or singleton audience array. Select the local consumer under the trusted issuer using a validated client identifier equal to the machine subject. Require the exact signed and locally granted `discovery:read` permission. Publish path-specific protected resource metadata. Authorize every protocol request before SDK parsing. Propagate the immutable principal through SDK request context.

An independent authorization server issues access tokens. The installation administrator provisions its public keys locally and controls consumer grants. Client credentials are held by the client and issuer. Authorization server choice is a deployment decision.

## Consequences

The default installation opens only REST. Existing REST clients retain their original validation contract. Configuration changes to grants take effect on restart. The two transports share store and registry ownership. Protocol admission permits discovery of the MCP tool catalog. Each tool must enforce operation-specific visibility using the shared service. The catalog was empty when this decision was adopted. [Step 23.4 search qualification](../analysis/mcp-semantic-discovery-acceptance.md) records its first operational tool. A delegated-user profile would require a separately defined subject and client mapping.

See the [qualification record](../analysis/mcp-authentication-authorization-acceptance.md) and [operating guide](../semantic-discovery.md#combined-https-runtime).
