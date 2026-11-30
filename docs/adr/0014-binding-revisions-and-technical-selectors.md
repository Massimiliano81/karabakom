# ADR 0014. Pin technical operations and scope selectors to a binding revision

**Status** Implemented in Step 13.6.

## Context

A contract may appear through more than one access mechanism. A change in path, tool definition or result shape can affect a single exposure while other bindings continue to use earlier descriptions. A loan observation can also contain several technical fields representing parts of one semantic collection slot.

## Decision

Use separate Core resource histories for the technical interface, specification artifact and binding. Each interface revision owns fresh operation definitions. Each operation refers to one endpoint description and an exact artifact revision. Each binding revision names an operation and pins both the offering revision and the contract revision committed to by that offering.

Give each field correspondence and repeated container one binding-revision owner. Interpret a member selector relative to one occurrence of its container, with both in the same technical location. Keep selector notation explicit. Follow the existing offering role to identify the provider.

## Consequences

Multiple bindings can expose the same commitment. An unchanged operation can be referenced by several bindings. Republishing a changed interface produces fresh operation IRIs; updating a binding requires another explicit revision. Exact pins preserve the interpretation of an earlier graph when successors are added. Durable history requires persistence guarantees.

Multiple technical fields can describe parts of one contract slot. The optional Data join can cite a particular logical element without adding an import. Nested repetitions, transformations, compatibility review and execution remain outside the model.
