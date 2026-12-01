# ADR 0019. External machine identities and local authorization

Step 17's trusted Java callers own their store handles and commit complete graph membership against an inspected snapshot. Governance declarations describe authority. Neither interface authenticates a remote provider.

## Trust boundaries and threats

An external issuer authenticates clients and attests the grant type. A bearer can replay a stolen token until expiry. Require short lifetimes, validated TLS, credential redaction and request limits at future HTTP adapters. Ignore forwarded identity headers except within explicitly secured proxy arrangements. Rate limiting and sender-constrained credentials belong at transport boundaries.

Accept only RS256 access tokens addressed to this installation. Bound input before parsing. Verify the signature using a selected public key from an administrator-controlled local JWKS. Token headers cannot select another key source. Wrong issuer, audience, type, grant, time or key must terminate authentication. Rotate public keys by atomic replacement. A stale local mirror remains an operational risk. Protect configuration, clocks, files and deployment identities from modification.

Authentication alone gives no registration rights. Match the signed issuer and client to an explicitly enabled provider. Intersect exact token scopes and local permissions. Keep authenticated contexts tied to one verifier instance. Return generic denials outside the trusted adapter and emit structured diagnostics internally.

A trusted application determines operation, affected identities, prior existence and current owner. Treat references as references. Reject overlapping grants, malformed identifiers, cross-owner changes and foreign receipt inspection. A future adapter must derive the entire write set and look up ownership from authoritative state. The registry must recheck that state transactionally before publication. Submission, conformance and declared authority cannot confer publication power or prevent semantic poisoning by an authorized writer.

## Dependencies and reuse

Use setup's bounded YAML node reader and separate policy from normalized ontology intent. Keep the engine, native and optional ontologies and TDB2 free of security-library dependencies. Reuse SLF4J for structured diagnostics. Use Nimbus JOSE + JWT directly for JWS verification. Spring Security integrates Nimbus with a larger authentication and web stack whose adapters have no consumer in this phase. Existing Jena, SnakeYAML and Gson dependencies do not verify JWS. No new cryptographic implementation or server is required.
