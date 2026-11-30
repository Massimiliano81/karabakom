# ADR 0009 — One owned snapshot per SemanticEngine

## Status

Accepted for the foundational in-process Java library.

## Context

Callers previously assembled the packaged catalog, resolver, loader, graph classifier and builder before obtaining operation-specific components. These components already have distinct scope policies, detached results and lifecycle rules. A new bootstrap boundary must preserve the identity of their live input.

## Decision

Expose SemanticEngine.open with packaged defaults and a small immutable bootstrap configuration. Publish one successfully built graph and components bound to that graph. Keep operation-specific options and results. Require explicit, caller-owned reasoning sessions and explicit shape selection. Allow the detached explanation component to describe historical observations. Use the graph's existing lifecycle protection and independently verified session UUIDs.

## Consequences

A single close releases the owned graph. Each caller still closes its sessions and RDF query results. Statistics can compute broader union counts on request without adding work to every open. A trusted application can use the facade or the existing low-level APIs. The facade introduces no graph hot reload, registry policy, cross-ontology mapping, or automatic multi-component workflow.
