# Reasoner assessment for Semantic Discovery

**Recommend a single Jena OWL Micro discovery provider, subject to architectural review.** Its ground answers cover the initial matcher operations tested here. The concrete benefit over RDFS is visible in the named Authorization equivalence and the real cross-family playsRole inference. On the full semantic input it classified all 17 BIAN Service Domains as ArchitecturalElement and derived 17 additional describesElement relationships from describesDomain assertions. The restricted ontology-only run found zero of either. BIAN adds a need for role-scoped individual discovery but introduces no additional OWL expression requirement beyond the other families.

## Candidate qualification

| Candidate | Integration, coverage and limits | Deployment and maintenance |
|---|---|---|
| Jena Transitive 5.5.0 | Native cached subclass and subproperty closure. No general individual classification. | Existing engine dependency. |
| Jena RDFS 5.5.0 | Native RDFS rules cover type propagation and domain/range. OWL equivalence and inverse probes missed. | Existing engine dependency. |
| Jena OWL Micro 5.5.0 | Native partial OWL rules. Passed core discovery probes and detected the inconsistent fixture. Full validation timed out. | Existing engine dependency. |
| Jena OWL Mini 5.5.0 | Larger partial rule set. Passed additional restrictions on fixtures. Real entailment exhausted heap. | Existing engine dependency. |
| Jena OWL 5.5.0 | Most extensive bundled OWL rules. Still incomplete for OWL 2 DL. Real entailment exhausted heap. | Existing engine dependency. |
| GenericRuleReasoner 5.5.0 | Custom coverage depends on an explicit rule set. No separate custom rules were tested. | Adds rule maintenance, qualification and versioning without an observed gap in mandatory discovery probes. |
| HermiT 1.4.5.519 | Isolated OWLAPI 5.1.20. Expressive DL reasoning under supported structural/datatype assumptions. Completed advanced fixture checks. Real consistency timed out. | LGPL 3. Maven coordinate last updated February 2020. |
| ELK 0.6.0 | Isolated OWLAPI 5.1.20. EL-oriented classifier with incomplete handling outside its supported fragment. Reported consistency and zero unsatisfiable named classes on the real inputs, where all four profiles fail. | Apache 2.0. Maven coordinate last updated May 2024. |
| Openllet 2.6.5 | Isolated OWLAPI 5.1.20 adapter. Expressive OWL 2 reasoning and advanced fixture coverage. Real consistency timed out. Legacy Jena adapter compatibility was not tested. | AGPL 3. Maven coordinate last updated September 2019. |

