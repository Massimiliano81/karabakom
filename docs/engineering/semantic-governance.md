# Semantic governance

These invariants apply to ontology authoring, distribution, validation and engine changes. The [metamodel specifications](../semantic-metamodel.md) define the vocabulary and contracts. The [Governance metamodel](../semantic-metamodel-governance.md) defines application-level concepts.

[ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md) governs the approved Step 24.14 ordinary lifecycle. Automatic association and validation precede independent authorized human confirmation of exact revisions; publication then uses the existing governed writer. Distinct stewardship, review and publication authority and fail-closed eligibility remain required. The currently implemented manual review procedures continue to describe existing behavior until a qualified replacement is delivered.

## Ownership and composition

- Keep the core domain-agnostic. Package sector ontologies and their alignments in explicit domain distributions. Installing an artifact must preserve administrator control over graph selection. [Domain setup](../domain-setup.md) and [domain packs](../multi-domain-packs.md)
- Reuse authoritative ontologies and vocabularies where their published meaning fits. Record source, edition, license, attribution and permission to redistribute third-party content. Preserve distribution restrictions when packaging imports. [Ontology reuse](../semantic-metamodel-ontology-reuse.md)
- Represent cross-vocabulary mappings explicitly. Preserve direction, endpoint revisions, provenance, scope and applicable review evidence. Similar labels alone cannot establish equivalence. [Qualified mappings](../adr/0015-qualified-directional-mappings.md) and [release-managed alignments](../adr/0017-release-managed-alignments.md)
- Resolve imports offline through the selected local catalog. Verify the pinned closure and surface unresolved imports. Keep compositions explicit and versioned, including selected ontologies, shapes and assertion context. [Validation compositions](../adr/0018-explicit-validation-compositions.md)
- Preserve stable identities and immutable published revisions. Issue successor revisions for changed meaning. Retain the original editions, compositions and snapshot context needed to interpret historical evidence. [Namespace authority](../adr/0011-native-namespace-authority.md) and [edition transition](../adr/0020-observation-aggregation-duration.md)

## Validation obligations

For the supported scope, establish each applicable claim separately and identify the inputs and limits of its evidence.

| Question | Required evidence |
| --- | --- |
| Is the RDF syntactically valid? | Parse the supplied resources in their declared syntax and verify resolution of required imports. |
| Does the ontology meet its OWL contract? | Check the applicable profile on the specified closure, including OWL 2 DL where required. Assess logical consistency separately with a suitable procedure. Record unknown consistency or incomplete coverage explicitly. |
| Does the data conform to the shapes? | Run SHACL with the exact selected composition, targets and asserted graph context. Inspect violations and confirm intended targets were exercised. [Validation model](../semantic-metamodel-validation.md) |
| Does the model express the intended meaning? | Exercise [Competency Questions](../semantic-metamodel-competency-questions.md) and representative semantic acceptance scenarios against independent expected outcomes. |
| Can the application admit or act on the result? | Verify the applicable registration, publication, authorization and discovery contract at its own boundary. [Registration API](../registration-api.md) |

A profile check establishes language membership. Consistency concerns satisfiability. SHACL conformance describes the selected data and shapes. None alone establishes semantic correctness or application acceptance. Prior examples include the [metamodel acceptance](../analysis/semantic-metamodel-final-acceptance.md) and [validation profile audit](../analysis/semantic-metamodel-validation-profile-audit.md).

## Graphs and reasoning

Keep schema axioms (TBox) distinct from instance assertions (ABox). Preserve named graph identity, provenance and role boundaries when loading, querying or validating a dataset. Combine graphs only through an explicitly supported scope. [Ontology-family graphs](../adr/0001-ontology-family-named-graphs.md) and [supplementary graph roles](../adr/0004-supplementary-graph-roles.md)

Keep supported reasoning deterministic where the contract requires it. Explain results using the selected snapshot, regime, scope and available asserted or inferred evidence. Preserve bounded, incomplete reasoning and its reported limits. Missing premises, hidden evidence, unsupported semantics and exhausted reasoning budgets must remain distinguishable where the contract exposes them. Never turn absence of an entailment into a closed-world negative or claim complete OWL reasoning from operational discovery. [Scoped reasoning](../adr/0005-scoped-discovery-reasoning.md) and [reasoning integration](../reasoning-integration.md)

Prevent semantic debt during review. Resolve or explicitly track ambiguous terms, undocumented mappings, unpinned imports and gaps between a claimed capability and its acceptance evidence. Record the affected edition, owner and required correction before expanding the supported contract.
