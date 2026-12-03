---
name: semantic-validation
description: Select and interpret checks when ontology resources, mappings, graph composition, semantic engine behavior or semantic admission and discovery contracts change.
---

# Validate semantic impact

Use [semantic governance](../../../docs/engineering/semantic-governance.md) to
identify the affected claims. Start with the verification plan and the
applicable component contract. Select only the dimensions the change touches.

## Identify scope and evidence

Record the changed terms or behavior, affected consumers, edition, import
closure, graph roles, snapshot and validation composition as applicable.
Use the [metamodel specifications](../../../docs/semantic-metamodel.md) for term
meaning. For each affected dimension, choose an established mechanism and
state the observation that would distinguish success from failure.

- **RDF and imports.** Parse the affected resources. Resolve the selected
  closure with the installed offline catalog. Use the [domain setup guide](../../../docs/domain-setup.md)
  to identify the relevant distribution and check core independence from sector packs.
- **OWL.** Check the profile required for this closure. Select a separate
  consistency assessment when the contract calls for one. Identify any
  unresolved consistency question or limitation of the available procedure.
- **SHACL.** Select the [validation composition](../../../docs/semantic-metamodel-validation.md).
  Confirm intended targets were actually present and inspect expected
  conformance and representative violations in the asserted context.
- **Meaning and mappings.** Select affected [Competency Questions](../../../docs/semantic-metamodel-competency-questions.md)
  and representative acceptance scenarios. Check expected meaning, mapping
  direction, endpoint revisions, scope and provenance against the source record.
- **Graphs and reasoning.** Trace TBox axioms and ABox assertions to their
  designated named graphs. Exercise the supported scope and inspect explanations
  for asserted or inferred evidence, incomplete results and unsupported cases.
  Use the [reasoning contract](../../../docs/reasoning-engine.md) for expected behavior.
- **History and consumers.** Compare original and successor revisions in their
  own editions. Where admission or discovery changes, check the observable
  decision at that boundary, including representative rejected or unresolved cases.

## Interpret and return results

Use relevant [acceptance evidence](../../../docs/analysis/semantic-metamodel-final-acceptance.md)
to locate fixtures and expected outcomes. Coordinate execution through the
existing test plan. Inspect results from scheduled suites before requesting
any additional run. Identify the uncovered claim if a separate check is needed.

Return the semantic scope, check, common evidence state, result location and
limitations for each affected claim. Keep OWL profile, consistency, SHACL,
semantic meaning and application decisions separate even when one suite
exercises several. Finish when each claim has evidence or an explicit gap,
including unresolved edition or reasoning limitations.