All eight instantiated configurations ran in Java 27 processes. This establishes compatibility with the exercised workloads, without certifying vendor support or coexistence on a production classpath. The OWLAPI runs used a local import mapper. Maven dependency acquisition was a separate online setup step. Jena's current release line has moved beyond the project's pinned 5.5.0. Artifact release dates alone do not establish abandonment. [Jena inference guide](https://jena.apache.org/documentation/inference/) · [HermiT artifact](https://repo.maven.apache.org/maven2/net/sourceforge/owlapi/org.semanticweb.hermit/) · [ELK project](https://github.com/liveontologies/elk-reasoner) · [Openllet project](https://github.com/Galigator/openllet)

Redistributing Apache components requires retaining applicable licenses, notices and modification notices. LGPL distribution requires preserving the library license, access to covered library source and the user's ability to replace or relink the library under the applicable conditions. Openllet requires separate AGPL review of covered distributions and corresponding-source obligations, including network interaction with a modified program. Audit transitive components and exact packaging before any future distribution. No candidate libraries are bundled by this assessment. [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) · [LGPL 3](https://www.gnu.org/licenses/lgpl-3.0.html) · [AGPL 3](https://www.gnu.org/licenses/agpl-3.0.html)

## Synthetic semantic coverage

Y means the positive answer was observed. A dash means the selected regime did not establish that particular claim. B means execution was blocked before the probe. The negative openWorld row should contain dashes. A missed positive is a demonstrated limitation for that form, not a general negative entailment. Coverage of complex expressions is partial even where individual fixtures pass. Untested capabilities include production concurrency, complete explanations and arbitrary SPARQL over deductions.

| Probe | transitive | rdfs | micro | mini | owl | hermit | elk | openllet |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| subclass | Y | Y | Y | Y | Y | Y | Y | Y |
| subproperty | Y | Y | Y | Y | Y | Y | – | Y |
| individual | – | Y | Y | Y | Y | Y | Y | Y |
| classEquivalent | – | – | Y | Y | Y | Y | Y | Y |
| propertyEquivalent | – | – | Y | Y | Y | Y | Y | Y |
| inverse | – | – | Y | Y | Y | Y | – | Y |
| domain | – | Y | Y | Y | Y | Y | Y | Y |
| range | – | Y | Y | Y | Y | Y | – | Y |
| transitive | – | – | Y | Y | Y | Y | Y | Y |
| chain | – | – | – | – | – | Y | Y | Y |
| unsatisfiable | – | – | – | Y | Y | Y | Y | Y |
| existential | – | – | Y | Y | Y | Y | Y | Y |
| universal | – | – | – | Y | Y | Y | – | Y |
| maxOne | – | – | – | Y | Y | Y | – | Y |
| openWorld | – | – | – | – | – | – | – | – |
| asserted | Y | Y | Y | Y | Y | Y | Y | Y |
| equivalentClassForward | – | – | Y | Y | Y | Y | Y | Y |
| equivalentClassReverse | – | – | Y | Y | Y | Y | Y | Y |
| equivalentPropertyForward | – | – | Y | Y | Y | Y | – | Y |
| equivalentPropertyReverse | – | – | Y | Y | Y | Y | – | Y |

The schema and individuals live in separate ontology documents. The individual probe requires premises from both. The restricted fixture keeps the schema and omits those assertions. All eight returned no y:A there. Ground y:A in the full fixture checks assertion visibility. The Jena workers additionally checked graph isomorphism against the initial fixture after reasoning. The maxOne probe asks whether two fillers of a maximum-one property share a type. They may denote the same individual. A missing filler would never prove a cardinality violation under the open world assumption.

The conflict fixture adds an instance of Empty, a subclass of disjoint Left and Right. Micro, Mini, OWL, HermiT, ELK and Openllet flagged the conflict. Transitive and RDFS did not. No business queries ran on that fixture. Without that instance, all three external providers reported consistency and exactly one unsatisfiable named class. Jena validity is rule-specific. A clean report gives no unrestricted consistency guarantee.

## Actual semantic-union probes

| Probe | transitive | rdfs | micro | mini | owl | hermit | elk | openllet |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Person | Y | Y | Y | B | B | B | Y | B |
| SpotContract | Y | Y | Y | B | B | B | Y | B |
| Loan | Y | Y | Y | B | B | B | Y | B |
| FinancialInstrument | Y | Y | Y | B | B | B | Y | B |
| HTTPOperation | Y | Y | Y | B | B | B | Y | B |
| PersonParty | Y | Y | Y | B | B | B | Y | B |
| equivalence | – | – | Y | B | B | B | Y | B |
| Italy | – | Y | Y | B | B | B | Y | B |
| ServiceDomain | – | Y | Y | B | B | B | Y | B |
| ServiceOperation | Y | Y | Y | B | B | B | Y | B |
| definesRecord | Y | Y | Y | B | B | B | Y | B |
| unmapped | – | – | – | B | B | B | – | B |
| inverseRelationship | – | – | Y | B | B | B | – | B |

The financial hierarchy probes target Person → Commons Agent, SpotContract → Agreement, Loan → CreditAgreement and FinancialInstrument → Agreement. Person → Party, ServiceOperation → ArchitecturalElement and sd-003 definesRecord are asserted controls. The equivalence probe asks for subsumption in the reverse direction of the source equivalence statement. Italy → GeographicRegion is an inferred individual type. HTTPOperation → TechnicalElement is transitive. The supplementary ServiceDomain row tests sd-001 → ArchitecturalElement. OWL Micro also checked the whole representsServiceOperation predicate and found no links. The 18 unresolved mappings remain unresolved. No cross-family FIBO–BIAN mapping was introduced or assumed. [Ground probes](reasoning-data/real-probes.tsv) · [Both scopes and fixture observations](reasoning-data/entailments.tsv)

## Operational and advanced roles

The operational matcher can depend on exact identity and positive evidence for named class/property subsumption, equivalence, individual types, inverse properties, domain and range in the selected regime. Keep missing answers unknown. Treat positive disjointness as capability-gated. Complete consistency, chain evaluation, cardinality proofs and explanations need independent qualification. Jena can record derivations for supported rules when explicitly enabled, with memory and performance costs. External OWLAPI entailment answers alone carry no justification. ELK proof tooling and Openllet explanation tooling would require separate integration. Minimal justifications and document-level proof reconstruction were not tested for any provider.

An advanced reasoner is useful as an isolated assessment tool, as shown by its cardinality and unsatisfiable-class results. These experiments do not justify shipping one for operational discovery. Keep OWLAPI profile checking available during ontology admission. Before proposing an authoritative consistency service, resolve structural-profile violations or define its exact supported semantics, repeat with resource limits and qualify handling of unsupported datatypes. The measured lifecycle uses one worker and one private session, close/dispose on normal completion and process termination on timeout. Shared-session thread safety was not established. [Benchmark](reasoning-benchmark-report.md) · Proposed integration (design consolidated into the active component specification)


## Capability boundaries for provider selection

| Capability | Verified | Partial | Unsupported by the selected regime or interface | Blocked or not tested |
|---|---|---|---|---|
| Core ground discovery suite | Micro, Mini, OWL, HermiT and Openllet on fixtures | Transitive, RDFS and ELK missed positive probes | OWL semantics in the pure transitive and RDFS regimes | Mini, OWL, HermiT and Openllet blocked on the full real workload |
| Advanced class expressions | HermiT and Openllet on the tested positive cases | Micro, Mini, OWL and ELK cover different subsets | OWL restriction reasoning in pure transitive and RDFS regimes | Standards-wide completeness not tested |
| Real closure consistency | No unrestricted verdict | ELK checked its supported fragment | Complete OWL 2 DL certification via Jena rule validation | HermiT and Openllet timed out |
| Explanations | Asserted/derived distinction for ground Jena answers | Optional rule traces depend on provider and rule | A bare Boolean entails result supplies no justification | Proof extraction, completeness and overhead not tested |
| Generic rules | None | Depends on chosen rule set | No fixed OWL profile for arbitrary user rules | Custom rules not tested |

The experimental Maven classpaths resolved separately. Caffeine in the OWLAPI stack emitted a deprecated Unsafe access warning on Java 27. A future major JDK upgrade needs retesting. [Resolved JARs by worker](reasoning-data/classpaths.tsv)
