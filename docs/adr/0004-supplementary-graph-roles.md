# ADR 0004. Supplementary named graphs and graph roles

Status: Implemented

## Context

The family partition in ADR 0001 records ontology provenance. Some approved datasets also supply assertions, witnesses and diagnostics with separate graph identities. Including them in every ontology read would change the meaning of existing queries.

## Decision

Keep one transactional dataset. Extend enabled source declarations with explicitly identified supplementary graphs. Inherit source metadata, assign a role from configuration and load each local resource once per declaration in the bootstrap transaction. Keep ontology document provenance in its existing index. Scope ontology reads by role and expose supplementary graphs through explicit graph selection or dataset queries.

## Consequences

One failed resource prevents publication of the snapshot. Restricted SPARQL views expose only their selected named graphs, including for GRAPH patterns. Configured graph IRIs remain independent of ontology family names. The first implementation supports one file per supplementary graph. Future roles or multi-file supplementary graphs require an explicit configuration decision. See the [integration record](../bian-named-graph-integration.md) for measured counts and scope semantics.

## Semantic exploration

Callers can opt into a union of ONTOLOGY and ASSERTIONS graphs. The snapshot selects roles before constructing its borrowed ARQ dataset view. New graphs with either role participate automatically. The default remains ontology-only. Evidence and diagnostics are available through explicit selection or dataset queries. See the [semantic exploration record](../bian-semantic-exploration.md).
