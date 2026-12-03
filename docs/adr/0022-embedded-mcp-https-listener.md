# ADR 0022. Host MCP on a separate embedded Jetty HTTPS connector

## Context

The modern MCP Java SDK supplies a Jakarta servlet. The registration runtime owns a JDK HTTP server, the installation lock and the single TDB2 store. Discovery shares the registry that tracks provider heartbeats. Duplicating those owners would produce inconsistent observations.

## Decision

The project owner approved embedded Eclipse Jetty 12.1 for MCP in the existing JVM. REST retains the JDK HTTPS server. The outer MCP module uses the official 2.2.0 SDK servlet and a separate configurable port for the 2026-07-28 revision. Both listeners use the same validated TLS identity. The SDK and container dependencies belong exclusively to the outer adapter. The owner subsequently authorized qualification of Reactor Core 3.9.0 GA in place of the SDK's transitive RC1.

## Consequences

The default installation opens only the REST listener. An explicitly enabled Jetty listener denies all application requests during the foundation stage. Startup failure aborts the combined service. Registration owns shutdown and releases the MCP connector before shared routes and the store.

Step 23.3 owns machine authentication, audience policy and admission. Step 23.5 owns exploration visibility and historical access. Step 23.6 owns full qualification. Each requires separate approval and evidence. See the [foundation assessment](../analysis/mcp-server-foundation-acceptance.md).
