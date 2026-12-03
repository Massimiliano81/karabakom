# ADR 0025. Bootstrap MCP machines with resource-specific issuer defaults

## Context

ADR 0024 admits a machine with any one effective operation permission. There is no common OAuth scope for generic protocol access. MCP clients use the scope from the initial challenge if present and otherwise fall back to all scopes in protected resource metadata. Publishing the three independent operations at either point makes a discovery-only registration request privileges beyond its mandate. The Step 23.6 wire test observed an issuer rejection.

## Decision

For generic access, advertise the canonical resource metadata reference in the bearer challenge and omit both the challenge scope and the metadata member `scopes_supported`. Require external issuers to provision a least-privilege default for each confidential client and exact MCP resource. The client includes the resource indicator and omits the scope field. Its issuer selects the registered default. Access still requires an issuer-verified machine token, explicit local consumer mapping and an effective operation permission.

A recognized unauthenticated tool request may be challenged for its single operation scope. For an authenticated request, return a step-up challenge only when an enabled local grant covers that operation and the token lacks its scope. The catalog and the dispatched operation each check the signed scopes and local policy. Resource-level visibility remains an application decision.

## Consequences

An issuer that rejects scope omission must be provisioned before generic bootstrap can work for that client. An issuer administrator can limit a machine to concepts or descriptions alone. Existing registrations can continue to request an explicitly provisioned scope. The resource server gains no token issuance or registration capability. [MCP authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization) · [RFC 6749 §3.3](https://www.rfc-editor.org/rfc/rfc6749#section-3.3) · [RFC 6750 §3](https://www.rfc-editor.org/rfc/rfc6750#section-3) · [RFC 9728 §2](https://www.rfc-editor.org/rfc/rfc9728#section-2)
