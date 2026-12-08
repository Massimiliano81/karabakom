# ADR 0005. Scoped reasoning for Semantic Discovery

**Status — Implemented for the Steps 8.2 through 8.4 scope authorized by the project owner.** Broader inference management and future API decisions remain proposed.

## Operational decision

Use Apache Jena 5.5.0 OWL Micro for the initial, explicitly incomplete discovery regime. Request ground entailments on demand from a bounded virtual view of the exact selected snapshot. Make SEMANTIC_UNION the principal input for operational reasoning. Retain the existing query defaults. Keep consistency certification outside the initial service contract.

## Evidence and alternatives

The real-data run inferred types for all 17 BIAN domains, resolved cross-family named subsumption and inferred a property relationship through an inverse. It found zero representsServiceOperation statements. Micro passed the core positive fixture probes but missed the property chain and cardinality probes. RDFS missed required equivalence and inverse answers. Transitive alone missed individual classification. Jena Mini and OWL exhausted the 2 GiB heap during the real entailment workload. A custom GenericRuleReasoner would require Karabakom to maintain and qualify a new rule language subset without a demonstrated discovery benefit.

A standalone OWLAPI service would add RDF conversion, classpath isolation, resource and licensing obligations. The combined closure violates DL, EL, QL and RL profile checks. A hybrid with optional offline profile audits is feasible. A second runtime provider adds cost without an established requirement for advanced inference. Reopen the decision if matcher acceptance requires chains, proof-producing contradiction detection, or logical compatibility beyond the tested regime.

## Consequences

Step 8.2 binds a fresh OWL Micro reasoner per detached session. A single READ transaction copies the selected RDF terms. The parent build UUID identifies the snapshot. Session operations serialize, and an operation admitted before parent closure can finish using its private copy. Callers own and close sessions. No session cache or executor is required. Ground lookup gives asserted membership precedence and supports equivalence through mutual subsumption. Complete consistency remains unknown.

This increment qualifies trusted in-process use with a distinct input cap and observational time budgets. It rejects hard deadline requirements. The bounded integration run exercised concurrent independent sessions and shared-session requests. Production capacity, hostile-workload isolation, inferred SPARQL and proof support remain open decisions. [Implemented contract and measurements](../reasoning-engine.md)

Partial coverage and timeouts remain visible. The design avoids closed-world negatives, persistent inference graphs and automatic scope expansion. The underlying evidence includes the [assessment measurements](../analysis/reasoning-benchmark-report.md), [capability comparison](../analysis/reasoner-assessment.md), [profile findings](../analysis/ontology-expressivity-assessment.md) and integration design (design consolidated into the active component specification).

## Bounded exploration decision

Reuse the prepared session for named hierarchy, equivalence and individual type requests. Admit each through the same monitor as ground entailment. Check origin against the exact oriented assertion. Use a scope-owned inventory of class names, deterministic IRI ordering and independent candidate, comparison and time allowances. Directness describes the observed hierarchy under OWL Micro. Work exhaustion discards provisional answers. The packaged Italy workload motivated explicit local-premise type coverage alongside exhaustive class probing. Step 8.4 supplies the explicitly scoped integration. [Implemented contract and evidence](../reasoning-exploration.md)

## Step 8.4 reasoning integration

Use explicit composition for combined evidence. A caller supplies the session. Combined observations retain native source statuses and scope identity, and separate positive rule consequences from observed asserted paths. [Integration contract and acceptance](../reasoning-integration.md)
