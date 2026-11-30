# Ontology expressivity and profile assessment

The combined 195-document closure has 2,494 explicitly declared named OWL classes, 2,393 distinct anonymous structural class expressions and 24 RDF property-chain statements. The named subclass graph has depth 11 edges and 628 multiply inherited classes. The BIAN vocabulary has depth two and no anonymous restrictions. Its operational contribution is individual classification and relationship discovery across its vocabulary and assertion graphs.

## Interpretation and inputs

The RDF inventory parsed catalog destinations separately with literal normalization disabled. Source locations from enabled declarations identify the six families. Import targets resolve locally, including version aliases. The OWLAPI worker loads original documents through a fail-closed catalog mapper. An ephemeral parent imports every document of the selected family, so profile checks include dependencies and preserve individual ontology identities. The structural document totals exclude that parent. For the supplementary run the parent carries the assertion triples alongside its imports so the parser can resolve property declarations. No evidence, diagnostics or shapes enter either view. Source RDF remains intact.

Distinct triples are counted within each family or union. The Class row counts distinct subjects of rdf:type owl:Class, including blank nodes. namedClassIRIs counts only IRI subjects. Other declaration rows count explicit distinct subjects, while predicate rows count RDF statements. NamedIndividual covers explicit declarations only. Keys and enumerations count list heads attached to the OWL predicate. Hierarchy depth is the longest path after condensing strongly connected components of named-to-named asserted subclass edges. Multiple parents count distinct outgoing named parents. These statistics exclude inferred edges. Per-document occurrence counts may overlap. [Document inventory](reasoning-data/documents.tsv)

| RDF measure | bian-vocabulary | fibo | omg-commons | omg-lcc | omg-mvf | karabakom-root | ontology_union |
| --- | --- | --- | --- | --- | --- | --- | --- |
| AllDifferent | 0 | 1 | 0 | 0 | 0 | 0 | 1 |
| AllDisjointClasses | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| AnnotationProperty | 3 | 7 | 31 | 0 | 0 | 0 | 41 |
| AsymmetricProperty | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| Class | 45 | 2544 | 172 | 51 | 11 | 0 | 2800 |
| DatatypeProperty | 35 | 178 | 33 | 22 | 6 | 0 | 274 |
| FunctionalProperty | 0 | 6 | 2 | 0 | 0 | 0 | 8 |
| InverseFunctionalProperty | 0 | 1 | 0 | 0 | 0 | 0 | 1 |
| IrreflexiveProperty | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| NamedIndividual | 0 | 11893 | 3 | 2063 | 0 | 0 | 13885 |
| NegativePropertyAssertion | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| ObjectProperty | 51 | 593 | 171 | 17 | 12 | 0 | 839 |
| ReflexiveProperty | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| Restriction | 0 | 2496 | 165 | 36 | 27 | 0 | 2724 |
| SymmetricProperty | 0 | 1 | 0 | 0 | 0 | 0 | 1 |
| TransitiveProperty | 0 | 2 | 2 | 1 | 0 | 0 | 5 |
| allValuesFrom | 0 | 92 | 12 | 16 | 2 | 0 | 122 |
| cardinality | 0 | 5 | 0 | 5 | 1 | 0 | 11 |
| complementOf | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| cyclicComponents | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| depthEdges | 2 | 11 | 6 | 3 | 1 | 0 | 11 |
| differentFrom | 0 | 9 | 0 | 0 | 0 | 0 | 9 |
| disjointWith | 1 | 145 | 9 | 5 | 0 | 0 | 160 |
| equivalentClass | 0 | 43 | 3 | 0 | 1 | 0 | 47 |
| equivalentProperty | 0 | 15 | 0 | 0 | 3 | 0 | 18 |
| hasKey | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| http://www.w3.org/1999/02/22-rdf-syntax-ns#Property | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| http://www.w3.org/2000/01/rdf-schema#Datatype | 0 | 6 | 7 | 2 | 0 | 0 | 15 |
| intersectionOf | 0 | 21 | 1 | 0 | 2 | 0 | 24 |
| inverseOf | 0 | 75 | 54 | 7 | 3 | 0 | 139 |
| maxCardinality | 0 | 0 | 0 | 2 | 0 | 0 | 2 |
| maxQualifiedCardinality | 0 | 57 | 18 | 0 | 4 | 0 | 79 |
| minCardinality | 0 | 6 | 9 | 2 | 0 | 0 | 17 |
| minQualifiedCardinality | 0 | 469 | 55 | 0 | 14 | 0 | 538 |
| multipleParents | 0 | 595 | 21 | 4 | 5 | 0 | 628 |
| namedClassIRIs | 45 | 2248 | 164 | 51 | 9 | 0 | 2494 |
| oneOf | 0 | 9 | 0 | 0 | 0 | 0 | 9 |
| propertyChainAxiom | 0 | 7 | 17 | 0 | 0 | 0 | 24 |
| qualifiedCardinality | 0 | 358 | 20 | 4 | 4 | 0 | 386 |
| sameAs | 0 | 17 | 0 | 662 | 0 | 0 | 679 |
| someValuesFrom | 0 | 1305 | 51 | 7 | 0 | 0 | 1363 |
| triples | 573 | 134232 | 3695 | 16419 | 309 | 9 | 155134 |
| unionOf | 0 | 269 | 9 | 0 | 0 | 0 | 278 |

## Structural axioms and profile violations

OWLAPI 5.1.20 supplies the counts below. TBox, ABox and RBox count distinct structural axioms in each imports closure using the corresponding OWLAPI streams. These columns exclude declarations and annotations and do not sum to RDF triples. Anonymous expressions count distinct nested expression values. Each profile column gives violation occurrences reported by its checker. Zero means conformant in that structural interpretation. Positive counts mean nonconformant. A single axiom may trigger several occurrences. [W3C profile definitions](https://www.w3.org/TR/owl2-profiles/)

| Closure | Source documents | TBox | ABox | RBox | Anonymous expressions | DL | EL | QL | RL |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| bian-vocabulary | 8 | 205 | 0 | 3 | 0 | 0 | 0 | 0 | 0 |
| omg-commons | 21 | 516 | 5 | 205 | 154 | 0 | 197 | 161 | 158 |
| omg-lcc | 8 | 107 | 9123 | 28 | 36 | 1708 | 3869 | 4525 | 3600 |
| omg-mvf | 17 | 455 | 5 | 176 | 144 | 0 | 193 | 169 | 136 |
| fibo | 186 | 7818 | 61672 | 959 | 2393 | 1759 | 5729 | 6588 | 6103 |
| karabakom-root | 195 | 8023 | 61672 | 962 | 2393 | 1759 | 5729 | 6588 | 6103 |
| ontology | 195 | 8023 | 61672 | 962 | 2393 | 1759 | 5729 | 6588 | 6103 |
| semantic | 195 | 8023 | 62218 | 962 | 2393 | 1759 | 5729 | 6588 | 6103 |

The semantic input adds 546 distinct ABox axioms and leaves all four violation totals unchanged. The combined DL report includes 1,746 undeclared annotation property occurrences, ten undeclared class occurrences, two reserved annotation property occurrences and one singleton SameIndividual axiom. EL also rejects constructions including qualified cardinalities. QL restricts subclass and superclass expressions. RL restricts the positions and forms of expressions eligible for rule reasoning. A profile-specific engine cannot promise unrestricted matching over this closure. Positive ground hierarchy queries remain useful under an explicitly limited regime. Every category, count, affected ontology IRI set and one example per category are recorded for each run. Header-level violations may only supply an expression. [Violation evidence](reasoning-data/violations.tsv)

## Representative axioms and boundaries

- FIBO Person subclasses OMG Commons Party and carries a minimum qualified cardinality of zero on hasDateOfDeath with filler DateOfDeath. This axiom supplies no required date of death. Named equivalence bridges FIBO Executives/Authorization to Commons BusinessAuthorizations/Authorization.
- OMG distinguishes the Party and Agent hierarchy. In LCC the Italy individual acquires GeographicRegion through classification. Commons and MVF closures pass DL checking but use constructs outside EL, QL and RL. LCC contributes a large body of individual assertions and undeclared annotation property use.
- BIAN HTTPOperation subclasses APIOperation, which subclasses TechnicalElement. TechnicalElement is disjoint with ArchitecturalElement. describesDomain is a subproperty of describesElement. The vocabulary contains zero owl:Restriction nodes and zero anonymous structural expressions. Business cardinality checks expressed elsewhere, including SHACL, have no role in these OWL inputs.

All catalog inputs parsed as RDF and all profile runs produced a structural model. The checker measures the parser's OWL interpretation rather than a lossless RDF round trip. An invalid RDF document or fatal structural conversion would block assessment. A profile violation is a syntactic or structural condition on that interpretation. An unsatisfiable class has no possible instance, whereas inconsistency means there is no model for the ontology. Neither parsing, profile checking nor SHACL conformance decides consistency. The real closure's unrestricted consistency remains undetermined.

OWLAPI supplied RDF parser metadata for every document in both combined runs, including the temporary assessment header. It reported zero unparsed triples. This records parser coverage separately from the nonzero profile violations. [Parser observations](reasoning-data/parser.tsv)
